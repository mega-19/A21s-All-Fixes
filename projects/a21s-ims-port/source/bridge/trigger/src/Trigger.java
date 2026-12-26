import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;

public final class Trigger {
    private static Object svc;

    private static void p(String s) {
        System.out.println(s);
        System.out.flush();
    }

    public static void main(String[] args) throws Exception {
        Object thread = Class.forName("android.app.ActivityThread")
                .getMethod("systemMain").invoke(null);
        Context ctx = (Context) thread.getClass()
                .getMethod("getSystemContext").invoke(thread);
        p("ctx = " + ctx);

        // Fallback fast path via ServiceManager (usually unavailable on GSI port).
        svc = tryServiceManager();
        if (svc == null) {
            Class<?> stub = Class.forName("com.sec.ims.IImsService$Stub");
            Method asInterface = stub.getMethod("asInterface", IBinder.class);
            CountDownLatch latch = new CountDownLatch(1);
            ServiceConnection conn = new ServiceConnection() {
                @Override public void onServiceConnected(ComponentName name, IBinder service) {
                    try {
                        svc = asInterface.invoke(null, service);
                    } catch (Throwable t) {
                        p("asInterface failed: " + t);
                    }
                    latch.countDown();
                }
                @Override public void onServiceDisconnected(ComponentName name) { }
            };
            Intent intent = new Intent().setComponent(new ComponentName(
                    "com.sec.imsservice", "com.sec.internal.ims.imsservice.ImsService"));
            boolean ok = ctx.bindService(intent, conn, Context.BIND_AUTO_CREATE);
            p("bindService requested = " + ok);
            latch.await(15, TimeUnit.SECONDS);
        }
        p("secims svc = " + svc);
        if (svc == null) {
            p("TRIGGER_NO_BINDER");
            System.exit(2);
        }
        printCall(svc, "isRegisteredByPhoneId", 0);
        printCall(svc, "isVoLteEnabledByPhoneId", 0);
        printCall(svc, "isImsEnabledByPhoneId", 0);
        try {
            Object regs = svc.getClass().getMethod("getRegistrationInfoByPhoneId", int.class)
                    .invoke(svc, 0);
            p("getRegistrationInfoByPhoneId(0) = " + regs);
            if (regs != null && regs.getClass().isArray()) {
                int n = Array.getLength(regs);
                for (int i = 0; i < n; i++) {
                    Object r = Array.get(regs, i);
                    p("  reg[" + i + "] = " + r);
                    if (r != null) {
                        printObj(r, "getHandle");
                        printObj(r, "getPhoneId");
                        printObj(r, "getServices");
                    }
                }
            }
        } catch (Throwable t) {
            p("getRegistrationInfoByPhoneId failed: " + t);
        }
        try {
            svc.getClass().getMethod("dump").invoke(svc);
            p("dump() invoked");
        } catch (Throwable t) {
            p("dump() failed: " + t);
        }
        try {
            svc.getClass().getMethod("enableVoLteByPhoneId", boolean.class, int.class)
                    .invoke(svc, true, 0);
            p("enableVoLteByPhoneId(true,0) invoked");
        } catch (Throwable t) {
            p("enableVoLteByPhoneId failed: " + t);
        }
        try {
            svc.getClass().getMethod("sendTryRegisterByPhoneId", int.class).invoke(svc, 0);
            p("sendTryRegisterByPhoneId(0) invoked");
        } catch (Throwable t) {
            p("sendTryRegisterByPhoneId failed: " + t);
        }
        printCall(svc, "isRegisteredByPhoneId", 0);
        p("TRIGGER_DONE");
        System.exit(0);
    }

    private static Object tryServiceManager() {
        try {
            Class<?> sm = Class.forName("android.os.ServiceManager");
            Object b = sm.getMethod("getService", String.class).invoke(null, "secims");
            p("ServiceManager secims binder = " + b);
            if (b == null) return null;
            Class<?> stub = Class.forName("com.sec.ims.IImsService$Stub");
            return stub.getMethod("asInterface", IBinder.class).invoke(null, b);
        } catch (Throwable t) {
            p("tryServiceManager failed: " + t);
            return null;
        }
    }

    private static void printCall(Object svc, String method, int arg) {
        try {
            Object r = svc.getClass().getMethod(method, int.class).invoke(svc, arg);
            p(method + "(" + arg + ") = " + r);
        } catch (Throwable t) {
            p(method + " failed: " + t);
        }
    }

    private static void printObj(Object o, String method) {
        try {
            Object r = o.getClass().getMethod(method).invoke(o);
            p("    " + method + "() = " + r);
        } catch (Throwable t) {
            p("    " + method + " failed: " + t);
        }
    }
}
