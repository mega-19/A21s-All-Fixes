package android.telephony.ims.feature;

import android.os.IInterface;

/** Compile-only stub (bridge does not implement RCS). */
public class RcsFeature extends ImsFeature {
    public RcsFeature() { super(); }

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
}
