package com.erion.colorlock;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.Date;

/**
 * FLOWIX saved looks. A visual-first gallery with full-bleed lock-screen previews.
 * Existing preference keys and apply/edit/delete flows are retained.
 */
public class SetsActivity extends Activity {
    private SharedPreferences settings, index;
    private int screenW, screenH;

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

    static File wallpaper(Context c, int id) {
        return new File(c.getFilesDir(), "set_" + id + ".jpg");
    }

    private void show() {
        screenW = getResources().getDisplayMetrics().widthPixels;
        screenH = getResources().getDisplayMetrics().heightPixels;
        int cardW = (int) (screenW * .64f);
        int cardH = (int) (cardW * 2.08f);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.BLACK);
        page.setPadding(0, px(30), 0, px(26));
        page.setClipChildren(false);

        TextView title = text("Your looks", 27, Color.WHITE, Gravity.CENTER);
        title.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-1, px(54));
        titleLp.setMargins(px(18), 0, px(18), 0);
        page.addView(title, titleLp);

        LinearLayout rail = new LinearLayout(this);
        rail.setGravity(Gravity.CENTER_VERTICAL);
        rail.setPadding(Math.max(px(14), (screenW - cardW) / 2 - px(8)), px(18),
            Math.max(px(14), (screenW - cardW) / 2 - px(8)), px(14));
        rail.setClipChildren(false);
        int active = index.getInt("active", 1);
        int last = 0;
        String ids = index.getString("ids", "1");
        for (String raw : ids.split(",")) {
            try {
                int id = Integer.parseInt(raw.trim());
                last = Math.max(last, id);
                rail.addView(card(id, cardW, cardH, id == active), cardSpace(cardW, cardH));
            } catch (NumberFormatException ignored) {}
        }

        final int next = last + 1;
        FrameLayout add = new FrameLayout(this);
        add.setBackground(shape(0xFF19191B, 30));
        add.setClipToOutline(true);
        LinearLayout addBody = new LinearLayout(this);
        addBody.setOrientation(LinearLayout.VERTICAL);
        addBody.setGravity(Gravity.CENTER);
        TextView plus = text("+", 42, Color.WHITE, Gravity.CENTER);
        TextView addTitle = text("Create look", 15, 0xFFE4E4E7, Gravity.CENTER);
        addBody.addView(plus);
        addBody.addView(addTitle);
        add.addView(addBody, new FrameLayout.LayoutParams(-1, -1));
        add.setOnClickListener(v -> {
            copy(settings, getSharedPreferences("set_" + next, MODE_PRIVATE));
            index.edit().putString("ids", index.getString("ids", "1") + "," + next).commit();
            edit(next);
        });
        rail.addView(add, cardSpace(cardW, cardH));

        HorizontalScrollView carousel = new HorizontalScrollView(this);
        carousel.setHorizontalScrollBarEnabled(false);
        carousel.setClipToPadding(false);
        carousel.setFillViewport(false);
        carousel.addView(rail);
        page.addView(carousel);

        TextView hint = text("Tap a look to edit it", 14, 0xFFD0D0D4, Gravity.CENTER);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(-1, px(42));
        hintLp.setMargins(0, px(2), 0, px(8));
        page.addView(hint, hintLp);

        featureSection(page);

        ScrollView scroller = new ScrollView(this);
        scroller.setFillViewport(true);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.setBackgroundColor(Color.BLACK);
        scroller.addView(page);
        setContentView(scroller);
    }

    private View card(int id, int cw, int ch, boolean active) {
        SharedPreferences set = getSharedPreferences("set_" + id, MODE_PRIVATE);
        FrameLayout card = new FrameLayout(this);
        card.setBackground(shape(0xFF26364F, 30));
        card.setClipToOutline(true);
        card.setElevation(px(2));

        Bitmap pic = BitmapFactory.decodeFile(wallpaper(this, id).getPath());
        if (pic != null) {
            ImageView image = new ImageView(this);
            image.setImageBitmap(pic);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(image, new FrameLayout.LayoutParams(-1, -1));
        } else {
            GradientDrawable fallback = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF173A75, 0xFF718EBB, 0xFF18202D});
            card.setBackground(fallback);
        }

        View shade = new View(this);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0x33000000, 0x00000000, 0x11000000, 0x99000000}));
        card.addView(shade, new FrameLayout.LayoutParams(-1, -1));

        TextView date = text(DateFormat.format("EEE, d MMMM", new Date()).toString(),
            14, 0xFFF7F7F7, Gravity.CENTER);
        date.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        FrameLayout.LayoutParams dateLp = new FrameLayout.LayoutParams(-1, px(42), Gravity.TOP);
        dateLp.setMargins(px(12), px(30), px(12), 0);
        card.addView(date, dateLp);

        GlassClock clock = new GlassClock(this);
        Bitmap preview = pic != null ? crop(pic, cw, ch) : null;
        if (preview != null) clock.backdrop(preview);
        clock.style(set.getInt("width", 94), set.getInt("stroke", 15), set.getInt("color", Color.WHITE));
        clock.look(set.getInt("look", 0));
        clock.battery(set.getBoolean("battery", false));
        FrameLayout.LayoutParams clockLp = new FrameLayout.LayoutParams(cw, (int) (ch * .64f), Gravity.TOP);
        clockLp.setMargins(0, (int) (ch * .14f), 0, 0);
        card.addView(clock, clockLp);

        TextView state = text(active ? "✓  In use" : "Use this look", 14, Color.WHITE, Gravity.CENTER);
        state.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        state.setBackground(shape(active ? 0xB8000000 : 0xE52F7CF6, 28));
        state.setPadding(px(22), px(10), px(22), px(10));
        state.setOnClickListener(v -> use(id));
        FrameLayout.LayoutParams stateLp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        stateLp.bottomMargin = px(18);
        card.addView(state, stateLp);

        if (!active) {
            TextView bin = text("×", 22, Color.WHITE, Gravity.CENTER);
            bin.setBackground(shape(0x88000000, 30));
            FrameLayout.LayoutParams binLp = new FrameLayout.LayoutParams(px(38), px(38), Gravity.TOP | Gravity.END);
            binLp.setMargins(0, px(12), px(12), 0);
            card.addView(bin, binLp);
            bin.setOnClickListener(v -> delete(id));
        }
        card.setOnClickListener(v -> edit(id));
        return card;
    }

    private void featureSection(LinearLayout page) {
        TextView heading = text("Lock screen features", 21, Color.WHITE, Gravity.START | Gravity.CENTER_VERTICAL);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams h = new LinearLayout.LayoutParams(-1, px(54));
        h.setMargins(px(22), px(8), px(22), px(8));
        page.addView(heading, h);

        final SharedPreferences extras = getSharedPreferences("extras", MODE_WORLD_READABLE);
        String[][] rows = {
            {"aod", "Always-on display", "Glass clock while the screen is dimmed", "◉"},
            {"finger", "Fingerprint light", "Light burst when the sensor feels your finger", "✧"},
            {"charge", "Charging animation", "Plays on the lock screen when you plug in", "ϟ"}
        };

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(shape(0xFF1C1C1E, 28));
        panel.setPadding(px(20), px(6), px(18), px(6));

        for (int i = 0; i < rows.length; i++) {
            final String key = rows[i][0];
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(0, px(15), 0, px(15));

            TextView symbol = text(rows[i][3], 23, 0xFFB7C9FF, Gravity.CENTER);
            symbol.setBackground(shape(0xFF292A30, 18));
            item.addView(symbol, new LinearLayout.LayoutParams(px(48), px(48)));

            LinearLayout copy = new LinearLayout(this);
            copy.setOrientation(LinearLayout.VERTICAL);
            copy.setPadding(px(14), 0, px(8), 0);
            TextView name = text(rows[i][1], 16, Color.WHITE, Gravity.START);
            name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            TextView detail = text(rows[i][2], 13, 0xFFB8B8BE, Gravity.START);
            detail.setPadding(0, px(3), 0, 0);
            copy.addView(name);
            copy.addView(detail);
            item.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));

            Switch sw = new Switch(this);
            sw.setChecked(extras.getBoolean(key, true));
            sw.setContentDescription(rows[i][1]);
            tint(sw);
            sw.setOnCheckedChangeListener((button, on) -> {
                extras.edit().putBoolean(key, on).commit();
                sendBroadcast(new Intent("com.erion.colorlock.RELOAD").setPackage("com.android.systemui"));
            });
            item.addView(sw);

            item.setOnClickListener(v -> sw.setChecked(!sw.isChecked()));
            panel.addView(item, new LinearLayout.LayoutParams(-1, -2));
            if (i < rows.length - 1) {
                View divider = new View(this);
                divider.setBackgroundColor(0x22FFFFFF);
                panel.addView(divider, new LinearLayout.LayoutParams(-1, px(1)));
            }
        }

        LinearLayout.LayoutParams panelLp = new LinearLayout.LayoutParams(-1, -2);
        panelLp.setMargins(px(16), 0, px(16), px(20));
        page.addView(panel, panelLp);
    }

    private void tint(Switch sw) {
        int[][] states = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new android.content.res.ColorStateList(states, new int[]{Color.WHITE, 0xFFD1D1D6}));
        sw.setTrackTintList(new android.content.res.ColorStateList(states, new int[]{0xFF2F7CF6, 0xFF636366}));
        sw.setTrackTintMode(android.graphics.PorterDuff.Mode.SRC);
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
        } catch (Exception e) {
            Toast.makeText(this, "Could not apply: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        show();
    }

    private void delete(int id) {
        StringBuilder keep = new StringBuilder();
        for (String raw : index.getString("ids", "1").split(",")) {
            try {
                int current = Integer.parseInt(raw.trim());
                if (current != id) keep.append(keep.length() > 0 ? "," : "").append(current);
            } catch (NumberFormatException ignored) {}
        }
        if (keep.length() == 0) {
            Toast.makeText(this, "Keep at least one look", Toast.LENGTH_SHORT).show();
            return;
        }
        index.edit().putString("ids", keep.toString()).commit();
        deleteSharedPreferences("set_" + id);
        wallpaper(this, id).delete();
        if (index.getInt("active", 1) == id) index.edit().putInt("active", Integer.parseInt(keep.toString().split(",")[0])).commit();
        show();
    }

    private static Bitmap crop(Bitmap b, int w, int h) {
        float z = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight());
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Matrix m = new Matrix();
        m.setScale(z, z);
        m.postTranslate((w - b.getWidth() * z) / 2, (h - b.getHeight() * z) / 2);
        new Canvas(out).drawBitmap(b, m, new Paint(Paint.FILTER_BITMAP_FLAG));
        return out;
    }

    private int px(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density + .5f);
    }

    private LinearLayout.LayoutParams cardSpace(int width, int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height);
        p.setMargins(px(8), 0, px(8), 0);
        return p;
    }

    private GradientDrawable shape(int fill, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(px(radius));
        return d;
    }

    private TextView text(String value, int size, int color, int gravity) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(gravity);
        t.setIncludeFontPadding(true);
        return t;
    }
}
