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
        return new Config(s -> prefs.getInt(s.name(), s.initial));
    }
}
