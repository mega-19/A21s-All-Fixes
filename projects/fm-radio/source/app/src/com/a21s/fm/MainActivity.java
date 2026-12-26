package com.a21s.fm;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.database.Cursor;
import android.media.AudioManager;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.widget.ImageView;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements Fm.Listener {

    static final String PREFS = "fm";

    // Shared sleep-timer state (owned here; SettingsActivity drives it).
    private static Runnable sleepRunnableShared;
    private static int sleepMinutesShared = 0;
    private static Handler sleepHandler;

    static boolean isSleepActive() { return sleepMinutesShared > 0; }

    static void cancelSleepTimer() {
        if (sleepHandler != null && sleepRunnableShared != null) sleepHandler.removeCallbacks(sleepRunnableShared);
        sleepRunnableShared = null;
        sleepMinutesShared = 0;
    }

    static void startSleepTimer(Context ctx, int minutes) {
        cancelSleepTimer();
        if (sleepHandler == null) sleepHandler = new Handler(Looper.getMainLooper());
        sleepMinutesShared = minutes;
        sleepRunnableShared = () -> {
            sleepMinutesShared = 0;
            try { Fm.get().stop(); } catch (Throwable ignored) { }
            try { FmService.stop(ctx); } catch (Throwable ignored) { }
        };
        sleepHandler.postDelayed(sleepRunnableShared, minutes * 60_000L);
    }

    // Entry point for SettingsActivity recordings list.
    static void showRecordingsDialogPublic(Context c) {
        if (c instanceof MainActivity) ((MainActivity) c).showRecordingsDialog();
    }
    private static final String KEY_FAVS = "favs";
    private static final String KEY_ALL = "all_stations";

    private TextView freqView, statusView, rdsView, rdsRtView, infoView, gainLabel, dacLabel;
    private TextView tabFav, tabAll, stationHint, badgeStereo;
    private View tabFavLine, tabAllLine;
    private LinearLayout stationList;
    private ProgressBar meter;
    private SeekBar seek, dacSeek;
    private ImageButton btnOutput;

    private final BroadcastReceiver closeReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { closeApp(false); }
    };
    private View audioPanel;
    private ScrollView scrollView;
    private ImageButton favBtn, btnSettings, btnPowerTop, btnRecord;
    private AudioManager am;
    private boolean userSeeking;
    private boolean showFavs = true;
    private int powerIconState = -1;
    private boolean recIconOn;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Handler dacHandler = new Handler(Looper.getMainLooper());
    // (sleep timer state is static/shared above; SettingsActivity owns the UI)

    private final Runnable dacApply = () -> {
        int v = dacSeek.getProgress();
        Fm.get().setDacGain(v);
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt("dac", v).apply();
        renderDac();
    };

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTheme(LocaleHelper.appTheme(this));
        setContentView(R.layout.activity_main);
        am = getSystemService(AudioManager.class);

        freqView = findViewById(R.id.freq);
        statusView = findViewById(R.id.status);
        rdsView = findViewById(R.id.rds);
        rdsRtView = findViewById(R.id.rdsRt);
        infoView = findViewById(R.id.info);
        meter = findViewById(R.id.meter);
        seek = findViewById(R.id.seek);
        btnOutput = findViewById(R.id.btnOutput);
        gainLabel = findViewById(R.id.gainLabel);
        dacSeek = findViewById(R.id.dacSeek);
        dacLabel = findViewById(R.id.dacLabel);
        tabFav = findViewById(R.id.tabFav);
        tabAll = findViewById(R.id.tabAll);
        tabFavLine = findViewById(R.id.tabFavLine);
        tabAllLine = findViewById(R.id.tabAllLine);
        stationList = findViewById(R.id.stationList);
        stationHint = findViewById(R.id.stationHint);
        favBtn = findViewById(R.id.favBtn);
        badgeStereo = findViewById(R.id.badgeStereo);
        btnSettings = findViewById(R.id.btnSettings);
        btnPowerTop = findViewById(R.id.btnPowerTop);
        btnRecord = findViewById(R.id.btnRecord);
        Fm.get().setRecordContext(this);
        btnRecord.setOnClickListener(v -> toggleRecord());
        try {
            registerReceiver(closeReceiver, new IntentFilter(FmService.ACTION_CLOSE),
                    Context.RECEIVER_NOT_EXPORTED);
        } catch (Throwable ignored) { }
        // Audio panel + recordings + sleep timer now live in SettingsActivity.
        audioPanel = findViewById(R.id.audioPanel);
        scrollView = findViewById(R.id.scroll);
        btnSettings.setOnClickListener(v ->
            startActivity(new Intent(this, SettingsActivity.class)));

        Fm.get().setOutputDevice("headset");
        renderOutput();

        int gain = getSharedPreferences(PREFS, MODE_PRIVATE).getInt("gain", 15);
        gain = clamp(gain, 0, 15);
        Fm.get().setGain(gain);
        renderGain();

        findViewById(R.id.gainUp).setOnClickListener(v -> {
            int g = Math.min(15, Fm.get().snapshot().gain + 1);
            Fm.get().setGain(g);
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt("gain", g).apply();
            renderGain();
        });
        findViewById(R.id.gainDown).setOnClickListener(v -> {
            int g = Math.max(0, Fm.get().snapshot().gain - 1);
            Fm.get().setGain(g);
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt("gain", g).apply();
            renderGain();
        });

        int dac = getSharedPreferences(PREFS, MODE_PRIVATE).getInt("dac", 130);
        dac = clamp(dac, 0, 234);
        Fm.get().setDacGain(dac);
        dacSeek.setProgress(dac);
        renderDac();
        dacSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (!fromUser) return;
                dacLabel.setText(dacText(p));
                dacHandler.removeCallbacks(dacApply);
                dacHandler.postDelayed(dacApply, 250);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { dacHandler.removeCallbacks(dacApply); }
            @Override public void onStopTrackingTouch(SeekBar sb) { dacHandler.removeCallbacks(dacApply); dacApply.run(); }
        });

        // Always start on the wired headset (user toggles to speaker manually
        // via the top speaker icon; the choice is not restored across launches).
        Fm.get().setOutputDevice("headset");
        renderOutput();

        btnOutput.setOnClickListener(v -> {
            boolean speaker = "speaker".equals(Fm.get().outputDevice());
            String next = speaker ? "headset" : "speaker";
            Fm.get().setOutputDevice(next);
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("out", next).apply();
            renderOutput();
        });

        seek.setMax((int) Math.round((Fm.MAX_MHZ - Fm.MIN_MHZ) * 10));
        findViewById(R.id.next).setOnClickListener(v -> {
            if (Fm.get().scanning()) Fm.get().cancelScan(); else Fm.get().scan(true);
        });
        findViewById(R.id.prev).setOnClickListener(v -> {
            if (Fm.get().scanning()) Fm.get().cancelScan(); else Fm.get().scan(false);
        });

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (fromUser) { userSeeking = true; showFreq(Fm.MIN_MHZ + p / 10.0); }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { userSeeking = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                userSeeking = false;
                Fm.get().tune(Fm.MIN_MHZ + sb.getProgress() / 10.0);
            }
        });

        // Top power icon toggles the radio (former bottom button, removed).
        btnPowerTop.setOnClickListener(v -> togglePower());

        favBtn.setOnClickListener(v -> toggleFavorite());
        findViewById(R.id.freqBox).setOnClickListener(v -> showManualFreqDialog());
        // btnSettings wired above (replaces old sleep-timer button slot).
        tabFav.setOnClickListener(v -> { showFavs = true; renderTabs(); renderStations(); });
        tabAll.setOnClickListener(v -> { showFavs = false; renderTabs(); renderStations(); });

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        double extra = getIntent().getDoubleExtra("freq", 0);
        double saved = getSharedPreferences(PREFS, MODE_PRIVATE).getFloat("freq", 104.0f);
        if (extra > 0) Fm.get().preset(extra);
        else Fm.get().preset(saved);
        double f = Fm.get().snapshot().freq;
        seek.setProgress((int) Math.round((f - Fm.MIN_MHZ) * 10));
        freqView.setText(fmtNum(f));

        renderTabs();
        renderStations();
        renderFavIcon();
        Fm.get().addListener(this);
        render(Fm.get().snapshot());
    }

    /** close the app completely: finalize any recording, stop radio + service, finish UI */
    private void closeApp(boolean stopServiceToo) {
        try {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putFloat("freq", (float) Fm.get().snapshot().freq).apply();
        } catch (Throwable ignored) { }
        if (Fm.get().isRecording()) {
            String name = Fm.get().stopRecording();
            if (name != null) Toast.makeText(this, getString(R.string.rec_saved, name), Toast.LENGTH_LONG).show();
        }
        cancelSleepSilent();
        Fm.get().stop();
        if (stopServiceToo) FmService.stop(this);
        finish();
    }

    private void cancelSleepSilent() {
        cancelSleepTimer();
    }

    private void toggleRecord() {
        if (Fm.get().isRecording()) {
            String name = Fm.get().stopRecording();
            renderRecordIcon();
            Toast.makeText(this, name != null ? getString(R.string.rec_saved, name)
                    : getString(R.string.rec_stopped), Toast.LENGTH_LONG).show();
            return;
        }
        Fm.State s = Fm.get().snapshot();
        if (!s.running) {
            Toast.makeText(this, getString(R.string.rec_need_radio), Toast.LENGTH_SHORT).show();
            return;
        }
        if (Fm.get().scanning()) {
            Toast.makeText(this, getString(R.string.wait_search_finish), Toast.LENGTH_SHORT).show();
            return;
        }
        if (Fm.get().startRecording()) {
            renderRecordIcon();
            Toast.makeText(this, getString(R.string.rec_started_at_fmt, fmt(s.freq)), Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, getString(R.string.rec_failed_to_start), Toast.LENGTH_SHORT).show();
        }
    }

    private void renderRecordIcon() {
        boolean on = Fm.get().isRecording();
        if (on == recIconOn && btnRecord.getTag() != null) return;
        recIconOn = on;
        btnRecord.setTag(on ? "on" : "off");
        btnRecord.setImageResource(on ? R.drawable.ic_stop : R.drawable.ic_record);
        btnRecord.setColorFilter(getResources().getColor(on ? R.color.danger : R.color.muted, getTheme()));
    }

    private void togglePower() {
        Fm.State s = Fm.get().snapshot();
        if (s.running || s.busy) {
            Fm.get().stop();
            FmService.stop(this);
        } else {
            FmService.start(this);
            Fm.get().start(s.freq);
        }
    }

    private void showFreq(double mhz) {
        freqView.setText(fmtNum(mhz));
        renderFavIconFor(mhz);
    }

    private void renderOutput() {
        boolean speaker = "speaker".equals(Fm.get().outputDevice());
        if (btnOutput != null) {
            btnOutput.setImageResource(speaker ? R.drawable.ic_speaker : R.drawable.ic_headset);
            btnOutput.setColorFilter(getResources().getColor(speaker ? R.color.primary : R.color.muted, getTheme()));
            btnOutput.setContentDescription(speaker ? getString(R.string.output_speaker) : getString(R.string.output_headset));
        }
    }

    private void renderGain() {
        int g = Fm.get().snapshot().gain;
        gainLabel.setText(g == 0 ? getString(R.string.agc_off) : getString(R.string.auto_gain_fmt, g));
    }

    private void renderDac() { dacLabel.setText(dacText(Fm.get().snapshot().dac)); }

    private String dacText(int v) {
        if (v <= 0) return getString(R.string.dac_silent);
        double db = 20.0 * Math.log10(v / 130.0);
        return getString(R.string.dac_fmt, v, String.format(Locale.US, "%+.1f", db));
    }

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    @Override
    protected void onResume() {
        super.onResume();
        // Pick up language/theme changes made in SettingsActivity.
        if (LocaleHelper.needsRecreate(this)) { recreate(); return; }
        Fm.get().addListener(this);
        renderTabs();
        renderStations();
        renderFavIcon();
    }

    @Override
    protected void onPause() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putFloat("freq", (float) Fm.get().snapshot().freq).apply();
        Fm.get().removeListener(this);
        super.onPause();
    }

    private static String fmtNum(double mhz) { return String.format(Locale.US, "%.1f", mhz); }
    private static String fmt(double mhz) { return String.format(Locale.US, "%.1f MHz", mhz); }

    @Override
    public void onState(Fm.State s) { runOnUiThread(() -> render(s)); }

    private void render(Fm.State s) {
        if (!userSeeking) {
            freqView.setText(fmtNum(s.freq));
            seek.setProgress((int) Math.round((s.freq - Fm.MIN_MHZ) * 10));
            renderFavIconFor(s.freq);
        }

        // Top power icon is the play/stop toggle (bottom button removed).
        int iconState = s.running ? 1 : (s.busy ? 2 : 0);
        if (iconState != powerIconState) {
            powerIconState = iconState;
            int res = iconState == 1 ? R.drawable.ic_pause
                    : iconState == 2 ? R.drawable.ic_stop : R.drawable.ic_play;
            btnPowerTop.setImageResource(res);
        }
        btnPowerTop.setColorFilter(getResources().getColor(s.running ? R.color.primary : R.color.muted, getTheme()));
        renderRecordIcon();

        meter.setProgress(s.level);

        boolean stereo = (s.subchans & 0x02) != 0;
        boolean rds = (s.subchans & 0x10) != 0;
        badgeStereo.setVisibility(s.running ? View.VISIBLE : View.GONE);
        badgeStereo.setText(stereo ? "STEREO" : "MONO");
        badgeStereo.setTextColor(getResources().getColor(stereo ? R.color.primary : R.color.muted, getTheme()));

        String ps = Fm.get().rdsPs();
        String rt = Fm.get().rdsRt();
        rdsView.setText((ps != null && !ps.isEmpty()) ? ps : (rds ? "RDS" : ""));
        rdsRtView.setText((rt != null) ? rt : "");

        String state;
        if (s.msg != null && !s.msg.isEmpty()) state = s.msg;
        else if (!s.running && !s.busy) state = getString(R.string.stopped);
        else state = getString(R.string.running);
        StringBuilder sb = new StringBuilder(state);
        if (sleepMinutesShared > 0) sb.append(getString(R.string.sleep_suffix_fmt, sleepMinutesShared));
        if (s.running) {
            if (s.rssi >= 0) sb.append(getString(R.string.signal_fmt, s.rssi));
            if (s.snr >= 0) sb.append(" · SNR ").append(s.snr);
        }
        statusView.setText(sb.toString());

        int v = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        int vmax = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        infoView.setText(getString(R.string.info_fmt, v, vmax, s.boostDb, s.rms, s.peak));
        renderGain();
        if (btnSettings != null) btnSettings.setColorFilter(getResources().getColor(R.color.primary, getTheme()));
    }

    // ------------------------------------------------------------- stations

    private static final class Station {
        final double freq;
        String name;
        Station(double f, String n) { freq = f; name = n == null ? "" : n; }
        int tenth() { return (int) Math.round(freq * 10); }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private List<Station> loadStations(String key) {
        List<Station> out = new ArrayList<>();
        String raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(key, null);
        if (raw == null) return out;
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                double f = o.optDouble("f", 0);
                if (f >= Fm.MIN_MHZ && f <= Fm.MAX_MHZ) out.add(new Station(f, o.optString("n", "")));
            }
        } catch (Throwable ignored) { }
        Collections.sort(out, Comparator.comparingInt(Station::tenth));
        return out;
    }

    private void saveStations(String key, List<Station> list) {
        JSONArray a = new JSONArray();
        for (Station s : list) {
            try {
                JSONObject o = new JSONObject();
                o.put("f", s.freq);
                o.put("n", s.name);
                a.put(o);
            } catch (Throwable ignored) { }
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(key, a.toString()).apply();
    }

    private static Station findStation(List<Station> list, int tenth) {
        for (Station s : list) if (s.tenth() == tenth) return s;
        return null;
    }

    private double currentDisplayedFreq() {
        try {
            return Double.parseDouble(freqView.getText().toString().trim().replace(",", "."));
        } catch (Throwable ignored) {
            return Fm.get().snapshot().freq;
        }
    }

    private String currentPsName() {
        String ps = Fm.get().rdsPs();
        return ps == null ? "" : ps.trim();
    }

    private void toggleFavorite() { toggleFavFor(currentDisplayedFreq()); }

    private void toggleFavFor(double freq) {
        int t = (int) Math.round(freq * 10);
        double f = t / 10.0;
        List<Station> favs = loadStations(KEY_FAVS);
        Station ex = findStation(favs, t);
        if (ex != null) {
            favs.remove(ex);
            saveStations(KEY_FAVS, favs);
            Toast.makeText(this, getString(R.string.removed_from_fav), Toast.LENGTH_SHORT).show();
        } else {
            String name = ((int) Math.round(currentDisplayedFreq() * 10) == t) ? currentPsName() : "";
            favs.add(new Station(f, name));
            saveStations(KEY_FAVS, favs);
            if (findStation(loadStations(KEY_ALL), t) == null) {
                List<Station> all = loadStations(KEY_ALL);
                all.add(new Station(f, name));
                saveStations(KEY_ALL, all);
            }
            Toast.makeText(this, getString(R.string.saved_to_fav_fmt, fmt(f)), Toast.LENGTH_SHORT).show();
        }
        renderFavIconFor(currentDisplayedFreq());
        renderStations();
    }

    private void renderFavIcon() { renderFavIconFor(Fm.get().snapshot().freq); }

    private void renderFavIconFor(double mhz) {
        int t = (int) Math.round(mhz * 10);
        boolean fav = findStation(loadStations(KEY_FAVS), t) != null;
        favBtn.setImageResource(fav ? R.drawable.ic_star : R.drawable.ic_star_border);
    }

    private void renderTabs() {
        int prim = getResources().getColor(R.color.primary, getTheme());
        int muted = getResources().getColor(R.color.muted, getTheme());
        int outline = getResources().getColor(R.color.outline, getTheme());
        tabFav.setTextColor(showFavs ? prim : muted);
        tabAll.setTextColor(showFavs ? muted : prim);
        tabFavLine.setBackgroundColor(showFavs ? prim : outline);
        tabAllLine.setBackgroundColor(showFavs ? outline : prim);
    }

    private void renderStations() {
        stationList.removeAllViews();
        List<Station> list = loadStations(showFavs ? KEY_FAVS : KEY_ALL);
        if (!showFavs) stationList.addView(buildScanActionsRow());
        if (list.isEmpty()) {
            stationHint.setVisibility(View.VISIBLE);
            stationHint.setText(showFavs
                    ? getString(R.string.hint_tap_star)
                    : getString(R.string.no_stations_saved));
            return;
        }
        stationHint.setVisibility(View.GONE);
        int curTenth = (int) Math.round(Fm.get().snapshot().freq * 10);
        for (Station s : list) stationList.addView(buildStationRow(s, s.tenth() == curTenth));
    }

    private Button makePillButton(String text) {
        Button b = new Button(this);
        b.setBackgroundResource(R.drawable.bg_pill);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(getResources().getColor(R.color.text, getTheme()));
        b.setTextSize(14);
        return b;
    }

    private View buildScanActionsRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(8);
        row.setLayoutParams(rp);

        Button auto = makePillButton(getString(R.string.auto_scan));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        lp1.setMarginEnd(dp(6));
        auto.setLayoutParams(lp1);
        auto.setOnClickListener(v -> startAutoScan());
        row.addView(auto);

        Button add = makePillButton(getString(R.string.add_current));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        lp2.setMarginStart(dp(6));
        add.setLayoutParams(lp2);
        add.setOnClickListener(v -> addCurrentToAll());
        row.addView(add);
        return row;
    }

    private void addCurrentToAll() {
        double f = Math.round(currentDisplayedFreq() * 10) / 10.0;
        int t = (int) Math.round(f * 10);
        List<Station> all = loadStations(KEY_ALL);
        if (findStation(all, t) != null) {
            Toast.makeText(this, getString(R.string.station_exists), Toast.LENGTH_SHORT).show();
            return;
        }
        all.add(new Station(f, currentPsName()));
        saveStations(KEY_ALL, all);
        Toast.makeText(this, getString(R.string.station_added_fmt, fmt(f)), Toast.LENGTH_SHORT).show();
        renderStations();
    }

    private void startAutoScan() {
        if (!Fm.get().snapshot().running) {
            Toast.makeText(this, getString(R.string.rec_need_radio), Toast.LENGTH_SHORT).show();
            return;
        }
        if (Fm.get().scanning()) {
            Fm.get().cancelScan();
            Toast.makeText(this, getString(R.string.scan_cancelled), Toast.LENGTH_SHORT).show();
            return;
        }
        showFavs = false;
        renderTabs();
        renderStations();
        Toast.makeText(this, getString(R.string.auto_scan_running), Toast.LENGTH_LONG).show();
        Fm.get().scanAllStations(freqs -> {
            List<Station> all = loadStations(KEY_ALL);
            int added = 0;
            for (double f : freqs) {
                int t = (int) Math.round(f * 10);
                if (findStation(all, t) == null) { all.add(new Station(f, "")); added++; }
            }
            saveStations(KEY_ALL, all);
            renderStations();
            Toast.makeText(this, getString(R.string.auto_scan_found_fmt, freqs.size(), added),
                    Toast.LENGTH_LONG).show();
        });
    }

    private View buildStationRow(final Station s, boolean current) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_card);
        row.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(6);
        row.setLayoutParams(rp);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> playStation(s.freq));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView nameView = new TextView(this);
        String title = (s.name != null && !s.name.trim().isEmpty()) ? s.name.trim() : ("FM " + fmtNum(s.freq));
        nameView.setText(title);
        nameView.setTextColor(getResources().getColor(current ? R.color.primary : R.color.text, getTheme()));
        nameView.setTextSize(15);
        col.addView(nameView);

        TextView sub = new TextView(this);
        sub.setText(fmt(s.freq) + (current ? getString(R.string.current_station) : ""));
        sub.setTextColor(getResources().getColor(R.color.muted, getTheme()));
        sub.setTextSize(12);
        col.addView(sub);
        row.addView(col);

        boolean fav = findStation(loadStations(KEY_FAVS), s.tenth()) != null;
        ImageButton star = iconButton(fav ? R.drawable.ic_star : R.drawable.ic_star_border, R.color.primary);
        star.setOnClickListener(v -> toggleFavFor(s.freq));
        row.addView(star);

        ImageButton edit = iconButton(R.drawable.ic_edit, R.color.muted);
        edit.setOnClickListener(v -> showRenameDialog(s));
        row.addView(edit);

        ImageButton del = iconButton(R.drawable.ic_delete, R.color.danger);
        del.setOnClickListener(v -> confirmDelete(s));
        row.addView(del);
        return row;
    }

    private ImageButton iconButton(int res, int colorRes) {
        ImageButton b = new ImageButton(this);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setPadding(dp(8), dp(8), dp(8), dp(8));
        b.setImageResource(res);
        b.setColorFilter(getResources().getColor(colorRes, getTheme()));
        return b;
    }

    private void playStation(double freq) {
        double f = Math.round(freq * 10) / 10.0;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putFloat("freq", (float) f).apply();
        Fm.State s = Fm.get().snapshot();
        if (s.running) {
            Fm.get().tune(f);
        } else if (!s.busy) {
            FmService.start(this);
            Fm.get().start(f);
        }
        showFreq(f);
        renderStations();
    }

    private LinearLayout dialogContent(EditText edit) {
        edit.setTextColor(getResources().getColor(R.color.text, getTheme()));
        edit.setHintTextColor(getResources().getColor(R.color.muted, getTheme()));
        edit.setTextSize(18);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(4));
        box.addView(edit);
        return box;
    }

    private void showRenameDialog(final Station s) {
        EditText edit = new EditText(this);
        edit.setText(s.name == null ? "" : s.name);
        edit.setHint(fmt(s.freq));
        edit.setSingleLine(true);
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        edit.setSelection(edit.getText().length());
        new AlertDialog.Builder(this, LocaleHelper.dialogTheme(this))
                .setTitle(R.string.station_name_title)
                .setView(dialogContent(edit))
                .setPositiveButton(R.string.save_lbl, (d, w) -> {
                    String name = edit.getText().toString().trim();
                    for (String key : new String[]{KEY_FAVS, KEY_ALL}) {
                        List<Station> list = loadStations(key);
                        Station hit = findStation(list, s.tenth());
                        if (hit != null) { hit.name = name; saveStations(key, list); }
                    }
                    renderStations();
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void confirmDelete(final Station s) {
        String label = fmt(s.freq) + ((s.name != null && !s.name.trim().isEmpty()) ? " · " + s.name.trim() : "");
        new AlertDialog.Builder(this, LocaleHelper.dialogTheme(this))
                .setTitle(R.string.delete_station_title)
                .setMessage(label)
                .setPositiveButton(R.string.delete_lbl, (d, w) -> {
                    for (String key : new String[]{KEY_FAVS, KEY_ALL}) {
                        List<Station> list = loadStations(key);
                        Station hit = findStation(list, s.tenth());
                        if (hit != null) { list.remove(hit); saveStations(key, list); }
                    }
                    renderFavIconFor(currentDisplayedFreq());
                    renderStations();
                    Toast.makeText(this, getString(R.string.station_deleted_fmt, fmt(s.freq)), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void showManualFreqDialog() {
        EditText edit = new EditText(this);
        edit.setText(fmtNum(currentDisplayedFreq()));
        edit.setHint("89.8");
        edit.setSingleLine(true);
        edit.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        edit.setSelection(edit.getText().length());
        new AlertDialog.Builder(this, LocaleHelper.dialogTheme(this))
                .setTitle(R.string.freq_entry_title)
                .setView(dialogContent(edit))
                .setPositiveButton(R.string.tune_lbl, (d, w) -> {
                    try {
                        double v = Double.parseDouble(edit.getText().toString().trim().replace(",", "."));
                        if (v < Fm.MIN_MHZ || v > Fm.MAX_MHZ) throw new NumberFormatException();
                        double f = Math.round(v * 10) / 10.0;
                        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putFloat("freq", (float) f).apply();
                        if (Fm.get().snapshot().running) Fm.get().tune(f);
                        else Fm.get().preset(f);
                        showFreq(f);
                        renderStations();
                    } catch (Throwable ignored) {
                        Toast.makeText(this, getString(R.string.invalid_freq), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    // Sleep timer now lives in SettingsActivity (shared static timer above).

    // ------------------------------------------------------------- recordings

    private static final int REQ_PICK_FOLDER = 42;

    private static final class RecEntry {
        String name;
        Uri uri;
        File file;
    }

    private List<RecEntry> loadRecordings() {
        List<RecEntry> out = new ArrayList<>();
        java.util.HashSet<String> seen = new java.util.HashSet<>();
        // 1) public Music location via MediaStore
        try {
            String[] proj = {MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME};
            Cursor c = getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj,
                    MediaStore.Audio.Media.RELATIVE_PATH + " LIKE ?",
                    new String[]{"%FM Radio%"},
                    MediaStore.Audio.Media.DATE_ADDED + " DESC");
            if (c != null) {
                int idIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
                int nameIdx = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME);
                while (c.moveToNext()) {
                    String name = c.getString(nameIdx);
                    if (name == null || !seen.add(name)) continue;
                    RecEntry e = new RecEntry();
                    e.name = name;
                    e.uri = android.content.ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, c.getLong(idIdx));
                    out.add(e);
                }
                c.close();
            }
        } catch (Throwable ignored) { }
        // 2) app files dir
        try {
            File dir = getExternalFilesDir(null);
            if (dir != null) {
                File sub = new File(dir, "FM Radio");
                File[] files = sub.listFiles();
                if (files != null) {
                    java.util.Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
                    for (File f : files) {
                        if (!f.getName().endsWith(".wav") || !seen.add(f.getName())) continue;
                        RecEntry e = new RecEntry();
                        e.name = f.getName();
                        e.file = f;
                        out.add(e);
                    }
                }
            }
        } catch (Throwable ignored) { }
        // 3) custom SAF folder
        try {
            String tree = getSharedPreferences(PREFS, MODE_PRIVATE).getString("rec_tree", null);
            if (tree != null) {
                Uri treeUri = Uri.parse(tree);
                Uri parent = DocumentsContract.buildDocumentUriUsingTree(treeUri,
                        DocumentsContract.getTreeDocumentId(treeUri));
                Cursor c = getContentResolver().query(
                        DocumentsContract.buildChildDocumentsUriUsingTree(treeUri,
                                DocumentsContract.getTreeDocumentId(treeUri)),
                        new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                                DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null);
                if (c != null) {
                    int idIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID);
                    int nameIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME);
                    while (c.moveToNext()) {
                        String name = c.getString(nameIdx);
                        if (name == null || !seen.add(name)) continue;
                        RecEntry e = new RecEntry();
                        e.name = name;
                        e.uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, c.getString(idIdx));
                        out.add(e);
                    }
                    c.close();
                }
            }
        } catch (Throwable ignored) { }
        return out;
    }

    private void showRecordingsDialog() {
        final List<RecEntry> recs = loadRecordings();
        AlertDialog.Builder b = new AlertDialog.Builder(this, LocaleHelper.dialogTheme(this))
                .setTitle(R.string.sec_recordings);
        if (recs.isEmpty()) {
            b.setMessage(R.string.no_recordings_main)
                    .setNeutralButton(R.string.save_location, (d, w) -> showRecLocationDialog())
                    .setPositiveButton(R.string.ok, null)
                    .show();
            return;
        }
        String[] labels = new String[recs.size()];
        for (int i = 0; i < recs.size(); i++) labels[i] = recs.get(i).name;
        b.setItems(labels, (d, which) -> openRecording(recs.get(which)))
                .setNeutralButton(R.string.save_location, (dd, w) -> showRecLocationDialog())
                .setPositiveButton(R.string.close, null)
                .show();
        // long-press a row to delete: rebuild with a long-click via list view is
        // not exposed pre-show; deletion lives in the confirm below (tap = play).
    }

    private void openRecording(final RecEntry e) {
        if (e.uri != null) {
            playUri(e.uri);
            return;
        }
        if (e.file != null) {
            MediaScannerConnection.scanFile(this, new String[]{e.file.getAbsolutePath()},
                    new String[]{"audio/wav"}, (path, uri) -> {
                        if (uri != null) playUri(uri);
                        else Toast.makeText(this, path, Toast.LENGTH_LONG).show();
                    });
            return;
        }
        Toast.makeText(this, e.name, Toast.LENGTH_SHORT).show();
    }

    private void playUri(Uri uri) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "audio/*")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, getString(R.string.play_recording)));
        } catch (Throwable t) {
            Toast.makeText(this, getString(R.string.no_player), Toast.LENGTH_SHORT).show();
        }
    }

    private void showRecLocationDialog() {
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        String cur = p.getString("rec_loc", "music");
        String[] labels = {
                getString(R.string.location_music),
                getString(R.string.location_app),
                getString(R.string.location_custom),
        };
        int checked = "app".equals(cur) ? 1 : "custom".equals(cur) ? 2 : 0;
        new AlertDialog.Builder(this, LocaleHelper.dialogTheme(this))
                .setTitle(R.string.rec_location_title)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    d.dismiss();
                    if (which == 2) {
                        try {
                            startActivityForResult(
                                    new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQ_PICK_FOLDER);
                        } catch (Throwable t) {
                            Toast.makeText(this, getString(R.string.picker_unavailable), Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        String mode = which == 1 ? "app" : "music";
                        p.edit().putString("rec_loc", mode).apply();
                        Toast.makeText(this, getString(R.string.location_is, labels[which]), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK_FOLDER || resultCode != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try {
            getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Throwable ignored) { }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString("rec_tree", uri.toString())
                .putString("rec_loc", "custom")
                .apply();
        Toast.makeText(this, R.string.folder_changed, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(closeReceiver); } catch (Throwable ignored) { }
        ui.removeCallbacksAndMessages(null);
        dacHandler.removeCallbacksAndMessages(null);
        // sleep timer is shared/static; closed with the process.
        Fm.get().removeListener(this);
        super.onDestroy();
    }
}
