package com.jonathancruzate.metamusedeviceassistance;

import android.content.Context;
import android.util.Log;

import org.conscrypt.Conscrypt;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Security;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import android.sun.security.x509.AlgorithmId;
import android.sun.security.x509.CertificateAlgorithmId;
import android.sun.security.x509.CertificateIssuerName;
import android.sun.security.x509.CertificateSerialNumber;
import android.sun.security.x509.CertificateSubjectName;
import android.sun.security.x509.CertificateValidity;
import android.sun.security.x509.CertificateVersion;
import android.sun.security.x509.CertificateX509Key;
import android.sun.security.x509.X500Name;
import android.sun.security.x509.X509CertImpl;
import android.sun.security.x509.X509CertInfo;

import io.github.muntashirakon.adb.AbsAdbConnectionManager;
import io.github.muntashirakon.adb.AdbPairingRequiredException;
import io.github.muntashirakon.adb.AdbStream;

/**
 * LoopbackAdb — the v1.4 shell bridge's ADB client (design:
 * docs/loopback-shell-bridge-v1.4-design-2026-11-04.md, Route B).
 *
 * The app holds an ADB connection to the phone's own adbd over the
 * wireless-debugging TLS endpoint. AdbBridge's mDNS discovery
 * supplies the PORT (the only part of the endpoint that matters);
 * the connection itself is dialed on 127.0.0.1 — the phone talking
 * to its own adbd needs no network interface at all (v1.43; the
 * discovered Wi-Fi address remains as a retry variant for the case
 * where it IS the phone's current address). The wire protocol, SPAKE2
 * pairing, and TLS 1.3 + exporter come from libadb-android +
 * conscrypt-android + sun-security-android (vendored in app/libs/,
 * hashes recorded in the design doc). This class is the only place
 * that touches them.
 *
 * Identity: a long-term RSA keypair + self-signed cert generated
 * on-device on first use and stored in app-private files
 * (shellbridge_key.pk8 / shellbridge_cert.der). adbd records the key
 * as authorized during the one-time pairing flow; there is no other
 * credential and nothing leaves the phone.
 *
 * Execution is one OPEN shell: stream per command, hard timeout
 * 20 s, output read capped; any protocol error reaps the connection
 * so the next call re-establishes it (the design's executor rule).
 */
public final class LoopbackAdb {
    private LoopbackAdb() {}

    // Diagnostic logging (added in the v1.4.3-diag1 build, kept in
    // v1.4.3): tag readable from the VM lane via logcat. reap() logs
    // its call site and the IO lambda logs stream open/failure with
    // stack — this is the instrumentation that pinned the v1.4.3 fix
    // (see the read loop below), and it stays as the standing
    // discriminator if stream failures ever recur.
    private static final String DIAG = "LoopbackAdbDiag";

    private static final String KEY_FILE = "shellbridge_key.pk8";
    private static final String CERT_FILE = "shellbridge_cert.der";
    private static final long EXEC_TIMEOUT_MS = 20_000;
    private static final int READ_CAP_BYTES = 64 * 1024;
    public static final int TAIL_BYTES = 16 * 1024;

    private static final Object LOCK = new Object();
    private static ShellManager manager;
    private static final ExecutorService IO = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "loopback-adb-io");
        t.setDaemon(true);
        return t;
    });

    /** Connection manager: supplies the on-device identity to libadb. */
    static final class ShellManager extends AbsAdbConnectionManager {
        private final Context appCtx;
        private PrivateKey privateKey;
        private Certificate certificate;

        ShellManager(Context ctx) throws Exception {
            this.appCtx = ctx.getApplicationContext();
            if (Security.getProvider("Conscrypt") == null) {
                Security.insertProviderAt(Conscrypt.newProvider(), 1);
            }
            loadOrCreateIdentity();
            setTimeout(15, TimeUnit.SECONDS);
            // v1.4.1 set the API level so libadb negotiates as a
            // modern client (CNXN protocol 0x01000001, maxData 1 MB)
            // instead of its legacy default (0x01000000, maxData
            // 4096). That change is correct and kept, but it did NOT
            // fix the shell self-test: streams still die ~50 ms after
            // OKAY with zero payload. The original v1.4.1 theory —
            // that adbd refuses shell: for a feature-less/legacy
            // peer — was DISPROVEN on 2026-11-08 by a raw wire probe
            // from the VM: a hand-rolled client sending libadb's
            // exact feature-less "host::" CNXN (both legacy and
            // modern negotiation values) received the full
            // `dumpsys battery` payload from this same adbd, while
            // the app's streams die on this phone. libadb also sends
            // NO feature list regardless of setApi (bytecode-verified:
            // generateConnect always uses "host::"). The real cause
            // is still open; see docs/execution-2026-11-08.md (g).
            setApi(android.os.Build.VERSION.SDK_INT);
        }

        private void loadOrCreateIdentity() throws Exception {
            File kf = new File(appCtx.getFilesDir(), KEY_FILE);
            File cf = new File(appCtx.getFilesDir(), CERT_FILE);
            if (kf.isFile() && cf.isFile()) {
                byte[] keyBytes = readFile(kf);
                byte[] certBytes = readFile(cf);
                privateKey = KeyFactory.getInstance("RSA")
                        .generatePrivate(new PKCS8EncodedKeySpec(keyBytes));
                certificate = CertificateFactory.getInstance("X.509")
                        .generateCertificate(new ByteArrayInputStream(certBytes));
                return;
            }
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
            kpg.initialize(2048);
            KeyPair kp = kpg.generateKeyPair();
            privateKey = kp.getPrivate();
            certificate = selfSigned(kp);
            writeFile(kf, privateKey.getEncoded());
            writeFile(cf, certificate.getEncoded());
            BridgeLog.log(appCtx, "SHELL", "generated loopback ADB identity (RSA 2048, self-signed)");
        }

        private Certificate selfSigned(KeyPair kp) throws Exception {
            X500Name owner = new X500Name("CN=Muse Device Assistance");
            Date from = new Date();
            Date to = new Date(from.getTime() + 10L * 365 * 24 * 3600 * 1000);
            X509CertInfo info = new X509CertInfo();
            info.set(X509CertInfo.VERSION, new CertificateVersion(CertificateVersion.V3));
            info.set(X509CertInfo.SERIAL_NUMBER,
                    new CertificateSerialNumber(new BigInteger(64, new SecureRandom())));
            info.set(X509CertInfo.SUBJECT, new CertificateSubjectName(owner));
            info.set(X509CertInfo.ISSUER, new CertificateIssuerName(owner));
            info.set(X509CertInfo.VALIDITY, new CertificateValidity(from, to));
            info.set(X509CertInfo.KEY, new CertificateX509Key(kp.getPublic()));
            info.set(X509CertInfo.ALGORITHM_ID, new CertificateAlgorithmId(
                    new AlgorithmId(AlgorithmId.sha256WithRSAEncryption_oid)));
            X509CertImpl cert = new X509CertImpl(info);
            cert.sign(kp.getPrivate(), "SHA256withRSA");
            return cert;
        }

        private static byte[] readFile(File f) throws Exception {
            try (FileInputStream in = new FileInputStream(f);
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                return out.toByteArray();
            }
        }

        private static void writeFile(File f, byte[] data) throws Exception {
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(data);
            }
        }

        @Override
        protected PrivateKey getPrivateKey() {
            return privateKey;
        }

        @Override
        protected Certificate getCertificate() {
            return certificate;
        }

        @Override
        protected String getDeviceName() {
            return "muse-device-assistance";
        }
    }

    private static ShellManager manager(Context ctx) throws Exception {
        synchronized (LOCK) {
            if (manager == null) manager = new ShellManager(ctx);
            return manager;
        }
    }

    /** Generate/load the identity without connecting (pairing needs it). */
    public static boolean ensureIdentity(Context ctx) {
        try {
            manager(ctx);
            return true;
        } catch (Exception e) {
            BridgeLog.log(ctx, "SHELL", "identity setup failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
            return false;
        }
    }

    /**
     * One-time pairing against the pairing endpoint shown by the
     * system's "Pair device with pairing code" dialog. SPAKE2 + TLS
     * are libadb's; on success adbd has authorized this app's key.
     */
    public static boolean pair(Context ctx, String host, int pairingPort, String code) {
        synchronized (LOCK) {
            try {
                boolean ok = manager(ctx).pair(host, pairingPort, code);
                BridgeLog.log(ctx, "SHELL", "pairing with " + host + ":" + pairingPort
                        + " -> " + ok);
                return ok;
            } catch (Exception e) {
                BridgeLog.log(ctx, "SHELL", "pairing failed: "
                        + e.getClass().getSimpleName() + " " + e.getMessage());
                return false;
            }
        }
    }

    /** Connect to the phone's own adbd if not already connected. */
    public static boolean ensureConnected(Context ctx) {
        return ensureConnected(ctx, false);
    }

    /**
     * @param altFirst v1.4.1 retry knob: try the Wi-Fi address before
     *                 loopback (the execute() retry path uses this so a
     *                 failure tied to one source address gets one clean
     *                 attempt from the other).
     */
    public static boolean ensureConnected(Context ctx, boolean altFirst) {
        synchronized (LOCK) {
            try {
                ShellManager m = manager(ctx);
                if (m.isConnected()) return true;
                String ep = Store.get(ctx, Store.K_ADB_ENDPOINT, "").trim();
                int port = endpointPort(ep);
                if (port <= 0) {
                    BridgeLog.log(ctx, "SHELL", "no discovered ADB endpoint to connect to");
                    Store.put(ctx, Store.K_ADB_CONNECT_FAIL_AT,
                            System.currentTimeMillis());
                    return false;
                }
                // v1.43: loopback first, ALWAYS — adbd listens on the
                // port on every interface including 127.0.0.1, so the
                // phone reaches its own adbd on cellular, on Wi-Fi,
                // or with no network at all. The stored Wi-Fi host is
                // only a second attempt, and only while it is still
                // the phone's own current address (the v1.27
                // off-network blackhole guard, kept for that variant).
                // Pre-v1.43 the gate below refused outright whenever
                // wifi_ip was empty, which stranded the whole shell
                // lane + self_update staging off Wi-Fi even though
                // this loopback attempt would have answered.
                String[] order = connectOrder(altFirst, endpointHost(ep),
                        AdbBridge.wifiIp(ctx));
                for (String host : order) {
                    if (tryConnect(ctx, m, host, port)) return true;
                }
                Store.put(ctx, Store.K_ADB_CONNECT_FAIL_AT,
                        System.currentTimeMillis());
                return false;
            } catch (Exception e) {
                BridgeLog.log(ctx, "SHELL", "connect failed: "
                        + e.getClass().getSimpleName() + " " + e.getMessage());
                Store.put(ctx, Store.K_ADB_CONNECT_FAIL_AT,
                        System.currentTimeMillis());
                return false;
            }
        }
    }

    // ---- endpoint parsing + connect order (pure; gate-tested) ----

    /** Port of a stored "host:port" endpoint, or -1 when there is
     *  no usable port in it. */
    public static int endpointPort(String ep) {
        if (ep == null) return -1;
        int colon = ep.lastIndexOf(':');
        if (colon <= 0 || colon == ep.length() - 1) return -1;
        try {
            int port = Integer.parseInt(ep.substring(colon + 1).trim());
            return (port > 0 && port <= 65535) ? port : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Host of a stored "host:port" endpoint ("" when unparsable). */
    public static String endpointHost(String ep) {
        if (ep == null) return "";
        int colon = ep.lastIndexOf(':');
        return colon > 0 ? ep.substring(0, colon) : "";
    }

    /**
     * The hosts to try for the phone's own adbd, in order. Loopback
     * is always present and first (altFirst swaps only when the
     * stored host is a genuine second candidate). The stored host
     * qualifies ONLY when it equals the phone's CURRENT Wi-Fi
     * address — a stored address from another network is a
     * blackhole (2026-11-18) and is never dialed. An empty wifiIp
     * (cellular, Wi-Fi off) therefore changes NOTHING about the
     * order: the lane is loopback, and loopback has no network.
     */
    public static String[] connectOrder(boolean altFirst, String storedHost,
                                        String wifiIp) {
        boolean hostUsable = storedHost != null && !storedHost.isEmpty()
                && !"127.0.0.1".equals(storedHost)
                && wifiIp != null && !wifiIp.isEmpty()
                && wifiIp.equals(storedHost);
        if (!hostUsable) return new String[]{"127.0.0.1"};
        return altFirst
                ? new String[]{storedHost, "127.0.0.1"}
                : new String[]{"127.0.0.1", storedHost};
    }

    private static boolean tryConnect(Context ctx, ShellManager m, String host, int port) {
        // v1.27: an attempt against the stored Wi-Fi host while the
        // phone is on a DIFFERENT network is capped at ~5 s on the
        // IO executor — libadb's own connect burned ~130 s against
        // the blackholed address on 2026-11-18. On-network and
        // loopback attempts run inline (they fail fast locally).
        if (!"127.0.0.1".equals(host)) {
            String wifi = AdbBridge.wifiIp(ctx);
            if (!wifi.isEmpty() && !wifi.equals(host)) {
                Future<Boolean> f = IO.submit(() -> doConnect(ctx, m, host, port));
                try {
                    return f.get(5, TimeUnit.SECONDS);
                } catch (Exception e) {
                    f.cancel(true);
                    BridgeLog.log(ctx, "SHELL", "connect " + host + ":" + port
                            + " capped at 5s (off-network attempt)");
                    return false;
                }
            }
        }
        return doConnect(ctx, m, host, port);
    }

    private static boolean doConnect(Context ctx, ShellManager m, String host, int port) {
        try {
            boolean ok = m.connect(host, port);
            if (ok) {
                // v1.27: a live connection is the lane's health
                // proof — stamp it for adbReady() and clear the
                // Wi-Fi-loss down flag.
                Store.put(ctx, Store.K_ADB_CONNECT_OK_AT,
                        System.currentTimeMillis());
                Store.put(ctx, Store.K_ADB_DOWN, false);
                // v1.4.1: let the negotiated session settle briefly
                // before the first stream opens, and record what was
                // actually negotiated (protocol version + maxData) so
                // a future failure log discriminates instead of
                // guessing.
                try {
                    BridgeLog.log(ctx, "SHELL", "connect " + host + ":" + port
                            + " -> true (protocol=0x" + Integer.toHexString(
                                    m.getAdbConnection().getProtocolVersion())
                            + " maxData=" + m.getAdbConnection().getMaxData() + ")");
                } catch (Exception ignored) {
                    BridgeLog.log(ctx, "SHELL", "connect " + host + ":" + port + " -> true");
                }
                try {
                    Thread.sleep(300);
                } catch (InterruptedException ignored) {}
                // v1.27 health bookkeeping: a live connect is the
                // lane's ground truth — stamp it, clear the failure
                // stamp and the adb_down flag.
                Store.put(ctx, Store.K_ADB_CONNECT_OK_AT,
                        System.currentTimeMillis());
                Store.put(ctx, Store.K_ADB_CONNECT_FAIL_AT, 0);
                Store.put(ctx, Store.K_ADB_DOWN, false);
            } else {
                BridgeLog.log(ctx, "SHELL", "connect " + host + ":" + port + " -> false");
            }
            return ok;
        } catch (AdbPairingRequiredException e) {
            BridgeLog.log(ctx, "SHELL", "connect " + host + ":" + port
                    + " -> pairing required (not paired yet)");
            return false;
        } catch (Exception e) {
            BridgeLog.log(ctx, "SHELL", "connect " + host + ":" + port + " failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
            return false;
        }
    }

    /** Outcome of one shell execution. exit is -1: the classic shell:
     *  stream carries no exit code; ok means the stream completed. */
    public static final class Result {
        public final boolean ok;
        public final int exit;
        public final String stdoutTail;
        public final long ms;
        public final String error;
        /** v1.27: this failure was a CONNECT failure (the ADB lane
         *  itself is down), as opposed to a stream failure on a live
         *  connection. execute() never retries connect failures. */
        public final boolean connectFailed;

        Result(boolean ok, String stdoutTail, long ms, String error) {
            this(ok, stdoutTail, ms, error, false);
        }

        Result(boolean ok, String stdoutTail, long ms, String error,
               boolean connectFailed) {
            this.ok = ok;
            this.exit = -1;
            this.stdoutTail = stdoutTail;
            this.ms = ms;
            this.error = error;
            this.connectFailed = connectFailed;
        }
    }

    // ---- fail-fast ADB health gate --------------------------------
    // v1.27 (docs/lag-diagnosis-2026-11-18.md) built this gate when
    // consumption dialed the discovered WI-FI address: off that
    // network the address was a blackhole and libadb's connect
    // burned ~130 s per attempt against it (2026-11-18: nav_open
    // 260 s wall). The gate answered "can a connect plausibly
    // succeed" with Wi-Fi state — and thereby made the whole lane
    // Wi-Fi-bound, stranding every shell template and self_update
    // staging whenever the phone was on cellular, even though the
    // connection itself is loopback to the phone's own adbd.
    //
    // v1.43 corrects the model: the endpoint's PORT is the only
    // network-shaped state, and the dial is 127.0.0.1. The gate now
    // refuses fast only when a connect genuinely cannot succeed —
    // no discovered port yet, or a connect failure inside the last
    // 60 s (the fail-fast against a dead port is kept). Wi-Fi state
    // is NOT a gate input anymore: a shell lane that reports down
    // on cellular is a defect, never an expected state. Null
    // return = plausibly ready (proceed to connect).

    public static String adbUnavailableReason(Context ctx) {
        try {
            if (isConnected(ctx)) return null;
            String ep = Store.get(ctx, Store.K_ADB_ENDPOINT, "").trim();
            if (endpointPort(ep) <= 0) {
                return "no discovered adb endpoint (wireless debugging"
                        + " off, or mDNS discovery has not landed yet)";
            }
            long failAt = Store.getLong(ctx, Store.K_ADB_CONNECT_FAIL_AT, 0);
            if (failAt > 0 && System.currentTimeMillis() - failAt < 60_000) {
                return "adb connect failed within the last 60s";
            }
            return null;
        } catch (Exception e) {
            return null; // never let the gate itself block the lane
        }
    }

    /** Report-grade readiness: connected now, or the gate is clean
     *  AND a connect succeeded within the last 15 minutes. */
    public static boolean adbReady(Context ctx) {
        try {
            if (isConnected(ctx)) return true;
            if (adbUnavailableReason(ctx) != null) return false;
            long okAt = Store.getLong(ctx, Store.K_ADB_CONNECT_OK_AT, 0);
            return okAt > 0 && System.currentTimeMillis() - okAt < 15 * 60_000;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Network transition (AdbBridge NetworkCallback, any transport
     * loss). v1.43: a NO-OP for lane health, deliberately. The lane
     * is a loopback connection to the phone's own adbd; a Wi-Fi or
     * cellular transition cannot kill a 127.0.0.1 socket, and
     * flagging the lane down on one was the v1.27 behavior that made
     * the lane read "wifi-bound" in every report off Wi-Fi. (The
     * one historical exception — a connection established via the
     * Wi-Fi host variant — dies with its socket if Wi-Fi drops;
     * isConnected() then reads false and the next execute()
     * reconnects loopback-first, which is the correct recovery.)
     * K_ADB_DOWN is never set anymore; the report field remains for
     * shape compatibility and reads false.
     */
    public static void onNetworkLost(Context ctx) {
        BridgeLog.log(ctx, "SHELL", "network lost: loopback lane is "
                + "network-independent; connection + health flags untouched");
    }

    /**
     * Execute one allowlisted argv. The argv is joined with single
     * spaces for the shell service — safe ONLY because ShellAllowlist
     * guarantees no arg contains whitespace or metacharacters. Never
     * call this with anything that did not pass the gate.
     */
    public static Result execute(Context ctx, String[] argv) {
        // v1.27 fail-fast gate: when the lane is provably down
        // (off Wi-Fi, stale endpoint, fresh connect failure), fail
        // in well under a second with the typed adb_unavailable
        // error instead of burning ~130 s per connect attempt
        // against a blackholed address (2026-11-18 incident).
        if (!isConnected(ctx)) {
            String why = adbUnavailableReason(ctx);
            if (why != null) {
                BridgeLog.log(ctx, "SHELL", "adb gate: " + why);
                return new Result(false, why, 0, "adb_unavailable");
            }
        }
        Result r = executeOnce(ctx, argv, false);
        if (r.ok) return r;
        if (r.connectFailed) {
            // v1.27: NO second pass on a connect failure — the
            // retry is what doubled 130 s into 260 s on 2026-11-18.
            return new Result(false, r.stdoutTail, r.ms, "adb_unavailable");
        }
        // v1.4.1: one clean retry on a fresh connection from the other
        // source address (loopback <-> Wi-Fi). Every allowlisted
        // template is idempotent (absolute sets and reads), so a retry
        // after an ambiguous transport failure cannot double-apply.
        // (Stream failures on a live connection only — see above.)
        BridgeLog.log(ctx, "SHELL", "execute retrying once on a fresh connection (alt host first)");
        reap(ctx);
        Result r2 = executeOnce(ctx, argv, true);
        if (!r2.ok && r2.connectFailed) {
            return new Result(false, r2.stdoutTail, r2.ms, "adb_unavailable");
        }
        return r2.ok ? r2 : r;
    }

    private static Result executeOnce(Context ctx, String[] argv, boolean altFirst) {
        long t0 = System.currentTimeMillis();
        if (!ensureConnected(ctx, altFirst)) {
            return new Result(false, "", System.currentTimeMillis() - t0,
                    "not connected", true);
        }
        String cmdline = String.join(" ", argv);
        Future<Result> fut = IO.submit(() -> {
            long s0 = System.currentTimeMillis();
            try {
                ShellManager m = manager(ctx);
                Log.i(DIAG, "opening stream shell:" + cmdline);
                try (AdbStream stream = m.openStream("shell:" + cmdline)) {
                    Log.i(DIAG, "stream open at +" + (System.currentTimeMillis() - s0) + "ms");
                    ByteArrayOutputStream out = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int n;
                    try {
                        while ((n = stream.read(buf, 0, buf.length)) != -1) {
                            if (out.size() < READ_CAP_BYTES) {
                                out.write(buf, 0, Math.min(n, READ_CAP_BYTES - out.size()));
                            }
                        }
                    } catch (IOException e) {
                        // v1.4.3 fix — libadb-android 3.1.0 end-of-stream
                        // race (diagnosed 2026-11-08, execution record
                        // (g)): adbd delivers the full output as WRTEs
                        // and then CLSEs the stream. The library's
                        // connection thread handles CLSE via
                        // notifyClose(true), which sets mIsClosed
                        // IMMEDIATELY when the read queue happens to be
                        // empty — including when the last payload is
                        // sitting in the reader's own buffer, not yet
                        // drained. AdbStream.read() then throws
                        // IOException("Stream closed.") (AdbStream.java:
                        // 176) on the read AFTER all bytes were
                        // delivered, instead of returning -1. Every
                        // execution therefore "failed" at ~50-95 ms
                        // with the full output already in hand (and
                        // discarded). A "Stream closed." throw while
                        // the connection itself is still alive can only
                        // be that remote-CLSE path (a dead connection
                        // flips isConnected() via cleanupStreams), so
                        // treat it as EOF. Any other IOException, or a
                        // dead connection, is a real failure.
                        if (!"Stream closed.".equals(e.getMessage()) || !m.isConnected()) {
                            throw e;
                        }
                        Log.i(DIAG, "end-of-stream via libadb race: treating"
                                + " 'Stream closed.' as EOF, bytes=" + out.size());
                    }
                    byte[] all = out.toByteArray();
                    int from = Math.max(0, all.length - TAIL_BYTES);
                    String tail = new String(all, from, all.length - from,
                            java.nio.charset.StandardCharsets.UTF_8);
                    return new Result(true, tail, System.currentTimeMillis() - s0, null);
                }
            } catch (Exception e) {
                Log.e(DIAG, "stream failed at +" + (System.currentTimeMillis() - s0)
                        + "ms: " + e.getClass().getSimpleName() + " " + e.getMessage(), e);
                reap(ctx);
                return new Result(false, "", System.currentTimeMillis() - s0,
                        e.getClass().getSimpleName() + " " + e.getMessage());
            }
        });
        try {
            return fut.get(EXEC_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            fut.cancel(true);
            reap(ctx);
            return new Result(false, "", System.currentTimeMillis() - t0,
                    "timeout after " + EXEC_TIMEOUT_MS + "ms");
        }
    }

    /** Drop the connection after a protocol error; next call rebuilds. */
    private static void reap(Context ctx) {
        // Log every reap with its call site. disconnect() closes
        // the socket, which is what adbd sees as the client vanishing
        // and what kills the library connection thread ("Socket
        // closed" System.err trace) — the ORDER of this line vs the
        // "stream failed" line above is the discriminator.
        Log.w(DIAG, "reap() called — disconnecting", new Throwable("reap call site"));
        synchronized (LOCK) {
            try {
                if (manager != null) manager.disconnect();
            } catch (Exception ignored) {}
        }
    }

    public static boolean isConnected(Context ctx) {
        try {
            return manager(ctx).isConnected();
        } catch (Exception e) {
            return false;
        }
    }

    public static void close(Context ctx) {
        synchronized (LOCK) {
            try {
                if (manager != null) {
                    manager.close();
                    manager = null;
                }
            } catch (Exception ignored) {}
        }
    }
}
