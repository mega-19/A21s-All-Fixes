package android.telephony.ims.feature;

import android.content.Context;
import android.os.IInterface;

/** Compile-only stub mirroring the API33 framework surface used by the bridge. */
public abstract class ImsFeature {
    public static final int CAPABILITY_ERROR_GENERIC = -1;
    public static final int CAPABILITY_SUCCESS = 0;
    public static final int FEATURE_EMERGENCY_MMTEL = 0;
    public static final int FEATURE_INVALID = -1;
    public static final int FEATURE_MAX = 3;
    public static final int FEATURE_MMTEL = 1;
    public static final int FEATURE_RCS = 2;
    public static final int STATE_INITIALIZING = 1;
    public static final int STATE_READY = 2;
    public static final int STATE_UNAVAILABLE = 0;

    protected Context mContext;
    protected final Object mLock = new Object();
    private int mState = 0;
    private int mSlotId = -1;

    public abstract void changeEnabledCapabilities(CapabilityChangeRequest capabilityChangeRequest,
            CapabilityCallbackProxy capabilityCallbackProxy);

    protected abstract IInterface getBinder();

    public abstract void onFeatureReady();

    public abstract void onFeatureRemoved();

    public abstract boolean queryCapabilityConfiguration(int capability, int radioTech);

    protected static class CapabilityCallbackProxy {
        public CapabilityCallbackProxy(Object callback) { }
        public void onChangeCapabilityConfigurationError(int capability, int radioTech, int reason) { }
    }

    public static class Capabilities {
        protected int mCapabilities;
        public Capabilities() { this.mCapabilities = 0; }
        protected Capabilities(int capabilities) { this.mCapabilities = capabilities; }
        public void addCapabilities(int capabilities) { this.mCapabilities |= capabilities; }
        public void removeCapabilities(int capabilities) { this.mCapabilities &= ~capabilities; }
        public boolean isCapable(int capability) { return (this.mCapabilities & capability) == capability; }
        public Capabilities copy() { return new Capabilities(this.mCapabilities); }
        public int getMask() { return this.mCapabilities; }
    }

    public void initialize(Context context, int slotId) {
        this.mContext = context;
        this.mSlotId = slotId;
    }

    public final int getSlotIndex() { return this.mSlotId; }

    public int getFeatureState() { return this.mState; }

    public final void setFeatureState(int state) { this.mState = state; }

    public Capabilities queryCapabilityStatus() { return new Capabilities(); }

    protected final void notifyCapabilitiesStatusChanged(Capabilities capabilities) { }
}
