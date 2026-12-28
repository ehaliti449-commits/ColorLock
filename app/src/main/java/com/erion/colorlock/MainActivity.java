package com.erion.colorlock;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.*;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout box;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 160, 48, 48);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
        try {
            prefs = getSharedPreferences("settings", MODE_WORLD_READABLE);
        } catch (SecurityException e) {
            text("Enable ColorLock in LSPosed, then reopen the app.");
            return;
        }
        text("Lock screen");
        toggle("enabled", "Show ColorLock clock");
        toggle("hide", "Hide Samsung clock");
        slider("size", "Size", 60, 160, 110);
        slider("y", "Position from top", 0, 400, 120);
        text("Restart SystemUI or reboot to apply.\n\nAOD: coming soon\nHome screen: coming soon");
    }

    private void text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(18);
        t.setPadding(0, 32, 0, 16);
        box.addView(t);
    }

    private void toggle(String key, String label) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setChecked(prefs.getBoolean(key, false));
        s.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean(key, on).apply());
        box.addView(s);
    }

    private void slider(String key, String label, int min, int max, int def) {
        text(label);
        SeekBar s = new SeekBar(this);
        s.setMin(min);
        s.setMax(max);
        s.setProgress(prefs.getInt(key, def));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar v, int p, boolean u) { prefs.edit().putInt(key, p).apply(); }
            public void onStartTrackingTouch(SeekBar v) {}
            public void onStopTrackingTouch(SeekBar v) {}
        });
        box.addView(s);
    }
}
