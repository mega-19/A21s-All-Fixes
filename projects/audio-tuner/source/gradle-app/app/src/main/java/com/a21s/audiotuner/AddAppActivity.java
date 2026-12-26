package com.a21s.audiotuner;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Picker screen: every app that can actually be opened (has a launcher
// intent), minus the ones already added. Tapping a row returns its package
// via setResult(RESULT_OK) with extra "package".
// Visibility: manifest declares QUERY_ALL_PACKAGES, without which Android
// 11+ hides almost all installed apps from getInstalledApplications().
public class AddAppActivity extends AppCompatActivity {
    public static final String EXTRA_PACKAGE = "package";
    public static final String EXTRA_ADDED = "added";

    private static final class Row {
        final String pkg, name;
        Row(String p, String n) { pkg = p; name = n; }
    }

    private final List<Row> allRows = new ArrayList<>();
    private final List<Row> shown = new ArrayList<>();
    private PackageManager pm;
    private AppsAdapter adapter;
    private TextView countText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_app);
        pm = getPackageManager();

        Set<String> added = new HashSet<>();
        String[] extra = getIntent().getStringArrayExtra(EXTRA_ADDED);
        if (extra != null) Collections.addAll(added, extra);

        // Openable apps only (launcher entry), so the list matches what the
        // user can actually foreground.
        List<ApplicationInfo> apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        for (ApplicationInfo ai : apps) {
            String pkg = ai.packageName;
            if (added.contains(pkg)) continue;
            if (pm.getLaunchIntentForPackage(pkg) == null) continue;
            allRows.add(new Row(pkg, pm.getApplicationLabel(ai).toString()));
        }
        Collections.sort(allRows, (a, b) -> a.name.compareToIgnoreCase(b.name));

        countText = findViewById(R.id.countText);
        ListView list = findViewById(R.id.appList);
        adapter = new AppsAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, pos, id) -> {
            Row r = shown.get(pos);
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_PACKAGE, r.pkg));
            finish();
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        TextInputEditText search = findViewById(R.id.search);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { applyFilter(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });
        applyFilter("");
    }

    private void applyFilter(String qRaw) {
        String q = qRaw == null ? "" : qRaw.trim().toLowerCase();
        shown.clear();
        for (Row r : allRows) {
            if (q.isEmpty() || r.name.toLowerCase().contains(q) || r.pkg.toLowerCase().contains(q)) {
                shown.add(r);
            }
        }
        if (adapter != null) adapter.notifyDataSetChanged();
        if (countText != null) {
            countText.setText(shown.isEmpty()
                ? (allRows.isEmpty() ? "لا توجد تطبيقات قابلة للإضافة" : "لا توجد نتائج مطابقة")
                : "التطبيقات المتاحة: " + shown.size());
        }
    }

    private final class AppsAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int p) { return shown.get(p); }
        @Override public long getItemId(int p) { return p; }
        @Override public View getView(int pos, View convert, ViewGroup parent) {
            View v = convert;
            if (v == null) {
                v = LayoutInflater.from(AddAppActivity.this)
                    .inflate(R.layout.item_app, parent, false);
            }
            Row r = shown.get(pos);
            ImageView icon = v.findViewById(R.id.appIcon);
            try { icon.setImageDrawable(pm.getApplicationIcon(r.pkg)); }
            catch (Exception e) { icon.setImageDrawable(null); }
            ((TextView) v.findViewById(R.id.appName)).setText(r.name);
            ((TextView) v.findViewById(R.id.appPkg)).setText(r.pkg);
            return v;
        }
    }
}
