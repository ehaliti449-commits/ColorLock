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
    private int limit = Integer.MAX_VALUE;
    private Bitmap backdrop;          // small copy of the wallpaper: upscaling it frosts it
    private boolean fixed;            // true for the editor preview
    private int backW, backH;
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
        backdrop = Bitmap.createScaledBitmap(full, Math.max(1, w / 6), Math.max(1, h / 6), true);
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
        String t = DateFormat.format(DateFormat.is24HourFormat(getContext()) ? "HHmm" : "hmm", new Date()).toString();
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
        float sw = cell * strokePct, w = cell * 0.8f, h = tall - sw - 8;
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
        all.offset(drift, sw / 2 + 2 + Math.abs(drift) / 2f);

        Path tube = new Path(), shape = new Path();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(sw);
        p.getFillPath(all, tube);
        shape.op(tube, new Path(), Path.Op.UNION);
        RectF box = new RectF();
        shape.computeBounds(box, true);

        canvas.save();
        canvas.clipPath(shape);
        if (backdrop != null) {
            int[] at = new int[2];
            if (fixed) at[1] = (int) getTranslationY(); else getLocationOnScreen(at);
            // lens: each slice of the clock magnifies the wallpaper around its own centre
            float slice = getWidth() / 5f;
            for (int i = 0; i < 5; i++) {
                canvas.save();
                canvas.clipRect(i * slice, 0, (i + 1) * slice + 1, getHeight());
                canvas.scale(1.18f, 1.06f, (i + .5f) * slice, box.centerY());
                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.BLACK);
                p.setFilterBitmap(true);
                canvas.drawBitmap(backdrop, null, new RectF(-at[0], -at[1], backW - at[0], backH - at[1]), p);
                canvas.restore();
            }
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(alpha(backdrop != null ? 75 : 170));
        canvas.drawPath(shape, p);
        // thickness: soft light on the upper left edge, soft shade on the lower right
        p.setStyle(Paint.Style.STROKE);
        float e = sw * .22f;
        p.setStrokeWidth(e);
        p.setMaskFilter(new BlurMaskFilter(e * .6f, BlurMaskFilter.Blur.NORMAL));
        canvas.save();
        canvas.translate(e * .45f, e * .45f);
        p.setColor(alpha(235));
        canvas.drawPath(shape, p);
        canvas.restore();
        canvas.save();
        canvas.translate(-e * .45f, -e * .45f);
        p.setColor(0x55001030);
        canvas.drawPath(shape, p);
        canvas.restore();
        p.setMaskFilter(null);
        canvas.restore();

        p.setStrokeWidth(Math.max(2f, sw * .06f));
        p.setColor(Color.WHITE);
        p.setShader(new LinearGradient(0, 0, getWidth(), getHeight(),
            new int[]{alpha(255), alpha(120), alpha(235)}, null, Shader.TileMode.CLAMP));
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
