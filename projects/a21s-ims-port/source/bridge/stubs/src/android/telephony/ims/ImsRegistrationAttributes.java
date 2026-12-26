package android.telephony.ims;

import java.util.Set;

/** Compile-only stub mirroring the API33 framework surface used by the bridge. */
public class ImsRegistrationAttributes {
    public static final class Builder {
        private final int mRegistrationTech;
        public Builder(int registrationTech) { this.mRegistrationTech = registrationTech; }
        public Builder setFeatureTags(Set<String> tags) { return this; }
        public ImsRegistrationAttributes build() { return new ImsRegistrationAttributes(); }
    }
    public ImsRegistrationAttributes() { }
}
