package com.sec.internal.ims.bridge;

import android.os.Message;
import android.telephony.ims.ImsCallProfile;
import android.telephony.ims.ImsCallSessionListener;
import android.telephony.ims.ImsReasonInfo;
import android.telephony.ims.ImsStreamMediaProfile;
import android.telephony.ims.stub.ImsCallSessionImplBase;
import android.util.Log;

/**
 * AOSP ImsCallSessionImplBase wrapping one Samsung ImsCallSession object.
 * Outgoing: created empty by MmTelFeature.createCallSession, start() places
 * the call through IVolteServiceInterface.makeCall. Incoming: created by
 * BridgeMmTelFeature when the Samsung stack reports an incoming call.
 */
public final class BridgeCallSession extends ImsCallSessionImplBase {
    private static final String TAG = "A21sImsBridge";

    final BridgeMmTelFeature feature;
    private final ImsCallProfile requestedProfile;
    private ImsCallSessionListener listener;
    private Object samsungSession;
    private int sessionId = -1;
    private String number;
    private int cachedState = State.IDLE;
    private boolean outgoing;
    volatile boolean answered;
    volatile boolean progressingNotified;
    volatile boolean establishedNotified;

    void setNumber(String raw) {
        String parsed = parseSipUser(raw);
        if (parsed != null && !parsed.isEmpty()) {
            this.number = parsed;
        }
    }

    /** Extracts the user part from sip:/tel: URIs or plain numbers. */
    static String parseSipUser(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        int lt = s.indexOf('<');
        int gt = s.indexOf('>');
        if (lt >= 0 && gt > lt) {
            s = s.substring(lt + 1, gt).trim();
        }
        String lower = s.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith("sip:")) {
            s = s.substring(4);
        } else if (lower.startsWith("tel:")) {
            s = s.substring(4);
        } else if (lower.startsWith("sips:")) {
            s = s.substring(5);
        }
        int at = s.indexOf('@');
        if (at > 0) {
            s = s.substring(0, at);
        }
        int semi = s.indexOf(';');
        if (semi > 0) {
            s = s.substring(0, semi);
        }
        s = s.trim().replace(" ", "").replace("-", "");
        return s.isEmpty() ? null : s;
    }

    BridgeCallSession(BridgeMmTelFeature feature, ImsCallProfile profile) {
        this.feature = feature;
        this.requestedProfile = profile;
    }

    void attachSamsungSession(int sid, Object session) {
        this.sessionId = sid;
        this.samsungSession = session;
    }

    int getSamsungSessionId() { return sessionId; }
    Object getSamsungSession() { return samsungSession; }
    boolean isOutgoing() { return outgoing; }
    String getNumber() { return number; }
    BridgeMmTelFeature getFeature() { return feature; }

    @Override
    public void setListener(ImsCallSessionListener listener) {
        this.listener = listener;
    }

    // ---- framework entry points ----

    @Override
    public void start(String number, ImsCallProfile profile) {
        this.outgoing = true;
        this.number = number;
        int slot = feature.getSlotIndex();
        synchronized (feature.lock) {
            Object[] r = SamsungNative.makeOutgoingSession(slot, number, profile);
            if (r == null) {
                Log.w(TAG, "start: makeOutgoingSession failed for " + number);
                if (listener != null) {
                    listener.callSessionInitiatingFailed(
                            new ImsReasonInfo(ImsReasonInfo.CODE_EMERGENCY_TEMP_FAILURE, 0,
                                    "Samsung makeCall failed"));
                }
                cachedState = State.TERMINATED;
                return;
            }
            int callId = ((Number) r[1]).intValue();
            attachSamsungSession(callId, r[0]);
            feature.sessions.put(callId, this);
            Log.i(TAG, "start: session callId=" + callId + " number=" + number);
        }
        cachedState = State.INITIATED;
    }

    @Override
    public void accept(int callType, ImsStreamMediaProfile profile) {
        // NOTE: do not force audio mode here synchronously — flipping the
        // mode during the answer transaction made the Samsung TU send BYE
        // right after StartAudio failed. The poller asserts the mode once
        // the session is established instead.
        answered = true;
        if (samsungSession != null) SamsungNative.sessionAccept(samsungSession);
    }

    @Override
    public void reject(int reason) {
        if (samsungSession != null) SamsungNative.sessionReject(samsungSession, reason);
    }

    @Override
    public void terminate(int reason) {
        if (samsungSession != null) SamsungNative.sessionTerminate(samsungSession, reason);
        cachedState = State.TERMINATED;
    }

    @Override
    public void hold(ImsStreamMediaProfile profile) {
        if (samsungSession != null) SamsungNative.sessionHold(samsungSession);
    }

    @Override
    public void resume(ImsStreamMediaProfile profile) {
        if (samsungSession != null) SamsungNative.sessionResume(samsungSession);
    }

    @Override
    public void startDtmf(char c) {
        if (samsungSession != null) SamsungNative.sessionStartDtmf(samsungSession, c);
    }

    @Override
    public void stopDtmf() {
        if (samsungSession != null) SamsungNative.sessionStopDtmf(samsungSession);
    }

    @Override
    public String getCallId() {
        String sip = SamsungNative.profileStringField(
                SamsungNative.sessionProfile(samsungSession), "getSipCallId", null);
        if (sip != null && !sip.isEmpty()) return sip;
        return "samsung-" + sessionId;
    }

    @Override
    public int getState() {
        if (samsungSession != null) {
            return mapSamsungState(SamsungNative.sessionStateOrdinal(samsungSession));
        }
        return cachedState;
    }

    @Override
    public boolean isInCall() {
        int s = getState();
        return s == State.ESTABLISHED || s == State.ESTABLISHING;
    }

    @Override
    public ImsCallProfile getCallProfile() {
        return buildProfile(false);
    }

    @Override
    public ImsCallProfile getLocalCallProfile() {
        return buildProfile(false);
    }

    @Override
    public ImsCallProfile getRemoteCallProfile() {
        return buildProfile(true);
    }

    // ---- Samsung event translation (called by BridgeMmTelFeature) ----

    void onInitiating() {
        cachedState = State.INITIATED;
        if (listener != null) listener.callSessionInitiating(buildProfile(false));
    }

    void onProgressing() {
        if (progressingNotified || establishedNotified) return;
        progressingNotified = true;
        cachedState = State.ESTABLISHING;
        if (listener != null) {
            ImsStreamMediaProfile mp = new ImsStreamMediaProfile();
            listener.callSessionProgressing(mp);
        }
    }

    void onEstablished() {
        if (establishedNotified) return;
        establishedNotified = true;
        cachedState = State.ESTABLISHED;
        if (listener != null) listener.callSessionInitiated(buildProfile(false));
    }

    void onEnded(int errorCode, String errorMessage) {
        cachedState = State.TERMINATED;
        if (listener != null) {
            listener.callSessionTerminated(new ImsReasonInfo(
                    ImsReasonInfo.CODE_USER_TERMINATED_BY_REMOTE, errorCode,
                    errorMessage != null ? errorMessage : ""));
        }
    }

    void onHeld(boolean local) {
        cachedState = State.ESTABLISHED;
        if (listener == null) return;
        if (local) {
            listener.callSessionHeld(buildProfile(false));
        } else {
            listener.callSessionHoldReceived(buildProfile(true));
        }
    }

    void onResumed() {
        cachedState = State.ESTABLISHED;
        if (listener != null) listener.callSessionResumed(buildProfile(false));
    }

    void onModified() {
        if (listener != null) listener.callSessionUpdated(buildProfile(false));
    }

    // ---- profile mapping ----

    private ImsCallProfile buildProfile(boolean remote) {
        int callType = ImsCallProfile.CALL_TYPE_VOICE;
        String remoteNumber = number;
        Object profile = SamsungNative.sessionProfile(samsungSession);
        if (profile != null) {
            int st = SamsungNative.profileIntField(profile, "getCallType", 1);
            callType = (st == 2) ? ImsCallProfile.CALL_TYPE_VT : ImsCallProfile.CALL_TYPE_VOICE;
            if (remoteNumber == null) {
                String orig = parseSipUser(SamsungNative.profileStringField(
                        profile, "getOriginatingUri", null));
                if (orig != null && !orig.isEmpty()) {
                    remoteNumber = orig;
                } else {
                    String dialing = parseSipUser(SamsungNative.profileStringField(
                            profile, "getDialingNumber", null));
                    if (dialing != null && !dialing.isEmpty()) remoteNumber = dialing;
                }
            }
        } else if (requestedProfile != null) {
            callType = requestedProfile.getCallType();
            if (remoteNumber == null) {
                try {
                    Object oi = requestedProfile.getClass()
                            .getMethod("getCallExtra", String.class, String.class)
                            .invoke(requestedProfile, ImsCallProfile.EXTRA_OI, null);
                    if (oi != null && !oi.toString().isEmpty()) remoteNumber = oi.toString();
                } catch (Throwable ignored) { }
            }
        }
        ImsCallProfile out = new ImsCallProfile(ImsCallProfile.SERVICE_TYPE_NORMAL, callType);
        out.mMediaProfile = new ImsStreamMediaProfile();
        Log.i(TAG, "buildProfile remote=" + remoteNumber + " numberField=" + number
                + " remote=" + remote);
        if (remoteNumber != null && !remoteNumber.isEmpty()) {
            out.setCallExtra(ImsCallProfile.EXTRA_OI, remoteNumber);
            out.setCallExtra("android.telephony.ims.extra.DISPLAY_TEXT", remoteNumber);
            // Without an explicit OIR the tracker defaults to presentation
            // UNKNOWN and the dialer shows "unknown number" even though the
            // address is present. 2 = OIR_PRESENTATION_NOT_RESTRICTED.
            out.setCallExtraInt("oir", 2);
            if (number == null) number = remoteNumber;
        }
        return out;
    }

    static int mapSamsungState(int ordinal) {
        // Samsung CallConstants$STATE ordinals:
        // 0 Idle, 1 ReadyToCall, 2 IncomingCall, 3 OutGoingCall, 4 AlertingCall,
        // 5 InCall, 6 HoldingCall, 7 HeldCall, 8 ResumingCall, 9 ModifyingCall,
        // 10 ModifyRequested, 11 HoldingVideo, 12 VideoHeld, 13 ResumingVideo,
        // 14 EndingCall, 15 EndedCall
        switch (ordinal) {
            case 0: return State.IDLE;
            case 1:
            case 3: return State.INITIATED;
            case 2:
            case 4: return State.ESTABLISHING;
            case 5:
            case 6:
            case 7:
            case 8:
            case 11:
            case 12:
            case 13: return State.ESTABLISHED;
            case 9:
            case 10: return State.RENEGOTIATING;
            case 14: return State.TERMINATING;
            case 15: return State.TERMINATED;
            default: return State.IDLE;
        }
    }
}
