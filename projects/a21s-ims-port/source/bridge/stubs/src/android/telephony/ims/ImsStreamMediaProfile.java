package android.telephony.ims;

/** Compile-only stub mirroring the API33 framework surface used by the bridge. */
public class ImsStreamMediaProfile {
    public static final int DIRECTION_INACTIVE = 0;
    public static final int DIRECTION_INVALID = -1;
    public static final int DIRECTION_RECEIVE = 1;
    public static final int DIRECTION_SEND = 2;
    public static final int DIRECTION_SEND_RECEIVE = 3;

    private int mAudioDirection = DIRECTION_SEND_RECEIVE;
    private int mVideoDirection = DIRECTION_INACTIVE;

    public ImsStreamMediaProfile() { }

    public ImsStreamMediaProfile(int audioDirection, int videoDirection) {
        this.mAudioDirection = audioDirection;
        this.mVideoDirection = videoDirection;
    }

    public int getAudioDirection() { return mAudioDirection; }
    public void setAudioDirection(int direction) { this.mAudioDirection = direction; }
    public int getVideoDirection() { return mVideoDirection; }
    public void setVideoDirection(int direction) { this.mVideoDirection = direction; }
}
