package android.telephony.ims;

import android.os.Bundle;

/** Compile-only stub mirroring the API33 framework surface used by the bridge. */
public class ImsCallProfile {
    public static final int CALL_TYPE_VIDEO_N_VOICE = 3;
    public static final int CALL_TYPE_VOICE = 2;
    public static final int CALL_TYPE_VOICE_N_VIDEO = 1;
    public static final int CALL_TYPE_VS = 8;
    public static final int CALL_TYPE_VS_RX = 10;
    public static final int CALL_TYPE_VS_TX = 9;
    public static final int CALL_TYPE_VT = 4;
    public static final int CALL_TYPE_VT_NODIR = 7;
    public static final int CALL_TYPE_VT_RX = 6;
    public static final int CALL_TYPE_VT_TX = 5;
    public static final String EXTRA_OI = "oi";
    public static final int SERVICE_TYPE_EMERGENCY = 2;
    public static final int SERVICE_TYPE_NONE = 0;
    public static final int SERVICE_TYPE_NORMAL = 1;

    public Bundle mCallExtras;
    public int mCallType;
    public ImsStreamMediaProfile mMediaProfile;
    public int mServiceType;

    public ImsCallProfile() { }

    public ImsCallProfile(int serviceType, int callType) {
        this.mServiceType = serviceType;
        this.mCallType = callType;
    }

    public int getCallType() { return mCallType; }
    public int getServiceType() { return mServiceType; }
    public ImsStreamMediaProfile getMediaProfile() { return mMediaProfile; }
    public Bundle getCallExtras() { return mCallExtras; }

    public void setCallExtra(String key, String value) {
        if (mCallExtras == null) mCallExtras = new Bundle();
        mCallExtras.putString(key, value);
    }

    public void setCallExtraInt(String key, int value) {
        if (mCallExtras == null) mCallExtras = new Bundle();
        mCallExtras.putInt(key, value);
    }
}
