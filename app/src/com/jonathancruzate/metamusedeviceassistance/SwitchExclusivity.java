package com.jonathancruzate.metamusedeviceassistance;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SwitchExclusivity (v1.55.0, Jonathan's order 2026-12-16):
 * Device Assistance inventories the running mapped routines and
 * turns off the other mapped mode switches when flipping a mode
 * switch, so switch routines never stack.
 *
 * Scope, chosen by Jonathan: every mode switch is exclusive with
 * the others (sleep, home, away, morning, theater, driving,
 * exercise, work, relax). Excluded and never touched by
 * exclusivity: before_bed, commute_home, commute_work, meeting,
 * power_standard, power_max. Power saving is owned by the
 * battery guardian's direct settings lane, never a routine fire.
 *
 * Inventory is exact: a running census name counts only when it
 * equals the on-device linked name for an exclusive key (morning
 * links as "Turn on Wake-up time"). Unmapped running routines
 * are never touched. A stale, missing, unparsable, or truncated
 * census refuses the flip: no blind toggle, ever.
 *
 * Explicit routine_fire for an exclusive key runs a persisted
 * coordinator job: target already running means the flip is an
 * off and nothing else changes; target off means each other
 * running exclusive switch is turned off one at a time and
 * verified gone from a fresh census before the target flips on
 * and the final census (plus the raw Samsung Mode where that
 * mapping is known) verifies. Job state is committed to prefs
 * before every fire, so a process restart resumes verification
 * and can never double-toggle: a pending step is only ever
 * verified or blocked, never re-fired.
 *
 * House-mode actuation shares the inventory: Actuation plans
 * switch_off steps for stacked switches ahead of the target
 * fire, and Reconciler calls a stack drift even when the raw
 * Mode already matches the desired mode.
 */
public final class SwitchExclusivity {

    /** The exclusive mode-switch keys, in deterministic order. */
    public static final String[] EXCLUSIVE_KEYS = {
            "sleep", "home", "away", "morning", "theater", "driving",
            "exercise", "work", "relax",
    };

    /** Census ground truth older than this is stale evidence. */
    public static final long GT_FRESH_MS = 30 * 60 * 1000;
    /** Fresh-census verify advances allowed before a step blocks. */
    static final int VERIFY_CYCLES_MAX = 3;
    /** A pending step with no verified effect by then blocks. */
    static final long PENDING_TIMEOUT_MS = 5 * 60 * 1000;
    /** Explicit command wait budget; the job continues after it. */
    static final long EXECUTE_WAIT_MS = 75 * 1000;
    static final long EXECUTE_POLL_MS = 500;

    /** One lock for every switch fire path (explicit job and
     *  house actuation) so two writers can never interleave a
     *  toggle. Held only around state transitions, never while
     *  the explicit command sleeps between polls. */
    public static final Object LOCK = new Object();

    private SwitchExclusivity() {}

    // ---- pure inventory and planning (gate-suite tested) ----

    public static boolean isExclusive(String key) {
        if (key == null) return false;
        for (String k : EXCLUSIVE_KEYS) if (k.equals(key)) return true;
        return false;
    }

    /** Canonical linked names on Jonathan's phone. Used for the
     *  legacy plan signature, gate tests, and detecting a running
     *  switch whose key is unlinked. Live inventory always uses
     *  the on-device linked names, never these. */
    public static Map<String, String> canonicalLinkedNames() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("sleep", "Switch Sleep mode");
        m.put("home", "Switch Home mode");
        m.put("away", "Switch Away mode");
        m.put("morning", "Turn on Wake-up time");
        m.put("theater", "Switch Theater mode");
        m.put("driving", "Switch Driving mode");
        m.put("exercise", "Switch Exercise mode");
        m.put("work", "Switch Work mode");
        m.put("relax", "Switch Relax mode");
        m.put("before_bed", "Turn on Before bed");
        m.put("commute_home", "Turn on Commute to Home");
        m.put("commute_work", "Turn on Commute to work");
        m.put("meeting", "Meeting");
        m.put("power_standard", "Switch Power saving standard");
        m.put("power_max", "Switch Power saving maximum");
        return m;
    }

    /** Samsung Mode name for a switch key where that mapping is
     *  proven on this phone; null when census-only verification
     *  applies (away is a latch, the overlays are census-held). */
    public static String samsungModeForKey(String key) {
        if (key == null) return null;
        switch (key) {
            case "sleep": return "Sleep";
            case "home": return "Home";
            case "morning": return "Morning";
            case "theater": return "Theater";
            default: return null;
        }
    }

    /** Split the comma-joined census running string into names. */
    public static List<String> parseRunning(String gtRunning) {
        List<String> out = new ArrayList<>();
        if (gtRunning == null || gtRunning.trim().isEmpty()) return out;
        for (String part : gtRunning.split(",")) {
            String name = part.trim();
            if (!name.isEmpty() && !out.contains(name)) out.add(name);
        }
        return out;
    }

    /**
     * The running exclusive switch keys: exact linked-name match
     * against the census, in EXCLUSIVE_KEYS order. Excluded keys
     * and unmapped routines never appear here.
     */
    public static List<String> inventory(String gtRunning,
                                         Map<String, String> linkedNames) {
        List<String> running = parseRunning(gtRunning);
        List<String> out = new ArrayList<>();
        if (linkedNames == null) return out;
        for (String key : EXCLUSIVE_KEYS) {
            String linked = linkedNames.get(key);
            if (linked != null && !linked.isEmpty() && running.contains(linked)) {
                out.add(key);
            }
        }
        return out;
    }

    /** Running exclusive keys other than the target. */
    public static List<String> others(String gtRunning,
                                      Map<String, String> linkedNames,
                                      String targetKey) {
        List<String> out = inventory(gtRunning, linkedNames);
        out.remove(targetKey);
        return out;
    }

    /**
     * A linked name shared by an exclusive key and any other
     * registry key makes census attribution ambiguous: turning
     * that routine off could touch an excluded routine. Returns
     * the ambiguous exclusive key, or null when attribution is
     * exact.
     */
    public static String ambiguousKey(Map<String, String> linkedNames) {
        if (linkedNames == null) return null;
        for (String key : EXCLUSIVE_KEYS) {
            String linked = linkedNames.get(key);
            if (linked == null || linked.isEmpty()) continue;
            for (Map.Entry<String, String> e : linkedNames.entrySet()) {
                if (!e.getKey().equals(key) && linked.equals(e.getValue())) {
                    return key;
                }
            }
        }
        return null;
    }

    /**
     * An exclusive switch routine is running under its canonical
     * name but its key has no linked name, so exclusivity cannot
     * turn it off. Returns that key, or null. Explicit flips
     * refuse on this; the routine is never touched blind.
     */
    public static String unlinkedRunningKey(String gtRunning,
                                            Map<String, String> linkedNames) {
        List<String> running = parseRunning(gtRunning);
        Map<String, String> canonical = canonicalLinkedNames();
        for (String key : EXCLUSIVE_KEYS) {
            String linked = linkedNames == null ? null : linkedNames.get(key);
            if ((linked == null || linked.isEmpty())
                    && running.contains(canonical.get(key))) {
                return key;
            }
        }
        return null;
    }

    /**
     * Typed census refusal, or null when the census can ground a
     * switch decision: parse-ok, census-sourced, fresh, and not
     * truncated. Anything else is no blind toggle.
     */
    public static String censusRefusal(long gtAt, long now, boolean parseOk,
                                       String source, String gtRunning) {
        if (!parseOk || gtAt == 0) return "ground_truth_missing";
        if (!"census".equals(source)) return "ground_truth_not_census";
        if (now - gtAt > GT_FRESH_MS) return "ground_truth_stale";
        if (Reconciler.runningListTruncated(gtRunning)) {
            return "ground_truth_truncated";
        }
        return null;
    }

    /**
     * The explicit flip plan from a fresh inventory. Target
     * running: the flip is an off, one step, nothing else.
     * Target off: every other running exclusive switch off
     * first, in registry order, then the target on.
     */
    public static List<String> explicitSteps(String targetKey, String gtRunning,
                                             Map<String, String> linkedNames) {
        List<String> steps = new ArrayList<>();
        if (!isExclusive(targetKey)) return steps;
        List<String> inv = inventory(gtRunning, linkedNames);
        if (inv.contains(targetKey)) {
            steps.add("switch_off:" + targetKey);
            return steps;
        }
        for (String key : inv) steps.add("switch_off:" + key);
        steps.add("switch_on:" + targetKey);
        return steps;
    }

    /** True when a switch_off step's effect is in the census. */
    public static boolean switchOffObserved(String key, String gtRunning,
                                            Map<String, String> linkedNames) {
        if (Reconciler.runningListTruncated(gtRunning)) return false;
        return !inventory(gtRunning, linkedNames).contains(key);
    }

    /**
     * True when a switch_on step's final state holds: the target
     * is the only running exclusive switch and, where the Samsung
     * Mode mapping is known, the raw Mode matches it.
     */
    public static boolean switchOnObserved(String key, String effMode,
                                           String gtRunning,
                                           Map<String, String> linkedNames) {
        if (Reconciler.runningListTruncated(gtRunning)) return false;
        List<String> inv = inventory(gtRunning, linkedNames);
        if (inv.size() != 1 || !inv.contains(key)) return false;
        String mode = samsungModeForKey(key);
        return mode == null || mode.equalsIgnoreCase(effMode == null ? "" : effMode);
    }

    public static String joinKeys(List<String> keys) {
        return keys == null ? "" : String.join(",", keys);
    }

    // ---- persisted explicit-flip coordinator (Android glue) ----

    public static boolean jobActive(Context ctx) {
        String state = Store.get(ctx, Store.K_RF_EXCL_STATE, "");
        return "running".equals(state) || "queued".equals(state);
    }

    public static String signature(Context ctx) {
        return Store.get(ctx, Store.K_RF_EXCL_STATE, "") + "|"
                + Store.get(ctx, Store.K_RF_EXCL_TARGET, "") + "|"
                + Store.get(ctx, Store.K_RF_EXCL_PENDING_STEP, "") + "|"
                + Store.getLong(ctx, Store.K_RF_EXCL_UPDATED_AT, 0) + "|"
                + Store.get(ctx, Store.K_RF_EXCL_OUTCOME, "");
    }

    /**
     * Explicit routine_fire entry for an exclusive key. Validates
     * against a fresh census, persists the job, then drives it
     * step by step, waiting for each verified census transition.
     * The command result is truthful: ok only when the final
     * state verified; a wait-budget expiry returns a typed
     * pending error while the persisted job keeps converging on
     * bridge cycles. Never throws.
     */
    public static LoopbackAdb.Result execute(Context ctx, String key, long t0) {
        String refusal;
        synchronized (LOCK) {
            refusal = startJobLocked(ctx, key);
        }
        if (refusal != null) {
            return new LoopbackAdb.Result(false, "",
                    System.currentTimeMillis() - t0, refusal);
        }
        long deadline = System.currentTimeMillis() + EXECUTE_WAIT_MS;
        while (true) {
            String state;
            synchronized (LOCK) {
                tickLocked(ctx);
                state = Store.get(ctx, Store.K_RF_EXCL_STATE, "");
            }
            if ("verified".equals(state)) {
                return new LoopbackAdb.Result(true,
                        "routine_fire " + key + " -> "
                                + RoutineFirer.linkedName(ctx, key)
                                + " verified exclusive; inventory="
                                + Store.get(ctx, Store.K_RF_EXCL_INVENTORY, "")
                                + " steps="
                                + Store.get(ctx, Store.K_RF_EXCL_STEPS, "")
                                + " final="
                                + Store.get(ctx, Store.K_RF_EXCL_FINAL, ""),
                        System.currentTimeMillis() - t0, null);
            }
            if ("blocked".equals(state)) {
                return new LoopbackAdb.Result(false, "",
                        System.currentTimeMillis() - t0,
                        Store.get(ctx, Store.K_RF_EXCL_OUTCOME,
                                "switch_job_blocked"));
            }
            if (System.currentTimeMillis() >= deadline) {
                return new LoopbackAdb.Result(false, "",
                        System.currentTimeMillis() - t0,
                        "switch_job_pending: " + key + " flip still "
                                + state + " at step "
                                + Store.get(ctx, Store.K_RF_EXCL_PENDING_STEP, "")
                                + "; persisted job continues on bridge cycles,"
                                + " verify from the report before re-firing");
            }
            try {
                Thread.sleep(EXECUTE_POLL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return new LoopbackAdb.Result(false, "",
                        System.currentTimeMillis() - t0,
                        "switch_job_pending: interrupted while verifying "
                                + key + "; persisted job continues");
            }
        }
    }

    /** Validate and persist a new explicit job. Caller holds LOCK. */
    private static String startJobLocked(Context ctx, String key) {
        if (jobActive(ctx)) {
            return "switch_job_active: a "
                    + Store.get(ctx, Store.K_RF_EXCL_TARGET, "")
                    + " flip is still "
                    + Store.get(ctx, Store.K_RF_EXCL_STATE, "")
                    + " at step "
                    + Store.get(ctx, Store.K_RF_EXCL_PENDING_STEP, "")
                    + "; refusing a second switch flip";
        }
        if (!Store.get(ctx, Store.K_ACT_PENDING_STEP, "").isEmpty()) {
            return "actuation_pending: house actuation step "
                    + Store.get(ctx, Store.K_ACT_PENDING_STEP, "")
                    + " is awaiting verification; refusing a competing flip";
        }
        long now = System.currentTimeMillis();
        String gtRunning = Store.get(ctx, Store.K_GT_RUNNING, "");
        String refusal = censusRefusal(
                Store.getLong(ctx, Store.K_GT_AT, 0), now,
                Store.getBool(ctx, Store.K_GT_PARSE_OK, false),
                Store.get(ctx, Store.K_GT_SOURCE, ""), gtRunning);
        if (refusal != null) {
            return refusal + ": no switch flip without a fresh census";
        }
        if (!RoutineFirer.isLinked(ctx, key)) {
            return "not_linked: no routine linked for " + key;
        }
        Map<String, String> linked = RoutineFirer.linkedNames(ctx);
        String ambiguous = ambiguousKey(linked);
        if (ambiguous != null) {
            return "ambiguous_linked_name: key " + ambiguous
                    + " shares its linked routine name with another key;"
                    + " refusing to attribute the census";
        }
        String unlinked = unlinkedRunningKey(gtRunning, linked);
        if (unlinked != null) {
            return "unlinked_running_switch: " + unlinked
                    + " is running but its key is not linked;"
                    + " exclusivity cannot turn it off";
        }
        List<String> inv = inventory(gtRunning, linked);
        List<String> steps = explicitSteps(key, gtRunning, linked);
        String direction = inv.contains(key) ? "off" : "on";
        SharedPreferences.Editor ed = Store.prefs(ctx).edit();
        ed.putString(Store.K_RF_EXCL_STATE, "running");
        ed.putString(Store.K_RF_EXCL_TARGET, key);
        ed.putString(Store.K_RF_EXCL_DIRECTION, direction);
        ed.putString(Store.K_RF_EXCL_INVENTORY, joinKeys(inv));
        ed.putString(Store.K_RF_EXCL_STEPS, joinKeys(steps));
        ed.putLong(Store.K_RF_EXCL_INDEX, 0);
        ed.putString(Store.K_RF_EXCL_PENDING_STEP, "");
        ed.putString(Store.K_RF_EXCL_PENDING_KEY, "");
        ed.putLong(Store.K_RF_EXCL_PENDING_GT_AT, 0);
        ed.putLong(Store.K_RF_EXCL_PENDING_AT, 0);
        ed.putLong(Store.K_RF_EXCL_PENDING_CYCLES, 0);
        ed.putLong(Store.K_RF_EXCL_PENDING_COUNTED_GT_AT, 0);
        ed.putLong(Store.K_RF_EXCL_STARTED_AT, now);
        ed.putLong(Store.K_RF_EXCL_UPDATED_AT, now);
        ed.putString(Store.K_RF_EXCL_OUTCOME, "");
        ed.putString(Store.K_RF_EXCL_FINAL, "");
        ed.putString(Store.K_RF_EXCL_HISTORY, "[]");
        ed.commit();
        recordHistory(ctx, now, "inventory", "",
                "running=" + joinKeys(inv) + " direction=" + direction
                        + " steps=" + joinKeys(steps));
        BridgeLog.log(ctx, "ROUTINE", "exclusive flip " + key + " " + direction
                + ": inventory=" + joinKeys(inv) + " steps=" + joinKeys(steps));
        return null;
    }

    /**
     * One bridge-cycle advance of a persisted explicit job.
     * Returns true while a job is active and house actuation
     * should yield this cycle. When a house actuation step is
     * awaiting verification, returns false so Actuation owns the
     * cycle and the job waits. Never throws.
     */
    public static boolean tick(Context ctx) {
        try {
            synchronized (LOCK) {
                if (!jobActive(ctx)) return false;
                if (!Store.get(ctx, Store.K_ACT_PENDING_STEP, "").isEmpty()) {
                    return false;
                }
                tickLocked(ctx);
                return jobActive(ctx);
            }
        } catch (Exception e) {
            BridgeLog.log(ctx, "ROUTINE", "exclusivity tick error: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
            return jobActive(ctx);
        }
    }

    /** Advance the job by one fire or one verification. LOCK held. */
    private static void tickLocked(Context ctx) {
        if (!jobActive(ctx)) return;
        long now = System.currentTimeMillis();
        String target = Store.get(ctx, Store.K_RF_EXCL_TARGET, "");
        String direction = Store.get(ctx, Store.K_RF_EXCL_DIRECTION, "");
        String gtRunning = Store.get(ctx, Store.K_GT_RUNNING, "");
        long gtAt = Store.getLong(ctx, Store.K_GT_AT, 0);
        String effMode = Reconciler.rawObservedMode(
                Store.get(ctx, Store.K_GT_MODE, ""));
        Map<String, String> linked = RoutineFirer.linkedNames(ctx);
        String pendingStep = Store.get(ctx, Store.K_RF_EXCL_PENDING_STEP, "");

        if (!pendingStep.isEmpty()) {
            long pendingGtAt = Store.getLong(ctx, Store.K_RF_EXCL_PENDING_GT_AT, 0);
            long pendingAt = Store.getLong(ctx, Store.K_RF_EXCL_PENDING_AT, 0);
            boolean observed = stepObserved(pendingStep, effMode, gtRunning, linked);
            if (gtAt > pendingGtAt && observed) {
                recordHistory(ctx, now, "verified", pendingStep,
                        "census=" + joinKeys(inventory(gtRunning, linked)));
                BridgeLog.log(ctx, "ROUTINE", "exclusive step verified: "
                        + pendingStep + " census="
                        + joinKeys(inventory(gtRunning, linked)));
                clearPending(ctx, now);
                // Fall through: firing the next step in the same
                // tick is still one fire, after verification.
            } else {
                if (gtAt > pendingGtAt
                        && gtAt != Store.getLong(
                                ctx, Store.K_RF_EXCL_PENDING_COUNTED_GT_AT, 0)) {
                    long cycles = Store.getLong(
                            ctx, Store.K_RF_EXCL_PENDING_CYCLES, 0) + 1;
                    SharedPreferences.Editor ed = Store.prefs(ctx).edit();
                    ed.putLong(Store.K_RF_EXCL_PENDING_CYCLES, cycles);
                    ed.putLong(Store.K_RF_EXCL_PENDING_COUNTED_GT_AT, gtAt);
                    ed.putLong(Store.K_RF_EXCL_UPDATED_AT, now);
                    ed.commit();
                    if (cycles >= VERIFY_CYCLES_MAX) {
                        blockJob(ctx, now, "switch_step_not_engaged: "
                                + pendingStep + " fired but its effect was"
                                + " not observed within " + VERIFY_CYCLES_MAX
                                + " fresh census advances; never re-fired");
                        return;
                    }
                }
                if (pendingAt > 0 && now - pendingAt > PENDING_TIMEOUT_MS) {
                    blockJob(ctx, now, "switch_step_not_verified: "
                            + pendingStep + " fired but no fresh census"
                            + " verified it within 5 min; never re-fired");
                }
                return;
            }
        }

        // No pending step: re-inventory before deciding the next
        // fire. A switch that appeared or vanished since the job
        // started is handled from current ground truth, and a
        // step whose effect already holds is never fired.
        String refusal = censusRefusal(gtAt, now,
                Store.getBool(ctx, Store.K_GT_PARSE_OK, false),
                Store.get(ctx, Store.K_GT_SOURCE, ""), gtRunning);
        if (refusal != null) {
            blockJob(ctx, now, refusal
                    + ": census no longer grounds the " + target + " flip");
            return;
        }
        if (ambiguousKey(linked) != null) {
            blockJob(ctx, now, "ambiguous_linked_name: census attribution"
                    + " is no longer exact for the " + target + " flip");
            return;
        }
        List<String> inv = inventory(gtRunning, linked);
        if ("off".equals(direction)) {
            if (!inv.contains(target)) {
                completeJob(ctx, now, inv);
                return;
            }
            fireStep(ctx, now, "switch_off:" + target, gtAt);
            return;
        }
        List<String> others = new ArrayList<>(inv);
        others.remove(target);
        if (!others.isEmpty()) {
            // Persist the remaining plan from live inventory so a
            // switch that stacked mid-job is turned off before
            // the target, in registry order.
            List<String> remaining = new ArrayList<>();
            for (String k : others) remaining.add("switch_off:" + k);
            if (!inv.contains(target)) remaining.add("switch_on:" + target);
            saveRemaining(ctx, now, remaining);
            fireStep(ctx, now, "switch_off:" + others.get(0), gtAt);
            return;
        }
        if (!inv.contains(target)) {
            saveRemaining(ctx, now, List.of("switch_on:" + target));
            fireStep(ctx, now, "switch_on:" + target, gtAt);
            return;
        }
        // Target running and alone. Verified only when the raw
        // Mode also matches where that mapping is known; a
        // census-only latch with a mismatched Mode is blocked,
        // never toggled.
        if (switchOnObserved(target, effMode, gtRunning, linked)) {
            completeJob(ctx, now, inv);
        } else {
            blockJob(ctx, now, "switch_target_mode_mismatch: " + target
                    + " switch is running alone but raw mode reads "
                    + (effMode.isEmpty() ? "None" : effMode)
                    + "; refusing to toggle it");
        }
    }

    private static boolean stepObserved(String step, String effMode,
                                        String gtRunning,
                                        Map<String, String> linked) {
        if (step.startsWith("switch_off:")) {
            return switchOffObserved(step.substring(11), gtRunning, linked);
        }
        if (step.startsWith("switch_on:")) {
            return switchOnObserved(step.substring(10), effMode, gtRunning, linked);
        }
        return false;
    }

    /** Persist pending, then fire one step. LOCK held. */
    private static void fireStep(Context ctx, long now, String step, long gtAt) {
        String key = step.substring(step.indexOf(':') + 1);
        if (!RoutineFirer.isLinked(ctx, key)) {
            blockJob(ctx, now, "not_linked: no routine linked for " + key
                    + " (step " + step + ")");
            return;
        }
        SharedPreferences.Editor ed = Store.prefs(ctx).edit();
        ed.putString(Store.K_RF_EXCL_PENDING_STEP, step);
        ed.putString(Store.K_RF_EXCL_PENDING_KEY, key);
        ed.putLong(Store.K_RF_EXCL_PENDING_GT_AT, gtAt);
        ed.putLong(Store.K_RF_EXCL_PENDING_AT, now);
        ed.putLong(Store.K_RF_EXCL_PENDING_CYCLES, 0);
        ed.putLong(Store.K_RF_EXCL_PENDING_COUNTED_GT_AT, 0);
        ed.putLong(Store.K_RF_EXCL_UPDATED_AT, now);
        // Commit BEFORE the fire: a restart after this point
        // resumes at verification and cannot double-toggle.
        ed.commit();
        String err = RoutineFirer.fire(ctx, key);
        if (err != null) {
            clearPending(ctx, now);
            blockJob(ctx, now, "fire_failed: " + err + " (step " + step + ")");
            return;
        }
        recordHistory(ctx, now, "fired", step,
                RoutineFirer.linkedName(ctx, key));
        BridgeLog.log(ctx, "ROUTINE", "exclusive step fired: " + step
                + " (" + RoutineFirer.linkedName(ctx, key) + ")");
    }

    private static void saveRemaining(Context ctx, long now, List<String> steps) {
        SharedPreferences.Editor ed = Store.prefs(ctx).edit();
        ed.putString(Store.K_RF_EXCL_STEPS, joinKeys(steps));
        ed.putLong(Store.K_RF_EXCL_UPDATED_AT, now);
        ed.commit();
    }

    private static void clearPending(Context ctx, long now) {
        SharedPreferences.Editor ed = Store.prefs(ctx).edit();
        ed.putString(Store.K_RF_EXCL_PENDING_STEP, "");
        ed.putString(Store.K_RF_EXCL_PENDING_KEY, "");
        ed.putLong(Store.K_RF_EXCL_PENDING_GT_AT, 0);
        ed.putLong(Store.K_RF_EXCL_PENDING_AT, 0);
        ed.putLong(Store.K_RF_EXCL_PENDING_CYCLES, 0);
        ed.putLong(Store.K_RF_EXCL_PENDING_COUNTED_GT_AT, 0);
        ed.putLong(Store.K_RF_EXCL_UPDATED_AT, now);
        ed.commit();
    }

    private static void completeJob(Context ctx, long now, List<String> inv) {
        SharedPreferences.Editor ed = Store.prefs(ctx).edit();
        ed.putString(Store.K_RF_EXCL_STATE, "verified");
        ed.putString(Store.K_RF_EXCL_FINAL, joinKeys(inv));
        ed.putString(Store.K_RF_EXCL_OUTCOME, "verified");
        ed.putLong(Store.K_RF_EXCL_UPDATED_AT, now);
        ed.commit();
        recordHistory(ctx, now, "verified", "",
                "final=" + joinKeys(inv));
        BridgeLog.log(ctx, "ROUTINE", "exclusive flip verified: "
                + Store.get(ctx, Store.K_RF_EXCL_TARGET, "") + " "
                + Store.get(ctx, Store.K_RF_EXCL_DIRECTION, "")
                + " final=" + joinKeys(inv));
        BridgeService.requestCycle(ctx, "switch-exclusivity");
    }

    private static void blockJob(Context ctx, long now, String reason) {
        SharedPreferences.Editor ed = Store.prefs(ctx).edit();
        ed.putString(Store.K_RF_EXCL_STATE, "blocked");
        ed.putString(Store.K_RF_EXCL_OUTCOME, reason);
        ed.putLong(Store.K_RF_EXCL_UPDATED_AT, now);
        ed.commit();
        recordHistory(ctx, now, "blocked",
                Store.get(ctx, Store.K_RF_EXCL_PENDING_STEP, ""), reason);
        BridgeLog.log(ctx, "ROUTINE", "exclusive flip blocked: " + reason);
        BridgeService.requestCycle(ctx, "switch-exclusivity");
    }

    private static void recordHistory(Context ctx, long at, String action,
                                      String step, String outcome) {
        try {
            String raw = Store.get(ctx, Store.K_RF_EXCL_HISTORY, "");
            JSONArray arr = raw.isEmpty() ? new JSONArray() : new JSONArray(raw);
            JSONObject h = new JSONObject();
            h.put("at", at);
            h.put("target", Store.get(ctx, Store.K_RF_EXCL_TARGET, ""));
            h.put("action", action == null ? "" : action);
            h.put("step", step == null ? "" : step);
            h.put("outcome", outcome == null ? "" : outcome);
            arr.put(h);
            while (arr.length() > 16) arr.remove(0);
            Store.prefs(ctx).edit()
                    .putString(Store.K_RF_EXCL_HISTORY, arr.toString())
                    .commit();
        } catch (Exception ignored) {}
    }

    /** Report snapshot, carried under routine_fire.exclusivity. */
    public static JSONObject snapshot(Context ctx) {
        JSONObject o = new JSONObject();
        try {
            o.put("state", Store.get(ctx, Store.K_RF_EXCL_STATE, ""));
            o.put("target", Store.get(ctx, Store.K_RF_EXCL_TARGET, ""));
            o.put("direction", Store.get(ctx, Store.K_RF_EXCL_DIRECTION, ""));
            o.put("inventory", Store.get(ctx, Store.K_RF_EXCL_INVENTORY, ""));
            o.put("steps", Store.get(ctx, Store.K_RF_EXCL_STEPS, ""));
            o.put("pending_step",
                    Store.get(ctx, Store.K_RF_EXCL_PENDING_STEP, ""));
            o.put("started_at", Store.getLong(ctx, Store.K_RF_EXCL_STARTED_AT, 0));
            o.put("updated_at", Store.getLong(ctx, Store.K_RF_EXCL_UPDATED_AT, 0));
            o.put("outcome", Store.get(ctx, Store.K_RF_EXCL_OUTCOME, ""));
            o.put("final", Store.get(ctx, Store.K_RF_EXCL_FINAL, ""));
            String raw = Store.get(ctx, Store.K_RF_EXCL_HISTORY, "");
            o.put("history", raw.isEmpty() ? new JSONArray() : new JSONArray(raw));
            // Live inventory from the current census, exact match.
            o.put("running_exclusive", joinKeys(inventory(
                    Store.get(ctx, Store.K_GT_RUNNING, ""),
                    RoutineFirer.linkedNames(ctx))));
        } catch (Exception ignored) {}
        return o;
    }
}
