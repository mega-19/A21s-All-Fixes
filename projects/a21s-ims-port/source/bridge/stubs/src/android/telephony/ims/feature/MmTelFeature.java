package android.telephony.ims.feature;

import android.os.Bundle;
import android.os.IInterface;
import android.telephony.ims.ImsCallProfile;
import android.telephony.ims.stub.ImsCallSessionImplBase;
import java.util.concurrent.Executor;

/** Compile-only stub mirroring the API33 framework surface used by the bridge. */
public class MmTelFeature extends ImsFeature {
    public static final String EXTRA_IS_UNKNOWN_CALL =
            "android.telephony.ims.feature.extra.IS_UNKNOWN_CALL";
    public static final String EXTRA_IS_USSD = "android.telephony.ims.feature.extra.IS_USSD";
    public static final int PROCESS_CALL_CSFB = 1;
    public static final int PROCESS_CALL_IMS = 0;

    public MmTelFeature() { }

    public MmTelFeature(Executor executor) { }

    public static class MmTelCapabilities extends ImsFeature.Capabilities {
        public static final int CAPABILITY_TYPE_CALL_COMPOSER = 16;
        public static final int CAPABILITY_TYPE_MAX = 17;
        public static final int CAPABILITY_TYPE_NONE = 0;
        public static final int CAPABILITY_TYPE_SMS = 8;
        public static final int CAPABILITY_TYPE_UT = 4;
        public static final int CAPABILITY_TYPE_VIDEO = 2;
        public static final int CAPABILITY_TYPE_VOICE = 1;

        public MmTelCapabilities() { super(); }
        public MmTelCapabilities(int capabilities) { super(capabilities); }
        public MmTelCapabilities(ImsFeature.Capabilities capabilities) {
            super(capabilities != null ? capabilities.getMask() : 0);
        }
    }

    @Override
    protected IInterface getBinder() { return null; }

    @Override
    public void onFeatureReady() { }

    @Override
    public void onFeatureRemoved() { }

    @Override
    public boolean queryCapabilityConfiguration(int capability, int radioTech) { return false; }

    @Override
    public void changeEnabledCapabilities(CapabilityChangeRequest capabilityChangeRequest,
            CapabilityCallbackProxy capabilityCallbackProxy) { }

    public ImsCallProfile createCallProfile(int serviceType, int callType) {
        return new ImsCallProfile(serviceType, callType);
    }

    public ImsCallSessionImplBase createCallSession(ImsCallProfile profile) { return null; }

    public int shouldProcessCall(String[] numbers) { return PROCESS_CALL_IMS; }

    public final void notifyCapabilitiesStatusChanged(MmTelCapabilities capabilities) { }

    public final void notifyIncomingCall(ImsCallSessionImplBase session, Bundle bundle) { }
}
