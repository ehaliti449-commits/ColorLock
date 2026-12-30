package com.erion.colorlock;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;

/** A round liquid glass button drawn over a One UI shortcut. It takes no touches. */
public class GlassButton extends View {
    private final GlassClock glass;     // shares its copy of the wallpaper
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    Drawable icon;

    public GlassButton(Context c, GlassClock glass) {
        super(c);
        this.glass = glass;
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2f;
        Path circle = new Path();
        circle.addCircle(w / 2, h / 2, r - 1, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(circle);
        if (glass.backdrop != null) {
            int[] at = new int[2];
            getLocationOnScreen(at);
            canvas.scale(1.25f, 1.25f, w / 2, h / 2);
            canvas.drawBitmap(glass.backdrop, null,
                new RectF(-at[0], -at[1], glass.backW - at[0], glass.backH - at[1]), p);
        }
        canvas.restore();
        p.setShader(new LinearGradient(0, 0, w, h,
            new int[]{0x55FFFFFF, 0x18FFFFFF, 0x30FFFFFF}, null, Shader.TileMode.CLAMP));
        canvas.drawPath(circle, p);
        // a soft highlight that fades out, not a solid outline
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(r * .035f);
        p.setShader(new LinearGradient(0, 0, w, h,
            new int[]{0x99FFFFFF, 0x08FFFFFF, 0x55FFFFFF}, null, Shader.TileMode.CLAMP));
        canvas.drawPath(circle, p);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
        if (icon != null) {
            int s = (int) (r * .95f);
            icon.setBounds((int) (w - s) / 2, (int) (h - s) / 2, (int) (w + s) / 2, (int) (h + s) / 2);
            icon.draw(canvas);
        }
    }
}
