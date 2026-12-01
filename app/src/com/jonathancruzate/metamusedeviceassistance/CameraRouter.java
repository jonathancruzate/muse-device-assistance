package com.jonathancruzate.metamusedeviceassistance;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Size;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * CameraRouter — v1.38: executes the native `camera_status` /
 * `camera_snap` commands (gate: ShellAllowlist.checkCamera; record:
 * docs/v1.38-camera-snap-2026-11-29.md).
 *
 * What this is: ONE still JPEG per explicit command, captured
 * on-device with Camera2, uploaded to the box device relay through
 * CameraTransport (SHA-256 verified relay-side, one snap slot,
 * ref=camera/snap.bin). It exists so a Muse voice-mode call can
 * have eyes: the voice session is audio-only, so Muse fires
 * camera_snap, views the uploaded still, and speaks about it.
 *
 * What this is NOT, by design: no continuous streaming, no
 * background or silent capture loop. Every capture is one explicit
 * relay command, runs while the app process is in its normal
 * foreground-service life, and shows the system's normal camera
 * indicators (the platform privacy dot / camera-in-use indicator
 * fires for any Camera2 open). There is no API here that takes
 * more than one frame.
 *
 * Gate discipline (house pattern, screen/voice modules): the module
 * switch Store.K_CAMERA_ENABLED is Jonathan's alone. While it is
 * OFF, camera_snap refuses typed (camera_module_disabled) — the
 * capability does not exist. camera_status is exempt: it always
 * answers (switch + CAMERA permission state) and never captures.
 * The CAMERA runtime permission is Jonathan's grant (asked in-app
 * when he flips the switch); without it camera_snap refuses typed
 * camera_permission_not_granted. Phone profile only: TV and Duo
 * refuse typed profile_gated. A camera held by another app refuses
 * typed camera_busy (CameraAccessException ERROR_CAMERA_IN_USE /
 * ERROR_MAX_CAMERAS_IN_USE), never a crash, never a retry storm:
 * one command, one attempt.
 */
public final class CameraRouter {
    private CameraRouter() {}

    /** Upload cap: mirrors the files_get discipline (2.5 MB of JPEG
     *  keeps the base64 body inside the relay's 4 MB request cap). */
    static final int SNAP_MAX_BYTES = 2_500_000;
    /** Long-edge cap applied when the native JPEG exceeds the cap. */
    private static final int SNAP_MAX_DIM = 2560;
    private static final long OPEN_TIMEOUT_MS = 6_000;
    private static final long SESSION_TIMEOUT_MS = 6_000;
    private static final long IMAGE_TIMEOUT_MS = 10_000;
    /** AE/AWB settle time on the repeating request before the still. */
    private static final long SETTLE_MS = 800;

    // ---- entry point ----------------------------------------------------

    /**
     * ShellBridge entry point. facing is the gate's validated typed
     * value ("rear" default, or "front"); null for camera_status.
     */
    public static LoopbackAdb.Result execute(Context ctx, String op, String facing) {
        long t0 = System.currentTimeMillis();
        try {
            if ("camera_status".equals(op)) {
                return ok(statusText(ctx), t0);
            }
            if (!"camera_snap".equals(op)) {
                return refuse("unknown camera op", t0);
            }
            if (DeviceProfile.isTv(ctx) || DeviceProfile.isDuo(ctx)) {
                record(ctx, "profile_gated");
                return refuse("profile_gated: camera_snap is phone-only", t0);
            }
            if (!Store.getBool(ctx, Store.K_CAMERA_ENABLED, false)) {
                record(ctx, "camera_module_disabled");
                return refuse("camera_module_disabled", t0);
            }
            if (!permissionGranted(ctx)) {
                record(ctx, "camera_permission_not_granted");
                return refuse("camera_permission_not_granted", t0);
            }
            String lens = "front".equals(facing) ? "front" : "rear";
            return snap(ctx, lens, t0);
        } catch (Exception e) {
            BridgeLog.log(ctx, "CAMERA", op + " failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
            record(ctx, "camera_error:" + e.getClass().getSimpleName());
            return new LoopbackAdb.Result(false, "",
                    System.currentTimeMillis() - t0,
                    e.getClass().getSimpleName() + " " + e.getMessage());
        }
    }

    static boolean permissionGranted(Context ctx) {
        return ctx.checkSelfPermission(Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;
    }

    // ---- capture ----------------------------------------------------------

    private static LoopbackAdb.Result snap(Context ctx, String facing, long t0) {
        CameraManager cm = (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
        if (cm == null) {
            record(ctx, "camera_unavailable");
            return refuse("camera_unavailable", t0);
        }
        String cameraId;
        try {
            cameraId = pickCamera(cm, facing);
        } catch (Exception e) {
            record(ctx, "camera_unavailable");
            return refuse("camera_unavailable", t0);
        }
        if (cameraId == null) {
            record(ctx, "camera_unavailable:" + facing);
            return refuse("camera_unavailable: no " + facing + " camera", t0);
        }

        HandlerThread thread = new HandlerThread("camera-snap");
        thread.start();
        Handler handler = new Handler(thread.getLooper());
        CameraDevice device = null;
        CameraCaptureSession session = null;
        ImageReader reader = null;
        try {
            CameraCharacteristics chars = cm.getCameraCharacteristics(cameraId);
            StreamConfigurationMap map = chars.get(
                    CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            Size size = pickJpegSize(map);
            if (size == null) {
                record(ctx, "camera_unavailable");
                return refuse("camera_unavailable: no JPEG size", t0);
            }
            reader = ImageReader.newInstance(
                    size.getWidth(), size.getHeight(), ImageFormat.JPEG, 2);
            final CountDownLatch imageLatch = new CountDownLatch(1);
            final AtomicReference<byte[]> imageBytes = new AtomicReference<>();
            reader.setOnImageAvailableListener(r -> {
                try (Image img = r.acquireLatestImage()) {
                    if (img != null) {
                        ByteBuffer buf = img.getPlanes()[0].getBuffer();
                        byte[] b = new byte[buf.remaining()];
                        buf.get(b);
                        imageBytes.set(b);
                    }
                } catch (Exception ignored) {}
                imageLatch.countDown();
            }, handler);

            // Open the camera. ERROR_CAMERA_IN_USE /
            // ERROR_MAX_CAMERAS_IN_USE surface via onError or as a
            // CameraAccessException from openCamera itself; both map
            // to the typed camera_busy refusal.
            final CountDownLatch openLatch = new CountDownLatch(1);
            final AtomicReference<CameraDevice> opened = new AtomicReference<>();
            final AtomicReference<Integer> openError = new AtomicReference<>(0);
            cm.openCamera(cameraId, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice d) {
                    opened.set(d);
                    openLatch.countDown();
                }
                @Override public void onDisconnected(CameraDevice d) {
                    d.close();
                    openLatch.countDown();
                }
                @Override public void onError(CameraDevice d, int error) {
                    openError.set(error);
                    d.close();
                    openLatch.countDown();
                }
            }, handler);
            if (!openLatch.await(OPEN_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                record(ctx, "camera_open_timeout");
                return refuse("camera_open_timeout", t0);
            }
            if (openError.get() != 0 || opened.get() == null) {
                int err = openError.get();
                if (err == CameraDevice.StateCallback.ERROR_CAMERA_IN_USE
                        || err == CameraDevice.StateCallback.ERROR_MAX_CAMERAS_IN_USE) {
                    record(ctx, "camera_busy");
                    return refuse("camera_busy", t0);
                }
                record(ctx, "camera_open_failed:" + err);
                return refuse("camera_open_failed:" + err, t0);
            }
            device = opened.get();

            // Session with ONLY the ImageReader surface (no preview:
            // this is a still capture, and the system's camera-in-use
            // indicator still fires for the open device).
            final CountDownLatch sessionLatch = new CountDownLatch(1);
            final AtomicReference<CameraCaptureSession> sess = new AtomicReference<>();
            final AtomicReference<Integer> sessionError = new AtomicReference<>(0);
            device.createCaptureSession(
                    Collections.singletonList(reader.getSurface()),
                    new CameraCaptureSession.StateCallback() {
                        @Override public void onConfigured(CameraCaptureSession s) {
                            sess.set(s);
                            sessionLatch.countDown();
                        }
                        @Override public void onConfigureFailed(CameraCaptureSession s) {
                            sessionError.set(1);
                            sessionLatch.countDown();
                        }
                    }, handler);
            if (!sessionLatch.await(SESSION_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    || sess.get() == null) {
                record(ctx, "camera_session_failed");
                return refuse("camera_session_failed", t0);
            }
            session = sess.get();

            // Let AE/AWB converge on a repeating request, then fire
            // the one still capture this command exists for.
            CaptureRequest.Builder warm = device.createCaptureRequest(
                    CameraDevice.TEMPLATE_PREVIEW);
            warm.addTarget(reader.getSurface());
            warm.set(CaptureRequest.CONTROL_MODE,
                    CaptureRequest.CONTROL_MODE_AUTO);
            session.setRepeatingRequest(warm.build(), null, handler);
            Thread.sleep(SETTLE_MS);

            CaptureRequest.Builder shot = device.createCaptureRequest(
                    CameraDevice.TEMPLATE_STILL_CAPTURE);
            shot.addTarget(reader.getSurface());
            shot.set(CaptureRequest.CONTROL_MODE,
                    CaptureRequest.CONTROL_MODE_AUTO);
            shot.set(CaptureRequest.JPEG_QUALITY, (byte) 92);
            session.capture(shot.build(), null, handler);

            if (!imageLatch.await(IMAGE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                    || imageBytes.get() == null) {
                record(ctx, "camera_capture_timeout");
                return refuse("camera_capture_timeout", t0);
            }
            byte[] jpeg = fitToCap(imageBytes.get());
            if (jpeg == null) {
                record(ctx, "camera_encode_failed");
                return refuse("camera_encode_failed", t0);
            }
            String sha = sha256Hex(jpeg);
            long now = System.currentTimeMillis();
            Store.put(ctx, Store.K_CAMERA_LAST_SNAP_AT, now);
            Store.put(ctx, Store.K_CAMERA_LAST_SHA, sha);
            JSONObject up = CameraTransport.postSnap(ctx, facing, jpeg.length, sha, jpeg);
            boolean uploaded = up != null;
            String ref = uploaded ? "camera/snap.bin" : "";
            String id = uploaded ? up.optString("id", "") : "";
            record(ctx, uploaded ? "ok " + facing : "captured_upload_failed " + facing);
            BridgeLog.log(ctx, "CAMERA", "snap " + facing + " "
                    + size.getWidth() + "x" + size.getHeight() + " bytes="
                    + jpeg.length + " sha256=" + sha + " uploaded=" + uploaded);
            return ok("snap facing=" + facing
                    + " size=" + size.getWidth() + "x" + size.getHeight()
                    + " bytes=" + jpeg.length
                    + " sha256=" + sha
                    + " uploaded=" + uploaded
                    + (uploaded ? " ref=" + ref + " id=" + id : ""), t0);
        } catch (CameraAccessException e) {
            if (e.getReason() == CameraAccessException.CAMERA_IN_USE
                    || e.getReason() == CameraAccessException.MAX_CAMERAS_IN_USE) {
                record(ctx, "camera_busy");
                return refuse("camera_busy", t0);
            }
            record(ctx, "camera_access_failed:" + e.getReason());
            return refuse("camera_access_failed:" + e.getReason(), t0);
        } catch (Exception e) {
            BridgeLog.log(ctx, "CAMERA", "snap failed: "
                    + e.getClass().getSimpleName() + " " + e.getMessage());
            record(ctx, "camera_error:" + e.getClass().getSimpleName());
            return refuse("camera_error:" + e.getClass().getSimpleName(), t0);
        } finally {
            try { if (session != null) session.close(); } catch (Exception ignored) {}
            try { if (device != null) device.close(); } catch (Exception ignored) {}
            try { if (reader != null) reader.close(); } catch (Exception ignored) {}
            thread.quitSafely();
        }
    }

    private static String pickCamera(CameraManager cm, String facing) throws Exception {
        int want = "front".equals(facing)
                ? CameraCharacteristics.LENS_FACING_FRONT
                : CameraCharacteristics.LENS_FACING_BACK;
        String fallback = null;
        for (String id : cm.getCameraIdList()) {
            Integer f = cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.LENS_FACING);
            if (f != null && f == want) return id;
            if (fallback == null) fallback = id;
        }
        return null;
    }

    /** Largest supported JPEG size, capped at ~12 MP to bound the
     *  encode/upload cost of a single snapshot. */
    private static Size pickJpegSize(StreamConfigurationMap map) {
        if (map == null) return null;
        Size best = null;
        long bestArea = 0;
        for (Size s : map.getOutputSizes(ImageFormat.JPEG)) {
            long area = (long) s.getWidth() * s.getHeight();
            if (area > 12_500_000L) continue;
            if (area > bestArea) {
                bestArea = area;
                best = s;
            }
        }
        if (best == null) {
            for (Size s : map.getOutputSizes(ImageFormat.JPEG)) {
                long area = (long) s.getWidth() * s.getHeight();
                if (area > bestArea) {
                    bestArea = area;
                    best = s;
                }
            }
        }
        return best;
    }

    /** Return the JPEG as-is when under the cap; otherwise decode,
     *  downscale to SNAP_MAX_DIM long edge, and re-encode at falling
     *  quality until it fits. Null when even that fails. */
    private static byte[] fitToCap(byte[] jpeg) {
        if (jpeg.length <= SNAP_MAX_BYTES) return jpeg;
        try {
            Bitmap bmp = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
            if (bmp == null) return null;
            int w = bmp.getWidth(), h = bmp.getHeight();
            int max = Math.max(w, h);
            if (max > SNAP_MAX_DIM) {
                float scale = (float) SNAP_MAX_DIM / max;
                bmp = Bitmap.createScaledBitmap(bmp,
                        Math.round(w * scale), Math.round(h * scale), true);
            }
            for (int q = 90; q >= 55; q -= 15) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                bmp.compress(Bitmap.CompressFormat.JPEG, q, out);
                byte[] b = out.toByteArray();
                if (b.length <= SNAP_MAX_BYTES) return b;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    static String sha256Hex(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        return WearProtocol.toHex(md.digest(data));
    }

    // ---- state / reporting ---------------------------------------------------

    private static void record(Context ctx, String status) {
        Store.put(ctx, Store.K_CAMERA_LAST_STATUS, status);
    }

    public static String statusText(Context ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("enabled=").append(Store.getBool(ctx, Store.K_CAMERA_ENABLED, false));
        sb.append(" permission_granted=").append(permissionGranted(ctx));
        if (DeviceProfile.isTv(ctx)) sb.append(" tv_profile=true");
        if (DeviceProfile.isDuo(ctx)) sb.append(" duo_profile=true");
        long at = Store.getLong(ctx, Store.K_CAMERA_LAST_SNAP_AT, 0);
        if (at > 0) sb.append(" last_snap_at=").append(at);
        String st = Store.get(ctx, Store.K_CAMERA_LAST_STATUS, "");
        if (st != null && !st.isEmpty()) sb.append(" last_status=").append(st);
        String sha = Store.get(ctx, Store.K_CAMERA_LAST_SHA, "");
        if (sha != null && !sha.isEmpty()) sb.append(" last_sha256=").append(sha);
        return sb.toString();
    }

    /** Report object: state only — never image data, never the secret. */
    public static JSONObject snapshot(Context ctx) {
        JSONObject o = new JSONObject();
        try {
            o.put("enabled", Store.getBool(ctx, Store.K_CAMERA_ENABLED, false));
            o.put("permission_granted", permissionGranted(ctx));
            o.put("last_snap_at", Store.getLong(ctx, Store.K_CAMERA_LAST_SNAP_AT, 0));
            o.put("last_status", Store.get(ctx, Store.K_CAMERA_LAST_STATUS, ""));
            o.put("last_sha256", Store.get(ctx, Store.K_CAMERA_LAST_SHA, ""));
        } catch (Exception ignored) {}
        return o;
    }

    /** UI text for MainActivity's Camera section. */
    public static String uiState(Context ctx) {
        StringBuilder sb = new StringBuilder();
        sb.append("Module enabled: ")
          .append(Store.getBool(ctx, Store.K_CAMERA_ENABLED, false)).append('\n');
        sb.append("Camera permission: ")
          .append(permissionGranted(ctx) ? "GRANTED" : "not granted")
          .append(" (asked when the module is switched on)\n");
        long at = Store.getLong(ctx, Store.K_CAMERA_LAST_SNAP_AT, 0);
        if (at > 0) {
            sb.append("Last snapshot: ")
              .append(new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
                      .format(new java.util.Date(at))).append('\n');
        }
        String st = Store.get(ctx, Store.K_CAMERA_LAST_STATUS, "");
        if (st != null && !st.isEmpty()) sb.append("Last status: ").append(st).append('\n');
        return sb.toString();
    }

    private static LoopbackAdb.Result ok(String out, long t0) {
        return new LoopbackAdb.Result(true, out, System.currentTimeMillis() - t0, null);
    }

    private static LoopbackAdb.Result refuse(String why, long t0) {
        return new LoopbackAdb.Result(false, "", System.currentTimeMillis() - t0, why);
    }
}
