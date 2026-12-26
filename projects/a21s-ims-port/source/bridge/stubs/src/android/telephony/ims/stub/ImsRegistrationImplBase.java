package android.telephony.ims.stub;

import android.telephony.ims.ImsReasonInfo;
import android.telephony.ims.ImsRegistrationAttributes;

/** Compile-only stub mirroring the API33 framework surface used by the bridge. */
public class ImsRegistrationImplBase {
    public static final int REGISTRATION_TECH_CROSS_SIM = 2;
    public static final int REGISTRATION_TECH_IWLAN = 1;
    public static final int REGISTRATION_TECH_LTE = 0;
    public static final int REGISTRATION_TECH_MAX = 4;
    public static final int REGISTRATION_TECH_NONE = -1;
    public static final int REGISTRATION_TECH_NR = 3;

    public ImsRegistrationImplBase() { }

    public final void onRegistered(int registrationTech) { }

    public final void onRegistered(ImsRegistrationAttributes attributes) { }

    public final void onRegistering(int registrationTech) { }

    public final void onRegistering(ImsRegistrationAttributes attributes) { }

    public final void onDeregistered(ImsReasonInfo reasonInfo) { }

    public void triggerFullNetworkRegistration(int registrationTech, String capabilities) { }

    public void updateSipDelegateRegistration() { }
}
