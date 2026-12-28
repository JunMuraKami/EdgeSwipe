package local.edgeswipe;

/** 設定画面で変えられる値。初期値はFluidのバックアップ(2026-12-29)から読み取ったもの。 */
enum Setting {
    LEFT_THICKNESS(8, 150, 1, 47),
    LEFT_LENGTH(10, 100, 1, 46),
    LEFT_POSITION(0, 100, 1, 100),
    RIGHT_THICKNESS(8, 150, 1, 21),
    RIGHT_LENGTH(10, 100, 1, 54),
    RIGHT_POSITION(0, 100, 1, 100),
    BOTTOM_THICKNESS(8, 150, 1, 32),
    BOTTOM_LENGTH(10, 100, 1, 100),
    BOTTOM_POSITION(0, 100, 1, 50),
    /** 短いスワイプとみなす距離(dp) */
    SHORT_DP(12, 80, 1, 24),
    /** 長いスワイプとみなす距離(dp) */
    LONG_DP(60, 220, 1, 102),
    /** 長いスワイプの距離に達してから切り替わるまでの時間(ms) */
    HOLD_MS(0, 600, 10, 130);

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
