package local.edgeswipe;

/** 設定画面で変えられる値。帯の初期値はFluidのバックアップ(2026-12-29)から読み取ったもの。 */
enum Setting {
    LEFT_THICKNESS(8, 150, 1, 47),
    LEFT_LENGTH(10, 100, 1, 46),
    LEFT_POSITION(0, 100, 1, 100),
    LEFT_SHORT_DP(12, 80, 1, 24, "SHORT_DP"),
    LEFT_LONG_DP(60, 220, 1, 102, "LONG_DP"),
    LEFT_HOLD_MS(0, 600, 10, 130, "HOLD_MS"),

    RIGHT_THICKNESS(8, 150, 1, 21),
    RIGHT_LENGTH(10, 100, 1, 54),
    RIGHT_POSITION(0, 100, 1, 100),
    RIGHT_SHORT_DP(12, 80, 1, 24, "SHORT_DP"),
    RIGHT_LONG_DP(60, 220, 1, 102, "LONG_DP"),
    RIGHT_HOLD_MS(0, 600, 10, 130, "HOLD_MS"),

    BOTTOM_THICKNESS(8, 150, 1, 32),
    BOTTOM_LENGTH(10, 100, 1, 100),
    BOTTOM_POSITION(0, 100, 1, 50),
    BOTTOM_SHORT_DP(12, 80, 1, 24, "SHORT_DP"),
    /** 履歴を出せる高さ(dp) */
    BOTTOM_LONG_DP(60, 220, 1, 102, "LONG_DP"),
    /** 履歴に切り替わるまで指を止める時間(ms) */
    BOTTOM_HOLD_MS(50, 600, 10, 120),
    /** アプリを切り替える横の距離(dp) */
    BOTTOM_SIDE_DP(24, 160, 1, 48);

    final int min;
    final int max;
    final int step;
    final int initial;
    /** 0.5.0で3つの帯に共通だった項目の名前。新しい値がなければ、こちらを引き継ぐ。 */
    final String oldName;

    Setting(int min, int max, int step, int initial) { this(min, max, step, initial, null); }

    Setting(int min, int max, int step, int initial, String oldName) {
        this.min = min;
        this.max = max;
        this.step = step;
        this.initial = initial;
        this.oldName = oldName;
    }

    int clamp(int value) { return Math.max(min, Math.min(max, value)); }
}
