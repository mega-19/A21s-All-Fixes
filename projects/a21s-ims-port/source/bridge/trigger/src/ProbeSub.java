import android.os.IBinder;
import java.lang.reflect.Method;

public final class ProbeSub {
    public static void main(String[] args) throws Exception {
        Class<?> sm = Class.forName("android.os.ServiceManager");
        IBinder b = (IBinder) sm.getMethod("getService", String.class).invoke(null, "isub");
        Class<?> stub = Class.forName("com.android.internal.telephony.ISub$Stub");
        Object isub = stub.getMethod("asInterface", IBinder.class).invoke(null, b);
        Method get = isub.getClass().getMethod("getDefaultVoiceSubId");
        Method set = isub.getClass().getMethod("setDefaultVoiceSubId", int.class);
        System.out.println("defaultVoiceSubId before=" + get.invoke(isub));
        if (args.length > 0 && args[0].startsWith("set")) {
            int v = Integer.parseInt(args[0].substring(3));
            set.invoke(isub, v);
            System.out.println("set -> " + v);
        }
        System.out.println("defaultVoiceSubId after=" + get.invoke(isub));
        System.out.println("PROBE_DONE");
        System.out.flush();
    }
}
