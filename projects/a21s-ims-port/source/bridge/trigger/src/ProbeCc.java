import android.os.IBinder;
import java.lang.reflect.Method;

public final class ProbeCc {
    public static void main(String[] args) throws Exception {
        Class<?> sm = Class.forName("android.os.ServiceManager");
        IBinder b = (IBinder) sm.getMethod("getService", String.class).invoke(null, "phone");
        System.out.println("binder=" + b);
        Class<?> stub = Class.forName("com.android.internal.telephony.ITelephony$Stub");
        Method as = stub.getMethod("asInterface", IBinder.class);
        Object tel = as.invoke(null, b);
        System.out.println("itelephony=" + (tel != null ? tel.getClass().getName() : "null"));
        Method m = null;
        for (Method mm : tel.getClass().getMethods()) {
            if (mm.getName().equals("checkCallControl")) { m = mm; break; }
        }
        System.out.println("method=" + m);
        String[] nums = {"808", "111", "01001234567", "+201001234567", "01012345678"};
        for (String n : nums) {
            try {
                Object r = (m != null && m.getParameterCount() == 1)
                        ? m.invoke(tel, n) : "skip-arity";
                System.out.println("CC " + n + " -> " + r);
            } catch (Throwable t) {
                System.out.println("CC " + n + " -> ERR " + t);
            }
            System.out.flush();
        }
        System.out.println("PROBE_DONE");
        System.out.flush();
    }
}
