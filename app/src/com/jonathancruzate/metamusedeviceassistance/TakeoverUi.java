package com.jonathancruzate.metamusedeviceassistance;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * TakeoverUi (v1.58.0): session owner for visible phone control when Muse
 * drives this screen.
 *
 * Replaces the pre-v1.58 notification pills (takeover Live Update 7413 and
 * message pill 7414) and post-hoc pink touch ripples with a single full-screen
 * TYPE_ACCESSIBILITY_OVERLAY window managed by AgentOverlay:
 *   1. Muse blue edge glow on the physical display outline with a clockwise
 *      travelling highlight.
 *   2. Dark in-overlay label ("Muse is controlling" or active action line)
 *      that dodges inputs and respects system/IME insets.
 *   3. Muse blue arrow cursor that glides before input (bounded wait),
 *      compresses with a burst on press, follows swipes, and dims when idle.
 *
 * Session model: starts at the first screen action, read, or stream start;
 * ends on screen_stop, stream end, or IDLE_TIMEOUT_MS (180s) of inactivity.
 * No session means no overlay window and zero frame work. Every visual step
 * fails soft so this class can never break or stall a command.
 */
public final class TakeoverUi {
    private TakeoverUi() {}

    /** Idle gap after which a takeover session fades out and detaches. */
    public static final long IDLE_TIMEOUT_MS = 180_000L;

    // Legacy notification ids and channels removed in v1.58.0; kept strictly
    // for one-shot upgrade cleanup so an upgraded phone drops any stale pill.
    private static final int LEGACY_TAKEOVER_NOTIF_ID = 7413;
    private static final int LEGACY_MSG_NOTIF_ID = 7414;
    private static final String[] LEGACY_CHANNELS = {
            "takeover", "takeover_v2", "takeover_v3", "takeover_v4", "takeover_v5"
    };

    private static final AtomicBoolean legacyCleanupDone = new AtomicBoolean(false);

    // Session state (volatile for lock-free reads from status/snapshot threads).
    private static final Object SESSION_LOCK = new Object();
    private static volatile boolean sessionActive = false;
    private static volatile long sessionStartedAt = 0L;
    private static volatile long lastActivityAt = 0L;
    private static volatile String lastText = "";
    private static volatile Context lastCtx;
    private static volatile String cachedPkg = null;
    private static volatile String cachedLabel = "";

    // Lazily initialized on Android so plain-JVM gate tests never trigger
    // android.jar stub exceptions during class loading.
    private static volatile AgentOverlay overlayInstance;
    private static volatile Handler mainHandler;

    private static final Runnable END_RUNNABLE = () -> {
        try {
            // Keep the border + label alive while a MediaProjection stream is active.
            if (ScreenState.streaming && sessionActive) {
                armIdleTimer();
                return;
            }
            endSessionInternal("idle_timeout");
        } catch (Throwable ignored) {}
    };

    private static AgentOverlay overlay() {
        AgentOverlay o = overlayInstance;
        if (o != null) return o;
        synchronized (TakeoverUi.class) {
            if (overlayInstance == null) {
                overlayInstance = new AgentOverlay();
            }
            return overlayInstance;
        }
    }

    private static Handler mainHandler() {
        Handler h = mainHandler;
        if (h != null) return h;
        synchronized (TakeoverUi.class) {
            if (mainHandler == null) {
                mainHandler = new Handler(Looper.getMainLooper());
            }
            return mainHandler;
        }
    }

    // ---- pure text (gate-suite tested, zero Android calls) --------------

    /** Plain-words overlay label line for one action kind. */
    public static String actionText(String kind, String keyName, String appLabel) {
        String base;
        if (kind == null) kind = "";
        switch (kind) {
            case "tap":
            case "find_tap":
                base = "Muse is tapping";
                break;
            case "swipe":
                base = "Muse is swiping";
                break;
            case "text":
                base = "Muse is typing";
                break;
            case "read":
                base = "Muse is reading the screen";
                break;
            case "viewing":
                base = "Muse is viewing this screen";
                break;
            case "begin":
                base = AgentOverlay.DEFAULT_LABEL;
                break;
            case "key":
                base = keyText(keyName);
                break;
            default:
                base = AgentOverlay.DEFAULT_LABEL;
                break;
        }
        if (appLabel != null && !appLabel.isEmpty()
                && ("tap".equals(kind) || "find_tap".equals(kind)
                        || "swipe".equals(kind) || "text".equals(kind))) {
            base = base + " in " + appLabel;
        }
        return base;
    }

    private static String keyText(String name) {
        if (name == null) return AgentOverlay.DEFAULT_LABEL;
        switch (name) {
            case "back": return "Muse went back";
            case "home": return "Muse went home";
            case "recents": return "Muse opened recents";
            case "notifications": return "Muse opened notifications";
            case "quick_settings": return "Muse opened quick settings";
            case "lock": return "Muse locked the screen";
            default: return AgentOverlay.DEFAULT_LABEL;
        }
    }

    // ---- upgrade cleanup (idempotent, cheap, once per process) ----------

    /**
     * Cancel any live legacy takeover/message notifications (7413/7414) and
     * delete legacy takeover* notification channels left by pre-v1.58 builds.
     */
    public static void cleanupLegacyPillsOnce(Context ctx) {
        if (ctx == null) return;
        if (!legacyCleanupDone.compareAndSet(false, true)) return;
        try {
            Context app = ctx.getApplicationContext();
            NotificationManager nm = (NotificationManager)
                    app.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            try { nm.cancel(LEGACY_TAKEOVER_NOTIF_ID); } catch (Throwable ignored) {}
            try { nm.cancel(LEGACY_MSG_NOTIF_ID); } catch (Throwable ignored) {}
            for (String chId : LEGACY_CHANNELS) {
                try { nm.deleteNotificationChannel(chId); } catch (Throwable ignored) {}
            }
            try {
                List<NotificationChannel> channels = nm.getNotificationChannels();
                if (channels != null) {
                    for (NotificationChannel ch : channels) {
                        if (ch == null || ch.getId() == null) continue;
                        String id = ch.getId();
                        if ("takeover".equals(id) || id.startsWith("takeover_")) {
                            try { nm.deleteNotificationChannel(id); } catch (Throwable ignored) {}
                        }
                    }
                }
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
    }

    // ---- pre-input / during-input hooks (ScreenGestures) ----------------

    /**
     * Start or extend the session for a point action (tap / find_tap), set the
     * overlay label, and glide the cursor to (xPx, yPx) before dispatch.
     * Returns true if this call freshly opened the session.
     */
    public static boolean beginInputAndGlide(Context ctx, String kind, int xPx, int yPx) {
        try {
            Context app = appCtx(ctx);
            if (app == null) return false;
            cleanupLegacyPillsOnce(app);
            String text = actionText(kind, null, currentAppLabel(app));
            boolean fresh = markSessionActivity(app, text);
            overlay().beginActionAndGlide(app, text,
                    xPx, yPx, xPx, yPx, xPx, yPx,
                    false, 0f, 0f, 0f, 0f);
            return fresh;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Start or extend the session for a swipe, announce the full path to label
     * dodging, and glide the cursor to (x1, y1) before dispatch.
     */
    public static boolean beginSwipeAndGlide(Context ctx, int x1, int y1, int x2, int y2) {
        try {
            Context app = appCtx(ctx);
            if (app == null) return false;
            cleanupLegacyPillsOnce(app);
            String text = actionText("swipe", null, currentAppLabel(app));
            boolean fresh = markSessionActivity(app, text);
            overlay().beginActionAndGlide(app, text,
                    x1, y1, x1, y1, x2, y2,
                    false, 0f, 0f, 0f, 0f);
            return fresh;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Start or extend the session for typing and glide the cursor into the
     * focused editable bounds (staying put if already inside).
     */
    public static boolean beginTextAndGlide(Context ctx, Rect bounds) {
        try {
            Context app = appCtx(ctx);
            if (app == null) return false;
            cleanupLegacyPillsOnce(app);
            String text = actionText("text", null, currentAppLabel(app));
            boolean fresh = markSessionActivity(app, text);
            overlay().beginActionAndGlideInto(app, text, bounds);
            return fresh;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Start or extend the session for a global key: border + label only,
     * never inventing a fake cursor point.
     */
    public static boolean beginKeyAction(Context ctx, String keyName) {
        try {
            Context app = appCtx(ctx);
            if (app == null) return false;
            cleanupLegacyPillsOnce(app);
            String text = actionText("key", keyName, "");
            boolean fresh = markSessionActivity(app, text);
            overlay().onActionStart(app, text, true);
            return fresh;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Start or extend the session for an action without screen coordinates. */
    public static boolean beginNonPointAction(Context ctx, String kind) {
        try {
            Context app = appCtx(ctx);
            if (app == null) return false;
            cleanupLegacyPillsOnce(app);
            String text = actionText(kind, null, currentAppLabel(app));
            boolean fresh = markSessionActivity(app, text);
            overlay().onActionStart(app, text, true);
            return fresh;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Trigger cursor press + radial burst in sync with tap contact. */
    public static void onTapDown(int xPx, int yPx, long holdMs) {
        try {
            overlay().press(xPx, yPx, holdMs);
        } catch (Throwable ignored) {}
    }

    /** Trigger cursor press + drag tracking in sync with swipe contact. */
    public static void onSwipeStart(int x1, int y1, int x2, int y2, long durMs) {
        try {
            overlay().drag(x1, y1, x2, y2, durMs);
        } catch (Throwable ignored) {}
    }

    /**
     * Complete an input action. On failure, release any pressed cursor / drag
     * immediately, and tear down a freshly-started session so a failed first
     * command never strands the overlay.
     */
    public static void finishInput(Context ctx, boolean succeeded, boolean sessionWasFresh) {
        try {
            if (succeeded) {
                overlay().onActionEnd();
                armIdleTimer();
            } else {
                overlay().cancelActiveInput();
                if (sessionWasFresh) {
                    endSession(ctx);
                } else if (sessionActive) {
                    armIdleTimer();
                }
            }
        } catch (Throwable ignored) {}
    }

    // ---- read / stream / capture / lifecycle hooks ----------------------

    /** screen_shot: show border + label ("Muse is reading the screen"). */
    public static void onRead(Context ctx) {
        try {
            Context app = appCtx(ctx);
            if (app == null) return;
            cleanupLegacyPillsOnce(app);
            String text = actionText("read", null, "");
            markSessionActivity(app, text);
            overlay().onActionStart(app, text, true);
            overlay().onActionEnd();
            armIdleTimer();
        } catch (Throwable ignored) {}
    }

    /** MediaProjection stream start: show border + label for the stream. */
    public static void onStreamingStart(Context ctx) {
        try {
            Context app = appCtx(ctx);
            if (app == null) return;
            cleanupLegacyPillsOnce(app);
            String text = actionText("viewing", null, "");
            markSessionActivity(app, text);
            overlay().onActionStart(app, text, false);
            armIdleTimer();
        } catch (Throwable ignored) {}
    }

    /** Hide overlay around screenshot capture and restore right after. */
    public static void suppressForScreenshot(boolean suppress) {
        try {
            AgentOverlay o = overlayInstance;
            if (o != null) o.suppressForScreenshot(suppress);
        } catch (Throwable ignored) {}
    }

    /** Explicit session end (screen_stop, stream teardown). */
    public static void endSession(Context ctx) {
        try {
            Context app = appCtx(ctx);
            if (app != null) lastCtx = app;
            mainHandler().post(() -> endSessionInternal("explicit"));
        } catch (Throwable ignored) {}
    }

    /** Accessibility service destroyed: detach overlay immediately. */
    public static void onServiceDestroyed() {
        try {
            AgentOverlay o = overlayInstance;
            if (o != null) o.detachImmediate();
        } catch (Throwable ignored) {}
    }

    // ---- session internals ----------------------------------------------

    private static Context appCtx(Context ctx) {
        if (ctx == null) return lastCtx;
        Context app = ctx.getApplicationContext();
        return app != null ? app : ctx;
    }

    private static boolean markSessionActivity(Context app, String text) {
        long now = System.currentTimeMillis();
        boolean fresh;
        synchronized (SESSION_LOCK) {
            lastCtx = app;
            lastActivityAt = now;
            lastText = text;
            fresh = !sessionActive;
            if (fresh) {
                sessionActive = true;
                sessionStartedAt = now;
            }
        }
        if (fresh) {
            BridgeLog.log(app, "SCREEN", "takeover session started (v1.58.0 overlay)");
        }
        armIdleTimer();
        return fresh;
    }

    private static void armIdleTimer() {
        try {
            Handler h = mainHandler();
            h.removeCallbacks(END_RUNNABLE);
            h.postDelayed(END_RUNNABLE, IDLE_TIMEOUT_MS);
        } catch (Throwable ignored) {}
    }

    private static void endSessionInternal(String reason) {
        try {
            Handler h = mainHandler();
            h.removeCallbacks(END_RUNNABLE);
        } catch (Throwable ignored) {}
        boolean wasActive;
        synchronized (SESSION_LOCK) {
            wasActive = sessionActive;
            sessionActive = false;
            sessionStartedAt = 0L;
            lastText = "";
        }
        AgentOverlay o = overlayInstance;
        if (o != null) {
            o.beginFadeOut();
        }
        Context c = lastCtx;
        if (wasActive && c != null) {
            BridgeLog.log(c, "SCREEN", "takeover session ended (" + reason + ")");
        }
    }

    private static String currentAppLabel(Context app) {
        try {
            VoiceAccessibilityService s = VoiceAccessibilityService.instance;
            if (s == null) return "";
            String pkg = s.foregroundPackageRaw();
            if (pkg == null || pkg.isEmpty()) return cachedLabel;
            if (pkg.equals(cachedPkg)) return cachedLabel;
            String label = "";
            try {
                ApplicationInfo ai = app.getPackageManager()
                        .getApplicationInfo(pkg, 0);
                CharSequence cs = app.getPackageManager()
                        .getApplicationLabel(ai);
                if (cs != null) label = cs.toString();
            } catch (Exception ignored) {}
            if (label.isEmpty()) {
                int dot = pkg.lastIndexOf('.');
                label = dot >= 0 ? pkg.substring(dot + 1) : pkg;
            }
            cachedPkg = pkg;
            cachedLabel = label;
            return label;
        } catch (Exception e) {
            return "";
        }
    }

    // ---- reporting ------------------------------------------------------

    /** Report/UI JSON state: session, overlay, and cursor facts. */
    public static JSONObject snapshot() {
        JSONObject o = new JSONObject();
        try {
            AgentOverlay ov = overlayInstance;
            boolean attached = ov != null && ov.isAttached();
            boolean curVis = ov != null && ov.isCursorVisible();
            o.put("active", sessionActive);
            o.put("overlay", attached);
            o.put("shader", ov != null ? ov.shaderMode() : "none");
            o.put("cursor_visible", curVis);
            if (curVis) {
                o.put("cursor_x", ov.cursorX());
                o.put("cursor_y", ov.cursorY());
            }
            if (sessionStartedAt > 0L) o.put("started_at", sessionStartedAt);
            if (!lastText.isEmpty()) o.put("last_action", lastText);
            if (lastActivityAt > 0L) o.put("last_action_at", lastActivityAt);
        } catch (Exception ignored) {}
        return o;
    }

    /** Status tail appended to screen_status. */
    public static String statusText() {
        AgentOverlay ov = overlayInstance;
        boolean attached = ov != null && ov.isAttached();
        boolean curVis = ov != null && ov.isCursorVisible();
        StringBuilder sb = new StringBuilder();
        sb.append(" takeover=").append(sessionActive ? "on" : "off");
        sb.append(" overlay=").append(attached);
        if (curVis) {
            sb.append(" cursor=").append(ov.cursorX()).append(",").append(ov.cursorY());
        } else {
            sb.append(" cursor=off");
        }
        if (sessionActive && !lastText.isEmpty()) {
            sb.append(" last=\"").append(lastText).append("\"");
        }
        return sb.toString();
    }

    /** One-line overlay/session state for MainActivity's Status card. */
    public static String overlaySummary(Context ctx) {
        boolean a11y = ScreenGestures.accessibilityRunning();
        AgentOverlay ov = overlayInstance;
        boolean attached = ov != null && ov.isAttached();
        if (sessionActive) {
            String s = "active (" + (attached ? "border + cursor attached" : "attaching");
            if (ov != null && ov.isCursorVisible()) {
                s += ", cursor " + ov.cursorX() + "," + ov.cursorY();
            }
            if (!lastText.isEmpty()) {
                s += ", " + lastText;
            }
            return s + ")";
        }
        return a11y ? "idle (ready, accessibility running)"
                : "idle (accessibility service not running)";
    }
}
