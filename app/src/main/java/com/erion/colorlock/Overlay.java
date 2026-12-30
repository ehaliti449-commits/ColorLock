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

    private float power = 1f;      // charging animation progress
    private int level;

    public void charge(int percent) {
        level = percent;
        android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(2600);
        a.setInterpolator(new android.view.animation.LinearInterpolator());
        a.addUpdateListener(v -> { power = (float) v.getAnimatedValue(); invalidate(); });
        a.start();
    }

    private void drawCharge(Canvas c, float w, float h, float d) {
        float fade = Math.min(1f, Math.min(power * 6f, (1f - power) * 4f));
        float x = w / 2, y = h * .58f, r = 78 * d;
        float grow = 1f - (float) Math.pow(1f - Math.min(1f, power * 2f), 3);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setColor(0x000000);
        q.setAlpha((int) (150 * fade));
        c.drawCircle(x, y, r, q);
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeCap(Paint.Cap.ROUND);
        q.setStrokeWidth(8 * d);
        q.setColor(0xFF3DFF8B);
        q.setAlpha((int) (255 * fade));
        c.drawArc(x - r, y - r, x + r, y + r, -90, 3.6f * level * grow, false, q);
        q.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 18; i++) {      // bubbles rising into the ring
            float k = (power * 1.6f + i * .137f) % 1f;
            float bx = x + (float) Math.sin(i * 2.4f + k * 3f) * r * (1.1f - k);
            q.setAlpha((int) (170 * fade * k));
            c.drawCircle(bx, h - (h - y - r) * k, (2 + i % 4) * d, q);
        }
        q.setColor(Color.WHITE);
        q.setAlpha((int) (255 * fade));
        q.setTextAlign(Paint.Align.CENTER);
        q.setTextSize(44 * d);
        c.drawText(Math.round(level * grow) + "%", x, y + 15 * d, q);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xE6FFFFFF);
        c.drawRoundRect(w * .33f, h - 9 * d, w * .67f, h - 5 * d, 2 * d, 2 * d, p);
        if (power < 1f) drawCharge(c, w, h, d);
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
