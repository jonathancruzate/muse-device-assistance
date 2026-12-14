package com.jonathancruzate.metamusedeviceassistance;

import android.app.Notification;
import android.content.Context;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ground truth, on-device (v1.48.0 census; SOLE source since
 * v1.49.0, which removed the Device Status dump / status_full
 * path entirely at Jonathan's order).
 *
 * The census, from two public surfaces, with NO routine fired
 * (evidence + design: docs/census-inventory-2026-12-05.md):
 *  - Running routines: the Modes and Routines app posts one
 *    ongoing notification per running routine (channel
 *    routine_channel_id). The listener rebuilds the census from
 *    getActiveNotifications() on connect and on every Routines
 *    notification posted/removed — a complete list, never a
 *    truncated "A, B, or N others".
 *  - Current Mode: Settings.Global mode_display_name /
 *    mode_enabled, the system's own scalar, re-read on every
 *    census rebuild and every bridge cycle. Independent of any
 *    routine, so a drifted latch (mode active, switch not
 *    running) is directly detectable.
 *
 * There is no fallback: if the census is unavailable the
 * reconciler's verdict is unknown (fail-closed).
 *
 * The census (mode, running) is published into the Store
 * ground-truth keys (K_GT_*) the reconciler consumes, with
 * K_GT_SOURCE = "census".
 */
public class GroundTruthListener extends NotificationListenerService {

    /** Quiet-window for cycle re-confirmation: while the census is
     *  live, a settings re-read that finds the same mode refreshes
     *  K_GT_AT at most this often (content CHANGES always refresh
     *  immediately via the census path). */
    static final long RECONFIRM_MS = 10 * 60 * 1000;

    /** Root dedup (2026-12-14): last forwarded content per
     *  notification key, "hash|epochMs". Apps re-post the identical
     *  notification on internal updates and the listener re-fires
     *  each time; forwarding every copy made duplicates the norm
     *  downstream. Identical posted content for the same key inside
     *  the window is suppressed; a content change always forwards. */
    private static final ConcurrentHashMap<String, String> LAST_FORWARDED =
            new ConcurrentHashMap<>();
    static final long DEDUP_WINDOW_MS = 10 * 60 * 1000;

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
        // Census no longer event-live: no fallback exists
        // (v1.49); ground truth goes stale and the verdict
        // becomes unknown until the listener reconnects.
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

    // ---- primary publication ----

    /** Publish the census ground truth into K_GT_*. No census,
     *  no publication: the keys keep their last census values and
     *  go stale (verdict unknown, fail-closed). Sets K_GT_AT only
     *  when the published content CHANGES (freshness honesty:
     *  the timestamp means "this state was observed at", and the
     *  cycle recheck owns quiet-window re-confirmation). */
    static void publishPrimary(Context ctx) {
        boolean censusUsable = Store.getBool(ctx, Store.K_CENSUS_LIVE, false)
                && Store.getLong(ctx, Store.K_CENSUS_AT, 0) > 0;
        if (!censusUsable) return;
        String mode = Store.get(ctx, Store.K_CENSUS_MODE, "None");
        String running = Store.get(ctx, Store.K_CENSUS_RUNNING, "");
        String source = "census";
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
            // Root dedup guards (2026-12-14), silent like the loop
            // guards above:
            //  1. empty-content posted transients (no title, text, or
            //     big text) are phantoms apps post before filling in;
            //     the filled update forwards right after.
            //  2. identical posted content for the same key inside
            //     DEDUP_WINDOW_MS is a re-post, not a new event.
            // Removed events always forward and clear the key, so a
            // genuine re-post after dismissal is never suppressed.
            String dedupKey = sbn.getKey();
            if ("removed".equals(event)) {
                if (dedupKey != null) LAST_FORWARDED.remove(dedupKey);
            } else {
                if (title.isEmpty() && text.isEmpty() && big.isEmpty()) return;
                if (dedupKey != null) {
                    String hash = Integer.toHexString(
                            (title + "\u0001" + text + "\u0001" + big).hashCode());
                    long nowMs = System.currentTimeMillis();
                    String prev = LAST_FORWARDED.get(dedupKey);
                    if (prev != null) {
                        int bar = prev.lastIndexOf('|');
                        if (bar > 0 && prev.substring(0, bar).equals(hash)) {
                            try {
                                long prevMs = Long.parseLong(prev.substring(bar + 1));
                                if (nowMs - prevMs < DEDUP_WINDOW_MS) return;
                            } catch (NumberFormatException ignored) { }
                        }
                    }
                    LAST_FORWARDED.put(dedupKey, hash + "|" + nowMs);
                    if (LAST_FORWARDED.size() > 2000) LAST_FORWARDED.clear();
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

        // Any other Routines notification (custom notifications,
        // the retired Device Status dump if Samsung still posts
        // one, etc.) is logged as evidence only — v1.49 removed
        // the dump parse path entirely; it can never become
        // ground truth.
        Bundle ex = n.extras;
        String title = stringOf(ex.getCharSequence(Notification.EXTRA_TITLE));
        String text = stringOf(ex.getCharSequence(Notification.EXTRA_TEXT));
        String big = stringOf(ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
        String candidate = !big.isEmpty() ? big : text;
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
