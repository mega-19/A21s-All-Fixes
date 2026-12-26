package com.a21s.audiotuner;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.slider.Slider;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Per-app media volume (Material 3). Flow:
//   FAB "إضافة تطبيق" -> AddAppActivity picker (search + list) -> app added
//   Tap an added app -> editor dialog (level/balance/bass/treble sliders)
//   "استعادة الكل للافتراضي" -> clears every per-app setting.
// Saved to /data/adb/perapp.conf ("<package>=<level>,<balance>,<bass>,<treble>");
// the module daemon (perapp.sh) applies the level when the app is foregrounded.
public class PerAppActivity extends AppCompatActivity {
    private static final String TAG = "AudioTunerPerApp";
    private static final int MAX_LEVEL = 25;
    private static final String CONF = "/data/adb/perapp.conf";

    private static final class AppCfg {
        int level = 25, balance = 0, bass = 50, treble = 50;
    }

    private final Map<String, AppCfg> perApp = new HashMap<>();
    private LinearLayout listBox;
    private TextView status, emptyText;
    private PackageManager pm;

    private final ActivityResultLauncher<Intent> addLauncher =
        registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
            String pkg = result.getData().getStringExtra(AddAppActivity.EXTRA_PACKAGE);
            if (pkg == null || pkg.isEmpty()) return;
            perApp.put(pkg, new AppCfg());
            applyPerApp();
            refreshAddedList();
            Toast.makeText(this, "تمت إضافة " + labelOf(pkg), Toast.LENGTH_SHORT).show();
        });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_per_app);
        pm = getPackageManager();

        listBox = findViewById(R.id.listBox);
        status = findViewById(R.id.status);
        emptyText = findViewById(R.id.emptyText);

        findViewById(R.id.fabAdd).setOnClickListener(v -> {
            Intent i = new Intent(this, AddAppActivity.class);
            i.putExtra(AddAppActivity.EXTRA_ADDED,
                perApp.keySet().toArray(new String[0]));
            addLauncher.launch(i);
        });
        findViewById(R.id.btnRestoreAll).setOnClickListener(v -> {
            perApp.clear();
            applyPerApp();
            refreshAddedList();
        });

        new Thread(() -> {
            String saved = runShellCapture("cat " + CONF + " 2>/dev/null");
            if (saved != null) {
                for (String line : saved.split("\n")) {
                    AppCfg c = parseLine(line);
                    if (c != null) {
                        int eq = line.indexOf('=');
                        perApp.put(line.substring(0, eq).trim(), c);
                    }
                }
            }
            runOnUiThread(() -> {
                status.setText(perApp.isEmpty()
                    ? "لا يوجد تطبيق مضاف بعد. اضغط «إضافة تطبيق» تحت."
                    : "التطبيقات المضافة: " + perApp.size());
                refreshAddedList();
            });
        }).start();
    }

    private void refreshAddedList() {
        listBox.removeAllViews();
        emptyText.setVisibility(perApp.isEmpty() ? View.VISIBLE : View.GONE);
        if (perApp.isEmpty()) {
            status.setText("لا يوجد تطبيق مضاف بعد. اضغط «إضافة تطبيق» تحت.");
            return;
        }
        List<String> pkgs = new ArrayList<>(perApp.keySet());
        pkgs.sort((a, b) -> labelOf(a).compareToIgnoreCase(labelOf(b)));
        for (String pkg : pkgs) {
            AppCfg c = perApp.get(pkg);
            View card = LayoutInflater.from(this).inflate(R.layout.item_app, listBox, false);
            ImageView iv = card.findViewById(R.id.appIcon);
            try { iv.setImageDrawable(pm.getApplicationIcon(pkg)); } catch (Exception ignored) {}
            ((TextView) card.findViewById(R.id.appName)).setText(labelOf(pkg));
            ((TextView) card.findViewById(R.id.appPkg)).setText(pkg);

            LinearLayout texts = null;
            // summary under package name via a chip row appended to item texts
            LinearLayout parent = (LinearLayout) ((TextView) card.findViewById(R.id.appPkg)).getParent();
            android.widget.LinearLayout chipRow = new android.widget.LinearLayout(this);
            chipRow.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            chipRow.setPadding(0, 10, 0, 0);
            chipRow.addView(chip("الصوت " + c.level + "/" + MAX_LEVEL));
            chipRow.addView(chip("توازن " + c.balance));
            chipRow.addView(chip("باس " + c.bass));
            chipRow.addView(chip("تريبل " + c.treble));
            parent.addView(chipRow);

            card.setOnClickListener(v -> showEditDialog(pkg));
            listBox.addView(card);
        }
        status.setText("التطبيقات المضافة: " + perApp.size());
    }

    private Chip chip(String text) {
        Chip ch = new Chip(this);
        ch.setText(text);
        ch.setClickable(false);
        ch.setEnsureMinTouchTargetSize(false);
        android.widget.LinearLayout.LayoutParams lp =
            new android.widget.LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, 12, 0);
        ch.setLayoutParams(lp);
        return ch;
    }

    // ---------- per-app editor dialog (Material 3) ----------
    private void showEditDialog(String pkg) {
        View box = LayoutInflater.from(this).inflate(R.layout.dialog_edit_app, null, false);
        AppCfg cur = perApp.getOrDefault(pkg, new AppCfg());
        AppCfg work = new AppCfg();
        work.level = cur.level; work.balance = cur.balance;
        work.bass = cur.bass; work.treble = cur.treble;

        ((TextView) box.findViewById(R.id.editTitle)).setText(labelOf(pkg));
        ((TextView) box.findViewById(R.id.editSub)).setText(pkg);

        Slider slLevel = box.findViewById(R.id.sliderLevel);
        Slider slBalance = box.findViewById(R.id.sliderBalance);
        Slider slBass = box.findViewById(R.id.sliderBass);
        Slider slTreble = box.findViewById(R.id.sliderTreble);
        TextView lLevel = box.findViewById(R.id.labelLevel);
        TextView lBalance = box.findViewById(R.id.labelBalance);
        TextView lBass = box.findViewById(R.id.labelBass);
        TextView lTreble = box.findViewById(R.id.labelTreble);
        slLevel.setValue(work.level);
        slBalance.setValue(work.balance);
        slBass.setValue(work.bass);
        slTreble.setValue(work.treble);
        refreshEditLabels(work, lLevel, lBalance, lBass, lTreble);

        Slider.OnChangeListener lis = (s, value, fromUser) -> {
            work.level = Math.round(slLevel.getValue());
            work.balance = Math.round(slBalance.getValue());
            work.bass = Math.round(slBass.getValue());
            work.treble = Math.round(slTreble.getValue());
            refreshEditLabels(work, lLevel, lBalance, lBass, lTreble);
        };
        slLevel.addOnChangeListener(lis);
        slBalance.addOnChangeListener(lis);
        slBass.addOnChangeListener(lis);
        slTreble.addOnChangeListener(lis);

        new MaterialAlertDialogBuilder(this)
            .setTitle("تعديل إعدادات التطبيق")
            .setView(box)
            .setNegativeButton("إلغاء", null)
            .setNeutralButton("حذف من الليست", (d, w) -> {
                perApp.remove(pkg);
                applyPerApp();
                refreshAddedList();
            })
            .setPositiveButton("حفظ", (d, w) -> {
                perApp.put(pkg, work);
                applyPerApp();
                refreshAddedList();
                Toast.makeText(this, "تم حفظ إعدادات " + labelOf(pkg), Toast.LENGTH_SHORT).show();
            })
            .show();
    }

    private void refreshEditLabels(AppCfg w, TextView l1, TextView l2, TextView l3, TextView l4) {
        l1.setText("مستوى الصوت: " + w.level + "/" + MAX_LEVEL);
        l2.setText("التوازن يمين/يسار: " + w.balance);
        l3.setText("الباس: " + w.bass);
        l4.setText("التريبل: " + w.treble);
    }

    // ---------- persistence ----------
    private void applyPerApp() {
        new Thread(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("mkdir -p /data/adb && : > ").append(CONF);
            List<String> pkgs = new ArrayList<>(perApp.keySet());
            Collections.sort(pkgs);
            for (String pkg : pkgs) {
                AppCfg c = perApp.get(pkg);
                sb.append(" && echo '").append(pkg).append("=")
                  .append(c.level).append(",").append(c.balance).append(",")
                  .append(c.bass).append(",").append(c.treble)
                  .append("' >> ").append(CONF);
            }
            sb.append(" && wc -l < ").append(CONF);
            sb.append(" && sh /data/adb/modules/a21s_audio_tuner/perapp-apply.sh && echo OK");
            String out = runShellCapture(sb.toString());
            final String msg;
            if (out != null && out.contains("OK")) {
                msg = perApp.isEmpty() ? "تم مسح كل ضبط التطبيقات" : "تم حفظ ضبط التطبيقات";
            } else {
                msg = "فشل الحفظ — تأكد من منح الروت للبرنامج";
            }
            runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show());
            Log.d(TAG, "perapp apply out=" + out + " count=" + perApp.size());
        }).start();
    }

    private AppCfg parseLine(String line) {
        if (line == null) return null;
        int eq = line.indexOf('=');
        if (eq <= 0) return null;
        String v = line.substring(eq + 1).trim();
        if (v.isEmpty()) return null;
        AppCfg c = new AppCfg();
        try {
            String[] p = v.split("[,:;]");
            c.level = Integer.parseInt(p[0].trim());
            if (p.length > 1) c.balance = Integer.parseInt(p[1].trim());
            if (p.length > 2) c.bass = Integer.parseInt(p[2].trim());
            if (p.length > 3) c.treble = Integer.parseInt(p[3].trim());
        } catch (NumberFormatException e) {
            return null;
        }
        c.level = Math.max(0, Math.min(MAX_LEVEL, c.level));
        c.balance = Math.max(-50, Math.min(50, c.balance));
        c.bass = Math.max(0, Math.min(100, c.bass));
        c.treble = Math.max(0, Math.min(100, c.treble));
        return c;
    }

    private String labelOf(String pkg) {
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) {
            return pkg;
        }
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
