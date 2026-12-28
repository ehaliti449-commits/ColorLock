package com.erion.colorlock;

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
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { invalidate(); }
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
        if (px != limit) { limit = px; invalidate(); }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        getContext().registerReceiver(tick, f);
    }

    @Override protected void onDetachedFromWindow() {
        try { getContext().unregisterReceiver(tick); } catch (IllegalArgumentException ignored) {}
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        String t = DateFormat.format(DateFormat.is24HourFormat(getContext()) ? "HHmm" : "hmm", new Date()).toString();
        int n = t.length();
        float cell = getWidth() * widthPct / 4.4f, gap = cell * 0.4f;
        float sw = cell * strokePct, w = cell * 0.8f, h = Math.min(getHeight(), limit) - sw - 8;
        float x = (getWidth() - n * cell - gap) / 2f;
        Path all = new Path();
        for (int i = 0; i < n; i++) {
            if (i == n - 2) {
                float mid = x + gap / 2;
                all.moveTo(mid, h * 0.35f); all.lineTo(mid, h * 0.351f);
                all.moveTo(mid, h * 0.65f); all.lineTo(mid, h * 0.651f);
                x += gap;
            }
            all.addPath(digit(t.charAt(i) - '0', w, h), x + (cell - w) / 2, 0);
            x += cell;
        }
        all.offset(0, sw / 2 + 2);

        int layer = canvas.saveLayer(0, 0, getWidth(), getHeight(), null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        // rim: draw the full tube, then cut out its inside
        p.setStrokeWidth(sw);
        p.setShader(new LinearGradient(0, 0, getWidth(), getHeight(),
            new int[]{alpha(240), alpha(110), alpha(210)}, null, Shader.TileMode.CLAMP));
        canvas.drawPath(all, p);
        p.setShader(null);
        p.setStrokeWidth(sw - Math.max(3f, sw * 0.16f));
        p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        canvas.drawPath(all, p);
        p.setXfermode(null);
        // glass body
        p.setShader(new LinearGradient(0, 0, 0, getHeight(), alpha(80), alpha(35), Shader.TileMode.CLAMP));
        canvas.drawPath(all, p);
        p.setShader(null);
        canvas.restoreToCount(layer);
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
