package com.jonathancruzate.metamusedeviceassistance;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.net.wifi.WifiManager;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * ADB bridge, v1.1: endpoint discovery + self-heal.
 *
 * Why: the VM-side adb channel kept dying for structural reasons, all
 * phone-side — the wireless-debugging pairing lapsed when the setting
 * toggled, the adbd port CHANGED (41531 -> 40983) so every stored-port
 * consumer dialed a dead endpoint, and each recovery needed manual
 * phone-side steps. An app that lives on the phone owns all three:
 *
 *  - DISCOVERY: wireless debugging advertises _adb-tls-connect._tcp (and
 *    _adb-tls-pairing._tcp while a pairing window is open) over mDNS.
 *    This class discovers those services continuously via NsdManager,
 *    resolves them to host:port, flags the one whose host is this
 *    phone's own Wi-Fi address, and stores/reports the fresh endpoint.
 *    An endpoint CHANGE is logged as a first-class event.
 *  - SELF-HEAL: if the app holds WRITE_SECURE_SETTINGS — grantable once,
 *    while ADB is up, via
 *      adb shell pm grant com.jonathancruzate.metamusedeviceassistance \
 *          android.permission.WRITE_SECURE_SETTINGS
 *    — it re-enables wireless debugging (Settings.Global
 *    adb_wifi_enabled) whenever it finds it off, so a reboot or toggle
 *    no longer strands the channel until a human notices. Every heal is
 *    logged and reported; the heal switch in the UI can disarm it.
 *
 * The pairing itself is NOT touched here (that is the v1.2 local-shell
 * phase). Since v1.53 this class opens exactly one kind of ADB
 * connection: the bounded, unauthenticated CNXN probe handshake
 * against the phone's own Wi-Fi endpoint (closed before TLS/auth, so
 * no pairing state is touched); the shell session itself remains
 * LoopbackAdb's.
 */
public final class AdbBridge {
    private static final String TYPE_CONNECT = "_adb-tls-connect._tcp";
    private static final String TYPE_PAIRING = "_adb-tls-pairing._tcp";
    private static final String KEY_WIFI_DEBUG = "adb_wifi_enabled";

    private static NsdManager nsd;
    private static WifiManager.MulticastLock multicastLock;
    private static boolean discovering = false;
    // v1.27: Wi-Fi transition watching (NetworkCallback below).
    private static boolean netCallbackRegistered = false;
    private static final java.util.concurrent.ExecutorService NET_EXEC =
            java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "adb-net-watch");
                t.setDaemon(true);
                return t;
            });
    private static final List<NsdServiceInfo> resolveQueue = new ArrayList<>();
    private static boolean resolving = false;
    private static final Map<String, JSONObject> endpoints = new HashMap<>();

    private AdbBridge() {}

    // ---------------------------------------------------------- state reads

    public static boolean wirelessDebuggingOn(Context ctx) {
        try {
            return Settings.Global.getInt(ctx.getContentResolver(), KEY_WIFI_DEBUG, 0) == 1;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean secureSettingsGranted(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean selfHealArmed(Context ctx) {
        return Store.getBool(ctx, Store.K_ADB_HEAL_ON, true);
    }

    public static String wifiIp(Context ctx) {
        // Prefer a wlan interface address; fall back to WifiManager.
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                String name = ni.getName().toLowerCase();
                boolean nameOk = name.startsWith("wlan") || name.startsWith("wifi")
                        || (DeviceProfile.isTv(ctx) && name.startsWith("eth"));
                if (!nameOk) continue;
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {}
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            if (wm != null && wm.getConnectionInfo() != null) {
                int ip = wm.getConnectionInfo().getIpAddress();
                if (ip != 0) {
                    return (ip & 0xff) + "." + ((ip >> 8) & 0xff) + "."
                            + ((ip >> 16) & 0xff) + "." + ((ip >> 24) & 0xff);
                }
            }
        } catch (Exception ignored) {}
        return "";
    }

    // ------------------------------------------------------------- self-heal

    // ------------------------------------------------- stale-endpoint cycle
    // v1.52.0 (Jonathan's order, 2026-12-12): the OFF heal never
    // fired for the 2026-12-12 outage class — wireless debugging ON,
    // grant held, self-heal armed, yet the advertised endpoint
    // 192.168.1.192:40629 was ~5 h stale and every external ADB attempt
    // hit a dead listener (VM tailnet-forward proxy closed CONNECT;
    // device "offline"). The phone cannot see the VM-side failure, so
    // the trigger is built ONLY from on-device observables.
    //
    // v1.53.0 (Jonathan's report, 2026-12-13 12:23 PM ET: "Device
    // assistance app failed to turn off and then back on wireless
    // debugging to refresh adb"; adb.cycle.total was still 0 — the
    // cycle had NEVER fired). Three v1.52 flaws, all fixed here:
    //   (1) cycleGate returned "loopback_alive" whenever LoopbackAdb
    //       was connected. Since v1.43 the loopback session rides
    //       127.0.0.1 on the adbd port and is connected in the NORMAL
    //       state, so the stale-endpoint cycle was blocked exactly
    //       when it was needed. A live loopback socket proves adbd
    //       answers on loopback; it proves nothing about the Wi-Fi
    //       interface listener or its mDNS advertisement. Loopback
    //       state no longer gates any cycle.
    //   (2) A PAIRING advertisement refreshed endpoint_at, so an open
    //       pairing window masked a stale CONNECT endpoint forever.
    //       endpoint_at now moves only on connect resolves.
    //   (3) Nothing actively tested the Wi-Fi endpoint, and no
    //       explicit command could request a cycle, so a fresh
    //       endpoint_at + live loopback + dead external listener was
    //       unrecoverable without a manual toggle. v1.53 adds both:
    //       an active probe (below) and the adb_cycle native command.
    //
    // Triggers (any one fires the same off/on cycle):
    //   A. STALE ADVERTISEMENT: endpoint_at > CYCLE_STALE_MS old (or
    //      never), continuously for CYCLE_CONFIRM_MS, endpoint host ==
    //      current Wi-Fi IP, and no fresh successful probe of that
    //      endpoint (a probe-ok endpoint is a live listener; cycling
    //      it for an mDNS-only fault would disrupt a working lane).
    //   B. PROBE FAILURE: the active probe (below) fails
    //      PROBE_CONFIRM_FAILS times spanning >= PROBE_CONFIRM_MS
    //      against the current Wi-Fi endpoint — even when
    //      endpoint_at is fresh and loopback is alive.
    //   C. EXPLICIT adb_cycle command (executeExplicitCycle): the
    //      external observer (Muse, after verifying external ADB dead
    //      from the VM/PC) requests the cycle directly. Bypasses
    //      endpoint-fresh / loopback / shell-quiet / Wi-Fi checks;
    //      still respects grant, armed, update-installing, an
    //      in-progress cycle, the episode cap, and a 10 min
    //      min-interval.
    //
    // Shared protections for the automatic triggers (A/B): fail
    // closed when disarmed or the WRITE_SECURE_SETTINGS grant is
    // missing (no setting is ever written); Wi-Fi only (endpoint host
    // must equal the current Wi-Fi IP); never while a self_update is
    // installing; never within CYCLE_SHELL_QUIET_MS of a shell-bridge
    // command; at most CYCLE_MAX_ATTEMPTS automatic cycles per
    // CYCLE_EPISODE_MS window, with 30/60/120 min backoff between
    // attempts and a 10 min floor after ANY cycle. The attempt
    // window resets early only on proof of health: a successful
    // probe, or (for a stale/explicit-triggered cycle) a fresh
    // advertisement inside the verify window. A probe-triggered
    // cycle keeps its attempts until a probe actually succeeds, so a
    // listener that stays dead across re-advertisements cannot loop
    // the toggle forever.
    //
    // The cycle itself is two phases: write adb_wifi_enabled=0
    // (bookkeeping first), hold OFF for CYCLE_OFF_HOLD_MS, re-enable
    // (a scheduled completion thread does this promptly; the bridge
    // tick's OFF branch is the backstop if the process dies between
    // the writes, and completion runs even if self-heal was disarmed
    // mid-cycle — stranding wireless debugging OFF is never the safe
    // failure), then a CYCLE_VERIFY_MS window in which a fresh
    // endpoint_at is the only success proof.
    public static final long CYCLE_STALE_MS = 15 * 60_000L;
    public static final long CYCLE_CONFIRM_MS = 3 * 60_000L;
    public static final long CYCLE_SHELL_QUIET_MS = 5 * 60_000L;
    public static final long CYCLE_OFF_HOLD_MS = 20_000L;
    public static final long CYCLE_VERIFY_MS = 10 * 60_000L;
    public static final int CYCLE_MAX_ATTEMPTS = 3;
    public static final long CYCLE_EPISODE_MS = 6 * 60 * 60_000L;
    public static final long CYCLE_MIN_INTERVAL_MS = 10 * 60_000L;
    // Active probe (v1.53): one bounded handshake per bridge tick at
    // most; failures must repeat across minutes before they can fire
    // a cycle, so a Wi-Fi roam or a single dropped packet never does.
    public static final long PROBE_INTERVAL_MS = 55_000L;
    public static final int PROBE_CONFIRM_FAILS = 3;
    public static final long PROBE_CONFIRM_MS = 3 * 60_000L;
    public static final long PROBE_OK_FRESH_MS = 5 * 60_000L;
    private static final int PROBE_CONNECT_TIMEOUT_MS = 3_000;
    private static final int PROBE_READ_TIMEOUT_MS = 3_000;
    // ADB wire constants (adb protocol: 24-byte little-endian header
    // command/arg0/arg1/data_length/data_check/magic, magic =
    // command ^ 0xffffffff).
    static final int ADB_CMD_CNXN = 0x4e584e43;
    static final int ADB_CMD_AUTH = 0x48545541;
    static final int ADB_CMD_STLS = 0x534c5453;
    private static final Object CYCLE_LOCK = new Object();
    private static final java.util.concurrent.atomic.AtomicBoolean PROBE_IN_FLIGHT =
            new java.util.concurrent.atomic.AtomicBoolean(false);
    private static final ExecutorService PROBE_EXEC =
            Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "adb-endpoint-probe");
                t.setDaemon(true);
                return t;
            });
    private static final ExecutorService CYCLE_EXEC =
            Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "adb-cycle-complete");
                t.setDaemon(true);
                return t;
            });

    /** Backoff before attempt n+1 of an episode: 30 / 60 / 120 min. */
    public static long cycleBackoffMs(int attemptsDone) {
        int shift = Math.max(0, Math.min(attemptsDone - 1, 3));
        return 30 * 60_000L << shift;
    }

    /**
     * Pure stale-advertisement gate (gate-suite tested; no Android
     * calls). Returns "" when a cycle may fire, else the typed skip
     * reason. Fail-closed: disarmed or missing grant never returns
     * "". Loopback state is deliberately NOT an input (v1.53 flaw 1);
     * probeOkFresh is the direct listener proof that supersedes it.
     */
    public static String cycleGate(boolean on, boolean armed, boolean granted,
            boolean endpointOnCurrentWifi, boolean probeOkFresh,
            boolean shellQuiet, boolean updateInstalling,
            long now, long endpointAt, long staleSince,
            int attempts, long nextAt) {
        if (!on) return "not_on";
        if (!armed) return "disarmed";
        if (!granted) return "no_grant";
        if (!endpointOnCurrentWifi) return "endpoint_not_current_wifi";
        if (probeOkFresh) return "probe_ok";
        if (!shellQuiet) return "shell_active";
        if (updateInstalling) return "update_installing";
        if (endpointAt > 0 && now - endpointAt <= CYCLE_STALE_MS) return "endpoint_fresh";
        if (staleSince <= 0 || now - staleSince < CYCLE_CONFIRM_MS) return "unconfirmed_stale";
        if (attempts >= CYCLE_MAX_ATTEMPTS) return "episode_cap";
        if (nextAt > 0 && now < nextAt) return "backoff";
        return "";
    }

    /**
     * Pure probe-failure gate (v1.53). Fires only on repeated,
     * time-spanning failures of the CURRENT endpoint; a single
     * failure, a fast burst, or failures recorded against a previous
     * endpoint (roam/rotation) never fire. Same fail-closed,
     * Wi-Fi-only, shell-quiet, update, cap, and backoff protections
     * as the stale gate. Endpoint freshness and loopback state are
     * deliberately not inputs: this trigger exists for exactly the
     * state where both read healthy while the listener is dead.
     */
    public static String probeCycleGate(boolean on, boolean armed, boolean granted,
            boolean endpointOnCurrentWifi, boolean shellQuiet,
            boolean updateInstalling, long now,
            int probeFails, long probeFirstFailAt, boolean probeEndpointCurrent,
            int attempts, long nextAt) {
        if (!on) return "not_on";
        if (!armed) return "disarmed";
        if (!granted) return "no_grant";
        if (!endpointOnCurrentWifi) return "endpoint_not_current_wifi";
        if (!shellQuiet) return "shell_active";
        if (updateInstalling) return "update_installing";
        if (!probeEndpointCurrent) return "probe_endpoint_changed";
        if (probeFails < PROBE_CONFIRM_FAILS || probeFirstFailAt <= 0
                || now - probeFirstFailAt < PROBE_CONFIRM_MS) {
            return "probe_unconfirmed";
        }
        if (attempts >= CYCLE_MAX_ATTEMPTS) return "episode_cap";
        if (nextAt > 0 && now < nextAt) return "backoff";
        return "";
    }

    /**
     * Pure explicit adb_cycle gate (v1.53). The caller has already
     * verified external ADB dead from off-device, so endpoint
     * freshness, loopback, shell-quiet, and Wi-Fi state do not gate
     * it. Grant, armed, update-installing, an in-progress cycle, the
     * episode cap, and the min-interval since the last cycle of any
     * kind still do.
     */
    public static String explicitCycleGate(boolean on, boolean armed,
            boolean granted, boolean updateInstalling, String stage,
            long now, long lastCycleAt, int attempts) {
        if (!on) return "not_on";
        if (!armed) return "disarmed";
        if (!granted) return "no_grant";
        if (updateInstalling) return "update_installing";
        if (stage != null && !stage.isEmpty()) return "cycle_in_progress";
        if (attempts >= CYCLE_MAX_ATTEMPTS) return "episode_cap";
        if (lastCycleAt > 0 && now - lastCycleAt < CYCLE_MIN_INTERVAL_MS) {
            return "min_interval";
        }
        return "";
    }

    /** Typed classification of a probe response header (pure).
     *  "stls" (wireless-debugging TLS upgrade demand), "auth", and
     *  "cnxn" are the only listener-alive proofs; anything else,
     *  including a bad magic, is a failure detail. */
    public static String probeResponseDetail(int command, int magic) {
        if (magic != (command ^ 0xffffffff)) return "bad_magic";
        if (command == ADB_CMD_STLS) return "stls";
        if (command == ADB_CMD_AUTH) return "auth";
        if (command == ADB_CMD_CNXN) return "cnxn";
        return "unexpected_" + Integer.toHexString(command);
    }

    public static boolean probeDetailOk(String detail) {
        return "stls".equals(detail) || "auth".equals(detail)
                || "cnxn".equals(detail);
    }


    /**
     * Is a self_update actually installing right now? The Store
     * stage mirror stays "installing" after the install kills this
     * process (SelfUpdateRouter.snapshot reconciles it to
     * "installed" at report time only), so reading the raw stage
     * blocked every cycle forever after the first self_update —
     * found live 2026-12-13: v1.53.0 installed via self_update,
     * probe never ran, explicit gate would have refused
     * update_installing. Reconcile the same way snapshot does:
     * installing only while the running build is still the
     * from-code and the package has not been updated since.
     */
    public static boolean updateInstalling(String stage, long code,
            long fromCode, long lastUpdate, long stageAt) {
        if (!"installing".equals(stage)) return false;
        if (fromCode >= 0 && code != fromCode) return false;
        if (stageAt > 0 && lastUpdate > stageAt) return false;
        return true;
    }

    private static boolean updateInstalling(Context ctx) {
        long code = -1;
        long lastUpdate = 0;
        try {
            android.content.pm.PackageInfo pi = ctx.getPackageManager()
                    .getPackageInfo(ctx.getPackageName(), 0);
            code = pi.getLongVersionCode();
            lastUpdate = pi.lastUpdateTime;
        } catch (Exception ignored) {}
        return updateInstalling(Store.get(ctx, Store.K_UPDATE_STAGE, ""),
                code, Store.getLong(ctx, Store.K_UPDATE_FROM, -1),
                lastUpdate, Store.getLong(ctx, Store.K_UPDATE_AT, 0));
    }

    private static void cycleLogThrottled(Context ctx, String msg) {
        long last = Store.getLong(ctx, Store.K_ADB_CYCLE_LAST_LOG, 0);
        long now = System.currentTimeMillis();
        if (now - last > 6 * 60 * 60 * 1000) {
            Store.put(ctx, Store.K_ADB_CYCLE_LAST_LOG, now);
            BridgeLog.log(ctx, "ADB_HEAL", "cycle: " + msg);
        }
    }

    // ------------------------------------------------------ active probe

    /**
     * Schedule one async probe of wifiIp:connectPort if due. The
     * probe is a read-only diagnostic handshake; it runs even when
     * self-heal is disarmed or the grant is missing (the cycle gates
     * fail closed on those, the probe only reports), but never
     * during a cycle's off/verify phases or a self_update install,
     * where a failure would be expected noise. Never blocks the
     * bridge tick: the socket work runs on PROBE_EXEC with bounded
     * connect/read timeouts.
     */
    private static void scheduleProbeIfDue(final Context ctx, String endpoint,
            String wifi, String stage, boolean updateInstalling, long now) {
        if (stage != null && !stage.isEmpty()) return;
        if (updateInstalling) return;
        int port = endpointPortOf(endpoint);
        if (wifi == null || wifi.isEmpty() || port <= 0) return;
        // Probe wifi_ip:connect_port even when the stored endpoint's
        // host is a previous Wi-Fi address: the question is whether
        // adbd answers on THIS network at the advertised port.
        long lastAt = Store.getLong(ctx, Store.K_ADB_PROBE_AT, 0);
        if (lastAt > 0 && now - lastAt < PROBE_INTERVAL_MS) return;
        if (!PROBE_IN_FLIGHT.compareAndSet(false, true)) return;
        final String target = wifi + ":" + port;
        PROBE_EXEC.execute(() -> {
            try {
                runProbe(ctx, wifi, port, target);
            } finally {
                PROBE_IN_FLIGHT.set(false);
            }
        });
    }

    /** One bounded ADB CNXN handshake against the Wi-Fi endpoint.
     *  Sends a feature-less host CNXN and reads the 24-byte response
     *  header: adbd on the wireless-debugging port answers STLS
     *  (TLS upgrade required), a plain adbd answers AUTH or CNXN.
     *  Any of those proves the Wi-Fi-interface listener is alive;
     *  connect refusal, timeout, EOF, or garbage proves it is not
     *  answering as adbd. The socket is closed without completing
     *  TLS/auth, so no pairing state is touched and no prompt can
     *  appear. Persists the typed outcome for the report. */
    private static void runProbe(Context ctx, String host, int port, String target) {
        String detail;
        java.net.Socket socket = new java.net.Socket();
        try {
            socket.connect(new java.net.InetSocketAddress(host, port),
                    PROBE_CONNECT_TIMEOUT_MS);
            socket.setSoTimeout(PROBE_READ_TIMEOUT_MS);
            byte[] payload = "host::\0".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            int check = 0;
            for (byte b : payload) check += b & 0xff;
            java.nio.ByteBuffer out = java.nio.ByteBuffer.allocate(24 + payload.length)
                    .order(java.nio.ByteOrder.LITTLE_ENDIAN);
            out.putInt(ADB_CMD_CNXN);
            out.putInt(0x01000001);   // protocol version
            out.putInt(1024 * 1024);  // max data
            out.putInt(payload.length);
            out.putInt(check);
            out.putInt(ADB_CMD_CNXN ^ 0xffffffff);
            out.put(payload);
            java.io.OutputStream os = socket.getOutputStream();
            os.write(out.array());
            os.flush();
            byte[] header = new byte[24];
            java.io.InputStream is = socket.getInputStream();
            int read = 0;
            while (read < header.length) {
                int n = is.read(header, read, header.length - read);
                if (n < 0) break;
                read += n;
            }
            if (read < header.length) {
                detail = "eof";
            } else {
                java.nio.ByteBuffer in = java.nio.ByteBuffer.wrap(header)
                        .order(java.nio.ByteOrder.LITTLE_ENDIAN);
                int command = in.getInt(0);
                int magic = in.getInt(20);
                detail = probeResponseDetail(command, magic);
            }
        } catch (java.net.ConnectException e) {
            detail = "connect_refused";
        } catch (java.net.SocketTimeoutException e) {
            detail = "timeout";
        } catch (Exception e) {
            detail = "io_" + e.getClass().getSimpleName();
        } finally {
            try { socket.close(); } catch (Exception ignored) {}
        }
        recordProbe(ctx, target, detail);
    }

    private static void recordProbe(Context ctx, String target, String detail) {
        long now = System.currentTimeMillis();
        boolean ok = probeDetailOk(detail);
        boolean sameTarget = target.equals(
                Store.get(ctx, Store.K_ADB_PROBE_ENDPOINT, ""));
        Store.put(ctx, Store.K_ADB_PROBE_AT, now);
        Store.put(ctx, Store.K_ADB_PROBE_OK, ok);
        Store.put(ctx, Store.K_ADB_PROBE_DETAIL, detail);
        Store.put(ctx, Store.K_ADB_PROBE_ENDPOINT, target);
        if (ok) {
            if (Store.getLong(ctx, Store.K_ADB_PROBE_FAILS, 0) > 0) {
                BridgeLog.log(ctx, "ADB_HEAL", "probe: Wi-Fi endpoint " + target
                        + " answering again (" + detail + "); failure run cleared");
            }
            Store.put(ctx, Store.K_ADB_PROBE_FAILS, 0L);
            Store.put(ctx, Store.K_ADB_PROBE_FIRST_FAIL_AT, 0L);
            // Listener proven alive: the automatic-cycle attempt
            // window resets (health proof, see trigger notes above).
            Store.put(ctx, Store.K_ADB_CYCLE_ATTEMPTS, 0L);
            Store.put(ctx, Store.K_ADB_CYCLE_NEXT_AT, 0L);
            Store.put(ctx, Store.K_ADB_CYCLE_EPISODE_START, 0L);
        } else {
            long fails = sameTarget
                    ? Store.getLong(ctx, Store.K_ADB_PROBE_FAILS, 0) + 1 : 1;
            if (!sameTarget || Store.getLong(ctx, Store.K_ADB_PROBE_FIRST_FAIL_AT, 0) == 0) {
                Store.put(ctx, Store.K_ADB_PROBE_FIRST_FAIL_AT, now);
            }
            Store.put(ctx, Store.K_ADB_PROBE_FAILS, fails);
            if (fails == 1 || fails == PROBE_CONFIRM_FAILS) {
                BridgeLog.log(ctx, "ADB_HEAL", "probe: Wi-Fi endpoint " + target
                        + " not answering as adbd (" + detail + ", consecutive"
                        + " failures=" + fails + ")");
            }
        }
    }

    // ------------------------------------------------------------ firing

    /**
     * Fire one off/on cycle. Caller has already passed its gate.
     * Bookkeeping is written BEFORE the setting so a process death
     * mid-cycle still leaves a readable record and the tick OFF
     * branch can complete the re-enable. Automatic cycles consume an
     * attempt + backoff; explicit cycles do not consume attempts but
     * set the 10 min floor for any following automatic cycle.
     * Returns "" on a landed OFF write, else the typed failure.
     */
    private static String fireCycle(Context ctx, String reason, boolean automatic) {
        long now = System.currentTimeMillis();
        String endpoint = Store.get(ctx, Store.K_ADB_ENDPOINT, "");
        int attempt = (int) Store.getLong(ctx, Store.K_ADB_CYCLE_ATTEMPTS, 0);
        if (automatic) {
            attempt += 1;
            if (Store.getLong(ctx, Store.K_ADB_CYCLE_EPISODE_START, 0) == 0) {
                Store.put(ctx, Store.K_ADB_CYCLE_EPISODE_START, now);
            }
            Store.put(ctx, Store.K_ADB_CYCLE_ATTEMPTS, (long) attempt);
            Store.put(ctx, Store.K_ADB_CYCLE_NEXT_AT, now + cycleBackoffMs(attempt));
        } else {
            long floor = now + CYCLE_MIN_INTERVAL_MS;
            if (Store.getLong(ctx, Store.K_ADB_CYCLE_NEXT_AT, 0) < floor) {
                Store.put(ctx, Store.K_ADB_CYCLE_NEXT_AT, floor);
            }
        }
        Store.put(ctx, Store.K_ADB_CYCLE_STAGE, "off_pending");
        Store.put(ctx, Store.K_ADB_CYCLE_AT, now);
        Store.put(ctx, Store.K_ADB_CYCLE_REASON, reason);
        Store.put(ctx, Store.K_ADB_CYCLE_RESULT, "pending");
        Store.put(ctx, Store.K_ADB_CYCLE_TOTAL,
                Store.getLong(ctx, Store.K_ADB_CYCLE_TOTAL, 0) + 1);
        Store.put(ctx, Store.K_ADB_CYCLE_ENDPOINT_BEFORE, endpoint);
        Store.put(ctx, Store.K_ADB_CYCLE_STALE_SINCE, 0L);
        try {
            Settings.Global.putInt(ctx.getContentResolver(), KEY_WIFI_DEBUG, 0);
            boolean nowOn = wirelessDebuggingOn(ctx);
            BridgeLog.log(ctx, "ADB_HEAL", "cycle: wireless debugging ON but endpoint "
                    + "unhealthy (" + reason + ", endpoint=" + endpoint + "); turned OFF "
                    + "to force re-advertisement"
                    + (automatic ? " (attempt " + attempt + "/" + CYCLE_MAX_ATTEMPTS + ")"
                                 : " (explicit)")
                    + ", now=" + nowOn + "; re-enable follows after the off-hold");
            if (nowOn) {
                Store.put(ctx, Store.K_ADB_CYCLE_RESULT, "off_write_failed");
                Store.put(ctx, Store.K_ADB_CYCLE_STAGE, "");
                return "off_write_failed";
            }
        } catch (Exception e) {
            Store.put(ctx, Store.K_ADB_CYCLE_RESULT, "off_write_failed");
            Store.put(ctx, Store.K_ADB_CYCLE_STAGE, "");
            BridgeLog.log(ctx, "ADB_HEAL", "cycle: OFF write failed: "
                    + e.getClass().getSimpleName());
            return "off_write_failed";
        }
        // Prompt completion: re-enable as soon as the off-hold passes
        // instead of waiting for the next 60 s bridge tick. The tick
        // OFF branch remains the backstop (process death, executor
        // loss); both paths serialize on CYCLE_LOCK via tick().
        final Context app = ctx.getApplicationContext();
        CYCLE_EXEC.execute(() -> {
            try { Thread.sleep(CYCLE_OFF_HOLD_MS + 1_000L); }
            catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            tick(app);
        });
        return "";
    }

    /**
     * The explicit adb_cycle native command (v1.53). Returns a typed
     * refusal (ok=false, error="refused: <gate>") or ok=true once the
     * OFF write has landed; completion (re-enable after the hold +
     * fresh-endpoint verify) rides the shared cycle bookkeeping and
     * is read back from the report's adb.cycle object. TV profile
     * refuses typed: its heal is a documented no-op.
     */
    public static LoopbackAdb.Result executeExplicitCycle(Context ctx) {
        long start = System.currentTimeMillis();
        if (DeviceProfile.isTv(ctx)) {
            return new LoopbackAdb.Result(false, "", 0, "refused: tv_profile");
        }
        synchronized (CYCLE_LOCK) {
            long now = System.currentTimeMillis();
            boolean updateInstalling = updateInstalling(ctx);
            String gate = explicitCycleGate(wirelessDebuggingOn(ctx),
                    selfHealArmed(ctx), secureSettingsGranted(ctx),
                    updateInstalling,
                    Store.get(ctx, Store.K_ADB_CYCLE_STAGE, ""),
                    now, Store.getLong(ctx, Store.K_ADB_CYCLE_AT, 0),
                    (int) Store.getLong(ctx, Store.K_ADB_CYCLE_ATTEMPTS, 0));
            if (!gate.isEmpty()) {
                BridgeLog.log(ctx, "ADB_HEAL", "cycle: explicit adb_cycle refused: " + gate);
                return new LoopbackAdb.Result(false, "", 0, "refused: " + gate);
            }
            String endpointBefore = Store.get(ctx, Store.K_ADB_ENDPOINT, "");
            String failure = fireCycle(ctx, "explicit", false);
            long ms = System.currentTimeMillis() - start;
            if (!failure.isEmpty()) {
                return new LoopbackAdb.Result(false, "", ms, failure);
            }
            return new LoopbackAdb.Result(true,
                    "cycle_started reason=explicit endpoint_before=" + endpointBefore
                            + " stage=off_pending",
                    ms, null);
        }
    }

    /** Wireless-ON branch of tick(): verify a pending cycle's outcome,
     *  schedule the active probe, then evaluate the automatic gates.
     *  Never throws. */
    private static void tickCycle(Context ctx) {
        try {
            long now = System.currentTimeMillis();
            String stage = Store.get(ctx, Store.K_ADB_CYCLE_STAGE, "");
            long cycleAt = Store.getLong(ctx, Store.K_ADB_CYCLE_AT, 0);
            long endpointAt = Store.getLong(ctx, Store.K_ADB_ENDPOINT_AT, 0);

            // Verify window: a fresh advertisement after the cycle is
            // the only success proof.
            if ("verify".equals(stage)) {
                if (endpointAt > cycleAt) {
                    String reason = Store.get(ctx, Store.K_ADB_CYCLE_REASON, "");
                    Store.put(ctx, Store.K_ADB_CYCLE_RESULT, "recovered_fresh_endpoint");
                    Store.put(ctx, Store.K_ADB_CYCLE_STAGE, "");
                    Store.put(ctx, Store.K_ADB_CYCLE_STALE_SINCE, 0L);
                    if (!reason.startsWith("probe_")) {
                        // Stale/explicit cycle recovered: health proof,
                        // attempt window resets. A probe-triggered
                        // cycle keeps its attempts until a probe
                        // succeeds (recordProbe resets them then).
                        Store.put(ctx, Store.K_ADB_CYCLE_ATTEMPTS, 0L);
                        Store.put(ctx, Store.K_ADB_CYCLE_NEXT_AT, 0L);
                        Store.put(ctx, Store.K_ADB_CYCLE_EPISODE_START, 0L);
                    }
                    BridgeLog.log(ctx, "ADB_HEAL", "cycle: fresh endpoint advertised after "
                            + "cycle: " + Store.get(ctx, Store.K_ADB_ENDPOINT, "")
                            + " (was " + Store.get(ctx, Store.K_ADB_CYCLE_ENDPOINT_BEFORE, "")
                            + "); episode closed");
                } else if (now - cycleAt > CYCLE_VERIFY_MS) {
                    Store.put(ctx, Store.K_ADB_CYCLE_RESULT, "no_fresh_advertisement");
                    Store.put(ctx, Store.K_ADB_CYCLE_STAGE, "");
                    BridgeLog.log(ctx, "ADB_HEAL", "cycle: no fresh advertisement within "
                            + (CYCLE_VERIFY_MS / 60000) + " min of cycle; result="
                            + "no_fresh_advertisement (backoff/episode cap still apply)");
                } else {
                    return; // still verifying; do not re-trigger
                }
                stage = "";
            }
            if (!stage.isEmpty()) return; // off_pending completes in tick()

            String endpoint = Store.get(ctx, Store.K_ADB_ENDPOINT, "");
            String wifi = wifiIp(ctx);
            boolean onCurrentWifi = !wifi.isEmpty() && !endpoint.isEmpty()
                    && wifi.equals(endpointHostOf(endpoint));
            boolean updateInstalling = updateInstalling(ctx);

            scheduleProbeIfDue(ctx, endpoint, wifi, stage, updateInstalling, now);

            // Attempt-window expiry: attempts older than the window
            // no longer count against the cap.
            long episodeStart = Store.getLong(ctx, Store.K_ADB_CYCLE_EPISODE_START, 0);
            if (episodeStart > 0 && now - episodeStart > CYCLE_EPISODE_MS) {
                Store.put(ctx, Store.K_ADB_CYCLE_ATTEMPTS, 0L);
                Store.put(ctx, Store.K_ADB_CYCLE_NEXT_AT, 0L);
                Store.put(ctx, Store.K_ADB_CYCLE_EPISODE_START, 0L);
            }

            // Staleness bookkeeping (trigger A). Freshness no longer
            // returns early: the probe trigger (B) must still run.
            boolean stale = endpointAt == 0 || now - endpointAt > CYCLE_STALE_MS;
            long staleSince = Store.getLong(ctx, Store.K_ADB_CYCLE_STALE_SINCE, 0);
            if (!stale) {
                if (staleSince != 0) Store.put(ctx, Store.K_ADB_CYCLE_STALE_SINCE, 0L);
                staleSince = 0;
            } else if (staleSince == 0) {
                Store.put(ctx, Store.K_ADB_CYCLE_STALE_SINCE, now);
                staleSince = now;
            }

            long shellLastAt = Store.getLong(ctx, Store.K_SHELL_LAST_AT, 0);
            boolean shellQuiet = shellLastAt == 0 || now - shellLastAt > CYCLE_SHELL_QUIET_MS;
            int attempts = (int) Store.getLong(ctx, Store.K_ADB_CYCLE_ATTEMPTS, 0);
            // Effective backoff: the episode backoff, floored at the
            // min-interval after any cycle (explicit included).
            long nextAt = Math.max(Store.getLong(ctx, Store.K_ADB_CYCLE_NEXT_AT, 0),
                    cycleAt > 0 ? cycleAt + CYCLE_MIN_INTERVAL_MS : 0);
            boolean armed = selfHealArmed(ctx);
            boolean granted = secureSettingsGranted(ctx);

            // Trigger B first: direct listener-death proof outranks
            // the advertisement-age inference.
            int probeFails = (int) Store.getLong(ctx, Store.K_ADB_PROBE_FAILS, 0);
            long probeFirstFailAt = Store.getLong(ctx, Store.K_ADB_PROBE_FIRST_FAIL_AT, 0);
            String probeTarget = wifi.isEmpty() ? ""
                    : wifi + ":" + endpointPortOf(endpoint);
            boolean probeEndpointCurrent = !probeTarget.isEmpty()
                    && probeTarget.equals(
                            Store.get(ctx, Store.K_ADB_PROBE_ENDPOINT, ""));
            String probeGate = probeCycleGate(true, armed, granted, onCurrentWifi,
                    shellQuiet, updateInstalling, now, probeFails, probeFirstFailAt,
                    probeEndpointCurrent, attempts, nextAt);
            if (probeGate.isEmpty()) {
                fireCycle(ctx, "probe_failed_" + probeFails + "x_"
                        + Store.get(ctx, Store.K_ADB_PROBE_DETAIL, ""), true);
                return;
            }

            // Trigger A: stale advertisement, unless a fresh probe
            // just proved the listener alive.
            long probeAt = Store.getLong(ctx, Store.K_ADB_PROBE_AT, 0);
            boolean probeOkFresh = probeEndpointCurrent
                    && Store.getBool(ctx, Store.K_ADB_PROBE_OK, false)
                    && probeAt > 0 && now - probeAt <= PROBE_OK_FRESH_MS;
            String gate = cycleGate(true, armed, granted, onCurrentWifi,
                    probeOkFresh, shellQuiet, updateInstalling,
                    now, endpointAt, staleSince, attempts, nextAt);
            if (gate.isEmpty()) {
                long ageMin = endpointAt == 0 ? -1 : (now - endpointAt) / 60000;
                fireCycle(ctx, endpointAt == 0 ? "endpoint_never_advertised"
                        : "endpoint_stale_" + ageMin + "m", true);
                return;
            }
            if ("no_grant".equals(gate) || "episode_cap".equals(gate)
                    || "episode_cap".equals(probeGate)) {
                cycleLogThrottled(ctx, "endpoint unhealthy but cycle cannot run: "
                        + ("episode_cap".equals(probeGate) ? "probe " : "") + gate);
            }
        } catch (Exception e) {
            BridgeLog.log(ctx, "ADB_HEAL", "cycle: tick failed: "
                    + e.getClass().getSimpleName());
        }
    }

    private static String endpointHostOf(String endpoint) {
        int colon = endpoint == null ? -1 : endpoint.lastIndexOf(':');
        return colon > 0 ? endpoint.substring(0, colon) : "";
    }

    private static int endpointPortOf(String endpoint) {
        int colon = endpoint == null ? -1 : endpoint.lastIndexOf(':');
        if (colon <= 0 || colon == endpoint.length() - 1) return -1;
        try {
            int port = Integer.parseInt(endpoint.substring(colon + 1).trim());
            return (port > 0 && port <= 65535) ? port : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Called once per bridge cycle (and once by a fired cycle's
     *  completion thread after the off-hold). Heals wireless
     *  debugging if armed and permitted; logs grant-need at most
     *  every 6 hours. Serialized on CYCLE_LOCK so the bridge tick,
     *  the completion thread, and an explicit adb_cycle command can
     *  never double-fire or race the bookkeeping. */
    public static void tick(Context ctx) {
        synchronized (CYCLE_LOCK) {
            tickLocked(ctx);
        }
    }

    private static void tickLocked(Context ctx) {
        if (DeviceProfile.isTv(ctx)) { tickTv(ctx); return; }
        boolean on = wirelessDebuggingOn(ctx);
        if (on) { tickCycle(ctx); return; }
        // v1.52.0: a pending cycle's OFF phase completes here — hold
        // the OFF long enough for adbd to fully stop, then re-enable
        // and open the verify window. (If self-heal were disarmed
        // mid-cycle this completion still runs: stranding wireless
        // debugging OFF is never the safe failure.)
        if ("off_pending".equals(Store.get(ctx, Store.K_ADB_CYCLE_STAGE, ""))) {
            long cycleAt = Store.getLong(ctx, Store.K_ADB_CYCLE_AT, 0);
            if (System.currentTimeMillis() - cycleAt < CYCLE_OFF_HOLD_MS) return;
            if (!secureSettingsGranted(ctx)) {
                Store.put(ctx, Store.K_ADB_CYCLE_RESULT, "reenable_failed");
                Store.put(ctx, Store.K_ADB_CYCLE_STAGE, "");
                BridgeLog.log(ctx, "ADB_HEAL", "cycle: re-enable cannot run: "
                        + "WRITE_SECURE_SETTINGS not granted; wireless debugging "
                        + "left OFF by the cycle — grant + heal will recover it");
                return;
            }
            try {
                Settings.Global.putInt(ctx.getContentResolver(), KEY_WIFI_DEBUG, 1);
                boolean nowOn = wirelessDebuggingOn(ctx);
                Store.put(ctx, Store.K_ADB_CYCLE_STAGE, nowOn ? "verify" : "");
                Store.put(ctx, Store.K_ADB_CYCLE_RESULT, nowOn ? "pending" : "reenable_failed");
                BridgeLog.log(ctx, "ADB_HEAL", "cycle: re-enabled wireless debugging "
                        + "after off-hold; now=" + nowOn + "; watching for a fresh "
                        + "advertisement");
            } catch (Exception e) {
                Store.put(ctx, Store.K_ADB_CYCLE_RESULT, "reenable_failed");
                Store.put(ctx, Store.K_ADB_CYCLE_STAGE, "");
                BridgeLog.log(ctx, "ADB_HEAL", "cycle: re-enable failed: "
                        + e.getClass().getSimpleName());
            }
            return;
        }
        if (!selfHealArmed(ctx)) return;
        if (!secureSettingsGranted(ctx)) {
            long last = Store.getLong(ctx, Store.K_ADB_HEAL_LAST_LOG, 0);
            if (System.currentTimeMillis() - last > 6 * 60 * 60 * 1000) {
                Store.put(ctx, Store.K_ADB_HEAL_LAST_LOG, System.currentTimeMillis());
                BridgeLog.log(ctx, "ADB_HEAL",
                        "wireless debugging is OFF and self-heal cannot run: "
                        + "WRITE_SECURE_SETTINGS not granted (one-time grant via "
                        + "adb shell pm grant, see README)");
            }
            return;
        }
        try {
            Settings.Global.putInt(ctx.getContentResolver(), KEY_WIFI_DEBUG, 1);
            boolean now = wirelessDebuggingOn(ctx);
            BridgeLog.log(ctx, "ADB_HEAL", "wireless debugging was OFF; re-enabled via "
                    + "WRITE_SECURE_SETTINGS; now=" + now);
        } catch (SecurityException se) {
            BridgeLog.log(ctx, "ADB_HEAL", "re-enable failed: SecurityException "
                    + "(grant revoked?)");
        } catch (Exception e) {
            BridgeLog.log(ctx, "ADB_HEAL", "re-enable failed: " + e.getClass().getSimpleName());
        }
    }

    // ------------------------------------------------------------- discovery

    public static synchronized void startDiscovery(Context ctx) {
        registerNetworkCallback(ctx.getApplicationContext());
        if (discovering) return;
        final Context app = ctx.getApplicationContext();
        try {
            WifiManager wm = (WifiManager) app.getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                multicastLock = wm.createMulticastLock("muse-device-assistance");
                multicastLock.setReferenceCounted(false);
                multicastLock.acquire();
            }
        } catch (Exception ignored) {}
        nsd = (NsdManager) app.getSystemService(Context.NSD_SERVICE);
        if (nsd == null) {
            BridgeLog.log(app, "ADB_DISC", "NsdManager unavailable");
            return;
        }
        discovering = true;
        discover(app, TYPE_CONNECT);
        discover(app, TYPE_PAIRING);
        BridgeLog.log(app, "ADB_DISC", "discovery started (" + TYPE_CONNECT + ", " + TYPE_PAIRING + ")");
    }

    // ------------------------------------------------- network transitions

    /**
     * v1.27: watch Wi-Fi transitions (docs/lag-diagnosis-2026-11-18.md).
     * Through v1.26 the bridge had NO network-transition handling:
     * leaving home Wi-Fi left a blackholed stored endpoint that
     * every shell command burned ~130 s discovering, and coming
     * home reconnected only when some command happened to try.
     * Now: on Wi-Fi JOIN, clear adb_down, refresh the stored Wi-Fi
     * IP, and proactively reconnect (two attempts, at +2 s and
     * +10 s, so mDNS re-discovery can land the fresh endpoint
     * first; the NSD listeners above run continuously, so a join
     * re-advertises and re-resolves on its own). On Wi-Fi LOSS,
     * reap the loopback connection and flag adb_down immediately.
     * Registered once per process.
     *
     * v1.43 addendum: the LOSS half is superseded. The shell lane's
     * connection is loopback (127.0.0.1) since v1.43, so a Wi-Fi
     * loss cannot down it; LoopbackAdb.onNetworkLost is now a
     * logging no-op and adb_down is never set. The JOIN half stays:
     * mDNS re-discovery on a join is still how a rotated adbd port
     * is learned, and the proactive reconnect is harmless.
     */
    private static synchronized void registerNetworkCallback(final Context app) {
        if (netCallbackRegistered) return;
        if (DeviceProfile.isTv(app)) return; // TV is wired LAN ADB; no Wi-Fi lane
        try {
            ConnectivityManager cm = (ConnectivityManager) app
                    .getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return;
            NetworkRequest req = new NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .build();
            cm.registerNetworkCallback(req, new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network network) {
                    BridgeLog.log(app, "ADB_NET", "wifi available: " + network);
                    Store.put(app, Store.K_ADB_DOWN, false);
                    persist(app);
                    NET_EXEC.execute(() -> {
                        try { Thread.sleep(2000); } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                        if (LoopbackAdb.ensureConnected(app)) {
                            BridgeLog.log(app, "ADB_NET",
                                    "proactive reconnect after wifi join: ok");
                            return;
                        }
                        try { Thread.sleep(8000); } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                        boolean ok = LoopbackAdb.ensureConnected(app);
                        BridgeLog.log(app, "ADB_NET",
                                "proactive reconnect after wifi join (retry): ok=" + ok);
                    });
                }

                @Override
                public void onLost(Network network) {
                    BridgeLog.log(app, "ADB_NET", "wifi lost: " + network);
                    LoopbackAdb.onNetworkLost(app);
                    persist(app);
                }
            });
            netCallbackRegistered = true;
            BridgeLog.log(app, "ADB_NET", "wifi NetworkCallback registered");
        } catch (Exception e) {
            BridgeLog.log(app, "ADB_NET", "NetworkCallback register failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }

    private static void discover(final Context app, final String type) {
        try {
            nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD,
                    new NsdManager.DiscoveryListener() {
                        @Override public void onDiscoveryStarted(String t) {}
                        @Override public void onDiscoveryStopped(String t) {}
                        @Override public void onStartDiscoveryFailed(String t, int e) {
                            BridgeLog.log(app, "ADB_DISC", "start failed " + t + " err=" + e);
                        }
                        @Override public void onStopDiscoveryFailed(String t, int e) {}
                        @Override public void onServiceFound(NsdServiceInfo info) {
                            queueResolve(app, info);
                        }
                        @Override public void onServiceLost(NsdServiceInfo info) {
                            String key = info.getServiceType() + "/" + info.getServiceName();
                            JSONObject removed;
                            synchronized (endpoints) { removed = endpoints.remove(key); }
                            if (removed != null) {
                                BridgeLog.log(app, "ADB_DISC", "service lost: " + key);
                                persist(app);
                            }
                        }
                    });
        } catch (Exception e) {
            BridgeLog.log(app, "ADB_DISC", "discover " + type + " threw "
                    + e.getClass().getSimpleName());
        }
    }

    private static void queueResolve(Context app, NsdServiceInfo info) {
        synchronized (resolveQueue) {
            resolveQueue.add(info);
            if (!resolving) {
                resolving = true;
                resolveNext(app);
            }
        }
    }

    private static void resolveNext(final Context app) {
        final NsdServiceInfo next;
        synchronized (resolveQueue) {
            if (resolveQueue.isEmpty()) {
                resolving = false;
                return;
            }
            next = resolveQueue.remove(0);
        }
        try {
            nsd.resolveService(next, new NsdManager.ResolveListener() {
                @Override public void onResolveFailed(NsdServiceInfo info, int e) {
                    resolveNext(app);
                }
                @Override public void onServiceResolved(NsdServiceInfo info) {
                    recordResolved(app, info);
                    resolveNext(app);
                }
            });
        } catch (Exception e) {
            resolveNext(app);
        }
    }

    private static void recordResolved(Context app, NsdServiceInfo info) {
        try {
            String host = info.getHost() == null ? "" : info.getHost().getHostAddress();
            int port = info.getPort();
            String type = info.getServiceType();
            boolean isPairing = type != null && type.contains("pairing");
            boolean own = host != null && host.equals(wifiIp(app));
            JSONObject ep = new JSONObject();
            ep.put("type", isPairing ? "pairing" : "connect");
            ep.put("name", info.getServiceName());
            ep.put("host", host);
            ep.put("port", port);
            ep.put("own", own);
            ep.put("at", System.currentTimeMillis());
            String key = type + "/" + info.getServiceName();
            synchronized (endpoints) { endpoints.put(key, ep); }
            if (!isPairing) {
                String endpoint = host + ":" + port;
                String prev = Store.get(app, Store.K_ADB_ENDPOINT, "");
                if (own || prev.isEmpty()) {
                    Store.put(app, Store.K_ADB_ENDPOINT, endpoint);
                    Store.put(app, Store.K_ADB_ENDPOINT_AT, System.currentTimeMillis());
                }
                if (!endpoint.equals(prev)) {
                    BridgeLog.log(app, "ADB_ENDPOINT", "connect endpoint "
                            + (prev.isEmpty() ? "" : prev + " -> ") + endpoint
                            + (own ? " (this device)" : " (not flagged as this device)"));
                }
            } else {
                Store.put(app, Store.K_ADB_PAIRING_OPEN, true);
                // v1.53.0: a pairing resolve must NOT refresh
                // endpoint_at. Through v1.52 it did, so an open
                // pairing window masked a stale CONNECT endpoint
                // indefinitely and the stale-endpoint cycle could
                // never see the staleness. endpoint_at is connect-only.
                BridgeLog.log(app, "ADB_ENDPOINT", "pairing window advertised at "
                        + host + ":" + port);
            }
            persist(app);
        } catch (Exception ignored) {}
    }

    private static void persist(Context app) {
        try {
            JSONArray arr = new JSONArray();
            synchronized (endpoints) {
                for (JSONObject ep : endpoints.values()) arr.put(ep);
            }
            Store.put(app, Store.K_ADB_ENDPOINTS_JSON, arr.toString());
            boolean pairing = false;
            synchronized (endpoints) {
                for (JSONObject ep : endpoints.values()) {
                    if ("pairing".equals(ep.optString("type"))) pairing = true;
                }
            }
            Store.put(app, Store.K_ADB_PAIRING_OPEN, pairing);
            Store.put(app, Store.K_ADB_WIFI_IP, wifiIp(app));
        } catch (Exception ignored) {}
    }

    public static synchronized void stopDiscovery(Context ctx) {
        // Discovery listeners are intentionally left registered for the
        // life of the process in v1.1 (the bridge service owns the
        // lifecycle); this only drops the multicast lock for symmetry.
        if (multicastLock != null && multicastLock.isHeld()) {
            try { multicastLock.release(); } catch (Exception ignored) {}
        }
    }

    // -------------------------------------------------------------- snapshot

    /**
     * TV heal variant (v1.5.0) \u2014 NO-OP WITH LOGGING, deliberately.
     * On the NVIDIA Shield, Settings.Global adb_wifi_enabled reads 0
     * while LAN ADB on :5555 is up and answering (verified live
     * 2026-11-08). NVIDIA's network-debugging switch is therefore NOT
     * adb_wifi_enabled; no other stock key for it was provable. The TV
     * heal never writes it; it logs (throttled 6h) instead.
     */
    public static void tickTv(Context ctx) {
        long last = Store.getLong(ctx, Store.K_ADB_HEAL_LAST_LOG, 0);
        if (System.currentTimeMillis() - last > 6 * 60 * 60 * 1000) {
            Store.put(ctx, Store.K_ADB_HEAL_LAST_LOG, System.currentTimeMillis());
            BridgeLog.log(ctx, "ADB_HEAL", "tv profile: heal is no-op \u2014 adb_wifi_enabled="
                    + (wirelessDebuggingOn(ctx) ? 1 : 0)
                    + " does not describe NVIDIA network debugging (LAN :5555); not flipping it");
        }
    }

    public static JSONObject snapshot(Context ctx) {
        JSONObject o = new JSONObject();
        try {
            o.put("wireless_debugging", wirelessDebuggingOn(ctx));
            if (DeviceProfile.isTv(ctx)) {
                o.put("profile", "tv");
                o.put("heal_mode", "tv_noop");
                o.put("tv_note", "adb_wifi_enabled does not describe NVIDIA network debugging; heal never writes it on TV");
            }
            o.put("secure_settings_granted", secureSettingsGranted(ctx));
            o.put("self_heal_armed", selfHealArmed(ctx));
            o.put("endpoint", Store.get(ctx, Store.K_ADB_ENDPOINT, ""));
            o.put("endpoint_at", Store.getLong(ctx, Store.K_ADB_ENDPOINT_AT, 0));
            o.put("pairing_open", Store.getBool(ctx, Store.K_ADB_PAIRING_OPEN, false));
            o.put("wifi_ip", wifiIp(ctx));
            // v1.27: lane health alongside the endpoint facts, so a
            // stale endpoint is never mistaken for a live lane.
            // v1.43: adb_ready is network-independent (loopback
            // lane); adb_down is a legacy field that now always
            // reads false — a down lane is a defect, not a state.
            o.put("adb_ready", LoopbackAdb.adbReady(ctx));
            o.put("adb_down", Store.getBool(ctx, Store.K_ADB_DOWN, false));
            o.put("adb_connected", LoopbackAdb.isConnected(ctx));
            String eps = Store.get(ctx, Store.K_ADB_ENDPOINTS_JSON, "[]");
            o.put("endpoints", new JSONArray(eps));
            // v1.52.0: stale-endpoint auto-cycle bookkeeping, same
            // visibility discipline as the heal itself.
            JSONObject cyc = new JSONObject();
            cyc.put("stage", Store.get(ctx, Store.K_ADB_CYCLE_STAGE, ""));
            cyc.put("last_at", Store.getLong(ctx, Store.K_ADB_CYCLE_AT, 0));
            cyc.put("reason", Store.get(ctx, Store.K_ADB_CYCLE_REASON, ""));
            cyc.put("result", Store.get(ctx, Store.K_ADB_CYCLE_RESULT, ""));
            cyc.put("attempts", Store.getLong(ctx, Store.K_ADB_CYCLE_ATTEMPTS, 0));
            cyc.put("total", Store.getLong(ctx, Store.K_ADB_CYCLE_TOTAL, 0));
            cyc.put("endpoint_before", Store.get(ctx, Store.K_ADB_CYCLE_ENDPOINT_BEFORE, ""));
            cyc.put("next_at", Store.getLong(ctx, Store.K_ADB_CYCLE_NEXT_AT, 0));
            o.put("cycle", cyc);
            // v1.53.0: active Wi-Fi endpoint probe state, so external
            // ADB death is visible in the report before anyone has to
            // dial the endpoint to discover it.
            JSONObject probe = new JSONObject();
            probe.put("at", Store.getLong(ctx, Store.K_ADB_PROBE_AT, 0));
            probe.put("ok", Store.getBool(ctx, Store.K_ADB_PROBE_OK, false));
            probe.put("fails", Store.getLong(ctx, Store.K_ADB_PROBE_FAILS, 0));
            probe.put("first_fail_at",
                    Store.getLong(ctx, Store.K_ADB_PROBE_FIRST_FAIL_AT, 0));
            probe.put("detail", Store.get(ctx, Store.K_ADB_PROBE_DETAIL, ""));
            probe.put("endpoint", Store.get(ctx, Store.K_ADB_PROBE_ENDPOINT, ""));
            o.put("probe", probe);
        } catch (Exception ignored) {}
        return o;
    }
}
