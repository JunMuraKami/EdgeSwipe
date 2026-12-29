package org.edgeswipe;

import org.edgeswipe.Zone.Action;

/** 動作を選べるジェスチャーと、その初期値。 */
enum Gesture {
    LEFT_SHORT(Action.BACK),
    LEFT_LONG(Action.QUICK_SETTINGS),
    RIGHT_SHORT(Action.BACK),
    RIGHT_LONG(Action.NOTIFICATIONS),
    BOTTOM_SHORT(Action.HOME),
    /** 引き上げて指を止める */
    BOTTOM_LONG(Action.RECENTS),
    /** 左右になぞる */
    BOTTOM_SIDE(Action.PREVIOUS_APP);

    final int initial;

    Gesture(int initial) { this.initial = initial; }

    /** 知らない値なら初期値に直す。 */
    int checked(int action) {
        for (int known : Action.ALL) if (known == action) return action;
        return initial;
    }
}
