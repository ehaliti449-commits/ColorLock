package com.erion.colorlock;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.PowerManager;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.view.View;
import android.view.ViewGroup;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.util.ArrayList;
import java.util.HashSet;

public class Hook implements IXposedHookLoadPackage {
    private static final String TAG = "ColorLockClock";
    private final HashSet<Class<?>> hooked = new HashSet<>();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam p) {
        if (!p.packageName.equals("com.android.systemui")) return;
        replaceEditor();
        fingerprint(p.classLoader);
        try {
            XposedBridge.hookAllMethods(XposedHelpers.findClass(
                "com.android.systemui.keyguard.KeyguardEditModeControllerImpl", p.classLoader),
                "startEditActivity", new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam m) {
                        if (!new XSharedPreferences("com.erion.colorlock", "settings").getBoolean("editor", true)) return;
                        try {
                            ((Context) m.args[0]).startActivity(new Intent()
                                .setClassName("com.erion.colorlock", "com.erion.colorlock.SetsActivity")
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                            m.setResult(null);
                        } catch (Throwable t) { log("own editor failed, stock opens: " + t); }
                    }
                });
        } catch (Throwable t) { log("editor hook failed: " + t); }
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

    // Long press on the lock screen: open our editor instead of Samsung's.
    private void replaceEditor() {
        XC_MethodHook swap = new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam m) {
                for (Object arg : m.args) {
                    if (!(arg instanceof Intent)) continue;
                    Intent i = (Intent) arg;
                    String what = (i.getAction() + " " + i.getComponent() + " " + i.getPackage()).toLowerCase();
                    if (what.matches(".*(dressroom|wallpaper|lockscreen|editor).*")) log("start " + what);
                    XSharedPreferences prefs = new XSharedPreferences("com.erion.colorlock", "settings");
                    if (!what.contains("dressroom") || !prefs.getBoolean("editor", true)) return;
                    i.setComponent(new ComponentName("com.erion.colorlock", "com.erion.colorlock.SetsActivity"));
                    i.setPackage(null);
                    i.setAction(Intent.ACTION_MAIN);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    return;
                }
            }
        };
        try {
            Class<?> context = XposedHelpers.findClass("android.app.ContextImpl", null);
            XposedBridge.hookAllMethods(context, "startActivity", swap);
            XposedBridge.hookAllMethods(context, "startActivityAsUser", swap);
            XposedBridge.hookAllMethods(android.app.Instrumentation.class, "execStartActivity", swap);
        } catch (Throwable t) { log("editor hook failed: " + t); }
    }

    private synchronized void hookPlugin(Class<?> plugin) {
        if (!hooked.add(plugin)) return;
        try {
            XposedBridge.hookAllMethods(plugin, "attachFaceWidgetContainer", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam m) {
                    try {
                            ViewGroup parent = (ViewGroup) m.args[0];
                            addClock(parent, m.thisObject);
                            listen(parent, m.thisObject);
                        }
                    catch (Throwable t) { log("clock failed, stock stays: " + t); }
                }
            });
            log("hooked " + plugin.getName());
        } catch (Throwable t) { log("plugin hook failed: " + t); }
    }

    private BroadcastReceiver reload;

    // The editor's Apply button: rebuild in place, without restarting SystemUI.
    private void listen(final ViewGroup parent, final Object plugin) {
        if (reload != null) {
            try { parent.getContext().unregisterReceiver(reload); } catch (IllegalArgumentException ignored) {}
        }
        reload = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                parent.post(() -> {
                    try {
                        View root = parent.getRootView();
                        for (String tag : new String[]{"lockscreen_shortcut_left", "lockscreen_shortcut_right", "flowix_overlay"}) {
                            View old = root.findViewWithTag(tag);
                            if (old != null) ((ViewGroup) old.getParent()).removeView(old);
                        }
                        addClock(parent, plugin);
                        for (String id : new String[]{"gl_time_container", "common_date_container",
                                "lockscreen_shortcut_left", "lockscreen_shortcut_right"}) {
                            View theirs = find(root, id);
                            if (theirs != null) theirs.setAlpha(1f);
                        }
                        root.invalidate();
                    } catch (Throwable t) { log("reload failed: " + t); }
                });
            }
        };
        parent.getContext().registerReceiver(reload,
            new IntentFilter("com.erion.colorlock.RELOAD"), Context.RECEIVER_EXPORTED);
    }

    private static volatile Overlay current;
    private static Object auth;     // SystemUI's AuthController, knows where the sensor is

    private void fingerprint(ClassLoader loader) {
        try {
            XposedBridge.hookAllConstructors(XposedHelpers.findClass(
                "com.android.systemui.biometrics.AuthController", loader), new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam m) { auth = m.thisObject; }
            });
        } catch (Throwable t) { log("sensor position unavailable: " + t); }
        XC_MethodHook touched = new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam m) {
                final Overlay top = current;
                if (top == null || !extra("finger")) return;
                top.post(() -> {
                    android.graphics.Point at = sensor();
                    top.burst(at == null ? -1 : at.x, at == null ? -1 : at.y);
                });
            }
        };
        for (String name : new String[]{"com.android.keyguard.KeyguardSecUpdateMonitorImpl",
                "com.android.keyguard.KeyguardUpdateMonitor"}) {
            try {
                XposedBridge.hookAllMethods(XposedHelpers.findClass(name, loader),
                    "handleFingerprintAcquired", touched);
            } catch (Throwable t) { log("no fingerprint hook in " + name); }
        }
    }

    private static android.graphics.Point sensor() {
        if (auth == null) return null;
        for (String method : new String[]{"getUdfpsLocation", "getFingerprintSensorLocationInNaturalOrientation"}) {
            try {
                android.graphics.Point at = (android.graphics.Point) XposedHelpers.callMethod(auth, method);
                if (at != null && at.y > 0) return at;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static boolean extra(String key) {
        return new XSharedPreferences("com.erion.colorlock", "extras").getBoolean(key, true);
    }

    private void overlay(final GlassClock clock) {
        final Overlay[] top = new Overlay[1];
        final ViewTreeObserver.OnPreDrawListener l = () -> {
            if (top[0] == null) {
                ViewGroup root = (ViewGroup) clock.getRootView();
                top[0] = new Overlay(root.getContext(), clock);
                current = top[0];
                top[0].setTag("flowix_overlay");
                root.addView(top[0], new ViewGroup.LayoutParams(-1, -1));
            }
            float a = clock.getVisibility() == View.VISIBLE ? clock.getAlpha() : 0f;
            if (top[0].getAlpha() != a) top[0].setAlpha(a);
            return true;
        };
        final BroadcastReceiver wake = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                
            }
        };
        final BroadcastReceiver plugged = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                if (top[0] == null || !extra("charge")) return;
                android.os.BatteryManager battery = (android.os.BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
                top[0].charge(battery.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY));
            }
        };
        clock.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) {
                v.getViewTreeObserver().addOnPreDrawListener(l);
                v.getContext().registerReceiver(plugged, new IntentFilter(Intent.ACTION_POWER_CONNECTED));
                v.getContext().registerReceiver(wake, new IntentFilter(Intent.ACTION_SCREEN_ON));
            }
            public void onViewDetachedFromWindow(View v) {
                v.getViewTreeObserver().removeOnPreDrawListener(l);
                try { v.getContext().unregisterReceiver(wake); } catch (IllegalArgumentException ignored) {}
                try { v.getContext().unregisterReceiver(plugged); } catch (IllegalArgumentException ignored) {}
            }
        });
        if (clock.isAttachedToWindow()) {
            clock.getViewTreeObserver().addOnPreDrawListener(l);
            clock.getContext().registerReceiver(wake, new IntentFilter(Intent.ACTION_SCREEN_ON));
            clock.getContext().registerReceiver(plugged, new IntentFilter(Intent.ACTION_POWER_CONNECTED));
        }
    }

    private void addClock(ViewGroup parent, final Object plugin) {
        XSharedPreferences prefs = new XSharedPreferences("com.erion.colorlock", "settings");
        View old = parent.findViewWithTag(TAG);
        if (old != null) parent.removeView(old);
        if (!prefs.getBoolean("enabled", false)) return;

        final boolean hide = prefs.getBoolean("hide", false);
        final float y = prefs.getInt("y", 120) * parent.getResources().getDisplayMetrics().density;
        float d = parent.getResources().getDisplayMetrics().density;
        GlassClock c = new GlassClock(parent.getContext());
        c.setTag(TAG);
        c.style(prefs.getInt("width", 94), prefs.getInt("stroke", 15), prefs.getInt("color", 0xFFFFFFFF));
        c.look(prefs.getInt("look", 0));
        c.battery(prefs.getBoolean("battery", false));
        c.setVisibility(View.INVISIBLE);
        parent.addView(c, new ViewGroup.LayoutParams(-1, (int) (prefs.getInt("height", 400) * d)));
        c.setTranslationY(y);
        follow(c, plugin, hide);
        shortcuts(c);
        overlay(c);
        log("clock added");
    }

    // Show only on the locked screen, fading together with Samsung's own container.
    private void follow(final View clock, final Object plugin, final boolean hide) {
        final View[] stock = new View[1];
        final boolean aod = extra("aod");
        final View[] list = new View[1];
        final KeyguardManager km =
            (KeyguardManager) clock.getContext().getSystemService(Context.KEYGUARD_SERVICE);
        final PowerManager power =
            (PowerManager) clock.getContext().getSystemService(Context.POWER_SERVICE);
        // The AOD keeps our clock; Samsung's digits there may sit in another window.
        final ArrayList<View> hidden = new ArrayList<>();
        final Runnable sweep = () -> {
            if (!hide || power.isInteractive() || clock.getAlpha() < 0.01f) return;
            for (View root : windows()) {
                for (String id : new String[]{"gl_time_container", "common_date_container"}) {
                    View v = find(root, id);
                    if (v == null) continue;
                    v.setAlpha(0f);
                    if (!hidden.contains(v)) hidden.add(v);
                }
            }
        };
        final BroadcastReceiver screen = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) {
                    for (View v : hidden) v.setAlpha(1f);
                    hidden.clear();
                } else {
                    for (int ms : new int[]{100, 500, 1200, 3000}) clock.postDelayed(sweep, ms);
                    if (!dumped && Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                        dumped = true;
                        clock.postDelayed(() -> { for (View r : windows()) report(r, r); }, 4000);
                    }
                }
                clock.invalidate();
                clock.getRootView().invalidate();
            }
        };
        IntentFilter off = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        off.addAction(Intent.ACTION_SCREEN_ON);
        off.addAction(Intent.ACTION_TIME_TICK);
        clock.getContext().registerReceiver(screen, off);
        final ViewTreeObserver.OnPreDrawListener l = () -> {
            float a = 0f;
            try {
                View ref = (View) XposedHelpers.callMethod(plugin, "getContainerView");
                if (ref != null && km.isKeyguardLocked()) a = effectiveAlpha(ref);
                if (!power.isInteractive()) a *= aod ? 0.7f : 0f;
                if (hide && ref != null) {
                    if (stock[0] == null || !stock[0].isAttachedToWindow())
                        stock[0] = find(ref, "gl_time_container");
                    // Hide Samsung's digits only while ours are on screen. The date stays.
                    float theirs = a > 0.01f && clock.getHeight() > 0 ? 0f : 1f;
                    if (stock[0] != null) stock[0].setAlpha(theirs);
                    View day = find(ref, "common_date_container");
                    if (day != null) day.setAlpha(theirs);
                }
            } catch (Throwable t) { a = 0f; }
            try {
                if (list[0] == null || !list[0].isAttachedToWindow())
                    list[0] = find(clock.getRootView(), "notification_stack_scroller");
                ((GlassClock) clock).limit(room(clock, list[0]));
            } catch (Throwable t) { ((GlassClock) clock).limit(Integer.MAX_VALUE); }
            if (clock.getAlpha() != a) clock.setAlpha(a);
            int v = a > 0.01f ? View.VISIBLE : View.INVISIBLE;
            if (clock.getVisibility() != v) clock.setVisibility(v);
            return true;
        };
        clock.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) { v.getViewTreeObserver().addOnPreDrawListener(l); }
            public void onViewDetachedFromWindow(View v) {
                try { v.getContext().unregisterReceiver(screen); } catch (IllegalArgumentException ignored) {} v.getViewTreeObserver().removeOnPreDrawListener(l); }
        });
        if (clock.isAttachedToWindow()) clock.getViewTreeObserver().addOnPreDrawListener(l);
    }

    // Space between the clock's top and the first visible notification.
    private static int room(View clock, View list) {
        if (!(list instanceof ViewGroup)) return Integer.MAX_VALUE;
        int[] at = new int[2];
        clock.getLocationOnScreen(at);
        int clockTop = at[1], first = Integer.MAX_VALUE;
        ViewGroup g = (ViewGroup) list;
        for (int i = 0; i < g.getChildCount(); i++) {
            View row = g.getChildAt(i);
            if (row.getVisibility() != View.VISIBLE || row.getHeight() == 0 || row.getAlpha() < 0.1f
                || !row.getClass().getSimpleName().contains("NotificationRow")) continue;
            row.getLocationOnScreen(at);
            first = Math.min(first, at[1]);
        }
        if (first == Integer.MAX_VALUE) return first;
        float d = clock.getResources().getDisplayMetrics().density;
        return Math.max((int) (90 * d), first - clockTop - (int) (12 * d));
    }

    private static boolean dumped;

    private static ArrayList<View> windows() {
        try {
            Class<?> c = Class.forName("android.view.WindowManagerGlobal");
            Object wm = XposedHelpers.callStaticMethod(c, "getInstance");
            return new ArrayList<>((java.util.List<View>) XposedHelpers.getObjectField(wm, "mViews"));
        } catch (Throwable t) { return new ArrayList<>(); }
    }

    // Log every clock-like view on the AOD, in case one is still showing.
    private static void report(View v, View root) {
        if (v.getClass().getSimpleName().contains("Clock") && v.isShown()) {
            String id = "-";
            try { id = v.getResources().getResourceEntryName(v.getId()); } catch (Throwable ignored) {}
            log("aod " + v.getClass().getName() + " id=" + id + " " + v.getWidth() + "x" + v.getHeight()
                + " window=" + root.getClass().getSimpleName());
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) report(g.getChildAt(i), root);
        }
    }

    // Flowix glass over One UI's shortcuts. Theirs stay underneath, invisible, and still work.
    private void shortcuts(final GlassClock clock) {
        final String[] ids = {"lockscreen_shortcut_left", "lockscreen_shortcut_right"};
        final View[] theirs = new View[2];
        final GlassButton[] ours = new GlassButton[2];
        final ViewTreeObserver.OnPreDrawListener l = () -> {
            try {
                ViewGroup root = (ViewGroup) clock.getRootView();
                for (int i = 0; i < 2; i++) {
                    if (theirs[i] == null || !theirs[i].isAttachedToWindow()) theirs[i] = find(root, ids[i]);
                    View t = theirs[i];
                    if (t == null) continue;
                    ImageView image = picture(t);
                    if (ours[i] == null) {
                        if (image == null || image.getDrawable() == null) continue;
                        View old = root.findViewWithTag(ids[i]);
                        if (old != null) root.removeView(old);
                        ours[i] = new GlassButton(root.getContext(), clock);
                        ours[i].setTag(ids[i]);
                        root.addView(ours[i], new ViewGroup.LayoutParams(t.getWidth(), t.getHeight()));
                    }
                    if (image != null && image.getDrawable() != null && image.getDrawable().getConstantState() != null) {
                        if (ours[i].icon == null) ours[i].icon = image.getDrawable().getConstantState().newDrawable().mutate();
                        ours[i].icon.setTint(0xFFFFFFFF);
                    }
                    // follows the clock: shown only on the lit, locked screen
                    float a = clock.getVisibility() == View.VISIBLE && t.getParent() instanceof View
                        && t.getWidth() > 0 && t.getVisibility() == View.VISIBLE
                        ? effectiveAlpha((View) t.getParent()) : 0f;
                    int[] at = new int[2], base = new int[2];
                    t.getLocationOnScreen(at);
                    ours[i].getLocationOnScreen(base);
                    float dx = at[0] - base[0], dy = at[1] - base[1];
                    if (dx != 0 || dy != 0) {
                        ours[i].setTranslationX(ours[i].getTranslationX() + dx);
                        ours[i].setTranslationY(ours[i].getTranslationY() + dy);
                        ours[i].invalidate();
                    }
                    if (ours[i].getAlpha() != a) ours[i].setAlpha(a);
                    float hidden = a > 0.01f ? 0f : 1f;
                    if (t.getAlpha() != hidden) t.setAlpha(hidden);
                }
            } catch (Throwable e) { log("shortcuts: " + e); }
            return true;
        };
        clock.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            public void onViewAttachedToWindow(View v) { v.getViewTreeObserver().addOnPreDrawListener(l); }
            public void onViewDetachedFromWindow(View v) { v.getViewTreeObserver().removeOnPreDrawListener(l); }
        });
        if (clock.isAttachedToWindow()) clock.getViewTreeObserver().addOnPreDrawListener(l);
    }

    private static ImageView picture(View v) {
        if (v instanceof ImageView) return (ImageView) v;
        if (v instanceof ViewGroup)
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                ImageView found = picture(((ViewGroup) v).getChildAt(i));
                if (found != null) return found;
            }
        return null;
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
