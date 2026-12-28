package local.edgeswipe;

/**
 * 1本の指の動きから動作を決める。Androidには依存しない。
 * 結果は、呼び出しのたびに下の公開フィールドへ入る。
 */
final class Tracker {
    // MotionEvent.getActionMasked() の値
    static final int DOWN = 0;
    static final int UP = 1;
    static final int MOVE = 2;
    static final int CANCEL = 3;

    /** 短い/長いスワイプとみなす距離(dp) */
    static final float SHORT_DP = 24;
    static final float LONG_DP = 102;
    /** 長いスワイプの距離に達してから切り替わるまでの時間(ms) */
    static final long LONG_HOLD_MS = 130;
    /** 全画面表示中は1回目を無視し、この時間内(ms)の次のスワイプで動作させる。 */
    static final float GUARD_DP = 16;
    static final long GUARD_WINDOW_MS = 2500;
    /** アイコンを出し始める距離と、指からアイコンの中心までの距離(dp) */
    static final float HINT_FROM_DP = 8;
    static final float HINT_AHEAD_DP = 64;
    /** アイコンの中心から領域の端までに残す余白(dp) */
    static final float HINT_MARGIN_DP = 32;

    private static final int NOTHING = 0;
    private static final int SHORT = 1;
    private static final int LONG = 2;

    /** 今すぐ実行する動作。なければ Action.NONE。 */
    int action;
    boolean haptic;
    /** 長いスワイプの待ち時間中。指が止まっていても、あとで判定し直す必要がある。 */
    boolean pending;
    /** 表示する動作。なければ Action.NONE。離したときに実行される動作と必ず一致させる。 */
    int hintAction;
    /** 画面端からアイコンの中心まで(px) */
    int hintDepth;

    private final Zone zone;
    private boolean active;
    private boolean suppressed;
    private float startX;
    private float startY;
    private long longSince = -1;
    private long guardOpened = -1;
    private int selected;

    Tracker(Zone zone) { this.zone = zone; }

    /** 今離せば動作が実行されるか */
    boolean armed() { return selected != NOTHING; }

    boolean longPull() { return selected == LONG; }

    void onTouch(int event, float x, float y, long now, float density, boolean fullscreen) {
        clearResult();
        switch (event) {
            case DOWN -> {
                reset();
                active = true;
                startX = x;
                startY = y;
            }
            case MOVE -> {
                if (active && !suppressed) update(x, y, now, density, fullscreen);
            }
            case UP -> {
                if (active && !suppressed) finish(x, y, now, density, fullscreen);
                reset();
            }
            case CANCEL -> reset();
            default -> { } // 2本目以降の指は無視する
        }
    }

    private void clearResult() {
        action = hintAction = Zone.Action.NONE;
        haptic = pending = false;
        hintDepth = 0;
    }

    private void reset() {
        active = suppressed = false;
        longSince = -1;
        selected = NOTHING;
    }

    private void finish(float x, float y, long now, float density, boolean fullscreen) {
        int before = selected;
        update(x, y, now, density, fullscreen);
        boolean vibrate = haptic;
        if (selected == LONG && before != LONG) {
            // 表示がまだ短い動作なら、離した瞬間に長い動作へ変えない
            selected = SHORT;
            vibrate = before == NOTHING;
        }
        clearResult();
        haptic = vibrate;
        if (selected == SHORT) action = zone.shortAction;
        else if (selected == LONG) action = zone.longAction;
    }

    private void update(float x, float y, long now, float density, boolean fullscreen) {
        float dx = x - startX;
        float dy = y - startY;
        if (fullscreen && Math.max(Math.abs(dx), Math.abs(dy)) > GUARD_DP * density
                && (guardOpened < 0 || now - guardOpened > GUARD_WINDOW_MS)) {
            guardOpened = now;
            suppressed = true;
            selected = NOTHING;
            haptic = true;
            return;
        }

        // 画面の内側へ引いた距離
        float pulled = switch (zone) {
            case LEFT -> dx;
            case RIGHT -> -dx;
            case BOTTOM -> -dy;
        };
        boolean far = pulled > LONG_DP * density;
        if (far && longSince < 0) longSince = now;
        int next = NOTHING;
        if (far && now - longSince > LONG_HOLD_MS) next = LONG;
        else if (pulled > SHORT_DP * density) next = SHORT;

        haptic = next != selected && next != NOTHING;
        pending = far && next != LONG;
        selected = next;
        if (pulled > HINT_FROM_DP * density) {
            hintAction = next == LONG ? zone.longAction : zone.shortAction;
            hintDepth = (int) Math.min(pulled + HINT_AHEAD_DP * density, (Area.HINT_DEPTH_DP - HINT_MARGIN_DP) * density);
        }
    }
}
