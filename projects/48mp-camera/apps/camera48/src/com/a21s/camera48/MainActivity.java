package com.a21s.camera48;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.media.Image;
import android.media.ImageReader;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import android.view.TextureView;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

/** Minimal camera app for the A21s 48MP unlock (patch5 module required):
 *  48MP mode requests the vendor 8000x6000 stream with Samsung's
 *  dynamic-shot vendor keys; 12MP mode uses the standard 4000x3000 size. */
public class MainActivity extends Activity {
    private static final String TAG = "Camera48MP";
    private static final int REQ_CAM = 7;
    private static final int W48 = 8000, H48 = 6000;
    private static final int W12 = 4000, H12 = 3000;

    private TextureView previewView;
    private TextView modeLabel, status;
    private Button btnToggle, btnShutter;
    private ImageView thumb;

    private HandlerThread thread;
    private Handler bg;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private CameraDevice camera;
    private CameraCaptureSession session;
    private ImageReader reader;
    private Surface previewSurface;
    private String cameraId;
    private boolean mode48 = true;
    private boolean opened = false;
    private volatile boolean resumed = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        previewView = findViewById(R.id.preview);
        modeLabel = findViewById(R.id.modeLabel);
        status = findViewById(R.id.status);
        btnToggle = findViewById(R.id.btnToggle);
        btnShutter = findViewById(R.id.btnShutter);
        thumb = findViewById(R.id.thumb);
        thread = new HandlerThread("cam48app");
        thread.start();
        bg = new Handler(thread.getLooper());

        previewView.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) {
                s.setDefaultBufferSize(1280, 720);
                previewSurface = new Surface(s);
                maybeOpen();
            }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) {
                closeCamera();
                return true;
            }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture s) { }
        });
        btnShutter.setOnClickListener(v -> capture());
        btnToggle.setOnClickListener(v -> {
            mode48 = !mode48;
            updateModeUi();
            if (session != null || reader != null) {
                bg.post(this::configureSession);
            }
        });
        updateModeUi();
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAM);
        } else {
            maybeOpen();
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] grants) {
        super.onRequestPermissionsResult(code, perms, grants);
        if (code == REQ_CAM && grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) {
            maybeOpen();
        } else {
            setStatus("CAMERA permission denied");
        }
    }

    private void updateModeUi() {
        modeLabel.setText(mode48 ? "48MP • 8000×6000" : "12MP • 4000×3000");
        btnToggle.setText(mode48 ? "12MP" : "48MP");
    }

    private void setStatus(String s) {
        Log.i(TAG, s);
        runOnUiThread(() -> status.setText(s));
    }

    private void maybeOpen() {
        if (opened || previewSurface == null) return;
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        opened = true;
        bg.post(this::openCameraInternal);
    }

    private void openCameraInternal() {
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            cameraId = null;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics cc = cm.getCameraCharacteristics(id);
                Integer facing = cc.get(CameraCharacteristics.LENS_FACING);
                android.hardware.camera2.params.StreamConfigurationMap map =
                        cc.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                Size[] jpeg = map == null ? null : map.getOutputSizes(ImageFormat.JPEG);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK && jpeg != null) {
                    for (Size s : jpeg) {
                        if (s.getWidth() == W12 && s.getHeight() == H12) cameraId = id;
                    }
                }
            }
            if (cameraId == null) { setStatus("main camera not found"); return; }
            cm.openCamera(cameraId, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice d) {
                    camera = d;
                    configureSession();
                }
                @Override public void onDisconnected(CameraDevice d) {
                    scheduleReopen(d, "disconnected");
                }
                @Override public void onError(CameraDevice d, int e) {
                    // The HAL may drop the device after a remosaic capture
                    // (observed error=5 a few seconds after saving). Recover
                    // by closing and reopening instead of staying dead.
                    scheduleReopen(d, "open error=" + e);
                }
            }, mainHandler);
        } catch (Throwable t) {
            setStatus("open failed: " + t);
        }
    }

    private <T> void setVendor(CaptureRequest.Builder rb, String name, Class<T> type, T value) {
        try {
            rb.set(new CaptureRequest.Key<>(name, type), value);
        } catch (Throwable ignored) { }
    }

    private void applyVendorKeys(CaptureRequest.Builder rb) {
        if (!mode48) return;
        // Single-remosaic shot keys from stock SamsungCamera takePicture.
        setVendor(rb, "samsung.android.control.dynamicShotHint", Integer.class, 8);
        setVendor(rb, "samsung.android.control.dynamicShotExtraInfo", Integer.class, 0);
        setVendor(rb, "samsung.android.control.dynamicShotDeviceInfo", Long.class, 0L);
        setVendor(rb, "samsung.android.control.capturePhysicalId", Integer.class, 0);
    }

    private void configureSession() {
        if (camera == null || previewSurface == null) return;
        try {
            if (session != null) { session.close(); session = null; }
            if (reader != null) { reader.close(); reader = null; }
            int w = mode48 ? W48 : W12;
            int h = mode48 ? H48 : H12;
            reader = ImageReader.newInstance(w, h, ImageFormat.JPEG, 2);
            reader.setOnImageAvailableListener(r -> {
                Image img = r.acquireLatestImage();
                if (img == null) return;
                try {
                    ByteBuffer buf = img.getPlanes()[0].getBuffer();
                    byte[] bytes = new byte[buf.remaining()];
                    buf.get(bytes);
                    saveJpeg(bytes);
                } finally {
                    img.close();
                }
            }, bg);

            CaptureRequest.Builder spb = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            applyVendorKeys(spb);
            SessionConfiguration cfg = new SessionConfiguration(
                    SessionConfiguration.SESSION_REGULAR,
                    Arrays.asList(new OutputConfiguration(previewSurface),
                            new OutputConfiguration(reader.getSurface())),
                    getMainExecutor(),
                    new CameraCaptureSession.StateCallback() {
                        @Override public void onConfigured(CameraCaptureSession s) {
                            session = s;
                            startPreview();
                            setStatus(mode48 ? "48MP ready" : "12MP ready");
                        }
                        @Override public void onConfigureFailed(CameraCaptureSession s) {
                            setStatus("session configure failed");
                        }
                    });
            cfg.setSessionParameters(spb.build());
            camera.createCaptureSession(cfg);
        } catch (Throwable t) {
            setStatus("configure failed: " + t);
        }
    }

    private void startPreview() {
        try {
            CaptureRequest.Builder pb = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            pb.addTarget(previewSurface);
            pb.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            applyVendorKeys(pb);
            session.setRepeatingRequest(pb.build(), null, mainHandler);
        } catch (Throwable t) {
            setStatus("preview failed: " + t);
        }
    }

    private void capture() {
        if (camera == null || session == null || reader == null) {
            setStatus("camera not ready");
            return;
        }
        bg.post(() -> {
            try {
                CaptureRequest.Builder rb = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
                rb.addTarget(reader.getSurface());
                rb.set(CaptureRequest.JPEG_ORIENTATION, 90);
                rb.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON);
                applyVendorKeys(rb);
                session.capture(rb.build(), new CameraCaptureSession.CaptureCallback() {
                    @Override public void onCaptureCompleted(CameraCaptureSession s, CaptureRequest req,
                                                             android.hardware.camera2.TotalCaptureResult res) {
                        setStatus("captured…");
                    }
                    @Override public void onCaptureFailed(CameraCaptureSession s, CaptureRequest req,
                                                          android.hardware.camera2.CaptureFailure f) {
                        setStatus("capture failed reason=" + f.getReason());
                    }
                }, mainHandler);
            } catch (Throwable t) {
                setStatus("capture failed: " + t);
            }
        });
    }

    private void saveJpeg(byte[] bytes) {
        String name = "IMG_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".jpg";
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        String dims = bounds.outWidth + "x" + bounds.outHeight;
        try {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/Camera48");
            cv.put(MediaStore.Images.Media.IS_PENDING, 1);
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri != null) {
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    os.write(bytes);
                }
                cv.clear();
                cv.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContentResolver().update(uri, cv, null, null);
            } else {
                throw new IllegalStateException("MediaStore insert null");
            }
        } catch (Throwable t) {
            try {
                File dir = new File(getExternalFilesDir(null), "Camera48");
                dir.mkdirs();
                File f = new File(dir, name);
                try (FileOutputStream fos = new FileOutputStream(f)) { fos.write(bytes); }
                MediaScannerConnection.scanFile(this, new String[]{f.getAbsolutePath()}, new String[]{"image/jpeg"}, null);
            } catch (Throwable ignored) { }
        }
        setStatus("Saved " + dims + " (" + (bytes.length / 1024) + " KB)");
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 16;
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
            if (bmp != null) runOnUiThread(() -> thumb.setImageBitmap(bmp));
        } catch (Throwable ignored) { }
        Toast.makeText(this, "Saved " + dims, Toast.LENGTH_SHORT).show();
    }

    private void scheduleReopen(CameraDevice d, String why) {
        setStatus(why + " — reopening");
        try { d.close(); } catch (Throwable ignored) { }
        camera = null;
        opened = false;
        try { if (session != null) session.close(); } catch (Throwable ignored) { }
        session = null;
        mainHandler.postDelayed(() -> {
            if (resumed && previewSurface != null && !isFinishing()) maybeOpen();
        }, 900);
    }

    private void closeCamera() {
        try { if (session != null) session.close(); } catch (Throwable ignored) { }
        session = null;
        try { if (reader != null) reader.close(); } catch (Throwable ignored) { }
        reader = null;
        try { if (camera != null) camera.close(); } catch (Throwable ignored) { }
        camera = null;
        opened = false;
    }

    @Override
    protected void onPause() {
        resumed = false;
        closeCamera();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        if (previewView.isAvailable()) maybeOpen();
    }

    @Override
    protected void onDestroy() {
        closeCamera();
        if (thread != null) thread.quitSafely();
        super.onDestroy();
    }
}
