package org.edgeswipe;

/** 設定画面で変えられる値。帯の初期値はFluidのバックアップ(2026-12-29)から読み取ったもの。 */
enum Setting {
    LEFT_THICKNESS(8, 150, 1, 47),
    LEFT_LENGTH(10, 100, 1, 46),
    LEFT_POSITION(0, 100, 1, 100),
    LEFT_SHORT_DP(12, 80, 1, 24),
    LEFT_LONG_DP(60, 220, 1, 102),
    LEFT_HOLD_MS(0, 600, 10, 130),

    RIGHT_THICKNESS(8, 150, 1, 21),
    RIGHT_LENGTH(10, 100, 1, 54),
    RIGHT_POSITION(0, 100, 1, 100),
    RIGHT_SHORT_DP(12, 80, 1, 24),
    RIGHT_LONG_DP(60, 220, 1, 102),
    RIGHT_HOLD_MS(0, 600, 10, 130),

    BOTTOM_THICKNESS(8, 150, 1, 32),
    BOTTOM_LENGTH(10, 100, 1, 100),
    BOTTOM_POSITION(0, 100, 1, 50),
    BOTTOM_SHORT_DP(12, 80, 1, 24),
    /** 指を止める動作に切り替わる高さ(dp) */
    BOTTOM_LONG_DP(60, 220, 1, 102),
    /** 切り替わるまで指を止める時間(ms) */
    BOTTOM_HOLD_MS(50, 600, 10, 120),
    /** 左右になぞる動作の距離(dp) */
    BOTTOM_SIDE_DP(24, 160, 1, 48);

    final int min;
    final int max;
    final int step;
    final int initial;

    Setting(int min, int max, int step, int initial) {
        this.min = min;
        this.max = max;
        this.step = step;
        this.initial = initial;
    }

    int clamp(int value) { return Math.max(min, Math.min(max, value)); }
}
