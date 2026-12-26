package com.a21s.audiotuner;

import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.slider.Slider;

import java.io.BufferedReader;
import java.io.InputStreamReader;

// A21s Audio Tuner (Material 3, root required)
// Sliders write live DAC gains via tinymix and persist them in
// /data/adb/a21s_audio_tuner.conf, reapplied at boot by the Magisk module
// (a21s_audio_tuner). Restore returns stock gains + stock curve.
public class MainActivity extends AppCompatActivity {
    private static final String TAG = "AudioTuner";

    private TextView status, labelCurve, labelSpeaker, labelEarpiece, labelHeadset;
    private Slider sliderCurve, sliderSpeaker, sliderEarpiece, sliderHeadset;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        status = findViewById(R.id.status);
        labelCurve = findViewById(R.id.labelCurve);
        labelSpeaker = findViewById(R.id.labelSpeaker);
        labelEarpiece = findViewById(R.id.labelEarpiece);
        labelHeadset = findViewById(R.id.labelHeadset);
        sliderCurve = findViewById(R.id.sliderCurve);
        sliderSpeaker = findViewById(R.id.sliderSpeaker);
        sliderEarpiece = findViewById(R.id.sliderEarpiece);
        sliderHeadset = findViewById(R.id.sliderHeadset);

        findViewById(R.id.btnApply).setOnClickListener(v -> applyAll(false));
        findViewById(R.id.btnRestore).setOnClickListener(v -> applyAll(true));
        findViewById(R.id.btnPerApp).setOnClickListener(v ->
            startActivity(new android.content.Intent(this, PerAppActivity.class)));

        Slider.OnChangeListener live = (s, value, fromUser) -> {
            int v = Math.round(value);
            // Live write while dragging. Speaker loudness is driven by the
            // ABOX speaker-amp 'Speaker Volume' control (0..167, stock 118);
            // DAC Gain does NOT reach the speaker amp (measured +0.1dB), it
            // only drives earpiece/headset. Hence speaker uses its own control.
            if (s == sliderSpeaker) {
                runShell("tinymix 'Speaker Volume' " + v);
            } else if (s == sliderEarpiece || s == sliderHeadset) {
                runShell("tinymix 'DAC Gain' " + v + " " + v);
            }
            refreshLabels();
        };
        Slider.OnSliderTouchListener touch = new Slider.OnSliderTouchListener() {
            @Override public void onStartTrackingTouch(Slider s) {}
            @Override public void onStopTrackingTouch(Slider s) { applyAll(false); }
        };
        sliderCurve.addOnChangeListener(live);
        sliderSpeaker.addOnChangeListener(live);
        sliderEarpiece.addOnChangeListener(live);
        sliderHeadset.addOnChangeListener(live);
        sliderCurve.addOnSliderTouchListener(touch);
        sliderSpeaker.addOnSliderTouchListener(touch);
        sliderEarpiece.addOnSliderTouchListener(touch);
        sliderHeadset.addOnSliderTouchListener(touch);

        refreshLabels();

        // Restore slider positions from the saved config.
        new Thread(() -> {
            String cfg = runShellCapture("cat /data/adb/a21s_audio_tuner.conf 2>/dev/null");
            runOnUiThread(() -> {
                if (cfg != null) {
                    for (String line : cfg.split("\n")) {
                        int eq = line.indexOf('=');
                        if (eq <= 0) continue;
                        String k = line.substring(0, eq).trim();
                        int v;
                        try { v = Integer.parseInt(line.substring(eq + 1).trim()); }
                        catch (NumberFormatException e) { continue; }
                        if ("curve".equals(k)) sliderCurve.setValue(clamp(v, 0, 100));
                        else if ("speaker".equals(k)) sliderSpeaker.setValue(clamp(v, 0, 167));
                        else if ("earpiece".equals(k)) sliderEarpiece.setValue(clamp(v, 100, 220));
                        else if ("headset".equals(k)) sliderHeadset.setValue(clamp(v, 100, 220));
                    }
                }
                refreshLabels();
                status.setText("جاهز. حرّك الشرائط واسمع الفرق. (يتطلب روت)");
            });
        }).start();
    }

    private static float clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private void refreshLabels() {
        labelCurve.setText("منحنى الصوت (نص الشريط): " + Math.round(sliderCurve.getValue()) + "%");
        labelSpeaker.setText("السماعة الخارجية (Speaker Volume): " + Math.round(sliderSpeaker.getValue()));
        labelEarpiece.setText("السماعة الداخلية (DAC): " + Math.round(sliderEarpiece.getValue()));
        labelHeadset.setText("السماعة السلكية (DAC): " + Math.round(sliderHeadset.getValue()));
    }

    private void applyAll(boolean restore) {
        final int curve = restore ? 0 : Math.round(sliderCurve.getValue());
        final int spk = restore ? 118 : Math.round(sliderSpeaker.getValue());
        final int ear = restore ? 150 : Math.round(sliderEarpiece.getValue());
        final int hs = restore ? 137 : Math.round(sliderHeadset.getValue());
        new Thread(() -> {
            String cmd =
                "mkdir -p /data/adb && " +
                "printf 'curve=%d\\nspeaker=%d\\nearpiece=%d\\nheadset=%d\\n' " + curve + " " + spk + " " + ear + " " + hs + " > /data/adb/a21s_audio_tuner.conf && " +
                "sh /data/adb/modules/a21s_audio_tuner/apply.sh && echo OK";
            String out = runShellCapture(cmd);
            // Short test tone so the HAL opens a stream and loads new gains now.
            try {
                @SuppressWarnings("deprecation")
                android.media.AudioTrack track = new android.media.AudioTrack(
                    android.media.AudioManager.STREAM_MUSIC,
                    8000, android.media.AudioFormat.CHANNEL_OUT_MONO,
                    android.media.AudioFormat.ENCODING_PCM_16BIT,
                    1600, android.media.AudioTrack.MODE_STATIC);
                byte[] tone = new byte[1600];
                for (int i = 0; i < tone.length; i++) {
                    short s = (short) (8000 * Math.sin(2 * Math.PI * 440 * i / 8000.0));
                    tone[i] = (byte) (s & 0xFF);
                    if (i + 1 < tone.length) tone[i + 1] = (byte) ((s >> 8) & 0xFF);
                }
                track.write(tone, 0, tone.length);
                track.play();
                Thread.sleep(250);
                track.stop(); track.release();
            } catch (Throwable t) {
                Log.w(TAG, "test tone failed", t);
            }
            runOnUiThread(() -> Toast.makeText(this,
                restore ? "تمت الاستعادة للافتراضي" : "تم التطبيق", Toast.LENGTH_SHORT).show());
            Log.d(TAG, "apply restore=" + restore + " out=" + out);
        }).start();
    }

    private void runShell(String cmd) {
        new Thread(() -> runShellCapture(cmd)).start();
    }

    private String runShellCapture(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append("\n");
            p.waitFor();
            return sb.toString();
        } catch (Throwable t) {
            Log.e(TAG, "shell failed", t);
            return "";
        }
    }
}
