package com.jonathancruzate.metamusedeviceassistance;

import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * The command channel to Muse's own box device relay — no
 * third-party relay, no MacroDroid cloud, no FCM (investigation
 * report §4.3). Renamed from WorkerClient in v1.39: the mode-sync
 * Cloudflare Worker this class originally spoke to was retired
 * 2026-11-29 and the app has been relay-only since the v1.9 cut.
 *
 * Protocol (documented in the project README):
 *   GET  {base}/mode-state?secret={secret}
 *        -> {"desired":{"mode":"home","seq":139,...}, ...}   (existing
 *           relay shape; only "desired" is consumed)
 *   POST {base}/phone-bridge/report?secret={secret}&device={id}
 *        <- {"device":"phone-<8hex>","model":"SM-...","kind":"report","observed":{...},
 *            "status":{...},"verdict":"in_sync|drift|unknown",
 *            "ack": true only when observed == desired}
 *
 * The secret is entered on-device in the setup screen and stored only in
 * this app's private preferences. It is NEVER hardcoded in this source
 * and never written to the log. Since v1.9 the stored base + secret can
 * also be replaced by a "transport" directive in a mode-state response
 * (the local-relay migration; see handleTransportDirective below).
 */
public final class RelayClient {
    private RelayClient() {}

    /** Fetch desired state; stores it in Store. Returns true on success. */
    public static boolean fetchDesired(Context ctx) {
        // TV profile: house-mode desired state is a phone surface.
        // A Shield instance must never consume or echo it.
        if (DeviceProfile.isTv(ctx)) return false;
        // Duo profile (v1.26): same gate — a Duo instance must
        // never consume the phone's house-mode desired either, and
        // (consequence, by design) never receives a transport
        // directive; its relay base is the one entered in setup.
        if (DeviceProfile.isDuo(ctx)) return false;
        if (!Store.relayConfigured(ctx)) return false;
        String base = Store.get(ctx, Store.K_BASE_URL, "").trim();
        String secret = Store.get(ctx, Store.K_SECRET, "").trim();
        try {
            URL url = new URL(base + "/mode-state?secret="
                    + URLEncoder.encode(secret, "UTF-8")
                    + DeviceProfile.deviceQuery(ctx));
            HttpURLConnection c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", "MuseDeviceAssistance/1.40");
            int code = c.getResponseCode();
            if (code != 200) {
                BridgeLog.log(ctx, "RELAY", "mode-state GET -> HTTP " + code);
                return false;
            }
            String body = readAll(c.getInputStream());
            JSONObject root = new JSONObject(body);
            // v1.12: process a "transport" directive FIRST, independent
            // of the desired gate below. §14 (2026-11-10): a mode-state
            // response whose KV-backed desired reads back null stranded
            // the directive riding the same body, because the desired
            // gate returned before the directive was ever reached. The
            // directive is valid on its own (it is probed before it is
            // taken, inside the handler); desired parsing below is
            // otherwise unchanged.
            handleTransportDirective(ctx, root, base, secret);
            JSONObject desired = root.optJSONObject("desired");
            if (desired == null) {
                BridgeLog.log(ctx, "RELAY", "mode-state response had no desired object");
                return false;
            }
            String mode = desired.optString("mode", "");
            long seq = desired.optLong("seq", -1);
            String prevMode = Store.get(ctx, Store.K_DESIRED_MODE, "");
            long prevSeq = Store.getLong(ctx, Store.K_DESIRED_SEQ, -1);
            Store.put(ctx, Store.K_DESIRED_MODE, mode);
            Store.put(ctx, Store.K_DESIRED_SEQ, seq);
            Store.put(ctx, Store.K_DESIRED_AT, System.currentTimeMillis());
            if (!mode.equals(prevMode) || seq != prevSeq) {
                BridgeLog.log(ctx, "RELAY", "desired updated: mode=" + mode + " seq=" + seq);
            }
            // The v1.9 transport directive was already processed
            // above, before the desired gate (v1.12) — the desired
            // payload just stored stays valid either way: a directive
            // rides the OLD base's response and the new base is
            // seeded with the same desired state.
            return true;
        } catch (Exception e) {
            BridgeLog.log(ctx, "RELAY", "mode-state GET failed: " + e.getClass().getSimpleName()
                    + " " + e.getMessage());
            return false;
        }
    }

    /**
     * Post a state report. The ack field is the verified-ack contract:
     * true ONLY when the reconciler's verdict is in_sync, i.e. observed
     * ground truth matches desired. Drift and unknown are reported as
     * such — this is the structural fix for MacroDroid's unconditional
     * acks.
     */
    public static boolean postReport(Context ctx, String kind) {
        if (!Store.relayConfigured(ctx)) return false;
        String base = Store.get(ctx, Store.K_BASE_URL, "").trim();
        String secret = Store.get(ctx, Store.K_SECRET, "").trim();
        try {
            boolean tv = DeviceProfile.isTv(ctx);
            // v1.26: the Duo profile gates the Samsung surfaces
            // exactly like TV (no Modes app exists on the GSI).
            boolean duo = DeviceProfile.isDuo(ctx);
            boolean nonPhone = tv || duo;
            JSONObject body = new JSONObject();
            body.put("device", DeviceProfile.deviceId(ctx));
            // v1.41: top-level model so a report is attributable to the
            // physical device (e.g. SM-F971U1) even without status.
            body.put("model", android.os.Build.MODEL);
            body.put("profile", DeviceProfile.profileName(ctx));
            body.put("kind", kind);
            body.put("ts", System.currentTimeMillis());

            JSONObject observed = new JSONObject();
            if (nonPhone) {
                // TV profile: Samsung mode ground truth is gated off.
                observed.put("mode", "");
                observed.put("raw_mode", "");
                observed.put("running", "");
                observed.put("at", 0);
                observed.put("parse_ok", false);
            } else {
                observed.put("mode", Reconciler.resolveObservedMode(
                        Store.get(ctx, Store.K_GT_MODE, ""), Store.get(ctx, Store.K_GT_RUNNING, "")));
                observed.put("raw_mode", Store.get(ctx, Store.K_GT_MODE, ""));
                observed.put("running", Store.get(ctx, Store.K_GT_RUNNING, ""));
                observed.put("at", Store.getLong(ctx, Store.K_GT_AT, 0));
                observed.put("parse_ok", Store.getBool(ctx, Store.K_GT_PARSE_OK, false));
                // v1.48: which ground-truth source produced this
                // (census|dump) + the last census-vs-dump shadow
                // comparison, so parity is visible server-side.
                observed.put("source", Store.get(ctx, Store.K_GT_SOURCE, ""));
                observed.put("shadow", Store.get(ctx, Store.K_GT_SHADOW, ""));
            }
            body.put("observed", observed);

            JSONObject desired = new JSONObject();
            desired.put("mode", nonPhone ? "" : Store.get(ctx, Store.K_DESIRED_MODE, ""));
            desired.put("seq", nonPhone ? -1 : Store.getLong(ctx, Store.K_DESIRED_SEQ, -1));
            body.put("desired", desired);

            // On TV/Duo there is no reconciler verdict: never claim an ack.
            String verdict = nonPhone ? "unknown" : Store.get(ctx, Store.K_VERDICT, "unknown");
            body.put("verdict", verdict);
            body.put("ack", !nonPhone && "in_sync".equals(verdict));
            body.put("plan", tv ? "tv profile: phone surfaces gated off"
                    : duo ? "duo profile: phone surfaces gated off"
                    : Store.get(ctx, Store.K_PLAN, ""));
            body.put("status", StatusProducer.produce(ctx));
            // v1.6: Jonathan's per-channel push toggles + last push /
            // last error, so Muse can see the state he set (design §4).
            // On TV/Duo every channel reports on=false (profile gate).
            body.put("push_channels", PushChannels.snapshot(ctx));
            // v1.13: Muse Wear Installer routing — the last
            // wear_install_face job's stage (phone only: the watch
            // pairs with the phone, never the TV or Duo profiles).
            if (!nonPhone) body.put("wear_install", WearInstallRouter.snapshot(ctx));
            body.put("adb", AdbBridge.snapshot(ctx));
            body.put("tailscale", TailscaleGuard.snapshot(ctx));
            body.put("shell_bridge", ShellBridge.snapshot(ctx));
            // v1.20: Muse Launcher Pack local channel state
            // (paired / counts / last) — never the token.
            if (!nonPhone) body.put("local_channel", LocalChannel.snapshot(ctx));
            // v1.26/v1.31.0: Duo companion state — Duo only.
            // Since the extraction this is the Duo Companion
            // plugin's snapshot, passed through by DuoRouter
            // (cached; plugin_present=false when absent).
            if (duo) body.put("duo", DuoRouter.snapshot(ctx));
            // v1.30: voicemail module state, phone only (enabled,
            // role_held, last export bookkeeping; no content).
            if (!nonPhone) body.put("voicemail", VoicemailModule.snapshot(ctx));
            // v1.35: routine_fire registry state (linked names +
            // last fire attempt), phone only: TV/Duo gate the
            // module off entirely.
            if (!nonPhone) body.put("routine_fire", RoutineFirer.snapshot(ctx));
            // v1.40: live actuation state (armed, per-mode linked
            // names, the latest decision, the last reconciler fire
            // with its verified outcome, capped history), phone
            // only. The relay sanitizer whitelists this shape.
            if (!nonPhone) body.put("actuation", Actuation.snapshot(ctx));

            URL url = new URL(base + "/phone-bridge/report?secret="
                    + URLEncoder.encode(secret, "UTF-8")
                    + DeviceProfile.deviceQuery(ctx));
            HttpURLConnection c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("User-Agent", "MuseDeviceAssistance/1.40");
            c.setDoOutput(true);
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = c.getOutputStream()) {
                os.write(payload);
            }
            int code = c.getResponseCode();
            Store.put(ctx, Store.K_LAST_REPORT_AT, System.currentTimeMillis());
            Store.put(ctx, Store.K_LAST_REPORT_CODE, code);
            BridgeLog.log(ctx, "RELAY", "report (" + kind + ", verdict=" + verdict
                    + ") -> HTTP " + code);
            return code >= 200 && code < 300;
        } catch (Exception e) {
            BridgeLog.log(ctx, "RELAY", "report POST failed: " + e.getClass().getSimpleName()
                    + " " + e.getMessage());
            return false;
        }
    }

    // ---- v1.9 transport migration ---------------------------------------
    // The mode-state response may carry a top-level "transport" object
    // {"base": "...", "secret": "..."} — emitted by the Relay only
    // during the migration window — directing the app to a new base
    // (the local relay) with NO on-device step. The switch is probed
    // before it is taken, the previous base/secret are kept in Store
    // for the 24 h probation fallback (BridgeService), and neither
    // secret value is ever logged.

    /**
     * Handle a transport directive riding a successful mode-state
     * response. No-ops when the directive is absent or already points
     * at the current base.
     */
    private static void handleTransportDirective(Context ctx, JSONObject root,
                                                 String currentBase, String currentSecret) {
        JSONObject t = root.optJSONObject("transport");
        if (t == null) return;
        String newBase = t.optString("base", "").trim();
        String newSecret = t.optString("secret", "").trim();
        // v1.42: a directive naming the SAME base with a DIFFERENT
        // secret is a secret rotation over the authenticated channel
        // (the enrollment/self-heal path: the server hands a device
        // that authenticated with a legacy per-device secret the
        // current secret, no on-device step). Only a directive that
        // changes nothing is a no-op.
        if (newBase.equals(currentBase) && newSecret.equals(currentSecret)) return;
        if (newBase.isEmpty()
                || !(newBase.startsWith("http://100.") || newBase.startsWith("https://"))
                || newSecret.length() < 16) {
            BridgeLog.log(ctx, "TRANSPORT", "TRANSPORT directive invalid, ignored");
            return;
        }
        // Probe BEFORE switching: the new base must answer mode-state
        // with HTTP 200 and a parseable body carrying "desired". On
        // failure stay put — the next cycle's fetchDesired sees the
        // directive again naturally, so there is no retry storm.
        if (!probeModeState(ctx, newBase, newSecret)) {
            BridgeLog.log(ctx, "TRANSPORT", "TRANSPORT probe failed, staying on current base");
            return;
        }
        long now = System.currentTimeMillis();
        Store.put(ctx, Store.K_BASE_URL_PREV, currentBase);
        Store.put(ctx, Store.K_SECRET_PREV, currentSecret);
        Store.put(ctx, Store.K_BASE_URL, newBase);
        Store.put(ctx, Store.K_SECRET, newSecret);
        Store.put(ctx, Store.K_TRANSPORT_SWITCHED_AT, now);
        Store.put(ctx, Store.K_TRANSPORT_PROBATION_UNTIL, now + 24L * 60 * 60 * 1000);
        BridgeLog.log(ctx, "TRANSPORT", "TRANSPORT switched to local relay base " + newBase);
    }

    /**
     * Probation fallback, called by BridgeService once per cycle when
     * BOTH the desired fetch and the report attempt failed against the
     * current base. While probation runs and a previous base is stored,
     * probe the previous base once; on HTTP 200 restore it and end
     * probation (the PREV values themselves are kept). Returns true
     * when a revert happened. After probation expiry this never probes
     * and never reverts — the prev values remain stored but inert.
     */
    public static boolean maybeRevertTransport(Context ctx) {
        long until = Store.getLong(ctx, Store.K_TRANSPORT_PROBATION_UNTIL, 0);
        if (until <= 0 || System.currentTimeMillis() >= until) return false;
        String prevBase = Store.get(ctx, Store.K_BASE_URL_PREV, "").trim();
        String prevSecret = Store.get(ctx, Store.K_SECRET_PREV, "").trim();
        if (prevBase.isEmpty() || prevSecret.isEmpty()) return false;
        if (!probeModeState(ctx, prevBase, prevSecret)) return false;
        Store.put(ctx, Store.K_BASE_URL, prevBase);
        Store.put(ctx, Store.K_SECRET, prevSecret);
        Store.put(ctx, Store.K_TRANSPORT_SWITCHED_AT, 0L);
        Store.put(ctx, Store.K_TRANSPORT_PROBATION_UNTIL, 0L);
        BridgeLog.log(ctx, "TRANSPORT", "TRANSPORT reverted to previous base (local relay unreachable)");
        return true;
    }

    /** GET {base}/mode-state with the given secret; true only on HTTP 200 + a body carrying "desired". */
    private static boolean probeModeState(Context ctx, String base, String secret) {
        try {
            URL url = new URL(base + "/mode-state?secret="
                    + URLEncoder.encode(secret, "UTF-8")
                    + DeviceProfile.deviceQuery(ctx));
            HttpURLConnection c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", "MuseDeviceAssistance/1.40");
            if (c.getResponseCode() != 200) return false;
            JSONObject root = new JSONObject(readAll(c.getInputStream()));
            return root.optJSONObject("desired") != null;
        } catch (Exception e) {
            return false;
        }
    }

    // ---- v1.4 loopback shell bridge channel ------------------------------
    //   GET  {base}/phone-bridge/commands?secret={secret}
    //        -> {"command": {"id","template","args":[...],"expires_at"}}
    //           (a bare command object, or {"commands":[...]}, are also
    //           accepted; no command -> empty/null body or {"command":null})
    //   POST {base}/phone-bridge/command-result?secret={secret}
    //        <- {"device":"phone-<8hex>","id","ok","stdout_tail","ms","error"}
    // (v1.41: the device id is per-instance, DeviceProfile.deviceId;
    // the /phone-bridge/ path segment is only the route name.)
    // The Relay is a transport only: ShellAllowlist gates every command
    // on-device, and the Relay cannot widen the allowlist.

    /** One structured command pulled from the Relay. */
    public static final class Command {
        public final String id;
        public final String template;
        public final java.util.List<String> args;
        public final long expiresAtMs;

        Command(String id, String template, java.util.List<String> args, long expiresAtMs) {
            this.id = id;
            this.template = template;
            this.args = args;
            this.expiresAtMs = expiresAtMs;
        }
    }

    /** Fetch at most one pending command; null when none / endpoint absent. */
    public static Command fetchCommand(Context ctx) {
        if (!Store.relayConfigured(ctx)) return null;
        String base = Store.get(ctx, Store.K_BASE_URL, "").trim();
        String secret = Store.get(ctx, Store.K_SECRET, "").trim();
        try {
            URL url = new URL(base + "/phone-bridge/commands?secret="
                    + URLEncoder.encode(secret, "UTF-8")
                    + "&device=" + URLEncoder.encode(DeviceProfile.deviceId(ctx), "UTF-8"));
            HttpURLConnection c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", "MuseDeviceAssistance/1.40");
            int code = c.getResponseCode();
            if (code == 404 || code == 204) return null; // channel not deployed yet
            if (code != 200) {
                BridgeLog.log(ctx, "SHELL", "commands GET -> HTTP " + code);
                return null;
            }
            String body = readAll(c.getInputStream());
            if (body == null || body.trim().isEmpty()) return null;
            JSONObject root = new JSONObject(body);
            JSONObject cmdObj = root.optJSONObject("command");
            if (cmdObj == null && root.optJSONArray("commands") != null
                    && root.optJSONArray("commands").length() > 0) {
                cmdObj = root.optJSONArray("commands").optJSONObject(0);
            }
            if (cmdObj == null && root.has("template")) cmdObj = root;
            if (cmdObj == null) return null;
            String id = cmdObj.optString("id", "");
            String template = cmdObj.optString("template", "");
            if (id.isEmpty() || template.isEmpty()) return null;
            java.util.List<String> args = new java.util.ArrayList<>();
            org.json.JSONArray arr = cmdObj.optJSONArray("args");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) args.add(arr.optString(i, ""));
            }
            long expires = cmdObj.optLong("expires_at", 0);
            return new Command(id, template, args, expires);
        } catch (Exception e) {
            BridgeLog.log(ctx, "SHELL", "commands GET failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
            return null;
        }
    }

    /** Post one command's result back over the same channel. */
    public static boolean postCommandResult(Context ctx, String id, boolean ok,
                                            String stdoutTail, long ms, String error) {
        if (!Store.relayConfigured(ctx)) return false;
        String base = Store.get(ctx, Store.K_BASE_URL, "").trim();
        String secret = Store.get(ctx, Store.K_SECRET, "").trim();
        try {
            JSONObject body = new JSONObject();
            body.put("device", DeviceProfile.deviceId(ctx));
            body.put("id", id);
            body.put("ok", ok);
            body.put("stdout_tail", stdoutTail != null ? stdoutTail : "");
            body.put("ms", ms);
            if (error != null) body.put("error", error);
            URL url = new URL(base + "/phone-bridge/command-result?secret="
                    + URLEncoder.encode(secret, "UTF-8")
                    + "&device=" + URLEncoder.encode(DeviceProfile.deviceId(ctx), "UTF-8"));
            HttpURLConnection c = (HttpURLConnection) url.openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("User-Agent", "MuseDeviceAssistance/1.40");
            c.setDoOutput(true);
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = c.getOutputStream()) {
                os.write(payload);
            }
            int code = c.getResponseCode();
            BridgeLog.log(ctx, "SHELL", "command-result " + id + " ok=" + ok
                    + " -> HTTP " + code);
            return code >= 200 && code < 300;
        } catch (Exception e) {
            BridgeLog.log(ctx, "SHELL", "command-result POST failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
            return false;
        }
    }

    private static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
        }
        return sb.toString();
    }
}
