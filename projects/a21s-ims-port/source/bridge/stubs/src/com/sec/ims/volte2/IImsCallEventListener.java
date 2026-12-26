package com.sec.ims.volte2;

import android.os.IBinder;
import android.os.IInterface;
import android.os.RemoteException;
import com.sec.ims.volte2.data.ImsCallInfo;

/** Compile-only stub of the Samsung IImsCallEventListener AIDL. */
public interface IImsCallEventListener extends IInterface {
    void onCallEnded(ImsCallInfo imsCallInfo, int i) throws RemoteException;
    void onCallEstablished(ImsCallInfo imsCallInfo) throws RemoteException;
    void onCallHeld(ImsCallInfo imsCallInfo, boolean z, boolean z2) throws RemoteException;
    void onCallModified(ImsCallInfo imsCallInfo) throws RemoteException;
    void onCallModifyRequested(ImsCallInfo imsCallInfo, int i) throws RemoteException;
    void onCallResumed(ImsCallInfo imsCallInfo) throws RemoteException;
    void onCallRinging(ImsCallInfo imsCallInfo) throws RemoteException;
    void onCallRingingBack(ImsCallInfo imsCallInfo) throws RemoteException;
    void onCallStarted(ImsCallInfo imsCallInfo) throws RemoteException;
    void onCallTrying(ImsCallInfo imsCallInfo) throws RemoteException;
    void onConferenceParticipantAdded(ImsCallInfo imsCallInfo, String str) throws RemoteException;
    void onConferenceParticipantRemoved(ImsCallInfo imsCallInfo, String str) throws RemoteException;
    void onDedicatedBearerEvent(ImsCallInfo imsCallInfo, int i, int i2) throws RemoteException;
    void onIncomingCall(ImsCallInfo imsCallInfo, String str) throws RemoteException;
    void onIncomingPreAlerting(ImsCallInfo imsCallInfo, String str) throws RemoteException;
    void onRtpLossRateNoti(int i, float f, float f2, int i2) throws RemoteException;
    void onVideoAvailable(ImsCallInfo imsCallInfo) throws RemoteException;
    void onVideoHeld(ImsCallInfo imsCallInfo) throws RemoteException;
    void onVideoResumed(ImsCallInfo imsCallInfo) throws RemoteException;

    abstract class Stub extends android.os.Binder implements IImsCallEventListener {
        public Stub() { }
        public static IImsCallEventListener asInterface(IBinder obj) { return null; }
        @Override public IBinder asBinder() { return this; }
    }
}
