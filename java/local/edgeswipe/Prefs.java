package local.edgeswipe;

import android.content.Context;
import android.content.SharedPreferences;

/** 設定の保存場所。初期値のままの項目は保存しない。 */
final class Prefs {
    private Prefs() {}

    static SharedPreferences open(Context context) {
        return context.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    static Config load(SharedPreferences prefs) {
        return new Config(s -> value(prefs, s));
    }

    static int value(SharedPreferences prefs, Setting s) {
        int fallback = s.oldName == null ? s.initial : prefs.getInt(s.oldName, s.initial);
        return s.clamp(prefs.getInt(s.name(), fallback));
    }
}
