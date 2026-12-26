package com.a21s.fm;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.database.Cursor;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

// Settings screen: audio (gain/DAC), recordings, language, theme, sleep timer.
// All strings come from res/values(-ar)/strings.xml so EN/AR switching works.
public class SettingsActivity extends Activity {

    private TextView gainLabel, dacLabel, sleepLabel;
    private SeekBar dacSeek;
    private final Handler dacHandler = new Handler(Looper.getMainLooper());
    private final Runnable dacApply = () -> {
        int v = clampI(dacSeek.getProgress(), 0, 234);
        Fm.get().setDacGain(v);
        getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE).edit().putInt("dac", v).apply();
        renderDac();
    };

    private static int clampI(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LocaleHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTheme(LocaleHelper.appTheme(this));
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        String theme = prefs.getString("theme", "auto");

        setContentView(R.layout.activity_settings);

        gainLabel = findViewById(R.id.gainLabel);
        dacLabel = findViewById(R.id.dacLabel);
        dacSeek = findViewById(R.id.dacSeek);
        sleepLabel = findViewById(R.id.sleepLabel);

        ((ImageButton) findViewById(R.id.btnBack)).setOnClickListener(v -> finish());

        // ---- Audio & gain ----
        renderGain();
        findViewById(R.id.gainUp).setOnClickListener(v -> {
            int g = Math.min(15, Fm.get().snapshot().gain + 1);
            Fm.get().setGain(g);
            prefs.edit().putInt("gain", g).apply();
            renderGain();
        });
        findViewById(R.id.gainDown).setOnClickListener(v -> {
            int g = Math.max(0, Fm.get().snapshot().gain - 1);
            Fm.get().setGain(g);
            prefs.edit().putInt("gain", g).apply();
            renderGain();
        });

        int dac = clampI(prefs.getInt("dac", 130), 0, 234);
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

        // ---- Recordings (self-contained; MainActivity may be stopped) ----
        ((Button) findViewById(R.id.btnRecord)).setOnClickListener(v -> {
            if (Fm.get().isRecording()) {
                String saved = Fm.get().stopRecording();
                if (saved != null) Toast.makeText(this, getString(R.string.rec_saved, saved), Toast.LENGTH_LONG).show();
            } else if (Fm.get().startRecording()) {
                Toast.makeText(this, R.string.rec_started, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, R.string.rec_need_radio, Toast.LENGTH_SHORT).show();
            }
        });
        ((Button) findViewById(R.id.btnRecList)).setOnClickListener(v -> showRecordingsDialog());

        // ---- Language ----
        findViewById(R.id.langEn).setOnClickListener(v -> setLanguage("en"));
        findViewById(R.id.langAr).setOnClickListener(v -> setLanguage("ar"));
        findViewById(R.id.langAuto).setOnClickListener(v -> setLanguage("auto"));
        String langPref = prefs.getString("lang", "auto");
        boolean isAutoLang = !"en".equals(langPref) && !"ar".equals(langPref);
        markSelected(R.id.langEn, "en".equals(langPref) && !isAutoLang);
        markSelected(R.id.langAr, "ar".equals(langPref) && !isAutoLang);
        markSelected(R.id.langAuto, isAutoLang);

        // ---- Theme ----
        findViewById(R.id.themeDay).setOnClickListener(v -> setThemeChoice("day"));
        findViewById(R.id.themeNight).setOnClickListener(v -> setThemeChoice("night"));
        findViewById(R.id.themeAuto).setOnClickListener(v -> setThemeChoice("auto"));
        markSelected(R.id.themeDay, "day".equals(theme));
        markSelected(R.id.themeNight, "night".equals(theme));
        markSelected(R.id.themeAuto, !"day".equals(theme) && !"night".equals(theme));

        // ---- Sleep timer ----
        renderSleep();
        int[] mins = {0, 5, 10, 15, 30, 45, 60, 90, 120};
        int[] ids = {R.id.sleep0, R.id.sleep5, R.id.sleep10, R.id.sleep15, R.id.sleep30,
                     R.id.sleep45, R.id.sleep60, R.id.sleep90, R.id.sleep120};
        for (int i = 0; i < ids.length; i++) {
            final int m = mins[i];
            Button sleepBtn = (Button) findViewById(ids[i]);
            if (m > 0) sleepBtn.setText(getString(R.string.min_short, m));
            sleepBtn.setOnClickListener(v -> setSleepMinutes(m));
        }
        markSleepSelected(prefs.getInt("sleep_mins", 0));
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

    private void renderSleep() {
        int m = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE).getInt("sleep_mins", 0);
        sleepLabel.setText(m <= 0 ? getString(R.string.sleep_off_label)
                : MainActivity.isSleepActive()
                    ? getString(R.string.sleep_on_label, m)
                    : getString(R.string.sleep_set_fmt, m));
    }

    private void setSleepMinutes(int m) {
        getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE).edit().putInt("sleep_mins", m).apply();
        if (m <= 0) {
            MainActivity.cancelSleepTimer();
            Toast.makeText(this, R.string.sleep_cancelled_toast, Toast.LENGTH_SHORT).show();
        } else {
            MainActivity.startSleepTimer(this, m);
            Toast.makeText(this, getString(R.string.sleep_set_toast, m), Toast.LENGTH_SHORT).show();
        }
        markSleepSelected(m);
        renderSleep();
        // Keep the main screen status in sync when it's alive.
        setResult(RESULT_OK);
    }

    private void markSleepSelected(int m) {
        int[] mins = {0, 5, 10, 15, 30, 45, 60, 90, 120};
        int[] ids = {R.id.sleep0, R.id.sleep5, R.id.sleep10, R.id.sleep15, R.id.sleep30,
                     R.id.sleep45, R.id.sleep60, R.id.sleep90, R.id.sleep120};
        for (int i = 0; i < ids.length; i++) {
            findViewById(ids[i]).setSelected(mins[i] == m);
        }
    }

    private void markSelected(int id, boolean sel) {
        android.view.View v = findViewById(id);
        if (v instanceof android.widget.RadioButton) ((android.widget.RadioButton) v).setChecked(sel);
        else if (v != null) v.setSelected(sel);
    }

    // (selection visuals are driven by markSelected / setSelected above)

    private void setThemeChoice(String t) {
        getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE).edit().putString("theme", t).apply();
        markSelected(R.id.themeDay, "day".equals(t));
        markSelected(R.id.themeNight, "night".equals(t));
        markSelected(R.id.themeAuto, "auto".equals(t));
        recreate();
    }

    private void setLanguage(String lang) {
        getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE).edit().putString("lang", lang).apply();
        markSelected(R.id.langEn, "en".equals(lang));
        markSelected(R.id.langAr, "ar".equals(lang));
        markSelected(R.id.langAuto, "auto".equals(lang));
        recreate();
    }

    // ------------------------------------------------------------- recordings
    private static final int REQ_PICK_FOLDER = 42;

    private static final class RecEntry {
        String name;
        Uri uri;
        File file;
    }

    private List<RecEntry> loadRecordings() {
        List<RecEntry> out = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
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
                    e.uri = Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            String.valueOf(c.getLong(idIdx)));
                    out.add(e);
                }
                c.close();
            }
        } catch (Throwable ignored) { }
        try {
            SharedPreferences p = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
            String tree = p.getString("rec_tree", null);
            if (tree != null) {
                Uri treeUri = Uri.parse(tree);
                Cursor c = getContentResolver().query(
                        DocumentsContract.buildChildDocumentsUriUsingTree(treeUri,
                                DocumentsContract.getTreeDocumentId(treeUri)),
                        new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                                DocumentsContract.Document.COLUMN_DISPLAY_NAME},
                        null, null, DocumentsContract.Document.COLUMN_LAST_MODIFIED + " DESC");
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
            b.setMessage(R.string.no_recordings)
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
            Toast.makeText(this, R.string.no_player, Toast.LENGTH_SHORT).show();
        }
    }

    private void showRecLocationDialog() {
        SharedPreferences p = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        String cur = p.getString("rec_loc", "music");
        String[] labels = {
                getString(R.string.location_music),
                getString(R.string.location_app),
                getString(R.string.location_custom),
        };
        int checked = "app".equals(cur) ? 1 : "custom".equals(cur) ? 2 : 0;
        new AlertDialog.Builder(this, LocaleHelper.dialogTheme(this))
                .setTitle(R.string.save_location)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    d.dismiss();
                    if (which == 2) {
                        try {
                            startActivityForResult(
                                    new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), REQ_PICK_FOLDER);
                        } catch (Throwable t) {
                            Toast.makeText(this, R.string.picker_unavailable, Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        String mode = which == 1 ? "app" : "music";
                        p.edit().putString("rec_loc", mode).apply();
                        Toast.makeText(this, getString(R.string.location_is, labels[which]), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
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
        getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE).edit()
                .putString("rec_tree", uri.toString())
                .putString("rec_loc", "custom")
                .apply();
        Toast.makeText(this, R.string.folder_changed, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderGain();
        renderDac();
        renderSleep();
    }
}
