package com.jonathancruzate.metamusedeviceassistance;

import android.content.Context;
import android.graphics.Rect;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.view.WindowManager;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * DuoPosture — v1.26: framework-only posture probe for the Surface
 * Duo wake ritual (design: docs/v1.26-duo-companion-2026-11-14.md).
 *
 * Why not Jetpack WindowManager (androidx.window FoldingFeature,
 * the surface-duo-sdk screenmanager-wm route)? This app builds
 * framework-only BY DESIGN and its build guard fails the dex if an
 * app class references androidx beyond annotations — vendoring
 * androidx.window would break a load-bearing invariant for one
 * sensor read. The framework offers equivalent signals:
 *
 *   1. HINGE ANGLE SENSOR (primary): Sensor.TYPE_HINGE_ANGLE
 *      (framework, API 30+) reports the hinge angle in degrees —
 *      ~0 closed, ~90 book/laptop, ~180 open flat. The Duo 1 has a
 *      physical hinge sensor; whether the DUO-DE GSI surfaces it
 *      through the sensors HAL is UNVERIFIED until the app runs on
 *      the device (the probe records which source answered, in the
 *      report, precisely so this can be calibrated from evidence).
 *   2. DISPLAY GEOMETRY (fallback): the maximum window bounds.
 *      One Duo panel is 1350x1800; both panels lit (open, whether
 *      spanned or panelled) present a long side of ~2700. A single
 *      lit panel presents ~1800. Orientation-agnostic by
 *      construction.
 *
 * If neither signal answers conclusively the probe returns
 * UNKNOWN and the ritual falls back to USER_PRESENT alone (the
 * ratified fallback) — it never guesses "flat" from nothing.
 *
 * probe() BLOCKS up to ~700 ms waiting for a hinge reading; call
 * it only from a background thread (DuoRitual's own).
 */
public final class DuoPosture {
    private DuoPosture() {}

    public static final int UNKNOWN = -1;
    public static final int NOT_OPEN = 0;   // a signal answered: not open flat
    public static final int OPEN_FLAT = 1;  // a signal answered: open flat

    /** One probe outcome: state + which signal answered + detail. */
    public static final class Reading {
        public final int state;
        public final String source;  // "hinge" | "geometry" | "none"
        public final String detail;  // human-readable evidence

        Reading(int state, String source, String detail) {
            this.state = state;
            this.source = source;
            this.detail = detail;
        }
    }

    /** Open-flat hinge threshold: a Duo laid flat reads ~180; a
     *  book posture reads ~90-120. 160 keeps laptop/book postures
     *  out while tolerating sensor slop and slightly-propped use. */
    private static final float FLAT_MIN_DEGREES = 160f;

    public static Reading probe(Context ctx) {
        Reading hinge = probeHinge(ctx);
        if (hinge != null) return hinge;
        Reading geo = probeGeometry(ctx);
        if (geo != null) return geo;
        return new Reading(UNKNOWN, "none", "no posture signal answered");
    }

    /** One-shot hinge read: register, take the first event (HALs
     *  deliver the current value on registration), unregister.
     *  Null when the sensor is absent or stays silent. */
    private static Reading probeHinge(Context ctx) {
        if (Build.VERSION.SDK_INT < 30) return null;
        try {
            SensorManager sm = (SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE);
            if (sm == null) return null;
            Sensor hinge = sm.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE);
            if (hinge == null) return null;
            final float[] value = new float[]{-1f};
            final CountDownLatch latch = new CountDownLatch(1);
            SensorEventListener l = new SensorEventListener() {
                @Override
                public void onSensorChanged(SensorEvent e) {
                    if (e.values != null && e.values.length > 0) {
                        value[0] = e.values[0];
                        latch.countDown();
                    }
                }

                @Override
                public void onAccuracyChanged(Sensor s, int accuracy) {}
            };
            if (!sm.registerListener(l, hinge, SensorManager.SENSOR_DELAY_NORMAL)) {
                return null;
            }
            try {
                latch.await(700, TimeUnit.MILLISECONDS);
            } catch (InterruptedException ignored) {}
            try { sm.unregisterListener(l); } catch (Exception ignored) {}
            if (value[0] < 0) return null;
            boolean flat = value[0] >= FLAT_MIN_DEGREES;
            return new Reading(flat ? OPEN_FLAT : NOT_OPEN, "hinge",
                    "hinge angle " + Math.round(value[0]) + " deg");
        } catch (Exception e) {
            return null;
        }
    }

    /** Display-geometry fallback: both panels lit vs one. Null
     *  when the bounds are somehow unreadable; a READING (possibly
     *  NOT_OPEN) whenever bounds exist, because a single lit panel
     *  is positive evidence the Duo is not open-flat-dual. */
    private static Reading probeGeometry(Context ctx) {
        try {
            if (Build.VERSION.SDK_INT < 30) return null;
            WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) return null;
            Rect b = wm.getMaximumWindowMetrics().getBounds();
            int lo = Math.min(b.width(), b.height());
            int hi = Math.max(b.width(), b.height());
            if (hi <= 0 || lo <= 0) return null;
            // Duo 1 panel: 1350x1800. Both panels: long side ~2700.
            boolean both = hi >= 2400 && lo >= 1600;
            return new Reading(both ? OPEN_FLAT : NOT_OPEN, "geometry",
                    "display bounds " + b.width() + "x" + b.height());
        } catch (Exception e) {
            return null;
        }
    }
}
