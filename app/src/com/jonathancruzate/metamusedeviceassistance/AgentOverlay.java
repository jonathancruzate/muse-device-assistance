/*
 * Adapted from DroidPod AgentOverlay.java
 * (HyunSeob/droidpod, commit f4ad2f63164fd6d7e577d8ab4c93412dcf18564a).
 *
 * MIT License
 *
 * Copyright (c) 2026 HyunSeob
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package com.jonathancruzate.metamusedeviceassistance;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.DisplayCutout;
import android.view.RoundedCorner;
import android.view.View;
import android.view.WindowInsets;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * AgentOverlay (v1.58.0): single TYPE_ACCESSIBILITY_OVERLAY canvas showing
 * when Muse holds the screen. Adapted from DroidPod's AgentOverlay and wired
 * under TakeoverUi's session model, styled in the Muse blue palette.
 *
 * Three layers drawn in screen coordinates (matching dispatchGesture):
 *   1. Edge glow: Muse blue core line (2.75dp) on the physical display outline
 *      with an inward halo (18dp, 22dp inside the highlight) and a clockwise
 *      travelling highlight (3.2s lap, 15% of perimeter, true arc-length speed).
 *      Uses an AGSL RuntimeShader on API 33+ hardware canvases confined to four
 *      edge bands, and stacked strokes + PathMeasure slices as fallback.
 *   2. Status label: dark in-overlay badge (~32dp tall) centred above the
 *      navigation / IME inset with a small Muse blue dot, reading "Muse is
 *      controlling" or the active action line. Dodges inputs by lifting above
 *      them, or flipping under the top inset if lift would exceed 140dp.
 *   3. Cursor: 20dp Muse blue arrow with tip at the exact touch point, white
 *      outline and dark ink under-stroke. Glides before input (bounded wait,
 *      200ms hard cap, 60ms main-thread handoff budget), compresses with a
 *      radial burst on press, tracks drags with a speed-gated trail, and dims
 *      to 45% alpha after 700ms idle.
 *
 * Static helper methods (glideDurationMs, computeOutlineArc, highlightAt,
 * highlightWindow, decideLabelDodge) are pure Java with no Android runtime
 * calls so the plain-JVM gate suite can pin them directly.
 */
public final class AgentOverlay {

    public static final String WINDOW_TITLE = "MuseTakeoverOverlay";
    public static final String DEFAULT_LABEL = "Muse is controlling";

    // ---- lifecycle / animation timing -----------------------------------
    private static final long FADE_IN_MS = 180L;
    private static final long FADE_OUT_MS = 240L;
    /** Shortest time an action keeps the glow lifted so quick calls register. */
    private static final long ACTION_MIN_MS = 360L;
    private static final float ENERGY_RISE_SEC = 0.16f;
    private static final float ENERGY_FALL_SEC = 0.70f;
    /** Frame rate while only the travelling highlight is moving. */
    private static final float HOLD_FPS = 60f;

    // ---- edge glow geometry + Muse blue palette -------------------------
    // Muse brand gradient: #0082FB -> #0064E0 -> #0040DC.
    // Deeper stops (#0040DC, #0064E0) drive halo/base; #0082FB drives core and
    // cursor fill; lighter tints of #0082FB are reserved strictly for the
    // travelling highlight core (#6BB7FD) and pressed cursor (#7AC0FD).
    public static final int GLOW_BASE = 0xFF0040DC;
    public static final int GLOW_HI = 0xFF0064E0;
    public static final int GLOW_CORE = 0xFF0082FB;
    public static final int GLOW_CORE_HI = 0xFF6BB7FD;

    public static final long SHIMMER_PERIOD_MS = 3200L;
    public static final float SHIMMER_SPAN = 0.15f;
    private static final float CORE_DP = 2.75f;
    private static final float HALO_DP = 18f;
    private static final float HALO_HI_DP = 22f;
    public static final float HEAD_SOFT = 0.20f;
    public static final float TAIL_FROM = 0.42f;

    private static final float CORE_ALPHA_HOLD = 0.46f;
    private static final float CORE_ALPHA_ACT = 0.55f;
    private static final float CORE_ALPHA_HI_HOLD = 0.82f;
    private static final float CORE_ALPHA_HI_ACT = 0.90f;
    private static final float HALO_ALPHA_HOLD = 0.32f;
    private static final float HALO_ALPHA_ACT = 0.38f;
    private static final float HALO_ALPHA_HI = 0.68f;

    private static final float[] FALLBACK_HALO_DP = {18f, 10f, 5f};
    private static final float[] FALLBACK_HALO_ALPHA = {0.09f, 0.11f, 0.12f};
    private static final int FALLBACK_SLICES = 10;

    // ---- label constants ------------------------------------------------
    public static final int LABEL_FILL = 0xFF0B1220;
    public static final int LABEL_TEXT = 0xFFF3F7FF;
    public static final int LABEL_DOT = 0xFF0082FB;
    private static final long LABEL_ENTER_MS = 260L;
    private static final long LABEL_FLIP_OUT_MS = 90L;
    private static final long LABEL_FLIP_IN_MS = 140L;
    private static final long LABEL_LIFT_MS = 220L;
    public static final float LABEL_CLEAR_DP = 28f;
    public static final float LABEL_LIFT_MAX_DP = 140f;

    public static final int LABEL_BOTTOM = 0;
    public static final int LABEL_LIFTED = 1;
    public static final int LABEL_TOP = 2;

    // ---- cursor constants -----------------------------------------------
    public static final float GLIDE_SNAP_DP = 12f;
    public static final long GLIDE_MIN_MS = 65L;
    public static final long GLIDE_MAX_MS = 175L;
    public static final long FIRST_GLIDE_MS = 110L;
    public static final long GLIDE_CAP_MS = 200L;
    public static final long GLIDE_HANDOFF_MS = 60L;

    private static final long CURSOR_FADE_MS = 140L;
    private static final long PRESS_DOWN_MS = 90L;
    private static final long PRESS_MIN_HOLD_MS = 60L;
    private static final long PRESS_UP_MS = 170L;
    private static final float PRESS_SCALE = 0.70f;
    private static final float PRESS_OVERSHOOT = 1.6f;

    private static final long BURST_GROW_MS = 180L;
    private static final long BURST_OUT_MS = 300L;
    private static final float BURST_HOLD_DP = 20f;
    private static final float BURST_MAX_DP = 34f;
    private static final float BURST_HOLD_ALPHA = 0.62f;

    private static final long IDLE_DIM_AFTER_MS = 700L;
    private static final float IDLE_DIM_ALPHA = 0.45f;
    private static final long TRAIL_MS = 55L;
    private static final float TRAIL_MIN_DP_PER_MS = 1.0f;

    public static final int CURSOR_FILL = 0xFF0082FB;
    public static final int CURSOR_FILL_PRESSED = 0xFF7AC0FD;
    public static final int CURSOR_OUTLINE = 0xFFFFFFFF;
    public static final int CURSOR_INK = 0xFF06101F;
    public static final int BURST_ACCENT = 0xFF0082FB;
    public static final int TRAIL_ACCENT = 0xFF0082FB;
    private static final float CURSOR_SIZE_DP = 20f;
    private static final float CURSOR_OUTLINE_DP = 1.75f;

    private static final int MOTION_NONE = 0;
    private static final int MOTION_GLIDE = 1;
    private static final int MOTION_DRAG = 2;

    private static final float HALF_PI = (float) (Math.PI / 2.0);

    /**
     * Edge glow AGSL shader (API 33+ hardware canvas). Signed distance to the
     * rounded display outline drives core and inward halo; arc-length s wraps
     * modulo uPerimeter for even speed and zero seam. Colors match the Muse
     * blue family above (GLOW_BASE, GLOW_HI, GLOW_CORE, GLOW_CORE_HI).
     */
    private static final String EDGE_AGSL =
            "uniform float2 uSize;\n"
            + "uniform float4 uRadii;\n"
            + "uniform float4 uPRadii;\n"
            + "uniform float4 uEdgeStart;\n"
            + "uniform float4 uArcStart;\n"
            + "uniform float uPerimeter;\n"
            + "uniform float uHead;\n"
            + "uniform float uSpan;\n"
            + "uniform float uDensity;\n"
            + "uniform float uAlpha;\n"
            + "uniform float uEnergy;\n"
            + "\n"
            + "float sdRoundBox(float2 p, float2 b, float r) {\n"
            + "    float2 q = abs(p) - b + float2(r, r);\n"
            + "    return length(max(q, float2(0.0, 0.0))) + min(max(q.x, q.y), 0.0) - r;\n"
            + "}\n"
            + "\n"
            + "half4 main(float2 fragCoord) {\n"
            + "    float2 hs = uSize * 0.5;\n"
            + "    float2 p = fragCoord - hs;\n"
            + "    float r = p.x < 0.0 ? (p.y < 0.0 ? uRadii.x : uRadii.w)\n"
            + "                        : (p.y < 0.0 ? uRadii.y : uRadii.z);\n"
            + "    r = min(r, min(hs.x, hs.y));\n"
            + "    float d = -sdRoundBox(p, hs, r);\n"
            + "    float inside = clamp(d + 1.0, 0.0, 1.0);\n"
            + "    d = max(d, 0.0);\n"
            + "    float u = uDensity;\n"
            + "    float e = uEnergy;\n"
            + "\n"
            + "    float x = fragCoord.x;\n"
            + "    float y = fragCoord.y;\n"
            + "    float w = uSize.x;\n"
            + "    float h = uSize.y;\n"
            + "    float rTL = uPRadii.x;\n"
            + "    float rTR = uPRadii.y;\n"
            + "    float rBR = uPRadii.z;\n"
            + "    float rBL = uPRadii.w;\n"
            + "    float s = 0.0;\n"
            + "    if (x >= w - rTR && y <= rTR) {\n"
            + "        s = uArcStart.x + rTR * atan(x - (w - rTR), rTR - y + 0.0001);\n"
            + "    } else if (x >= w - rBR && y >= h - rBR) {\n"
            + "        s = uArcStart.y + rBR * atan(y - (h - rBR), x - (w - rBR) + 0.0001);\n"
            + "    } else if (x <= rBL && y >= h - rBL) {\n"
            + "        s = uArcStart.z + rBL * atan(rBL - x, y - (h - rBL) + 0.0001);\n"
            + "    } else if (x <= rTL && y <= rTL) {\n"
            + "        s = uArcStart.w + rTL * atan(rTL - y, rTL - x + 0.0001);\n"
            + "    } else {\n"
            + "        float dt = y;\n"
            + "        float db = h - y;\n"
            + "        float dl = x;\n"
            + "        float dr = w - x;\n"
            + "        float m = min(min(dt, db), min(dl, dr));\n"
            + "        if (m == dt) {\n"
            + "            s = uEdgeStart.x + (x - rTL);\n"
            + "        } else if (m == dr) {\n"
            + "            s = uEdgeStart.y + (y - rTR);\n"
            + "        } else if (m == db) {\n"
            + "            s = uEdgeStart.z + (w - rBR - x);\n"
            + "        } else {\n"
            + "            s = uEdgeStart.w + (h - rBL - y);\n"
            + "        }\n"
            + "    }\n"
            + "\n"
            + "    float c = mod(uHead - s, uPerimeter) / uSpan;\n"
            + "    float hl = smoothstep(0.0, " + HEAD_SOFT + ", c) * (1.0 - smoothstep(" + TAIL_FROM + ", 1.0, c));\n"
            + "\n"
            + "    float coreW = " + CORE_DP + " * u;\n"
            + "    float core = 1.0 - smoothstep(coreW - 0.6 * u, coreW + 0.6 * u, d);\n"
            + "    float q = clamp(1.0 - d / (mix(" + HALO_DP + ", " + HALO_HI_DP + ", hl) * u), 0.0, 1.0);\n"
            + "    float halo = q * q;\n"
            + "    float coreA = mix(mix(" + CORE_ALPHA_HOLD + ", " + CORE_ALPHA_ACT + ", e),\n"
            + "                      mix(" + CORE_ALPHA_HI_HOLD + ", " + CORE_ALPHA_HI_ACT + ", e), hl);\n"
            + "    float haloA = mix(mix(" + HALO_ALPHA_HOLD + ", " + HALO_ALPHA_ACT + ", e), " + HALO_ALPHA_HI + ", hl);\n"
            + "\n"
            + "    float3 col = mix(float3(0.000, 0.251, 0.863), float3(0.000, 0.392, 0.878), hl);\n"
            + "    col = mix(col, mix(float3(0.000, 0.510, 0.984), float3(0.420, 0.718, 0.992), hl), core);\n"
            + "    float a = mix(haloA * halo, coreA, core);\n"
            + "    a = clamp(a, 0.0, 1.0) * inside * uAlpha;\n"
            + "    return half4(half3(col * a), half(a));\n"
            + "}\n";

    // ---- pure static math (gate-suite tested, zero Android calls) -------

    /** Glide duration for a travel of distDp; 0 snaps without waiting. */
    public static long glideDurationMs(float distDp) {
        if (distDp < GLIDE_SNAP_DP) return 0L;
        long dur = Math.round(50f + 0.16f * distDp);
        return Math.max(GLIDE_MIN_MS, Math.min(GLIDE_MAX_MS, dur));
    }

    /**
     * Compute clockwise arc-length offsets and total perimeter for a rounded
     * display outline of size (w, h) and per-corner measurement radii
     * pRadii = {TL, TR, BR, BL}. edgeStartOut and arcStartOut may be null if
     * the caller only needs the perimeter.
     */
    public static float computeOutlineArc(float w, float h, float[] pRadii,
                                          float[] edgeStartOut, float[] arcStartOut) {
        float rTL = pRadii != null && pRadii.length >= 4 ? Math.max(0f, pRadii[0]) : 0f;
        float rTR = pRadii != null && pRadii.length >= 4 ? Math.max(0f, pRadii[1]) : 0f;
        float rBR = pRadii != null && pRadii.length >= 4 ? Math.max(0f, pRadii[2]) : 0f;
        float rBL = pRadii != null && pRadii.length >= 4 ? Math.max(0f, pRadii[3]) : 0f;
        float s = 0f;
        if (edgeStartOut != null && edgeStartOut.length >= 4) edgeStartOut[0] = s;
        s += Math.max(0f, w - rTL - rTR);
        if (arcStartOut != null && arcStartOut.length >= 4) arcStartOut[0] = s;
        s += HALF_PI * rTR;
        if (edgeStartOut != null && edgeStartOut.length >= 4) edgeStartOut[1] = s;
        s += Math.max(0f, h - rTR - rBR);
        if (arcStartOut != null && arcStartOut.length >= 4) arcStartOut[1] = s;
        s += HALF_PI * rBR;
        if (edgeStartOut != null && edgeStartOut.length >= 4) edgeStartOut[2] = s;
        s += Math.max(0f, w - rBR - rBL);
        if (arcStartOut != null && arcStartOut.length >= 4) arcStartOut[2] = s;
        s += HALF_PI * rBL;
        if (edgeStartOut != null && edgeStartOut.length >= 4) edgeStartOut[3] = s;
        s += Math.max(0f, h - rBL - rTL);
        if (arcStartOut != null && arcStartOut.length >= 4) arcStartOut[3] = s;
        s += HALF_PI * rTL;
        return Math.max(1f, s);
    }

    /** Highlight brightness at c in [0, 1] behind the highlight head. */
    public static float highlightAt(float c) {
        if (c <= 0f || c >= 1f) return 0f;
        return smooth(c / HEAD_SOFT) * (1f - smooth((c - TAIL_FROM) / (1f - TAIL_FROM)));
    }

    /**
     * Evaluate the wrapped highlight window at arc-length coordinate s for a
     * head position, total perimeter, and highlight span (in same units).
     */
    public static float highlightWindow(float head, float s, float perimeter, float span) {
        if (perimeter <= 0f || span <= 0f) return 0f;
        float behind = head - s;
        behind -= (float) Math.floor(behind / perimeter) * perimeter;
        return highlightAt(behind / span);
    }

    /** Pure result of a label dodge calculation. */
    public static final class LabelDodge {
        public final int mode;
        public final float lift;

        public LabelDodge(int mode, float lift) {
            this.mode = mode;
            this.lift = lift;
        }
    }

    /**
     * Pure label dodge decision matching DroidPod: stays at bottom if clear,
     * lifts clear above the input path if the lift fits within maxLiftPx,
     * flips under the top inset if the lift would be too far and top is clear,
     * or stays put in its current position if neither place is clear.
     */
    public static LabelDodge decideLabelDodge(
            float bLeft, float bTop, float bRight, float bBottom,
            float tLeft, float tTop, float tRight, float tBottom,
            float x1, float y1, float x2, float y2,
            float clearPx, float maxLiftPx,
            int currentMode, float currentLift) {
        if (!pathNearBox(bLeft, bTop, bRight, bBottom, 0f, x1, y1, x2, y2, clearPx)) {
            return new LabelDodge(LABEL_BOTTOM, 0f);
        }
        float minY = Float.MAX_VALUE;
        for (int i = 0; i <= 4; i++) {
            minY = Math.min(minY, lerp(y1, y2, i / 4f));
        }
        float lift = Math.max(0f, bBottom - (minY - clearPx - 1f));
        if (lift <= maxLiftPx
                && !pathNearBox(bLeft, bTop, bRight, bBottom, lift, x1, y1, x2, y2, clearPx)) {
            return new LabelDodge(LABEL_LIFTED, lift);
        }
        if (!pathNearBox(tLeft, tTop, tRight, tBottom, 0f, x1, y1, x2, y2, clearPx)) {
            return new LabelDodge(LABEL_TOP, 0f);
        }
        return new LabelDodge(currentMode, currentLift);
    }

    /** Pure check: whether the 5-sample segment passes within clearPx of box moved up by lift. */
    static boolean pathNearBox(float left, float top, float right, float bottom, float lift,
                               float x1, float y1, float x2, float y2, float clearPx) {
        float l = left - clearPx;
        float r = right + clearPx;
        float t = top - lift - clearPx;
        float b = bottom - lift + clearPx;
        for (int i = 0; i <= 4; i++) {
            float k = i / 4f;
            float x = lerp(x1, x2, k);
            float y = lerp(y1, y2, k);
            if (x >= l && x <= r && y >= t && y <= b) {
                return true;
            }
        }
        return false;
    }

    private static int withAlpha(int color, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255f)));
        return (color & 0x00FFFFFF) | (a << 24);
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float easeOutCubic(float t) {
        float u = 1f - clamp01(t);
        return 1f - u * u * u;
    }

    private static float easeOutBack(float t) {
        float u = clamp01(t) - 1f;
        float c = PRESS_OVERSHOOT;
        return 1f + (c + 1f) * u * u * u + c * u * u;
    }

    private static int lerpColor(int from, int to, float t) {
        t = clamp01(t);
        int a = Math.round(lerp((from >>> 24) & 0xFF, (to >>> 24) & 0xFF, t));
        int r = Math.round(lerp((from >> 16) & 0xFF, (to >> 16) & 0xFF, t));
        int g = Math.round(lerp((from >> 8) & 0xFF, (to >> 8) & 0xFF, t));
        int b = Math.round(lerp(from & 0xFF, to & 0xFF, t));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static float smooth(float t) {
        t = clamp01(t);
        return t * t * (3f - 2f * t);
    }

    private static float glideEase(float t) {
        return easeOutCubic(t) * smooth(t / 0.2f);
    }

    // ---- instance state (main thread owns view + window lifecycle) ------

    private final Handler main = new Handler(Looper.getMainLooper());
    private volatile float density = 2f;
    private volatile boolean attached;
    private volatile boolean suppressedHint;
    private volatile boolean overlayLoggedDown;
    private volatile boolean cursorVisible;
    private volatile int cursorLastX;
    private volatile int cursorLastY;
    private volatile String shaderMode = "none";

    // Main-thread only below.
    private OverlayView view;
    private VoiceAccessibilityService attachedService;
    private boolean suppressed;
    private boolean inFlight;
    private boolean visible;
    private long shownAt;
    private long fadeOutAt;
    private long activeUntil;

    private final Runnable detachTask = this::detachNow;

    public AgentOverlay() {}

    // ---- status reads (any thread) --------------------------------------

    public boolean isAttached() {
        return attached;
    }

    public boolean isCursorVisible() {
        return cursorVisible;
    }

    public int cursorX() {
        return cursorLastX;
    }

    public int cursorY() {
        return cursorLastY;
    }

    public String shaderMode() {
        return shaderMode;
    }

    // ---- session / action API (called by TakeoverUi on any thread) ------

    /**
     * Show or refresh the overlay (border + label) without moving the cursor.
     * Used for screen reads, streaming start, and global keys.
     */
    public void onActionStart(final Context app, final String labelText, final boolean liftEnergy) {
        final String label = sanitizeLabel(labelText);
        main.post(() -> {
            try {
                applyActionStartOnMain(app, label, liftEnergy);
            } catch (Throwable ignored) {}
        });
    }

    /**
     * Start/refresh the overlay and glide the cursor before dispatching an
     * input, blocking the calling thread until arrival (bounded by
     * GLIDE_HANDOFF_MS and GLIDE_CAP_MS). Returns waited ms.
     */
    public long beginActionAndGlide(final Context app, final String labelText,
                                    final float x, final float y,
                                    final float tgtX1, final float tgtY1,
                                    final float tgtX2, final float tgtY2,
                                    final boolean hasKeep,
                                    final float kl, final float kt,
                                    final float kr, final float kb) {
        final String label = sanitizeLabel(labelText);
        if (Looper.myLooper() == Looper.getMainLooper()) {
            try {
                applyActionStartOnMain(app, label, true);
                startGlideOnMain(x, y, tgtX1, tgtY1, tgtX2, tgtY2, hasKeep, kl, kt, kr, kb);
            } catch (Throwable ignored) {}
            return 0L;
        }
        if (suppressedHint) {
            onActionStart(app, label, true);
            return 0L;
        }
        final long t0 = SystemClock.uptimeMillis();
        final GlideTicket ticket = new GlideTicket();
        main.post(() -> {
            try {
                applyActionStartOnMain(app, label, true);
                if (ticket.state.compareAndSet(GlideTicket.PENDING, GlideTicket.TAKEN)) {
                    ticket.durationMs = startGlideOnMain(
                            x, y, tgtX1, tgtY1, tgtX2, tgtY2, hasKeep, kl, kt, kr, kb);
                    ticket.startedAt = SystemClock.uptimeMillis();
                }
            } catch (Throwable ignored) {
            } finally {
                ticket.latch.countDown();
            }
        });
        try {
            if (!ticket.latch.await(GLIDE_HANDOFF_MS, TimeUnit.MILLISECONDS)) {
                if (ticket.state.compareAndSet(GlideTicket.PENDING, GlideTicket.DROPPED)) {
                    // Main thread is busy: drop the glide rather than delaying input.
                    return SystemClock.uptimeMillis() - t0;
                }
                ticket.latch.await(20, TimeUnit.MILLISECONDS);
            }
            long arrival = ticket.startedAt + ticket.durationMs;
            long left = Math.min(arrival, t0 + GLIDE_CAP_MS) - SystemClock.uptimeMillis();
            if (ticket.durationMs > 0L && left > 0L) {
                Thread.sleep(left);
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        return SystemClock.uptimeMillis() - t0;
    }

    /**
     * Convenience for typing: glides into the centre of bounds, staying put if
     * the cursor is already resting inside bounds. If bounds is null or empty,
     * shows border + label only without moving the cursor.
     */
    public long beginActionAndGlideInto(final Context app, final String labelText,
                                        final Rect bounds) {
        if (bounds == null || bounds.isEmpty()) {
            onActionStart(app, labelText, true);
            return 0L;
        }
        float cx = bounds.exactCenterX();
        float cy = bounds.exactCenterY();
        return beginActionAndGlide(app, labelText,
                cx, cy, cx, cy, cx, cy,
                true, bounds.left, bounds.top, bounds.right, bounds.bottom);
    }

    /** Press at screen point (x, y) for holdMs (real contact time). */
    public void press(final int x, final int y, final long holdMs) {
        main.post(() -> {
            try {
                if (!visible || !attached || view == null) return;
                view.cursorPress(SystemClock.uptimeMillis(), x, y, holdMs);
                cursorVisible = true;
                cursorLastX = x;
                cursorLastY = y;
            } catch (Throwable ignored) {}
        });
    }

    /** Drag from (x1, y1) to (x2, y2) over durationMs in sync with swipe. */
    public void drag(final int x1, final int y1, final int x2, final int y2,
                     final long durationMs) {
        main.post(() -> {
            try {
                if (!visible || !attached || view == null) return;
                view.cursorDrag(SystemClock.uptimeMillis(), x1, y1, x2, y2, durationMs);
                cursorVisible = true;
                cursorLastX = x2;
                cursorLastY = y2;
            } catch (Throwable ignored) {}
        });
    }

    /** Action completed: relax glow energy back to hold level while session stays active. */
    public void onActionEnd() {
        main.post(() -> {
            try {
                inFlight = false;
                if (visible && view != null) view.postInvalidateOnAnimation();
            } catch (Throwable ignored) {}
        });
    }

    /**
     * Input failed or was refused: release any pressed cursor and stop any
     * in-flight drag immediately so a failed action never leaves a stuck cursor.
     */
    public void cancelActiveInput() {
        main.post(() -> {
            try {
                inFlight = false;
                activeUntil = 0L;
                if (view != null) {
                    view.cancelPressAndDrag(SystemClock.uptimeMillis());
                    view.postInvalidateOnAnimation();
                }
            } catch (Throwable ignored) {}
        });
    }

    /** Session ended: fade overlay out over FADE_OUT_MS, then detach. */
    public void beginFadeOut() {
        main.post(() -> {
            try {
                inFlight = false;
                if (!visible && !attached) return;
                if (!attached || view == null || suppressed) {
                    detachNow();
                    return;
                }
                if (fadeOutAt == 0L) {
                    fadeOutAt = SystemClock.uptimeMillis();
                }
                main.removeCallbacks(detachTask);
                // Fallback detach if vsync stops arriving (e.g. screen off).
                main.postDelayed(detachTask, FADE_OUT_MS + 160L);
                view.postInvalidateOnAnimation();
            } catch (Throwable ignored) {}
        });
    }

    /** Immediate detach (service destroyed or hard teardown). */
    public void detachImmediate() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            detachNow();
            return;
        }
        main.post(this::detachNow);
    }

    /**
     * Suppress the overlay around screenshot capture: hide view, wait one
     * vsync/frame (bounded timeout) so SurfaceFlinger drops the layer, then
     * restore on suppress=false.
     */
    public void suppressForScreenshot(final boolean suppress) {
        suppressedHint = suppress;
        final boolean[] wasAttached = {false};
        Runnable apply = () -> {
            try {
                suppressed = suppress;
                wasAttached[0] = attached;
                if (view != null && attached) {
                    view.setVisibility(suppress ? View.INVISIBLE : View.VISIBLE);
                    if (!suppress) view.postInvalidateOnAnimation();
                }
            } catch (Throwable ignored) {}
        };
        if (Looper.myLooper() == Looper.getMainLooper()) {
            apply.run();
            return;
        }
        CountDownLatch latch = new CountDownLatch(1);
        main.post(() -> {
            try {
                apply.run();
            } finally {
                latch.countDown();
            }
        });
        try {
            if (latch.await(300, TimeUnit.MILLISECONDS) && suppress && wasAttached[0]) {
                // Give SurfaceFlinger one vsync to drop the hidden layer before capture.
                Thread.sleep(40);
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    // ---- main-thread internals ------------------------------------------

    private void applyActionStartOnMain(Context app, String label, boolean liftEnergy) {
        main.removeCallbacks(detachTask);
        long now = SystemClock.uptimeMillis();
        if (liftEnergy) {
            inFlight = true;
            activeUntil = now + ACTION_MIN_MS;
        }
        fadeOutAt = 0L;
        boolean fresh = !visible || !attached;
        if (fresh) {
            visible = true;
            shownAt = now;
        }
        ensureAttached(app);
        if (view != null && attached) {
            if (fresh) view.resetForShow(now);
            view.setLabelText(label);
            view.setVisibility(suppressed ? View.INVISIBLE : View.VISIBLE);
            view.postInvalidateOnAnimation();
        }
    }

    private long startGlideOnMain(float x, float y,
                                  float tgtX1, float tgtY1, float tgtX2, float tgtY2,
                                  boolean hasKeep, float kl, float kt, float kr, float kb) {
        if (!visible || suppressed || !attached || view == null) return 0L;
        long dur = view.cursorGlide(SystemClock.uptimeMillis(),
                x, y, tgtX1, tgtY1, tgtX2, tgtY2, hasKeep, kl, kt, kr, kb);
        cursorVisible = true;
        cursorLastX = Math.round(x);
        cursorLastY = Math.round(y);
        return dur;
    }

    private void ensureAttached(Context app) {
        VoiceAccessibilityService s = VoiceAccessibilityService.instance;
        if (s == null) {
            if (!overlayLoggedDown && app != null) {
                overlayLoggedDown = true;
                BridgeLog.log(app, "SCREEN", "takeover overlay unavailable: "
                        + "accessibility service not running");
            }
            attached = false;
            return;
        }
        if (attached && view != null && attachedService == s && view.isAttachedToWindow()) {
            return;
        }
        if (attached && view != null) {
            detachNow();
        }
        try {
            DisplayMetrics dm = s.getResources().getDisplayMetrics();
            if (dm != null && dm.density > 0f) {
                density = dm.density;
            }
            OverlayView v = new OverlayView(s);
            if (s.attachFxOverlay(v)) {
                view = v;
                attachedService = s;
                attached = true;
                overlayLoggedDown = false;
            } else {
                attached = false;
                if (app != null) {
                    BridgeLog.log(app, "SCREEN", "takeover overlay attach refused");
                }
            }
        } catch (Throwable t) {
            attached = false;
            if (app != null) {
                BridgeLog.log(app, "SCREEN", "takeover overlay attach failed: "
                        + t.getClass().getSimpleName() + " " + t.getMessage());
            }
        }
    }

    private void detachNow() {
        main.removeCallbacks(detachTask);
        visible = false;
        inFlight = false;
        fadeOutAt = 0L;
        cursorVisible = false;
        shaderMode = "none";
        OverlayView v = view;
        VoiceAccessibilityService s = attachedService != null
                ? attachedService : VoiceAccessibilityService.instance;
        view = null;
        attachedService = null;
        attached = false;
        if (v != null) {
            v.clearCursor();
            if (s != null) {
                try {
                    s.detachFxOverlay(v);
                } catch (Throwable ignored) {}
            }
        }
    }

    private static String sanitizeLabel(String raw) {
        if (raw == null) return DEFAULT_LABEL;
        String s = raw.replaceAll("\\s+", " ").trim();
        if (s.isEmpty()) return DEFAULT_LABEL;
        return s.length() > 64 ? s.substring(0, 64) : s;
    }

    private float dp(float v) {
        return v * density;
    }

    private static final class GlideTicket {
        static final int PENDING = 0;
        static final int TAKEN = 1;
        static final int DROPPED = 2;

        final AtomicInteger state = new AtomicInteger(PENDING);
        final CountDownLatch latch = new CountDownLatch(1);
        long startedAt;
        long durationMs;
    }

    // ---- API-gated helpers (isolated so older platforms never link them) -

    private static final class Api30 {
        /** out: {top bar inset, bottom bar inset, ime inset}. */
        static void readInsets(WindowInsets insets, int[] out) {
            android.graphics.Insets bars = insets.getInsetsIgnoringVisibility(
                    WindowInsets.Type.statusBars()
                            | WindowInsets.Type.navigationBars()
                            | WindowInsets.Type.displayCutout());
            out[0] = bars.top;
            out[1] = bars.bottom;
            out[2] = insets.getInsets(WindowInsets.Type.ime()).bottom;
        }
    }

    private static final class Api31 {
        private static final int[] POSITIONS = {
                RoundedCorner.POSITION_TOP_LEFT, RoundedCorner.POSITION_TOP_RIGHT,
                RoundedCorner.POSITION_BOTTOM_RIGHT, RoundedCorner.POSITION_BOTTOM_LEFT};

        static boolean readCornerRadii(WindowInsets insets, float[] out) {
            boolean any = false;
            for (int i = 0; i < 4; i++) {
                RoundedCorner rc = insets.getRoundedCorner(POSITIONS[i]);
                out[i] = rc != null ? Math.max(0, rc.getRadius()) : 0f;
                any |= out[i] > 0f;
            }
            return any;
        }
    }

    private static final class Api33 {
        static Shader create() {
            return new android.graphics.RuntimeShader(EDGE_AGSL);
        }

        static void setGeometry(Shader shader, float w, float h, float[] radii, float[] pRadii,
                                float[] edgeStart, float[] arcStart, float perimeter,
                                float span, float density) {
            android.graphics.RuntimeShader rs = (android.graphics.RuntimeShader) shader;
            rs.setFloatUniform("uSize", w, h);
            rs.setFloatUniform("uRadii", radii[0], radii[1], radii[2], radii[3]);
            rs.setFloatUniform("uPRadii", pRadii[0], pRadii[1], pRadii[2], pRadii[3]);
            rs.setFloatUniform("uEdgeStart", edgeStart[0], edgeStart[1], edgeStart[2], edgeStart[3]);
            rs.setFloatUniform("uArcStart", arcStart[0], arcStart[1], arcStart[2], arcStart[3]);
            rs.setFloatUniform("uPerimeter", perimeter);
            rs.setFloatUniform("uSpan", span);
            rs.setFloatUniform("uDensity", density);
        }

        static void setFrame(Shader shader, float head, float alpha, float energy) {
            android.graphics.RuntimeShader rs = (android.graphics.RuntimeShader) shader;
            rs.setFloatUniform("uHead", head);
            rs.setFloatUniform("uAlpha", alpha);
            rs.setFloatUniform("uEnergy", energy);
        }
    }

    // ---- overlay view (preallocated paints/paths/rects) -----------------

    private final class OverlayView extends View {
        // --- geometry
        private boolean geometryDirty = true;
        private int geoW;
        private int geoH;
        private final float[] radii = new float[4];
        private final float[] radii8 = new float[8];
        private final float[] pRadii = new float[4];
        private final float[] edgeStart = new float[4];
        private final float[] arcStart = new float[4];
        private float perimeter = 1f;
        private float headOrigin;
        private final int[] insetScratch = new int[3];
        private float insetTop;
        private float insetBottom;
        private long idleFrameDelayMs;

        // --- animation state
        private long lastFrameAt;
        private long enterAt;
        private float presence;
        private float energy;

        // --- edge glow
        private Shader edgeRuntime;
        private boolean edgeRuntimeFailed;
        private boolean edgeUniformsDirty = true;
        private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint edgeStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path edgePath = new Path();
        private final Path segPath = new Path();
        private final PathMeasure edgeMeasure = new PathMeasure();
        private float edgePathLength;
        private boolean edgePathDirty = true;

        // --- status label
        private final Paint labelFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint labelRim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final RectF labelBottomRect = new RectF();
        private final RectF labelTopRect = new RectF();
        private final float labelBaselineShift;
        private String rawLabel = DEFAULT_LABEL;
        private String labelText = DEFAULT_LABEL;
        private boolean labelDirty = true;
        private int labelMode = LABEL_BOTTOM;
        private float labelLift;
        private int labelFromMode = LABEL_BOTTOM;
        private float labelFromLift;
        private long labelMoveAt;
        private float labelShownTop = Float.NaN;
        private boolean targetPending;
        private float tgtX1, tgtY1, tgtX2, tgtY2;

        // --- cursor
        private final Path cursorPath = new Path();
        private final Paint cursorFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cursorOutline = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cursorInk = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint burstPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint trailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float burstMax;
        private boolean burstOn;
        private long burstStart;
        private long burstRelease;
        private float burstX, burstY;
        private final float cursorExtent;
        private final int[] locOnScreen = new int[2];
        private boolean curOn;
        private float curX, curY;
        private int motion = MOTION_NONE;
        private float mx0, my0, mx1, my1;
        private long mStart;
        private long mDur;
        private long curShownAt;
        private long pressAt;
        private long releaseAt;
        private long busyUntil;
        private float curDim = 1f;
        private boolean trailOn;
        private float trailAngleDeg;
        private float posX, posY;

        OverlayView(Context ctx) {
            super(ctx);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            setClickable(false);
            setFocusable(false);

            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            if (dm != null && dm.widthPixels > 0 && dm.heightPixels > 0) {
                // Initial estimate for first-tap hop-in direction before layout runs.
                geoW = dm.widthPixels;
                geoH = dm.heightPixels;
            }

            edgePaint.setStyle(Paint.Style.FILL);
            edgeStroke.setStyle(Paint.Style.STROKE);
            edgeStroke.setStrokeCap(Paint.Cap.BUTT);

            labelFill.setStyle(Paint.Style.FILL);
            labelRim.setStyle(Paint.Style.STROKE);
            labelRim.setStrokeWidth(Math.max(1f, dp(1f)));
            dotPaint.setStyle(Paint.Style.FILL);
            float fontScale = Math.min(1.3f,
                    Math.max(0.85f, getResources().getConfiguration().fontScale));
            labelPaint.setTextSize(dp(12.5f) * fontScale);
            labelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            labelPaint.setLetterSpacing(0.01f);
            Paint.FontMetrics fm = labelPaint.getFontMetrics();
            labelBaselineShift = -(fm.ascent + fm.descent) / 2f;

            // Symmetric arrowhead pointing up-left, offset inward by half stroke
            // so the outer outline tip lands exactly on (0, 0), the touch point.
            float s = dp(CURSOR_SIZE_DP);
            float o = dp(CURSOR_OUTLINE_DP) * 0.7071f;
            cursorPath.moveTo(o, o);
            cursorPath.lineTo(o + 0.28f * s, o + 0.92f * s);
            cursorPath.lineTo(o + 0.44f * s, o + 0.44f * s);
            cursorPath.lineTo(o + 0.92f * s, o + 0.28f * s);
            cursorPath.close();
            cursorExtent = o + s + dp(4f);
            cursorFill.setStyle(Paint.Style.FILL);
            cursorFill.setColor(CURSOR_FILL);
            cursorOutline.setStyle(Paint.Style.STROKE);
            cursorOutline.setStrokeJoin(Paint.Join.ROUND);
            cursorOutline.setStrokeWidth(dp(CURSOR_OUTLINE_DP) * 2f);
            cursorOutline.setColor(CURSOR_OUTLINE);
            cursorInk.setStyle(Paint.Style.STROKE);
            cursorInk.setStrokeJoin(Paint.Join.ROUND);
            cursorInk.setStrokeWidth(dp(CURSOR_OUTLINE_DP) * 2f + dp(1.5f));
            cursorInk.setColor(withAlpha(CURSOR_INK, 0.30f));

            // White core fading through Muse blue so the press burst reads on
            // both light and dark screens.
            burstMax = dp(BURST_MAX_DP);
            burstPaint.setStyle(Paint.Style.FILL);
            burstPaint.setShader(new RadialGradient(0f, 0f, burstMax,
                    new int[] {0xFFFFFFFF, withAlpha(0xFFFFFFFF, 0.55f),
                            withAlpha(BURST_ACCENT, 0.55f), withAlpha(BURST_ACCENT, 0f)},
                    new float[] {0f, 0.38f, 0.72f, 1f}, Shader.TileMode.CLAMP));

            // Fast-drag afterimage fading from transparent tail (-1) to Muse blue (0).
            trailPaint.setStyle(Paint.Style.FILL);
            trailPaint.setShader(new LinearGradient(-1f, 0f, 0f, 0f,
                    withAlpha(TRAIL_ACCENT, 0f), withAlpha(TRAIL_ACCENT, 0.42f),
                    Shader.TileMode.CLAMP));
        }

        // ---- session control ----

        void resetForShow(long now) {
            lastFrameAt = 0L;
            enterAt = now;
            presence = 0f;
            energy = 0f;
            labelMode = LABEL_BOTTOM;
            labelLift = 0f;
            labelMoveAt = 0L;
            labelShownTop = Float.NaN;
            targetPending = false;
            clearCursor();
        }

        void clearCursor() {
            curOn = false;
            motion = MOTION_NONE;
            pressAt = 0L;
            releaseAt = 0L;
            burstOn = false;
            trailOn = false;
            curDim = 1f;
            cursorVisible = false;
        }

        void cancelPressAndDrag(long now) {
            if (pressAt > 0L && releaseAt > now) {
                releaseAt = now;
            }
            if (burstOn && burstRelease > now) {
                burstRelease = now;
            }
            if (motion == MOTION_DRAG) {
                samplePosition(now);
                motion = MOTION_NONE;
                trailOn = false;
                curX = posX;
                curY = posY;
            }
        }

        void setLabelText(String text) {
            if (text.equals(rawLabel)) return;
            rawLabel = text;
            labelDirty = true;
        }

        // ---- cursor input (main thread) ----

        long cursorGlide(long now, float x, float y,
                         float tx1, float ty1, float tx2, float ty2,
                         boolean hasKeep, float kl, float kt, float kr, float kb) {
            noteTarget(tx1, ty1, tx2, ty2);
            if (!curOn) {
                // First input of a session: hop in from beside the target.
                float ox = dp(34f) * (geoW > 0 && x > geoW - dp(64f) ? -1f : 1f);
                float oy = dp(44f) * (geoH > 0 && y > geoH - dp(96f) ? -1f : 1f);
                curOn = true;
                curShownAt = now;
                curDim = 1f;
                startMotion(MOTION_GLIDE, x + ox, y + oy, x, y, now, FIRST_GLIDE_MS);
                return FIRST_GLIDE_MS;
            }
            samplePosition(now);
            if (hasKeep && motion == MOTION_NONE
                    && posX >= kl && posX <= kr && posY >= kt && posY <= kb) {
                busyUntil = Math.max(busyUntil, now);
                postInvalidateOnAnimation();
                return 0L;
            }
            float dist = (float) Math.hypot(x - posX, y - posY);
            long dur = glideDurationMs(dist / density);
            if (dur == 0L) {
                motion = MOTION_NONE;
                curX = x;
                curY = y;
                busyUntil = Math.max(busyUntil, now);
                postInvalidateOnAnimation();
                return 0L;
            }
            startMotion(MOTION_GLIDE, posX, posY, x, y, now, dur);
            return dur;
        }

        void cursorPress(long now, float x, float y, long holdMs) {
            noteTarget(x, y, x, y);
            placeAt(now, x, y);
            pressAt = now;
            releaseAt = now + Math.max(holdMs, PRESS_DOWN_MS + PRESS_MIN_HOLD_MS);
            busyUntil = releaseAt + PRESS_UP_MS;
            startBurst(now, releaseAt, x, y);
            postInvalidateOnAnimation();
        }

        void cursorDrag(long now, float x1, float y1, float x2, float y2, long durationMs) {
            noteTarget(x1, y1, x2, y2);
            placeAt(now, x1, y1);
            long dur = Math.max(1L, durationMs);
            startMotion(MOTION_DRAG, x1, y1, x2, y2, now, dur);
            pressAt = now;
            releaseAt = now + Math.max(dur, PRESS_DOWN_MS);
            busyUntil = releaseAt + PRESS_UP_MS;
            startBurst(now, releaseAt, x1, y1);
            float dist = (float) Math.hypot(x2 - x1, y2 - y1);
            trailOn = dist / density / dur >= TRAIL_MIN_DP_PER_MS;
            trailAngleDeg = (float) Math.toDegrees(Math.atan2(y2 - y1, x2 - x1));
        }

        private void startBurst(long now, long release, float x, float y) {
            burstOn = true;
            burstStart = now;
            burstRelease = release;
            burstX = x;
            burstY = y;
        }

        private void placeAt(long now, float x, float y) {
            if (!curOn) {
                curOn = true;
                curShownAt = now;
                curDim = 1f;
            }
            motion = MOTION_NONE;
            trailOn = false;
            curX = x;
            curY = y;
        }

        private void startMotion(int kind, float x0, float y0, float x1, float y1,
                                 long now, long dur) {
            motion = kind;
            mx0 = x0;
            my0 = y0;
            mx1 = x1;
            my1 = y1;
            mStart = now;
            mDur = dur;
            curX = x1;
            curY = y1;
            trailOn = false;
            busyUntil = Math.max(busyUntil, now + dur);
            postInvalidateOnAnimation();
        }

        private void samplePosition(long now) {
            if (motion == MOTION_NONE) {
                posX = curX;
                posY = curY;
                return;
            }
            long el = now - mStart;
            if (el >= mDur) {
                motion = MOTION_NONE;
                trailOn = false;
                posX = curX;
                posY = curY;
                return;
            }
            float k = (motion == MOTION_GLIDE)
                    ? glideEase(el / (float) mDur)
                    : clamp01(el / (float) mDur);
            posX = lerp(mx0, mx1, k);
            posY = lerp(my0, my1, k);
        }

        private void noteTarget(float x1, float y1, float x2, float y2) {
            tgtX1 = x1;
            tgtY1 = y1;
            tgtX2 = x2;
            tgtY2 = y2;
            targetPending = true;
        }

        // ---- geometry ----

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            geometryDirty = true;
            // Rotation or fold/resize invalidates the old cursor coordinates.
            if (oldw > 0 && oldh > 0 && (w != oldw || h != oldh)) {
                clearCursor();
            }
        }

        @Override
        public WindowInsets onApplyWindowInsets(WindowInsets insets) {
            geometryDirty = true;
            postInvalidateOnAnimation();
            return super.onApplyWindowInsets(insets);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            geometryDirty = true;
        }

        private void updateGeometry(int w, int h) {
            if (!geometryDirty && w == geoW && h == geoH) return;
            geometryDirty = false;
            labelDirty = true;
            edgeUniformsDirty = true;
            edgePathDirty = true;
            geoW = w;
            geoH = h;
            WindowInsets insets = getRootWindowInsets();

            boolean haveRadii = false;
            if (Build.VERSION.SDK_INT >= 31 && insets != null) {
                try {
                    haveRadii = Api31.readCornerRadii(insets, radii);
                } catch (Throwable ignored) {}
            }
            if (!haveRadii) {
                float fallback = resourceCornerRadius();
                for (int i = 0; i < 4; i++) radii[i] = fallback;
            }
            float maxR = Math.min(w, h) / 2f;
            float halo = dp(HALO_HI_DP);
            for (int i = 0; i < 4; i++) {
                radii[i] = Math.min(radii[i], maxR);
                radii8[i * 2] = radii[i];
                radii8[i * 2 + 1] = radii[i];
                // Fan arc-length measurement around square corners so the halo
                // never creases where two edge distances meet.
                pRadii[i] = Math.min(Math.max(radii[i], halo), maxR);
            }

            perimeter = computeOutlineArc(w, h, pRadii, edgeStart, arcStart);
            headOrigin = w / 2f - pRadii[0];

            float top = dimenPx("status_bar_height");
            float bottom = dimenPx("navigation_bar_height");
            float ime = 0f;
            if (Build.VERSION.SDK_INT >= 30 && insets != null) {
                try {
                    Api30.readInsets(insets, insetScratch);
                    top = Math.max(insetScratch[0], top);
                    bottom = Math.max(insetScratch[1], bottom);
                    ime = insetScratch[2];
                } catch (Throwable ignored) {}
            }
            if (insets != null) {
                DisplayCutout cutout = insets.getDisplayCutout();
                if (cutout != null) top = Math.max(top, cutout.getSafeInsetTop());
            }
            insetTop = top;
            insetBottom = Math.max(bottom, ime);

            float rate = 60f;
            Display display = getDisplay();
            if (display != null && display.getRefreshRate() >= 30f) {
                rate = display.getRefreshRate();
            }
            int stride = Math.max(1, Math.round(rate / HOLD_FPS));
            idleFrameDelayMs = stride <= 1 ? 0L
                    : Math.max(1L, (long) ((stride - 0.5f) * 1000f / rate));
        }

        private float dimenPx(String name) {
            Resources res = getResources();
            int id = res.getIdentifier(name, "dimen", "android");
            if (id <= 0) return 0f;
            try {
                return res.getDimensionPixelSize(id);
            } catch (Resources.NotFoundException e) {
                return 0f;
            }
        }

        private float resourceCornerRadius() {
            float r = dimenPx("rounded_corner_radius");
            if (r <= 0f) r = dimenPx("rounded_corner_radius_top");
            return r > 0f ? r : dp(16f);
        }

        private void layoutLabel(int w, int h) {
            if (!labelDirty) return;
            labelDirty = false;
            float padL = dp(12f);
            float dot = dp(7f);
            float gap = dp(8f);
            float padR = dp(14f);
            float fixed = padL + dot + gap + padR;
            float maxBadge = Math.min(w - dp(48f), dp(300f));
            float maxText = Math.max(dp(40f), maxBadge - fixed);
            labelText = TextUtils.ellipsize(rawLabel, labelPaint, maxText,
                    TextUtils.TruncateAt.END).toString();
            float labelW = fixed + labelPaint.measureText(labelText);
            float labelH = dp(32f);
            float left = Math.max(dp(8f), (w - labelW) / 2f);
            float bottom = h - Math.max(insetBottom, dp(8f)) - dp(14f);
            labelBottomRect.set(left, bottom - labelH, left + labelW, bottom);
            float top = insetTop + dp(10f);
            labelTopRect.set(left, top, left + labelW, top + labelH);
        }

        private void resolveLabelPosition(long now) {
            if (!targetPending) return;
            targetPending = false;
            LabelDodge d = decideLabelDodge(
                    labelBottomRect.left, labelBottomRect.top,
                    labelBottomRect.right, labelBottomRect.bottom,
                    labelTopRect.left, labelTopRect.top,
                    labelTopRect.right, labelTopRect.bottom,
                    tgtX1 - locOnScreen[0], tgtY1 - locOnScreen[1],
                    tgtX2 - locOnScreen[0], tgtY2 - locOnScreen[1],
                    dp(LABEL_CLEAR_DP), dp(LABEL_LIFT_MAX_DP),
                    labelMode, labelLift);
            if (d.mode == labelMode && Math.abs(d.lift - labelLift) < dp(2f)) return;
            if (labelMoveAt > 0L && !Float.isNaN(labelShownTop)) {
                labelFromMode = LABEL_LIFTED;
                labelFromLift = labelBottomRect.top - labelShownTop;
            } else {
                labelFromMode = labelMode;
                labelFromLift = labelLift;
            }
            labelMode = d.mode;
            labelLift = d.lift;
            labelMoveAt = now;
        }

        private float labelRestTop(int mode, float lift) {
            return mode == LABEL_TOP ? labelTopRect.top : labelBottomRect.top - lift;
        }

        // ---- frame draw ----

        @Override
        protected void onDraw(Canvas canvas) {
            if (!visible || suppressed) return;
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;
            updateGeometry(w, h);
            layoutLabel(w, h);
            getLocationOnScreen(locOnScreen);

            long now = SystemClock.uptimeMillis();
            float dt = lastFrameAt == 0L ? 0.016f
                    : Math.min(0.1f, Math.max(0f, (now - lastFrameAt) / 1000f));
            lastFrameAt = now;
            resolveLabelPosition(now);

            boolean fadingOut = fadeOutAt > 0L;
            if (fadingOut) {
                presence = Math.max(0f, presence - dt * 1000f / FADE_OUT_MS);
                if (presence <= 0f) {
                    main.removeCallbacks(detachTask);
                    main.post(detachTask);
                    return;
                }
            } else {
                presence = Math.min(1f, presence + dt * 1000f / FADE_IN_MS);
            }
            float alpha = smooth(presence);

            boolean acting = inFlight || now < activeUntil;
            float target = acting ? 1f : 0f;
            float tau = target > energy ? ENERGY_RISE_SEC : ENERGY_FALL_SEC;
            energy += (target - energy) * (1f - (float) Math.exp(-dt / tau));
            if (!acting && energy < 0.01f) energy = 0f;

            float lap = ((now - shownAt) % SHIMMER_PERIOD_MS) / (float) SHIMMER_PERIOD_MS;
            float head = (headOrigin + lap * perimeter) % perimeter;

            drawEdge(canvas, w, h, alpha, head);
            boolean labelMoving = drawLabel(canvas, now, alpha);
            boolean cursorMoving = drawCursor(canvas, now, dt, alpha);

            if (fadingOut || presence < 1f || labelMoving || cursorMoving || idleFrameDelayMs <= 0L) {
                postInvalidateOnAnimation();
            } else {
                postInvalidateDelayed(idleFrameDelayMs);
            }
        }

        // ---- edge glow ----

        private void drawEdge(Canvas canvas, int w, int h, float alpha, float head) {
            if (alpha <= 0.001f) return;
            if (Build.VERSION.SDK_INT >= 33 && !edgeRuntimeFailed && canvas.isHardwareAccelerated()) {
                try {
                    if (edgeRuntime == null) {
                        edgeRuntime = Api33.create();
                        edgeUniformsDirty = true;
                    }
                    if (edgeUniformsDirty) {
                        edgeUniformsDirty = false;
                        Api33.setGeometry(edgeRuntime, w, h, radii, pRadii, edgeStart, arcStart,
                                perimeter, perimeter * SHIMMER_SPAN, density);
                    }
                    Api33.setFrame(edgeRuntime, head, alpha, energy);
                    edgePaint.setShader(edgeRuntime);
                    shaderMode = "agsl";
                    // Shade only the four edge bands; glow is zero inside the center.
                    float maxR = Math.max(Math.max(radii[0], radii[1]),
                            Math.max(radii[2], radii[3]));
                    float band = Math.min(Math.min(w, h) / 2f,
                            maxR * 0.2929f + dp(HALO_HI_DP + 2f));
                    canvas.drawRect(0f, 0f, w, band, edgePaint);
                    canvas.drawRect(0f, h - band, w, h, edgePaint);
                    canvas.drawRect(0f, band, band, h - band, edgePaint);
                    canvas.drawRect(w - band, band, w, h - band, edgePaint);
                    return;
                } catch (Throwable t) {
                    edgeRuntimeFailed = true;
                    edgeRuntime = null;
                    edgePaint.setShader(null);
                }
            }
            shaderMode = "fallback";
            drawEdgeFallback(canvas, w, h, alpha, head);
        }

        private void drawEdgeFallback(Canvas canvas, int w, int h, float alpha, float head) {
            if (edgePathDirty) {
                edgePathDirty = false;
                edgePath.rewind();
                edgePath.addRoundRect(0f, 0f, w, h, radii8, Path.Direction.CW);
                edgeMeasure.setPath(edgePath, true);
                edgePathLength = edgeMeasure.getLength();
            }
            float e = energy;
            float haloGain = lerp(HALO_ALPHA_HOLD, HALO_ALPHA_ACT, e) / HALO_ALPHA_HOLD;
            for (int i = 0; i < FALLBACK_HALO_DP.length; i++) {
                edgeStroke.setStrokeWidth(dp(FALLBACK_HALO_DP[i]) * 2f);
                edgeStroke.setColor(withAlpha(GLOW_BASE, FALLBACK_HALO_ALPHA[i] * haloGain * alpha));
                canvas.drawPath(edgePath, edgeStroke);
            }
            float coreBase = lerp(CORE_ALPHA_HOLD, CORE_ALPHA_ACT, e);
            edgeStroke.setStrokeWidth(dp(CORE_DP) * 2f);
            edgeStroke.setColor(withAlpha(GLOW_CORE, coreBase * alpha));
            canvas.drawPath(edgePath, edgeStroke);

            if (edgePathLength <= 1f) return;
            float span = edgePathLength * SHIMMER_SPAN;
            float slice = span / FALLBACK_SLICES;
            float headD = head / perimeter * edgePathLength;
            float coreLift = lerp(CORE_ALPHA_HI_HOLD, CORE_ALPHA_HI_ACT, e) - coreBase;
            for (int i = 0; i < FALLBACK_SLICES; i++) {
                float hl = highlightAt((i + 0.5f) / FALLBACK_SLICES);
                if (hl < 0.02f) continue;
                float from = headD - (i + 1) * slice;
                from -= (float) Math.floor(from / edgePathLength) * edgePathLength;
                segPath.rewind();
                float to = from + slice;
                if (to <= edgePathLength) {
                    edgeMeasure.getSegment(from, to, segPath, true);
                } else {
                    edgeMeasure.getSegment(from, edgePathLength, segPath, true);
                    edgeMeasure.getSegment(0f, to - edgePathLength, segPath, true);
                }
                edgeStroke.setStrokeWidth(dp(HALO_HI_DP) * 1.2f);
                edgeStroke.setColor(withAlpha(GLOW_HI, 0.30f * hl * alpha));
                canvas.drawPath(segPath, edgeStroke);
                edgeStroke.setStrokeWidth(dp(CORE_DP) * 2f);
                edgeStroke.setColor(withAlpha(GLOW_CORE_HI, coreLift * hl * alpha));
                canvas.drawPath(segPath, edgeStroke);
            }
        }

        // ---- status label ----

        private boolean drawLabel(Canvas canvas, long now, float masterAlpha) {
            if (labelText.isEmpty()) return false;
            float in = easeOutCubic((now - enterAt) / (float) LABEL_ENTER_MS);
            float a = masterAlpha * in;
            float slide = (1f - in) * dp(8f);
            boolean moving = in < 1f;
            float top = labelRestTop(labelMode, labelLift);
            if (labelMoveAt > 0L) {
                long el = now - labelMoveAt;
                float from = labelRestTop(labelFromMode, labelFromLift);
                if (Math.abs(top - from) <= dp(LABEL_LIFT_MAX_DP) + dp(4f)) {
                    if (el < LABEL_LIFT_MS) {
                        top = lerp(from, top, easeOutCubic(el / (float) LABEL_LIFT_MS));
                        moving = true;
                    } else {
                        labelMoveAt = 0L;
                    }
                } else if (el < LABEL_FLIP_OUT_MS) {
                    top = from;
                    a *= 1f - el / (float) LABEL_FLIP_OUT_MS;
                    moving = true;
                } else if (el < LABEL_FLIP_OUT_MS + LABEL_FLIP_IN_MS) {
                    float k = easeOutCubic((el - LABEL_FLIP_OUT_MS) / (float) LABEL_FLIP_IN_MS);
                    a *= k;
                    slide = (1f - k) * dp(6f);
                    moving = true;
                } else {
                    labelMoveAt = 0L;
                }
            }
            labelShownTop = top;
            if (a <= 0.004f) return moving;

            RectF r = labelBottomRect;
            float dy = top < labelBottomRect.top - dp(LABEL_LIFT_MAX_DP) - dp(4f) ? -slide : slide;
            float l = r.left;
            float t = top + dy;
            float rr = r.right;
            float b = t + r.height();
            float cy = (t + b) / 2f;
            float radius = (b - t) / 2f;

            // Soft footing so the dark badge separates from dark content too.
            labelFill.setColor(withAlpha(0xFF000000, 0.16f * a));
            canvas.drawRoundRect(l, t + dp(1.5f), rr, b + dp(1.5f), radius, radius, labelFill);
            labelFill.setColor(withAlpha(LABEL_FILL, 0.88f * a));
            canvas.drawRoundRect(l, t, rr, b, radius, radius, labelFill);
            float half = labelRim.getStrokeWidth() / 2f;
            labelRim.setColor(withAlpha(0xFFFFFFFF, 0.16f * a));
            canvas.drawRoundRect(l + half, t + half, rr - half, b - half,
                    radius - half, radius - half, labelRim);

            float dotR = dp(3.5f);
            float dotX = l + dp(12f) + dotR;
            if (energy > 0.01f) {
                dotPaint.setColor(withAlpha(LABEL_DOT, 0.30f * energy * a));
                canvas.drawCircle(dotX, cy, dotR + dp(2.5f) * energy, dotPaint);
            }
            dotPaint.setColor(withAlpha(LABEL_DOT, a));
            canvas.drawCircle(dotX, cy, dotR, dotPaint);

            labelPaint.setColor(withAlpha(LABEL_TEXT, 0.97f * a));
            canvas.drawText(labelText, l + dp(27f), cy + labelBaselineShift, labelPaint);
            return moving;
        }

        // ---- cursor ----

        private boolean drawCursor(Canvas canvas, long now, float dt, float masterAlpha) {
            if (!curOn) return false;
            samplePosition(now);
            float x = posX - locOnScreen[0];
            float y = posY - locOnScreen[1];

            float scale = 1f;
            float contact = 0f;
            boolean pressing = pressAt > 0L;
            if (pressing) {
                if (now >= releaseAt + PRESS_UP_MS) {
                    pressAt = 0L;
                    pressing = false;
                } else if (now >= releaseAt) {
                    float t = (now - releaseAt) / (float) PRESS_UP_MS;
                    scale = lerp(PRESS_SCALE, 1f, easeOutBack(t));
                    contact = 1f - easeOutCubic(t);
                } else {
                    float k = easeOutCubic((now - pressAt) / (float) PRESS_DOWN_MS);
                    scale = lerp(1f, PRESS_SCALE, k);
                    contact = k;
                }
            }

            boolean idle = motion == MOTION_NONE && !pressing
                    && now - busyUntil > IDLE_DIM_AFTER_MS;
            float dimTarget = idle ? IDLE_DIM_ALPHA : 1f;
            float tau = dimTarget > curDim ? 0.05f : 0.14f;
            curDim += (dimTarget - curDim) * (1f - (float) Math.exp(-dt / tau));
            boolean dimming = Math.abs(dimTarget - curDim) > 0.01f;
            if (!dimming) curDim = dimTarget;

            float fadeIn = clamp01((now - curShownAt) / (float) CURSOR_FADE_MS);
            float a = masterAlpha * fadeIn * curDim;

            boolean bursting = false;
            if (burstOn) {
                float r;
                float ba;
                if (now < burstRelease) {
                    burstX = posX;
                    burstY = posY;
                    float k = easeOutCubic((now - burstStart) / (float) BURST_GROW_MS);
                    r = dp(BURST_HOLD_DP) * lerp(0.35f, 1f, k);
                    ba = BURST_HOLD_ALPHA * clamp01(k * 1.6f);
                    bursting = true;
                } else {
                    float t = (now - burstRelease) / (float) BURST_OUT_MS;
                    if (t >= 1f) {
                        burstOn = false;
                        r = 0f;
                        ba = 0f;
                    } else {
                        float grown = easeOutCubic(Math.min(1f,
                                (burstRelease - burstStart) / (float) BURST_GROW_MS));
                        float r0 = dp(BURST_HOLD_DP) * lerp(0.35f, 1f, grown);
                        r = lerp(r0, burstMax, easeOutCubic(t));
                        float fade = 1f - t;
                        ba = BURST_HOLD_ALPHA * Math.max(grown, 0.6f) * fade * fade;
                        bursting = true;
                    }
                }
                float bAlpha = ba * masterAlpha * fadeIn;
                if (r > 0.5f && bAlpha > 0.004f) {
                    int bs = canvas.save();
                    canvas.translate(burstX - locOnScreen[0], burstY - locOnScreen[1]);
                    float s = r / burstMax;
                    canvas.scale(s, s);
                    burstPaint.setAlpha(Math.round(255f * bAlpha));
                    canvas.drawCircle(0f, 0f, burstMax, burstPaint);
                    canvas.restoreToCount(bs);
                }
            }

            if (a > 0.004f) {
                int saved = canvas.save();
                canvas.translate(x, y);
                if (trailOn && motion == MOTION_DRAG) {
                    float len = (float) Math.hypot(mx1 - mx0, my1 - my0)
                            * Math.min(now - mStart, TRAIL_MS) / mDur;
                    if (len > 1f) {
                        int trail = canvas.save();
                        canvas.rotate(trailAngleDeg);
                        canvas.scale(len, 1f);
                        trailPaint.setAlpha(Math.round(255f * a));
                        canvas.drawRect(-1f, -dp(1.75f), 0f, dp(1.75f), trailPaint);
                        canvas.restoreToCount(trail);
                    }
                }
                cursorFill.setColor(lerpColor(CURSOR_FILL, CURSOR_FILL_PRESSED, contact));
                canvas.scale(scale, scale);
                if (a < 0.995f) {
                    // Single layer so the white outline does not show through
                    // the Muse blue fill when the cursor is dimmed.
                    canvas.saveLayerAlpha(-dp(4f), -dp(4f), cursorExtent, cursorExtent,
                            Math.round(255f * a));
                }
                canvas.drawPath(cursorPath, cursorInk);
                canvas.drawPath(cursorPath, cursorOutline);
                canvas.drawPath(cursorPath, cursorFill);
                canvas.restoreToCount(saved);
            }
            return motion != MOTION_NONE || pressing || bursting || fadeIn < 1f || dimming;
        }
    }
}
