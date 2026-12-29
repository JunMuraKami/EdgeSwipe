package org.edgeswipe;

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

    /** 全画面表示中は1回目を無視し、この時間内(ms)の次のスワイプで動作させる。 */
    static final float GUARD_DP = 16;
    static final long GUARD_WINDOW_MS = 2500;
    /** 波を出し始める距離(dp) */
    static final float HINT_FROM_DP = 8;
    /** 下端で、指が止まっているとみなす動きの幅(dp) */
    static final float STILL_DP = 8;
    /** 下端で、縦の何倍以上横に動いたらアプリの切り替えとみなすか */
    static final float SIDE_RATIO = 1.5f;

    private static final int NOTHING = 0;
    private static final int SHORT = 1;
    private static final int LONG = 2;
    private static final int SIDE = 3;

    /** 今すぐ実行する動作。なければ Action.NONE。 */
    int action;
    boolean haptic;
    /** 長いスワイプの待ち時間中。指が止まっていても、あとで判定し直す必要がある。 */
    boolean pending;
    /** 表示する動作。なければ Action.NONE。離したときに実行される動作と必ず一致させる。 */
    int hintAction;
    /** 波の大きさ。1が標準で、引くほど大きくなるが途中から伸びにくくなる。 */
    float waveScale;

    private final Zone zone;
    private Config config;
    private boolean active;
    private boolean suppressed;
    private float startX;
    private float startY;
    private long longSince = -1;
    private long guardOpened = -1;
    private int selected;
    private float stillX;
    private float stillY;
    private long stillSince;

    Tracker(Zone zone, Config config) {
        this.zone = zone;
        this.config = config;
    }

    void configure(Config config) { this.config = config; }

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
                stillX = x;
                stillY = y;
                stillSince = now;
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
        waveScale = 0;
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
            // 表示がまだ別の動作なら、離した瞬間に長い動作へ変えない
            selected = before == SIDE ? SIDE : config.shortAction(zone) != Zone.Action.NONE ? SHORT : NOTHING;
            vibrate = before == NOTHING && selected != NOTHING;
        }
        clearResult();
        haptic = vibrate;
        action = selectedAction();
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

        if (zone == Zone.BOTTOM) updateBottom(x, y, dx, -dy, now, density);
        else updateSide(zone == Zone.LEFT ? dx : -dx, now, density);
    }

    /** 左右: 引いた距離と、長い距離に達してからの時間で決める。 */
    private void updateSide(float pulled, long now, float density) {
        boolean far = config.longAction(zone) != Zone.Action.NONE && pulled > config.longDp(zone) * density;
        if (far && longSince < 0) longSince = now;
        int next = NOTHING;
        if (far && now - longSince > config.holdMs(zone)) next = LONG;
        else if (shortReached(pulled, density)) next = SHORT;
        select(next);
        pending = far && next != LONG;
        if (pulled > HINT_FROM_DP * density) {
            hintAction = armed() ? selectedAction() : waitingAction();
            waveScale = damp(pulled / (2 * config.shortDp(zone) * density));
        }
    }

    /** 下端: 払う、引いて指を止める、横になぞる、の3つを見分ける。 */
    private void updateBottom(float x, float y, float dx, float pulled, long now, float density) {
        if (Math.hypot(x - stillX, y - stillY) > STILL_DP * density) {
            stillX = x;
            stillY = y;
            stillSince = now;
        }
        boolean high = pulled > config.longDp(zone) * density;
        boolean far = high && config.longAction(zone) != Zone.Action.NONE;
        boolean sideways = !high && config.sideAction(zone) != Zone.Action.NONE
                && Math.abs(dx) > SIDE_RATIO * Math.abs(pulled);
        int next = NOTHING;
        // いったん長い動作になったら、下へ戻すまで変えない
        if (far && (selected == LONG || now - stillSince > config.holdMs(zone))) next = LONG;
        else if (sideways) next = Math.abs(dx) > config.get(Setting.BOTTOM_SIDE_DP) * density ? SIDE : NOTHING;
        else if (shortReached(pulled, density)) next = SHORT;
        select(next);
        pending = far && next != LONG;
        float moved = Math.max(pulled, sideways ? Math.abs(dx) : 0);
        if (moved > HINT_FROM_DP * density) {
            hintAction = armed() ? selectedAction() : sideways ? config.sideAction(zone) : waitingAction();
            float full = sideways ? config.get(Setting.BOTTOM_SIDE_DP) : config.shortDp(zone);
            waveScale = damp(moved / (2 * full * density));
        }
    }

    private boolean shortReached(float pulled, float density) {
        return config.shortAction(zone) != Zone.Action.NONE && pulled > config.shortDp(zone) * density;
    }

    private int selectedAction() {
        return switch (selected) {
            case SHORT -> config.shortAction(zone);
            case LONG -> config.longAction(zone);
            case SIDE -> config.sideAction(zone);
            default -> Zone.Action.NONE;
        };
    }

    /** まだ何も決まっていない間に、このまま引くと起きる動作 */
    private int waitingAction() {
        int action = config.shortAction(zone);
        return action != Zone.Action.NONE ? action : config.longAction(zone);
    }

    private void select(int next) {
        haptic = next != selected && next != NOTHING;
        selected = next;
    }

    /** 0.8までは引いた分だけ、その先は伸びにくくする。最大でも約1.13。 */
    private static float damp(float value) {
        if (value < 0.8f) return Math.max(0, value);
        float t = Math.min((value - 0.8f) / 2, 1);
        return 0.8f + t * (1 - t + t * t / 3);
    }
}
