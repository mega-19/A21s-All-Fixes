package android.telephony.ims.stub;

import android.os.Message;
import android.telephony.ims.ImsCallProfile;
import android.telephony.ims.ImsCallSessionListener;
import android.telephony.ims.ImsStreamMediaProfile;
import android.telephony.ims.RtpHeaderExtension;
import java.util.Set;

/** Compile-only stub mirroring the API33 framework surface used by the bridge. */
public class ImsCallSessionImplBase implements AutoCloseable {
    public static class State {
        public static final int ESTABLISHED = 4;
        public static final int ESTABLISHING = 3;
        public static final int IDLE = 0;
        public static final int INITIATED = 1;
        public static final int INVALID = -1;
        public static final int NEGOTIATING = 2;
        public static final int REESTABLISHING = 6;
        public static final int RENEGOTIATING = 5;
        public static final int TERMINATED = 8;
        public static final int TERMINATING = 7;
        private State() { }
    }

    public ImsCallSessionImplBase() { }

    public void setListener(ImsCallSessionListener listener) { }

    @Override
    public void close() { }

    public String getCallId() { return null; }
    public ImsCallProfile getCallProfile() { return null; }
    public ImsCallProfile getLocalCallProfile() { return null; }
    public ImsCallProfile getRemoteCallProfile() { return null; }
    public String getProperty(String property) { return null; }
    public int getState() { return State.IDLE; }
    public boolean isInCall() { return false; }
    public void setMute(boolean muted) { }
    public void start(String number, ImsCallProfile profile) { }
    public void startConference(String[] numbers, ImsCallProfile profile) { }
    public void accept(int callType, ImsStreamMediaProfile profile) { }
    public void deflect(String number) { }
    public void reject(int reason) { }
    public void transfer(String number, boolean isConf) { }
    public void transfer(ImsCallSessionImplBase peer) { }
    public void terminate(int reason) { }
    public void hold(ImsStreamMediaProfile profile) { }
    public void resume(ImsStreamMediaProfile profile) { }
    public void merge() { }
    public void update(int callType, ImsStreamMediaProfile profile) { }
    public void extendToConference(String[] numbers) { }
    public void inviteParticipants(String[] numbers) { }
    public void removeParticipants(String[] numbers) { }
    public void sendDtmf(char c, Message msg) { }
    public void startDtmf(char c) { }
    public void stopDtmf() { }
    public void sendUssd(String ussd) { }
    public boolean isMultiparty() { return false; }
    public void sendRttModifyRequest(ImsCallProfile profile) { }
    public void sendRttModifyResponse(boolean response) { }
    public void sendRttMessage(String message) { }
    public void sendRtpHeaderExtensions(Set<RtpHeaderExtension> extensions) { }
}
