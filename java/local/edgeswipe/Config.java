package local.edgeswipe;

import java.util.function.ToIntFunction;

/** 読み込んだ設定値の一式。作ったあとは変わらない。範囲外の値は範囲内に直す。 */
final class Config {
    /** 短いスワイプと長いスワイプの距離に、最低限つける差(dp) */
    static final int MIN_GAP_DP = 20;
    static final Config INITIAL = new Config(s -> s.initial);

    private final int[] values = new int[Setting.values().length];

    Config(ToIntFunction<Setting> source) {
        for (Setting s : Setting.values()) values[s.ordinal()] = s.clamp(source.applyAsInt(s));
    }

    int get(Setting setting) { return values[setting.ordinal()]; }

    int shortDp(Zone zone) { return get(zone.shortDp); }

    /** 短いスワイプの距離と重ならないようにした値 */
    int longDp(Zone zone) { return Math.max(get(zone.longDp), shortDp(zone) + MIN_GAP_DP); }

    int holdMs(Zone zone) { return get(zone.holdMs); }
}
