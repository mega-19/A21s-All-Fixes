package com.sec.ims;

import android.os.IBinder;
import android.os.IInterface;
import android.os.RemoteException;

/** Compile-only stub of the Samsung IImsRegistrationListener AIDL. */
public interface IImsRegistrationListener extends IInterface {
    void onRegistered(ImsRegistration reg) throws RemoteException;
    void onDeregistered(ImsRegistration reg, ImsRegistrationError registrationError)
            throws RemoteException;

    abstract class Stub extends android.os.Binder implements IImsRegistrationListener {
        public Stub() { }
        public static IImsRegistrationListener asInterface(IBinder obj) { return null; }
        @Override public IBinder asBinder() { return this; }
    }
}
