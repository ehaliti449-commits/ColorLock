package com.erion.colorlock;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.*;

/** Saved looks as swipeable cards. Each look is its own preferences file plus a wallpaper. */
public class SetsActivity extends Activity {
    private SharedPreferences settings, index;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { settings = getSharedPreferences("settings", MODE_WORLD_READABLE); }
        catch (SecurityException e) {
            Toast.makeText(this, "Enable Flowix in LSPosed, then reopen", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        index = getSharedPreferences("sets", MODE_PRIVATE);
        if (index.getString("ids", "").isEmpty()) {
            copy(settings, getSharedPreferences("set_1", MODE_PRIVATE));
            index.edit().putString("ids", "1").putInt("active", 1).commit();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (settings != null) show();
    }

    static void copy(SharedPreferences from, SharedPreferences to) {
        SharedPreferences.Editor e = to.edit().clear();
        for (java.util.Map.Entry<String, ?> v : from.getAll().entrySet()) {
            Object o = v.getValue();
            if (o instanceof Boolean) e.putBoolean(v.getKey(), (Boolean) o);
            else if (o instanceof Integer) e.putInt(v.getKey(), (Integer) o);
        }
        e.commit();
    }

    static File wallpaper(Context c, int id) { return new File(c.getFilesDir(), "set_" + id + ".jpg"); }

    private void show() {
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int cw = screenW * 58 / 100, ch = cw * screenH / screenW;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(0, px(48), 0, px(16));
        root.addView(text("Your looks", 22));

        LinearLayout row = new LinearLayout(this);
        row.setPadding((screenW - cw) / 2, px(24), (screenW - cw) / 2, px(24));
        int active = index.getInt("active", 1), last = 0;
        for (String s : index.getString("ids", "1").split(",")) {
            int id = Integer.parseInt(s);
            last = Math.max(last, id);
            row.addView(card(id, cw, ch, id == active), space(cw));
        }
        final int next = last + 1;
        TextView add = text("+\nNew look", 20);
        add.setBackground(shape(0xFF1C1C1E, 28));
        add.setOnClickListener(v -> {
            copy(settings, getSharedPreferences("set_" + next, MODE_PRIVATE));
            index.edit().putString("ids", index.getString("ids", "1") + "," + next).commit();
            edit(next);
        });
        row.addView(add, space(cw));
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.addView(row);
        root.addView(scroll);
        root.addView(text("Tap a look to edit it", 12));
        studio(root);
        ScrollView page = new ScrollView(this);
        page.setBackgroundColor(Color.BLACK);
        page.addView(root);
        setContentView(page);
    }

    // Phone-wide effects. Kept apart from the looks, so switching looks doesn't reset them.
    private void studio(LinearLayout root) {
        final SharedPreferences extras = getSharedPreferences("extras", MODE_WORLD_READABLE);
        String[][] rows = {
            {"aod", "Always-on display", "Glass clock while the screen is dimmed"},
            {"finger", "Fingerprint light", "Light burst when the sensor feels your finger"},
            {"charge", "Charging animation", "Plays on the lock screen when you plug in"}};
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(shape(0xFF1C1C1E, 28));
        panel.setPadding(px(20), px(8), px(20), px(8));
        for (String[] r : rows) {
            Switch sw = new Switch(this);
            sw.setText(r[1] + "\n" + r[2]);
            sw.setTextColor(Color.WHITE);
            sw.setTextSize(15);
            sw.setPadding(0, px(14), 0, px(14));
            sw.setChecked(extras.getBoolean(r[0], true));
            sw.setOnCheckedChangeListener((v, on) -> {
                extras.edit().putBoolean(r[0], on).commit();
                sendBroadcast(new Intent("com.erion.colorlock.RELOAD").setPackage("com.android.systemui"));
            });
            {
                int[][] states = {{android.R.attr.state_checked}, {}};
                sw.setThumbTintList(new android.content.res.ColorStateList(states, new int[]{0xFFFFFFFF, 0xFFD1D1D6}));
                sw.setTrackTintList(new android.content.res.ColorStateList(states, new int[]{0xFF2F7CF6, 0xFF636366}));
                sw.setTrackTintMode(android.graphics.PorterDuff.Mode.SRC);
            }
            panel.addView(sw);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(px(16), px(24), px(16), px(16));
        root.addView(panel, lp);
    }

    private View card(int id, int cw, int ch, boolean active) {
        SharedPreferences set = getSharedPreferences("set_" + id, MODE_PRIVATE);
        FrameLayout card = new FrameLayout(this);
        card.setBackground(shape(0xFF26364F, 28));
        card.setClipToOutline(true);
        Bitmap pic = BitmapFactory.decodeFile(wallpaper(this, id).getPath());
        float scale = cw / (float) getResources().getDisplayMetrics().widthPixels;
        float d = getResources().getDisplayMetrics().density;
        GlassClock clock = new GlassClock(this);
        if (pic != null) {
            ImageView image = new ImageView(this);
            image.setImageBitmap(pic);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(image, new FrameLayout.LayoutParams(-1, -1));
            Bitmap small = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888);
            float z = Math.max(cw / (float) pic.getWidth(), ch / (float) pic.getHeight());
            Matrix m = new Matrix();
            m.setScale(z, z);
            m.postTranslate((cw - pic.getWidth() * z) / 2, (ch - pic.getHeight() * z) / 2);
            new Canvas(small).drawBitmap(pic, m, new Paint(Paint.FILTER_BITMAP_FLAG));
            clock.backdrop(small);
        }
        clock.style(set.getInt("width", 94), set.getInt("stroke", 15), set.getInt("color", Color.WHITE));
        clock.look(set.getInt("look", 0));
        card.addView(clock, new FrameLayout.LayoutParams(cw, (int) (set.getInt("height", 400) * d * scale)));
        clock.setTranslationY(set.getInt("y", 120) * d * scale);

        TextView use = text(active ? "\u2713 In use" : "Use", 14);
        use.setBackground(shape(active ? 0x88000000 : 0xFF2F7CF6, 24));
        use.setPadding(px(22), px(9), px(22), px(9));
        use.setOnClickListener(v -> use(id));
        FrameLayout.LayoutParams low = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        low.bottomMargin = px(14);
        card.addView(use, low);
        if (!active) {
            TextView bin = text("\u2715", 16);
            bin.setBackground(shape(0x88000000, 20));
            bin.setOnClickListener(v -> delete(id));
            FrameLayout.LayoutParams top = new FrameLayout.LayoutParams(px(36), px(36), Gravity.TOP | Gravity.END);
            top.setMargins(px(10), px(10), px(10), px(10));
            card.addView(bin, top);
        }
        card.setOnClickListener(v -> edit(id));
        return card;
    }

    private void edit(int id) {
        startActivity(new Intent(this, MainActivity.class).putExtra("set", id));
    }

    private void use(int id) {
        copy(getSharedPreferences("set_" + id, MODE_PRIVATE), settings);
        index.edit().putInt("active", id).commit();
        try {
            Bitmap pic = BitmapFactory.decodeFile(wallpaper(this, id).getPath());
            if (pic != null) WallpaperManager.getInstance(this).setBitmap(pic, null, true, WallpaperManager.FLAG_LOCK);
            sendBroadcast(new Intent("com.erion.colorlock.RELOAD").setPackage("com.android.systemui"));
        } catch (IOException e) {
            Toast.makeText(this, "Could not apply: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        show();
    }

    private void delete(int id) {
        StringBuilder keep = new StringBuilder();
        for (String s : index.getString("ids", "1").split(","))
            if (Integer.parseInt(s) != id) keep.append(keep.length() > 0 ? "," : "").append(s);
        index.edit().putString("ids", keep.toString()).commit();
        deleteSharedPreferences("set_" + id);
        wallpaper(this, id).delete();
        show();
    }

    private int px(int dp) { return (int) (dp * getResources().getDisplayMetrics().density); }

    private LinearLayout.LayoutParams space(int width) {
        int ch = width * getResources().getDisplayMetrics().heightPixels / getResources().getDisplayMetrics().widthPixels;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, ch);
        p.setMargins(px(8), 0, px(8), 0);
        return p;
    }

    private GradientDrawable shape(int fill, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(px(radius));
        return g;
    }

    private TextView text(String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        return t;
    }
}
