package com.erion.colorlock;

import android.graphics.*;

/** Flowix's own wallpapers: glass orbs and light ribbons, still or moving. */
final class Art {
    static final int COUNT = 9;
    private static final int[][] C = {   // background, light A, light B
        {0xFF04040A, 0xFF9D6BFF, 0xFFFF9A3D}, {0xFF02080F, 0xFF2FD6FF, 0xFF4B5BFF},
        {0xFF0A0206, 0xFFFF4F7B, 0xFFB43CFF}, {0xFF020A06, 0xFF3DFF8B, 0xFF19B8C9},
        {0xFF06040C, 0xFFFFD36B, 0xFFFF5E62}, {0xFF03050D, 0xFF6FA8FF, 0xFFE3B8FF},
        {0xFF050509, 0xFF35E0C0, 0xFF7A5CFF}, {0xFF0B0400, 0xFFFFB020, 0xFFFF3D6E},
        {0xFF000000, 0xFFBFD8FF, 0xFF5C6B8A}};

    static Bitmap still(int n, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        draw(new Canvas(b), n, w, h, 0f);
        return b;
    }

    /** n % 3 picks the composition: two orbs, rising orb, or ribbons. */
    static void draw(Canvas cv, int n, int w, int h, float t) {
        int[] c = C[n % COUNT];
        cv.drawColor(c[0]);
        float dx = (float) Math.sin(t) * w * .07f, dy = (float) Math.cos(t * .8f) * h * .025f;
        if (n % 3 == 0) {
            orb(cv, w * .05f + dx, h * .42f + dy, w * .95f, c[1]);
            orb(cv, w * 1.0f - dx, h * .93f - dy, w * .9f, c[2]);
        } else if (n % 3 == 1) {
            orb(cv, w * .5f + dx, h * 1.08f + dy, w * 1.05f, c[1]);
            orb(cv, w * .78f - dx, h * .63f - dy, w * .34f, c[2]);
        } else {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setStyle(Paint.Style.STROKE);
            for (int i = 0; i < 4; i++) {
                float y = h * (.48f + i * .12f);
                Path path = new Path();
                path.moveTo(-w * .2f, y + dy * i);
                path.cubicTo(w * .3f + dx, y - h * .2f, w * .6f - dx, y + h * .18f, w * 1.2f, y - h * .14f);
                int color = i % 2 == 0 ? c[1] : c[2];
                p.setShader(new LinearGradient(0, y, w, y - h * .1f,
                    new int[]{color & 0x00FFFFFF, color, color & 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
                p.setStrokeWidth(w * .16f);
                p.setAlpha(90);
                cv.drawPath(path, p);
                p.setStrokeWidth(w * .012f);
                p.setAlpha(255);
                cv.drawPath(path, p);
            }
        }
    }

    // a dark glass ball: light gathers toward the upper rim
    private static void orb(Canvas cv, float x, float y, float r, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int clear = color & 0x00FFFFFF;
        p.setShader(new RadialGradient(x, y + r * .35f, r * 1.35f,
            new int[]{0xFF000000, clear | 0xE6000000, color, 0xFFFFFFFF},
            new float[]{.3f, .72f, .94f, 1f}, Shader.TileMode.CLAMP));
        cv.drawCircle(x, y, r, p);
        p.setShader(new LinearGradient(x, y - r, x, y, 0xCCFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, r * .006f));
        cv.drawCircle(x, y, r, p);
    }
}
