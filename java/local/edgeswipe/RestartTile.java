package local.edgeswipe;

import android.Manifest;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import java.util.ArrayList;
import java.util.List;

/**
 * 止まったEdgeSwipeを起こすクイック設定ボタン。
 * WRITE_SECURE_SETTINGS があれば1タップで起動し、なければユーザー補助の設定画面を開く。
 */
public final class RestartTile extends TileService {
    private static final String LIST = Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES;
    private static final long REBIND_DELAY_MS = 500;
    private static final long REFRESH_DELAY_MS = 1500;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override public void onStartListening() { refresh(); }

    @Override public void onClick() {
        SwipeService running = SwipeService.running();
        if (running != null) {
            running.restart();
        } else if (checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED) {
            enable();
        } else {
            openSettings();
        }
        handler.postDelayed(this::refresh, REFRESH_DELAY_MS);
    }

    private void refresh() {
        Tile tile = getQsTile();
        if (tile == null) return;
        boolean on = SwipeService.running() != null;
        tile.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setSubtitle(getString(on ? R.string.tile_on : R.string.tile_off));
        tile.updateTile();
    }

    /** ユーザー補助の一覧のうち、EdgeSwipeの項目だけを変える。 */
    private void enable() {
        ContentResolver resolver = getContentResolver();
        if (withoutSelf().size() != entries().size()) {
            // 一覧ではオンなのに動いていない。いったん外して、つなぎ直させる。
            Settings.Secure.putString(resolver, LIST, String.join(":", withoutSelf()));
            handler.postDelayed(this::add, REBIND_DELAY_MS);
        } else {
            add();
        }
    }

    private void add() {
        // 待っている間の変更を消さないよう、書く直前に読み直す
        List<String> list = withoutSelf();
        list.add(self().flattenToString());
        Settings.Secure.putString(getContentResolver(), LIST, String.join(":", list));
        Settings.Secure.putInt(getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, 1);
    }

    private ComponentName self() { return new ComponentName(this, SwipeService.class); }

    private List<String> entries() {
        List<String> list = new ArrayList<>();
        String value = Settings.Secure.getString(getContentResolver(), LIST);
        if (value == null) return list;
        for (String entry : value.split(":")) if (!entry.isEmpty()) list.add(entry);
        return list;
    }

    private List<String> withoutSelf() {
        List<String> list = entries();
        list.removeIf(entry -> self().equals(ComponentName.unflattenFromString(entry)));
        return list;
    }

    @SuppressWarnings("deprecation")
    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    private void openSettings() {
        Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE));
        } else {
            startActivityAndCollapse(intent);
        }
    }
}
