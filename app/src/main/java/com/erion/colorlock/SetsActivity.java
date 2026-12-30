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
        int cw = screenW * 58 / 100;
        int ch = Math.min((int) (cw * 2.16f), screenH * 62 / 100);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(0, px(34), 0, px(24));

        TextView title = text("Your looks", 25);
        title.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL));
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-1, px(48));
        titleLp.setMargins(px(20), 0, px(20), 0);
        root.addView(title, titleLp);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Math.max(px(12), (screenW - cw) / 2 - px(8)), px(18),
            Math.max(px(12), (screenW - cw) / 2 - px(8)), px(18));
        int active = index.getInt("active", 1), last = 0;
        for (String value : index.getString("ids", "1").split(",")) {
            try {
                int id = Integer.parseInt(value);
                last = Math.max(last, id);
                row.addView(card(id, cw, ch, id == active), space(cw));
            } catch (NumberFormatException ignored) {}
        }

        final int next = last + 1;
        FrameLayout add = new FrameLayout(this);
        add.setBackground(shape(0xFF1C1C1E, 28));
        add.setForeground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x22FFFFFF), null, shape(Color.WHITE, 28)));
        TextView plus = text("+", 34);
        plus.setTextColor(0xFFE8E8EA);
        TextView addLabel = text("New look", 14);
        addLabel.setTextColor(0xFFB8B8BD);
        LinearLayout addContent = new LinearLayout(this);
        addContent.setGravity(Gravity.CENTER);
        addContent.setOrientation(LinearLayout.VERTICAL);
        addContent.addView(plus);
        addContent.addView(addLabel);
        add.addView(addContent, new FrameLayout.LayoutParams(-1, -1));
        add.setOnClickListener(v -> {
            copy(settings, getSharedPreferences("set_" + next, MODE_PRIVATE));
            index.edit().putString("ids", index.getString("ids", "1") + "," + next).commit();
            edit(next);
        });
        row.addView(add, space(cw));

        HorizontalScrollView horizontal = new HorizontalScrollView(this);
        horizontal.setHorizontalScrollBarEnabled(false);
        horizontal.setClipToPadding(false);
        horizontal.addView(row);
        root.addView(horizontal);

        TextView hint = text("Tap a look to edit it", 13);
        hint.setTextColor(0xFFD0D0D4);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(-1, px(38));
        hintLp.setMargins(0, px(2), 0, px(8));
        root.addView(hint, hintLp);

        studio(root);

        ScrollView page = new ScrollView(this);
        page.setFillViewport(true);
        page.setBackgroundColor(Color.BLACK);
        page.setVerticalScrollBarEnabled(false);
        page.addView(root);
        setContentView(page);
    }

    // Phone-wide effects. Each row keeps the existing preference and reload behaviour,
    // but presents the controls as one calm, full-width NEXT OS-inspired settings surface.
    private void studio(LinearLayout root) {
        final SharedPreferences extras = getSharedPreferences("extras", MODE_WORLD_READABLE);
        String[][] rows = {
            {"aod", "Always-on display", "Glass clock while the screen is dimmed"},
            {"finger", "Fingerprint light", "Light burst when the sensor feels your finger"},
            {"charge", "Charging animation", "Plays on the lock screen when you plug in"}
        };

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(shape(0xFF1C1C1E, 28));
        panel.setPadding(px(20), px(8), px(18), px(8));

        for (int i = 0; i < rows.length; i++) {
            final String key = rows[i][0];
            LinearLayout item = new LinearLayout(this);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setPadding(0, px(17), 0, px(17));

            LinearLayout copy = new LinearLayout(this);
            copy.setOrientation(LinearLayout.VERTICAL);
            copy.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = text(rows[i][1], 16);
            name.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            name.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            TextView detail = text(rows[i][2], 13);
            detail.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            detail.setTextColor(0xFFB9B9BE);
            detail.setPadding(0, px(3), px(8), 0);
            copy.addView(name);
            copy.addView(detail);
            item.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));

            Switch sw = new Switch(this);
            sw.setChecked(extras.getBoolean(key, true));
            sw.setContentDescription(rows[i][1]);
            tintSwitch(sw);
            sw.setOnCheckedChangeListener((button, on) -> {
                extras.edit().putBoolean(key, on).commit();
                sendBroadcast(new Intent("com.erion.colorlock.RELOAD").setPackage("com.android.systemui"));
            });
            item.addView(sw, new LinearLayout.LayoutParams(-2, -2));
            item.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
            panel.addView(item, new LinearLayout.LayoutParams(-1, -2));

            if (i < rows.length - 1) {
                View divider = new View(this);
                divider.setBackgroundColor(0x22FFFFFF);
                LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1, px(1));
                panel.addView(divider, line);
            }
        }

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(px(16), px(20), px(16), px(16));
        root.addView(panel, lp);
    }

    private void tintSwitch(Switch sw) {
        int[][] states = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new android.content.res.ColorStateList(states,
            new int[]{0xFFFFFFFF, 0xFFD1D1D6}));
        sw.setTrackTintList(new android.content.res.ColorStateList(states,
            new int[]{0xFF2F7CF6, 0xFF636366}));
        sw.setTrackTintMode(android.graphics.PorterDuff.Mode.SRC);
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
