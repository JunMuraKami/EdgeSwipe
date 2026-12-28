package local.edgeswipe;

/**
 * 反応する帯の設定。Fluidのバックアップ(2026-12-29)から読み取った値。
 * 変更したらビルドし直す。
 */
enum Zone {
    //     太さpx 長さ% 位置%  短いスワイプ   長く引いて少し止める
    LEFT  (47,    46,   100,   Action.BACK,   Action.QUICK_SETTINGS),
    RIGHT (21,    54,   100,   Action.BACK,   Action.NOTIFICATIONS),
    BOTTOM(32,    100,  50,    Action.HOME,   Action.RECENTS);

    /** 値は AccessibilityService.GLOBAL_ACTION_* と同じ。 */
    static final class Action {
        static final int NONE = 0;
        static final int BACK = 1;
        static final int HOME = 2;
        static final int RECENTS = 3;
        static final int NOTIFICATIONS = 4;
        static final int QUICK_SETTINGS = 5;

        private Action() {}
    }

    final int thickness;
    /** 帯の長さ(使える範囲に対する%) */
    final int length;
    /** 帯の位置(0=上/左、100=下/右) */
    final int position;
    final int shortAction;
    final int longAction;

    Zone(int thickness, int length, int position, int shortAction, int longAction) {
        this.thickness = thickness;
        this.length = length;
        this.position = position;
        this.shortAction = shortAction;
        this.longAction = longAction;
    }
}
