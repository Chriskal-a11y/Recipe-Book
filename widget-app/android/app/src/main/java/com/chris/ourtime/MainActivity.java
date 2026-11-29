package com.chris.ourtime;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalTime;

/** Settings screen: permissions, her widget script, dates and schedule. */
public class MainActivity extends Activity {
    Store s;
    LinearLayout col;
    TextView status;
    EditText contract, sleepFrom, sleepTo, schedule, pair;
    Button calBtn, exactBtn;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        s = new Store(this);
        ScrollView sv = new ScrollView(this);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        col.setPadding(pad, pad, pad, pad);
        sv.addView(col);
        setContentView(sv);

        TextView title = text("Our Time", 26); title.setTypeface(null, Typeface.BOLD);
        text("Add the \"Her time\" widget to your home screen: long-press an empty spot, tap Widgets, find Our Time.", 14);
        status = text("", 13);

        calBtn = button("1. Allow calendar access", v -> requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, 1));
        exactBtn = button("2. Allow exact timing (colour changes right on time)", v -> {
            if (Build.VERSION.SDK_INT >= 31)
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
        });
        button("3. Send her the widget script", v -> shareScript());
        button("Copy her widget script", v -> {
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("script", script()));
            toast("Script copied");
        });
        button("Sync now", v -> new Thread(() -> {
            String r = Sync.run(getApplicationContext());
            runOnUiThread(() -> { toast(r); refresh(); });
        }).start());

        header("Contract end date (YYYY-MM-DD)");
        contract = edit(s.contractEnd(), false);
        header("Your sleep hours (your time)");
        sleepFrom = edit(s.sleepFrom(), false);
        sleepTo = edit(s.sleepTo(), false);
        header("Her schedule (her local time)");
        schedule = edit(s.schedule(), true);
        header("Pair code (links you with her widget; change only if you know why)");
        pair = edit(s.pairCode(), false);
        button("Save", v -> save());

        SyncJob.schedule(this);
        SyncJob.runNow(this);
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        SyncJob.schedule(this);
        SyncJob.runNow(this);
        refresh();
    }

    void refresh() {
        boolean cal = checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED;
        calBtn.setText(cal ? "✓ Calendar access allowed" : "1. Allow calendar access");
        calBtn.setEnabled(!cal);
        boolean exact = Build.VERSION.SDK_INT < 31 || getSystemService(AlarmManager.class).canScheduleExactAlarms();
        exactBtn.setText(exact ? "✓ Exact timing allowed" : "2. Allow exact timing (colour changes right on time)");
        exactBtn.setEnabled(!exact);
        status.setText("Last sync: " + s.get("last_sync", "not yet"));
    }

    void save() {
        try {
            LocalDate.parse(contract.getText().toString().trim());
            LocalTime.parse(sleepFrom.getText().toString().trim());
            LocalTime.parse(sleepTo.getText().toString().trim());
        } catch (Exception e) { toast("Check the date (2027-04-05) and times (00:00)"); return; }
        Schedule sch = new Schedule(schedule.getText().toString());
        if (!sch.errors.isEmpty()) { toast(sch.errors.get(0)); return; }
        s.put("contract_end", contract.getText().toString().trim());
        s.put("sleep_from", sleepFrom.getText().toString().trim());
        s.put("sleep_to", sleepTo.getText().toString().trim());
        s.put("schedule", schedule.getText().toString());
        String pc = pair.getText().toString().trim();
        if (pc.length() >= 16) s.put("pair_code", pc);
        toast("Saved");
        Updater.render(this);
        SyncJob.runNow(this);
    }

    String script() {
        try (InputStream in = getAssets().open("her_widget.js")) {
            String t = new String(in.readAllBytes(), "UTF-8");
            return t.replace("__PAIR_CODE__", s.pairCode());
        } catch (Exception e) { return ""; }
    }

    void shareScript() {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, script());
        startActivity(Intent.createChooser(i, "Send widget script"));
    }

    int dp(int x) { return Math.round(x * getResources().getDisplayMetrics().density); }
    void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_LONG).show(); }

    TextView text(String t, int sp) {
        TextView v = new TextView(this); v.setText(t); v.setTextSize(sp); v.setPadding(0, dp(6), 0, dp(6));
        col.addView(v); return v;
    }
    void header(String t) { TextView v = text(t, 15); v.setTypeface(null, Typeface.BOLD); v.setPadding(0, dp(16), 0, dp(4)); }
    Button button(String t, View.OnClickListener l) {
        Button b = new Button(this); b.setText(t); b.setAllCaps(false); b.setOnClickListener(l); col.addView(b); return b;
    }
    EditText edit(String val, boolean multi) {
        EditText e = new EditText(this); e.setText(val);
        if (multi) {
            e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            e.setTypeface(Typeface.MONOSPACE); e.setTextSize(13); e.setMinLines(6);
        } else e.setSingleLine(true);
        col.addView(e); return e;
    }
}
