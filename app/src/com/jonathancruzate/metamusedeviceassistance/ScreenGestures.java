package com.jonathancruzate.metamusedeviceassistance;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.DisplayMetrics;

import java.io.ByteArrayOutputStream;

/**
 * ScreenGestures - the v1.25 screen-sharing module's hands and
 * snapshot eyes, as one static facade over VoiceAccessibilityService
 * (the app's already-granted accessibility service; design:
 * docs/v1.25-screen-sharing-design-2026-11-13.md).
 *
 * Coordinates arriving from any lane are NORMALIZED 0..1000 on both
 * axes (the visual-grounding convention) and scaled here to real
 * pixels from the live display metrics, so a caller never needs the
 * phone's resolution and a fold/rotate change cannot strand a tap.
 *
 * Every method fails typed (a String reason or null bitmap), never
 * throws: callers (ScreenRouter on the bridge thread, the capture
 * service's input pump) turn the reason into a command result /
 * BridgeLog line. The accessibility service does nothing at all
 * unless one of these is called - no new always-on behavior.
 *
 * v1.58.0: takeover overlay hooks run BEFORE and DURING dispatch on
 * both lanes (Shizuku boost first when active, accessibility fallback):
 * the cursor glides to the target (bounded wait), presses/drags in
 * sync with contact, and fails soft if any visual step or input fails.
 * Snapshots suppress the overlay around capture so Muse sees the app
 * cleanly without border, label, or cursor.
 */
public final class ScreenGestures {
    private ScreenGestures() {}

    /** Max long edge for a snapshot JPEG (streams run smaller: the
     *  capture service scales to 720). */
    public static final int SHOT_MAX_EDGE = 1080;
    public static final int SHOT_QUALITY = 68;

    /** v1.57.0: which lane ran the last input verb ("shizuku" |
     *  "accessibility"), so command results name their lane. */
    public static volatile String lastLane = "accessibility";

    public static VoiceAccessibilityService service() {
        return VoiceAccessibilityService.instance;
    }

    public static boolean accessibilityRunning() {
        return VoiceAccessibilityService.instance != null;
    }

    /** Display size in pixels from the service context (falls back
     *  to the app context's metrics). Returns {w, h} or null. */
    public static int[] displaySize(Context ctx) {
        try {
            Context c = VoiceAccessibilityService.instance != null
                    ? VoiceAccessibilityService.instance : ctx;
            DisplayMetrics dm = c.getResources().getDisplayMetrics();
            if (dm.widthPixels > 0 && dm.heightPixels > 0) {
                return new int[]{dm.widthPixels, dm.heightPixels};
            }
        } catch (Exception ignored) {}
        return null;
    }

    /** Normalized 0..1000 -> pixel, clamped inside the display. */
    static int toPx(int norm, int size) {
        if (size <= 1) return 0;
        int px = (int) Math.round(norm / 1000.0 * (size - 1));
        if (px < 0) px = 0;
        if (px > size - 1) px = size - 1;
        return px;
    }

    /** One tap at normalized coords. Returns null on success. */
    public static String tap(Context ctx, int nx, int ny) {
        int[] d = displaySize(ctx);
        if (d == null) return "no_display_metrics";
        int px = toPx(nx, d[0]), py = toPx(ny, d[1]);
        boolean boost = ShizukuBoost.boostOn(ctx);
        VoiceAccessibilityService s = service();
        if (!boost && s == null) return "accessibility_not_running";

        boolean fresh = TakeoverUi.beginInputAndGlide(ctx, "tap", px, py);
        boolean ok = false;
        try {
            // v1.57.0 tier 2 first: shell-identity injection when the
            // Shizuku boost is on; any failure falls back to tier 0.
            if (boost) {
                TakeoverUi.onTapDown(px, py, 60L);
                if (ShizukuBoost.tapPx(ctx, px, py) == null) {
                    lastLane = "shizuku";
                    ok = true;
                    return null;
                }
                if (s == null) return "accessibility_not_running";
            }
            lastLane = "accessibility";
            TakeoverUi.onTapDown(px, py, 60L);
            String err = s.screenTapPx(px, py);
            if (err == null) ok = true;
            return err;
        } finally {
            TakeoverUi.finishInput(ctx, ok, fresh);
        }
    }

    /** One stroke between normalized coords. Returns null on success. */
    public static String swipe(Context ctx, int nx1, int ny1, int nx2, int ny2, int ms) {
        int[] d = displaySize(ctx);
        if (d == null) return "no_display_metrics";
        int x1 = toPx(nx1, d[0]), y1 = toPx(ny1, d[1]);
        int x2 = toPx(nx2, d[0]), y2 = toPx(ny2, d[1]);
        boolean boost = ShizukuBoost.boostOn(ctx);
        VoiceAccessibilityService s = service();
        if (!boost && s == null) return "accessibility_not_running";

        boolean fresh = TakeoverUi.beginSwipeAndGlide(ctx, x1, y1, x2, y2);
        boolean ok = false;
        try {
            if (boost) {
                TakeoverUi.onSwipeStart(x1, y1, x2, y2, ms);
                if (ShizukuBoost.swipePx(ctx, x1, y1, x2, y2, ms) == null) {
                    lastLane = "shizuku";
                    ok = true;
                    return null;
                }
                if (s == null) return "accessibility_not_running";
            }
            lastLane = "accessibility";
            TakeoverUi.onSwipeStart(x1, y1, x2, y2, ms);
            String err = s.screenSwipePx(x1, y1, x2, y2, ms);
            if (err == null) ok = true;
            return err;
        } finally {
            TakeoverUi.finishInput(ctx, ok, fresh);
        }
    }

    /** A global action by wire name (gate-validated vocabulary).
     *  Returns null on success. Border + label only, no fake cursor point. */
    public static String key(Context ctx, String name) {
        boolean boost = ShizukuBoost.boostOn(ctx);
        VoiceAccessibilityService s = service();
        if (!boost && s == null) return "accessibility_not_running";

        boolean fresh = TakeoverUi.beginKeyAction(ctx, name);
        boolean ok = false;
        try {
            if (boost) {
                if (ShizukuBoost.key(ctx, name) == null) {
                    lastLane = "shizuku";
                    ok = true;
                    return null;
                }
                if (s == null) return "accessibility_not_running";
            }
            lastLane = "accessibility";
            boolean done = s.screenGlobal(name);
            if (done) ok = true;
            return done ? null : "global_action_refused";
        } finally {
            TakeoverUi.finishInput(ctx, ok, fresh);
        }
    }

    /** Type text into the focused editable node. Glides cursor into
     *  the field bounds (stays put if already inside). Returns null on success. */
    public static String typeText(Context ctx, String text) {
        VoiceAccessibilityService s = service();
        if (s == null) return "accessibility_not_running";
        final boolean[] started = {false};
        final boolean[] fresh = {false};
        String err = null;
        try {
            err = s.screenTypeTextWithPreAction(text, bounds -> {
                started[0] = true;
                fresh[0] = TakeoverUi.beginTextAndGlide(ctx, bounds);
            });
            return err;
        } finally {
            if (started[0]) {
                TakeoverUi.finishInput(ctx, err == null, fresh[0]);
            }
        }
    }

    /** Tap the node whose text or content-description exactly matches
     *  the label (case-insensitive), walking up to its clickable parent.
     *  Resolves the hit center before clicking, glides, and presses. */
    public static String findTap(Context ctx, String label) {
        VoiceAccessibilityService s = service();
        if (s == null) return "accessibility_not_running";
        final boolean[] started = {false};
        final boolean[] fresh = {false};
        boolean ok = false;
        try {
            ok = s.screenFindTapWithPreClick(label, pt -> {
                started[0] = true;
                if (pt != null && pt.length == 2) {
                    fresh[0] |= TakeoverUi.beginInputAndGlide(ctx, "find_tap", pt[0], pt[1]);
                    TakeoverUi.onTapDown(pt[0], pt[1], 60L);
                } else {
                    fresh[0] |= TakeoverUi.beginNonPointAction(ctx, "find_tap");
                }
            });
            return ok ? null : "label_not_found";
        } finally {
            if (started[0]) {
                TakeoverUi.finishInput(ctx, ok, fresh[0]);
            }
        }
    }

    /** A captured frame, ready to upload. */
    public static final class Frame {
        public final byte[] jpeg;
        public final int w;
        public final int h;
        Frame(byte[] jpeg, int w, int h) { this.jpeg = jpeg; this.w = w; this.h = h; }
    }

    /**
     * Snapshot via the accessibility service's takeScreenshot,
     * scaled to SHOT_MAX_EDGE and JPEG-encoded. Suppresses the takeover
     * overlay around capture so frames show the app without border,
     * label, or cursor. Returns null when the service is down or the
     * platform refuses (e.g. a FLAG_SECURE window).
     */
    public static Frame snapshot(Context ctx) {
        VoiceAccessibilityService s = service();
        if (s == null) return null;
        TakeoverUi.suppressForScreenshot(true);
        Bitmap bmp;
        try {
            bmp = s.screenCaptureBitmap();
        } finally {
            TakeoverUi.suppressForScreenshot(false);
        }
        if (bmp == null) return null;
        try {
            Bitmap scaled = scaleDown(bmp, SHOT_MAX_EDGE);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.JPEG, SHOT_QUALITY, out);
            Frame f = new Frame(out.toByteArray(), scaled.getWidth(), scaled.getHeight());
            if (scaled != bmp) scaled.recycle();
            bmp.recycle();
            return f;
        } catch (Exception e) {
            try { bmp.recycle(); } catch (Exception ignored) {}
            return null;
        }
    }

    /** Scale so the long edge is at most maxEdge; returns the input
     *  unchanged when it already fits. */
    public static Bitmap scaleDown(Bitmap bmp, int maxEdge) {
        int w = bmp.getWidth(), h = bmp.getHeight();
        int longEdge = Math.max(w, h);
        if (longEdge <= maxEdge) return bmp;
        double k = maxEdge / (double) longEdge;
        int nw = Math.max(2, (int) Math.round(w * k));
        int nh = Math.max(2, (int) Math.round(h * k));
        return Bitmap.createScaledBitmap(bmp, nw, nh, true);
    }
}
