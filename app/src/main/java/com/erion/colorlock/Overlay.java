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

    private float fx = -1, fy = -1;     // sensor position on screen
    private long last;

    /** Starts a light burst at the fingerprint sensor (screen pixels, -1 if unknown). */
    public void burst(float x, float y) {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - last < 700) return;
        last = now;
        fx = x;
        fy = y;
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(650);
        a.setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f));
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
        int[] at = new int[2];
        getLocationOnScreen(at);
        float x = fx < 0 ? w / 2 : fx - at[0], y = fy < 0 ? h * .79f : fy - at[1];
        float fade = 1f - t, r = 34 * d + 110 * d * t;
        // soft glow under the finger
        p.setShader(new RadialGradient(x, y, r, new int[]{(int) (110 * fade) << 24 | 0xBFE4FF, 0x00BFE4FF},
            null, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
        // two thin rings
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(Color.WHITE);
        p.setAlpha((int) (210 * fade));
        p.setStrokeWidth(2 * d);
        c.drawCircle(x, y, r * .72f, p);
        p.setAlpha((int) (90 * fade));
        p.setStrokeWidth(d);
        c.drawCircle(x, y, r, p);
        // fine rays flying outward
        for (int i = 0; i < 36; i++) {
            double angle = i * Math.PI / 18;
            float from = r * (.85f + (i % 3) * .12f), to = from + (8 + (i % 4) * 6) * d * fade;
            p.setAlpha((int) (170 * fade));
            c.drawLine(x + (float) Math.cos(angle) * from, y + (float) Math.sin(angle) * from,
                x + (float) Math.cos(angle) * to, y + (float) Math.sin(angle) * to, p);
        }
    }
}
