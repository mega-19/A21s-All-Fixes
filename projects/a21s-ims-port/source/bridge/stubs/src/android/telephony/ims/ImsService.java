package android.telephony.ims;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.telephony.ims.feature.MmTelFeature;
import android.telephony.ims.feature.RcsFeature;
import android.telephony.ims.stub.ImsFeatureConfiguration;
import android.telephony.ims.stub.ImsRegistrationImplBase;

/** Compile-only stub mirroring the API33 framework surface used by the bridge. */
public class ImsService extends Service {
    public static final String SERVICE_INTERFACE = "android.telephony.ims.ImsService";
    public static final long CAPABILITY_EMERGENCY_OVER_MMTEL = 1;
    public static final long CAPABILITY_SIP_DELEGATE_CREATION = 2;

    public ImsService() { }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    public MmTelFeature createMmTelFeature(int slotId) { return null; }

    public RcsFeature createRcsFeature(int slotId) { return null; }

    public ImsFeatureConfiguration querySupportedImsFeatures() {
        return new ImsFeatureConfiguration();
    }

    public ImsRegistrationImplBase getRegistrationForSubscription(int slotId, int featureType) {
        return new ImsRegistrationImplBase();
    }

    public void readyForFeatureCreation() { }

    public long getImsServiceCapabilities() { return 0; }
}
