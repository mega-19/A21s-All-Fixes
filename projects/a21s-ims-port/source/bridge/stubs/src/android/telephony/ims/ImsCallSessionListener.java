package android.telephony.ims;

import android.telephony.ims.aidl.IImsCallSessionListener;
import android.telephony.ims.stub.ImsCallSessionImplBase;

/** Compile-only stub mirroring the API33 framework surface used by the bridge. */
public class ImsCallSessionListener {
    public ImsCallSessionListener(IImsCallSessionListener listener) { }

    public void callSessionInitiating(ImsCallProfile profile) { }
    public void callSessionInitiatingFailed(ImsReasonInfo reason) { }
    public void callSessionProgressing(ImsStreamMediaProfile mediaProfile) { }
    public void callSessionInitiated(ImsCallProfile profile) { }
    public void callSessionInitiatedFailed(ImsReasonInfo reason) { }
    public void callSessionTerminated(ImsReasonInfo reason) { }
    public void callSessionHeld(ImsCallProfile profile) { }
    public void callSessionHoldFailed(ImsReasonInfo reason) { }
    public void callSessionHoldReceived(ImsCallProfile profile) { }
    public void callSessionResumed(ImsCallProfile profile) { }
    public void callSessionResumeFailed(ImsReasonInfo reason) { }
    public void callSessionResumeReceived(ImsCallProfile profile) { }
    public void callSessionUpdated(ImsCallProfile profile) { }
    public void callSessionUpdateFailed(ImsReasonInfo reason) { }
    public void callSessionUpdateReceived(ImsCallProfile profile) { }
    public void callSessionMergeStarted(ImsCallSessionImplBase peer, ImsCallProfile profile) { }
    public void callSessionMergeComplete(ImsCallSessionImplBase peer) { }
    public void callSessionMergeFailed(ImsReasonInfo reason) { }
    public void callSessionUssdMessageReceived(int mode, String message) { }
    public void callSessionTtyModeReceived(int mode) { }
    public void callSessionMultipartyStateChanged(boolean multiparty) { }
    public void callSessionRttMessageReceived(String message) { }
}
