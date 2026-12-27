package com.a21s.camtest48;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/** One-shot probe: asks the HAL (via a plain Camera2 app) for an
 *  8000x6000 JPEG stream on the back main camera and reports whether
 *  session configuration + capture succeed or are rejected. */
public class MainActivity extends Activity {
    private static final String TAG = "Cam48Test";
    private static final int REQ_CAM = 7;
    private TextView status;
    private Handler bg;
    private HandlerThread thread;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile long dsDeviceInfoToUse = Long.MIN_VALUE;
    private volatile boolean gotDeviceInfo = false;
    private final java.util.concurrent.atomic.AtomicInteger resultLogCount = new java.util.concurrent.atomic.AtomicInteger(0);

    private void log(String msg) {
        Log.i(TAG, msg);
        runOnUiThread(() -> {
            if (status != null) status.setText(status.getText() + "\n" + msg);
        });
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        status = findViewById(R.id.status);
        thread = new HandlerThread("cam48");
        thread.start();
        bg = new Handler(thread.getLooper());
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAM);
        } else {
            bg.post(this::runTest);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] grants) {
        super.onRequestPermissionsResult(code, perms, grants);
        if (code == REQ_CAM && grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) {
            bg.post(this::runTest);
        } else {
            log("CAMERA permission denied");
        }
    }

    private boolean noKeys = false;

    private <T> void setVendor(CaptureRequest.Builder rb, String name, Class<T> type, T value) {
        if (noKeys) { log("vendor SKIPPED (nokeys): " + name); return; }
        try {
            CaptureRequest.Key<T> key = new CaptureRequest.Key<>(name, type);
            rb.set(key, value);
            log("vendor set OK: " + name + "=" + value);
        } catch (Throwable t) {
            log("vendor set FAIL: " + name + " -> " + t);
        }
    }

    private void runTest() {
        noKeys = getIntent().getIntExtra("nokeys", 0) == 1;
        log("noKeys=" + noKeys);
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            String chosen = null;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                StreamConfigurationMap map = cc.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                Size[] jpeg = map == null ? null : map.getOutputSizes(ImageFormat.JPEG);
                StringBuilder sb = new StringBuilder();
                sb.append("cam ").append(id).append(" facing=").append(facing).append(" jpegSizes=");
                if (jpeg != null) for (Size s : jpeg) sb.append(s.getWidth()).append('x').append(s.getHeight()).append(',');
                log(sb.toString());
                // main back camera: standard map tops out at 4000x3000
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK && jpeg != null) {
                    for (Size s : jpeg) {
                        if (s.getWidth() == 4000 && s.getHeight() == 3000) chosen = id;
                    }
                }
            }
            log("chosen main camera id=" + chosen);
            if (chosen == null) { log("RESULT: no main camera found"); return; }

            // Surfaces: dummy preview + 8000x6000 JPEG reader.
            SurfaceTexture st = new SurfaceTexture(12345);
            st.setDefaultBufferSize(1280, 720);
            Surface preview = new Surface(st);
            int fmt = getIntent().getIntExtra("fmt", ImageFormat.JPEG);
            log("using format=" + fmt);
            ImageReader reader = ImageReader.newInstance(8000, 6000, fmt, 2);
            reader.setOnImageAvailableListener(r -> {
                Image img = r.acquireLatestImage();
                if (img == null) return;
                try {
                    ByteBuffer buf = img.getPlanes()[0].getBuffer();
                    byte[] bytes = new byte[buf.remaining()];
                    buf.get(bytes);
                    File out = new File(getExternalFilesDir(null),
                            fmt == ImageFormat.JPEG ? "test48v5.jpg" : "test48_fmt" + fmt + ".bin");
                    final int outFmt = fmt;
                    try (FileOutputStream fos = new FileOutputStream(out)) { fos.write(bytes); }
                    log("RESULT: CAPTURE OK bytes=" + bytes.length + " file=" + out.getAbsolutePath());
                } catch (Throwable t) {
                    log("RESULT: save failed " + t);
                } finally {
                    img.close();
                }
            }, bg);

            Semaphore openSem = new Semaphore(0);
            CameraDevice[] devHolder = new CameraDevice[1];
            cm.openCamera(chosen, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice d) { devHolder[0] = d; openSem.release(); }
                @Override public void onDisconnected(CameraDevice d) { d.close(); openSem.release(); }
                @Override public void onError(CameraDevice d, int e) {
                    log("openCamera error=" + e); d.close(); openSem.release();
                }
            }, mainHandler);
            if (!openSem.tryAcquire(10, TimeUnit.SECONDS) || devHolder[0] == null) {
                log("RESULT: openCamera timeout/error"); return;
            }
            CameraDevice dev = devHolder[0];
            log("camera opened, configuring session 8000x6000...");

            Semaphore confSem = new Semaphore(0);
            boolean[] configured = {false};
            CameraCaptureSession[] sessHolder = new CameraCaptureSession[1];
            CameraCaptureSession.StateCallback sessionCb = new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession s) {
                    sessHolder[0] = s; configured[0] = true; confSem.release();
                }
                @Override public void onConfigureFailed(CameraCaptureSession s) {
                    log("onConfigureFailed"); confSem.release();
                }
            };
            // Session parameters must carry the remosaic hint BEFORE the HAL
            // picks the picture size at configureStreams time.
            CaptureRequest.Builder spb = dev.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            setVendor(spb, "samsung.android.control.dynamicShotHint", Integer.class, 8);
            setVendor(spb, "samsung.android.control.dynamicShotExtraInfo", Integer.class, 0);
            setVendor(spb, "samsung.android.control.dynamicShotDeviceInfo", Long.class, 0L);
            setVendor(spb, "samsung.android.control.capturePhysicalId", Integer.class, 0);
            android.hardware.camera2.params.SessionConfiguration sessionCfg =
                    new android.hardware.camera2.params.SessionConfiguration(
                            android.hardware.camera2.params.SessionConfiguration.SESSION_REGULAR,
                            Arrays.asList(new android.hardware.camera2.params.OutputConfiguration(preview),
                                    new android.hardware.camera2.params.OutputConfiguration(reader.getSurface())),
                            java.util.concurrent.Executors.newSingleThreadExecutor(),
                            sessionCb);
            sessionCfg.setSessionParameters(spb.build());
            dev.createCaptureSession(sessionCfg);
            if (!confSem.tryAcquire(15, TimeUnit.SECONDS)) {
                log("RESULT: configure timeout");
                return;
            }
            if (!configured[0]) {
                log("RESULT: SESSION REJECTED for 8000x6000 stream");
                return;
            }
            log("session configured OK, capturing...");
            // Phase A: repeating preview with vendor hint so HAL parameters
            // (remosaic oper mode) update before the second configure.
            try {
                CaptureRequest.Builder pb = dev.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                pb.addTarget(preview);
                setVendor(pb, "samsung.android.control.dynamicShotHint", Integer.class, 8);
                setVendor(pb, "samsung.android.control.dynamicShotExtraInfo", Integer.class, 0);
                setVendor(pb, "samsung.android.control.dynamicShotDeviceInfo", Long.class, 0L);
                setVendor(pb, "samsung.android.control.capturePhysicalId", Integer.class, 0);
                sessHolder[0].setRepeatingRequest(pb.build(), new CameraCaptureSession.CaptureCallback() {
                    @Override public void onCaptureCompleted(CameraCaptureSession s, CaptureRequest req,
                                                             android.hardware.camera2.TotalCaptureResult res) {
                        try {
                            android.hardware.camera2.CaptureResult.Key<Long> dk = new android.hardware.camera2.CaptureResult.Key<>(
                                    "samsung.android.control.dynamicShotDeviceInfo", Long.class);
                            Object v = res.get(dk);
                            if (v instanceof Number) {
                                dsDeviceInfoToUse = ((Number) v).longValue();
                                gotDeviceInfo = true;
                            }
                            if (resultLogCount.getAndIncrement() < 3) {
                                for (android.hardware.camera2.CaptureResult.Key<?> k : res.getKeys()) {
                                    String n = k.getName();
                                    if (n.contains("dynamicShot")) {
                                        Object val = res.get(k);
                                        String vs = (val instanceof int[]) ? java.util.Arrays.toString((int[]) val)
                                                : (val instanceof long[]) ? java.util.Arrays.toString((long[]) val)
                                                : String.valueOf(val);
                                        log("resultkey " + n + "=" + vs);
                                    }
                                }
                                log("deviceInfo from result = 0x" + Long.toHexString(dsDeviceInfoToUse));
                            }
                        } catch (Throwable t) {
                            log("result read failed: " + t);
                        }
                    }
                }, mainHandler);
                log("phase A: repeating preview with hint sent, waiting 1500ms");
                Thread.sleep(1500);
                log("phase A result: gotDeviceInfo=" + gotDeviceInfo + " value=0x" + Long.toHexString(dsDeviceInfoToUse));
                sessHolder[0].close();
                log("phase A done, reconfiguring session (phase B)");
                Semaphore conf2 = new Semaphore(0);
                boolean[] configured2 = {false};
                android.hardware.camera2.params.SessionConfiguration cfg2 =
                        new android.hardware.camera2.params.SessionConfiguration(
                                android.hardware.camera2.params.SessionConfiguration.SESSION_REGULAR,
                                Arrays.asList(new android.hardware.camera2.params.OutputConfiguration(preview),
                                        new android.hardware.camera2.params.OutputConfiguration(reader.getSurface())),
                                java.util.concurrent.Executors.newSingleThreadExecutor(),
                                new CameraCaptureSession.StateCallback() {
                                    @Override public void onConfigured(CameraCaptureSession s) {
                                        sessHolder[0] = s; configured2[0] = true; conf2.release();
                                    }
                                    @Override public void onConfigureFailed(CameraCaptureSession s) {
                                        log("phase B onConfigureFailed"); conf2.release();
                                    }
                                });
                CaptureRequest.Builder spb2 = dev.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
                setVendor(spb2, "samsung.android.control.dynamicShotHint", Integer.class, 8);
                setVendor(spb2, "samsung.android.control.dynamicShotExtraInfo", Integer.class, 0);
                setVendor(spb2, "samsung.android.control.dynamicShotDeviceInfo", Long.class, dsDeviceInfoToUse);
                setVendor(spb2, "samsung.android.control.capturePhysicalId", Integer.class, 0);
                cfg2.setSessionParameters(spb2.build());
                dev.createCaptureSession(cfg2);
                if (!conf2.tryAcquire(15, TimeUnit.SECONDS) || !configured2[0]) {
                    log("RESULT: phase B session configure failed");
                    return;
                }
                log("phase B: session reconfigured");
            } catch (Throwable t) {
                log("phase A/B failed: " + t);
                return;
            }
            // Enumerate vendor request keys actually exposed by this HAL.
            try {
                CameraCharacteristics cc0 = cm.getCameraCharacteristics(chosen);
                for (CaptureRequest.Key<?> k : cc0.getAvailableCaptureRequestKeys()) {
                    String n = k.getName();
                    if (n.contains("samsung") || n.contains("dynamicShot") || n.contains("PhysicalId")) {
                        log("reqkey: " + n);
                    }
                }
            } catch (Throwable t) {
                log("enum reqkeys failed: " + t);
            }
            CaptureRequest.Builder rb = dev.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
            rb.addTarget(reader.getSurface());
            rb.set(CaptureRequest.JPEG_ORIENTATION, 0);
            // Samsung single-remosaic shot (from stock SamsungCamera takePicture):
            // dynamicShotHint=8, dynamicShotExtraInfo=0.
            setVendor(rb, "samsung.android.control.dynamicShotHint", Integer.class, 8);
            setVendor(rb, "samsung.android.control.dynamicShotExtraInfo", Integer.class, 0);
            setVendor(rb, "samsung.android.control.dynamicShotDeviceInfo", Long.class, dsDeviceInfoToUse);
            setVendor(rb, "samsung.android.control.capturePhysicalId", Integer.class, 0);
            rb.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON);
            sessHolder[0].capture(rb.build(), new CameraCaptureSession.CaptureCallback() {
                @Override public void onCaptureCompleted(CameraCaptureSession s, CaptureRequest req,
                                                         android.hardware.camera2.TotalCaptureResult res) {
                    log("capture completed");
                }
                @Override public void onCaptureFailed(CameraCaptureSession s, CaptureRequest req,
                                                      android.hardware.camera2.CaptureFailure f) {
                    log("RESULT: capture failed reason=" + f.getReason() + " seq=" + f.getSequenceId());
                }
            }, mainHandler);
            // keep activity alive; listener logs result into UI + logcat
            log("waiting for image (check logcat Cam48Test / status line)...");
        } catch (CameraAccessException e) {
            log("RESULT: CameraAccessException " + e.getReason() + " " + e.getMessage());
        } catch (Throwable t) {
            log("RESULT: exception " + t);
        }
    }

    @Override
    protected void onDestroy() {
        if (thread != null) thread.quitSafely();
        super.onDestroy();
    }
}
