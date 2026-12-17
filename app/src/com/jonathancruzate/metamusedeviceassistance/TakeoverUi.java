package com.jonathancruzate.metamusedeviceassistance;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.view.View;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * TakeoverUi — v1.43: when Muse drives this phone, the driving is
 * VISIBLE (Jonathan's order, 2026-12-03, from the Twilight session:
 * "when you take over the phone, your swipes and taps are visible
 * and we leverage the live activities api so you show what you're
 * doing like the muse chrome extension in a live activity pill").
 *
 * Two surfaces, both bounded by a takeover SESSION:
 *
 * 1. Touch indicators. Every screen input that actually dispatches
 *    (tap, swipe, find_tap — via ScreenGestures, so the bridge lane
 *    and the streaming fast lane both count) draws on an overlay: a
 *    ring + dot ripple for a tap, an animated trail for a swipe,
 *    fading in about a second. The overlay window is a
 *    TYPE_ACCESSIBILITY_OVERLAY attached through the app's own
 *    accessibility service (no separate draw-over-apps grant — the
 *    accessibility grant the screen module already requires is the
 *    gate), flagged NOT_TOUCHABLE + NOT_FOCUSABLE: it can never
 *    intercept or block a touch. It exists only while a session is
 *    active.
 *
 * 2. The live pill. An ongoing notification (id 7413, channel
 *    "takeover") that says in plain words what Muse is doing right
 *    now ("Muse is tapping in Kindle", "Muse is reading the
 *    screen"). On Android 16+ it is built as a Live Update:
 *    Notification.ProgressStyle + setRequestPromotedOngoing(true)
 *    (both applied reflectively — this project compiles against
 *    API 35), which surfaces it as the status-bar pill and in
 *    Samsung's Now Bar. POST_PROMOTED_NOTIFICATIONS is declared in
 *    the manifest AND requested at runtime by MainActivity
 *    (v1.43.1: in v1.43.0 nothing ever requested it, so the grant
 *    was never held and the platform silently ignored the promotion
 *    request — the pill posted as a plain ongoing notification).
 *    Promotion state is RECORDED, never swallowed: every post reads
 *    the permission grant + canPostPromotedNotifications() and the
 *    per-step reflective outcomes, computes a verdict with the pure
 *    promotionState(...), and surfaces it in snapshot(), the app
 *    UI, and BridgeLog on change.
 *
 * v1.44.0: the pill's small icon is the real Muse script M
 *    (res/drawable/ic_stat_muse.xml, the Muse app's own launcher
 *    path, extracted verbatim; through v1.43.x the pill shipped the
 *    stock presence_video_online camera glyph, Jonathan 2026-12-04:
 *    "Fix the live activity icon"). The post also carries the
 *    LiveBridge parity fields (VISIBILITY_PUBLIC,
 *    CATEGORY_PROGRESS, setShowWhen(false), the pink setColor,
 *    ProgressStyle setStyledByProgress + builder
 *    setProgress(0,0,true)) and RECORDS Samsung's Now Bar gate
 *    (Settings.Secure enable_notification_nowbar_test) ships OFF
 *    on One UI 9 and silently suppresses the Now Bar pill +
 *    status-bar chip for non-allowlisted apps while every platform
 *    check reads green; read-and-report only, this app never
 *    writes that setting).
 *
 * v1.44.1: the Live Update accent is Muse blue (ACCENT_MUSE_BLUE,
 *    0xFF0082FB, the lead color of the Muse brand gradient
 *    #0082FB -> #0064E0 -> #0040DC); Jonathan 2026-12-04: "change
 *    activity color to muse blue". Through v1.44.0 the pill tinted
 *    the takeover pink 0xFFE85A8C; the touch-overlay effects keep
 *    that pink, unchanged.
 *
 * v1.45.0: the pill is also a free-standing MESSAGE surface
 *    (Jonathan's grant, 2026-12-04: "You can use this to send me
 *    messages throughout the day too"). The pill_post / pill_clear
 *    templates post a promoted Live Update carrying one short
 *    message from Muse under its OWN notification id
 *    (MSG_NOTIF_ID), with the takeover pill's exact styling,
 *    auto-clearing after a TTL (default 30 min, clamped 1..240).
 *    It is NOT tied to a takeover session: a session starting or
 *    ending never touches it, and it never touches the session
 *    pill. Usage rules live in the skill: short, genuinely useful
 *    daytime messages; never in Night mode; one message per
 *    matter; it does not replace chat for anything needing a
 *    reply.
 *
 * v1.55.0 (Jonathan's bug report, 2026-12-16: "sometimes fails
 *    to use live activity and Stef is hard coded instead of just
 *    Muse in the pill"): pill-facing name is "Muse" everywhere
 *    (title, action lines, channel name, short critical text);
 *    the channel migrates off the user-locked-LOW legacy
 *    "takeover" id (ensureChannel); setShortCriticalText uses
 *    the real String signature plus the extra directly; the
 *    posted notification is read back (actual promoted flag,
 *    promotable characteristics, channel importance, critical
 *    text) into snapshot()/statusText() always; idle timeout
 *    45 s -> 180 s; identical reposts deduped for 10 s. Record:
 *    docs/v1.55.0-live-activity-pill-fix-2026-12-16.md.
 *
 * Session model: a session begins at the first screen action (any
 * input, a shot, or a stream start) and ends on screen_stop /
 * stream end, or after IDLE_TIMEOUT_MS with no screen action. No
 * session = no overlay window, no pill, zero footprint — exactly
 * the pre-v1.43 behavior. Everything here fails soft: any error is
 * logged once and the underlying gesture proceeds untouched; this
 * class can never break a command.
 */
public final class TakeoverUi {
    private TakeoverUi() {}

    /** Idle gap after which a takeover session (and its pill +
     *  overlay) ends on its own. v1.55.0: 45 s -> 180 s. An agent
     *  loop (shot -> model thinking -> next tap) routinely gaps
     *  past 45 s, so the pill vanished mid-task and the next
     *  action restarted the session from nothing: Jonathan's
     *  2026-12-16 "sometimes fails to use live activity". Three
     *  minutes covers thinking gaps; screen_stop / stream end
     *  still end the session immediately. */
    public static final long IDLE_TIMEOUT_MS = 180_000;
    /** v1.55.0: identical takeover text re-posted inside this
     *  window is deduped (the idle timer still extends). Rapid
     *  identical re-notifies (repeated shots) churn the Now Bar /
     *  status chip and can hit notification update throttling. */
    public static final long REPOST_DEDUPE_MS = 10_000;
    /** A shot re-marks the last action point when it is this fresh,
     *  so the frame Muse reads shows where the last action landed
     *  even if the live ripple already faded. */
    public static final long SHOT_MARKER_WINDOW_MS = 15_000;

    public static final int NOTIF_ID = 7413;
    /** v1.45.0: the message pill's OWN notification id, distinct
     *  from the takeover pill's NOTIF_ID so the two surfaces never
     *  clobber each other (gate-pinned). */
    public static final int MSG_NOTIF_ID = 7414;
    /** Legacy channel id (through v1.54.1). On the Fold8 its
     *  importance was user-locked at LOW (2) under a requested
     *  DEFAULT (3): Android never raises a user-locked channel
     *  importance, so recreating it on every post changed
     *  nothing and the pill ranked as LOW, intermittently losing
     *  the Now Bar / status chip (diagnosed 2026-12-16). v1.55.0
     *  migrates to a fresh id and deletes this one; it is never
     *  recreated (recreating a deleted id restores its old
     *  user settings). */
    private static final String LEGACY_CHANNEL = "takeover";
    /** v1.55.0 channel candidates, in preference order. The first
     *  absent or importance >= DEFAULT candidate wins; a degraded
     *  candidate is skipped, never deleted (deleting + recreating
     *  an id restores the degraded user settings). */
    public static final String[] CHANNEL_CANDIDATES = {
            "takeover_v2", "takeover_v3", "takeover_v4", "takeover_v5"};
    /** The pill channel's user-visible name (gate-pinned). */
    public static final String CHANNEL_NAME = "Muse is driving";
    /** The takeover pill's title (gate-pinned). */
    public static final String TAKEOVER_TITLE = "Muse is driving this phone";
    /** Short critical text shown in the status-bar chip
     *  (gate-pinned): just "Muse", the tooling name. */
    public static final String SHORT_CRITICAL_TEXT = "Muse";
    /** v1.44.1: the Live Update accent color, Muse blue (the lead
     *  color of the Muse brand gradient). Through v1.44.0 the pill
     *  tinted the takeover pink 0xFFE85A8C. */
    private static final int ACCENT_MUSE_BLUE = 0xFF0082FB;
    /** v1.45.0 message pill bounds (pure halves gate-tested). */
    public static final int PILL_TEXT_MAX = 120;
    public static final int PILL_TTL_DEFAULT_MIN = 30;
    public static final int PILL_TTL_MIN_MIN = 1;
    public static final int PILL_TTL_MAX_MIN = 240;
    /** The message pill's title: the sender, in one word. */
    public static final String MSG_TITLE = "Muse"; // v1.55.0: was "Stef" (gate-pinned)
    private static final long TAP_LIFE_MS = 1200;
    private static final long SWIPE_FADE_MS = 500;

    // ---- session state (statics; mutated on the UI thread except
    // where noted) -------------------------------------------------
    private static volatile boolean sessionActive = false;
    private static volatile long sessionStartedAt = 0;
    private static volatile long lastActivityAt = 0;
    private static volatile String lastText = "";
    private static volatile boolean overlayOk = false;
    private static volatile boolean overlayLoggedDown = false;
    private static volatile int[] lastPointPx = null;
    private static volatile long lastPointAt = 0;
    private static volatile String cachedPkg = null;
    private static volatile String cachedLabel = "";

    // ---- promotion state (v1.43.1; recorded on every pill post,
    // read by snapshot()/statusText()/the app UI) -------------------
    private static volatile String promoState = "not_posted";
    private static volatile boolean promoPermGranted = false;
    private static volatile Boolean promoCanPost = null;
    private static volatile boolean promoStyleOk = false;
    private static volatile boolean promoRequestOk = false;
    private static volatile boolean promoCriticalOk = false;
    private static volatile boolean promoStyledOk = false;
    private static volatile int promoNowBarGate = -1;
    private static volatile String promoFailure = "";
    private static volatile String promoLoggedKey = "";
    // v1.55.0: channel + posted-notification read-back. Through
    // v1.54.1 the verdict was inferred from inputs only and never
    // read back from the posted notification, so a LOW channel
    // and a missing short critical text were invisible remotely.
    private static volatile String promoChannelId = "";
    private static volatile int promoChannelImportance = -1;
    private static volatile Boolean promoActualPromoted = null;
    private static volatile Boolean promoPromotable = null;
    private static volatile String promoCriticalVia = "";
    private static volatile String promoCriticalReadback = "";
    private static volatile String lastTakeoverPostedText = "";
    private static volatile long lastTakeoverPostedAt = 0;

    // ---- message pill state (v1.45.0; independent of the session
    // state above: a takeover session starting or ending never
    // touches these, and the message pill never touches NOTIF_ID) --
    private static volatile boolean msgActive = false;
    private static volatile String msgText = "";
    private static volatile long msgPostedAt = 0;
    private static volatile long msgExpiresAt = 0;
    private static volatile int msgTtlMin = 0;

    private static HandlerThread uiThread;
    private static Handler ui;
    private static FxView fxView;

    private static final Runnable END_RUNNABLE = () -> endSessionInternal();
    private static final Runnable MSG_EXPIRE_RUNNABLE =
            () -> clearMessageInternal("expired");

    private static synchronized Handler ui() {
        if (ui == null) {
            uiThread = new HandlerThread("takeover-ui");
            uiThread.start();
            ui = new Handler(uiThread.getLooper());
        }
        return ui;
    }

    // ---- pure text (gate-suite tested) -----------------------------

    /** The pill's plain-words line for one action kind. Pure: no
     *  Android calls, so the gate suite can pin the wording. */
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
                base = "Muse is taking over this screen";
                break;
            case "key":
                base = keyText(keyName);
                break;
            default:
                base = "Muse is driving this phone";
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
        if (name == null) return "Muse is driving this phone";
        switch (name) {
            case "back": return "Muse went back";
            case "home": return "Muse went home";
            case "recents": return "Muse opened recents";
            case "notifications": return "Muse opened notifications";
            case "quick_settings": return "Muse opened quick settings";
            case "lock": return "Muse locked the screen";
            default: return "Muse is driving this phone";
        }
    }

    // ---- message pill pure logic (v1.45.0, gate-suite tested) -------

    /** Pure: clamp a message-pill TTL in minutes to 1..240. */
    public static int clampTtlMinutes(int ttlMinutes) {
        if (ttlMinutes < PILL_TTL_MIN_MIN) return PILL_TTL_MIN_MIN;
        if (ttlMinutes > PILL_TTL_MAX_MIN) return PILL_TTL_MAX_MIN;
        return ttlMinutes;
    }

    /** Pure: a raw TTL slot (pill_post's optional second arg) to
     *  minutes. Absent or unreadable is the default; a readable
     *  value is clamped. The gate refuses non-numeric slots before
     *  this is reached; the default here keeps the function total. */
    public static int parseTtlMinutes(String raw) {
        if (raw == null || raw.isEmpty()) return PILL_TTL_DEFAULT_MIN;
        try {
            return clampTtlMinutes(Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            return PILL_TTL_DEFAULT_MIN;
        }
    }

    /** Pure: clamp message text to the pill's sane length.
     *  Overlong text is truncated to PILL_TEXT_MAX chars with the
     *  ellipsis inside the budget. Null reads as empty. */
    public static String clampPillText(String text) {
        if (text == null) return "";
        if (text.length() <= PILL_TEXT_MAX) return text;
        return text.substring(0, PILL_TEXT_MAX - 3) + "...";
    }

    /** Pure (v1.55.0): pick the pill channel candidate index.
     *  importances[i] is candidate i's current importance, or -1
     *  when the channel does not exist yet. First absent or
     *  >= DEFAULT (3) candidate wins; when every candidate is
     *  degraded, the least-degraded one is the last resort. */
    public static int channelChoice(int[] importances) {
        int best = 0;
        for (int i = 0; i < importances.length; i++) {
            if (importances[i] < 0
                    || importances[i] >= NotificationManager.IMPORTANCE_DEFAULT) {
                return i;
            }
            if (importances[i] > importances[best]) best = i;
        }
        return best;
    }

    /** Pure (v1.55.0): label for a channel importance value. */
    public static String importanceLabel(int importance) {
        switch (importance) {
            case NotificationManager.IMPORTANCE_NONE: return "none";
            case NotificationManager.IMPORTANCE_MIN: return "min";
            case NotificationManager.IMPORTANCE_LOW: return "low";
            case NotificationManager.IMPORTANCE_DEFAULT: return "default";
            case NotificationManager.IMPORTANCE_HIGH: return "high";
            default: return "unknown(" + importance + ")";
        }
    }

    /** Pure (v1.55.0): should this takeover text actually
     *  re-notify, or is it an identical repost inside the dedupe
     *  window? A changed line always posts; so does the first
     *  post of a session (lastPostedAt == 0). */
    public static boolean shouldRepost(String lastText, long lastPostedAt,
                                       String text, long now) {
        if (lastPostedAt <= 0) return true;
        if (text == null || !text.equals(lastText)) return true;
        return now - lastPostedAt >= REPOST_DEDUPE_MS;
    }

    // ---- promotion logic (pure halves are gate-suite tested) -------

    /** The Live Updates runtime permission (API 36+). A literal:
     *  the Manifest.permission constant does not exist in the
     *  API 35 platform this project compiles against. */
    public static final String PROMOTED_PERMISSION =
            "android.permission.POST_PROMOTED_NOTIFICATIONS";
    /** First SDK with Live Updates (Android 16). */
    public static final int LIVE_UPDATE_MIN_SDK = 36;

    /**
     * Samsung One UI's Now Bar gate for third-party Live Updates:
     * Developer options "Live notifications for all apps" writes
     * this Settings.Secure key. It ships OFF (0 or unset) on
     * One UI 8.5/9; while off, the platform still grants promotion
     * (canPostPromotedNotifications() true, FLAG_PROMOTED_ONGOING
     * set, the shade card renders) but One UI SystemUI suppresses
     * the Now Bar pill and the status-bar chip for apps outside
     * its partner allowlist. That was the v1.43.1 "promoted but
     * invisible" root cause (diagnosed by agy, 2026-12-04). The
     * app READS and REPORTS this key only — it never writes it;
     * the Fold8's key was set to 1 by hand through the DA settings
     * lane on 2026-12-04 and the pill rendered on the next
     * lock-screen check.
     */
    public static final String NOWBAR_GATE_KEY =
            "enable_notification_nowbar_test";

    /** Pure: label for one raw gate value. -1 is the unset
     *  sentinel (the key was never written on this device). */
    public static String nowBarGateLabel(int raw) {
        if (raw == 1) return "on";
        if (raw == 0) return "off";
        if (raw == -1) return "unset";
        return "unknown(" + raw + ")";
    }

    /** Live read of the Now Bar gate, -1 sentinel for unset.
     *  Null when the read itself failed. READ ONLY. */
    public static Integer nowBarGateValue(Context ctx) {
        try {
            return Settings.Secure.getInt(
                    ctx.getContentResolver(), NOWBAR_GATE_KEY, -1);
        } catch (Exception e) {
            return null;
        }
    }

    /** Pure: ask for the permission only where it exists and is
     *  not yet held. */
    public static boolean shouldRequestPromotedPermission(int sdkInt,
                                                          boolean granted) {
        return sdkInt >= LIVE_UPDATE_MIN_SDK && !granted;
    }

    /**
     * Pure verdict for one pill post, from the recorded inputs.
     * Order is diagnostic: platform support first, then the grant
     * (the v1.43.0 failure: never requested, so never held), then
     * our own reflective styling, then the platform's can-post
     * answer (which folds in the user's per-app Live Updates
     * setting).
     */
    public static String promotionState(int sdkInt, boolean permissionGranted,
                                        Boolean canPostPromoted,
                                        boolean styleApplied,
                                        boolean requestApplied) {
        if (sdkInt < LIVE_UPDATE_MIN_SDK) return "unsupported_sdk";
        if (!permissionGranted) return "no_permission";
        if (!styleApplied || !requestApplied) return "style_failed";
        if (canPostPromoted == null) return "unknown";
        return canPostPromoted ? "promoted" : "platform_refused";
    }

    /** Live read: is the runtime permission held right now? */
    public static boolean promotedPermissionGranted(Context ctx) {
        try {
            return ctx.checkSelfPermission(PROMOTED_PERMISSION)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Live read, reflectively (API 36 method; this project compiles
     * against API 35): NotificationManager.canPostPromotedNotifications().
     * Null when the platform is too old or the read itself failed —
     * a failed read is recorded as a promotion failure, not hidden.
     */
    public static Boolean canPostPromoted(Context ctx) {
        if (Build.VERSION.SDK_INT < LIVE_UPDATE_MIN_SDK) return null;
        try {
            NotificationManager nm = (NotificationManager)
                    ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return null;
            Object r = NotificationManager.class
                    .getMethod("canPostPromotedNotifications").invoke(nm);
            return (r instanceof Boolean) ? (Boolean) r : null;
        } catch (Exception e) {
            notePromoFailure("canPost", e);
            return null;
        }
    }

    /** One-line state for the app UI: components, not a guess. */
    public static String promotionSummary(Context ctx) {
        int sdk = Build.VERSION.SDK_INT;
        if (sdk < LIVE_UPDATE_MIN_SDK) {
            return "n/a (Android API " + sdk + ", Live Updates need 36+)";
        }
        boolean g = promotedPermissionGranted(ctx);
        Boolean cp = canPostPromoted(ctx);
        String s = "permission " + (g ? "GRANTED" : "not granted")
                + " · platform can-post promoted: "
                + (cp == null ? "unknown" : cp.toString());
        Integer gate = nowBarGateValue(ctx);
        s += " · now bar gate: "
                + (gate == null ? "unknown" : nowBarGateLabel(gate));
        if (!"not_posted".equals(promoState)) {
            s += " · last pill: " + promoState;
        }
        if (!promoChannelId.isEmpty()) {
            s += " · channel: " + promoChannelId + "/"
                    + importanceLabel(promoChannelImportance);
        }
        if (promoActualPromoted != null) {
            s += " · actual promoted flag: " + promoActualPromoted;
        }
        return s;
    }

    /** First failure wins; later steps still run (the pill must
     *  post), but the record keeps the earliest thing that went
     *  wrong, with the reflective cause unwrapped. */
    private static void notePromoFailure(String step, Exception e) {
        if (!promoFailure.isEmpty()) return;
        Throwable t = e;
        if (t instanceof java.lang.reflect.InvocationTargetException
                && t.getCause() != null) {
            t = t.getCause();
        }
        promoFailure = step + ": " + t.getClass().getSimpleName()
                + (t.getMessage() == null ? "" : " " + t.getMessage());
    }

    // ---- action entry points (called from ScreenGestures /
    // ScreenRouter / ScreenCaptureService, on their threads) --------

    public static void tapFx(Context ctx, int xPx, int yPx) {
        rememberPoint(xPx, yPx);
        onAction(ctx, "tap", () -> {
            FxView v = fxView;
            if (v != null) v.addTap(xPx, yPx);
        });
    }

    public static void swipeFx(Context ctx, int x1, int y1, int x2, int y2,
                               long durMs) {
        rememberPoint(x2, y2);
        onAction(ctx, "swipe", () -> {
            FxView v = fxView;
            if (v != null) v.addSwipe(x1, y1, x2, y2, durMs);
        });
    }

    public static void findTapFx(Context ctx, int[] pointPx) {
        if (pointPx != null && pointPx.length == 2) {
            rememberPoint(pointPx[0], pointPx[1]);
            final int x = pointPx[0], y = pointPx[1];
            onAction(ctx, "find_tap", () -> {
                FxView v = fxView;
                if (v != null) v.addTap(x, y);
            });
        } else {
            onAction(ctx, "find_tap", null);
        }
    }

    public static void keyFx(Context ctx, String name) {
        onAction(ctx, "key:" + (name == null ? "" : name), null);
    }

    public static void textFx(Context ctx) {
        onAction(ctx, "text", null);
    }

    /** screen_shot: the pill says Muse is reading; the session
     *  counts a shot as activity like any other action. */
    public static void onRead(Context ctx) {
        onAction(ctx, "read", null);
    }

    /** MediaProjection stream start: a viewing session. */
    public static void onStreamingStart(Context ctx) {
        onAction(ctx, "viewing", null);
    }

    /**
     * Called by ScreenRouter.shot BEFORE the snapshot: if the last
     * action point is fresh, re-show it as a marker ripple and give
     * the overlay a beat to composite, so the captured frame itself
     * documents where the last action landed. Blocks the calling
     * (bridge) thread briefly; a shot already blocks for seconds.
     */
    public static void replayLastPoint(Context ctx) {
        try {
            int[] p = lastPointPx;
            if (p == null) return;
            if (System.currentTimeMillis() - lastPointAt > SHOT_MARKER_WINDOW_MS) return;
            if (!sessionActive) return;
            final CountDownLatch done = new CountDownLatch(1);
            final int x = p[0], y = p[1];
            ui().post(() -> {
                FxView v = fxView;
                if (v != null) v.addTap(x, y);
                done.countDown();
            });
            done.await(500, TimeUnit.MILLISECONDS);
            Thread.sleep(320);
        } catch (Exception ignored) {}
    }

    /** Explicit session end (screen_stop, stream teardown). */
    public static void endSession(Context ctx) {
        try {
            ui().post(() -> endSessionInternal());
        } catch (Exception ignored) {}
    }

    // ---- session core (UI thread) ----------------------------------

    private static void rememberPoint(int x, int y) {
        lastPointPx = new int[]{x, y};
        lastPointAt = System.currentTimeMillis();
    }

    private static void onAction(Context ctx, String kindWire,
                                   Runnable fx) {
        try {
            final Context app = ctx.getApplicationContext();
            final String kind = kindWire.startsWith("key:")
                    ? "key" : kindWire;
            final String keyName = kindWire.startsWith("key:")
                    ? kindWire.substring(4) : null;
            ui().post(() -> {
                long now = System.currentTimeMillis();
                lastActivityAt = now;
                if (!sessionActive) beginSessionInternal(app, now);
                if (fx != null) {
                    try { fx.run(); } catch (Exception ignored) {}
                }
                String label = currentAppLabel(app);
                String text = actionText(kind, keyName, label);
                lastText = text;
                postPill(app, text);
                Handler h = ui;
                if (h != null) {
                    h.removeCallbacks(END_RUNNABLE);
                    h.postDelayed(END_RUNNABLE, IDLE_TIMEOUT_MS);
                }
            });
        } catch (Exception ignored) {}
    }

    private static void beginSessionInternal(Context app, long now) {
        sessionActive = true;
        sessionStartedAt = now;
        attachOverlayInternal(app);
        BridgeLog.log(app, "SCREEN", "takeover session started (v1.43 visibility)");
    }

    private static void endSessionInternal() {
        if (!sessionActive && fxView == null) return;
        sessionActive = false;
        sessionStartedAt = 0;
        lastText = "";
        lastTakeoverPostedText = "";
        lastTakeoverPostedAt = 0;
        detachOverlayInternal();
        Context c = lastCtx;
        if (c != null) {
            try {
                NotificationManager nm = (NotificationManager)
                        c.getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) nm.cancel(NOTIF_ID);
            } catch (Exception ignored) {}
            BridgeLog.log(c, "SCREEN", "takeover session ended");
        }
    }

    private static volatile Context lastCtx;

    private static void attachOverlayInternal(Context app) {
        lastCtx = app;
        if (fxView != null) return;
        VoiceAccessibilityService s = VoiceAccessibilityService.instance;
        if (s == null) {
            if (!overlayLoggedDown) {
                overlayLoggedDown = true;
                BridgeLog.log(app, "SCREEN", "takeover overlay unavailable: "
                        + "accessibility service not running (pill still posts)");
            }
            overlayOk = false;
            return;
        }
        try {
            FxView v = new FxView(s);
            if (s.attachFxOverlay(v)) {
                fxView = v;
                overlayOk = true;
            } else {
                overlayOk = false;
                BridgeLog.log(app, "SCREEN", "takeover overlay attach refused");
            }
        } catch (Exception e) {
            overlayOk = false;
            BridgeLog.log(app, "SCREEN", "takeover overlay attach failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }

    private static void detachOverlayInternal() {
        FxView v = fxView;
        fxView = null;
        overlayOk = false;
        if (v == null) return;
        VoiceAccessibilityService s = VoiceAccessibilityService.instance;
        if (s != null) {
            try { s.detachFxOverlay(v); } catch (Exception ignored) {}
        }
    }

    // ---- the pill ---------------------------------------------------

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

    /**
     * The pill's small icon: the real Muse M (ic_stat_muse),
     * resolved by name. App sources never reference the generated
     * R class (the gate suite compiles them without aapt2's R),
     * and a failed lookup falls back to the stock glyph rather
     * than breaking the post.
     */
    private static int statIcon(Context app) {
        try {
            int id = app.getResources().getIdentifier(
                    "ic_stat_muse", "drawable", app.getPackageName());
            if (id != 0) return id;
        } catch (Exception ignored) {}
        return android.R.drawable.presence_video_online;
    }

    /**
     * v1.55.0: resolve (creating if needed) a pill channel whose
     * importance is at least DEFAULT, and retire the legacy
     * "takeover" channel. Android never raises a user-locked
     * importance and recreating a deleted id restores its old
     * settings, so the only reliable repair for a degraded
     * channel is a fresh id. The chosen id + read-back importance
     * are recorded for snapshot()/statusText(). DEFAULT, not
     * HIGH: the pill is ongoing status, and HIGH would peek on
     * posts; promotion, not importance, is what surfaces it.
     */
    private static String ensureChannel(NotificationManager nm) {
        int[] importances = new int[CHANNEL_CANDIDATES.length];
        for (int i = 0; i < CHANNEL_CANDIDATES.length; i++) {
            NotificationChannel existing =
                    nm.getNotificationChannel(CHANNEL_CANDIDATES[i]);
            importances[i] = existing == null ? -1 : existing.getImportance();
        }
        String id = CHANNEL_CANDIDATES[channelChoice(importances)];
        NotificationChannel ch = new NotificationChannel(
                id, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT);
        ch.setSound(null, null);
        ch.setDescription("Live status while Muse drives this phone");
        nm.createNotificationChannel(ch);
        NotificationChannel readBack = nm.getNotificationChannel(id);
        promoChannelId = id;
        promoChannelImportance = readBack == null ? -1 : readBack.getImportance();
        try { nm.deleteNotificationChannel(LEGACY_CHANNEL); }
        catch (Exception ignored) {}
        return id;
    }

    /**
     * The ONE construction path for both pills (the takeover pill
     * and the v1.45.0 message pill): same channel, same styling,
     * same promotion machinery — the two surfaces differ only in
     * notification id, title, text, and PendingIntent request code.
     * v1.43.1: promotion inputs are READ and RECORDED on every
     * post — the grant, the platform's can-post answer, and (in
     * applyLiveUpdateStyle) each reflective step's outcome.
     * v1.43.0 assumed all of it and swallowed every failure, which
     * is why a never-requested permission silently cost the pill
     * its promotion all night. Null when there is no notification
     * service or the build itself failed.
     */
    private static Notification buildPillNotification(Context app, String title,
                                                      String text, int requestCode) {
        NotificationManager nm = (NotificationManager)
                app.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return null;
        String channelId = ensureChannel(nm);
        promoStyleOk = false;
        promoRequestOk = false;
        promoCriticalOk = false;
        promoCriticalVia = "";
        promoStyledOk = false;
        promoFailure = "";
        promoPermGranted = promotedPermissionGranted(app);
        promoCanPost = canPostPromoted(app);
        Integer gate = nowBarGateValue(app);
        if (gate != null) promoNowBarGate = gate;
        Intent open = new Intent(app, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(app, requestCode, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = new Notification.Builder(app, channelId)
                .setSmallIcon(statIcon(app))
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                // v1.44.0 (LiveBridge parity, from the agy
                // decomposition): public lock-screen visibility,
                // progress category, no timestamp, and the accent
                // that tints the One UI pill/chip (v1.44.1: Muse
                // blue; the touch-overlay effects keep the
                // takeover pink).
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_PROGRESS)
                .setShowWhen(false)
                .setColor(ACCENT_MUSE_BLUE);
        applyLiveUpdateStyle(b, text);
        return b.build();
    }

    private static void postPill(Context app, String text) {
        try {
            long now = System.currentTimeMillis();
            if (!shouldRepost(lastTakeoverPostedText, lastTakeoverPostedAt,
                              text, now)) {
                return; // identical line, still live; idle timer already extended
            }
            NotificationManager nm = (NotificationManager)
                    app.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Notification n = buildPillNotification(
                    app, TAKEOVER_TITLE, text, NOTIF_ID);
            if (n == null) return;
            nm.notify(NOTIF_ID, n);
            lastTakeoverPostedText = text;
            lastTakeoverPostedAt = now;
            recordPromotionVerdict(app);
            verifyPosted(app, NOTIF_ID);
        } catch (Exception e) {
            BridgeLog.log(app, "SCREEN", "takeover pill failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }

    /** Compute the verdict from the recorded inputs and log it on
     *  change (the pill posts per action; the log must not). */
    private static void recordPromotionVerdict(Context app) {
        String state = promotionState(Build.VERSION.SDK_INT,
                promoPermGranted, promoCanPost, promoStyleOk, promoRequestOk);
        promoState = state;
        String key = state + "|" + promoFailure + "|" + promoNowBarGate
                + "|" + promoChannelId + "|" + promoChannelImportance
                + "|" + promoActualPromoted + "|" + promoCriticalVia;
        if (!key.equals(promoLoggedKey)) {
            promoLoggedKey = key;
            BridgeLog.log(app, "SCREEN", "promotion state=" + state
                    + " sdk=" + Build.VERSION.SDK_INT
                    + " perm=" + promoPermGranted
                    + " canPost=" + promoCanPost
                    + " style=" + promoStyleOk
                    + " request=" + promoRequestOk
                    + " critical=" + promoCriticalOk
                    + " styled=" + promoStyledOk
                    + " critical_via=" + promoCriticalVia
                    + " channel=" + promoChannelId + "/"
                    + importanceLabel(promoChannelImportance)
                    + " actual_promoted=" + promoActualPromoted
                    + " promotable=" + promoPromotable
                    + " nowbar_gate=" + nowBarGateLabel(promoNowBarGate)
                    + (promoFailure.isEmpty() ? "" : " failure=" + promoFailure));
        }
    }

    /**
     * v1.55.0: read the POSTED notification back and record what
     * the platform actually did: FLAG_PROMOTED_ONGOING,
     * hasPromotableCharacteristics(), the channel importance it
     * landed on, and the short critical text extra. Immediate
     * read plus one settled re-read at 1.5 s (notify is async
     * into NotificationManagerService); only the settled read may
     * downgrade the verdict to posted_not_promoted.
     */
    private static void verifyPosted(Context app, int notifId) {
        readBackOnce(app, notifId, false);
        Handler h = ui;
        if (h != null) {
            h.postDelayed(() -> {
                boolean stillWanted = notifId == MSG_NOTIF_ID
                        ? msgActive : sessionActive;
                if (stillWanted) readBackOnce(app, notifId, true);
            }, 1500);
        }
    }

    private static void readBackOnce(Context app, int notifId, boolean settled) {
        try {
            NotificationManager nm = (NotificationManager)
                    app.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            for (StatusBarNotification sbn : nm.getActiveNotifications()) {
                if (sbn.getId() != notifId) continue;
                Notification n = sbn.getNotification();
                if (n == null) return;
                try {
                    int flag = Notification.class
                            .getField("FLAG_PROMOTED_ONGOING").getInt(null);
                    promoActualPromoted = (n.flags & flag) != 0;
                } catch (Exception e) {
                    promoActualPromoted = null;
                }
                try {
                    Object r = Notification.class
                            .getMethod("hasPromotableCharacteristics").invoke(n);
                    promoPromotable = (r instanceof Boolean) ? (Boolean) r : null;
                } catch (Exception e) {
                    promoPromotable = null;
                }
                try {
                    NotificationChannel ch =
                            nm.getNotificationChannel(n.getChannelId());
                    if (ch != null) {
                        promoChannelId = ch.getId();
                        promoChannelImportance = ch.getImportance();
                    }
                } catch (Exception ignored) {}
                try {
                    CharSequence crit = n.extras == null ? null
                            : n.extras.getCharSequence("android.shortCriticalText");
                    promoCriticalReadback = crit == null ? "" : crit.toString();
                } catch (Exception ignored) {}
                if (settled && Boolean.FALSE.equals(promoActualPromoted)
                        && "promoted".equals(promoState)) {
                    promoState = "posted_not_promoted";
                } else if (Boolean.TRUE.equals(promoActualPromoted)
                        && "posted_not_promoted".equals(promoState)) {
                    promoState = "promoted";
                }
                recordPromotionVerdict(app);
                return;
            }
        } catch (Exception ignored) {}
    }

    // ---- the message pill (v1.45.0) ----------------------------------
    // A free-standing promoted Live Update carrying one short
    // message from Muse, under MSG_NOTIF_ID — fully independent of
    // the takeover session: postPill / endSessionInternal only ever
    // touch NOTIF_ID, and nothing here touches NOTIF_ID. Auto-
    // expire runs on the same UI Handler as the session idle
    // timeout (this codebase's timed-work primitive); a re-post
    // replaces the message and re-arms the expiry.

    /** Entry point for the pill_post / pill_clear templates
     *  (ShellBridge routes the gated ops here). Never throws. */
    public static LoopbackAdb.Result executePillMessage(Context ctx, String op,
                                                        String[] args) {
        long t0 = System.currentTimeMillis();
        try {
            final Context app = ctx.getApplicationContext();
            lastCtx = app;
            if ("pill_clear".equals(op)) {
                ui().post(() -> clearMessageInternal("command"));
                return new LoopbackAdb.Result(true, "pill_cleared",
                        System.currentTimeMillis() - t0, null);
            }
            // pill_post: args = {text, ttlRaw} from checkPillPost.
            final String text = (args != null && args.length > 0) ? args[0] : "";
            final String ttlRaw = (args != null && args.length > 1) ? args[1] : "";
            final int ttlMin = parseTtlMinutes(ttlRaw);
            final String clamped = clampPillText(text);
            final CountDownLatch done = new CountDownLatch(1);
            final boolean[] posted = new boolean[1];
            ui().post(() -> {
                posted[0] = postMessageInternal(app, clamped, ttlMin);
                done.countDown();
            });
            done.await(5, TimeUnit.SECONDS);
            if (!posted[0]) {
                return new LoopbackAdb.Result(false, "",
                        System.currentTimeMillis() - t0, "pill_post_failed");
            }
            return new LoopbackAdb.Result(true,
                    "pill_posted ttl_min=" + ttlMin + " expires_at=" + msgExpiresAt,
                    System.currentTimeMillis() - t0, null);
        } catch (Exception e) {
            return new LoopbackAdb.Result(false, "",
                    System.currentTimeMillis() - t0,
                    e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }

    /** UI thread: post (or replace) the message pill and (re)arm
     *  its expiry. False when the post itself failed. */
    private static boolean postMessageInternal(Context app, String text,
                                               int ttlMin) {
        lastCtx = app;
        try {
            NotificationManager nm = (NotificationManager)
                    app.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return false;
            Notification n = buildPillNotification(
                    app, MSG_TITLE, text, MSG_NOTIF_ID);
            if (n == null) return false;
            nm.notify(MSG_NOTIF_ID, n);
            recordPromotionVerdict(app);
            verifyPosted(app, MSG_NOTIF_ID);
            long now = System.currentTimeMillis();
            msgActive = true;
            msgText = text;
            msgPostedAt = now;
            msgTtlMin = ttlMin;
            msgExpiresAt = now + ttlMin * 60_000L;
            Handler h = ui;
            if (h != null) {
                h.removeCallbacks(MSG_EXPIRE_RUNNABLE);
                h.postDelayed(MSG_EXPIRE_RUNNABLE, ttlMin * 60_000L);
            }
            BridgeLog.log(app, "PILL", "message posted ttl_min=" + ttlMin
                    + " text=\"" + text + "\"");
            return true;
        } catch (Exception e) {
            BridgeLog.log(app, "PILL", "message post failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
            return false;
        }
    }

    /** UI thread: cancel the message pill (never the takeover
     *  pill) and disarm its expiry. Idempotent. */
    private static void clearMessageInternal(String why) {
        Handler h = ui;
        if (h != null) h.removeCallbacks(MSG_EXPIRE_RUNNABLE);
        if (!msgActive) return;
        msgActive = false;
        msgText = "";
        msgPostedAt = 0;
        msgExpiresAt = 0;
        msgTtlMin = 0;
        Context c = lastCtx;
        if (c == null) return;
        try {
            NotificationManager nm = (NotificationManager)
                    c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(MSG_NOTIF_ID);
        } catch (Exception ignored) {}
        BridgeLog.log(c, "PILL", "message cleared (" + why + ")");
    }

    /**
     * Android 16 Live Updates, reflectively (this project compiles
     * against API 35, where ProgressStyle / setRequestPromotedOngoing
     * do not exist yet). Every step's outcome is RECORDED (v1.43.1 —
     * v1.43.0 swallowed them all): the statics feed snapshot(), the
     * app UI, and the BridgeLog verdict line. A failed step leaves
     * the standard ongoing notification, which remains the fallback.
     * Promotion itself additionally needs the runtime permission —
     * requested by MainActivity, grantable via the
     * promoted_perm_grant shell template.
     */
    private static void applyLiveUpdateStyle(Notification.Builder b, String text) {
        if (Build.VERSION.SDK_INT < LIVE_UPDATE_MIN_SDK) return;
        // v1.44.0: the builder-side indeterminate progress that
        // LiveBridge pairs with its indeterminate ProgressStyle.
        b.setProgress(0, 0, true);
        try {
            Class<?> psClass = Class.forName("android.app.Notification$ProgressStyle");
            Object style = psClass.getConstructor().newInstance();
            boolean styled = false;
            try {
                psClass.getMethod("setProgressIndeterminate", boolean.class)
                        .invoke(style, true);
                styled = true;
            } catch (NoSuchMethodException ignored) {}
            if (!styled) {
                psClass.getMethod("setProgress", int.class).invoke(style, 50);
                styled = true;
            }
            // v1.44.0: styled-by-progress, reflectively like the
            // rest; recorded in promoStyledOk, never swallowed.
            try {
                psClass.getMethod("setStyledByProgress", boolean.class)
                        .invoke(style, true);
                promoStyledOk = true;
            } catch (Exception e) {
                notePromoFailure("styledByProgress", e);
            }
            b.setStyle((Notification.Style) style);
            promoStyleOk = true;
        } catch (Exception e) {
            notePromoFailure("style", e);
        }
        try {
            Notification.Builder.class
                    .getMethod("setRequestPromotedOngoing", boolean.class)
                    .invoke(b, true);
            promoRequestOk = true;
        } catch (Exception e) {
            notePromoFailure("request", e);
        }
        // v1.55.0: Android 16's Builder.setShortCriticalText takes
        // a String, not a CharSequence. Through v1.54.1 this
        // lookup asked for CharSequence, threw
        // NoSuchMethodException on every post, and the failure was
        // recorded where nothing remote could see it: the chip
        // text never landed (no android.shortCriticalText extra in
        // dumpsys, 2026-12-16). Try String, then CharSequence,
        // and also set the extra directly as a belt-and-braces
        // path; record which paths landed.
        boolean builderOk = false;
        String via = "";
        try {
            Notification.Builder.class
                    .getMethod("setShortCriticalText", String.class)
                    .invoke(b, SHORT_CRITICAL_TEXT);
            builderOk = true;
            via = "string";
        } catch (Exception e1) {
            try {
                Notification.Builder.class
                        .getMethod("setShortCriticalText", CharSequence.class)
                        .invoke(b, SHORT_CRITICAL_TEXT);
                builderOk = true;
                via = "charsequence";
            } catch (Exception e2) {
                notePromoFailure("criticalText", e2);
            }
        }
        boolean extraOk = false;
        try {
            Bundle extras = new Bundle();
            extras.putCharSequence("android.shortCriticalText",
                    SHORT_CRITICAL_TEXT);
            b.addExtras(extras);
            extraOk = true;
        } catch (Exception e) {
            if (!builderOk) notePromoFailure("criticalExtra", e);
        }
        promoCriticalOk = builderOk || extraOk;
        promoCriticalVia = via + (extraOk ? (via.isEmpty() ? "extra" : "+extra") : "");
    }

    // ---- reporting ----------------------------------------------------

    /** Report/UI state: session facts + the recorded promotion
     *  state, never frame data. */
    public static JSONObject snapshot() {
        JSONObject o = new JSONObject();
        try {
            o.put("active", sessionActive);
            o.put("overlay", overlayOk);
            if (sessionStartedAt > 0) o.put("started_at", sessionStartedAt);
            if (!lastText.isEmpty()) o.put("last_action", lastText);
            if (lastActivityAt > 0) o.put("last_action_at", lastActivityAt);
            JSONObject p = new JSONObject();
            p.put("state", promoState);
            p.put("sdk", Build.VERSION.SDK_INT);
            p.put("permission_granted", promoPermGranted);
            if (promoCanPost != null) {
                p.put("can_post_promoted", promoCanPost.booleanValue());
            }
            p.put("style_applied", promoStyleOk);
            p.put("request_applied", promoRequestOk);
            p.put("critical_text_applied", promoCriticalOk);
            p.put("critical_text_via", promoCriticalVia);
            p.put("critical_text_readback", promoCriticalReadback);
            p.put("channel_id", promoChannelId);
            p.put("channel_importance", promoChannelImportance);
            p.put("channel_importance_label",
                    importanceLabel(promoChannelImportance));
            if (promoActualPromoted != null) {
                p.put("actual_promoted_flag", promoActualPromoted.booleanValue());
            }
            if (promoPromotable != null) {
                p.put("promotable_characteristics", promoPromotable.booleanValue());
            }
            p.put("styled_by_progress", promoStyledOk);
            p.put("nowbar_gate", nowBarGateLabel(promoNowBarGate));
            p.put("nowbar_gate_raw", promoNowBarGate);
            if (!promoFailure.isEmpty()) p.put("last_failure", promoFailure);
            o.put("promotion", p);
            JSONObject m = new JSONObject();
            m.put("active", msgActive);
            m.put("notif_id", MSG_NOTIF_ID);
            if (msgActive) {
                m.put("text", msgText);
                m.put("posted_at", msgPostedAt);
                m.put("expires_at", msgExpiresAt);
                m.put("ttl_min", msgTtlMin);
            }
            o.put("message_pill", m);
        } catch (Exception ignored) {}
        return o;
    }

    /** v1.55.0: promotion + message-pill state ride EVERY
     *  screen_status, session or not. Through v1.54.1 an idle
     *  phone reported only takeover=off, hiding exactly the
     *  state needed to diagnose a missing pill. */
    public static String statusText() {
        StringBuilder sb = new StringBuilder();
        sb.append(" takeover=").append(sessionActive ? "on" : "off");
        sb.append(" overlay=").append(overlayOk);
        sb.append(" promo=").append(promoState);
        sb.append(" channel=").append(promoChannelId.isEmpty() ? "?" : promoChannelId)
          .append("/").append(importanceLabel(promoChannelImportance));
        sb.append(" actual_promoted=").append(promoActualPromoted);
        sb.append(" critical=").append(promoCriticalOk)
          .append("(").append(promoCriticalVia).append(")");
        sb.append(" nowbar_gate=").append(nowBarGateLabel(promoNowBarGate));
        if (msgActive) {
            sb.append(" msg_pill=\"").append(msgText)
              .append("\" expires_at=").append(msgExpiresAt);
        } else {
            sb.append(" msg_pill=off");
        }
        if (sessionActive && !lastText.isEmpty()) {
            sb.append(" last=\"").append(lastText).append("\"");
        }
        if (!promoFailure.isEmpty()) {
            sb.append(" promo_failure=\"").append(promoFailure).append("\"");
        }
        return sb.toString();
    }

    // ---- the overlay view ----------------------------------------------

    /**
     * Full-screen, never-touchable canvas for the touch indicators.
     * Effects age out on their own; the draw loop runs only while at
     * least one effect is alive.
     */
    public static final class FxView extends View {
        private static final class Fx {
            boolean swipe;
            int x1, y1, x2, y2;
            long t0;      // SystemClock.uptimeMillis at dispatch
            long durMs;   // swipe stroke duration (taps: 0)
            long lifeMs() {
                return swipe ? durMs + SWIPE_FADE_MS : TAP_LIFE_MS;
            }
        }

        private final List<Fx> effects = new ArrayList<>();
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint trailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;

        public FxView(Context ctx) {
            super(ctx);
            density = ctx.getResources().getDisplayMetrics().density;
            ringPaint.setStyle(Paint.Style.STROKE);
            trailPaint.setStyle(Paint.Style.STROKE);
            trailPaint.setStrokeCap(Paint.Cap.ROUND);
        }

        private float dp(float v) { return v * density; }

        public void addTap(int x, int y) {
            Fx f = new Fx();
            f.swipe = false;
            f.x1 = x; f.y1 = y;
            f.t0 = SystemClock.uptimeMillis();
            synchronized (effects) { effects.add(f); }
            postInvalidate();
        }

        public void addSwipe(int x1, int y1, int x2, int y2, long durMs) {
            Fx f = new Fx();
            f.swipe = true;
            f.x1 = x1; f.y1 = y1; f.x2 = x2; f.y2 = y2;
            f.durMs = Math.max(50, durMs);
            f.t0 = SystemClock.uptimeMillis();
            synchronized (effects) { effects.add(f); }
            postInvalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            long now = SystemClock.uptimeMillis();
            boolean alive = false;
            synchronized (effects) {
                Iterator<Fx> it = effects.iterator();
                while (it.hasNext()) {
                    Fx f = it.next();
                    long age = now - f.t0;
                    if (age > f.lifeMs()) {
                        it.remove();
                        continue;
                    }
                    alive = true;
                    if (f.swipe) drawSwipe(canvas, f, age);
                    else drawTap(canvas, f, age);
                }
            }
            if (alive) postInvalidateDelayed(16);
        }

        private void drawTap(Canvas canvas, Fx f, long age) {
            float p = age / (float) TAP_LIFE_MS; // 0..1
            float ease = 1f - (1f - p) * (1f - p);
            int alpha = (int) (255 * (1f - p));
            // Expanding ring: white core stroke + accent outer stroke
            // so it reads on light and dark content alike.
            float r = dp(9 + 30 * ease);
            ringPaint.setStrokeWidth(dp(2.5f));
            ringPaint.setColor(Color.argb(alpha, 255, 255, 255));
            canvas.drawCircle(f.x1, f.y1, r + dp(1.5f), ringPaint);
            ringPaint.setColor(Color.argb(alpha, 0xE8, 0x5A, 0x8C));
            canvas.drawCircle(f.x1, f.y1, r, ringPaint);
            // Center dot, shrinking slightly as the ring expands.
            float dr = dp(7 - 2.5f * p);
            dotPaint.setStyle(Paint.Style.FILL);
            dotPaint.setColor(Color.argb(alpha, 0xE8, 0x5A, 0x8C));
            canvas.drawCircle(f.x1, f.y1, dr, dotPaint);
            dotPaint.setColor(Color.argb(alpha, 255, 255, 255));
            canvas.drawCircle(f.x1, f.y1, dr * 0.45f, dotPaint);
        }

        private void drawSwipe(Canvas canvas, Fx f, long age) {
            float frac;
            int alpha;
            if (age < f.durMs) {
                frac = age / (float) f.durMs;
                alpha = 235;
            } else {
                frac = 1f;
                float fp = (age - f.durMs) / (float) SWIPE_FADE_MS;
                alpha = (int) (235 * (1f - fp));
            }
            float ex = f.x1 + (f.x2 - f.x1) * frac;
            float ey = f.y1 + (f.y2 - f.y1) * frac;
            trailPaint.setStrokeWidth(dp(5));
            trailPaint.setColor(Color.argb(alpha, 255, 255, 255));
            canvas.drawLine(f.x1, f.y1, ex, ey, trailPaint);
            trailPaint.setStrokeWidth(dp(3));
            trailPaint.setColor(Color.argb(alpha, 0xE8, 0x5A, 0x8C));
            canvas.drawLine(f.x1, f.y1, ex, ey, trailPaint);
            dotPaint.setStyle(Paint.Style.FILL);
            dotPaint.setColor(Color.argb(alpha, 0xE8, 0x5A, 0x8C));
            canvas.drawCircle(f.x1, f.y1, dp(5), dotPaint);
            canvas.drawCircle(ex, ey, dp(6.5f), dotPaint);
            dotPaint.setColor(Color.argb(alpha, 255, 255, 255));
            canvas.drawCircle(ex, ey, dp(3), dotPaint);
        }
    }
}
