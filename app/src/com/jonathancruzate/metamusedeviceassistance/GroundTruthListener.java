package com.jonathancruzate.metamusedeviceassistance;

import android.app.Notification;
import android.content.Context;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.List;

/**
 * Ground truth, on-device (v1.48.0: census-primary).
 *
 * PRIMARY source — the census, from two public surfaces, with NO
 * routine fired (evidence + design:
 * docs/census-inventory-2026-12-05.md):
 *  - Running routines: the Modes and Routines app posts one
 *    ongoing notification per running routine (channel
 *    routine_channel_id). The listener rebuilds the census from
 *    getActiveNotifications() on connect and on every Routines
 *    notification posted/removed — a complete list, never the
 *    dump's truncated "A, B, or N others".
 *  - Current Mode: Settings.Global mode_display_name /
 *    mode_enabled, the system's own scalar (the same one the
 *    dump's field 1 reported), re-read on every census rebuild
 *    and every bridge cycle. Independent of any routine, so a
 *    drifted latch (mode active, switch not running) is directly
 *    detectable.
 *
 * FALLBACK + SHADOW — the "Device Status" dump notification
 * (DumpParser) is still parsed when it lands, stored separately,
 * and shadow-compared against the census; it becomes primary
 * only when the census is unavailable (listener not connected).
 * Nothing fires the "Device status full" routine to refresh
 * ground truth.
 *
 * The primary (mode, running) is published into the same Store
 * ground-truth keys (K_GT_*) the reconciler has always consumed,
 * with K_GT_SOURCE naming the source that produced it.
 */
public class GroundTruthListener extends NotificationListenerService {

    /** Quiet-window for cycle re-confirmation: while the census is
     *  live, a settings re-read that finds the same mode refreshes
     *  K_GT_AT at most this often (content CHANGES always refresh
     *  immediately via the census/dump paths). */
    static final long RECONFIRM_MS = 10 * 60 * 1000;

    @Override
    public void onListenerConnected() {
        if (DeviceProfile.isTv(this)) {
            BridgeLog.log(this, "LISTENER", "tv profile: ground-truth listener inert (phone surface gated off)");
            return;
        }
        BridgeLog.log(this, "LISTENER", "connected");
        Store.put(this, Store.K_CENSUS_LIVE, true);
        rebuildCensus("connect");
    }

    @Override
    public void onListenerDisconnected() {
        BridgeLog.log(this, "LISTENER", "disconnected");
        Store.put(this, Store.K_CENSUS_LIVE, false);
        // Census no longer event-live: fall back to the dump if
        // one is on record.
        publishPrimary(this);
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        // Ground-truth parsing path FIRST and unchanged (v1.6 design §4).
        handle(sbn, "posted");
        forwardPush(sbn, "posted");
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn != null && Probe.ROUTINES_PKG.equals(sbn.getPackageName())) {
            BridgeLog.log(this, "LISTENER", "routines notification removed: "
                    + titleOf(sbn.getNotification()));
            // A removed per-routine notification changes the census.
            if (CensusParser.ROUTINE_CHANNEL.equals(channelOf(sbn))) {
                rebuildCensus("removed");
            }
        }
        forwardPush(sbn, "removed");
    }

    // ---- census ----

    /** The system's current Mode from Settings.Global — readable
     *  by any app, no permission. "None" when no mode is enabled. */
    public static String readSettingsMode(Context ctx) {
        try {
            String name = Settings.Global.getString(
                    ctx.getContentResolver(), "mode_display_name");
            int enabled;
            try {
                enabled = Settings.Global.getInt(
                        ctx.getContentResolver(), "mode_enabled");
            } catch (Settings.SettingNotFoundException e) {
                enabled = (name == null || name.trim().isEmpty()) ? 0 : 1;
            }
            return CensusParser.modeFromSettings(name, enabled != 0);
        } catch (Exception e) {
            return "None";
        }
    }

    /** Rebuild the census from the live shade + Settings, store
     *  it, and re-publish the primary ground truth. */
    private void rebuildCensus(String how) {
        try {
            StatusBarNotification[] active = getActiveNotifications();
            List<CensusParser.Notif> notifs = new ArrayList<>();
            if (active != null) {
                for (StatusBarNotification sbn : active) {
                    if (sbn == null || !Probe.ROUTINES_PKG.equals(sbn.getPackageName())) continue;
                    Notification n = sbn.getNotification();
                    if (n == null) continue;
                    notifs.add(new CensusParser.Notif(
                            n.getChannelId(),
                            titleOf(n),
                            (n.flags & Notification.FLAG_ONGOING_EVENT) != 0,
                            (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0));
                }
            }
            List<String> names = CensusParser.runningNames(notifs);
            String running = CensusParser.joinRunning(names);
            String mode = readSettingsMode(this);
            String prevRunning = Store.get(this, Store.K_CENSUS_RUNNING, "");
            String prevMode = Store.get(this, Store.K_CENSUS_MODE, "");
            Store.put(this, Store.K_CENSUS_RUNNING, running);
            Store.put(this, Store.K_CENSUS_MODE, mode);
            Store.put(this, Store.K_CENSUS_AT, System.currentTimeMillis());
            if (!running.equals(prevRunning) || !mode.equals(prevMode)) {
                BridgeLog.log(this, "CENSUS", how + ": mode=" + mode
                        + " running=\"" + running + "\"");
            }
            publishPrimary(this);
        } catch (Exception e) {
            BridgeLog.log(this, "CENSUS", "rebuild failed (" + how + "): "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }

    /** Bridge-cycle hook (called by BridgeService every cycle):
     *  re-read the Settings mode while the census is live. A mode
     *  change republishes immediately; an unchanged mode
     *  re-confirms K_GT_AT at most once per RECONFIRM_MS so the
     *  reconciler's freshness rule tracks a live census without
     *  per-cycle report churn. */
    public static void recheckSettingsMode(Context ctx) {
        if (!Store.getBool(ctx, Store.K_CENSUS_LIVE, false)) return;
        String mode = readSettingsMode(ctx);
        String censusMode = Store.get(ctx, Store.K_CENSUS_MODE, "");
        long now = System.currentTimeMillis();
        if (!mode.equals(censusMode)) {
            Store.put(ctx, Store.K_CENSUS_MODE, mode);
            Store.put(ctx, Store.K_CENSUS_AT, now);
            BridgeLog.log(ctx, "CENSUS", "cycle: settings mode changed "
                    + censusMode + " -> " + mode);
            publishPrimary(ctx);
            return;
        }
        // Unchanged: quiet-window re-confirmation of the primary
        // timestamp when the census is the primary source.
        if ("census".equals(Store.get(ctx, Store.K_GT_SOURCE, ""))) {
            long gtAt = Store.getLong(ctx, Store.K_GT_AT, 0);
            if (now - gtAt >= RECONFIRM_MS) {
                Store.put(ctx, Store.K_GT_AT, now);
            }
        }
    }

    // ---- primary publication + shadow compare ----

    /** Publish the primary ground truth into K_GT_* from the best
     *  available source: census when the listener is live and a
     *  census exists, else the last dump. Sets K_GT_AT only when
     *  the published content or source CHANGES (freshness honesty:
     *  the timestamp means "this state was observed at", and the
     *  cycle recheck owns quiet-window re-confirmation). */
    static void publishPrimary(Context ctx) {
        boolean censusUsable = Store.getBool(ctx, Store.K_CENSUS_LIVE, false)
                && Store.getLong(ctx, Store.K_CENSUS_AT, 0) > 0;
        String mode, running, source;
        if (censusUsable) {
            mode = Store.get(ctx, Store.K_CENSUS_MODE, "None");
            running = Store.get(ctx, Store.K_CENSUS_RUNNING, "");
            source = "census";
        } else if (Store.getLong(ctx, Store.K_DUMP_AT, 0) > 0) {
            mode = Store.get(ctx, Store.K_DUMP_MODE, "");
            running = Store.get(ctx, Store.K_DUMP_RUNNING, "");
            source = "dump";
        } else {
            return;
        }
        String prevMode = Store.get(ctx, Store.K_GT_MODE, "");
        String prevRunning = Store.get(ctx, Store.K_GT_RUNNING, "");
        String prevSource = Store.get(ctx, Store.K_GT_SOURCE, "");
        boolean changed = !mode.equals(prevMode) || !running.equals(prevRunning)
                || !source.equals(prevSource);
        Store.put(ctx, Store.K_GT_MODE, mode);
        Store.put(ctx, Store.K_GT_RUNNING, running);
        Store.put(ctx, Store.K_GT_SOURCE, source);
        Store.put(ctx, Store.K_GT_PARSE_OK, true);
        if (changed) {
            Store.put(ctx, Store.K_GT_AT, System.currentTimeMillis());
            BridgeLog.log(ctx, "GROUND_TRUTH", "source=" + source
                    + " mode=" + mode + " running=\"" + running + "\""
                    + (mode.equals(prevMode) ? "" : " (changed from " + prevMode + ")"));
            BridgeService.requestCycle(ctx, "ground-truth");
            if (!mode.equals(prevMode)) {
                // v1.20: poke the Muse Launcher Pack (Section 7.3).
                ContextBroadcasts.sendModeChanged(ctx, mode);
            }
        }
    }

    /** Shadow-compare a freshly parsed dump against the census
     *  (when the census is usable). The MODE comparison is the
     *  critical one; the Away-latch presence is compared only
     *  when the dump list is not truncated (absence on a truncated
     *  list is inconclusive, v1.47). Disagreements are logged loud
     *  and stored for the report; agreements are stored silently. */
    private void shadowCompare(String dumpMode, String dumpRunning) {
        if (!Store.getBool(this, Store.K_CENSUS_LIVE, false)
                || Store.getLong(this, Store.K_CENSUS_AT, 0) == 0) return;
        String censusMode = Store.get(this, Store.K_CENSUS_MODE, "None");
        String censusRunning = Store.get(this, Store.K_CENSUS_RUNNING, "");
        String dumpResolved = Reconciler.resolveObservedMode(dumpMode, dumpRunning);
        boolean modeAgree = censusMode.equalsIgnoreCase(dumpResolved);
        String awayNote;
        boolean dumpAway = dumpRunning != null
                && dumpRunning.toLowerCase().contains("switch away");
        boolean censusAway = censusRunning.toLowerCase().contains("switch away");
        if (dumpAway == censusAway) {
            awayNote = "away agree(" + censusAway + ")";
        } else if (Reconciler.runningListTruncated(dumpRunning)) {
            awayNote = "away inconclusive (dump truncated)";
        } else {
            awayNote = "away DISAGREE census=" + censusAway + " dump=" + dumpAway;
        }
        String text = (modeAgree ? "agree" : "DISAGREE")
                + " census_mode=" + censusMode + " dump_mode=" + dumpResolved
                + "; " + awayNote;
        Store.put(this, Store.K_GT_SHADOW, text);
        Store.put(this, Store.K_GT_SHADOW_AT, System.currentTimeMillis());
        if (!modeAgree || awayNote.contains("DISAGREE")) {
            BridgeLog.log(this, "GT_SHADOW", text + " census_running=\""
                    + censusRunning + "\" dump_running=\"" + dumpRunning + "\"");
        }
    }

    /**
     * Notifications push channel (v1.6) — replaces MacroDroid's Notify
     * Push macro AND the notifications.get pulls. When (and only when)
     * Jonathan has turned push_notifications ON, every package's posted
     * AND removed notifications are forwarded via PushClient with
     * source "phone-notify". Removed events are new in v1.6: MacroDroid
     * Notify Push v2 (never shipped) was the only prior plan for them —
     * stops/CLEARED are now visible too.
     *
     * When the channel is OFF this method returns immediately and the
     * listener's behavior is exactly the pre-v1.6 behavior. TV profile
     * is gated off by PushChannels.isOn.
     */
    private void forwardPush(StatusBarNotification sbn, String event) {
        if (sbn == null) return;
        if (!PushChannels.isOn(this, PushChannels.NOTIFICATIONS)) return;
        // v1.11 loop fix at the source (Jonathan's ruling, 2026-11-10):
        // IGNORE always-running notifications entirely. This app's own
        // foreground-service notification is in that class, and it was
        // the loop source: every push updated it, the listener re-fired,
        // and the re-push burned the relay KV write cap two days
        // running (2026-11-09/10). Two guards, both silent (logging a
        // skip per item would itself be noise at shade rates):
        //  1. hard self-package exclusion — our own notifications are
        //     never channel content, whatever their flags;
        //  2. the always-running class — FLAG_ONGOING_EVENT or
        //     FLAG_FOREGROUND_SERVICE set — from ANY package: persistent
        //     notifications are state, not events, and re-post on every
        //     internal update of their owning app.
        String pkg = sbn.getPackageName();
        if (pkg == null || pkg.equals(getPackageName())) return;
        Notification guard = sbn.getNotification();
        if (guard != null && (guard.flags & (Notification.FLAG_ONGOING_EVENT
                | Notification.FLAG_FOREGROUND_SERVICE)) != 0) return;
        try {
            Notification n = sbn.getNotification();
            String title = "", text = "", big = "";
            if (n != null && n.extras != null) {
                Bundle ex = n.extras;
                title = stringOf(ex.getCharSequence(Notification.EXTRA_TITLE));
                text = stringOf(ex.getCharSequence(Notification.EXTRA_TEXT));
                big = stringOf(ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
                if (text.isEmpty()) {
                    CharSequence[] lines = ex.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
                    if (lines != null) {
                        StringBuilder sb = new StringBuilder();
                        for (CharSequence l : lines) {
                            if (sb.length() > 0) sb.append('\n');
                            sb.append(l);
                        }
                        text = sb.toString();
                    }
                }
            }
            org.json.JSONObject item = new org.json.JSONObject();
            item.put("package", sbn.getPackageName());
            item.put("title", title);
            item.put("text", text);
            item.put("big_text", big);
            item.put("posted_at", sbn.getPostTime());
            item.put("event", event);
            item.put("key", sbn.getKey());
            org.json.JSONArray items = new org.json.JSONArray();
            items.put(item);
            PushClient.pushAsync(this, PushChannels.NOTIFICATIONS.source, items);
        } catch (Exception e) {
            BridgeLog.log(this, "PUSH", "phone-notify forward failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }

    private void handle(StatusBarNotification sbn, String how) {
        if (sbn == null) return;
        if (!Probe.ROUTINES_PKG.equals(sbn.getPackageName())) return;
        Notification n = sbn.getNotification();
        if (n == null || n.extras == null) return;

        // Census: a per-routine notification posted — rebuild from
        // the full shade (the authoritative set, not the delta).
        if (CensusParser.ROUTINE_CHANNEL.equals(n.getChannelId())) {
            rebuildCensus("posted");
            return;
        }

        Bundle ex = n.extras;
        String title = stringOf(ex.getCharSequence(Notification.EXTRA_TITLE));
        String text = stringOf(ex.getCharSequence(Notification.EXTRA_TEXT));
        String big = stringOf(ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
        String candidate = !big.isEmpty() ? big : text;

        // Text lines variant (some dumps render as inbox-style lines).
        if (candidate.isEmpty()) {
            CharSequence[] lines = ex.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (lines != null) {
                StringBuilder sb = new StringBuilder();
                for (CharSequence l : lines) {
                    if (sb.length() > 0) sb.append('|');
                    sb.append(l);
                }
                candidate = sb.toString();
            }
        }

        BridgeLog.log(this, "NOTIF", how + " title=\"" + truncate(title, 60)
                + "\" text=\"" + truncate(candidate, 200) + "\"");

        if (candidate.isEmpty()) return;
        boolean looksLikeDump = title.toLowerCase().contains("device status")
                || candidate.contains("|") || candidate.contains("\u200B");
        if (!looksLikeDump) return;

        DumpParser.Result r = DumpParser.parse(candidate);
        if (r.parseOk) {
            // v1.48: the dump is fallback + shadow only. It is
            // stored separately and compared; the primary keys are
            // re-published from the best source (census wins while
            // the listener is live).
            Store.put(this, Store.K_DUMP_MODE, r.mode);
            Store.put(this, Store.K_DUMP_RUNNING, r.running);
            Store.put(this, Store.K_DUMP_AT, System.currentTimeMillis());
            Store.put(this, Store.K_GT_RAW, String.join("|", r.fields));
            shadowCompare(r.mode, r.running);
            publishPrimary(this);
        } else {
            // LOUD by design: a format change must never pass silently.
            // (Primary truth is unaffected: a broken dump no longer
            // poisons gt_parse_ok while the census is live.)
            if (!Store.getBool(this, Store.K_CENSUS_LIVE, false)) {
                Store.put(this, Store.K_GT_PARSE_OK, false);
            }
            BridgeLog.log(this, "PARSE_FAIL",
                    "dump did not parse; field1=\"" + truncate(r.mode, 40)
                    + "\" raw=\"" + truncate(candidate, 200) + "\"");
        }
    }

    private static String channelOf(StatusBarNotification sbn) {
        Notification n = sbn.getNotification();
        return n == null ? null : n.getChannelId();
    }

    private static String titleOf(Notification n) {
        if (n == null || n.extras == null) return "";
        return stringOf(n.extras.getCharSequence(Notification.EXTRA_TITLE));
    }

    private static String stringOf(CharSequence cs) {
        return cs == null ? "" : cs.toString();
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
