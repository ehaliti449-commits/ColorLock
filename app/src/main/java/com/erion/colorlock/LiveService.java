package com.erion.colorlock;

import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

/** Draws the chosen wallpaper slowly moving, only while it is visible. */
public class LiveService extends WallpaperService {
    @Override public Engine onCreateEngine() {
        return new Engine() {
            private final Handler handler = new Handler(Looper.getMainLooper());
            private boolean visible;
            private int style;
            private final Runnable frame = this::step;

            private void step() {
                handler.removeCallbacks(frame);
                if (!visible) return;
                SurfaceHolder holder = getSurfaceHolder();
                Canvas c = holder.lockHardwareCanvas();
                if (c != null) {
                    float t = (android.os.SystemClock.uptimeMillis() % 62832) / 10000f;
                    Art.draw(c, style, c.getWidth(), c.getHeight(), t * 2f);
                    holder.unlockCanvasAndPost(c);
                }
                handler.postDelayed(frame, 33);
            }

            @Override public void onVisibilityChanged(boolean v) {
                visible = v;
                style = getSharedPreferences("live", MODE_PRIVATE).getInt("style", 0);
                step();
            }

            @Override public void onSurfaceDestroyed(SurfaceHolder holder) {
                visible = false;
                handler.removeCallbacks(frame);
            }
        };
    }
}
