package com.erion.colorlock;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Swipe bar and the glass ripple shown when the screen wakes. Takes no touches. */
public class Overlay extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final GlassClock glass;
    private float t = 1f;

    public Overlay(Context c, GlassClock glass) {
        super(c);
        this.glass = glass;
    }

    public void ripple() {
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(900);
        a.setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f));
        a.addUpdateListener(v -> { t = (float) v.getAnimatedValue(); invalidate(); });
        a.start();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xE6FFFFFF);
        c.drawRoundRect(w * .33f, h - 9 * d, w * .67f, h - 5 * d, 2 * d, 2 * d, p);
        if (t >= 1f) return;
        float x = w / 2, y = h * .79f, r = w * (.08f + .95f * t), band = w * .16f * (1 - t) + 4;
        int fade = (int) (255 * (1 - t));
        if (glass.backdrop != null) {       // a lens ring: the wallpaper swells as it passes
            Path ring = new Path();
            ring.addCircle(x, y, r + band / 2, Path.Direction.CW);
            ring.addCircle(x, y, Math.max(1, r - band / 2), Path.Direction.CCW);
            c.save();
            c.clipPath(ring);
            float z = 1f + .12f * (1 - t);
            c.scale(z, z, x, y);
            p.setColor(Color.BLACK);
            p.setAlpha(fade);
            c.drawBitmap(glass.backdrop, null, new RectF(0, 0, glass.backW, glass.backH), p);
            c.restore();
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(band);
        p.setShader(new RadialGradient(x, y, r + band,
            new int[]{0, 0, (fade / 2) << 24 | 0xFFFFFF, 0},
            new float[]{0f, Math.max(0f, (r - band) / (r + band)), r / (r + band), 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
    }
}
