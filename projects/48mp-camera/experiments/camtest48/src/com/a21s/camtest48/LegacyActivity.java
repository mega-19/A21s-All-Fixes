package com.a21s.camtest48;

import android.app.Activity;
import android.graphics.BitmapFactory;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;

/** Legacy Camera1 probe: does the legacy parameter path expose / accept
 *  8000x6000 (and the samsungcamera flag the HAL checks)? */
@SuppressWarnings("deprecation")
public class LegacyActivity extends Activity {
    private static final String TAG = "Cam48Legacy";
    private TextView status;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private void log(String msg) {
        Log.i(TAG, msg);
        mainHandler.post(() -> {
            if (status != null) status.setText(status.getText() + "\n" + msg);
        });
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        status = findViewById(R.id.status);
        HandlerThread t = new HandlerThread("cam48legacy");
        t.start();
        new Handler(t.getLooper()).post(this::runTest);
    }

    private void runTest() {
        Camera cam = null;
        try {
            int backId = -1;
            for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
                Camera.CameraInfo info = new Camera.CameraInfo();
                Camera.getCameraInfo(i, info);
                log("legacy cam " + i + " facing=" + info.facing + " (" + (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK ? "BACK" : "FRONT") + ")");
                if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK && backId < 0) backId = i;
            }
            if (backId < 0) { log("RESULT: no back legacy camera"); return; }
            cam = Camera.open(backId);
            log("opened legacy camera " + backId);
            Camera.Parameters p = cam.getParameters();
            List<Camera.Size> sizes = p.getSupportedPictureSizes();
            boolean has8000 = false;
            StringBuilder sb = new StringBuilder("supported sizes (" + sizes.size() + "): ");
            int shown = 0;
            for (Camera.Size s : sizes) {
                if (s.width == 8000 && s.height == 6000) has8000 = true;
                if (shown++ < 8) sb.append(s.width).append('x').append(s.height).append(',');
            }
            log(sb.toString());
            log("has8000x6000 in legacy supported list: " + has8000);
            log("flattened params head: " +
                    p.flatten().substring(0, Math.min(400, p.flatten().length())));

            SurfaceTexture st = new SurfaceTexture(4242);
            st.setDefaultBufferSize(1280, 720);
            cam.setPreviewTexture(st);
            cam.startPreview();
            Thread.sleep(700);

            for (String v : new String[]{"true", "on", "1"}) {
                try {
                    p.set("samsungcamera", v);
                    log("set samsungcamera=" + v + " OK -> " + p.get("samsungcamera"));
                } catch (Throwable t) {
                    log("set samsungcamera=" + v + " failed: " + t);
                }
            }
            try {
                p.setPictureSize(8000, 6000);
                log("setPictureSize(8000x6000) accepted, now=" + p.getPictureSize().width + "x" + p.getPictureSize().height);
            } catch (Throwable t) {
                log("setPictureSize(8000x6000) failed: " + t);
            }
            cam.setParameters(p);
            Camera.Parameters p2 = cam.getParameters();
            log("after setParameters pictureSize=" + p2.getPictureSize().width + "x" + p2.getPictureSize().height
                    + " samsungcamera=" + p2.get("samsungcamera"));

            final Camera camFinal = cam;
            cam.takePicture(null, null, (data, c) -> {
                try {
                    File out = new File(getExternalFilesDir(null), "legacy48.jpg");
                    try (FileOutputStream fos = new FileOutputStream(out)) { fos.write(data); }
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(data, 0, data.length, o);
                    log("RESULT: legacy capture OK bytes=" + data.length
                            + " dims=" + o.outWidth + "x" + o.outHeight + " file=" + out.getAbsolutePath());
                } catch (Throwable t) {
                    log("RESULT: legacy save failed " + t);
                }
                try { camFinal.stopPreview(); camFinal.release(); } catch (Throwable ignored) { }
            });
            log("legacy takePicture invoked");
        } catch (Throwable t) {
            log("RESULT: legacy exception " + t);
            if (cam != null) try { cam.release(); } catch (Throwable ignored) { }
        }
    }
}
