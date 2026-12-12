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
 * phase). This class never opens an ADB connection.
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
    // v1.52.0 (Jonathan's order, 2026-12-12): the OFF heal above never
    // fired for the 2026-12-12 outage class — wireless debugging ON,
    // grant held, self-heal armed, yet the advertised endpoint
    // 192.168.1.192:40629 was ~5 h stale and every external ADB attempt
    // hit a dead listener (VM tailnet-forward proxy closed CONNECT;
    // device "offline"). The phone cannot see the VM-side failure, so
    // the trigger is built ONLY from on-device observables:
    //   (1) endpoint_at — the last time mDNS resolved THIS phone's own
    //       _adb-tls-connect advertisement. adbd re-advertises while
    //       healthy; a healthy endpoint_at is minutes old (observed
    //       ~105 s on a fresh report). Stale > STALE_MS means adbd
    //       stopped advertising — the on-device shadow of a dead
    //       listener.
    //   (2) the stored endpoint's host must equal the CURRENT Wi-Fi
    //       IP (we judge the current network's advertisement only).
    //   (3) LoopbackAdb must NOT be connected: a live loopback session
    //       proves adbd answers on that very port, so the fault is
    //       off-device (tailnet/proxy) and cycling cannot help.
    // Staleness must persist CONFIRM_MS across consecutive ticks
    // before a cycle fires. The cycle itself is two ticks: write
    // adb_wifi_enabled=0 (this tick), then the OFF branch re-enables
    // it on a later tick once OFF_HOLD_MS has passed — the pre-existing
    // OFF heal is the fail-safe backstop if this process dies between
    // the two writes. Success is judged by a FRESH endpoint_at landing
    // inside VERIFY_MS of the cycle, never by the writes themselves.
    public static final long CYCLE_STALE_MS = 15 * 60_000L;
    public static final long CYCLE_CONFIRM_MS = 3 * 60_000L;
    public static final long CYCLE_SHELL_QUIET_MS = 5 * 60_000L;
    public static final long CYCLE_OFF_HOLD_MS = 20_000L;
    public static final long CYCLE_VERIFY_MS = 10 * 60_000L;
    public static final int CYCLE_MAX_ATTEMPTS = 3;

    /** Backoff before attempt n+1 of an episode: 30 / 60 / 120 min. */
    public static long cycleBackoffMs(int attemptsDone) {
        int shift = Math.max(0, Math.min(attemptsDone - 1, 3));
        return 30 * 60_000L << shift;
    }

    /**
     * Pure cycle gate (gate-suite tested; no Android calls). Returns ""
     * when a cycle may fire, else the typed skip reason. Fail-closed:
     * disarmed or missing grant returns a reason, never "".
     */
    public static String cycleGate(boolean on, boolean armed, boolean granted,
            boolean endpointOnCurrentWifi, boolean loopbackConnected,
            boolean shellQuiet, boolean updateInstalling,
            long now, long endpointAt, long staleSince,
            int attempts, long nextAt) {
        if (!on) return "not_on";
        if (!armed) return "disarmed";
        if (!granted) return "no_grant";
        if (!endpointOnCurrentWifi) return "endpoint_not_current_wifi";
        if (loopbackConnected) return "loopback_alive";
        if (!shellQuiet) return "shell_active";
        if (updateInstalling) return "update_installing";
        if (endpointAt > 0 && now - endpointAt <= CYCLE_STALE_MS) return "endpoint_fresh";
        if (staleSince <= 0 || now - staleSince < CYCLE_CONFIRM_MS) return "unconfirmed_stale";
        if (attempts >= CYCLE_MAX_ATTEMPTS) return "episode_cap";
        if (nextAt > 0 && now < nextAt) return "backoff";
        return "";
    }

    private static void cycleLogThrottled(Context ctx, String msg) {
        long last = Store.getLong(ctx, Store.K_ADB_CYCLE_LAST_LOG, 0);
        long now = System.currentTimeMillis();
        if (now - last > 6 * 60 * 60 * 1000) {
            Store.put(ctx, Store.K_ADB_CYCLE_LAST_LOG, now);
            BridgeLog.log(ctx, "ADB_HEAL", "cycle: " + msg);
        }
    }

    /** Wireless-ON branch of tick(): verify a pending cycle's outcome,
     *  then evaluate the stale-endpoint gate. Never throws. */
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
                    Store.put(ctx, Store.K_ADB_CYCLE_RESULT, "recovered_fresh_endpoint");
                    Store.put(ctx, Store.K_ADB_CYCLE_STAGE, "");
                    Store.put(ctx, Store.K_ADB_CYCLE_ATTEMPTS, 0L);
                    Store.put(ctx, Store.K_ADB_CYCLE_NEXT_AT, 0L);
                    Store.put(ctx, Store.K_ADB_CYCLE_STALE_SINCE, 0L);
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

            // Episode identity = the stale advertisement itself; a new
            // endpoint_at starts a new episode with a fresh cap.
            if (Store.getLong(ctx, Store.K_ADB_CYCLE_EPISODE_AT, 0) != endpointAt) {
                Store.put(ctx, Store.K_ADB_CYCLE_EPISODE_AT, endpointAt);
                Store.put(ctx, Store.K_ADB_CYCLE_ATTEMPTS, 0L);
                Store.put(ctx, Store.K_ADB_CYCLE_NEXT_AT, 0L);
                Store.put(ctx, Store.K_ADB_CYCLE_STALE_SINCE, 0L);
            }

            boolean stale = endpointAt == 0 || now - endpointAt > CYCLE_STALE_MS;
            long staleSince = Store.getLong(ctx, Store.K_ADB_CYCLE_STALE_SINCE, 0);
            if (!stale) {
                if (staleSince != 0) Store.put(ctx, Store.K_ADB_CYCLE_STALE_SINCE, 0L);
                return;
            }
            if (staleSince == 0) {
                Store.put(ctx, Store.K_ADB_CYCLE_STALE_SINCE, now);
                staleSince = now;
            }

            String endpoint = Store.get(ctx, Store.K_ADB_ENDPOINT, "");
            String wifi = wifiIp(ctx);
            boolean onCurrentWifi = !wifi.isEmpty() && !endpoint.isEmpty()
                    && wifi.equals(endpointHostOf(endpoint));
            long shellLastAt = Store.getLong(ctx, Store.K_SHELL_LAST_AT, 0);
            boolean shellQuiet = shellLastAt == 0 || now - shellLastAt > CYCLE_SHELL_QUIET_MS;
            boolean updateInstalling = "installing".equals(
                    Store.get(ctx, Store.K_UPDATE_STAGE, ""));
            int attempts = (int) Store.getLong(ctx, Store.K_ADB_CYCLE_ATTEMPTS, 0);
            long nextAt = Store.getLong(ctx, Store.K_ADB_CYCLE_NEXT_AT, 0);

            String gate = cycleGate(true, selfHealArmed(ctx), secureSettingsGranted(ctx),
                    onCurrentWifi, LoopbackAdb.isConnected(ctx), shellQuiet,
                    updateInstalling, now, endpointAt, staleSince, attempts, nextAt);
            if (!gate.isEmpty()) {
                if ("no_grant".equals(gate) || "episode_cap".equals(gate)) {
                    cycleLogThrottled(ctx, "endpoint stale but cycle cannot run: " + gate);
                }
                return;
            }

            // Fire the cycle: OFF now; the OFF branch re-enables after
            // the hold. Bookkeeping is written BEFORE the setting so a
            // process death mid-cycle still leaves a readable record.
            int attempt = attempts + 1;
            long ageMin = endpointAt == 0 ? -1 : (now - endpointAt) / 60000;
            String reason = endpointAt == 0 ? "endpoint_never_advertised"
                    : "endpoint_stale_" + ageMin + "m";
            Store.put(ctx, Store.K_ADB_CYCLE_STAGE, "off_pending");
            Store.put(ctx, Store.K_ADB_CYCLE_AT, now);
            Store.put(ctx, Store.K_ADB_CYCLE_REASON, reason);
            Store.put(ctx, Store.K_ADB_CYCLE_RESULT, "pending");
            Store.put(ctx, Store.K_ADB_CYCLE_ATTEMPTS, (long) attempt);
            Store.put(ctx, Store.K_ADB_CYCLE_TOTAL,
                    Store.getLong(ctx, Store.K_ADB_CYCLE_TOTAL, 0) + 1);
            Store.put(ctx, Store.K_ADB_CYCLE_ENDPOINT_BEFORE, endpoint);
            Store.put(ctx, Store.K_ADB_CYCLE_NEXT_AT, now + cycleBackoffMs(attempt));
            try {
                Settings.Global.putInt(ctx.getContentResolver(), KEY_WIFI_DEBUG, 0);
                boolean nowOn = wirelessDebuggingOn(ctx);
                BridgeLog.log(ctx, "ADB_HEAL", "cycle: wireless debugging ON but endpoint "
                        + "stale (" + reason + ", endpoint=" + endpoint + "); turned OFF "
                        + "to force re-advertisement (attempt " + attempt + "/"
                        + CYCLE_MAX_ATTEMPTS + ", now=" + nowOn + "); re-enable follows "
                        + "after the off-hold");
                if (nowOn) {
                    Store.put(ctx, Store.K_ADB_CYCLE_RESULT, "off_write_failed");
                    Store.put(ctx, Store.K_ADB_CYCLE_STAGE, "");
                }
            } catch (Exception e) {
                Store.put(ctx, Store.K_ADB_CYCLE_RESULT, "off_write_failed");
                Store.put(ctx, Store.K_ADB_CYCLE_STAGE, "");
                BridgeLog.log(ctx, "ADB_HEAL", "cycle: OFF write failed: "
                        + e.getClass().getSimpleName());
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

    /** Called once per bridge cycle. Heals wireless debugging if armed
     *  and permitted; logs grant-need at most every 6 hours. */
    public static void tick(Context ctx) {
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
                Store.put(app, Store.K_ADB_ENDPOINT_AT, System.currentTimeMillis());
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
        } catch (Exception ignored) {}
        return o;
    }
}
