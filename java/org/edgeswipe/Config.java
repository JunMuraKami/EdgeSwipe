package org.edgeswipe;

import java.util.function.ToIntFunction;

/** 読み込んだ設定値の一式。作ったあとは変わらない。範囲外の値は範囲内に直す。 */
final class Config {
    /** 短いスワイプと長いスワイプの距離に、最低限つける差(dp) */
    static final int MIN_GAP_DP = 20;
    static final Config INITIAL = new Config(s -> s.initial, g -> g.initial);

    private final int[] values = new int[Setting.values().length];
    private final int[] actions = new int[Gesture.values().length];

    Config(ToIntFunction<Setting> source, ToIntFunction<Gesture> actionSource) {
        for (Setting s : Setting.values()) values[s.ordinal()] = s.clamp(source.applyAsInt(s));
        for (Gesture g : Gesture.values()) actions[g.ordinal()] = g.checked(actionSource.applyAsInt(g));
    }

    int get(Setting setting) { return values[setting.ordinal()]; }

    int action(Gesture gesture) { return actions[gesture.ordinal()]; }

    int shortAction(Zone zone) { return action(zone.shortGesture); }

    int longAction(Zone zone) { return action(zone.longGesture); }

    /** 左右の端では、いつも「なし」 */
    int sideAction(Zone zone) { return zone == Zone.BOTTOM ? action(Gesture.BOTTOM_SIDE) : Zone.Action.NONE; }

    /** 動作が1つもない帯は置かず、下のアプリにそのまま触れるようにする。 */
    boolean used(Zone zone) {
        return shortAction(zone) != Zone.Action.NONE || longAction(zone) != Zone.Action.NONE
                || sideAction(zone) != Zone.Action.NONE;
    }

    int shortDp(Zone zone) { return get(zone.shortDp); }

    /** 短いスワイプの距離と重ならないようにした値 */
    int longDp(Zone zone) { return Math.max(get(zone.longDp), shortDp(zone) + MIN_GAP_DP); }

    int holdMs(Zone zone) { return get(zone.holdMs); }
}
