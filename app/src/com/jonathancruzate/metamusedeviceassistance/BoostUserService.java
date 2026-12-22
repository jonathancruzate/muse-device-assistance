package com.jonathancruzate.metamusedeviceassistance;

import android.content.Context;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

import java.lang.reflect.Method;

import rikka.shizuku.SystemServiceHelper;

/**
 * BoostUserService — v1.57.0: the Shizuku UserService half of the
 * optional boost tier (design: docs/v1.57.0-shizuku-boost-2026-12-22.md).
 *
 * Shizuku instantiates this class in a shell-identity process
 * (uid 2000 when Shizuku was started over wireless debugging) and
 * hands its binder to ShizukuBoost in the app process. The surface
 * is deliberately NARROW: five fixed verbs (ping, tap, swipe, key,
 * force-stop one package). There is no shell verb, no argv, no
 * reflection-by-name verb — a caller holding this binder can do
 * exactly what the allowlist in ShellAllowlist already permits,
 * nothing more. The package allowlist for force-stop is enforced
 * app-side in ShizukuBoost AND re-checked here, so this process
 * never trusts the caller.
 *
 * Hand-written Binder stub (the raw build has no AIDL step): the
 * descriptor + transaction codes below are the whole contract,
 * shared with ShizukuBoost through these constants.
 */
public class BoostUserService extends Binder {

    public static final String DESCRIPTOR =
            "com.jonathancruzate.metamusedeviceassistance.IBoostService";
    public static final int TX_PING = IBinder.FIRST_CALL_TRANSACTION;
    public static final int TX_TAP = IBinder.FIRST_CALL_TRANSACTION + 1;
    public static final int TX_SWIPE = IBinder.FIRST_CALL_TRANSACTION + 2;
    public static final int TX_KEY = IBinder.FIRST_CALL_TRANSACTION + 3;
    public static final int TX_FORCE_STOP = IBinder.FIRST_CALL_TRANSACTION + 4;
    /** Shizuku's reserved UserService destroy transaction. */
    private static final int TX_DESTROY = 16777114;

    /** Packages force-stop may ever name (mirrors ShizukuBoost). */
    static final String[] FORCE_STOP_ALLOWLIST = {
            "com.jonathancruzate.metamusebuds",
            "com.jonathancruzate.metamuseduo",
            "com.jonathancruzate.metamusetimeline",
    };

    @SuppressWarnings("unused")
    private final Context context;

    /** Shizuku instantiates with a Context constructor. */
    public BoostUserService(Context context) {
        this.context = context;
        attachInterface(null, DESCRIPTOR);
    }

    /** Called by Shizuku when the service is unbound for good. */
    public void destroy() {
        System.exit(0);
    }

    @Override
    protected boolean onTransact(int code, Parcel data, Parcel reply,
                                 int flags) throws RemoteException {
        if (code == TX_DESTROY) {
            destroy();
            return true;
        }
        if (code < TX_PING || code > TX_FORCE_STOP) {
            return super.onTransact(code, data, reply, flags);
        }
        data.enforceInterface(DESCRIPTOR);
        String detail;
        boolean ok;
        try {
            switch (code) {
                case TX_PING:
                    detail = "uid=" + android.os.Process.myUid()
                            + " pid=" + android.os.Process.myPid();
                    ok = true;
                    break;
                case TX_TAP: {
                    int x = data.readInt(), y = data.readInt();
                    detail = tap(x, y);
                    ok = detail == null;
                    if (ok) detail = "injected tap " + x + "," + y;
                    break;
                }
                case TX_SWIPE: {
                    int x1 = data.readInt(), y1 = data.readInt();
                    int x2 = data.readInt(), y2 = data.readInt();
                    int ms = data.readInt();
                    detail = swipe(x1, y1, x2, y2, ms);
                    ok = detail == null;
                    if (ok) detail = "injected swipe " + ms + "ms";
                    break;
                }
                case TX_KEY: {
                    int keyCode = data.readInt();
                    detail = key(keyCode);
                    ok = detail == null;
                    if (ok) detail = "injected key " + keyCode;
                    break;
                }
                case TX_FORCE_STOP: {
                    String pkg = data.readString();
                    detail = forceStop(pkg);
                    ok = detail == null;
                    if (ok) detail = "force-stopped " + pkg;
                    break;
                }
                default:
                    detail = "unknown verb";
                    ok = false;
            }
        } catch (Exception e) {
            ok = false;
            detail = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        if (reply != null) {
            reply.writeNoException();
            reply.writeInt(ok ? 1 : 0);
            reply.writeString(detail == null ? "" : detail);
        }
        return true;
    }

    // ---- input injection (shell identity holds INJECT_EVENTS) ----

    private Object inputManager;
    private Method injectMethod;

    private synchronized boolean ensureInput() {
        if (injectMethod != null) return true;
        // Route A: IInputManager system service binder.
        try {
            IBinder b = SystemServiceHelper.getSystemService("input");
            Class<?> stub = Class.forName("android.hardware.input.IInputManager$Stub");
            Method asInterface = stub.getMethod("asInterface", IBinder.class);
            Object mgr = asInterface.invoke(null, b);
            Method m = mgr.getClass().getMethod("injectInputEvent",
                    android.view.InputEvent.class, int.class);
            m.setAccessible(true);
            inputManager = mgr;
            injectMethod = m;
            return true;
        } catch (Exception ignored) {}
        // Route B: InputManager.getInstance() (hidden static).
        try {
            Class<?> cls = Class.forName("android.hardware.input.InputManager");
            Method getInstance = cls.getDeclaredMethod("getInstance");
            getInstance.setAccessible(true);
            Object mgr = getInstance.invoke(null);
            Method m = cls.getDeclaredMethod("injectInputEvent",
                    android.view.InputEvent.class, int.class);
            m.setAccessible(true);
            inputManager = mgr;
            injectMethod = m;
            return true;
        } catch (Exception ignored) {}
        return false;
    }

    private boolean inject(android.view.InputEvent ev, int mode) {
        if (!ensureInput()) return false;
        try {
            Object r = injectMethod.invoke(inputManager, ev, mode);
            return !(r instanceof Boolean) || (Boolean) r;
        } catch (Exception e) {
            return false;
        }
    }

    private static MotionEvent motion(long down, long at, int action, float x, float y) {
        MotionEvent ev = MotionEvent.obtain(down, at, action, x, y, 0);
        ev.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        return ev;
    }

    /** Null on success, typed reason otherwise. */
    private String tap(int x, int y) {
        long now = android.os.SystemClock.uptimeMillis();
        // Mode 1 = INJECT_INPUT_EVENT_MODE_WAIT_FOR_RESULT.
        boolean down = inject(motion(now, now, MotionEvent.ACTION_DOWN, x, y), 1);
        boolean up = inject(motion(now, now + 60, MotionEvent.ACTION_UP, x, y), 1);
        return (down && up) ? null : "inject_refused";
    }

    private String swipe(int x1, int y1, int x2, int y2, int ms) {
        if (ms < 50) ms = 50;
        if (ms > 2000) ms = 2000;
        long down = android.os.SystemClock.uptimeMillis();
        // Mode 0 = ASYNC for the stroke; the UP waits for result.
        if (!inject(motion(down, down, MotionEvent.ACTION_DOWN, x1, y1), 0)) {
            return "inject_refused";
        }
        int steps = Math.max(4, ms / 16);
        for (int i = 1; i < steps; i++) {
            float f = (float) i / steps;
            float x = x1 + (x2 - x1) * f;
            float y = y1 + (y2 - y1) * f;
            inject(motion(down, down + (long) (ms * f),
                    MotionEvent.ACTION_MOVE, x, y), 0);
            try { Thread.sleep(Math.max(1, ms / steps)); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        boolean up = inject(motion(down, down + ms, MotionEvent.ACTION_UP, x2, y2), 1);
        return up ? null : "inject_refused";
    }

    private String key(int keyCode) {
        long now = android.os.SystemClock.uptimeMillis();
        boolean down = inject(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0), 1);
        boolean up = inject(new KeyEvent(now, now + 40, KeyEvent.ACTION_UP, keyCode, 0), 1);
        return (down && up) ? null : "inject_refused";
    }

    // ---- force-stop (allowlisted packages only, re-checked here) ----

    private String forceStop(String pkg) {
        boolean allowed = false;
        for (String p : FORCE_STOP_ALLOWLIST) if (p.equals(pkg)) allowed = true;
        if (!allowed) return "package_not_allowlisted";
        try {
            IBinder b = SystemServiceHelper.getSystemService("activity");
            Class<?> stub = Class.forName("android.app.IActivityManager$Stub");
            Object am = stub.getMethod("asInterface", IBinder.class)
                    .invoke(null, b);
            Method m = am.getClass().getMethod("forceStopPackage",
                    String.class, int.class);
            m.setAccessible(true);
            m.invoke(am, pkg, 0);
            return null;
        } catch (Exception e) {
            return "force_stop_failed:" + e.getClass().getSimpleName();
        }
    }
}
