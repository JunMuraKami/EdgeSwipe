package org.edgeswipe;

/** 反応する帯と、その設定項目。 */
enum Zone {
    LEFT(Setting.LEFT_THICKNESS, Setting.LEFT_LENGTH, Setting.LEFT_POSITION,
            Setting.LEFT_SHORT_DP, Setting.LEFT_LONG_DP, Setting.LEFT_HOLD_MS, Gesture.LEFT_SHORT, Gesture.LEFT_LONG),
    RIGHT(Setting.RIGHT_THICKNESS, Setting.RIGHT_LENGTH, Setting.RIGHT_POSITION,
            Setting.RIGHT_SHORT_DP, Setting.RIGHT_LONG_DP, Setting.RIGHT_HOLD_MS, Gesture.RIGHT_SHORT, Gesture.RIGHT_LONG),
    BOTTOM(Setting.BOTTOM_THICKNESS, Setting.BOTTOM_LENGTH, Setting.BOTTOM_POSITION,
            Setting.BOTTOM_SHORT_DP, Setting.BOTTOM_LONG_DP, Setting.BOTTOM_HOLD_MS, Gesture.BOTTOM_SHORT, Gesture.BOTTOM_LONG);

    /** PREVIOUS_APP 以外の値は AccessibilityService.GLOBAL_ACTION_* と同じ。 */
    static final class Action {
        static final int NONE = 0;
        static final int BACK = 1;
        static final int HOME = 2;
        static final int RECENTS = 3;
        static final int NOTIFICATIONS = 4;
        static final int QUICK_SETTINGS = 5;
        static final int LOCK_SCREEN = 8;
        static final int PREVIOUS_APP = 100;

        /** 設定画面に並べる順 */
        static final int[] ALL = {NONE, HOME, BACK, RECENTS, PREVIOUS_APP, NOTIFICATIONS, QUICK_SETTINGS, LOCK_SCREEN};

        private Action() {}
    }

    /** 帯の太さ(px) */
    final Setting thickness;
    /** 帯の長さ(使える範囲に対する%) */
    final Setting length;
    /** 帯の位置(0=上/左、100=下/右) */
    final Setting position;
    /** 短い/長いスワイプとみなす距離(dp) */
    final Setting shortDp;
    final Setting longDp;
    /** 長いスワイプに切り替わるまでの時間(ms) */
    final Setting holdMs;
    final Gesture shortGesture;
    final Gesture longGesture;

    Zone(Setting thickness, Setting length, Setting position,
            Setting shortDp, Setting longDp, Setting holdMs, Gesture shortGesture, Gesture longGesture) {
        this.thickness = thickness;
        this.length = length;
        this.position = position;
        this.shortDp = shortDp;
        this.longDp = longDp;
        this.holdMs = holdMs;
        this.shortGesture = shortGesture;
        this.longGesture = longGesture;
    }
}
