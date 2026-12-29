package com.erion.colorlock;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** Lock screen editor: live preview, tool row, Cancel and Apply. */
public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private boolean enabled, hide, editor;
    private int y, height, width, stroke, color;
    private GlassClock clock;
    private LinearLayout panel;
    private float scale, density;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { prefs = getSharedPreferences("settings", MODE_WORLD_READABLE); }
        catch (SecurityException e) {
            Toast.makeText(this, "Enable ColorLock in LSPosed, then reopen", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        load();
    }

    private void load() {
        enabled = prefs.getBoolean("enabled", true);
        hide = prefs.getBoolean("hide", true);
        editor = prefs.getBoolean("editor", true);
        y = prefs.getInt("y", 120);
        height = prefs.getInt("height", 400);
        width = prefs.getInt("width", 94);
        stroke = prefs.getInt("stroke", 13);
        color = prefs.getInt("color", Color.WHITE);
        build();
    }

    private void build() {
        density = getResources().getDisplayMetrics().density;
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        int ph = (int) (sh * 0.56f), pw = (int) (ph * 9 / 19.5f);
        scale = pw / (float) sw;

        LinearLayout root = column();
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(px(16), px(40), px(16), px(16));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(pill("Cancel", 0xFF3A3A3C, v -> finish()));
        TextView title = label("Lock screen", 18);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(pill("Apply", 0xFF2F7CF6, v -> apply()));
        root.addView(bar);

        FrameLayout phone = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFF1557B8, 0xFF7FB4EA, 0xFF2B3548});
        bg.setCornerRadius(px(24));
        bg.setStroke(px(1), 0x66FFFFFF);
        phone.setBackground(bg);
        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEE, d MMMM");
        date.setFormat24Hour("EEE, d MMMM");
        date.setTextColor(Color.WHITE);
        date.setTextSize(13);
        date.setGravity(Gravity.CENTER);
        date.setTranslationY(ph * 0.09f);
        phone.addView(date, new FrameLayout.LayoutParams(-1, -2));
        clock = new GlassClock(this);
        android.graphics.Bitmap sky = android.graphics.Bitmap.createBitmap(pw, ph, android.graphics.Bitmap.Config.ARGB_8888);
        GradientDrawable paint = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFF1557B8, 0xFF7FB4EA, 0xFF2B3548});
        paint.setBounds(0, 0, pw, ph);
        paint.draw(new android.graphics.Canvas(sky));
        clock.backdrop(sky);
        phone.addView(clock, new FrameLayout.LayoutParams(pw, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(pw, ph);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.setMargins(0, px(16), 0, px(12));
        root.addView(phone, lp);

        panel = column();
        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout tools = new LinearLayout(this);
        String[] names = {"Clock", "Size", "Position", "Color"};
        for (int i = 0; i < names.length; i++) {
            final int tab = i;
            tools.addView(pill(names[i], 0xFF2C2C2E, v -> show(tab)), new LinearLayout.LayoutParams(0, -2, 1));
        }
        root.addView(tools);
        setContentView(root);
        show(0);
        preview();
    }

    private void show(int tab) {
        panel.removeAllViews();
        if (tab == 0) {
            toggle("Glass clock", enabled, on -> enabled = on);
            toggle("Hide Samsung clock", hide, on -> hide = on);
            toggle("Long press opens this editor", editor, on -> editor = on);
        } else if (tab == 1) {
            slider("Height", 100, 450, height, n -> height = n);
            slider("Width", 60, 100, width, n -> width = n);
            slider("Thickness", 8, 34, stroke, n -> stroke = n);
        } else if (tab == 2) {
            slider("Position from top", 40, 400, y, n -> y = n);
        } else {
            LinearLayout row = new LinearLayout(this);
            int[] colors = {Color.WHITE, 0xFFFFD27F, 0xFF9FE8FF, 0xFFFF9EC4, 0xFFB6FF9E, 0xFF000000};
            for (int c : colors) {
                View dot = new View(this);
                GradientDrawable d = new GradientDrawable();
                d.setShape(GradientDrawable.OVAL);
                d.setColor(c);
                d.setStroke(px(2), Color.GRAY);
                dot.setBackground(d);
                dot.setOnClickListener(v -> { color = c; preview(); });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(px(40), px(40));
                p.setMargins(px(6), px(16), px(6), px(16));
                row.addView(dot, p);
            }
            row.setGravity(Gravity.CENTER);
            panel.addView(row);
        }
    }

    private void preview() {
        clock.getLayoutParams().height = (int) (height * density * scale);
        clock.requestLayout();
        clock.setTranslationY(y * density * scale);
        clock.style(width, stroke, color);
        clock.setVisibility(enabled ? View.VISIBLE : View.INVISIBLE);
    }

    private void apply() {
        prefs.edit().putBoolean("enabled", enabled).putBoolean("hide", hide).putBoolean("editor", editor).putInt("y", y)
            .putInt("height", height).putInt("width", width).putInt("stroke", stroke)
            .putInt("color", color).commit();
        try {
            Runtime.getRuntime().exec(new String[]{"su", "-c", "killall com.android.systemui"});
            Toast.makeText(this, "Applied", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Saved. Restart SystemUI yourself (no root)", Toast.LENGTH_LONG).show();
        }
    }

    private int px(int dp) { return (int) (dp * getResources().getDisplayMetrics().density); }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView label(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private TextView pill(String s, int fill, View.OnClickListener click) {
        TextView t = label(s, 13);
        t.setSingleLine(true);
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(px(30));
        t.setBackground(d);
        t.setPadding(px(8), px(10), px(8), px(10));
        t.setOnClickListener(click);
        return t;
    }

    private void toggle(String name, boolean on, java.util.function.Consumer<Boolean> set) {
        Switch s = new Switch(this);
        s.setText(name);
        s.setTextColor(Color.WHITE);
        s.setChecked(on);
        s.setPadding(0, px(10), 0, px(10));
        s.setOnCheckedChangeListener((v, c) -> { set.accept(c); preview(); });
        panel.addView(s);
    }

    private void slider(String name, int min, int max, int value, java.util.function.IntConsumer set) {
        panel.addView(label(name, 13));
        SeekBar s = new SeekBar(this);
        s.setMin(min);
        s.setMax(max);
        s.setProgress(value);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar v, int n, boolean user) { set.accept(n); preview(); }
            public void onStartTrackingTouch(SeekBar v) {}
            public void onStopTrackingTouch(SeekBar v) {}
        });
        panel.addView(s);
    }
}
