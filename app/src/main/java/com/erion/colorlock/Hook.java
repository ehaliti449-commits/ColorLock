package com.erion.colorlock;

import android.graphics.Typeface;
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
        parent.addView(c, new ViewGroup.LayoutParams(-1, -2));
        c.post(() -> {
            c.setPivotY(0);
            c.setScaleY(1.8f);
            c.setTranslationY(y);
            if (!hide || !c.isShown() || c.getHeight() == 0) return;
            try {
                Object provider = XposedHelpers.callMethod(plugin, "getClockProvider");
                View stock = (View) XposedHelpers.callMethod(provider, "getClockView", 0);
                if (stock != null) stock.setAlpha(0f);
            } catch (Throwable t) { log("could not hide stock clock: " + t); }
        });
        log("clock added");
    }

    private static void log(String s) { XposedBridge.log("ColorLock: " + s); }
}
