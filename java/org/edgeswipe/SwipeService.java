package org.edgeswipe;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityWindowInfo;

/**
 * Androidとの受け渡しを行う。判定は Tracker、配置の計算は Area が行う。
 * システム設定は読み書きしない。
 */
public final class SwipeService extends AccessibilityService implements DisplayManager.DisplayListener {
    private static final Zone[] ZONES = Zone.values();

    private static final int PREVIEW_COLOR = 0x661A73E8;

    private static SwipeService instance;
    private static boolean preview;
    /** モジュールの状態が変わったときに設定画面を更新する */
    private static Runnable statusListener;
    private SharedPreferences prefs;
    private Config config;
    private WindowManager windows;
    private DisplayManager displays;
    private KeyguardManager keyguard;
    private View[] zones;
    private HintView hint;
    private NavBarLink navBar;
    private final AppHistory apps = new AppHistory();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable recheck;
    private final Area[] placed = new Area[ZONES.length];
    private final Tracker[] trackers = new Tracker[ZONES.length];
    private int keyboardTop = -1;
    private boolean fullscreen;
    private boolean statusBarSeen;
    private boolean shown;

    /** 動作中のサービス。止まっていればnull。メインスレッドからだけ使う。 */
    static SwipeService running() { return instance; }

    /** 設定画面を開いている間、帯に色を付けて見えるようにする。 */
    static void setPreview(boolean on) {
        preview = on;
        if (instance != null) instance.paintZones();
    }

    static void setStatusListener(Runnable listener) { statusListener = listener; }

    /** LSPosedモジュールとして動いているか */
    boolean moduleReady() { return navBar != null && navBar.ready(); }

    private void paintZones() {
        for (View zone : zones) zone.setBackgroundColor(preview ? PREVIEW_COLOR : Color.TRANSPARENT);
    }

    // SharedPreferencesは弱参照で持つだけなので、フィールドに置いておく
    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (p, key) -> {
        config = Prefs.load(p);
        for (Tracker tracker : trackers) tracker.configure(config);
        relayout();
        show(shown);
        if (key == null || key.equals(Prefs.HIDE_BAR)) navBar.setHide(Prefs.hideBar(p));
    };

    void restart() { onServiceConnected(); }

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            show(Intent.ACTION_USER_PRESENT.equals(intent.getAction()) || !keyguard.isKeyguardLocked());
        }
    };

    @Override protected void onServiceConnected() {
        stop();
        windows = getSystemService(WindowManager.class);
        displays = getSystemService(DisplayManager.class);
        keyguard = getSystemService(KeyguardManager.class);
        prefs = Prefs.open(this);
        config = Prefs.load(prefs);
        zones = new View[ZONES.length];
        for (int i = 0; i < zones.length; i++) {
            trackers[i] = new Tracker(ZONES[i], config);
            zones[i] = createZone(i);
            windows.addView(zones[i], params(i));
        }
        paintZones();
        prefs.registerOnSharedPreferenceChangeListener(changed);
        hint = new HintView(this);
        hint.setVisibility(View.GONE);
        windows.addView(hint, hintParams(new Area(0, 0, 1, 1)));
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screen, filter, Context.RECEIVER_NOT_EXPORTED);
        displays.registerDisplayListener(this, handler);
        show(!keyguard.isKeyguardLocked());
        instance = this;
        if (navBar == null) {
            navBar = new NavBarLink(this, handler, () -> { if (statusListener != null) statusListener.run(); });
        }
        navBar.setHide(Prefs.hideBar(prefs));
    }

    private View createZone(int index) {
        View view = new View(this);
        view.setHapticFeedbackEnabled(true);
        view.setOnTouchListener((v, e) -> {
            onZoneTouch(index, v, e);
            return true;
        });
        view.setOnApplyWindowInsetsListener((v, insets) -> {
            boolean visible = insets.isVisible(WindowInsets.Type.statusBars());
            // ステータスバーの状態を一度も受け取れない端末では、全画面とみなさない
            statusBarSeen |= visible;
            fullscreen = statusBarSeen && !visible;
            return insets;
        });
        return view;
    }

    private void onZoneTouch(int index, View view, MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            Point size = displaySize();
            hint.prepare(ZONES[index], Area.hint(ZONES[index], e.getRawX(), e.getRawY(), size.x, size.y, density()),
                    e.getRawX(), e.getRawY());
        }
        handle(index, view, e.getActionMasked(), e.getRawX(), e.getRawY(), e.getEventTime());
    }

    private void handle(int index, View view, int event, float x, float y, long time) {
        if (recheck != null) {
            handler.removeCallbacks(recheck);
            recheck = null;
        }
        Tracker tracker = trackers[index];
        tracker.onTouch(event, x, y, time, density(), fullscreen);
        if (tracker.pending) {
            // 指が止まるとイベントが来ないので、時間が来たら同じ位置で判定し直す
            recheck = () -> handle(index, view, MotionEvent.ACTION_MOVE, x, y, SystemClock.uptimeMillis());
            handler.postDelayed(recheck, config.holdMs(ZONES[index]) + 5);
        }
        if (tracker.hintAction == Zone.Action.NONE) {
            hint.hide();
        } else {
            if (hint.needsPlacing()) windows.updateViewLayout(hint, hintParams(hint.area()));
            hint.show(tracker);
        }
        if (tracker.haptic) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        if (tracker.action == Zone.Action.PREVIOUS_APP) openPreviousApp();
        else if (tracker.action != Zone.Action.NONE) performGlobalAction(tracker.action);
    }

    private void openPreviousApp() {
        for (String name : apps.candidates()) {
            Intent intent = getPackageManager().getLaunchIntentForPackage(name);
            if (intent != null) {
                try {
                    startActivity(intent);
                    return;
                } catch (ActivityNotFoundException | SecurityException e) {
                    Log.w("EdgeSwipe", "cannot open previous app", e);
                }
            }
            apps.forget(name);
        }
    }

    /** 前面に出たアプリの名前だけを覚える。 */
    private void rememberApp(AccessibilityEvent event) {
        if (event.getPackageName() == null || event.getClassName() == null) return;
        String name = event.getPackageName().toString();
        PackageManager packages = getPackageManager();
        try {
            // キーボードやダイアログを除き、アプリの画面が出たときだけ数える
            packages.getActivityInfo(new ComponentName(name, event.getClassName().toString()), 0);
        } catch (PackageManager.NameNotFoundException e) {
            return;
        }
        ResolveInfo home = packages.resolveActivity(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        if (home != null && name.equals(home.activityInfo.packageName)) apps.onHome();
        else if (packages.getLaunchIntentForPackage(name) != null) apps.onApp(name);
    }

    private float density() { return getResources().getDisplayMetrics().density; }

    private Point displaySize() {
        Point size = new Point();
        displays.getDisplay(Display.DEFAULT_DISPLAY).getRealSize(size);
        return size;
    }

    private Area place(int index) {
        Point size = displaySize();
        int keyboard = keyboardTop < 0 ? 0 : Math.max(0, size.y - keyboardTop);
        return Area.touch(ZONES[index], config, size.x, size.y, keyboard, density());
    }

    private WindowManager.LayoutParams params(int index) {
        placed[index] = place(index);
        return overlay(placed[index], 0, "EdgeSwipe " + index);
    }

    /** 操作中のアイコン用。タッチは受け取らず、下の画面へ通す。 */
    private WindowManager.LayoutParams hintParams(Area area) {
        return overlay(area, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, "EdgeSwipe hint");
    }

    private WindowManager.LayoutParams overlay(Area area, int extraFlags, String title) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                area.w(), area.h(),
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | extraFlags,
                PixelFormat.TRANSPARENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.x = area.x();
        p.y = area.y();
        p.setFitInsetsTypes(0);
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        p.setTitle(title);
        return p;
    }

    private void relayout() {
        if (zones == null) return;
        for (int i = 0; i < zones.length; i++) {
            if (!place(i).equals(placed[i])) windows.updateViewLayout(zones[i], params(i));
        }
    }

    private void show(boolean visible) {
        if (zones == null) return;
        shown = visible;
        for (int i = 0; i < zones.length; i++) {
            zones[i].setVisibility(visible && config.used(ZONES[i]) ? View.VISIBLE : View.GONE);
        }
        if (!visible) hint.hide();
    }

    /** キーボードの位置と、前面のアプリの名前だけを調べる。画面の文字や部品は読まない。 */
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) rememberApp(event);
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOWS_CHANGED || zones == null) return;
        int top = -1;
        Rect bounds = new Rect();
        for (AccessibilityWindowInfo window : getWindows()) {
            if (window.getType() != AccessibilityWindowInfo.TYPE_INPUT_METHOD) continue;
            window.getBoundsInScreen(bounds);
            if (!bounds.isEmpty()) top = top < 0 ? bounds.top : Math.min(top, bounds.top);
        }
        if (top != keyboardTop) {
            keyboardTop = top;
            relayout();
        }
    }

    @Override public void onConfigurationChanged(Configuration config) { relayout(); }
    @Override public void onDisplayChanged(int id) { if (id == Display.DEFAULT_DISPLAY) relayout(); }
    @Override public void onDisplayAdded(int id) {}
    @Override public void onDisplayRemoved(int id) {}
    @Override public void onInterrupt() {}

    @Override public boolean onUnbind(Intent intent) {
        close();
        return false;
    }

    @Override public void onDestroy() {
        close();
        super.onDestroy();
    }

    private void close() {
        stop();
        if (navBar != null) navBar.close();
        navBar = null;
    }

    private void stop() {
        if (instance == this) instance = null;
        if (zones == null) return;
        for (View zone : zones) if (zone != null && zone.getParent() != null) windows.removeViewImmediate(zone);
        if (hint != null && hint.getParent() != null) windows.removeViewImmediate(hint);
        handler.removeCallbacksAndMessages(null);
        recheck = null;
        hint = null;
        zones = null;
        prefs.unregisterOnSharedPreferenceChangeListener(changed);
        unregisterReceiver(screen);
        displays.unregisterDisplayListener(this);
    }
}
