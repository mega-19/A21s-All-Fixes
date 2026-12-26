import java.lang.reflect.Method;

public final class ProbeMode {
    public static void main(String[] args) throws Exception {
        Class<?> as = Class.forName("android.media.AudioSystem");
        Method setMode = as.getMethod("setMode", int.class);
        Method getMode = as.getMethod("getMode");
        System.out.println("mode before=" + getMode.invoke(null));
        for (int m : new int[]{3, 2, 0}) {
            Object r = setMode.invoke(null, m);
            System.out.println("setMode(" + m + ") -> " + r + " now=" + getMode.invoke(null));
            System.out.flush();
            Thread.sleep(300);
        }
        System.out.println("PROBE_DONE");
        System.out.flush();
    }
}
