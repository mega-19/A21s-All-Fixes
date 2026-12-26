import java.io.File;
import java.io.FileDescriptor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * ImsdExec2 - A21s VoLTE project
 *
 * Purpose: start the stock Samsung imsd daemon so the Samsung IMS stack
 * (com.sec.imsservice) can negotiate IPsec SAs over PF_KEY.
 *
 * Why this exists:
 *   init never parses .rc files that a Magisk module drops into /system/etc/init,
 *   because Magisk mounts module files after init has already parsed its rc set.
 *   A normal ProcessBuilder/fork closes inherited fds, so imsd cannot get the
 *   socket via ANDROID_SOCKET_imsd (it fails with "Bad file descriptor").
 *
 * How it works:
 *   1. create an AF_UNIX socket and bind it to /dev/socket/imsd (LocalSocket.bind)
 *   2. clear FD_CLOEXEC on the socket fd
 *   3. chmod 0666 so the IMS stack (uid u0a172) can connect
 *   4. set ANDROID_SOCKET_imsd=<fd> exactly like init does
 *   5. Os.execv() replaces THIS process image with imsd, preserving the fd
 *      (no fork/close, so imsd gets a valid descriptor)
 *
 * Build (on a PC with Android build-tools d8):
 *   javac -source 11 -target 11 -d cls ImsdExec2.java
 *   jar cf exec2.jar -C cls ImsdExec2.class
 *   java -cp <d8.jar> com.android.tools.r8.D8 --min-api 33 --output out exec2.jar
 *
 * Run (as root / magisk):
 *   CLASSPATH=/path/to/classes.dex app_process /system/bin ImsdExec2 /dev/socket/imsd /system/bin/imsd
 */
public class ImsdExec2 {
    static void log(String s) { try { System.out.println("ImsdExec2: " + s); } catch (Throwable t) { } }
    public static void main(String[] a) {
        try { run(a); }
        catch (Throwable t) { t.printStackTrace(); log("FATAL " + t); }
    }

    static void run(String[] a) throws Exception {
        // Exempt hidden APIs (Os.execv / FileDescriptor.descriptor are hidden)
        try {
            Class<?> vmrc = Class.forName("dalvik.system.VMRuntime");
            Object vm = vmrc.getMethod("getRuntime").invoke(null);
            vmrc.getMethod("setHiddenApiExemptions", String[].class).invoke(vm, (Object) new String[] { "L" });
            log("hidden api exempt ok");
        } catch (Throwable t) { log("exempt fail " + t); }

        String sockPath = a.length > 0 ? a[0] : "/dev/socket/imsd";
        String imsdPath = a.length > 1 ? a[1] : "/system/bin/imsd";

        // 1) create AF_UNIX socket and bind to path
        new File(sockPath).delete();
        Class<?> osc = Class.forName("android.system.Os");
        Class<?> oscC = Class.forName("android.system.OsConstants");
        Class<?> lsaC = Class.forName("android.net.LocalSocketAddress");
        Class<?> nsC = Class.forName("android.net.LocalSocketAddress$Namespace");
        @SuppressWarnings({ "unchecked", "rawtypes" })
        Object fs = Enum.valueOf((Class<Enum>) nsC, "FILESYSTEM");
        Object addr = lsaC.getConstructor(String.class, nsC).newInstance(sockPath, fs);
        Class<?> lsC = Class.forName("android.net.LocalSocket");
        Object sock = lsC.getConstructor().newInstance();
        lsC.getMethod("bind", lsaC).invoke(sock, addr);
        FileDescriptor fd = (FileDescriptor) lsC.getMethod("getFileDescriptor").invoke(sock);
        if (!new File(sockPath).exists()) throw new RuntimeException("bind produced no socket");

        // 2) extract raw int fd from FileDescriptor.descriptor
        Field desc = FileDescriptor.class.getDeclaredField("descriptor");
        desc.setAccessible(true);
        int rawFd = desc.getInt(fd);

        // 3) clear FD_CLOEXEC so execv preserves it
        Method fcntlInt = osc.getMethod("fcntlInt", FileDescriptor.class, int.class, int.class);
        int F_SETFD = oscC.getField("F_SETFD").getInt(null);
        fcntlInt.invoke(null, fd, F_SETFD, 0);
        log("fd=" + rawFd + " cloexec cleared");

        // 4) chmod 0666 so the app (u0a172) can connect
        try { osc.getMethod("chmod", String.class, int.class).invoke(null, sockPath, 0666); } catch (Throwable t) { log("chmod fail " + t); }

        // 5) hand fd to imsd via ANDROID_SOCKET_imsd, exactly like init does
        osc.getMethod("setenv", String.class, String.class, boolean.class).invoke(null, "ANDROID_SOCKET_imsd", String.valueOf(rawFd), true);
        log("ANDROID_SOCKET_imsd=" + rawFd + " -> execv " + imsdPath);

        // 6) execv replaces this process image, preserving the fd (no fork/close)
        Method execv = null;
        for (Method m : osc.getMethods()) {
            if (m.getName().equals("execv") && m.getParameterCount() == 2) { execv = m; break; }
        }
        if (execv == null) {
            for (Method m : osc.getDeclaredMethods()) {
                if (m.getName().equals("execv") && m.getParameterCount() == 2) { m.setAccessible(true); execv = m; break; }
            }
        }
        if (execv == null) throw new RuntimeException("Os.execv not found");
        execv.invoke(null, imsdPath, new String[] { imsdPath });
        log("execv returned (unexpected)");
    }
}
