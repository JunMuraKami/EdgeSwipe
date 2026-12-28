package local.edgeswipe;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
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
 * Androidとの受け渡しだけを行う。判定と配置の計算はRust(Core)が行う。
 * このクラスはシステム設定を読み書きしない。
 */
public final class SwipeService extends AccessibilityService implements DisplayManager.DisplayListener {
    /** Rust側の LONG_HOLD_MS より少し長くする。 */
    private static final long RECHECK_MS = 135;

    private static SwipeService instance;
    private WindowManager windows;
    private DisplayManager displays;
    private KeyguardManager keyguard;
    private View[] zones;
    private HintView hint;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable recheck;
    private final long[] placed = new long[16];
    private int keyboardTop = -1;
    private boolean fullscreen;
    private boolean statusBarSeen;

    /** 動作中のサービス。止まっていればnull。メインスレッドからだけ使う。 */
    static SwipeService running() { return instance; }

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
        zones = new View[Core.zoneCount()];
        for (int i = 0; i < zones.length; i++) {
            zones[i] = createZone(i);
            windows.addView(zones[i], params(i));
        }
        hint = new HintView(this);
        hint.setVisibility(View.GONE);
        windows.addView(hint, hintParams(0));
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screen, filter, Context.RECEIVER_NOT_EXPORTED);
        displays.registerDisplayListener(this, handler);
        show(!keyguard.isKeyguardLocked());
        instance = this;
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
            hint.prepare(Core.hint(index, e.getRawX(), e.getRawY(), size.x, size.y, density()));
        }
        handle(index, view, e.getActionMasked(), e.getRawX(), e.getRawY(), e.getEventTime());
    }

    private void handle(int index, View view, int event, float x, float y, long time) {
        if (recheck != null) {
            handler.removeCallbacks(recheck);
            recheck = null;
        }
        long result = Core.touch(index, event, x, y, time, density(), fullscreen);
        if ((result & Core.PENDING) != 0) {
            // 指が止まるとイベントが来ないので、時間が来たら同じ位置で判定し直す
            recheck = () -> handle(index, view, MotionEvent.ACTION_MOVE, x, y, SystemClock.uptimeMillis());
            handler.postDelayed(recheck, RECHECK_MS);
        }
        showHint(result);
        if ((result & Core.HAPTIC) != 0) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
        int action = (int) result & 0xff;
        if (action != 0) performGlobalAction(action);
    }

    private void showHint(long result) {
        int action = (int) (result >> 16) & 0xff;
        if (action == 0) {
            hint.hide();
            return;
        }
        if (hint.needsPlacing()) windows.updateViewLayout(hint, hintParams(hint.area()));
        hint.show(action, (int) (result >> 32), (result & Core.ARMED) != 0, (result & Core.LONG) != 0);
    }

    private float density() { return getResources().getDisplayMetrics().density; }

    private Point displaySize() {
        Point size = new Point();
        displays.getDisplay(Display.DEFAULT_DISPLAY).getRealSize(size);
        return size;
    }

    private long place(int index) {
        Point size = displaySize();
        int keyboard = keyboardTop < 0 ? 0 : Math.max(0, size.y - keyboardTop);
        return Core.layout(index, size.x, size.y, keyboard, density());
    }

    private WindowManager.LayoutParams params(int index) {
        placed[index] = place(index);
        return overlay(placed[index], 0, "EdgeSwipe " + index);
    }

    /** 操作中のアイコン用。タッチは受け取らず、下の画面へ通す。 */
    private WindowManager.LayoutParams hintParams(long area) {
        return overlay(area, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, "EdgeSwipe hint");
    }

    private WindowManager.LayoutParams overlay(long r, int extraFlags, String title) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                (int) (r >> 16) & 0xffff, (int) r & 0xffff,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | extraFlags,
                PixelFormat.TRANSPARENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.x = (int) (r >> 48) & 0xffff;
        p.y = (int) (r >> 32) & 0xffff;
        p.setFitInsetsTypes(0);
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        p.setTitle(title);
        return p;
    }

    private void relayout() {
        if (zones == null) return;
        for (int i = 0; i < zones.length; i++) {
            if (place(i) != placed[i]) windows.updateViewLayout(zones[i], params(i));
        }
    }

    private void show(boolean visible) {
        if (zones == null) return;
        for (View zone : zones) zone.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) hint.hide();
    }

    /** キーボードの位置だけを調べる。画面の文字や部品は読まない。 */
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event.getEventType() != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return;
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
        stop();
        return false;
    }

    @Override public void onDestroy() {
        stop();
        super.onDestroy();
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
        unregisterReceiver(screen);
        displays.unregisterDisplayListener(this);
    }
}
