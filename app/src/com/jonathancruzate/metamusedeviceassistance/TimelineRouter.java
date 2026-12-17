package com.jonathancruzate.metamusedeviceassistance;

import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * TimelineRouter — the host side of the Muse Timeline plugin bus
 * (v1.56.0, Jonathan's order 2026-12-16 "Register it first").
 *
 * Muse Timeline (com.jonathancruzate.metamusetimeline v2.0.0) is
 * ONE plugin app with two namespaces that never alias:
 * timeline_* is Google Maps Timeline export sync, place_* is
 * on-device stops/trips recording and search, app_status /
 * merged_status report both halves. This host routes by op name
 * only and never interprets Timeline semantics; the plugin owns
 * recording, the export driver, and every status shape.
 *
 * Transport is the family contract {op, arg, nonce, reply
 * PendingIntent} in, {nonce, ok, out, error} back, signature-
 * guarded by the plugin's COMMANDS permission, which this host
 * holds by family signature. Primary endpoint is the plugin's
 * TimelineService foreground service (specialUse type, safe to
 * start without location permission; it replies since plugin
 * v2.0.1). The no-UI TimelineCommandActivity is the fallback
 * only when the service start itself throws: a background
 * activity start from this host is BAL-blocked (proven live
 * 2026-12-16, first routed timeline_status timed out at 40 s),
 * and falling back after a successful service start would
 * execute the op twice.
 *
 * A timeout is a typed failure, never a retry: timeline_export
 * and timeline_sync drive the phone's export UI and may wait on
 * Jonathan's fingerprint (the plugin's own export latch is
 * 300 s), so those ops get a window past it; a router timeout
 * never cancels work already running inside the plugin.
 */
public final class TimelineRouter {
    private TimelineRouter() {}

    static final String PLUGIN_PKG = "com.jonathancruzate.metamusetimeline";
    static final String PLUGIN_SERVICE =
            "com.jonathancruzate.metamusetimeline.TimelineService";
    static final String PLUGIN_ACTIVITY =
            "com.jonathancruzate.metamusetimeline.TimelineCommandActivity";
    static final String ACTION_COMMAND =
            "com.jonathancruzate.metamusetimeline.action.COMMAND";

    static final class Slot {
        final CountDownLatch latch = new CountDownLatch(1);
        volatile boolean ok;
        volatile String out;
        volatile String error;
    }

    private static final Map<String, Slot> SLOTS = new ConcurrentHashMap<>();

    /** Called by TimelineResultReceiver when the plugin replies. */
    static void deliver(String nonce, boolean ok, String out, String error) {
        if (nonce == null) return;
        Slot s = SLOTS.get(nonce);
        if (s == null) return;
        s.ok = ok;
        s.out = out;
        s.error = error;
        s.latch.countDown();
    }

    /** True when the op is one this router owns (exact contract set). */
    static boolean isTimelineOp(String op) {
        if (op == null) return false;
        switch (op) {
            case "timeline_status":
            case "timeline_export":
            case "timeline_upload":
            case "timeline_sync":
            case "place_status":
            case "place_day":
            case "place_range":
            case "place_search":
            case "place_places":
            case "place_current":
            case "place_add":
            case "place_delete":
            case "place_test_webhook":
            case "place_export":
            case "place_start":
            case "place_stop":
            case "app_status":
            case "merged_status":
                return true;
            default:
                return false;
        }
    }

    /** Execute one routed Timeline op. Never throws. */
    public static LoopbackAdb.Result execute(Context ctx, String op, String arg) {
        long t0 = System.currentTimeMillis();
        if (!isTimelineOp(op)) {
            return fail(t0, "unknown_op: " + op);
        }
        try {
            ctx.getPackageManager().getPackageInfo(PLUGIN_PKG, 0);
        } catch (PackageManager.NameNotFoundException e) {
            return fail(t0, "plugin_not_installed: Muse Timeline plugin app is not installed");
        }
        String nonce = UUID.randomUUID().toString();
        Slot slot = new Slot();
        SLOTS.put(nonce, slot);
        try {
            Intent reply = new Intent(ctx, TimelineResultReceiver.class);
            reply.putExtra("nonce", nonce);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, nonce.hashCode(), reply,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);

            Intent i = new Intent(ACTION_COMMAND);
            i.putExtra("op", op);
            if (arg != null) i.putExtra("arg", arg);
            i.putExtra("nonce", nonce);
            i.putExtra("reply", pi);

            // Primary route: the plugin's foreground service.
            // Fallback: its no-UI command activity (same extras),
            // only when the service start itself is refused.
            Exception serviceError = null;
            try {
                Intent svc = new Intent(i);
                svc.setComponent(new ComponentName(PLUGIN_PKG, PLUGIN_SERVICE));
                ctx.startForegroundService(svc);
            } catch (Exception e) {
                serviceError = e;
            }
            if (serviceError != null) {
                try {
                    Intent act = new Intent(i);
                    act.setComponent(new ComponentName(PLUGIN_PKG, PLUGIN_ACTIVITY));
                    act.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_NO_ANIMATION);
                    ctx.startActivity(act);
                } catch (Exception e2) {
                    return fail(t0, "plugin_unreachable: service start failed ("
                            + serviceError.getClass().getSimpleName() + ": "
                            + serviceError.getMessage() + "); activity start failed ("
                            + e2.getClass().getSimpleName() + ": " + e2.getMessage() + ")");
                }
            }

            long timeoutMs = timeoutFor(op);
            boolean done = slot.latch.await(timeoutMs, TimeUnit.MILLISECONDS);
            long ms = System.currentTimeMillis() - t0;
            if (!done) {
                return new LoopbackAdb.Result(false, "", ms,
                        "plugin_timeout: no result from the Muse Timeline plugin within "
                                + timeoutMs + "ms");
            }
            BridgeLog.log(ctx, "TIMELINE", op + " -> ok=" + slot.ok + " " + ms + "ms"
                    + (slot.error != null ? " error=" + slot.error : ""));
            if (slot.ok) {
                return new LoopbackAdb.Result(true,
                        slot.out == null ? "" : slot.out, ms, null);
            }
            return new LoopbackAdb.Result(false, "", ms,
                    slot.error == null ? "plugin_error" : slot.error);
        } catch (Exception e) {
            return fail(t0, e.getClass().getSimpleName() + " " + e.getMessage());
        } finally {
            SLOTS.remove(nonce);
        }
    }

    private static long timeoutFor(String op) {
        // Export/sync drive the export UI and may wait on a
        // fingerprint; the plugin's export latch is 300 s.
        if ("timeline_export".equals(op) || "timeline_sync".equals(op)) {
            return 330_000;
        }
        if ("timeline_upload".equals(op)) return 120_000;
        return 40_000;
    }

    private static LoopbackAdb.Result fail(long t0, String error) {
        return new LoopbackAdb.Result(false, "",
                System.currentTimeMillis() - t0, error);
    }
}
