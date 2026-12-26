package android.telephony.ims.feature;

import java.util.List;

/** Compile-only stub mirroring the API33 framework surface used by the bridge. */
public class CapabilityChangeRequest {
    public CapabilityChangeRequest() { }

    public static class CapabilityPair {
        private final int mCapability;
        private final int mRadioTech;
        public CapabilityPair(int capability, int radioTech) {
            this.mCapability = capability;
            this.mRadioTech = radioTech;
        }
        public int getCapability() { return mCapability; }
        public int getRadioTech() { return mRadioTech; }
    }

    public void addCapabilitiesToEnableForTech(int capability, int radioTech) { }
    public void addCapabilitiesToDisableForTech(int capability, int radioTech) { }
    public List<CapabilityPair> getCapabilitiesToEnable() { return null; }
    public List<CapabilityPair> getCapabilitiesToDisable() { return null; }
}
