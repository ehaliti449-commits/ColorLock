package com.erion.colorlock;

import android.app.KeyguardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.view.ViewTreeObserver;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextClock;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.util.HashSet;

public class Hook implements IXposedHookLoadPackage {
    private static final String TAG = "ColorLockClock";
    private final HashSet<Class<?>> hooked = new HashSet<>();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        if (!p.packageName.equals("com.android.systemui")) return;
        try {
            Class<?> manager = XposedHelpers.findClass(
                "com.android.systemui.facewidget.plugin.PluginFaceWidgetManager", p.classLoader);
            XposedBridge.hookAllMethods(manager, "onPluginConnected", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam m) {
                    hookPlugin(m.args[0].getClass());
                }
            });
            log("waiting for clock plugin");
        } catch (Throwable t) { log("init failed: " + t); }
    }

    private synchronized void hookPlugin(Class<?> plugin) {
        if (!hooked.add(plugin)) return;
        try {
            XposedBridge.hookAllMethods(plugin, "attachFaceWidgetContainer", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam m) {
                    try { addClock((ViewGroup) m.args[0], m.thisObject); }
                    catch (Throwable t) { log("clock failed, stock stays: " + t); }
                }
            });
            log("hooked " + plugin.getName());
        } catch (Throwable t) { log("plugin hook failed: " + t); }
    }

    private void addClock(ViewGroup parent, final Object plugin) {
        XSharedPreferences prefs = new XSharedPreferences("com.erion.colorlock", "settings");
        View old = parent.findViewWithTag(TAG);
        if (old != null) parent.removeView(old);
        if (!prefs.getBoolean("enabled", false)) return;

        final boolean hide = prefs.getBoolean("hide", false);
        final float y = prefs.getInt("y", 120) * parent.getResources().getDisplayMetrics().density;
        TextClock c = new TextClock(parent.getContext());
        c.setTag(TAG);
        c.setFormat12Hour("h:mm");
        c.setFormat24Hour("HH:mm");
        c.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        c.setTextSize(prefs.getInt("size", 110));
        c.setTextColor(0xCCFFFFFF);
        c.setShadowLayer(12f, 0f, 2f, 0x55000000);
        c.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        c.setIncludeFontPadding(false);
        c.setVisibility(View.INVISIBLE);
        parent.addView(c, new ViewGroup.LayoutParams(-1, -2));
        follow(c, plugin, hide);
        c.post(() -> {
            c.setPivotY(0);
            c.setScaleY(1.8f);
            c.setTranslationY(y);
        });
        log("clock added");
    }

    // Show only on the locked screen, fading together with Samsung's own container.
    private void follow(final View clock, final Object plugin, final boolean hide) {
        final View[] stock = new View[1];
        final KeyguardManager km =
            (KeyguardManager) clock.getContext().getSystemService(Context.KEYGUARD_SERVICE);
        final ViewTreeObserver.OnPreDrawListener l = () -> {
            float a = 0f;
            try {
                View ref = (View) XposedHelpers.callMethod(plugin, "getContainerView");
                if (ref != null && km.isKeyguardLocked()) a = effectiveAlpha(ref);
                if (hide && ref != null) {
                    if (stock[0] == null || !stock[0].isAttachedToWindow())
                        stock[0] = find(ref, "gl_time_container");
                    // Hide Samsung's digits only while ours are on screen. The date stays.
                    if (stock[0] != null) stock[0].setAlpha(a > 0.01f && clock.getHeight() > 0 ? 0f : 1f);
                }
            } catch (Throwable t) { a = 0f; }
            if (clock.getAlpha() != a) clock.setAlpha(a);
            int v = a > 0.01f ? View.VISIBLE : View.INVISIBLE;
            if (clock.getVisibility() != v) clock.setVisibility(v);
            return true;
        };
        clock.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) { v.getViewTreeObserver().addOnPreDrawListener(l); }
            public void onViewDetachedFromWindow(View v) { v.getViewTreeObserver().removeOnPreDrawListener(l); }
        });
        if (clock.isAttachedToWindow()) clock.getViewTreeObserver().addOnPreDrawListener(l);
    }

    private static float effectiveAlpha(View v) {
        float a = 1f;
        while (v != null) {
            if (v.getVisibility() != View.VISIBLE) return 0f;
            a *= v.getAlpha();
            v = v.getParent() instanceof View ? (View) v.getParent() : null;
        }
        return a;
    }

    private static View find(View v, String name) {
        try {
            if (v.getId() != View.NO_ID && name.equals(v.getResources().getResourceEntryName(v.getId())))
                return v;
        } catch (Throwable ignored) {}
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                View found = find(g.getChildAt(i), name);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static void log(String s) { XposedBridge.log("ColorLock: " + s); }
}
