package com.sec.internal.ims.bridge;

import android.telephony.ims.ImsService;
import android.telephony.ims.feature.ImsFeature;
import android.telephony.ims.feature.MmTelFeature;
import android.telephony.ims.stub.ImsFeatureConfiguration;
import android.telephony.ims.stub.ImsRegistrationImplBase;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

/**
 * AOSP IMS entry point living inside com.sec.imsservice. AOSP binds this
 * service (manifest intent-filter android.telephony.ims.ImsService) instead
 * of the stock Samsung ImsService, whose binder speaks only Samsung's own
 * IImsService AIDL. Capabilities, registration and calls are delegated to
 * the live Samsung stack in the same process.
 */
public final class AospImsService extends ImsService {
    private static final String TAG = "A21sImsBridge";
    private final Map<Integer, BridgeRegistration> registrations = new ConcurrentHashMap<>();
    private final Map<Integer, BridgeMmTelFeature> features = new ConcurrentHashMap<>();

    public AospImsService() {
        android.util.Log.i(TAG, "AospImsService ctor");
    }

    BridgeRegistration registrationFor(int slotId) {
        return registrations.computeIfAbsent(slotId, s -> new BridgeRegistration());
    }

    @Override
    public MmTelFeature createMmTelFeature(int slotId) {
        android.util.Log.i(TAG, "createMmTelFeature slot=" + slotId);
        MmTelFeature f = features.computeIfAbsent(slotId, s -> new BridgeMmTelFeature(this));
        android.util.Log.i(TAG, "createMmTelFeature -> " + f.getClass().getName());
        return f;
    }

    @Override
    public ImsFeatureConfiguration querySupportedImsFeatures() {
        return new ImsFeatureConfiguration.Builder()
                .addFeature(0, ImsFeature.FEATURE_MMTEL)
                .addFeature(1, ImsFeature.FEATURE_MMTEL)
                .build();
    }

    @Override
    public ImsRegistrationImplBase getRegistrationForSubscription(int slotId, int featureType) {
        if (featureType == ImsFeature.FEATURE_MMTEL) {
            return registrationFor(slotId);
        }
        return new BridgeRegistration();
    }
}
