package com.erion.colorlock;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;

/** Lock screen editor: live preview, tool row, Cancel and Apply. */
public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private boolean enabled, hide, editor;
    private int y, height, width, stroke, color, look;
    private Bitmap current;          // the wallpaper in use, read with root
    private View sheet, phoneView;
    private float downX, downY;
    private Bitmap wall;        // null = keep the current wallpaper
    private FrameLayout frame;
    private GlassClock clock;
    private LinearLayout panel;
    private float scale, density;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { prefs = getSharedPreferences("settings", MODE_WORLD_READABLE); }
        catch (SecurityException e) {
            Toast.makeText(this, "Enable Flowix in LSPosed, then reopen", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        load();
    }

    private SharedPreferences source;   // the saved look being edited
    private int setId;

    private void load() {
        setId = getIntent().getIntExtra("set", 0);
        source = setId > 0 ? getSharedPreferences("set_" + setId, MODE_PRIVATE) : prefs;
        if (setId > 0) wall = BitmapFactory.decodeFile(SetsActivity.wallpaper(this, setId).getPath());
        enabled = source.getBoolean("enabled", true);
        hide = source.getBoolean("hide", true);
        editor = source.getBoolean("editor", true);
        y = source.getInt("y", 120);
        height = source.getInt("height", 400);
        width = source.getInt("width", 94);
        stroke = source.getInt("stroke", 15);
        color = source.getInt("color", Color.WHITE);
        look = source.getInt("look", 0);
        build();
        new Thread(() -> {
            for (String name : new String[]{"wallpaper_lock_orig", "wallpaper_lock", "wallpaper_orig", "wallpaper"}) {
                try {
                    Process su = Runtime.getRuntime().exec(new String[]{"su", "-c", "cat /data/system/users/0/" + name});
                    Bitmap b = BitmapFactory.decodeStream(su.getInputStream());
                    if (b != null) {
                        runOnUiThread(() -> { current = b; build(); });
                        return;
                    }
                } catch (Exception ignored) {}
            }
        }).start();
    }

    private View box, knob;
    private TextView slot;
    private boolean battery;
    private int drag, downValue;    // 1 move, 2 resize, 3 style swipe
    private int previewH;

    private void build() {
        battery = source.getBoolean("battery", false);
        density = getResources().getDisplayMetrics().density;
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        float u = sw / 1080f;
        int pw = (int) (730 * u), ph = Math.min((int) (pw * 2.17f), sh - (int) (600 * u));
        scale = pw / (float) sw;
        previewH = ph;

        LinearLayout root = column();
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(0, px(44), 0, 0);

        FrameLayout bar = new FrameLayout(this);
        TextView title = label("Lock screen", 20);
        title.setSingleLine(true);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        heading = title;
        bar.addView(title, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        TextView cancel = pill("Cancel", 0xFF3A3A3C, v -> finish());
        TextView done = pill("Apply", 0xFF2F7CF6, v -> apply());
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, 0, 0, 0);
        done.setPadding(0, 0, 0, 0);
        done.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams left = new FrameLayout.LayoutParams((int) (277 * u), (int) (126 * u), Gravity.START);
        left.leftMargin = (int) (48 * u);
        FrameLayout.LayoutParams right = new FrameLayout.LayoutParams((int) (250 * u), (int) (126 * u), Gravity.END);
        right.rightMargin = (int) (48 * u);
        bar.addView(cancel, left);
        bar.addView(done, right);
        root.addView(bar, new LinearLayout.LayoutParams(-1, (int) (126 * u)));

        FrameLayout phone = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xFF1557B8, 0xFF7FB4EA, 0xFF2B3548});
        bg.setCornerRadius(120 * u);
        bg.setStroke(px(1), 0x66FFFFFF);
        phone.setBackground(bg);
        clock = new GlassClock(this);
        Bitmap sky = wall != null ? crop(wall, pw, ph) : current != null ? crop(current, pw, ph) : art(0, pw, ph);
        ImageView picture = new ImageView(this);
        picture.setImageBitmap(sky);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        phone.addView(picture, 0, new FrameLayout.LayoutParams(-1, -1));
        phone.setClipToOutline(true);
        clock.backdrop(sky);
        phone.addView(clock, new FrameLayout.LayoutParams(pw, 1));
        box = new View(this);
        GradientDrawable outline = new GradientDrawable();
        outline.setCornerRadius(55 * u);
        outline.setStroke(px(1), 0x99FFFFFF);
        box.setBackground(outline);
        phone.addView(box, new FrameLayout.LayoutParams(pw - (int) (12 * u), 1, Gravity.CENTER_HORIZONTAL | Gravity.TOP));
        knob = new View(this) {
            @Override protected void onDraw(Canvas c) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeWidth(px(3));
                p.setColor(Color.WHITE);
                float e = px(3), size = getWidth() - e;
                c.drawArc(e - size, e - size, size, size, 0, 90, false, p);
            }
        };
        phone.addView(knob, new FrameLayout.LayoutParams((int) (58 * u), (int) (58 * u)));
        slot = pill("+ Widget", 0x40FFFFFF, v -> { battery = !battery; preview(); });
        GradientDrawable ring = new GradientDrawable();
        ring.setColor(0x14FFFFFF);
        ring.setCornerRadius(55 * u);
        ring.setStroke(px(1), 0x88FFFFFF);
        slot.setBackground(ring);
        slot.setGravity(Gravity.CENTER);
        slot.setMinHeight((int) (140 * u));
        phone.addView(slot, new FrameLayout.LayoutParams((int) (472 * u), -2, Gravity.CENTER_HORIZONTAL | Gravity.TOP));
        int[] shortcuts = {Gravity.START, Gravity.END};
        for (int side : shortcuts) {      // where the lock screen shortcuts sit
            ImageView circle = new ImageView(this);
            circle.setImageResource(side == Gravity.START ? R.drawable.t_torch : R.drawable.t_cam);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(0x00000000);
            d.setStroke((int) (6 * u), 0x77FFFFFF);
            GradientDrawable disc = new GradientDrawable();
            disc.setShape(GradientDrawable.OVAL);
            disc.setColor(0x44202830);
            disc.setStroke((int) (2 * u), 0xAAFFFFFF);
            circle.setBackground(new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{
                d, new android.graphics.drawable.InsetDrawable(disc, (int) (17 * u))}));
            circle.setPadding((int) (44 * u), (int) (44 * u), (int) (44 * u), (int) (44 * u));
            FrameLayout.LayoutParams at = new FrameLayout.LayoutParams((int) (142 * u), (int) (142 * u), Gravity.BOTTOM | side);
            at.setMargins((int) (34 * u), 0, (int) (34 * u), (int) (66 * u));
            phone.addView(circle, at);
        }
        ImageView undo = icon(R.drawable.t_undo, 0x55000000, 8);
        undo.setOnClickListener(v -> recreate());
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams((int) (100 * u), (int) (100 * u), Gravity.TOP | Gravity.END);
        corner.setMargins(0, (int) (35 * u), (int) (30 * u), 0);
        phone.addView(undo, corner);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ph);
        lp.setMargins(0, (int) (57 * u), 0, (int) (50 * u));
        FrameLayout stage = new FrameLayout(this);
        for (int side : new int[]{Gravity.START, Gravity.END}) {
            View peek = new View(this);
            GradientDrawable edge = new GradientDrawable();
            edge.setColor(0xFF1B2233);
            edge.setCornerRadius(100 * u);
            edge.setStroke((int) (3 * u), 0x55FFFFFF);
            peek.setBackground(edge);
            FrameLayout.LayoutParams where = new FrameLayout.LayoutParams((int) (150 * u), ph - (int) (210 * u), side | Gravity.CENTER_VERTICAL);
            where.setMargins(-(int) (122 * u), 0, -(int) (122 * u), 0);
            stage.addView(peek, where);
        }
        stage.addView(phone, new FrameLayout.LayoutParams(pw, ph, Gravity.CENTER_HORIZONTAL));
        stage.setClipChildren(false);
        root.setClipChildren(false);
        root.addView(stage, lp);

        panel = column();
        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel);
        GradientDrawable card = new GradientDrawable();
        card.setColor(0xF21C1C1E);
        card.setStroke(px(1), 0x22FFFFFF);
        card.setCornerRadius(px(26));
        scroll.setBackground(card);
        scroll.setPadding(px(16), px(8), px(16), px(8));
        sheet = scroll;
        phoneView = phone;
        

        LinearLayout tools = new LinearLayout(this);
        tools.setPadding((int) (12 * u), 0, (int) (12 * u), 0);
        String[] names = {"Clock", "Widgets", "Wallpaper", "Notifications", "Depth"};
        int[] icons = {R.drawable.t_clock, R.drawable.t_widget, R.drawable.t_wall, R.drawable.t_bell, R.drawable.t_depth};
        View[] dots = new View[names.length];
        for (int i = 0; i < names.length; i++) {
            final int tab = i;
            LinearLayout item = column();
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView dot = icon(icons[i], 0xFF333335, 15);
            int inner = (int) (44 * u);
            dot.setPadding(inner, inner, inner, inner);
            dots[i] = dot;
            item.addView(dot, new LinearLayout.LayoutParams((int) (168 * u), (int) (168 * u)));
            TextView name = label(names[i], names[i].length() > 10 ? 11 : 13);
            name.setSingleLine(true);
            name.setPadding(0, px(6), 0, 0);
            item.addView(name);
            item.setOnClickListener(v -> {
                if (tab > 2) {      // not built yet: say so instead of pretending
                    item.setAlpha(.6f);
                    Toast.makeText(this, tab == 3 ? "Notification styles are not built yet"
                        : "Depth is not built yet: it needs the subject cut out of your wallpaper",
                        Toast.LENGTH_LONG).show();
                    return;
                }
                select(dots, tab);
                show(tab);
                open();
            });
            press(item);
            if (tab > 2) item.setAlpha(.6f);
            tools.addView(item, new LinearLayout.LayoutParams((int) (228 * u), -2));
        }
        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        strip.addView(tools);
        root.addView(strip);
        frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.BLACK);
        frame.addView(root);
        FrameLayout.LayoutParams bottom = new FrameLayout.LayoutParams(-1, (int) (sh * 0.34f), Gravity.BOTTOM);
        bottom.setMargins(px(8), 0, px(8), px(8));
        sheet.setVisibility(View.GONE);
        frame.addView(sheet, bottom);
        setContentView(frame);
        // drag the clock to move it, drag the dot to resize, swipe sideways for styles
        phone.setOnTouchListener((v, e) -> {
            float dx = e.getX() - downX, dy = e.getY() - downY;
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                downX = e.getX();
                downY = e.getY();
                boolean onKnob = Math.hypot(e.getX() - knob.getTranslationX(), e.getY() - knob.getTranslationY()) < px(32);
                drag = onKnob ? 2 : 0;
                downValue = onKnob ? height : y;
            } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                if (drag == 0 && Math.max(Math.abs(dx), Math.abs(dy)) > px(10)) drag = Math.abs(dx) > Math.abs(dy) ? 3 : 1;
                int moved = downValue + (int) (dy / (density * scale));
                if (drag == 1) y = Math.max(40, Math.min(400, moved));
                if (drag == 2) height = Math.max(100, Math.min(450, moved));
                if (drag == 1 || drag == 2) preview();
            } else if (e.getAction() == MotionEvent.ACTION_UP) {
                if (drag == 3) {
                    look = (look + (dx < 0 ? 1 : 3)) % 4;
                    preview();
                    clock.play(true);
                } else if (drag == 0) {
                    if (sheet.getVisibility() == View.VISIBLE) close();
                    else { show(0); open(); }
                }
            }
            return true;
        });
        select(dots, -1);
        show(0);
        preview();
    }

    private void select(View[] dots, int tab) {
        for (int i = 0; i < dots.length; i++) {
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(i == tab ? Color.WHITE : 0xFF333335);
            d.setStroke(px(1), 0x33FFFFFF);
            dots[i].setBackground(d);
            ((ImageView) dots[i]).setColorFilter(i == tab ? Color.BLACK : Color.WHITE);
        }
    }

    private static Bitmap art(int n, int w, int h) {
        return Art.still(n, w, h);
    }

    private boolean moving;     // gallery shows live wallpapers

    private void gallery() {
        LinearLayout tabs = new LinearLayout(this);
        tabs.setGravity(Gravity.CENTER);
        tabs.addView(pill("Still", moving ? 0xFF3A3A3C : 0xFF2F7CF6, v -> { moving = false; show(2); }));
        tabs.addView(pill("Live", moving ? 0xFF2F7CF6 : 0xFF3A3A3C, v -> { moving = true; show(2); }));
        tabs.addView(pill("My photo", 0xFF3A3A3C, v ->
            startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 1)));
        panel.addView(tabs);
        int w = (getResources().getDisplayMetrics().widthPixels - px(72)) / 3, h = w * 2;
        LinearLayout row = null;
        for (int i = 0; i < Art.COUNT; i++) {
            final int n = i;
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER);
                panel.addView(row);
            }
            ImageView tile = new ImageView(this);
            tile.setImageBitmap(Art.still(n, w, h));
            GradientDrawable round = new GradientDrawable();
            round.setCornerRadius(px(16));
            tile.setBackground(round);
            tile.setClipToOutline(true);
            tile.setOnClickListener(v -> {
                if (moving) {
                    getSharedPreferences("live", MODE_PRIVATE).edit().putInt("style", n).commit();
                    startActivity(new Intent(android.app.WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                        .putExtra(android.app.WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                            new android.content.ComponentName(this, LiveService.class)));
                } else {
                    wall = Art.still(n, getResources().getDisplayMetrics().widthPixels,
                        getResources().getDisplayMetrics().heightPixels);
                    build();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
            lp.setMargins(px(4), px(4), px(4), px(4));
            row.addView(tile, lp);
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        try {
            wall = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), data.getData()),
                (dec, info, src) -> {
                    dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    int big = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                    if (big > 2800) dec.setTargetSampleSize(big / 2800 + 1);
                });
            build();
        } catch (Exception e) {
            Toast.makeText(this, "Could not open that picture", Toast.LENGTH_SHORT).show();
        }
    }

    private TextView heading;

    private void show(int tab) {
        panel.removeAllViews();
        heading.setText(sheet.getVisibility() != View.VISIBLE && tab == 0 ? "Lock screen"
            : tab == 1 ? "Widgets" : tab == 2 ? "Wallpaper" : "Clock");
        View grip = new View(this);
        GradientDrawable bar = new GradientDrawable();
        bar.setColor(0x66FFFFFF);
        bar.setCornerRadius(px(2));
        grip.setBackground(bar);
        LinearLayout.LayoutParams mid = new LinearLayout.LayoutParams(px(36), px(4));
        mid.gravity = Gravity.CENTER_HORIZONTAL;
        mid.setMargins(0, px(4), 0, px(10));
        panel.addView(grip, mid);
        if (tab == 1) {
            toggle("Battery next to the date", battery, on -> battery = on);
        } else if (tab == 2) {
            gallery();
        } else {
            styles();
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER);
            int[] colors = {Color.WHITE, 0xFFFFD27F, 0xFF9FE8FF, 0xFFFF9EC4, 0xFFB6FF9E, 0xFF000000};
            for (int c : colors) {
                View dot = new View(this);
                GradientDrawable d = new GradientDrawable();
                d.setShape(GradientDrawable.OVAL);
                d.setColor(c);
                d.setStroke(px(2), Color.GRAY);
                dot.setBackground(d);
                dot.setOnClickListener(v -> { color = c; preview(); });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(px(36), px(36));
                p.setMargins(px(6), px(10), px(6), px(10));
                row.addView(dot, p);
            }
            panel.addView(row);
            slider("Width", 60, 100, width, n -> width = n);
            slider("Thickness", 8, 34, stroke, n -> stroke = n);
            toggle("Flowix clock", enabled, on -> enabled = on);
            toggle("Hide Samsung clock", hide, on -> hide = on);
            toggle("Long press opens this editor", editor, on -> editor = on);
        }
    }

    private void open() {
        if (sheet.getVisibility() == View.VISIBLE) return;
        sheet.setVisibility(View.VISIBLE);
        if (heading.getText().equals("Lock screen")) heading.setText("Clock");
        sheet.setTranslationY(px(400));
        sheet.animate().translationY(0).setDuration(340)
            .setInterpolator(new android.view.animation.DecelerateInterpolator(2f));
        phoneView.setPivotX(phoneView.getWidth() / 2f);
        phoneView.setPivotY(0);
        phoneView.post(() -> {
            phoneView.setPivotX(phoneView.getWidth() / 2f);
            phoneView.animate().scaleX(.72f).scaleY(.72f).setDuration(260);
        });
    }

    // the four clock styles as live miniature previews
    private void styles() {
        LinearLayout row = new LinearLayout(this);
        String[] names = {"Glass", "Bold", "Solid", "Outline"};
        for (int i = 0; i < 4; i++) {
            final int n = i;
            LinearLayout item = column();
            FrameLayout tile = new FrameLayout(this);
            GradientDrawable back = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF4B3F86, 0xFFE8946A});
            back.setCornerRadius(px(18));
            if (n == look) back.setStroke(px(3), 0xFF2F7CF6);
            tile.setBackground(back);
            GlassClock mini = new GlassClock(this);
            mini.style(width, stroke, color);
            mini.look(n);
            tile.addView(mini, new FrameLayout.LayoutParams(-1, px(70), Gravity.CENTER));
            item.addView(tile, new LinearLayout.LayoutParams(-1, px(96)));
            item.addView(label(names[i], 12));
            item.setOnClickListener(v -> {
                look = n;
                show(0);
                clock.animate().alpha(0f).setDuration(110).withEndAction(() -> {
                    preview();
                    clock.play(true);
                    clock.animate().alpha(1f).setDuration(180);
                });
            });
            press(item);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(px(4), 0, px(4), 0);
            row.addView(item, lp);
        }
        panel.addView(row);
    }

    private void close() {
        heading.setText("Lock screen");
        sheet.animate().translationY(px(400)).setDuration(220).withEndAction(() -> sheet.setVisibility(View.GONE));
        phoneView.animate().scaleX(1f).scaleY(1f).setDuration(220);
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

    private void preview() {
        clock.getLayoutParams().height = (int) (height * density * scale);
        clock.requestLayout();
        clock.setTranslationY(y * density * scale);
        clock.style(width, stroke, color);
        clock.look(look);
        clock.battery(battery);
        float k = density * scale;
        box.getLayoutParams().height = (int) (height * k);
        box.requestLayout();
        box.setTranslationY(y * k);
        knob.setTranslationX(box.getLayoutParams().width - knob.getLayoutParams().width + px(5));
        knob.setTranslationY((y + height) * k - knob.getLayoutParams().width + px(3));
        slot.setTranslationY(Math.min((y + height) * k + px(10), previewH - px(110)));
        slot.setText(battery ? "Battery on" : "+ Widget");
        clock.setVisibility(enabled ? View.VISIBLE : View.INVISIBLE);
    }

    private void apply() {
        prefs.edit().putBoolean("enabled", enabled).putBoolean("hide", hide).putBoolean("editor", editor).putInt("y", y)
            .putInt("height", height).putInt("width", width).putInt("stroke", stroke)
            .putInt("color", color).putInt("look", look).putBoolean("battery", battery).commit();
        if (setId > 0) {
            SetsActivity.copy(prefs, source);
            getSharedPreferences("sets", MODE_PRIVATE).edit().putInt("active", setId).commit();
            Bitmap keep = wall != null ? wall : current;
            if (keep != null) {
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(SetsActivity.wallpaper(this, setId))) {
                    keep.compress(Bitmap.CompressFormat.JPEG, 92, out);
                } catch (java.io.IOException e) {
                    Toast.makeText(this, "Wallpaper not saved in this look", Toast.LENGTH_SHORT).show();
                }
            }
        }
        if (wall != null) {
            try {
                android.app.WallpaperManager.getInstance(this)
                    .setBitmap(wall, null, true, android.app.WallpaperManager.FLAG_LOCK);
            } catch (Exception e) {
                Toast.makeText(this, "Wallpaper not set: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
        sendBroadcast(new Intent("com.erion.colorlock.RELOAD").setPackage("com.android.systemui"));
        Toast.makeText(this, "Applied", Toast.LENGTH_SHORT).show();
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

    private ImageView icon(int res, int fill, int pad) {
        ImageView v = new ImageView(this);
        v.setImageResource(res);
        v.setPadding(px(pad), px(pad), px(pad), px(pad));
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fill);
        v.setBackground(d);
        press(v);
        return v;
    }

    // buttons shrink a little while held
    private static void press(View v) {
        v.setOnTouchListener((view, e) -> {
            boolean down = e.getAction() == MotionEvent.ACTION_DOWN;
            if (down || e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL)
                view.animate().scaleX(down ? .92f : 1f).scaleY(down ? .92f : 1f).setDuration(120);
            return false;
        });
    }

    private TextView pill(String s, int fill, View.OnClickListener click) {
        TextView t = label(s, 15);
        t.setSingleLine(true);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        press(t);
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(px(30));
        t.setBackground(d);
        t.setPadding(px(18), px(12), px(18), px(12));
        t.setOnClickListener(click);
        return t;
    }

    private void toggle(String name, boolean on, java.util.function.Consumer<Boolean> set) {
        Switch s = new Switch(this);
        s.setText(name);
        s.setTextColor(Color.WHITE);
        s.setChecked(on);
        {
                int[][] states = {{android.R.attr.state_checked}, {}};
                s.setThumbTintList(new android.content.res.ColorStateList(states, new int[]{0xFFFFFFFF, 0xFFD1D1D6}));
                s.setTrackTintList(new android.content.res.ColorStateList(states, new int[]{0xFF2F7CF6, 0xFF636366}));
                s.setTrackTintMode(android.graphics.PorterDuff.Mode.SRC);
            }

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
        GradientDrawable track = new GradientDrawable();
        track.setColor(0xFF3A3A3C);
        track.setCornerRadius(px(4));
        GradientDrawable fill = new GradientDrawable();
        fill.setColor(0xFF2F7CF6);
        fill.setCornerRadius(px(4));
        android.graphics.drawable.LayerDrawable layers = new android.graphics.drawable.LayerDrawable(
            new android.graphics.drawable.Drawable[]{track,
                new android.graphics.drawable.ClipDrawable(fill, Gravity.START, 1)});
        layers.setId(0, android.R.id.background);
        layers.setId(1, android.R.id.progress);
        layers.setLayerHeight(0, px(8));
        layers.setLayerHeight(1, px(8));
        layers.setLayerGravity(0, Gravity.CENTER_VERTICAL | Gravity.FILL_HORIZONTAL);
        layers.setLayerGravity(1, Gravity.CENTER_VERTICAL | Gravity.FILL_HORIZONTAL);
        s.setProgressDrawable(layers);
        GradientDrawable thumb = new GradientDrawable();
        thumb.setShape(GradientDrawable.OVAL);
        thumb.setColor(Color.WHITE);
        thumb.setSize(px(22), px(22));
        s.setThumb(thumb);
        s.setSplitTrack(false);
        s.setPadding(px(14), px(12), px(14), px(12));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar v, int n, boolean user) { set.accept(n); preview(); }
            public void onStartTrackingTouch(SeekBar v) {}
            public void onStopTrackingTouch(SeekBar v) {}
        });
        panel.addView(s);
    }
}
