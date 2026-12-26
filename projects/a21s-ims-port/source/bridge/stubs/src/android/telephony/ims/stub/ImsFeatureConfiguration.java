package android.telephony.ims.stub;

/** Compile-only stub mirroring the API33 framework surface used by the bridge. */
public class ImsFeatureConfiguration {
    public ImsFeatureConfiguration() { }

    private void addFeature(int slotId, int featureType) { }

    public static class Builder {
        private final ImsFeatureConfiguration mConfig = new ImsFeatureConfiguration();
        public Builder addFeature(int slotId, int featureType) {
            this.mConfig.addFeature(slotId, featureType);
            return this;
        }
        public ImsFeatureConfiguration build() { return this.mConfig; }
    }
}
