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
    private static SwipeService instance;
    private WindowManager windows;
    private DisplayManager displays;
    private KeyguardManager keyguard;
    private View[] zones;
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
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(screen, filter, Context.RECEIVER_NOT_EXPORTED);
        displays.registerDisplayListener(this, new Handler(Looper.getMainLooper()));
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
        int result = Core.touch(index, e.getActionMasked(), e.getRawX(), e.getRawY(), e.getEventTime(),
                getResources().getDisplayMetrics().density, fullscreen);
        if ((result & Core.HAPTIC) != 0) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
        int action = result & 0xff;
        if (action != 0) performGlobalAction(action);
    }

    private long place(int index) {
        Point size = new Point();
        displays.getDisplay(Display.DEFAULT_DISPLAY).getRealSize(size);
        int keyboard = keyboardTop < 0 ? 0 : Math.max(0, size.y - keyboardTop);
        return Core.layout(index, size.x, size.y, keyboard, getResources().getDisplayMetrics().density);
    }

    private WindowManager.LayoutParams params(int index) {
        long r = placed[index] = place(index);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                (int) (r >> 16) & 0xffff, (int) r & 0xffff,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSPARENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.x = (int) (r >> 48) & 0xffff;
        p.y = (int) (r >> 32) & 0xffff;
        p.setFitInsetsTypes(0);
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        p.setTitle("EdgeSwipe " + index);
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
        zones = null;
        unregisterReceiver(screen);
        displays.unregisterDisplayListener(this);
    }
}
