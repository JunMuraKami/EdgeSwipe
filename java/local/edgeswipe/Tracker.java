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

    /** 全画面表示中は1回目を無視し、この時間内(ms)の次のスワイプで動作させる。 */
    static final float GUARD_DP = 16;
    static final long GUARD_WINDOW_MS = 2500;
    /** アイコンを出し始める距離と、指からアイコンの中心までの距離(dp) */
    static final float HINT_FROM_DP = 8;
    static final float HINT_AHEAD_DP = 64;
    /** アイコンの中心から領域の端までに残す余白(dp) */
    static final float HINT_MARGIN_DP = 32;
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
    /** 下端のアイコンの、画面端から中心まで(px) */
    int hintDepth;
    /** 左右の波の大きさ。1が標準で、引くほど大きくなるが途中から伸びにくくなる。 */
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
        hintDepth = 0;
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
            selected = before == SIDE ? SIDE : SHORT;
            vibrate = before == NOTHING;
        }
        clearResult();
        haptic = vibrate;
        if (selected == SHORT) action = zone.shortAction;
        else if (selected == LONG) action = zone.longAction;
        else if (selected == SIDE) action = Zone.Action.PREVIOUS_APP;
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
        boolean far = pulled > config.longDp(zone) * density;
        if (far && longSince < 0) longSince = now;
        int next = NOTHING;
        if (far && now - longSince > config.holdMs(zone)) next = LONG;
        else if (pulled > config.shortDp(zone) * density) next = SHORT;
        select(next);
        pending = far && next != LONG;
        if (pulled > HINT_FROM_DP * density) {
            hintAction = next == LONG ? zone.longAction : zone.shortAction;
            waveScale = damp(pulled / (2 * config.shortDp(zone) * density));
        }
    }

    /** 下端: 払えばホーム、引いて指を止めれば履歴、横になぞれば前のアプリ。 */
    private void updateBottom(float x, float y, float dx, float pulled, long now, float density) {
        if (Math.hypot(x - stillX, y - stillY) > STILL_DP * density) {
            stillX = x;
            stillY = y;
            stillSince = now;
        }
        boolean far = pulled > config.longDp(zone) * density;
        boolean sideways = !far && Math.abs(dx) > SIDE_RATIO * Math.abs(pulled);
        int next = NOTHING;
        // いったん履歴になったら、下へ戻すまで変えない
        if (far && (selected == LONG || now - stillSince > config.holdMs(zone))) next = LONG;
        else if (sideways) next = Math.abs(dx) > config.get(Setting.BOTTOM_SIDE_DP) * density ? SIDE : NOTHING;
        else if (pulled > config.shortDp(zone) * density) next = SHORT;
        select(next);
        pending = far && next != LONG;
        if (Math.max(pulled, sideways ? Math.abs(dx) : 0) > HINT_FROM_DP * density) {
            hintAction = next == LONG ? zone.longAction : sideways ? Zone.Action.PREVIOUS_APP : zone.shortAction;
            hintDepth = (int) Math.min(Math.max(pulled, 0) + HINT_AHEAD_DP * density,
                    (Area.HINT_DEPTH_DP - HINT_MARGIN_DP) * density);
        }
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
