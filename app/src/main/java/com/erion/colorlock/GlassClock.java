package com.erion.colorlock;

import android.app.WallpaperManager;
import android.content.*;
import android.graphics.*;
import android.text.format.DateFormat;
import android.view.View;
import java.util.Date;

/** Own tall glass digits, drawn as vector tubes: faint body, bright rim. */
public class GlassClock extends View {
    private float widthPct = 0.94f, strokePct = 0.2f;
    private int color = Color.WHITE;
    private int look;                 // 0 glass, 1 bold glass, 2 solid, 3 outline
    private boolean battery;
    public void battery(boolean on) { battery = on; key = ""; invalidate(); }
    public void look(int n) { look = n; invalidate(); }
    private int limit = Integer.MAX_VALUE;
    Bitmap backdrop;          // small copy of the wallpaper: upscaling it frosts it
    private boolean fixed;            // true for the editor preview
    int backW, backH;
    private RuntimeShader glass;
    private Bitmap height;
    private String key = "";
    private static final String AGSL =
        "uniform shader wall; uniform shader mask; uniform float depth; uniform float4 tint;"
        + "half4 main(float2 p) {"
        + "  float2 slope = float2(mask.eval(p + float2(5,0)).a - mask.eval(p - float2(5,0)).a,"
        + "                        mask.eval(p + float2(0,5)).a - mask.eval(p - float2(0,5)).a);"
        + "  float2 bend = slope * depth;"
        + "  float3 c = float3(wall.eval(p + bend * 1.03).r, wall.eval(p + bend).g, wall.eval(p + bend * 0.97).b);"
        + "  float3 n = normalize(float3(-slope * 3.5, 1.0));"
        + "  float shine = pow(max(dot(n, normalize(float3(-0.5, -0.7, 0.55))), 0.0), 14.0);"
        + "  float back = pow(max(dot(n, normalize(float3(0.5, 0.7, 0.55))), 0.0), 14.0);"
        + "  c = mix(c * 1.06, tint.rgb, tint.a);"
        + "  float inside = mask.eval(p).a;"
        + "  float rim = 1.0 - smoothstep(0.45, 0.95, inside);"
        + "  c *= 1.0 - 0.16 * smoothstep(0.55, 0.75, inside) * (1.0 - smoothstep(0.75, 0.95, inside));"
        + "  c += shine * 0.55 + back * 0.3 + rim * rim * 0.18;"
        + "  return half4(c, 1.0);"
        + "}";
    private String shown = "", before = "";
    private float anim = 1f;
    private float cur = -1f, aim = -1f;
    private android.animation.ValueAnimator sizer;
    private boolean intro;
    private android.animation.ValueAnimator runner;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_WALLPAPER_CHANGED.equals(i.getAction())) loadWallpaper();
            if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) play(true);
            invalidate();
        }
    };

    public GlassClock(Context c) { super(c); }

    public void style(int width, int stroke, int color) {
        widthPct = width / 100f;
        strokePct = stroke / 100f;
        this.color = color;
        invalidate();
    }

    /** Highest y (in own pixels) the digits may reach. */
    public void limit(int px) {
        limit = px;
        if (getHeight() == 0) return;
        float target = Math.min(px, getHeight());
        if (target == aim) return;
        float from = cur < 0 ? (aim < 0 ? target : getHeight()) : cur;
        aim = target;
        if (sizer != null) sizer.cancel();
        sizer = android.animation.ValueAnimator.ofFloat(from, target);
        sizer.setDuration(520);
        sizer.setInterpolator(new android.view.animation.OvershootInterpolator(1.1f));
        sizer.addUpdateListener(a -> { cur = (float) a.getAnimatedValue(); invalidate(); });
        sizer.start();
    }

    /** all = every digit grows in (wake up); otherwise only the changed ones. */
    public void play(boolean all) {
        intro = all;
        if (runner != null) runner.cancel();
        runner = android.animation.ValueAnimator.ofFloat(0f, 1f);
        runner.setDuration(all ? 750 : 500);
        runner.setInterpolator(new android.view.animation.LinearInterpolator());
        runner.addUpdateListener(a -> { anim = (float) a.getAnimatedValue(); invalidate(); });
        runner.start();
    }

    public void backdrop(Bitmap full) {
        fixed = true;
        set(full, full.getWidth(), full.getHeight());
    }

    private void set(Bitmap full, int w, int h) {
        backW = w;
        backH = h;
        backdrop = Bitmap.createScaledBitmap(full, Math.max(1, w * 2 / 3), Math.max(1, h * 2 / 3), true);
        postInvalidate();
    }

    private void loadWallpaper() {
        if (fixed) return;
        new Thread(() -> {
            try {
                WallpaperManager wm = WallpaperManager.getInstance(getContext());
                android.os.ParcelFileDescriptor fd = wm.getWallpaperFile(WallpaperManager.FLAG_LOCK);
                if (fd == null) fd = wm.getWallpaperFile(WallpaperManager.FLAG_SYSTEM);
                try (android.os.ParcelFileDescriptor f = fd) {
                    Bitmap src = BitmapFactory.decodeFileDescriptor(f.getFileDescriptor());
                    android.util.DisplayMetrics m = getResources().getDisplayMetrics();
                    int w = m.widthPixels, h = Math.max(m.heightPixels, w * 2340 / 1080);
                    float z = Math.max(w / (float) src.getWidth(), h / (float) src.getHeight());
                    Bitmap full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    Matrix mx = new Matrix();
                    mx.setScale(z, z);
                    mx.postTranslate((w - src.getWidth() * z) / 2, (h - src.getHeight() * z) / 2);
                    new Canvas(full).drawBitmap(src, mx, new Paint(Paint.FILTER_BITMAP_FLAG));
                    set(full, w, h);
                }
            } catch (Throwable t) {
                android.util.Log.w("ColorLock", "wallpaper not readable: " + t);
            }
        }).start();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(Intent.ACTION_WALLPAPER_CHANGED);
        f.addAction(Intent.ACTION_SCREEN_ON);
        loadWallpaper();
        getContext().registerReceiver(tick, f);
    }

    @Override protected void onDetachedFromWindow() {
        try { getContext().unregisterReceiver(tick); } catch (IllegalArgumentException ignored) {}
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        String t = DateFormat.format(DateFormat.is24HourFormat(getContext()) ? "HHmm" : "hhmm", new Date()).toString();
        int n = t.length();
        if (!t.equals(shown)) {
            before = shown;
            shown = t;
            if (before.length() > 0) post(() -> play(false));
        }
        float tall = cur < 0 ? getHeight() : Math.min(cur, getHeight());
        // a shorter clock also gets narrower, so it shrinks as one piece
        float fit = 0.55f + 0.45f * tall / Math.max(1, getHeight());
        float cell = getWidth() * widthPct / 4.4f * fit, gap = cell * 0.4f;
        float sw = cell * Math.min(.34f, strokePct * (look == 1 ? 1.7f : 1f)), w = cell * 0.8f, h = tall - sw - 8 - getWidth() * 0.09f;
        float x = (getWidth() - n * cell - gap) / 2f;
        Path all = new Path();
        for (int i = 0; i < n; i++) {
            if (i == n - 2) {
                float mid = x + gap / 2;
                all.moveTo(mid, h * 0.35f); all.lineTo(mid, h * 0.351f);
                all.moveTo(mid, h * 0.65f); all.lineTo(mid, h * 0.651f);
                x += gap;
            }
            float k = 1f;
            boolean changed = before.length() != n || before.charAt(i) != t.charAt(i);
            if (anim < 1f && (intro || changed)) {
                float local = intro ? Math.max(0f, Math.min(1f, (anim - i * .12f) / .6f)) : anim;
                float ease = 1f - (1f - local) * (1f - local) * (1f - local);
                k = .45f + .55f * ease;
            }
            all.addPath(digit(t.charAt(i) - '0', w, h * k), x + (cell - w) / 2, 0);
            x += cell;
        }
        android.os.PowerManager pm =
            (android.os.PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
        int drift = pm.isInteractive() ? 0 : (int) ((System.currentTimeMillis() / 60000 % 5) - 2) * 4;
        float dateRoom = getWidth() * 0.09f;
        all.offset(drift, sw / 2 + 2 + Math.abs(drift) / 2f + dateRoom);

        Path tube = new Path(), shape = new Path();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(sw);
        p.getFillPath(all, tube);
        shape.op(tube, new Path(), Path.Op.UNION);
        RectF box = new RectF();
        shape.computeBounds(box, true);

        // the date is part of the same glass shape as the digits
        String day = DateFormat.format("EEE, d MMMM", new Date()).toString();
        if (battery) day += "  \u00b7  " + ((android.os.BatteryManager) getContext()
            .getSystemService(Context.BATTERY_SERVICE))
            .getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) + "%";
        Paint words = new Paint(Paint.ANTI_ALIAS_FLAG);
        words.setTextSize(getWidth() * 0.062f);
        words.setTextAlign(Paint.Align.CENTER);
        words.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        Path letters = new Path();
        words.getTextPath(day, 0, day.length(), getWidth() / 2f, getWidth() * 0.065f, letters);
        shape.op(letters, Path.Op.UNION);

        canvas.save();
        canvas.clipOutPath(shape);
        canvas.translate(0, sw * .18f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x40000814);
        p.setMaskFilter(new BlurMaskFilter(Math.max(1f, sw * .3f), BlurMaskFilter.Blur.NORMAL));
        canvas.drawPath(shape, p);
        p.setMaskFilter(null);
        canvas.restore();
        canvas.save();
        canvas.clipPath(shape);
        p.setStyle(Paint.Style.FILL);
        if (look < 2 && backdrop != null) {
            int[] at = new int[2];
            if (fixed) at[1] = (int) getTranslationY(); else getLocationOnScreen(at);
            // height map: a blurred picture of the digits, redrawn only when they change
            String now = t + (int) h + "," + (int) (anim * 60) + "," + drift + "," + (int) sw + "," + getWidth() + day + look;
            if (height == null || !now.equals(key)) {
                key = now;
                height = Bitmap.createBitmap(getWidth() / 2, Math.max(1, getHeight() / 2), Bitmap.Config.ARGB_8888);
                Canvas soft = new Canvas(height);
                soft.scale(.5f, .5f);
                Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
                white.setColor(Color.WHITE);
                white.setMaskFilter(new BlurMaskFilter(Math.max(1f, sw * .32f), BlurMaskFilter.Blur.NORMAL));
                soft.drawPath(shape, white);
            }
            Matrix big = new Matrix();
            big.setScale(2f, 2f);
            BitmapShader mask = new BitmapShader(height, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            mask.setLocalMatrix(big);
            mask.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
            Matrix place = new Matrix();
            place.setScale(backW / (float) backdrop.getWidth(), backH / (float) backdrop.getHeight());
            place.postTranslate(-at[0], -at[1]);
            BitmapShader wall = new BitmapShader(backdrop, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            wall.setLocalMatrix(place);
            wall.setFilterMode(BitmapShader.FILTER_MODE_LINEAR);
            if (glass == null) glass = new RuntimeShader(AGSL);
            glass.setInputShader("wall", wall);
            glass.setInputShader("mask", mask);
            glass.setFloatUniform("depth", sw * .6f);
            glass.setFloatUniform("tint", Color.red(color) / 255f, Color.green(color) / 255f,
                Color.blue(color) / 255f, color == Color.WHITE ? .24f : .4f);
            p.setColor(Color.BLACK);
            p.setShader(glass);
            canvas.drawPath(shape, p);
            p.setShader(null);
        } else if (look != 3) {
            p.setColor(alpha(look == 2 ? 235 : 170));
            canvas.drawPath(shape, p);
        }
        canvas.restore();

        p.setStyle(Paint.Style.STROKE);

        p.setStrokeWidth(Math.max(1f, sw * (look == 3 ? .14f : .03f)));
        p.setColor(Color.WHITE);
        p.setShader(new LinearGradient(0, 0, getWidth(), getHeight(),
            look == 3 ? new int[]{alpha(255), alpha(120), alpha(235)} : new int[]{alpha(130), alpha(15), alpha(80)}, null, Shader.TileMode.CLAMP));
        canvas.drawPath(shape, p);
        p.setShader(null);
    }

    private int alpha(int a) { return (color & 0x00FFFFFF) | (a << 24); }

    private static Path digit(int d, float w, float h) {
        Path p = new Path();
        float r = w / 2, m = h / 2;
        RectF top = new RectF(0, 0, w, w), bot = new RectF(0, h - w, w, h);
        switch (d) {
            case 0: p.addRoundRect(0, 0, w, h, r, r, Path.Direction.CW); break;
            case 1: p.moveTo(w * .2f, w * .35f); p.lineTo(w * .7f, 0); p.lineTo(w * .7f, h); break;
            case 2: p.moveTo(0, r); p.arcTo(top, 180, 180); p.lineTo(w, h * .3f);
                p.cubicTo(w, h * .55f, 0, h * .7f, 0, h); p.lineTo(w, h); break;
            case 3: p.moveTo(0, r); p.arcTo(top, 180, 180); p.lineTo(w, m - r);
                p.arcTo(new RectF(0, m - w, w, m), 0, 90); p.lineTo(w * .35f, m); p.moveTo(r, m);
                p.arcTo(new RectF(0, m, w, m + w), 270, 90); p.lineTo(w, h - r); p.arcTo(bot, 0, 180); break;
            case 4: p.moveTo(w * .75f, h); p.lineTo(w * .75f, 0); p.lineTo(0, h * .65f); p.lineTo(w, h * .65f); break;
            case 5: p.moveTo(w, 0); p.lineTo(0, 0); p.lineTo(0, h * .45f);
                p.arcTo(new RectF(0, h * .45f - r, w, h * .45f + r), 180, 180);
                p.lineTo(w, h - r); p.arcTo(bot, 0, 180); break;
            case 6: p.moveTo(w, r); p.arcTo(top, 0, -180); p.lineTo(0, h - r);
                p.addRoundRect(0, h * .45f, w, h, r, r, Path.Direction.CW); break;
            case 7: p.moveTo(0, 0); p.lineTo(w, 0); p.lineTo(w * .3f, h); break;
            case 8: p.addRoundRect(0, 0, w, m, r, r, Path.Direction.CW);
                p.addRoundRect(0, m, w, h, r, r, Path.Direction.CW); break;
            default: p.addRoundRect(0, 0, w, h * .55f, r, r, Path.Direction.CW);
                p.moveTo(w, r); p.lineTo(w, h - r); p.arcTo(bot, 0, 180);
        }
        return p;
    }
}
