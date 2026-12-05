package com.jonathancruzate.metamusedeviceassistance;

import java.util.ArrayList;
import java.util.List;

/**
 * Census ground truth (v1.48.0) — the pure half of the census
 * source that replaces the Device Status dump as the primary
 * ground truth (evidence + design: docs/census-inventory-2026-12-05.md).
 *
 * Two public surfaces, no routine fired:
 *  - the current Samsung Mode from Settings.Global
 *    (mode_display_name / mode_enabled) — the system's own scalar,
 *    the same one the dump's field 1 reported, and independent of
 *    any routine, so a drifted latch (mode active, switch routine
 *    not running) is directly detectable;
 *  - the running-routines list from the Routines app's per-routine
 *    ongoing notifications (channel routine_channel_id), one per
 *    running routine — complete by construction, never rendered
 *    as the dump's truncated "A, B, or N others".
 *
 * This class is pure (no Android calls) so the gate suite runs it
 * on a plain JVM; GroundTruthListener owns the Android glue.
 */
public final class CensusParser {

    /** The Routines channel that carries per-routine ongoing
     *  notifications. The other Routines channel
     *  (routine_channel_id_customized) carries the dump and custom
     *  notifications — never census entries. */
    public static final String ROUTINE_CHANNEL = "routine_channel_id";

    private CensusParser() {}

    /** One notification as the mapper sees it (plain fields so the
     *  gate suite can construct cases without Android classes). */
    public static final class Notif {
        public final String channelId;
        public final String title;
        public final boolean ongoing;
        public final boolean groupSummary;
        public Notif(String channelId, String title, boolean ongoing, boolean groupSummary) {
            this.channelId = channelId;
            this.title = title;
            this.ongoing = ongoing;
            this.groupSummary = groupSummary;
        }
    }

    /** Is this notification a census entry? Only ongoing,
     *  non-summary notifications on the per-routine channel. The
     *  group summary ("X and 4 others running") is a rendering of
     *  the same set and must never double-count. */
    public static boolean isCensusEntry(Notif n) {
        if (n == null || n.title == null) return false;
        if (!ROUTINE_CHANNEL.equals(n.channelId)) return false;
        if (!n.ongoing || n.groupSummary) return false;
        return routineName(n.title) != null;
    }

    /** "Switch Home mode running" -> "Switch Home mode"; null when
     *  the title is not a "<name> running" routine title. */
    public static String routineName(String title) {
        if (title == null) return null;
        String t = title.trim();
        String suffix = " running";
        if (!t.toLowerCase().endsWith(suffix)) return null;
        String name = t.substring(0, t.length() - suffix.length()).trim();
        return name.isEmpty() ? null : name;
    }

    /** The complete running list from a shade snapshot, in the
     *  order the notifications were given (the listener passes
     *  getActiveNotifications() order). Duplicates by name are
     *  collapsed (a routine has exactly one ongoing notification). */
    public static List<String> runningNames(List<Notif> notifs) {
        List<String> out = new ArrayList<>();
        if (notifs == null) return out;
        for (Notif n : notifs) {
            if (!isCensusEntry(n)) continue;
            String name = routineName(n.title);
            if (name != null && !out.contains(name)) out.add(name);
        }
        return out;
    }

    /** The running string the Store/report layer speaks: the same
     *  comma-joined shape the dump's field 2 used, but complete —
     *  it never carries an "or N others" tail, so
     *  Reconciler.runningListTruncated() is false for it by
     *  construction and runningNamesMode() sees every routine. */
    public static String joinRunning(List<String> names) {
        if (names == null || names.isEmpty()) return "";
        return String.join(", ", names);
    }

    /** Settings.Global mode pair -> the canonical Samsung mode
     *  name the ground-truth keys speak ("Home", "Sleep",
     *  "Morning", ...), or "None" when no mode is enabled or the
     *  display name is absent/blank. An empty census of SETTINGS
     *  is "None" (a real reading of the system's mode state),
     *  never a guess at a mode. */
    public static String modeFromSettings(String displayName, boolean enabled) {
        if (!enabled) return "None";
        if (displayName == null || displayName.trim().isEmpty()) return "None";
        return Reconciler.canonicalMode(displayName.trim());
    }
}
