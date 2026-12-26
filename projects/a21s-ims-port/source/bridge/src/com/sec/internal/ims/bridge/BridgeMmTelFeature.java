package com.sec.internal.ims.bridge;

import android.content.Context;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.RemoteException;
import android.telephony.ims.ImsCallProfile;
import android.telephony.ims.ImsReasonInfo;
import android.telephony.ims.ImsRegistrationAttributes;
import android.telephony.ims.feature.CapabilityChangeRequest;
import android.telephony.ims.feature.MmTelFeature;
import android.telephony.ims.stub.ImsCallSessionImplBase;
import android.util.Log;
import com.sec.ims.ImsRegistration;
import com.sec.ims.ImsRegistrationError;
import com.sec.ims.volte2.IImsCallEventListener;
import com.sec.ims.volte2.data.ImsCallInfo;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

/**
 * AOSP MmTelFeature backed by the live Samsung IMS stack in the same process.
 * Registration + capabilities come from IImsService; outgoing calls go through
 * IVolteServiceInterface.makeCall; Samsung call events are translated to the
 * AOSP ImsCallSessionListener callbacks.
 */
public final class BridgeMmTelFeature extends MmTelFeature {
    private static final String TAG = "A21sImsBridge";

    private final AospImsService service;
    final Object lock = new Object();
    final Map<Integer, BridgeCallSession> sessions = new ConcurrentHashMap<>();
    private boolean registered;
    private volatile boolean initDone;
    private volatile Context appCtx;
    private volatile boolean pollerStarted;
    private boolean commModeLogDone;

    private final com.sec.ims.IImsRegistrationListener registrationListener =
            new com.sec.ims.IImsRegistrationListener.Stub() {
                @Override
                public void onRegistered(ImsRegistration reg) {
                    if (reg == null || reg.getPhoneId() == getSlotIndex()) {
                        updateRegistered(true);
                    }
                }

                @Override
                public void onDeregistered(ImsRegistration reg, ImsRegistrationError error) {
                    if (reg == null || reg.getPhoneId() == getSlotIndex()) {
                        updateRegistered(false);
                    }
                }
            };

    private final IImsCallEventListener callListener = new IImsCallEventListener.Stub() {
        @Override
        public void onIncomingCall(ImsCallInfo info, String remoteUri) {
            Log.i(TAG, "evt onIncomingCall callId=" + (info != null ? info.getCallId() : -1)
                    + " remote=" + remoteUri);
            if (info == null) return;
            BridgeCallSession bs;
            synchronized (lock) {
                bs = sessions.get(info.getCallId());
                if (bs == null) {
                    Object sess = SamsungNative.getSession(getSlotIndex(), info.getCallId());
                    if (sess == null) {
                        Log.w(TAG, "incoming: no Samsung session for id " + info.getCallId());
                        return;
                    }
                    bs = new BridgeCallSession(BridgeMmTelFeature.this, null);
                    bs.attachSamsungSession(info.getCallId(), sess);
                    bs.setNumber(remoteUri);
                    if (bs.getNumber() == null) {
                        bs.setNumber(SamsungNative.profileStringField(info, "getNumber", null));
                    }
                    sessions.put(info.getCallId(), bs);
                }
            }
            Bundle extras = new Bundle();
            extras.putBoolean(EXTRA_IS_UNKNOWN_CALL, false);
            notifyIncomingCall(bs, extras);
        }

        @Override
        public void onIncomingPreAlerting(ImsCallInfo info, String remoteUri) {
            BridgeCallSession bs = find(info);
            if (bs != null) bs.onProgressing();
        }

        @Override
        public void onCallStarted(ImsCallInfo info) {
            BridgeCallSession bs = find(info);
            if (bs != null) bs.onInitiating();
        }

        @Override
        public void onCallTrying(ImsCallInfo info) {
            BridgeCallSession bs = find(info);
            if (bs != null) bs.onProgressing();
        }

        @Override
        public void onCallRinging(ImsCallInfo info) {
            BridgeCallSession bs = find(info);
            if (bs != null) bs.onProgressing();
        }

        @Override
        public void onCallRingingBack(ImsCallInfo info) {
            BridgeCallSession bs = find(info);
            if (bs != null) bs.onProgressing();
        }

        @Override
        public void onCallEstablished(ImsCallInfo info) {
            BridgeCallSession bs = find(info);
            if (bs != null) bs.onEstablished();
        }

        @Override
        public void onCallEnded(ImsCallInfo info, int errorCode) {
            BridgeCallSession bs = find(info);
            if (bs != null) {
                String msg = SamsungNative.profileStringField(info, "getErrorMessage", null);
                bs.onEnded(errorCode, msg);
                sessions.remove(info.getCallId());
            }
        }

        @Override
        public void onCallHeld(ImsCallInfo info, boolean local, boolean remote) {
            BridgeCallSession bs = find(info);
            if (bs != null) bs.onHeld(local);
        }

        @Override
        public void onCallResumed(ImsCallInfo info) {
            BridgeCallSession bs = find(info);
            if (bs != null) bs.onResumed();
        }

        @Override
        public void onCallModified(ImsCallInfo info) {
            BridgeCallSession bs = find(info);
            if (bs != null) bs.onModified();
        }

        @Override
        public void onCallModifyRequested(ImsCallInfo info, int callType) {
            BridgeCallSession bs = find(info);
            if (bs != null) bs.onModified();
        }

        @Override
        public void onConferenceParticipantAdded(ImsCallInfo info, String number) { }

        @Override
        public void onConferenceParticipantRemoved(ImsCallInfo info, String number) { }

        @Override
        public void onDedicatedBearerEvent(ImsCallInfo info, int qci, int state) { }

        @Override
        public void onRtpLossRateNoti(int sessionId, float uplink, float downlink, int reason) { }

        @Override
        public void onVideoAvailable(ImsCallInfo info) { }

        @Override
        public void onVideoHeld(ImsCallInfo info) { }

        @Override
        public void onVideoResumed(ImsCallInfo info) { }
    };

    BridgeMmTelFeature(AospImsService service) {
        this.service = service;
        Log.i(TAG, "BridgeMmTelFeature ctor");
    }

    private BridgeRegistration registration() {
        return service.registrationFor(getSlotIndex());
    }

    private BridgeCallSession find(ImsCallInfo info) {
        if (info == null) return null;
        BridgeCallSession bs;
        synchronized (lock) {
            bs = sessions.get(info.getCallId());
        }
        Log.i(TAG, "evt callId=" + info.getCallId() + " found=" + (bs != null)
                + " known=" + sessions.keySet());
        return bs;
    }

    synchronized void updateRegistered(boolean reg) {
        this.registered = reg;
        if (reg) {
            registration().onRegistered(new ImsRegistrationAttributes.Builder(
                    BridgeRegistration.REGISTRATION_TECH_LTE).build());
            notifyCapabilitiesStatusChanged(new MmTelCapabilities(
                    MmTelCapabilities.CAPABILITY_TYPE_VOICE
                            | MmTelCapabilities.CAPABILITY_TYPE_UT
                            | MmTelCapabilities.CAPABILITY_TYPE_SMS));
        } else {
            registration().onDeregistered(new ImsReasonInfo(
                    ImsReasonInfo.CODE_LOCAL_CALL_TERMINATED, 0, "Samsung stack not registered"));
            notifyCapabilitiesStatusChanged(new MmTelCapabilities(0));
        }
        Log.i(TAG, "slot " + getSlotIndex() + " registered=" + reg);
    }

    @Override
    public void initialize(Context context, int slotId) {
        Log.i(TAG, "initialize slot=" + slotId);
        this.appCtx = context;
        super.initialize(context, slotId);
        ensureInitAsync();
    }

    /**
     * Route Samsung IMS media through the AP "communication" audio paths
     * instead of the modem incall paths Telecom selects in MODE_IN_CALL.
     * Without this the answered call is silent both ways on this GSI (the
     * mixer communication-*-mic paths are patched to route-ap-record).
     */
    void ensureCommunicationMode() {
        try {
            Context ctx = appCtx != null ? appCtx : mContext;
            if (ctx == null) return;
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am == null) return;
            if (am.getMode() != AudioManager.MODE_IN_COMMUNICATION) {
                am.setMode(AudioManager.MODE_IN_COMMUNICATION);
                if (!commModeLogDone) {
                    Log.i(TAG, "setMode MODE_IN_COMMUNICATION ok, mode=" + am.getMode());
                    commModeLogDone = true;
                }
            }
        } catch (Throwable t) {
            if (!commModeLogDone) {
                Log.w(TAG, "ensureCommunicationMode failed: " + t);
                commModeLogDone = true;
            }
        }
    }

    /**
     * Samsung's notifier only broadcasts initiating/ended events to external
     * listeners; progressing (ringback) and established never arrive, so the
     * AOSP tracker never starts the call timer and logs classify answered
     * calls as missed. Poll Samsung session state and synthesize the missing
     * notifications (once each, guarded in BridgeCallSession).
     */
    private void startPollerOnce() {
        if (pollerStarted) return;
        synchronized (this) {
            if (pollerStarted) return;
            pollerStarted = true;
        }
        new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(400);
                } catch (InterruptedException e) {
                    return;
                }
                for (BridgeCallSession bs : sessions.values()) {
                    Object sess = bs.getSamsungSession();
                    if (sess == null) continue;
                    int mapped = BridgeCallSession.mapSamsungState(
                            SamsungNative.sessionStateOrdinal(sess));
                    if (mapped == ImsCallSessionImplBase.State.ESTABLISHED
                            || (bs.answered && !bs.establishedNotified
                            && mapped != ImsCallSessionImplBase.State.TERMINATED
                            && mapped != ImsCallSessionImplBase.State.TERMINATING)) {
                        // Samsung's state machine may never enter InCall
                        // (native StartAudio fails on this GSI, ACK flow kept
                        // it in IncomingCall), so after a local answer also
                        // synthesize established from the answered flag.
                        if (!bs.establishedNotified) {
                            Log.i(TAG, "poll: session established callId=" + bs.getSamsungSessionId()
                                    + " mapped=" + mapped + " answered=" + bs.answered);
                            bs.onEstablished();
                        }
                        ensureCommunicationMode();
                    } else if (bs.isOutgoing()
                            && mapped == ImsCallSessionImplBase.State.ESTABLISHING
                            && !bs.progressingNotified && !bs.establishedNotified) {
                        Log.i(TAG, "poll: session progressing callId=" + bs.getSamsungSessionId());
                        bs.onProgressing();
                        ensureCommunicationMode();
                    } else if (bs.isOutgoing()
                            && mapped == ImsCallSessionImplBase.State.INITIATED) {
                        ensureCommunicationMode();
                    }
                }
            }
        }, "A21sImsBridge-poll").start();
    }

    @Override
    public void onFeatureReady() {
        ensureInitAsync();
    }

    private void ensureInitAsync() {
        if (initDone) return;
        synchronized (this) {
            if (initDone) return;
            if (tryInit()) return;
        }
        new Thread(() -> {
            for (int i = 0; i < 300 && !initDone; i++) {
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    return;
                }
                synchronized (BridgeMmTelFeature.this) {
                    if (tryInit()) return;
                }
            }
            Log.w(TAG, "slot " + getSlotIndex() + ": Samsung stack still not ready after retries");
        }, "A21sImsBridge-init").start();
    }

    private synchronized boolean tryInit() {
        Log.i(TAG, "tryInit slot=" + getSlotIndex());
        if (initDone) return true;
        if (!SamsungNative.attach(getSlotIndex()) || !SamsungNative.hasNotifier(getSlotIndex())) return false;
        if (!SamsungNative.hasImsBinder()) {
            SamsungNative.bindSamsungService(mContext);
            return false;
        }
        String token = SamsungNative.registerRegistrationListener(getSlotIndex(),
                registrationListener);
        if (token == null) return false;
        SamsungNative.registerCallListener(getSlotIndex(), callListener);
        initDone = true;
        setFeatureState(STATE_READY);
        startPollerOnce();
        updateRegistered(SamsungNative.isRegistered(getSlotIndex()));
        return true;
    }

    @Override
    public void onFeatureRemoved() {
        setFeatureState(STATE_UNAVAILABLE);
    }

    @Override
    public int shouldProcessCall(String[] numbers) {
        return registered ? PROCESS_CALL_IMS : PROCESS_CALL_CSFB;
    }

    @Override
    public ImsCallProfile createCallProfile(int callSessionType, int callType) {
        // ImsPhoneCallTracker.dialInternal dereferences the returned profile
        // unconditionally (setCallExtraInt...); the base MmTelFeature returns
        // null, which crashed com.android.phone on the first IMS-PS call.
        Log.i(TAG, "createCallProfile type=" + callSessionType + " callType=" + callType);
        return new ImsCallProfile(callSessionType, callType);
    }

    @Override
    public BridgeCallSession createCallSession(ImsCallProfile profile) {
        return new BridgeCallSession(this, profile);
    }

    @Override
    public boolean queryCapabilityConfiguration(int capability, int radioTech) {
        if (!registered) return false;
        switch (capability) {
            case MmTelCapabilities.CAPABILITY_TYPE_VOICE:
            case MmTelCapabilities.CAPABILITY_TYPE_SMS:
                return true;
            case MmTelCapabilities.CAPABILITY_TYPE_UT:
                return SamsungNative.isVoLteEnabled(getSlotIndex());
            default:
                return false;
        }
    }

    @Override
    public void changeEnabledCapabilities(CapabilityChangeRequest request,
            CapabilityCallbackProxy proxy) {
        if (request == null) return;
        // The Samsung stack owns the VoLTE switch state on this GSI (the AOSP
        // carrier config defaults VoLTE off, and forwarding that disable to
        // the Samsung stack stops its registration permanently). Never turn
        // Samsung VoLTE off from a framework request; only turn it on.
        List<CapabilityChangeRequest.CapabilityPair> enable = request.getCapabilitiesToEnable();
        if (enable != null) {
            for (CapabilityChangeRequest.CapabilityPair p : enable) {
                if (p != null && p.getCapability() == MmTelCapabilities.CAPABILITY_TYPE_VOICE) {
                    SamsungNative.setVoLteEnabled(getSlotIndex(), true);
                }
            }
        }
        notifyCapabilitiesStatusChanged(new MmTelCapabilities(registered
                ? (MmTelCapabilities.CAPABILITY_TYPE_VOICE
                        | MmTelCapabilities.CAPABILITY_TYPE_UT
                        | MmTelCapabilities.CAPABILITY_TYPE_SMS) : 0));
    }
}
