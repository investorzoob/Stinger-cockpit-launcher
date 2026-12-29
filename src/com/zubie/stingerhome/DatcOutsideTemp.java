package com.zubie.stingerhome;

import android.content.Context;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.Parcelable;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Outside temperature from the Gen5W climate service.
 *
 * This Stinger firmware has no DATCManager.getAmbientTempF/C or getDatcStatus.
 * Live dumpsys still shows mAmbientTempC 15.0 / mAmbientTempF 59.0. Those values
 * arrive on:
 *  - DATCManager.addDATCListener → onDatcStatus(DatcStatus) with getAmbientTempF/C
 *  - DATCManager.addTemperatureListener → onOuterTempChanged(float, int)
 *  - IDATCListener.onDatcStatus / onTemperatureInformation (sent on registration)
 *
 * DATCListener and DATCTemperatureListener are classes on Gen5W, so a Proxy is
 * used only when the type is an interface. Otherwise a no-arg instance is
 * registered (DATCManager caches mDatcStatus) and an IDATCListener Binder
 * receives the same pushes, matching BcmDriveMode.
 *
 * Registration is dropped while CarPower is asleep and restored on wake.
 */
final class DatcOutsideTemp {
    private DatcOutsideTemp() { }

    static final String SVC = "com.hkmc.micom.datc";
    static final String IFACE = "com.hkmc.datc.IDATCService";
    static final String LISTENER = "com.hkmc.datc.IDATCListener";
    static final String STATUS = "com.hkmc.datc.DatcStatus";

    static volatile String status = "not tried yet";
    static volatile String via = "";
    static volatile long lastPushAt;
    static volatile int pushes;

    private static volatile Double fahrenheit;
    private static volatile boolean paused;
    private static Context app;
    private static Object manager;
    private static Object datcListener, tempListener;
    private static Class<?> datcListenerType, tempListenerType;
    private static IBinder registeredWith;
    private static Binder binderListener;
    private static Binder binderToken;
    private static int txRegister = -1, txUnregister = -1, txOnStatus = -1, txOnTemp = -1;
    private static Parcelable.Creator<?> statusCreator;
    private static long triedAt;

    static synchronized void init(Context c) {
        if (c != null) app = c.getApplicationContext();
    }

    /** Last listener reading in °F, or NaN. Registers while the car is awake. */
    static synchronized double poll(Object datcManager) {
        if (paused || CarPower.asleep) {
            unregister();
            status = "paused (car off)";
            return Double.NaN;
        }
        if (datcManager != null) manager = datcManager;
        ensureManager();
        ensureRegistered();
        readCachedStatus();
        Double v = fahrenheit;
        return v == null ? Double.NaN : v.doubleValue();
    }

    static synchronized void pause() {
        paused = true;
        unregister();
        status = "paused (car off)";
    }

    static synchronized void resume() {
        paused = false;
        triedAt = 0;
        status = "waking, re-registering DATC listeners";
    }

    static synchronized void stop() {
        paused = true;
        unregister();
        fahrenheit = null;
        via = "";
        status = "stopped";
    }

    private static void ensureManager() {
        if (manager != null || app == null) return;
        try {
            Class<?> vimCls = Class.forName("com.hkmc.VehicleInfoManager");
            Object vim = vimCls.getMethod("getInstance", Context.class).invoke(null, app);
            Object name = vimCls.getField("DATC_SERVICE").get(null);
            if (vim != null && name != null)
                manager = vimCls.getMethod("getService", String.class).invoke(vim, name);
        } catch (Throwable ignored) { }
        if (manager == null) {
            try { manager = Class.forName("com.hkmc.datc.DATCManager").getConstructor(Context.class).newInstance(app); }
            catch (Throwable ignored) { }
        }
    }

    private static void ensureRegistered() {
        IBinder live = serviceBinder();
        boolean binderOk = registeredWith != null && registeredWith.isBinderAlive()
                && (live == null || registeredWith == live);
        boolean managerOk = datcListener != null || tempListener != null;
        if (binderOk && managerOk && fahrenheit != null) return;
        long now = System.currentTimeMillis();
        if (triedAt != 0 && now - triedAt < 5000 && (binderOk || managerOk)) return;
        triedAt = now;
        registerManagerListeners();
        registerBinderListener(live);
        if (fahrenheit == null && (datcListener != null || tempListener != null || registeredWith != null))
            status = "DATC listeners registered, waiting for outside temp";
        else if (fahrenheit == null && status.startsWith("not tried"))
            status = "DATC listeners unavailable";
    }

    private static void registerManagerListeners() {
        if (manager == null) return;
        try {
            if (datcListener == null) {
                datcListenerType = Class.forName("com.hkmc.datc.DATCListener");
                datcListener = makeListener(datcListenerType, true);
                invokeAdd(manager, "addDATCListener", datcListenerType, datcListener);
            }
        } catch (Throwable t) {
            datcListener = null;
            status = "addDATCListener: " + VehicleSource.why(t);
        }
        try {
            if (tempListener == null) {
                tempListenerType = Class.forName("com.hkmc.datc.DATCTemperatureListener");
                tempListener = makeListener(tempListenerType, false);
                invokeAdd(manager, "addTemperatureListener", tempListenerType, tempListener);
            }
        } catch (Throwable t) {
            tempListener = null;
            if (datcListener == null) status = "addTemperatureListener: " + VehicleSource.why(t);
        }
    }

    private static Object makeListener(Class<?> type, final boolean datc) throws Exception {
        if (type.isInterface()) {
            return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, new InvocationHandler() {
                @Override public Object invoke(Object proxy, Method method, Object[] args) {
                    handleCallback(method.getName(), args);
                    return defaultValue(method.getReturnType());
                }
            });
        }
        // Gen5W DATCListener / DATCTemperatureListener are classes with empty methods.
        // Registering one still makes the service push; DATCManager keeps mDatcStatus.
        return type.getDeclaredConstructor().newInstance();
    }

    private static void invokeAdd(Object target, String name, Class<?> type, Object listener) throws Exception {
        target.getClass().getMethod(name, type).invoke(target, listener);
    }

    private static void invokeRemove(Object target, String name, Class<?> type, Object listener) {
        if (target == null || type == null || listener == null) return;
        try { target.getClass().getMethod(name, type).invoke(target, listener); }
        catch (Throwable ignored) { }
    }

    private static void registerBinderListener(IBinder svc) {
        if (svc == null) return;
        if (registeredWith == svc && binderListener != null) return;
        try {
            String desc = svc.getInterfaceDescriptor();
            if (desc != null && desc.length() > 0 && !IFACE.equals(desc)) {
                status = "DATC service has unexpected interface " + desc;
                return;
            }
            resolveTx();
            if (txRegister <= 0 || txOnStatus <= 0) {
                status = "DATC listener transaction codes missing";
                return;
            }
            if (statusCreator == null) {
                Class<?> st = Class.forName(STATUS);
                statusCreator = (Parcelable.Creator<?>) st.getField("CREATOR").get(null);
            }
            if (binderListener == null) binderListener = new Listener();
            if (binderToken == null) binderToken = new Binder();
            Parcel data = Parcel.obtain(), reply = Parcel.obtain();
            try {
                data.writeInterfaceToken(IFACE);
                data.writeStrongBinder(binderListener);
                data.writeStrongBinder(binderToken);
                if (!svc.transact(txRegister, data, reply, 0)) {
                    status = "registerDATCListener refused";
                    return;
                }
                reply.readException();
            } finally { data.recycle(); reply.recycle(); }
            registeredWith = svc;
        } catch (Throwable t) {
            status = "registerDATCListener: " + VehicleSource.why(t);
        }
    }

    private static void resolveTx() {
        if (txRegister > 0 && txOnStatus > 0) return;
        Integer r = BinderIo.resolveTx(IFACE, "registerDATCListener");
        Integer u = BinderIo.resolveTx(IFACE, "unregisterDATCListener");
        Integer s = BinderIo.resolveTx(LISTENER, "onDatcStatus");
        Integer t = BinderIo.resolveTx(LISTENER, "onTemperatureInformation");
        txRegister = r == null ? 1 : r.intValue();
        txUnregister = u == null ? -1 : u.intValue();
        txOnStatus = s == null ? 1 : s.intValue();
        txOnTemp = t == null ? -1 : t.intValue();
    }

    private static IBinder serviceBinder() {
        IBinder b = BinderIo.getBinder(SVC);
        if (b == null) b = BinderIo.getBinder("datc");
        return b;
    }

    private static void unregister() {
        invokeRemove(manager, "removeDATCListener", datcListenerType, datcListener);
        invokeRemove(manager, "removeTemperatureListener", tempListenerType, tempListener);
        datcListener = null;
        tempListener = null;
        IBinder svc = registeredWith;
        registeredWith = null;
        if (svc != null && svc.isBinderAlive() && binderListener != null && binderToken != null && txUnregister > 0) {
            Parcel data = Parcel.obtain(), reply = Parcel.obtain();
            try {
                data.writeInterfaceToken(IFACE);
                data.writeStrongBinder(binderListener);
                data.writeStrongBinder(binderToken);
                svc.transact(txUnregister, data, reply, 0);
                reply.readException();
            } catch (Throwable ignored) {
            } finally { data.recycle(); reply.recycle(); }
        }
    }

    private static void readCachedStatus() {
        if (manager == null) return;
        Object st = field(manager, "mDatcStatus");
        if (st != null) takeStatus(st, "DATCManager.mDatcStatus");
    }

    static void handleCallback(String name, Object[] args) {
        if (name == null || args == null) return;
        try {
            if ("onDatcStatus".equals(name) && args.length >= 1 && args[0] != null)
                takeStatus(args[0], "DATCListener.onDatcStatus");
            else if ("onOuterTempChanged".equals(name) && args.length >= 2)
                takeOuter(((Number) args[0]).floatValue(), ((Number) args[1]).intValue());
            else if ("onAllTemperatureChanged".equals(name) && args.length >= 12)
                takeAll(args);
            else if ("onTemperatureInformation".equals(name) && args.length >= 12)
                takeAll(args);
        } catch (Throwable ignored) { }
    }

    private static void takeOuter(float temp, int unit) {
        Double f = VehicleMath.outerTempF(temp, unit);
        if (f != null) accept(f.doubleValue(), temp, "DATCTemperatureListener.onOuterTempChanged");
    }

    private static void takeAll(Object[] args) {
        // p9-p12: outside °C, state C, °F, state F (0-based 8..11)
        float c = ((Number) args[8]).floatValue();
        int stateC = ((Number) args[9]).intValue();
        float f = ((Number) args[10]).floatValue();
        int stateF = ((Number) args[11]).intValue();
        Double out = VehicleMath.ambientF(Float.valueOf(f), Integer.valueOf(stateF),
                Float.valueOf(c), Integer.valueOf(stateC));
        if (out != null) accept(out.doubleValue(), f, "DATCTemperatureListener.onAllTemperatureChanged");
    }

    private static void takeStatus(Object st, String source) {
        try {
            Float f = floatCall(st, "getAmbientTempF");
            Float c = floatCall(st, "getAmbientTempC");
            Integer stateF = intCall(st, "getAmbientTempStateF");
            Integer stateC = intCall(st, "getAmbientTempStateC");
            Double out = VehicleMath.ambientF(f, stateF, c, stateC);
            if (out != null) accept(out.doubleValue(), f != null ? f.floatValue() : c.floatValue(), source);
            else status = source + ": ambient not usable (F=" + f + " stateF=" + stateF
                    + ", C=" + c + " stateC=" + stateC + ")";
        } catch (Throwable t) {
            status = source + ": " + VehicleSource.why(t);
        }
    }

    private static void accept(double f, float raw, String source) {
        fahrenheit = Double.valueOf(f);
        via = source;
        lastPushAt = System.currentTimeMillis();
        pushes++;
        status = source + " " + Math.round(f) + " °F";
    }

    private static Float floatCall(Object target, String name) {
        try {
            Object r = target.getClass().getMethod(name).invoke(target);
            return r instanceof Number ? Float.valueOf(((Number) r).floatValue()) : null;
        } catch (Throwable t) { return null; }
    }

    private static Integer intCall(Object target, String name) {
        try {
            Object r = target.getClass().getMethod(name).invoke(target);
            return r instanceof Number ? Integer.valueOf(((Number) r).intValue()) : null;
        } catch (Throwable t) { return null; }
    }

    private static Object field(Object target, String name) {
        Class<?> c = target.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (Throwable ignored) { }
            c = c.getSuperclass();
        }
        return null;
    }

    private static Object defaultValue(Class<?> t) {
        if (t == Void.TYPE || t == null) return null;
        if (t == Boolean.TYPE) return Boolean.FALSE;
        if (t == Integer.TYPE) return Integer.valueOf(0);
        if (t == Float.TYPE) return Float.valueOf(0f);
        if (t == Long.TYPE) return Long.valueOf(0L);
        if (t == Double.TYPE) return Double.valueOf(0d);
        return null;
    }

    /** Receives IDATCListener pushes, including the snapshot sent on registration. */
    private static final class Listener extends Binder {
        Listener() { attachInterface(null, LISTENER); }

        @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(LISTENER);
                return true;
            }
            try {
                if (code >= FIRST_CALL_TRANSACTION && code <= LAST_CALL_TRANSACTION) {
                    data.enforceInterface(LISTENER);
                    if (code == txOnStatus && statusCreator != null) {
                        if (data.readInt() != 0) {
                            Object st = statusCreator.createFromParcel(data);
                            if (st != null) takeStatus(st, "IDATCListener.onDatcStatus");
                        }
                    } else if (txOnTemp > 0 && code == txOnTemp) {
                        readTempParcel(data);
                    }
                    if (reply != null) reply.writeNoException();
                    return true;
                }
                return super.onTransact(code, data, reply, flags);
            } catch (Throwable t) {
                if (reply != null) try { reply.writeNoException(); } catch (Throwable ignored) { }
                return true;
            }
        }
    }

    /**
     * onTemperatureInformation / onAllTemperatureChanged: float/int pairs.
     * p1-p4 driver, p5-p8 passenger, p9-p12 outside C / stateC / F / stateF.
     */
    private static void readTempParcel(Parcel data) {
        if (data.dataAvail() < 48) return;
        // driver C/state, driver F/state, passenger C/state, passenger F/state
        for (int i = 0; i < 4; i++) { data.readFloat(); data.readInt(); }
        if (data.dataAvail() < 16) return;
        float c = data.readFloat();
        int stateC = data.readInt();
        float f = data.readFloat();
        int stateF = data.readInt();
        Double out = VehicleMath.ambientF(Float.valueOf(f), Integer.valueOf(stateF),
                Float.valueOf(c), Integer.valueOf(stateC));
        if (out != null) accept(out.doubleValue(), f, "IDATCListener.onTemperatureInformation");
    }
}
