package com.jonathancruzate.metamusedeviceassistance;

import android.content.Context;

/**
 * The reconciler — it evaluates desired (from the Relay) against
 * observed (notification ground truth), produces the verified-ack
 * decision and, on drift, the plan. Since v1.40.0 the plan is LIVE:
 * Actuation.java executes it one verified step per bridge cycle
 * through the RoutineFirer, and this app is the single phone-mode
 * writer (mode-sync.sh publishes desired state only). The v1.0.0–
 * v1.39.x shadow era — evaluate, plan, report, never fire — ended at
 * Jonathan's order of 2026-12-02.
 *
 * Jonathan's rules, encoded literally (phone-automations skill):
 *  - Matched real Modes clear each other: fire the TARGET mode directly.
 *  - Away is not a Mode, it is a routine latch: it never self-clears; a
 *    non-away target with the Away latch running first toggles the latch
 *    OFF (one re-fire), then fires the target — never a blind toggle.
 *  - A mode that reads active while its switch routine is NOT running is
 *    a drifted latch: toggle that switch ON then OFF to clear it, only
 *    then start the target.
 *  - An ack is verified ONLY when observed state matches desired state.
 *    Anything else is drift or unknown — never a success report.
 *  - (v1.51.0) "Observed state" for a real Mode means the RAW Settings
 *    mode (rawObservedMode). The running-list inference in
 *    resolveObservedMode is display-only: switch routines idle in the
 *    census while their Mode is off, and certifying from them produced
 *    false verified acks (2026-12-08, seq 307).
 */
public final class Reconciler {

    public static final class Verdict {
        public String state;   // in_sync | drift | unknown
        public String plan;    // live plan text when drift, else ""
    }

    private Reconciler() {}

    /** House mode (Relay vocabulary) -> Samsung Current mode name.
     *  "away" has no Samsung Mode; it is the Switch Away routine latch. */
    public static String samsungModeFor(String houseMode) {
        if (houseMode == null) return null;
        switch (houseMode.toLowerCase()) {
            case "home": return "Home";
            case "night": return "Sleep";
            case "morning": return "Morning";
            case "away": return null;
            default: return null;
        }
    }

    /** Display name for a house (Relay) mode id, for user-facing status
     *  text: the same names the observed side renders via
     *  resolveObservedMode. "away" has no Samsung Mode (it is the Switch
     *  Away latch) but still gets a display name here; an unknown id
     *  renders title-cased instead of raw; placeholders ("?", "—",
     *  empty) pass through untouched. (v1.43.2: the status line printed
     *  the desired id raw — "Mode: Home · Desired: home" — while the
     *  observed side rendered the display name. Jonathan, 2026-12-04:
     *  "Fix title case.") */
    public static String displayNameFor(String houseMode) {
        if (houseMode == null) return "";
        String mapped = samsungModeFor(houseMode);
        if (mapped != null) return mapped;
        String m = houseMode.trim();
        if (m.equalsIgnoreCase("away")) return "Away";
        if (m.isEmpty() || m.equals("?") || m.equals("—")) return houseMode;
        return m.substring(0, 1).toUpperCase() + m.substring(1);
    }

    /** Canonical Samsung mode name: the running list renders the Home mode
     *  as "At Home" while field 1 renders it "Home". */
    public static String canonicalMode(String mode) {
        if (mode == null) return "";
        String m = mode.trim();
        if (m.equalsIgnoreCase("at home")) return "Home";
        return m;
    }

    /** The observed mode the verdicts and reports speak in. Field 1 is the
     *  authority when it names a real Mode. On this phone the house modes
     *  are largely routine-held: field 1 reads "None" while the running
     *  list (field 2) names the engaged mode's routine ("At Home",
     *  "Switch Sleep mode") — the incumbent mode-sync system treats that
     *  signature as the engaged mode (verified aligned 2026-11-02), so
     *  resolve it the same way. The Away latch never resolves a mode:
     *  a latch is not an engagement. (Phase 1 calibration, 2026-11-03.) */
    public static String resolveObservedMode(String gtMode, String gtRunning) {
        String mode = canonicalMode(gtMode);
        if (!mode.isEmpty() && !"none".equalsIgnoreCase(mode)) return mode;
        if (gtRunning == null) return mode;
        String low = gtRunning.toLowerCase();
        if (low.contains("at home") || low.contains("switch home")) return "Home";
        if (low.contains("sleep")) return "Sleep";
        if (low.contains("wake-up") || low.contains("wake up")) return "Morning";
        if (low.contains("morning")) return "Morning";
        return mode;
    }

    /** The RAW Settings mode only, canonicalized: "" when the
     *  Settings mode reads None/empty. Since v1.51.0 this is the
     *  ONLY observed-mode input a verdict or a fire verification may
     *  use for a real Samsung Mode: the switch routines sit in the
     *  running census while their Mode is OFF (proven 2026-12-08 —
     *  at 08:50 UTC all four switch routines were listed with the
     *  raw mode None), so resolveObservedMode's running-list
     *  inference certified engagements that never happened (seq 307
     *  recorded "verified" 1.3 s after firing while the raw mode
     *  never read Home; the phone sat modeless until a manual fire
     *  hours later). resolveObservedMode survives for DISPLAY only
     *  (status notification, MainActivity, the report's observed
     *  label) — it must never certify an engagement again. The Away
     *  latch has no raw mode and keeps its running-list logic. */
    public static String rawObservedMode(String gtMode) {
        String mode = canonicalMode(gtMode);
        if (mode.isEmpty() || "none".equalsIgnoreCase(mode)) return "";
        return mode;
    }

    public static Verdict evaluate(Context ctx) {
        Verdict v = new Verdict();
        if (DeviceProfile.isTv(ctx)) {
            v.state = "unknown";
            v.plan = "tv profile: house-mode ground truth gated off";
            return finish(ctx, v);
        }
        if (DeviceProfile.isDuo(ctx)) {
            v.state = "unknown";
            v.plan = "duo profile: house-mode ground truth gated off";
            return finish(ctx, v);
        }
        String desired = Store.get(ctx, Store.K_DESIRED_MODE, "");
        String gtMode = Store.get(ctx, Store.K_GT_MODE, "");
        String gtRunning = Store.get(ctx, Store.K_GT_RUNNING, "");
        long gtAt = Store.getLong(ctx, Store.K_GT_AT, 0);
        boolean parseOk = Store.getBool(ctx, Store.K_GT_PARSE_OK, false);

        if (desired.isEmpty()) {
            v.state = "unknown";
            v.plan = "no desired state received from the Relay yet";
            return finish(ctx, v);
        }
        if (gtAt == 0 || !parseOk) {
            v.state = "unknown";
            v.plan = "no trustworthy ground truth yet (listener access or a fresh census needed)";
            return finish(ctx, v);
        }
        // Ground truth older than 30 minutes is stale evidence, not truth.
        if (System.currentTimeMillis() - gtAt > 30 * 60 * 1000) {
            v.state = "unknown";
            v.plan = "ground truth is stale (>30 min); fresh ground truth is needed before any verdict";
            return finish(ctx, v);
        }

        boolean awayLatched = gtRunning.toLowerCase().contains("switch away");
        String target = samsungModeFor(desired);
        // v1.51.0: verdicts judge the RAW Settings mode only (see
        // rawObservedMode). The running-list resolution previously
        // used here certified modes that were never engaged.
        String effMode = rawObservedMode(gtMode);

        if ("away".equals(desired.toLowerCase())) {
            if (awayLatched) {
                v.state = "in_sync";
                v.plan = "";
            } else {
                v.state = "drift";
                v.plan = "fire Switch Away mode once to latch Away";
            }
            return finish(ctx, v);
        }

        // Non-away target.
        if (target != null && target.equalsIgnoreCase(effMode)) {
            if (awayLatched) {
                v.state = "drift";
                v.plan = "mode already " + target + " but the Away latch is also running: "
                        + "toggle Switch Away OFF once";
            } else {
                v.state = "in_sync";
                v.plan = "";
            }
            return finish(ctx, v);
        }

        // Drifted-latch case: a mode reads active but its switch routine is
        // not in the running list. A TRUNCATED running list ("A, B, or
        // N others") cannot prove that: the switch routine may be one
        // of the hidden "others", so absence on a truncated list is
        // inconclusive and never generates latch steps (v1.47.0).
        StringBuilder plan = new StringBuilder();
        if (!"none".equalsIgnoreCase(effMode) && !effMode.isEmpty()
                && !runningListTruncated(gtRunning)
                && !runningNamesMode(gtRunning, effMode)) {
            plan.append("drifted latch: ").append(effMode)
                .append(" reads active but its switch routine is not running — ")
                .append("toggle its switch ON then OFF to clear it; ");
        }
        if (awayLatched) {
            plan.append("toggle Switch Away OFF once; ");
        }
        plan.append("fire ").append(target == null ? desired : target)
            .append(" directly (matched Modes clear each other); ")
            .append("then verify against fresh ground truth");
        v.state = "drift";
        v.plan = plan.toString();
        return finish(ctx, v);
    }

    public static boolean runningNamesMode(String running, String mode) {
        if (running == null || running.isEmpty() || mode == null) return false;
        String low = running.toLowerCase();
        String m = mode.toLowerCase();
        if (low.contains(m) || low.contains("switch " + m)
                || low.contains("at " + m) || low.contains(m + " mode")) {
            return true;
        }
        // Mode aliases whose linked switch routine names the mode
        // differently (v1.47.0): Morning's switch routine is linked as
        // "Turn on Wake-up time" — it names no "morning" at all, so the
        // generic checks above ALWAYS missed it and Morning active was
        // always misclassified as a drifted latch. resolveObservedMode
        // already knew the wake-up alias; runningNamesMode now does too.
        if ("morning".equals(m)) {
            return low.contains("wake-up") || low.contains("wake up");
        }
        return false;
    }

    /** Pure: is the running list truncated? Samsung renders a long
     *  running list as "A, B, or N others" — every routine past the
     *  named ones is invisible, so a routine's ABSENCE from a
     *  truncated list proves nothing (v1.47.0). Detects the
     *  ", or N other(s)" tail. */
    public static boolean runningListTruncated(String running) {
        if (running == null || running.isEmpty()) return false;
        String low = running.toLowerCase();
        // ", or 4 others" / ", or 1 other"
        int idx = low.lastIndexOf(", or ");
        if (idx < 0) return false;
        String tail = low.substring(idx + 5).trim();
        // tail must be "<digits> other" or "<digits> others"
        int sp = tail.indexOf(' ');
        if (sp <= 0) return false;
        String num = tail.substring(0, sp);
        String word = tail.substring(sp + 1).trim();
        if (!num.chars().allMatch(Character::isDigit)) return false;
        return word.equals("other") || word.equals("others");
    }

    private static Verdict finish(Context ctx, Verdict v) {
        String prev = Store.get(ctx, Store.K_VERDICT, "");
        Store.put(ctx, Store.K_VERDICT, v.state);
        Store.put(ctx, Store.K_PLAN, v.plan == null ? "" : v.plan);
        if (!v.state.equals(prev)) {
            BridgeLog.log(ctx, "RECONCILE", "verdict " + prev + " -> " + v.state
                    + (v.plan == null || v.plan.isEmpty() ? "" : " | plan: " + v.plan));
        }
        return v;
    }
}
