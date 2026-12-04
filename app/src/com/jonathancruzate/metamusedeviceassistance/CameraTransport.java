package com.jonathancruzate.metamusedeviceassistance;

import android.content.Context;
import android.util.Base64;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * CameraTransport: the v1.38 camera_snap upload lane to the app's
 * configured base (the box device relay; the same Store base +
 * secret as RelayClient, ScreenTransport and FileFetchTransport,
 * entered on-device, never hardcoded, never logged).
 *
 * Route (relay addition, docs/v1.38-camera-snap-2026-11-29.md):
 *   POST {base}/camera/snap  <- {facing, size, sha256, ts, data_b64}
 * The relay verifies the SHA-256 against the decoded bytes and the
 * JPEG magic bytes, stores the binary beside its JSON store under
 * one snap slot, and answers {ok, id, sha256, bytes}; Muse pulls
 * the image from GET {base}/camera/snap.bin (meta at
 * /camera/snap-meta). The payload rides base64-in-JSON because the
 * relay's plumbing is JSON-shaped end to end; the size cap lives in
 * CameraRouter.SNAP_MAX_BYTES so the encoded body always fits the
 * relay's 4 MB request cap.
 *
 * All calls are blocking: callers run on the bridge command thread,
 * never the UI thread. The read timeout is generous because a
 * near-cap payload on cellular uploads slowly; a failure is a typed
 * uploaded=false in the command result, never a silent retry.
 */
public final class CameraTransport {
    private CameraTransport() {}

    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 60_000;

    /**
     * Upload one captured JPEG. Returns the relay's parsed response
     * ({ok, id, sha256, bytes}) only on HTTP 2xx with ok:true in the
     * body; null on any failure.
     */
    public static JSONObject postSnap(Context ctx, String facing, long size,
                                      String sha256, byte[] data) {
        if (!Store.relayConfigured(ctx) || data == null || data.length == 0) {
            return null;
        }
        try {
            JSONObject body = new JSONObject();
            body.put("facing", facing);
            body.put("size", size);
            body.put("sha256", sha256);
            body.put("ts", System.currentTimeMillis());
            body.put("data_b64", Base64.encodeToString(data, Base64.NO_WRAP));
            return post(ctx, "/camera/snap", body);
        } catch (Exception e) {
            BridgeLog.log(ctx, "CAMERA", "snap POST failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
            return null;
        }
    }

    /** Shared POST helper: parsed response body on 2xx, else null. */
    private static JSONObject post(Context ctx, String path, JSONObject body)
            throws Exception {
        String base = Store.get(ctx, Store.K_BASE_URL, "").trim();
        String secret = Store.get(ctx, Store.K_SECRET, "").trim();
        URL url = new URL(base + path + "?secret="
                + URLEncoder.encode(secret, "UTF-8")
                + DeviceProfile.deviceQuery(ctx));
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setConnectTimeout(CONNECT_TIMEOUT_MS);
        c.setReadTimeout(READ_TIMEOUT_MS);
        c.setRequestMethod("POST");
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("User-Agent", "MuseDeviceAssistance/1.40");
        c.setDoOutput(true);
        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = c.getOutputStream()) {
            os.write(payload);
        }
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) {
            BridgeLog.log(ctx, "CAMERA", "snap POST -> HTTP " + code);
            return null;
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                c.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
        }
        JSONObject out = new JSONObject(sb.toString());
        return out.optBoolean("ok", false) ? out : null;
    }
}
