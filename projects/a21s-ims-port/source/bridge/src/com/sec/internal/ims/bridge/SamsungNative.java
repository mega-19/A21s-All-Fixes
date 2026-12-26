package com.sec.internal.ims.bridge;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.util.Log;
import com.sec.ims.IImsService;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;

/**
 * Reflective access to the running Samsung IMS stack (same process).
 * The bridge service runs inside com.sec.imsservice, so it can reach the
 * live VolteServiceModuleInternal instance through ImsRegistry and drive
 * calls through IVolteServiceInterface.makeCall exactly like the stock
 * framework ImsManager does on OneUI.
 */
public final class SamsungNative {
    private static final String TAG = "A21sImsBridge";
    private static final String REGISTRY = "com.sec.internal.ims.registry.ImsRegistry";
    private static final String IMS_URI = "com.sec.ims.util.ImsUri";
    private static final String CALL_SETUP_DATA =
            "com.sec.internal.ims.servicemodules.volte2.data.CallSetupData";
    private static final String VOLTE_SVC_INTF =
            "com.sec.internal.interfaces.ims.core.handler.IVolteServiceInterface";

    // slot -> {volteModule, volteSvcIntf, volteNotifier}
    private static final java.util.Map<Integer, Object[]> SLOTS = new java.util.concurrent.ConcurrentHashMap<>();
    private static IImsService iims;

    private SamsungNative() { }

    public static synchronized boolean attach(int slot) {
        if (SLOTS.containsKey(slot)) return true;
        try {
            Class<?> registry = Class.forName(REGISTRY);
            Object modulesObj = registry.getMethod("getAllServiceModules").invoke(null);
            if (!(modulesObj instanceof List)) return false;
            Object fallback = null;
            Object found = null;
            for (Object m : (List<?>) modulesObj) {
                if (m == null || !m.getClass().getName().contains("VolteServiceModule")) continue;
                if (fallback == null) fallback = m;
                if (phoneIdOf(m) == slot) { found = m; break; }
            }
            if (found == null) found = fallback;
            if (found == null) {
                Log.w(TAG, "Volte module not found yet (slot " + slot + ")");
                return false;
            }
            Object svc = getField(found, "mVolteSvcIntf");
            Object notif = getField(found, "mVolteNotifier");
            SLOTS.put(slot, new Object[]{found, svc, notif});
            Log.i(TAG, "attached slot " + slot + ": " + found.getClass().getName()
                    + " svcIntf=" + (svc != null) + " notifier=" + (notif != null));
            return svc != null;
        } catch (Throwable t) {
            Log.w(TAG, "attach failed: " + t);
            return false;
        }
    }

    private static int phoneIdOf(Object module) {
        try {
            Object r = module.getClass().getMethod("getPhoneId").invoke(module);
            if (r instanceof Number) return ((Number) r).intValue();
        } catch (Throwable ignored) { }
        Class<?> c = module.getClass();
        while (c != null) {
            for (Field f : c.getDeclaredFields()) {
                if (f.getType() == int.class
                        && f.getName().toLowerCase().contains("phoneid")) {
                    try {
                        f.setAccessible(true);
                        return f.getInt(module);
                    } catch (Throwable ignored) { }
                }
            }
            c = c.getSuperclass();
        }
        return -999;
    }

    private static Object volteModule(int slot) {
        Object[] s = SLOTS.get(slot);
        return s != null ? s[0] : null;
    }

    private static Object volteSvcIntf(int slot) {
        Object[] s = SLOTS.get(slot);
        return s != null ? s[1] : null;
    }

    private static Object volteNotifier(int slot) {
        Object[] s = SLOTS.get(slot);
        return s != null ? s[2] : null;
    }

    public static synchronized boolean hasNotifier(int slot) {
        return volteNotifier(slot) != null;
    }

    private static IImsService iims() {
        if (iims != null) return iims;
        try {
            Class<?> sm = Class.forName("android.os.ServiceManager");
            IBinder b = (IBinder) sm.getMethod("getService", String.class).invoke(null, "secims");
            iims = IImsService.Stub.asInterface(b);
            if (iims != null) Log.i(TAG, "secims binder via ServiceManager");
        } catch (Throwable t) {
            Log.w(TAG, "secims binder unavailable: " + t);
        }
        return iims;
    }

    private static boolean bindRequested;
    private static final ServiceConnection SAMSUNG_CONN = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            iims = IImsService.Stub.asInterface(service);
            Log.i(TAG, "secims binder via bindService: " + (iims != null));
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            iims = null;
            bindRequested = false;
        }
    };

    /** Bind the Samsung ImsService explicitly (creates it if needed) in this process. */
    public static synchronized boolean bindSamsungService(Context ctx) {
        if (iims() != null) return true;
        if (ctx == null || bindRequested) return iims != null;
        try {
            Intent intent = new Intent().setComponent(new ComponentName(
                    "com.sec.imsservice", "com.sec.internal.ims.imsservice.ImsService"));
            bindRequested = ctx.bindService(intent, SAMSUNG_CONN, Context.BIND_AUTO_CREATE);
            Log.i(TAG, "bindSamsungService requested=" + bindRequested);
        } catch (Throwable t) {
            Log.w(TAG, "bindSamsungService failed: " + t);
        }
        return iims != null;
    }

    public static boolean hasImsBinder() {
        return iims() != null;
    }

    public static boolean isRegistered(int slot) {
        try {
            IImsService s = iims();
            return s != null && s.isRegisteredByPhoneId(slot);
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isVoLteEnabled(int slot) {
        try {
            IImsService s = iims();
            return s != null && s.isVoLteEnabledByPhoneId(slot);
        } catch (Throwable t) {
            return false;
        }
    }

    public static void setVoLteEnabled(int slot, boolean enabled) {
        try {
            IImsService s = iims();
            if (s != null) s.enableVoLteByPhoneId(enabled, slot);
        } catch (Throwable t) {
            Log.w(TAG, "enableVoLteByPhoneId failed: " + t);
        }
    }

    private static int registrationHandle(int slot) {
        try {
            IImsService s = iims();
            if (s == null) return -1;
            com.sec.ims.ImsRegistration[] regs = s.getRegistrationInfoByPhoneId(slot);
            if (regs != null && regs.length > 0 && regs[0] != null) return regs[0].getHandle();
        } catch (Throwable t) {
            Log.w(TAG, "registrationHandle failed: " + t);
        }
        return -1;
    }

    /** Samsung CallProfile.mCallType values: 1 = voice, 2 = video. */
    private static int toSamsungCallType(int aospCallType) {
        // AOSP: VOICE_N_VIDEO=1, VOICE=2, VIDEO_N_VOICE=3, VT=4, VS=8...
        return (aospCallType == 1 || aospCallType == 3 || aospCallType == 4
                || aospCallType == 5 || aospCallType == 6 || aospCallType == 7
                || aospCallType == 8 || aospCallType == 9 || aospCallType == 10) ? 2 : 1;
    }

    private static Object makeImsUri(String number) throws Exception {
        Class<?> cls = Class.forName(IMS_URI);
        String tel = number.startsWith("tel:") ? number : "tel:" + number;
        try {
            return cls.getMethod("parse", String.class).invoke(null, tel);
        } catch (NoSuchMethodException e) {
            return cls.getConstructor(String.class).newInstance(tel);
        }
    }

    /**
     * Stock outgoing flow: build a Samsung CallProfile, create an
     * ImsCallSession through the module (registers it in the module session
     * map, so Resip events are routed back), then start() it. Returns
     * {sessionObject, internalCallId} or null. The internal call id is what
     * ImsCallInfo.getCallId() carries in call-event callbacks. Calling
     * IVolteServiceInterface.makeCall directly (previous version) created a
     * Resip session the module did not know ("onImsCallEvent: unknown
     * session"), so no call events ever reached this bridge.
     */
    public static Object[] makeOutgoingSession(int slot, String number,
            android.telephony.ims.ImsCallProfile aospProfile) {
        try {
            if (!attach(slot)) return null;
            int handle = registrationHandle(slot);
            if (handle < 0) {
                Log.w(TAG, "makeOutgoingSession: no registration handle slot " + slot);
                return null;
            }
            Object module = volteModule(slot);
            Class<?> profileCls = Class.forName("com.sec.ims.volte2.data.CallProfile");
            Object profile = null;
            // Preferred: Samsung's own AOSP->Sec converter (sets phoneId,
            // call type, CLI, media profile, composer data). It touches
            // SemSystemProperties, absent on this GSI, so fall back manually.
            try {
                Class<?> conv = Class.forName("com.sec.internal.google.DataTypeConvertor");
                Method m = conv.getMethod("convertToSecCallProfile", int.class,
                        android.telephony.ims.ImsCallProfile.class, boolean.class);
                android.telephony.ims.ImsCallProfile p = aospProfile;
                if (p == null) {
                    p = new android.telephony.ims.ImsCallProfile(
                            android.telephony.ims.ImsCallProfile.SERVICE_TYPE_NORMAL,
                            android.telephony.ims.ImsCallProfile.CALL_TYPE_VOICE);
                }
                profile = m.invoke(null, slot, p, false);
                Log.i(TAG, "convertToSecCallProfile ok: " + profile);
            } catch (Throwable t) {
                Log.w(TAG, "convertToSecCallProfile failed, manual profile: " + unwrap(t));
                profile = null;
            }
            if (profile == null) {
                int secType = toSamsungCallType(aospProfile != null
                        ? aospProfile.getCallType()
                        : android.telephony.ims.ImsCallProfile.CALL_TYPE_VOICE);
                profile = module.getClass().getMethod("createCallProfile", int.class, int.class)
                        .invoke(module, 1, secType);
                profileCls.getMethod("setPhoneId", int.class).invoke(profile, slot);
                profileCls.getMethod("setDirection", int.class).invoke(profile, 0); // DIRECTION_MO
                Object media = Class.forName("com.sec.ims.volte2.data.MediaProfile")
                        .getConstructor().newInstance();
                profileCls.getMethod("setMediaProfile",
                        Class.forName("com.sec.ims.volte2.data.MediaProfile"))
                        .invoke(profile, media);
            }
            Object session = module.getClass()
                    .getMethod("createSession", profileCls, int.class)
                    .invoke(module, profile, handle);
            if (session == null) {
                Log.w(TAG, "makeOutgoingSession: createSession returned null");
                return null;
            }
            Object r = session.getClass()
                    .getMethod("start", String.class, profileCls)
                    .invoke(session, number, profile);
            int callId = (r instanceof Number) ? ((Number) r).intValue() : -1;
            Log.i(TAG, "makeOutgoingSession slot=" + slot + " number=" + number
                    + " callId=" + callId + " session=" + session.getClass().getName());
            if (callId < 0) return null;
            return new Object[]{session, callId};
        } catch (Throwable t) {
            Log.w(TAG, "makeOutgoingSession failed: " + unwrap(t));
            return null;
        }
    }

    /** Starts an outgoing call through the stack handler; returns Samsung session id or -1. */
    public static int makeOutgoingCall(int slot, String number, int aospCallType) {
        try {
            if (!attach(slot)) return -1;
            int handle = registrationHandle(slot);
            if (handle < 0) {
                Log.w(TAG, "no registration handle for slot " + slot);
                return -1;
            }
            Object uri = makeImsUri(number);
            Class<?> csdCls = Class.forName(CALL_SETUP_DATA);
            Object data = csdCls.getConstructor(Class.forName(IMS_URI), String.class, int.class,
                    String.class).newInstance(uri, number, toSamsungCallType(aospCallType), null);
            HashMap<String, String> headers = new HashMap<>();
            Class<?> intfCls = Class.forName(VOLTE_SVC_INTF);
            Method m = intfCls.getMethod("makeCall", int.class, csdCls, HashMap.class, int.class);
            Object r = m.invoke(volteSvcIntf(slot), handle, data, headers, slot);
            int sid = (r instanceof Number) ? ((Number) r).intValue() : -1;
            Log.i(TAG, "makeCall slot=" + slot + " number=" + number + " -> sessionId=" + sid);
            return sid;
        } catch (Throwable t) {
            Log.w(TAG, "makeOutgoingCall failed: " + unwrap(t));
            return -1;
        }
    }

    public static Object getSession(int slot, int sessionId) {
        try {
            if (!attach(slot)) return null;
            Object mod = volteModule(slot);
            // Call-event ImsCallInfo.getCallId() is the internal call id, so
            // look up by call id first (getSession(int) keys by Resip sid).
            try {
                return mod.getClass().getMethod("getSessionByCallId", int.class)
                        .invoke(mod, sessionId);
            } catch (Throwable ignored) { }
            return mod.getClass().getMethod("getSession", int.class)
                    .invoke(mod, sessionId);
        } catch (Throwable t) {
            Log.w(TAG, "getSession failed: " + unwrap(t));
            return null;
        }
    }

    public static void registerCallListener(int slot, Object listener) {
        try {
            if (!attach(slot) || volteNotifier(slot) == null) return;
            Class<?> listenerCls = Class.forName("com.sec.ims.volte2.IImsCallEventListener");
            volteNotifier(slot).getClass()
                    .getMethod("registerForCallStateEvent", int.class, listenerCls)
                    .invoke(volteNotifier(slot), slot, listener);
        } catch (Throwable t) {
            Log.w(TAG, "registerForCallStateEvent failed: " + unwrap(t));
        }
    }

    public static String registerRegistrationListener(int slot,
            com.sec.ims.IImsRegistrationListener listener) {
        try {
            IImsService s = iims();
            if (s != null) return s.registerImsRegistrationListenerForSlot(listener, slot);
        } catch (Throwable t) {
            Log.w(TAG, "registerImsRegistrationListenerForSlot failed: " + t);
        }
        return null;
    }

    // ---- session object helpers (all reflective, in-process Samsung object) ----

    public static int sessionStateOrdinal(Object session) {
        try {
            Object r = session.getClass().getMethod("getCallStateOrdinal").invoke(session);
            return (r instanceof Number) ? ((Number) r).intValue() : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static Object sessionProfile(Object session) {
        try {
            return session.getClass().getMethod("getCallProfile").invoke(session);
        } catch (Throwable t) {
            return null;
        }
    }

    public static String profileStringField(Object profile, String getter, String field) {
        if (profile == null) return null;
        try {
            Object r = profile.getClass().getMethod(getter).invoke(profile);
            return r != null ? String.valueOf(r) : null;
        } catch (Throwable ignored) {
            Object v = getFieldLenient(profile, field);
            return v != null ? String.valueOf(v) : null;
        }
    }

    public static int profileIntField(Object profile, String getter, int def) {
        if (profile == null) return def;
        try {
            Object r = profile.getClass().getMethod(getter).invoke(profile);
            return (r instanceof Number) ? ((Number) r).intValue() : def;
        } catch (Throwable t) {
            return def;
        }
    }

    public static void sessionAccept(Object session) {
        try {
            Object profile = sessionProfile(session);
            if (profile != null) {
                session.getClass().getMethod("accept", profile.getClass()).invoke(session, profile);
            }
        } catch (Throwable t) {
            Log.w(TAG, "session accept failed: " + unwrap(t));
        }
    }

    public static void sessionReject(Object session, int reason) {
        invokeInt(session, "reject", reason);
    }

    public static void sessionTerminate(Object session, int reason) {
        invokeInt(session, "terminate", reason);
    }

    public static void sessionHold(Object session) {
        try {
            Object profile = sessionProfile(session);
            Object media = (profile != null)
                    ? profile.getClass().getMethod("getMediaProfile").invoke(profile) : null;
            session.getClass().getMethod("hold", media != null ? media.getClass()
                    : Class.forName("com.sec.ims.volte2.data.MediaProfile"))
                    .invoke(session, media);
        } catch (Throwable t) {
            Log.w(TAG, "session hold failed: " + unwrap(t));
        }
    }

    public static void sessionResume(Object session) {
        invokeNoArg(session, "resume");
    }

    public static void sessionStartDtmf(Object session, char c) {
        invokeInt(session, "startDtmf", (int) c);
    }

    public static void sessionStopDtmf(Object session) {
        invokeNoArg(session, "stopDtmf");
    }

    private static void invokeInt(Object target, String name, int arg) {
        try {
            target.getClass().getMethod(name, int.class).invoke(target, arg);
        } catch (Throwable t) {
            Log.w(TAG, name + " failed: " + unwrap(t));
        }
    }

    private static void invokeNoArg(Object target, String name) {
        try {
            target.getClass().getMethod(name).invoke(target);
        } catch (Throwable t) {
            Log.w(TAG, name + " failed: " + unwrap(t));
        }
    }

    static Object getField(Object obj, String name) {
        Object v = getFieldLenient(obj, name);
        return v;
    }

    static Object getFieldLenient(Object obj, String name) {
        Class<?> c = obj.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(obj);
            } catch (NoSuchFieldException e) {
                c = c.getSuperclass();
            } catch (Throwable t) {
                return null;
            }
        }
        return null;
    }

    static String unwrap(Throwable t) {
        while (t instanceof InvocationTargetException && t.getCause() != null) {
            t = t.getCause();
        }
        return String.valueOf(t);
    }
}
