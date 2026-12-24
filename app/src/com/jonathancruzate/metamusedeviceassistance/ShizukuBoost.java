package com.jonathancruzate.metamusedeviceassistance;

import android.content.ComponentName;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.os.Parcel;
import android.view.KeyEvent;

import org.json.JSONObject;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import rikka.shizuku.Shizuku;

/**
 * ShizukuBoost — v1.57.0: the OPTIONAL Shizuku boost tier
 * (design: docs/v1.57.0-shizuku-boost-2026-12-22.md).
 *
 * Capability tiers: 0 native (always), 1 loopback ADB shell
 * (paired), 2 Shizuku boost (installed + running + granted to
 * this app). The app works fully at tiers 0/1; tier 2 only makes
 * screen input prefer shell-identity injection over accessibility
 * gestures and unlocks the boosted verbs (app_force_stop). When
 * Shizuku is absent there is no prompt and no nag — a quiet
 * "Boost: off" line in the UI and boost_on=false in the report.
 *
 * Guardrails: narrow UserService verbs only (BoostUserService),
 * no generic shell passthrough ever, the app never grants itself
 * Shizuku access (Jonathan grants it in Shizuku; the UI button
 * only REQUESTS), and every boosted result names its lane.
 *
 * Mutual healing: Shizuku dies on reboot; when it is installed
 * but not running and the loopback shell lane is ready, tick()
 * restarts it over loopback by executing Shizuku's own native
 * starter (libshizuku.so in its native library dir) — bounded
 * (one attempt per 30 min, logged, reported). v1.57.1: the
 * v1.57.0 heal ran a start.sh under Shizuku's external data dir;
 * Shizuku 13.6.0 writes no such script (verified on the Fold8
 * 2026-12-22: external data dir empty, heal result
 * start_script_ran_not_running). libshizuku.so is the proven
 * starter: it kills any old server, sets CLASSPATH to the
 * manager APK, and execs app_process --nice-name=shizuku_server
 * rikka.shizuku.server.ShizukuService (strings-verified in the
 * installed APK and live-proven by a coordinated restart the
 * same day, new server pid as shell, grants intact).
 */
public final class ShizukuBoost {
    private ShizukuBoost() {}

    public static final String SHIZUKU_PKG = "moe.shizuku.privileged.api";
    private static final long HEAL_MIN_INTERVAL_MS = 30 * 60_000L;

    /** Absolute path of Shizuku's native starter, or null. */
    private static String starterPath(Context ctx) {
        try {
            String dir = ctx.getPackageManager()
                    .getApplicationInfo(SHIZUKU_PKG, 0).nativeLibraryDir;
            if (dir == null || dir.isEmpty()) return null;
            return dir + "/libshizuku.so";
        } catch (Exception e) {
            return null;
        }
    }

    // ---- detection ----------------------------------------------------

    public static final class State {
        public boolean installed;
        public boolean running;
        public boolean granted;
        public String shizukuVersion = "";
        public int serverVersion = -1;
        public int uid = -1;
        public boolean boostOn() { return installed && running && granted; }
    }

    /** Live detection; never throws, never prompts. */
    public static State state(Context ctx) {
        State s = new State();
        try {
            s.shizukuVersion = ctx.getPackageManager()
                    .getPackageInfo(SHIZUKU_PKG, 0).versionName;
            s.installed = true;
        } catch (PackageManager.NameNotFoundException e) {
            return s;
        } catch (Exception ignored) {
            return s;
        }
        try {
            s.running = Shizuku.pingBinder();
        } catch (Exception ignored) {
            s.running = false;
        }
        if (s.running) {
            try { s.granted = Shizuku.checkSelfPermission()
                    == PackageManager.PERMISSION_GRANTED; }
            catch (Exception ignored) {}
            try { s.serverVersion = Shizuku.getVersion(); }
            catch (Exception ignored) {}
            try { s.uid = Shizuku.getUid(); }
            catch (Exception ignored) {}
        }
        return s;
    }

    public static boolean boostOn(Context ctx) {
        return state(ctx).boostOn();
    }

    /** Report object (top-level "shizuku" + shell_bridge.shizuku). */
    public static JSONObject snapshot(Context ctx) {
        JSONObject o = new JSONObject();
        try {
            State s = state(ctx);
            o.put("installed", s.installed);
            o.put("running", s.running);
            o.put("granted", s.granted);
            o.put("boost_on", s.boostOn());
            o.put("tier", s.boostOn() ? 2 : 1);
            if (!s.shizukuVersion.isEmpty()) {
                o.put("shizuku_version", s.shizukuVersion);
            }
            o.put("server_version", s.serverVersion);
            o.put("uid", s.uid);
            long healAt = Store.getLong(ctx, Store.K_SHIZUKU_HEAL_AT, 0);
            if (healAt > 0) {
                o.put("heal_last_at", healAt);
                o.put("heal_last_result",
                        Store.get(ctx, Store.K_SHIZUKU_HEAL_RESULT, ""));
                o.put("heal_attempts",
                        Store.getLong(ctx, Store.K_SHIZUKU_HEAL_ATTEMPTS, 0));
            }
            // v1.57.2: binder-pending and self-restart telemetry.
            o.put("was_granted",
                    Store.getBool(ctx, Store.K_SHIZUKU_WAS_GRANTED, false));
            long pendingSince = Store.getLong(ctx, Store.K_SHIZUKU_BINDER_PENDING_SINCE, 0L);
            if (pendingSince > 0L) o.put("binder_pending_since", pendingSince);
            long pendingTicks = Store.getLong(ctx, Store.K_SHIZUKU_BINDER_PENDING_TICKS, 0L);
            if (pendingTicks > 0L) o.put("binder_pending_ticks", pendingTicks);
            long serverPid = Store.getLong(ctx, Store.K_SHIZUKU_SERVER_PID, 0L);
            if (serverPid > 0L) o.put("server_pid", serverPid);
            long selfRestartAt = Store.getLong(ctx, Store.K_SHIZUKU_SELF_RESTART_AT, 0L);
            if (selfRestartAt > 0L) o.put("self_restart_at", selfRestartAt);
            long selfRestartCount = Store.getLong(ctx, Store.K_SHIZUKU_SELF_RESTART_COUNT, 0L);
            if (selfRestartCount > 0L) o.put("self_restart_count", selfRestartCount);
            String lastLane = Store.get(ctx, Store.K_SHIZUKU_LAST_LANE, "");
            if (!lastLane.isEmpty()) {
                o.put("last_lane", lastLane);
                o.put("last_verb", Store.get(ctx, Store.K_SHIZUKU_LAST_VERB, ""));
                o.put("last_at", Store.getLong(ctx, Store.K_SHIZUKU_LAST_AT, 0));
            }
        } catch (Exception ignored) {}
        return o;
    }

    public static String statusText(Context ctx) {
        State s = state(ctx);
        long pendingTicks = Store.getLong(ctx, Store.K_SHIZUKU_BINDER_PENDING_TICKS, 0L);
        long selfRestarts = Store.getLong(ctx, Store.K_SHIZUKU_SELF_RESTART_COUNT, 0L);
        return "shizuku installed=" + s.installed
                + " running=" + s.running
                + " granted=" + s.granted
                + " boost_on=" + s.boostOn()
                + " tier=" + (s.boostOn() ? 2 : 1)
                + (s.shizukuVersion.isEmpty() ? ""
                        : " shizuku_version=" + s.shizukuVersion)
                + " server_version=" + s.serverVersion
                + " uid=" + s.uid
                + (pendingTicks > 0L
                        ? " binder_pending_ticks=" + pendingTicks : "")
                + (selfRestarts > 0L
                        ? " self_restarts=" + selfRestarts : "");
    }

    /** UI text for MainActivity's Boost section. Quiet when absent. */
    public static String uiState(Context ctx) {
        State s = state(ctx);
        StringBuilder sb = new StringBuilder();
        if (!s.installed) {
            sb.append("Boost: off (Shizuku not installed — optional, "
                    + "everything works without it)\n");
            return sb.toString();
        }
        sb.append("Shizuku: installed ").append(s.shizukuVersion).append('\n');
        sb.append("Server: ").append(s.running ? "RUNNING" : "not running")
          .append('\n');
        sb.append("Access for this app: ")
          .append(s.granted ? "GRANTED" : "not granted").append('\n');
        sb.append("Boost: ").append(s.boostOn() ? "ON (tier 2)" : "off")
          .append('\n');
        if (s.running) {
            sb.append("Server version: ").append(s.serverVersion)
              .append(" · uid: ").append(s.uid).append('\n');
        }
        long healAt = Store.getLong(ctx, Store.K_SHIZUKU_HEAL_AT, 0);
        if (healAt > 0) {
            sb.append("Last auto-restart attempt: ")
              .append(Store.get(ctx, Store.K_SHIZUKU_HEAL_RESULT, ""))
              .append('\n');
        }
        return sb.toString();
    }

    /**
     * One-tap grant REQUEST (the UI button). This only asks;
     * Jonathan approves in Shizuku. The app never grants itself.
     * Returns a typed reason when a request cannot be made.
     */
    public static String requestPermission(Context ctx) {
        State s = state(ctx);
        if (!s.installed) return "shizuku_not_installed";
        if (!s.running) return "shizuku_not_running";
        if (s.granted) return "already_granted";
        try {
            Shizuku.requestPermission(5701);
            BridgeLog.log(ctx, "SHIZUKU", "permission requested from UI");
            return null;
        } catch (Exception e) {
            return "request_failed:" + e.getClass().getSimpleName();
        }
    }

    // ---- UserService binding -------------------------------------------

    private static volatile IBinder serviceBinder;
    private static volatile boolean binding;
    private static CountDownLatch bindLatch;

    private static final ServiceConnection CONNECTION = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            serviceBinder = service;
            binding = false;
            CountDownLatch l = bindLatch;
            if (l != null) l.countDown();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            serviceBinder = null;
            binding = false;
        }
    };

    private static Shizuku.UserServiceArgs args(Context ctx) {
        return new Shizuku.UserServiceArgs(new ComponentName(
                ctx.getPackageName(), BoostUserService.class.getName()))
                .daemon(false)
                .tag("da-boost")
                .version(1)
                .processNameSuffix("boost");
    }

    /** Bound UserService binder, binding on first use. Null when the
     *  boost is off or binding fails/times out (5 s). */
    private static IBinder service(Context ctx) {
        IBinder b = serviceBinder;
        if (b != null && b.isBinderAlive()) return b;
        serviceBinder = null;
        if (!boostOn(ctx)) return null;
        synchronized (ShizukuBoost.class) {
            b = serviceBinder;
            if (b != null && b.isBinderAlive()) return b;
            if (!binding) {
                binding = true;
                bindLatch = new CountDownLatch(1);
                try {
                    Shizuku.bindUserService(args(ctx), CONNECTION);
                } catch (Exception e) {
                    binding = false;
                    BridgeLog.log(ctx, "SHIZUKU", "bind failed: "
                            + e.getClass().getSimpleName() + " " + e.getMessage());
                    return null;
                }
            }
        }
        try {
            CountDownLatch l = bindLatch;
            if (l != null) l.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        b = serviceBinder;
        return (b != null && b.isBinderAlive()) ? b : null;
    }

    /** One narrow verb over the UserService binder. Returns the
     *  service detail string; ok[0] carries success. Null return =
     *  boost unavailable (caller falls back / refuses typed). */
    private static String call(Context ctx, int tx, int[] ints, String str,
                               boolean[] ok) {
        IBinder b = service(ctx);
        if (b == null) return null;
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(BoostUserService.DESCRIPTOR);
            if (ints != null) for (int v : ints) data.writeInt(v);
            if (str != null) data.writeString(str);
            if (!b.transact(tx, data, reply, 0)) return null;
            reply.readException();
            ok[0] = reply.readInt() == 1;
            return reply.readString();
        } catch (Exception e) {
            serviceBinder = null;
            ok[0] = false;
            return "boost_call_failed:" + e.getClass().getSimpleName();
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    private static void recordLane(Context ctx, String verb, String lane) {
        Store.put(ctx, Store.K_SHIZUKU_LAST_LANE, lane);
        Store.put(ctx, Store.K_SHIZUKU_LAST_VERB, verb);
        Store.put(ctx, Store.K_SHIZUKU_LAST_AT, System.currentTimeMillis());
    }

    // ---- boosted screen input (prefer tier 2, fall back tier 0) -------

    /** Tap in PIXELS via Shizuku injection. Null on success; a
     *  reason string when the boost cannot run it (caller falls
     *  back to accessibility). */
    public static String tapPx(Context ctx, int x, int y) {
        boolean[] ok = {false};
        String detail = call(ctx, BoostUserService.TX_TAP,
                new int[]{x, y}, null, ok);
        if (detail == null) return "shizuku_unavailable";
        if (ok[0]) {
            recordLane(ctx, "screen_tap", "shizuku");
            return null;
        }
        return detail;
    }

    public static String swipePx(Context ctx, int x1, int y1,
                                 int x2, int y2, int ms) {
        boolean[] ok = {false};
        String detail = call(ctx, BoostUserService.TX_SWIPE,
                new int[]{x1, y1, x2, y2, ms}, null, ok);
        if (detail == null) return "shizuku_unavailable";
        if (ok[0]) {
            recordLane(ctx, "screen_swipe", "shizuku");
            return null;
        }
        return detail;
    }

    /** Boosted key for the names that map to real keycodes; other
     *  names (notifications/quick_settings/lock) stay accessibility. */
    public static String key(Context ctx, String name) {
        int code;
        switch (name) {
            case "back": code = KeyEvent.KEYCODE_BACK; break;
            case "home": code = KeyEvent.KEYCODE_HOME; break;
            case "recents": code = KeyEvent.KEYCODE_APP_SWITCH; break;
            default: return "shizuku_key_unsupported";
        }
        boolean[] ok = {false};
        String detail = call(ctx, BoostUserService.TX_KEY,
                new int[]{code}, null, ok);
        if (detail == null) return "shizuku_unavailable";
        if (ok[0]) {
            recordLane(ctx, "screen_key", "shizuku");
            return null;
        }
        return detail;
    }

    // ---- boosted templates ----------------------------------------------

    /** Gate-side allowlist mirror (executor + UserService re-check). */
    public static boolean forceStopAllowed(String pkg) {
        for (String p : BoostUserService.FORCE_STOP_ALLOWLIST) {
            if (p.equals(pkg)) return true;
        }
        return false;
    }

    /** shizuku_status / app_force_stop execution (ShellBridge). */
    public static LoopbackAdb.Result executeTemplate(Context ctx, String op,
                                                     String arg) {
        long t0 = System.currentTimeMillis();
        if ("shizuku_status".equals(op)) {
            return new LoopbackAdb.Result(true, statusText(ctx),
                    System.currentTimeMillis() - t0, null);
        }
        if ("app_force_stop".equals(op)) {
            State s = state(ctx);
            if (!s.boostOn()) {
                return new LoopbackAdb.Result(false, "",
                        System.currentTimeMillis() - t0,
                        "shizuku_unavailable: boost is off (installed="
                                + s.installed + " running=" + s.running
                                + " granted=" + s.granted + ")");
            }
            if (!forceStopAllowed(arg)) {
                return new LoopbackAdb.Result(false, "",
                        System.currentTimeMillis() - t0,
                        "package_not_allowlisted: " + arg);
            }
            boolean[] ok = {false};
            String detail = call(ctx, BoostUserService.TX_FORCE_STOP,
                    null, arg, ok);
            if (detail == null) {
                return new LoopbackAdb.Result(false, "",
                        System.currentTimeMillis() - t0,
                        "shizuku_unavailable: user service bind failed");
            }
            if (ok[0]) recordLane(ctx, "app_force_stop", "shizuku");
            return new LoopbackAdb.Result(ok[0],
                    ok[0] ? detail + " lane=shizuku" : "",
                    System.currentTimeMillis() - t0,
                    ok[0] ? null : detail);
        }
        return new LoopbackAdb.Result(false, "",
                System.currentTimeMillis() - t0, "unknown shizuku op");
    }

    // ---- mutual healing ---------------------------------------------------

    /**
     * Bridge-cycle tick: Shizuku installed but not running + the
     * loopback shell lane ready -> restart Shizuku by executing
     * its native starter (libshizuku.so) over loopback. Bounded:
     * one attempt per 30 min. Never grants permission; a
     * restarted server still needs the grant Jonathan already
     * gave (grants persist in Shizuku's server config,
     * /data/user_de/0/com.android.shell/shizuku.json).
     */
    // v1.57.2: mutual-healing binder-pending self-restart bounds.
    // Shizuku delivers its binder only when a client process starts; if the
    // server restarts under an already-running DA process, pingBinder stays
    // false until DA restarts. Self-restart is bounded to at most once per
    // server PID episode, after >=3 pending ticks (~3 min), with a 6h
    // cooldown, only for a previously granted app while idle.
    private static final long BINDER_PENDING_MIN_TICKS = 3L;
    private static final long SELF_RESTART_COOLDOWN_MS = 6L * 60L * 60L * 1000L;
    private static final int SELF_RESTART_ALARM_REQ = 5702;
    private static final long SELF_RESTART_ALARM_DELAY_MS = 5000L;

    private static long parseFirstPid(String out) {
        if (out == null) return 0L;
        String trimmed = out.trim();
        if (trimmed.isEmpty()) return 0L;
        String first = trimmed.split("\\s+")[0];
        try {
            long pid = Long.parseLong(first);
            return pid > 0L ? pid : 0L;
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private static void clearBinderPending(Context ctx) {
        if (Store.getLong(ctx, Store.K_SHIZUKU_BINDER_PENDING_SINCE, 0L) != 0L
                || Store.getLong(ctx, Store.K_SHIZUKU_BINDER_PENDING_TICKS, 0L) != 0L
                || Store.getLong(ctx, Store.K_SHIZUKU_SERVER_PID, 0L) != 0L) {
            Store.prefs(ctx).edit()
                    .putLong(Store.K_SHIZUKU_BINDER_PENDING_SINCE, 0L)
                    .putLong(Store.K_SHIZUKU_BINDER_PENDING_TICKS, 0L)
                    .putLong(Store.K_SHIZUKU_SERVER_PID, 0L)
                    .apply();
        }
    }

    // v1.57.2: commit recovery markers synchronously before killing this
    // process so the new process re-receives the Shizuku binder, reports
    // promptly, and does not loop on the same server PID.
    private static void selfRestartForBinder(Context ctx, long pid, long ticks, long now) {
        long count = Store.getLong(ctx, Store.K_SHIZUKU_SELF_RESTART_COUNT, 0L) + 1L;
        Store.prefs(ctx).edit()
                .putString(Store.K_SHIZUKU_HEAL_RESULT, "binder_pending_self_restart")
                .putLong(Store.K_SHIZUKU_HEAL_AT, now)
                .putLong(Store.K_SHIZUKU_SELF_RESTART_AT, now)
                .putLong(Store.K_SHIZUKU_SELF_RESTART_COUNT, count)
                .putLong(Store.K_SHIZUKU_SELF_RESTART_PID, pid)
                .putLong(Store.K_SHIZUKU_SELF_RESTART_NEXT_AT,
                        now + SELF_RESTART_COOLDOWN_MS)
                .putBoolean(Store.K_UPDATE_REPORT_DUE, true)
                .putLong(Store.K_SHIZUKU_BINDER_PENDING_SINCE, 0L)
                .putLong(Store.K_SHIZUKU_BINDER_PENDING_TICKS, 0L)
                .putLong(Store.K_SHIZUKU_SERVER_PID, 0L)
                .commit();
        BridgeLog.log(ctx, "SHIZUKU",
                "self-restart for binder delivery: pid=" + pid
                        + " ticks=" + ticks + " count=" + count);
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am != null) {
                Intent i = new Intent(ctx, BridgeService.class);
                PendingIntent pi = PendingIntent.getForegroundService(
                        ctx, SELF_RESTART_ALARM_REQ, i,
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                        now + SELF_RESTART_ALARM_DELAY_MS, pi);
            }
        } catch (Exception e) {
            BridgeLog.log(ctx, "SHIZUKU", "self-restart alarm schedule failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
        }
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    public static void tick(Context ctx) {
        try {
            State s = state(ctx);
            if (!s.installed) return;
            if (s.running) {
                if (s.granted && !Store.getBool(ctx, Store.K_SHIZUKU_WAS_GRANTED, false)) {
                    Store.prefs(ctx).edit()
                            .putBoolean(Store.K_SHIZUKU_WAS_GRANTED, true)
                            .putLong(Store.K_SHIZUKU_GRANTED_AT, System.currentTimeMillis())
                            .apply();
                }
                clearBinderPending(ctx);
                if (Store.getLong(ctx, Store.K_SHIZUKU_HEAL_ATTEMPTS, 0) > 0) {
                    Store.put(ctx, Store.K_SHIZUKU_HEAL_ATTEMPTS, 0L);
                }
                return;
            }
            if (!Store.getBool(ctx, Store.K_SHELL_PAIRED, false)
                    || !Store.getBool(ctx, Store.K_SHELL_ON, false)) return;
            if (!LoopbackAdb.adbReady(ctx)) return;
            long now = System.currentTimeMillis();
            // v1.57.2: check pidof every tick (before the 30-min heal gate)
            // so binder-pending episodes accrue at the 60 s cadence.
            LoopbackAdb.Result pidRes = LoopbackAdb.execute(ctx,
                    new String[]{"pidof", "shizuku_server"});
            long pid = (pidRes.ok && pidRes.stdoutTail != null)
                    ? parseFirstPid(pidRes.stdoutTail) : 0L;
            if (pid > 0L) {
                long storedPid = Store.getLong(ctx, Store.K_SHIZUKU_SERVER_PID, 0L);
                long since;
                long ticks;
                if (pid != storedPid) {
                    since = now;
                    ticks = 1L;
                } else {
                    since = Store.getLong(ctx, Store.K_SHIZUKU_BINDER_PENDING_SINCE, now);
                    if (since <= 0L) since = now;
                    ticks = Store.getLong(ctx, Store.K_SHIZUKU_BINDER_PENDING_TICKS, 0L) + 1L;
                }
                boolean wasGranted = Store.getBool(ctx, Store.K_SHIZUKU_WAS_GRANTED, false);
                SharedPreferences.Editor ed = Store.prefs(ctx).edit()
                        .putLong(Store.K_SHIZUKU_SERVER_PID, pid)
                        .putLong(Store.K_SHIZUKU_BINDER_PENDING_SINCE, since)
                        .putLong(Store.K_SHIZUKU_BINDER_PENDING_TICKS, ticks);
                // Seed prior-grant evidence from any completed boosted verb.
                if (!wasGranted && !Store.get(ctx, Store.K_SHIZUKU_LAST_LANE, "").isEmpty()) {
                    wasGranted = true;
                    ed.putBoolean(Store.K_SHIZUKU_WAS_GRANTED, true);
                }
                ed.apply();
                boolean eligible = wasGranted
                        && ticks >= BINDER_PENDING_MIN_TICKS
                        && pid != Store.getLong(ctx, Store.K_SHIZUKU_SELF_RESTART_PID, 0L)
                        && now >= Store.getLong(ctx, Store.K_SHIZUKU_SELF_RESTART_NEXT_AT, 0L)
                        && Store.getBool(ctx, Store.K_SERVICE_ON, false)
                        && !VoiceState.isActive(ctx)
                        && !VoiceState.pendingVoiceLaunch
                        && !VoiceState.unlockInFlight
                        && !VoiceState.combinedCallPending
                        && !VoiceState.holdBridgeForSessionLive
                        && !VoiceState.awaitingVoiceTap
                        && !ScreenState.streaming
                        && !ShellBridge.isExecuting();
                if (eligible) {
                    selfRestartForBinder(ctx, pid, ticks, now);
                    return;
                }
                String prevResult = Store.get(ctx, Store.K_SHIZUKU_HEAL_RESULT, "");
                if (!"server_running_binder_pending".equals(prevResult)) {
                    Store.prefs(ctx).edit()
                            .putLong(Store.K_SHIZUKU_HEAL_AT, now)
                            .putString(Store.K_SHIZUKU_HEAL_RESULT,
                                    "server_running_binder_pending")
                            .apply();
                    BridgeLog.log(ctx, "SHIZUKU",
                            "server process present (pid " + pid
                                    + ", ticks " + ticks
                                    + ") but binder not delivered to this "
                                    + "process; standing down");
                }
                return;
            }
            clearBinderPending(ctx);
            long nextAt = Store.getLong(ctx, Store.K_SHIZUKU_HEAL_NEXT_AT, 0);
            if (now < nextAt) return;
            Store.put(ctx, Store.K_SHIZUKU_HEAL_NEXT_AT,
                    now + HEAL_MIN_INTERVAL_MS);
            long attempts = Store.getLong(ctx, Store.K_SHIZUKU_HEAL_ATTEMPTS, 0) + 1;
            Store.put(ctx, Store.K_SHIZUKU_HEAL_ATTEMPTS, attempts);
            Store.put(ctx, Store.K_SHIZUKU_HEAL_AT, now);
            String starter = starterPath(ctx);
            if (starter == null) {
                Store.put(ctx, Store.K_SHIZUKU_HEAL_RESULT,
                        "starter_path_unavailable");
                BridgeLog.log(ctx, "SHIZUKU",
                        "restart attempt " + attempts
                                + " -> starter_path_unavailable");
                return;
            }
            BridgeLog.log(ctx, "SHIZUKU", "installed but not running; "
                    + "restart attempt " + attempts
                    + " via loopback libshizuku.so starter");
            LoopbackAdb.Result r = LoopbackAdb.execute(ctx,
                    new String[]{starter});
            boolean running = false;
            try { running = Shizuku.pingBinder(); } catch (Exception ignored) {}
            String result = running ? "restarted"
                    : (r.ok ? "starter_ran_binder_pending"
                            : "starter_failed:" + r.error);
            Store.put(ctx, Store.K_SHIZUKU_HEAL_RESULT, result);
            BridgeLog.log(ctx, "SHIZUKU", "restart attempt " + attempts
                    + " -> " + result);
        } catch (Exception e) {
            BridgeLog.log(ctx, "SHIZUKU", "heal tick error: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }
}
