package org.edgeswipe;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Insets;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.view.Display;
import android.view.WindowInsets;
import android.view.WindowManager;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;
import java.lang.ref.WeakReference;

/**
 * LSPosedで有効にしたときだけ、システムUIの中で動く。EdgeSwipeが動いている間、ナビゲーションバーの高さを0にする。
 * EdgeSwipeが止まるとバーを元に戻すので、操作できなくなることはない。
 * 何か失敗したら、バーは元の表示のままにする。
 */
public final class NavBarHook implements IXposedHookLoadPackage {
    private static final String[] BAR_CLASSES = {
        "com.android.systemui.navigationbar.views.NavigationBar",
        "com.android.systemui.navigationbar.NavigationBar",
    };
    /** 更新や自動の再起動で少し止まっただけのときに、バーがちらつかないようにする。 */
    private static final long RESTORE_DELAY_MS = 3000;

    /** 読み込みの時点ではメインスレッドの準備がまだなので、最初に使うときに作る。 */
    private Handler handler;
    private final Runnable restore = () -> setHidden(false);
    private WeakReference<Object> bar = new WeakReference<>(null);
    private boolean connected;
    private boolean hidden;
    private IBinder service;
    private IBinder.DeathRecipient death;

    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam target) {
        if (!NavBarLink.SYSTEM_UI.equals(target.packageName) || !NavBarLink.SYSTEM_UI.equals(target.processName)) return;
        for (String name : BAR_CLASSES) {
            Class<?> type = XposedHelpers.findClassIfExists(name, target.classLoader);
            if (type == null) continue;
            try {
                XposedHelpers.findAndHookMethod(type, "getBarLayoutParamsForRotation", int.class, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        onLayout(param.thisObject, (WindowManager.LayoutParams) param.getResult());
                    }
                });
                return;
            } catch (Throwable e) {
                XposedBridge.log(e);
            }
        }
        XposedBridge.log("EdgeSwipe: navigation bar not found, nothing changed");
    }

    private void onLayout(Object navigationBar, WindowManager.LayoutParams params) {
        try {
            Context context = (Context) XposedHelpers.getObjectField(navigationBar, "mContext");
            if ((int) XposedHelpers.callMethod(context, "getDisplayId") != Display.DEFAULT_DISPLAY) return;
            bar = new WeakReference<>(navigationBar);
            connect(context);
            if (hidden && params != null) collapse(params);
        } catch (Throwable e) {
            XposedBridge.log(e);
        }
    }

    /** バーの太さと、アプリが空ける余白を0にする。 */
    private static void collapse(WindowManager.LayoutParams params) {
        Object[] insets = (Object[]) XposedHelpers.getObjectField(params, "providedInsets");
        for (Object provider : insets) {
            if ((int) XposedHelpers.callMethod(provider, "getType") == WindowInsets.Type.navigationBars()) {
                XposedHelpers.callMethod(provider, "setInsetsSize", Insets.NONE);
            }
        }
        // 縦向きでは高さ、横向きで左右に出るときは幅が、バーの太さになる
        if (params.width != WindowManager.LayoutParams.MATCH_PARENT) params.width = 0;
        if (params.height != WindowManager.LayoutParams.MATCH_PARENT) params.height = 0;
    }

    private void connect(Context context) {
        if (connected) return;
        connected = true;
        handler = new Handler(Looper.getMainLooper());
        Context app = context.getApplicationContext() != null ? context.getApplicationContext() : context;
        // 署名で守られた権限を持つ、EdgeSwipe本体からの連絡だけを受け取る
        app.registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent intent) {
                try {
                    onState(intent);
                    c.sendBroadcast(new Intent(NavBarLink.READY).setPackage(NavBarLink.APP));
                } catch (Throwable e) {
                    XposedBridge.log(e);
                }
            }
        }, new IntentFilter(NavBarLink.STATE), NavBarLink.PERMISSION, handler, Context.RECEIVER_EXPORTED);
        app.sendBroadcast(new Intent(NavBarLink.HELLO).setPackage(NavBarLink.APP));
    }

    private void onState(Intent intent) throws RemoteException {
        handler.removeCallbacks(restore);
        if (service != null) service.unlinkToDeath(death, 0);
        service = null;
        Bundle extras = intent.getExtras();
        IBinder token = extras == null ? null : extras.getBinder(NavBarLink.TOKEN);
        boolean hide = token != null && extras.getBoolean(NavBarLink.HIDE);
        if (hide) {
            IBinder.DeathRecipient recipient = () -> handler.post(() -> {
                if (service != token) return;
                service = null;
                handler.postDelayed(restore, RESTORE_DELAY_MS);
            });
            try {
                token.linkToDeath(recipient, 0);
                service = token;
                death = recipient;
            } catch (RemoteException e) {
                hide = false; // もう止まっている
            }
        }
        setHidden(hide);
    }

    private void setHidden(boolean value) {
        if (hidden == value) return;
        hidden = value;
        Object navigationBar = bar.get();
        if (navigationBar == null) return;
        try {
            XposedHelpers.callMethod(navigationBar, "repositionNavigationBar",
                    XposedHelpers.getIntField(navigationBar, "mCurrentRotation"));
        } catch (Throwable e) {
            XposedBridge.log(e);
        }
    }
}
