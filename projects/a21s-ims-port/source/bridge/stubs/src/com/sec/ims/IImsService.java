package com.sec.ims;

import android.os.IBinder;
import android.os.IInterface;
import android.os.RemoteException;

/** Compile-only stub of the Samsung IImsService AIDL actually used by the bridge. */
public interface IImsService extends IInterface {
    boolean isRegisteredByPhoneId(int phoneId) throws RemoteException;
    boolean isVoLteEnabledByPhoneId(int phoneId) throws RemoteException;
    void enableVoLteByPhoneId(boolean enable, int phoneId) throws RemoteException;
    ImsRegistration[] getRegistrationInfoByPhoneId(int phoneId) throws RemoteException;
    String registerImsRegistrationListenerForSlot(IImsRegistrationListener listener, int phoneId)
            throws RemoteException;

    abstract class Stub extends android.os.Binder implements IImsService {
        public Stub() { }
        public static IImsService asInterface(IBinder obj) { return null; }
        @Override public IBinder asBinder() { return this; }
    }
}
