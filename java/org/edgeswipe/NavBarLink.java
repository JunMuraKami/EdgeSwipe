package org.edgeswipe;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;

/** アプリ側から、システムUIの中の NavBarHook へ、バーを隠すかどうかを伝える。 */
final class NavBarLink {
    static final String APP = "org.edgeswipe";
    static final String SYSTEM_UI = "com.android.systemui";
    static final String PERMISSION = "org.edgeswipe.permission.NAV_BAR";
    /** アプリからシステムUIへ */
    static final String STATE = "org.edgeswipe.STATE";
    /** システムUIからアプリへ。バーを作ったときと、STATE を受け取ったとき。 */
    static final String HELLO = "org.edgeswipe.HELLO";
    static final String READY = "org.edgeswipe.READY";
    static final String HIDE = "hide";
    static final String TOKEN = "token";

    private final Context context;
    private final Runnable changed;
    /** このプロセスが止まったことを、システムUIに気づかせるための目印 */
    private final Binder token = new Binder();
    private boolean hide;
    private boolean ready;

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent intent) {
            if (HELLO.equals(intent.getAction())) {
                send(hide);
            } else if (!ready) {
                ready = true;
                changed.run();
            }
        }
    };

    NavBarLink(Context context, Handler handler, Runnable changed) {
        this.context = context;
        this.changed = changed;
        IntentFilter filter = new IntentFilter(HELLO);
        filter.addAction(READY);
        // システムUIだけが持つ権限で、送り主を確かめる
        context.registerReceiver(receiver, filter, "android.permission.STATUS_BAR_SERVICE", handler,
                Context.RECEIVER_EXPORTED);
    }

    /** モジュールとして動いているか */
    boolean ready() { return ready; }

    void setHide(boolean hide) {
        this.hide = hide;
        send(hide);
    }

    /** バーを元に戻す。 */
    void close() {
        context.unregisterReceiver(receiver);
        send(false);
    }

    private void send(boolean value) {
        Bundle extras = new Bundle();
        extras.putBoolean(HIDE, value);
        extras.putBinder(TOKEN, token);
        context.sendBroadcast(new Intent(STATE).setPackage(SYSTEM_UI).putExtras(extras));
    }
}
