package com.jonathancruzate.metamusedeviceassistance;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Actuation (v1.40.0) — the reconciler's live executor. This is the
 * end of shadow mode (Jonathan's order, 2026-12-02: "Muse device
 * Assistance should not be in shadow mode anymore").
 *
 * History, compressed: Phase 2 actuation (v1.3.0–v1.22.0) auto-fired
 * on desired-poll drift and was removed in v1.23.0 after the
 * Nov 10–13 double-fire failures — the armed app and mode-sync.sh
 * both fired the same Samsung Switch routines. v1.35.0 revived
 * firing as the command-driven RoutineFirer only. v1.40.0 wires the
 * reconciler to that same RoutineFirer AND stands mode-sync.sh's
 * phone-mode firing leg down in the same handling (it publishes
 * desired state to the relay and nothing more), so this app is the
 * single phone-mode writer and the double-fire is impossible by
 * construction: one writer, one stored plan, one step per cycle.
 *
 * Discipline (fail-closed, every gate mandatory):
 *  - Actuation runs once per 60 s bridge cycle, after
 *    Reconciler.evaluate, and executes at most ONE step per cycle.
 *  - On a drift verdict it computes the plan ONCE for the desired
 *    seq, in the Reconciler's own step order: (a) drifted-latch
 *    clear — toggle that mode's switch ON, then OFF, one action per
 *    cycle; (b) the Away-latch clear as its own step; (c) fire the
 *    target mode's routine. The stored plan governs until it
 *    completes, blocks, or the desired state changes.
 *  - A step fires only when ground truth is fresh (&lt;30 min) and
 *    parse-ok, the desired state is unchanged since the plan was
 *    made (same seq + mode), and the step's routine key is linked
 *    in-app. An unlinked key is a typed block, never a fire.
 *  - A step whose effect is already observed in ground truth is
 *    advanced WITHOUT firing (a toggle fired at a state already in
 *    effect would flip it off — the standing never-re-fire rule).
 *  - After each fire, the NEXT cycle verifies the step's effect
 *    against fresh ground truth and records the outcome in the
 *    report's actuation object: verified / not_engaged (effect not
 *    observed within 3 verify cycles — the plan blocks for that
 *    seq; no blind re-fire of a toggle) / superseded (desired
 *    changed mid-plan) / blocked (a gate or the fire itself
 *    failed, typed reason kept).
 *  - A completed step is never repeated for the same desired seq:
 *    progress is the persisted plan index.
 *  - (v1.51.0) Planning and verification judge the RAW Settings mode
 *    only: the running census lists switch routines while their Mode
 *    is off, and resolving "observed" from census substrings certified
 *    engagements that never happened (seq 307, 2026-12-08). The Away
 *    latch (no raw mode) keeps its census logic.
 *  - (v1.51.0) A fire:<mode> step that resolves not_engaged gets ONE
 *    escalated retry inside the same seq before the plan blocks:
 *    wake the device, run the verified unlock verb (UnlockRouter),
 *    re-fire once. A stored-intent replay is accepted idle/locked
 *    but the Modes side does not apply it then — every first-fire
 *    failure on 2026-12-05/07/08 fired idle, both manual successes
 *    were awake + unlocked. Only a failed escalation blocks.
 *  - (v1.55.0, Jonathan's order 2026-12-16) Mode switches are
 *    exclusive. Planning inventories the running mapped switches
 *    by exact linked name (SwitchExclusivity) and puts a verified
 *    switch_off step for every stacked switch ahead of the target
 *    fire. A target already engaged with only others stacked
 *    turns only the others off, never re-fires the target. An
 *    idling target latch (switch running, raw Mode elsewhere) is
 *    switched off and verified before the target fire, instead
 *    of relying on the escalated re-fire to toggle it back on.
 *    Power, meeting, and momentary routines are never planned.
 *    Stored pre-v1.55 plans replan once (plan format v2) so an
 *    already-stacked state cleans up after install.
 *
 * House mode -> RoutineFirer key: home->home, night->sleep,
 * morning->morning, away->away (the Switch Away latch fire).
 */
public final class Actuation {

    static final long GT_FRESH_MS = 30 * 60 * 1000;
    static final int VERIFY_CYCLES_MAX = 3;
    // Bounded recovery (v1.46.0, 2026-12-04 — Jonathan: "Make sure
    // this never happens again"): a blocked plan must not strand the
    // phone indefinitely (seq 274 blocked at 15:30 UTC and sat until
    // 22:04 EST). After BLOCK_COOLDOWN_MS the block expires, the plan
    // is recomputed from fresh ground truth (with the v1.46 parser
    // the replanned plan is latch-aware), and execution resumes —
    // at most RECOVERY_MAX times per desired seq; after that the
    // plan stays blocked for the seq (fail-closed, as before).
    public static final long BLOCK_COOLDOWN_MS = 25 * 60 * 1000;
    public static final int RECOVERY_MAX = 3;

    /** Pure: is a block recorded at blockedAt due for a recovery
     *  replan at now, given how many recoveries this seq has used? */
    public static boolean recoveryDue(long blockedAt, long now, int attempts) {
        return blockedAt > 0 && attempts < RECOVERY_MAX
                && now - blockedAt >= BLOCK_COOLDOWN_MS;
    }

    /** Pure: has this seq used up its bounded recoveries? */
    public static boolean recoveryExhausted(int attempts) {
        return attempts >= RECOVERY_MAX;
    }

    /** Pure (v1.47.0): does a verify cycle count? Only when the
     *  ground truth under evaluation is NEWER than the ground truth
     *  stored at fire time. Before this rule, every tick counted a
     *  cycle even when gtAt had not advanced — fires resolved
     *  not_engaged ~4 s after firing, judged against the SAME
     *  pre-fire dump (seq 279/280, 2026-12-05). */
    public static boolean verifyCounts(long gtAt, long fireGtAt) {
        return gtAt > fireGtAt;
    }

    private Actuation() {}

    // ---- pure planning (no Android state; gate-suite tested) ----

    public static boolean awayLatched(String gtRunning) {
        return gtRunning != null && gtRunning.toLowerCase().contains("switch away");
    }

    /** Samsung mode name -> RoutineFirer registry key. */
    public static String samsungKeyForMode(String samsungMode) {
        if (samsungMode == null) return null;
        if (samsungMode.equalsIgnoreCase("home")) return "home";
        if (samsungMode.equalsIgnoreCase("sleep")) return "sleep";
        if (samsungMode.equalsIgnoreCase("morning")) return "morning";
        if (samsungMode.equalsIgnoreCase("theater")) return "theater";
        if (samsungMode.equalsIgnoreCase("driving")) return "driving";
        if (samsungMode.equalsIgnoreCase("exercise")) return "exercise";
        if (samsungMode.equalsIgnoreCase("work")) return "work";
        if (samsungMode.equalsIgnoreCase("relax")) return "relax";
        return null;
    }

    /** House mode -> RoutineFirer registry key. */
    public static String houseKeyForMode(String houseMode) {
        if (houseMode == null) return null;
        switch (houseMode.toLowerCase()) {
            case "home": return "home";
            case "night": return "sleep";
            case "morning": return "morning";
            case "away": return "away";
            default: return null;
        }
    }

    /**
     * The ordered step list for a drift. Step ids:
     * "switch_off:<key>" (v1.55.0 exclusivity cleanup),
     * "latch_on:<SamsungMode>", "latch_off:<SamsungMode>",
     * "fire:<houseMode>". An in-sync state yields an empty list;
     * a truncated running list yields an empty list too, because
     * no switch decision may rest on it (fail closed). The
     * three-argument form inventories against the canonical
     * linked names and exists for the gate suite; live planning
     * passes the on-device linked names.
     */
    public static List<String> planSteps(String desired, String effMode,
                                         String gtRunning) {
        return planSteps(desired, effMode, gtRunning,
                SwitchExclusivity.canonicalLinkedNames());
    }

    public static List<String> planSteps(String desired, String effMode,
                                         String gtRunning,
                                         java.util.Map<String, String> linkedNames) {
        List<String> steps = new ArrayList<>();
        if (desired == null || desired.isEmpty()) return steps;
        if (Reconciler.runningListTruncated(gtRunning)) return steps;
        String d = desired.toLowerCase();
        String targetKey = houseKeyForMode(d);
        if (targetKey == null) return steps;
        List<String> inventory =
                SwitchExclusivity.inventory(gtRunning, linkedNames);
        List<String> others =
                SwitchExclusivity.others(gtRunning, linkedNames, targetKey);

        // Exclusivity first: every stacked switch beside the
        // target turns off, verified one at a time, before any
        // target fire. Away is one of the exclusive keys, so its
        // cleanup is a switch_off step like the rest.
        for (String key : others) steps.add("switch_off:" + key);

        if ("away".equals(d)) {
            if (!inventory.contains("away")) steps.add("fire:away");
            return steps;
        }

        String target = Reconciler.samsungModeFor(d);
        boolean rawMatches = target != null && effMode != null
                && target.equalsIgnoreCase(effMode);
        if (rawMatches) {
            // Target engaged; only the stacked others turn off.
            // The target is never re-fired.
            return steps;
        }
        // Drifted latch: a Mode reads active but its switch
        // routine is not running. Toggle its switch on, then off,
        // to clear it before firing the target. When the drifted
        // Mode is the target itself, the same pair re-engages the
        // switch so the target fire toggles from a known state.
        if (effMode != null && !effMode.isEmpty() && !"none".equalsIgnoreCase(effMode)
                && !Reconciler.runningNamesMode(gtRunning, effMode)) {
            steps.add("latch_on:" + effMode);
            steps.add("latch_off:" + effMode);
        }
        if (inventory.contains(targetKey)) {
            // Idling target latch: the target switch runs while
            // the raw Mode is elsewhere (seq 307). Switch it off
            // and verify, so the target fire turns it on instead
            // of toggling it off.
            steps.add("switch_off:" + targetKey);
        }
        steps.add("fire:" + d);
        return steps;
    }

    /** Step id -> RoutineFirer registry key (null when none exists). */
    public static String routineKeyForStep(String step) {
        if (step == null) return null;
        if (step.equals("away_off")) return "away";
        if (step.startsWith("switch_off:")) {
            String key = step.substring(11);
            return SwitchExclusivity.isExclusive(key) ? key : null;
        }
        if (step.startsWith("fire:")) return houseKeyForMode(step.substring(5));
        if (step.startsWith("latch_on:")) return samsungKeyForMode(step.substring(9));
        if (step.startsWith("latch_off:")) return samsungKeyForMode(step.substring(10));
        return null;
    }

    /** The mode a step is about, for the report's target field. */
    public static String targetOfStep(String step) {
        if (step == null) return "";
        if (step.equals("away_off")) return "Away";
        if (step.startsWith("switch_off:")) {
            String key = step.substring(11);
            String mode = SwitchExclusivity.samsungModeForKey(key);
            if (mode != null) return mode;
            return key.isEmpty() ? "" : Character.toUpperCase(key.charAt(0))
                    + key.substring(1);
        }
        if (step.startsWith("fire:")) {
            String house = step.substring(5);
            if ("away".equals(house)) return "Away";
            String t = Reconciler.samsungModeFor(house);
            return t == null ? house : t;
        }
        if (step.startsWith("latch_on:")) return step.substring(9);
        if (step.startsWith("latch_off:")) return step.substring(10);
        return "";
    }

    /** True when ground truth already shows this step's effect. */
    public static boolean stepEffectObserved(String step, String effMode,
                                             String gtRunning) {
        return stepEffectObserved(step, effMode, gtRunning,
                SwitchExclusivity.canonicalLinkedNames());
    }

    public static boolean stepEffectObserved(String step, String effMode,
                                             String gtRunning,
                                             java.util.Map<String, String> linkedNames) {
        if (step == null) return false;
        String eff = effMode == null ? "" : effMode;
        if (step.equals("away_off")) return !awayLatched(gtRunning);
        if (step.startsWith("switch_off:")) {
            return SwitchExclusivity.switchOffObserved(
                    step.substring(11), gtRunning, linkedNames);
        }
        if (step.startsWith("latch_on:")) {
            return Reconciler.runningNamesMode(gtRunning, step.substring(9));
        }
        if (step.startsWith("latch_off:")) {
            String m = step.substring(10);
            // Absence on a truncated list is inconclusive (v1.47.0):
            // the switch may be hidden in the "N others".
            if (Reconciler.runningListTruncated(gtRunning)) return false;
            return !Reconciler.runningNamesMode(gtRunning, m) && !m.equalsIgnoreCase(eff);
        }
        if (step.startsWith("fire:")) {
            String house = step.substring(5);
            if ("away".equals(house)) return awayLatched(gtRunning);
            String target = Reconciler.samsungModeFor(house);
            return target != null && target.equalsIgnoreCase(eff);
        }
        return false;
    }

    public static String sigOf(String desired, List<String> steps) {
        StringBuilder sb = new StringBuilder(desired == null ? "" : desired.toLowerCase());
        for (String s : steps) sb.append('|').append(s);
        return sb.toString();
    }

    // ---- live engine (Android glue) ----

    /** One bridge cycle of actuation. Never throws. */
    public static void tick(Context ctx) {
        try {
            synchronized (SwitchExclusivity.LOCK) {
                tickInner(ctx);
            }
        } catch (Exception e) {
            BridgeLog.log(ctx, "ACTUATION", "tick error: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }

    private static void tickInner(Context ctx) {
        if (DeviceProfile.isTv(ctx) || DeviceProfile.isDuo(ctx)) return;
        long now = System.currentTimeMillis();
        String desired = Store.get(ctx, Store.K_DESIRED_MODE, "");
        long seq = Store.getLong(ctx, Store.K_DESIRED_SEQ, -1);
        String verdict = Store.get(ctx, Store.K_VERDICT, "unknown");
        String gtMode = Store.get(ctx, Store.K_GT_MODE, "");
        String gtRunning = Store.get(ctx, Store.K_GT_RUNNING, "");
        long gtAt = Store.getLong(ctx, Store.K_GT_AT, 0);
        boolean parseOk = Store.getBool(ctx, Store.K_GT_PARSE_OK, false);
        boolean gtFresh = parseOk && gtAt != 0 && (now - gtAt) <= GT_FRESH_MS;
        // v1.51.0: planning and verification judge the RAW Settings
        // mode only (Reconciler.rawObservedMode). effMode keeps its
        // name (the gate suite pins these signatures) but is now the
        // raw mode: "" when no Mode is engaged. The running-list
        // resolution previously fed here certified engagements from
        // census substrings while the Mode was off (seq 307).
        String effMode = Reconciler.rawObservedMode(gtMode);
        java.util.Map<String, String> linked = RoutineFirer.linkedNames(ctx);

        // 1) A fired step awaiting verification owns this cycle:
        //    verification is the cycle's one action.
        String pendingStep = Store.get(ctx, Store.K_ACT_PENDING_STEP, "");
        if (!pendingStep.isEmpty()) {
            long pSeq = Store.getLong(ctx, Store.K_ACT_PENDING_SEQ, -1);
            String pDesired = Store.get(ctx, Store.K_ACT_PENDING_DESIRED, "");
            if (pSeq != seq || !pDesired.equalsIgnoreCase(desired)) {
                completeFire(ctx, "superseded", now);
                clearPending(ctx);
                decision(ctx, now, seq, desired, effMode, verdict, "none",
                        "", "", "",
                        "pending fire superseded by a newer desired state");
                return;
            }
            if (!gtFresh) {
                decision(ctx, now, seq, desired, effMode, verdict,
                        "awaiting_verify", pendingStep, targetOfStep(pendingStep),
                        RoutineFirer.linkedName(ctx,
                                Store.get(ctx, Store.K_ACT_PENDING_KEY, "")),
                        "ground truth not fresh; verification deferred");
                return;
            }
            // v1.47.0: a verify cycle only counts against a dump NEWER
            // than the one stored at fire time. The same pre-fire dump
            // re-evaluated every tick resolved every fire not_engaged
            // within seconds (seq 279/280). No advance -> awaiting,
            // cycle counter untouched, no verdict on stale evidence.
            long fireGtAt = Store.getLong(ctx, Store.K_ACT_PENDING_GT_AT, 0);
            if (fireGtAt == 0) {
                // Pending state written before v1.47.0: fall back to
                // the last-fire record's stored ground-truth time.
                fireGtAt = Store.getLong(ctx, Store.K_ACT_LF_GT_AT, 0);
            }
            if (!verifyCounts(gtAt, fireGtAt)) {
                decision(ctx, now, seq, desired, effMode, verdict,
                        "awaiting_verify", pendingStep, targetOfStep(pendingStep),
                        RoutineFirer.linkedName(ctx,
                                Store.get(ctx, Store.K_ACT_PENDING_KEY, "")),
                        "ground truth has not advanced past the fire"
                                + " (gt_at=" + gtAt + ", fire_gt_at=" + fireGtAt
                                + "); verify cycle not counted");
                return;
            }
            if (stepEffectObserved(pendingStep, effMode, gtRunning, linked)) {
                completeFire(ctx, "verified", now);
                advancePast(ctx, pendingStep);
                clearPending(ctx);
                decision(ctx, now, seq, desired, effMode, verdict, "verified",
                        pendingStep, targetOfStep(pendingStep), "",
                        "step effect observed in fresh ground truth");
                BridgeLog.log(ctx, "ACTUATION", "step verified: " + pendingStep
                        + " (desired " + desired + " seq " + seq + ")");
            } else {
                int cycles = (int) Store.getLong(ctx, Store.K_ACT_PENDING_CYCLES, 0) + 1;
                Store.put(ctx, Store.K_ACT_PENDING_CYCLES, cycles);
                if (cycles >= VERIFY_CYCLES_MAX) {
                    // v1.51.0 escalated retry: a fire:<mode> step whose
                    // target is a real Samsung Mode gets ONE wake +
                    // verified-unlock re-fire inside the same seq
                    // before the plan blocks. Root cause (proven
                    // 2026-12-08): a stored-intent replay is accepted
                    // while the phone is idle/locked but the Modes
                    // side does not apply it; every first-fire failure
                    // (Dec 5, Dec 7, twice Dec 8) fired idle, and both
                    // manual successes came with the phone awake and
                    // unlocked. The old shape blocked the plan for the
                    // 25 min cooldown and stranded the mode. The
                    // unlock verb verifies its end state (interactive
                    // + keyguard dismissed) and never touches
                    // credentials; a secure lock fails typed and the
                    // plan blocks as before, with the reason extended.
                    String escNote = "";
                    String pKey = Store.get(ctx, Store.K_ACT_PENDING_KEY, "");
                    boolean alreadyEscalated =
                            Store.getBool(ctx, Store.K_ACT_PENDING_ESCALATED, false);
                    String fireHouse = pendingStep.startsWith("fire:")
                            ? pendingStep.substring(5) : "";
                    boolean realModeFire = !fireHouse.isEmpty()
                            && Reconciler.samsungModeFor(fireHouse) != null
                            && !pKey.isEmpty();
                    // v1.55.0: a switch_off cleanup step gets the
                    // same one escalated retry; an idle/locked
                    // replay does not apply on the Modes side
                    // whether it toggles a switch on or off.
                    boolean switchOffStep = pendingStep.startsWith("switch_off:")
                            && SwitchExclusivity.isExclusive(pKey);
                    realModeFire = (realModeFire || switchOffStep) && !pKey.isEmpty();
                    if (realModeFire && !alreadyEscalated) {
                        Store.put(ctx, Store.K_ACT_PENDING_ESCALATED, true);
                        LoopbackAdb.Result un = UnlockRouter.execute(ctx);
                        if (un.ok) {
                            String reErr = RoutineFirer.fire(ctx, pKey);
                            if (reErr == null) {
                                Store.put(ctx, Store.K_ACT_PENDING_CYCLES, 0);
                                Store.put(ctx, Store.K_ACT_PENDING_GT_AT, gtAt);
                                Store.put(ctx, Store.K_ACT_PENDING_AT, now);
                                String rName = RoutineFirer.linkedName(ctx, pKey);
                                setLastFire(ctx, seq, desired, pendingStep,
                                        targetOfStep(pendingStep), rName,
                                        now, gtAt, "fired", 0);
                                recordHistory(ctx, now, seq, desired,
                                        "escalated_refire", pendingStep,
                                        targetOfStep(pendingStep),
                                        "unlock verified; re-fired once in the same seq");
                                decision(ctx, now, seq, desired, effMode, verdict,
                                        "escalated_refire", pendingStep,
                                        targetOfStep(pendingStep), rName,
                                        "first fire did not engage (idle/locked); "
                                                + "woke + verified unlock, re-fired once");
                                BridgeLog.log(ctx, "ACTUATION",
                                        "escalated re-fire: " + pendingStep
                                                + " after verified unlock (desired "
                                                + desired + " seq " + seq + ")");
                                return;
                            }
                            escNote = "; escalated re-fire failed: " + reErr;
                        } else {
                            escNote = "; escalation unlock failed: "
                                    + (un.error != null ? un.error : "not unlocked");
                        }
                    }
                    completeFire(ctx, "not_engaged", now);
                    String reason = "not_engaged: step " + pendingStep
                            + " fired but its effect was not observed within "
                            + VERIFY_CYCLES_MAX + " verify cycles" + escNote;
                    blockPlan(ctx, seq, storedPlanSig(ctx), reason);
                    clearPending(ctx);
                    decision(ctx, now, seq, desired, effMode, verdict, "blocked",
                            pendingStep, targetOfStep(pendingStep), "", reason);
                    BridgeLog.log(ctx, "ACTUATION", reason
                            + " — plan blocked for seq " + seq);
                } else {
                    decision(ctx, now, seq, desired, effMode, verdict,
                            "awaiting_verify", pendingStep,
                            targetOfStep(pendingStep), "",
                            "fired; awaiting observed effect (verify cycle "
                                    + cycles + " of " + VERIFY_CYCLES_MAX + ")");
                }
            }
            return;
        }

        // 2) No pending fire: only a drift verdict actuates.
        if (!"drift".equals(verdict)) {
            decision(ctx, now, seq, desired, effMode, verdict, "none", "", "", "",
                    "in_sync".equals(verdict)
                            ? "observed matches desired; nothing to fire"
                            : "no actuation without a drift verdict");
            return;
        }

        // 3) Load the stored plan for this desired seq, or start one.
        //    The stored plan governs: recomputing mid-plan would drop
        //    the latch_off half of a drifted-latch clear once its
        //    latch_on lands (the switch then reads as running).
        List<String> steps;
        int index;
        long planSeq = Store.getLong(ctx, Store.K_ACT_PLAN_SEQ, -2);
        String planMode = Store.get(ctx, Store.K_ACT_PLAN_MODE, "");
        // v1.55.0 plan format v2: a stored pre-exclusivity plan
        // (including a completed empty plan under a stacked
        // state) replans once from fresh ground truth. The
        // blocked/recovery state for the seq is preserved: only
        // the step list is recomputed, and every step still
        // passes the effect-observed gate before firing.
        boolean stalePlanFormat =
                Store.getLong(ctx, Store.K_ACT_PLAN_VERSION, 0) < 2
                        && planSeq == seq && planMode.equalsIgnoreCase(desired);
        if (stalePlanFormat && gtFresh) {
            steps = planSteps(desired, effMode, gtRunning, linked);
            index = 0;
            savePlan(ctx, seq, desired, steps, index);
            BridgeLog.log(ctx, "ACTUATION", "plan format v2 replan for desired "
                    + desired + " seq " + seq + ": " + steps);
        } else if (planSeq != seq || !planMode.equalsIgnoreCase(desired)) {
            steps = planSteps(desired, effMode, gtRunning, linked);
            index = 0;
            savePlan(ctx, seq, desired, steps, index);
            Store.put(ctx, Store.K_ACT_BLOCKED_SEQ, -1);
            Store.put(ctx, Store.K_ACT_BLOCKED_SIG, "");
            Store.put(ctx, Store.K_ACT_BLOCKED_REASON, "");
            Store.put(ctx, Store.K_ACT_BLOCKED_AT, 0);
            Store.put(ctx, Store.K_ACT_RECOVERY_SEQ, seq);
            Store.put(ctx, Store.K_ACT_RECOVERY_COUNT, 0);
            if (!steps.isEmpty()) {
                BridgeLog.log(ctx, "ACTUATION", "plan for desired " + desired
                        + " seq " + seq + ": " + steps);
            }
        } else {
            steps = loadSteps(ctx);
            index = (int) Store.getLong(ctx, Store.K_ACT_PLAN_INDEX, 0);
        }
        if (steps.isEmpty() || index >= steps.size()) {
            // v1.55.0: a completed plan does not strand a stack
            // that appeared after it finished. When fresh ground
            // truth plans a different step list than the completed
            // one, replan and execute the new steps; an identical
            // list stays complete, so a finished step never
            // re-fires inside the same seq.
            List<String> current = gtFresh
                    ? planSteps(desired, effMode, gtRunning, linked)
                    : steps;
            if (!current.isEmpty()
                    && !sigOf(desired, current).equals(sigOf(desired, steps))) {
                steps = current;
                index = 0;
                savePlan(ctx, seq, desired, steps, index);
                BridgeLog.log(ctx, "ACTUATION", "completed plan replanned for"
                        + " desired " + desired + " seq " + seq + ": " + steps);
            } else {
                decision(ctx, now, seq, desired, effMode, verdict, "none",
                        "", "", "",
                        "plan complete; awaiting an in-sync verdict");
                return;
            }
        }
        String sig = sigOf(desired, steps);
        if (Store.getLong(ctx, Store.K_ACT_BLOCKED_SEQ, -1) == seq
                && sig.equals(Store.get(ctx, Store.K_ACT_BLOCKED_SIG, ""))) {
            long blockedAt = Store.getLong(ctx, Store.K_ACT_BLOCKED_AT, 0);
            int attempts = Store.getLong(ctx, Store.K_ACT_RECOVERY_SEQ, -1) == seq
                    ? (int) Store.getLong(ctx, Store.K_ACT_RECOVERY_COUNT, 0) : 0;
            if (recoveryDue(blockedAt, now, attempts) && gtFresh) {
                // Bounded recovery: expire the block and replan from
                // fresh ground truth, then fall through to execute
                // the replanned plan's first step this cycle. All
                // fail-closed gates below still apply to the fire.
                int nextAttempts = attempts + 1;
                Store.put(ctx, Store.K_ACT_RECOVERY_SEQ, seq);
                Store.put(ctx, Store.K_ACT_RECOVERY_COUNT, nextAttempts);
                Store.put(ctx, Store.K_ACT_BLOCKED_SEQ, -1);
                Store.put(ctx, Store.K_ACT_BLOCKED_SIG, "");
                Store.put(ctx, Store.K_ACT_BLOCKED_REASON, "");
                Store.put(ctx, Store.K_ACT_BLOCKED_AT, 0);
                steps = planSteps(desired, effMode, gtRunning, linked);
                index = 0;
                savePlan(ctx, seq, desired, steps, index);
                sig = sigOf(desired, steps);
                recordHistory(ctx, now, seq, desired, "recovery_replan", "",
                        "", "attempt " + nextAttempts + " of " + RECOVERY_MAX);
                BridgeLog.log(ctx, "ACTUATION", "blocked plan for seq " + seq
                        + " expired after cooldown; recovery replan "
                        + nextAttempts + " of " + RECOVERY_MAX + ": " + steps);
                if (steps.isEmpty() || index >= steps.size()) {
                    decision(ctx, now, seq, desired, effMode, verdict, "none",
                            "", "", "",
                            "recovery replan complete; awaiting an in-sync verdict");
                    return;
                }
            } else {
                String reason = Store.get(ctx, Store.K_ACT_BLOCKED_REASON, "blocked");
                if (recoveryExhausted(attempts)) {
                    reason += " (recovery attempts exhausted: " + attempts
                            + " of " + RECOVERY_MAX + "; stays blocked for this seq)";
                } else if (blockedAt > 0) {
                    reason += " (recovery replan due in "
                            + Math.max(0, (BLOCK_COOLDOWN_MS - (now - blockedAt)) / 60000)
                            + " min; attempt " + (attempts + 1) + " of " + RECOVERY_MAX + ")";
                }
                decision(ctx, now, seq, desired, effMode, verdict, "blocked",
                        steps.get(index), targetOfStep(steps.get(index)), "", reason);
                return;
            }
        }

        String step = steps.get(index);
        String target = targetOfStep(step);
        String key = routineKeyForStep(step);

        // Gate A: fresh, parse-ok ground truth at fire time.
        if (!gtFresh) {
            decision(ctx, now, seq, desired, effMode, verdict, "blocked",
                    step, target, "",
                    "ground_truth_stale: no fire without fresh parse-ok ground truth");
            return;
        }
        // Gate B: the step's effect is already in effect — advance
        // without firing (never re-fire a toggle at a live state).
        if (stepEffectObserved(step, effMode, gtRunning, linked)) {
            Store.put(ctx, Store.K_ACT_PLAN_INDEX, index + 1);
            recordHistory(ctx, now, seq, desired, "skip", step, target,
                    "already_in_effect");
            decision(ctx, now, seq, desired, effMode, verdict, "verified",
                    step, target, "",
                    "step effect already observed; advanced without firing");
            return;
        }
        // Gate C: the step's routine key must be linked in-app.
        if (key == null) {
            String reason = "no_routine_key: step " + step + " maps to no registry key";
            blockPlan(ctx, seq, sig, reason);
            decision(ctx, now, seq, desired, effMode, verdict, "blocked",
                    step, target, "", reason);
            recordHistory(ctx, now, seq, desired, "blocked", step, target, reason);
            return;
        }
        if (!RoutineFirer.isLinked(ctx, key)) {
            String reason = "routine_not_linked: no routine linked for key '"
                    + key + "' (step " + step + ")";
            blockPlan(ctx, seq, sig, reason);
            decision(ctx, now, seq, desired, effMode, verdict, "blocked",
                    step, target, "", reason);
            recordHistory(ctx, now, seq, desired, "blocked", step, target, reason);
            BridgeLog.log(ctx, "ACTUATION", reason + " — plan blocked for seq " + seq);
            return;
        }

        // Fire the one step. A fire error blocks the plan for this
        // seq (fail-closed; the next desired change re-arms).
        String routineName = RoutineFirer.linkedName(ctx, key);
        String err = RoutineFirer.fire(ctx, key);
        if (err != null) {
            String reason = "fire_failed: " + err;
            blockPlan(ctx, seq, sig, reason);
            setLastFire(ctx, seq, desired, step, target, routineName, now, gtAt,
                    "blocked", now);
            decision(ctx, now, seq, desired, effMode, verdict, "blocked",
                    step, target, routineName, reason);
            recordHistory(ctx, now, seq, desired, "blocked", step, target, reason);
            BridgeLog.log(ctx, "ACTUATION", reason + " (step " + step
                    + ") — plan blocked for seq " + seq);
            return;
        }
        Store.put(ctx, Store.K_ACT_PENDING_STEP, step);
        Store.put(ctx, Store.K_ACT_PENDING_KEY, key);
        Store.put(ctx, Store.K_ACT_PENDING_SEQ, seq);
        Store.put(ctx, Store.K_ACT_PENDING_DESIRED, desired);
        Store.put(ctx, Store.K_ACT_PENDING_AT, now);
        Store.put(ctx, Store.K_ACT_PENDING_GT_AT, gtAt);
        Store.put(ctx, Store.K_ACT_PENDING_CYCLES, 0);
        Store.put(ctx, Store.K_ACT_PENDING_ESCALATED, false);
        setLastFire(ctx, seq, desired, step, target, routineName, now, gtAt,
                "fired", 0);
        decision(ctx, now, seq, desired, effMode, verdict, "fired",
                step, target, routineName,
                "fired step " + (index + 1) + " of " + steps.size()
                        + " for desired seq " + seq + "; verification next cycle");
        recordHistory(ctx, now, seq, desired, "fired", step, target, "");
        BridgeLog.log(ctx, "ACTUATION", "fired step " + step + " via routine key "
                + key + " (" + routineName + ") for desired " + desired
                + " seq " + seq);
    }

    // ---- state helpers ----

    private static void savePlan(Context ctx, long seq, String mode,
                                 List<String> steps, int index) {
        Store.put(ctx, Store.K_ACT_PLAN_SEQ, seq);
        Store.put(ctx, Store.K_ACT_PLAN_MODE, mode == null ? "" : mode);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < steps.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(steps.get(i));
        }
        Store.put(ctx, Store.K_ACT_PLAN_STEPS, sb.toString());
        Store.put(ctx, Store.K_ACT_PLAN_INDEX, index);
        Store.put(ctx, Store.K_ACT_PLAN_VERSION, 2);
    }

    private static List<String> loadSteps(Context ctx) {
        List<String> out = new ArrayList<>();
        String joined = Store.get(ctx, Store.K_ACT_PLAN_STEPS, "");
        if (!joined.isEmpty()) {
            for (String s : joined.split(",")) if (!s.isEmpty()) out.add(s);
        }
        return out;
    }

    private static String storedPlanSig(Context ctx) {
        return sigOf(Store.get(ctx, Store.K_ACT_PLAN_MODE, ""), loadSteps(ctx));
    }

    private static void advancePast(Context ctx, String step) {
        List<String> steps = loadSteps(ctx);
        int index = (int) Store.getLong(ctx, Store.K_ACT_PLAN_INDEX, 0);
        if (index < steps.size() && steps.get(index).equals(step)) {
            Store.put(ctx, Store.K_ACT_PLAN_INDEX, index + 1);
        }
    }

    private static void clearPending(Context ctx) {
        Store.put(ctx, Store.K_ACT_PENDING_STEP, "");
        Store.put(ctx, Store.K_ACT_PENDING_KEY, "");
        Store.put(ctx, Store.K_ACT_PENDING_CYCLES, 0);
        Store.put(ctx, Store.K_ACT_PENDING_GT_AT, 0);
        Store.put(ctx, Store.K_ACT_PENDING_ESCALATED, false);
    }

    private static void blockPlan(Context ctx, long seq, String sig, String reason) {
        Store.put(ctx, Store.K_ACT_BLOCKED_SEQ, seq);
        Store.put(ctx, Store.K_ACT_BLOCKED_SIG, sig == null ? "" : sig);
        Store.put(ctx, Store.K_ACT_BLOCKED_REASON, reason == null ? "" : reason);
        Store.put(ctx, Store.K_ACT_BLOCKED_AT, System.currentTimeMillis());
    }

    private static void setLastFire(Context ctx, long seq, String desired,
                                    String step, String target, String routine,
                                    long at, long gtAt, String outcome,
                                    long outcomeAt) {
        Store.put(ctx, Store.K_ACT_LF_SEQ, seq);
        Store.put(ctx, Store.K_ACT_LF_DESIRED, desired == null ? "" : desired);
        Store.put(ctx, Store.K_ACT_LF_STEP, step == null ? "" : step);
        Store.put(ctx, Store.K_ACT_LF_TARGET, target == null ? "" : target);
        Store.put(ctx, Store.K_ACT_LF_ROUTINE, routine == null ? "" : routine);
        Store.put(ctx, Store.K_ACT_LF_AT, at);
        Store.put(ctx, Store.K_ACT_LF_GT_AT, gtAt);
        Store.put(ctx, Store.K_ACT_LF_OUTCOME, outcome == null ? "" : outcome);
        Store.put(ctx, Store.K_ACT_LF_OUTCOME_AT, outcomeAt);
    }

    private static void completeFire(Context ctx, String outcome, long now) {
        Store.put(ctx, Store.K_ACT_LF_OUTCOME, outcome);
        Store.put(ctx, Store.K_ACT_LF_OUTCOME_AT, now);
        recordHistory(ctx, now,
                Store.getLong(ctx, Store.K_ACT_LF_SEQ, -1),
                Store.get(ctx, Store.K_ACT_LF_DESIRED, ""),
                outcome,
                Store.get(ctx, Store.K_ACT_LF_STEP, ""),
                Store.get(ctx, Store.K_ACT_LF_TARGET, ""),
                outcome);
    }

    private static void decision(Context ctx, long at, long seq, String desired,
                                 String observed, String verdict, String action,
                                 String step, String target, String routine,
                                 String reason) {
        Store.put(ctx, Store.K_ACT_DEC_AT, at);
        Store.put(ctx, Store.K_ACT_DEC_SEQ, seq);
        Store.put(ctx, Store.K_ACT_DEC_DESIRED, desired == null ? "" : desired);
        Store.put(ctx, Store.K_ACT_DEC_OBSERVED, observed == null ? "" : observed);
        Store.put(ctx, Store.K_ACT_DEC_VERDICT, verdict == null ? "" : verdict);
        Store.put(ctx, Store.K_ACT_DEC_ACTION, action == null ? "" : action);
        Store.put(ctx, Store.K_ACT_DEC_STEP, step == null ? "" : step);
        Store.put(ctx, Store.K_ACT_DEC_TARGET, target == null ? "" : target);
        Store.put(ctx, Store.K_ACT_DEC_ROUTINE, routine == null ? "" : routine);
        // v1.55.0: every decision records the running exclusive
        // switch inventory it was judged against.
        String inventory = SwitchExclusivity.joinKeys(SwitchExclusivity.inventory(
                Store.get(ctx, Store.K_GT_RUNNING, ""),
                RoutineFirer.linkedNames(ctx)));
        String fullReason = (reason == null ? "" : reason)
                + " inventory=" + (inventory.isEmpty() ? "none" : inventory);
        Store.put(ctx, Store.K_ACT_DEC_REASON, fullReason);
    }

    private static void recordHistory(Context ctx, long at, long seq,
                                      String desired, String action, String step,
                                      String target, String outcome) {
        try {
            JSONArray arr;
            String raw = Store.get(ctx, Store.K_ACT_HISTORY, "");
            arr = raw.isEmpty() ? new JSONArray() : new JSONArray(raw);
            JSONObject h = new JSONObject();
            h.put("at", at);
            h.put("seq", seq);
            h.put("desired", desired == null ? "" : desired);
            h.put("action", action == null ? "" : action);
            h.put("step", step == null ? "" : step);
            h.put("target", target == null ? "" : target);
            h.put("outcome", outcome == null ? "" : outcome);
            arr.put(h);
            while (arr.length() > 12) arr.remove(0);
            Store.put(ctx, Store.K_ACT_HISTORY, arr.toString());
        } catch (Exception ignored) {}
    }

    /** Change signature so BridgeService reports actuation promptly. */
    public static String signature(Context ctx) {
        return Store.getLong(ctx, Store.K_ACT_PLAN_SEQ, -2) + "|"
                + Store.getLong(ctx, Store.K_ACT_PLAN_INDEX, 0) + "|"
                + Store.get(ctx, Store.K_ACT_PENDING_STEP, "") + "|"
                + Store.getLong(ctx, Store.K_ACT_LF_AT, 0) + "|"
                + Store.get(ctx, Store.K_ACT_LF_OUTCOME, "") + "|"
                + Store.get(ctx, Store.K_ACT_DEC_ACTION, "") + "|"
                + Store.getLong(ctx, Store.K_ACT_DEC_AT, 0) + "|"
                + SwitchExclusivity.signature(ctx);
    }

    /** Report snapshot — the shape the relay sanitizer whitelists. */
    public static JSONObject snapshot(Context ctx) {
        JSONObject o = new JSONObject();
        try {
            o.put("armed", true);
            JSONObject linked = new JSONObject();
            linked.put("home", RoutineFirer.linkedName(ctx, "home"));
            linked.put("away", RoutineFirer.linkedName(ctx, "away"));
            linked.put("night", RoutineFirer.linkedName(ctx, "sleep"));
            linked.put("morning", RoutineFirer.linkedName(ctx, "morning"));
            o.put("linked", linked);
            JSONObject dec = new JSONObject();
            dec.put("at", Store.getLong(ctx, Store.K_ACT_DEC_AT, 0));
            dec.put("seq", Store.getLong(ctx, Store.K_ACT_DEC_SEQ, -1));
            dec.put("desired", Store.get(ctx, Store.K_ACT_DEC_DESIRED, ""));
            dec.put("observed", Store.get(ctx, Store.K_ACT_DEC_OBSERVED, ""));
            dec.put("verdict", Store.get(ctx, Store.K_ACT_DEC_VERDICT, ""));
            dec.put("armed", true);
            dec.put("action", Store.get(ctx, Store.K_ACT_DEC_ACTION, ""));
            dec.put("step", Store.get(ctx, Store.K_ACT_DEC_STEP, ""));
            dec.put("target", Store.get(ctx, Store.K_ACT_DEC_TARGET, ""));
            dec.put("routine", Store.get(ctx, Store.K_ACT_DEC_ROUTINE, ""));
            dec.put("reason", Store.get(ctx, Store.K_ACT_DEC_REASON, ""));
            o.put("decision", dec);
            o.put("blocked_at", Store.getLong(ctx, Store.K_ACT_BLOCKED_AT, 0));
            o.put("blocked_seq", Store.getLong(ctx, Store.K_ACT_BLOCKED_SEQ, -1));
            o.put("recovery_attempts",
                    Store.getLong(ctx, Store.K_ACT_RECOVERY_SEQ, -1)
                            == Store.getLong(ctx, Store.K_ACT_DEC_SEQ, -1)
                            ? Store.getLong(ctx, Store.K_ACT_RECOVERY_COUNT, 0) : 0);
            o.put("recovery_max", RECOVERY_MAX);
            o.put("block_cooldown_ms", BLOCK_COOLDOWN_MS);
            long lfAt = Store.getLong(ctx, Store.K_ACT_LF_AT, 0);
            if (lfAt != 0) {
                JSONObject lf = new JSONObject();
                lf.put("seq", Store.getLong(ctx, Store.K_ACT_LF_SEQ, -1));
                lf.put("desired", Store.get(ctx, Store.K_ACT_LF_DESIRED, ""));
                lf.put("step", Store.get(ctx, Store.K_ACT_LF_STEP, ""));
                lf.put("target", Store.get(ctx, Store.K_ACT_LF_TARGET, ""));
                lf.put("routine", Store.get(ctx, Store.K_ACT_LF_ROUTINE, ""));
                lf.put("at", lfAt);
                lf.put("gt_at", Store.getLong(ctx, Store.K_ACT_LF_GT_AT, 0));
                lf.put("outcome", Store.get(ctx, Store.K_ACT_LF_OUTCOME, ""));
                lf.put("outcome_at", Store.getLong(ctx, Store.K_ACT_LF_OUTCOME_AT, 0));
                o.put("last_fire", lf);
            }
            String raw = Store.get(ctx, Store.K_ACT_HISTORY, "");
            o.put("history", raw.isEmpty() ? new JSONArray() : new JSONArray(raw));
            // v1.55.0 exclusivity evidence: the live running
            // exclusive switch inventory and the stored plan.
            o.put("running_exclusive", SwitchExclusivity.joinKeys(
                    SwitchExclusivity.inventory(
                            Store.get(ctx, Store.K_GT_RUNNING, ""),
                            RoutineFirer.linkedNames(ctx))));
            o.put("plan_steps", Store.get(ctx, Store.K_ACT_PLAN_STEPS, ""));
            o.put("plan_index", Store.getLong(ctx, Store.K_ACT_PLAN_INDEX, 0));
        } catch (Exception ignored) {}
        return o;
    }

    /** MainActivity status block for the actuation state. */
    public static String uiState(Context ctx) {
        String action = Store.get(ctx, Store.K_ACT_DEC_ACTION, "");
        if (action.isEmpty()) return "Actuation: live (no cycle has run yet)\n";
        StringBuilder sb = new StringBuilder();
        sb.append("Actuation: live — last decision ").append(action);
        String step = Store.get(ctx, Store.K_ACT_DEC_STEP, "");
        if (!step.isEmpty()) sb.append(" (step ").append(step).append(')');
        sb.append('\n');
        String reason = Store.get(ctx, Store.K_ACT_DEC_REASON, "");
        if (!reason.isEmpty()) sb.append("  ").append(reason).append('\n');
        long lfAt = Store.getLong(ctx, Store.K_ACT_LF_AT, 0);
        if (lfAt != 0) {
            sb.append("Last fire: ").append(Store.get(ctx, Store.K_ACT_LF_STEP, ""))
                    .append(" -> ").append(Store.get(ctx, Store.K_ACT_LF_ROUTINE, ""))
                    .append(" outcome=").append(Store.get(ctx, Store.K_ACT_LF_OUTCOME, ""))
                    .append('\n');
        }
        return sb.toString();
    }
}
