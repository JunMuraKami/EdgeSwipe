package org.edgeswipe;

import static org.edgeswipe.Zone.Action.*;

/** 判定と配置のテスト。build.py から実行する。 */
public final class BehaviorTest {
    private static final float D = 3; // 24dp=72px、102dp=306px、16dp=48px
    private static final Config INIT = Config.INITIAL;
    private static int checks;

    public static void main(String[] args) {
        actionsMatchBackup();
        thresholds();
        cancelAndStrayEvents();
        fullscreenNeedsSecondSwipe();
        hintAlwaysMatchesResult();
        stillFingerSwitchesAfterRecheck();
        touchAreas();
        hintAreaStaysOnScreen();
        settingsTakeEffect();
        zonesAreIndependent();
        bottomNeedsPause();
        bottomSideways();
        appHistory();
        gesturesCanBeChanged();
        everyCombinationMatchesHint();
        anySettingStaysSafe();
        System.out.println("tests OK: " + checks + " checks");
    }

    private static void equal(Object actual, Object expected, String what) {
        checks++;
        if (!expected.equals(actual)) throw new AssertionError(what + ": " + actual + " != " + expected);
    }

    private static void touch(Tracker t, Zone zone, int event, float pulled, long now, boolean fullscreen) {
        float x = zone == Zone.LEFT ? pulled : zone == Zone.RIGHT ? 1200 - pulled : 600;
        float y = zone == Zone.BOTTOM ? 2670 - pulled : 2000;
        t.onTouch(event, x, y, now, D, fullscreen);
    }

    /** {距離px, 時刻ms} の順に指を内側へ動かして離し、実行された動作を返す。 */
    private static int swipe(Tracker t, Zone zone, long base, boolean fullscreen, long[]... path) {
        touch(t, zone, Tracker.DOWN, 0, base, fullscreen);
        for (long[] p : path) touch(t, zone, Tracker.MOVE, p[0], base + p[1], fullscreen);
        long[] last = path[path.length - 1];
        touch(t, zone, Tracker.UP, last[0], base + last[1], fullscreen);
        return t.action;
    }

    private static long[] at(long pulled, long ms) { return new long[] {pulled, ms}; }

    private static void actionsMatchBackup() {
        int[][] expected = {{BACK, QUICK_SETTINGS}, {BACK, NOTIFICATIONS}, {HOME, RECENTS}};
        for (Zone zone : Zone.values()) {
            Tracker t = new Tracker(zone, INIT);
            equal(swipe(t, zone, 0, false, at(30, 10), at(100, 30)), expected[zone.ordinal()][0], zone + " short");
            equal(swipe(t, zone, 1000, false, at(320, 60), at(325, 250)), expected[zone.ordinal()][1], zone + " long");
        }
    }

    private static void thresholds() {
        Tracker t = new Tracker(Zone.LEFT, INIT);
        equal(swipe(t, Zone.LEFT, 0, false, at(72, 10)), NONE, "24dpちょうど");
        equal(swipe(t, Zone.LEFT, 0, false, at(73, 10)), BACK, "24dp超え");
        equal(swipe(t, Zone.LEFT, 0, false, at(400, 10), at(500, 140)), BACK, "130msちょうど");
        equal(swipe(t, Zone.LEFT, 0, false, at(400, 10), at(500, 141)), QUICK_SETTINGS, "130ms超え");
        equal(swipe(t, Zone.LEFT, 0, false, at(-300, 10)), NONE, "逆向き");
        equal(swipe(t, Zone.LEFT, 0, false, at(200, 10), at(20, 50)), NONE, "戻して取り消し");
    }

    private static void cancelAndStrayEvents() {
        Tracker t = new Tracker(Zone.LEFT, INIT);
        touch(t, Zone.LEFT, Tracker.UP, 900, 0, false);
        equal(t.action, NONE, "DOWNなしのUP");
        touch(t, Zone.LEFT, Tracker.DOWN, 0, 0, false);
        touch(t, Zone.LEFT, Tracker.MOVE, 200, 10, false);
        touch(t, Zone.LEFT, 5, 200, 15, false);
        equal(t.action, NONE, "2本目の指");
        touch(t, Zone.LEFT, Tracker.CANCEL, 200, 20, false);
        touch(t, Zone.LEFT, Tracker.UP, 200, 30, false);
        equal(t.action, NONE, "CANCEL後");
    }

    private static void fullscreenNeedsSecondSwipe() {
        Tracker t = new Tracker(Zone.BOTTOM, INIT);
        equal(swipe(t, Zone.BOTTOM, 10_000, true, at(200, 10), at(400, 300)), NONE, "全画面1回目");
        equal(swipe(t, Zone.BOTTOM, 11_000, true, at(200, 10)), HOME, "全画面2回目");
        equal(swipe(t, Zone.BOTTOM, 20_000, true, at(200, 10)), NONE, "時間切れ後");
        equal(swipe(t, Zone.BOTTOM, 40_000, false, at(200, 10)), HOME, "通常画面");
    }

    private static void hintAlwaysMatchesResult() {
        for (Zone zone : Zone.values()) {
            for (int far = 0; far < 700; far += 7) {
                for (long hold : new long[] {0, 100, 130, 131, 400}) {
                    Tracker t = new Tracker(zone, INIT);
                    touch(t, zone, Tracker.DOWN, 0, 0, false);
                    touch(t, zone, Tracker.MOVE, far, 10, false);
                    touch(t, zone, Tracker.MOVE, far, 10 + hold, false);
                    int shown = t.armed() ? t.hintAction : NONE;
                    touch(t, zone, Tracker.UP, far, 9999, false);
                    equal(t.action, shown, zone + " " + far + "px " + hold + "ms");
                    equal(t.hintAction, NONE, "離したら消す");
                }
            }
        }
    }

    private static void stillFingerSwitchesAfterRecheck() {
        Tracker t = new Tracker(Zone.BOTTOM, INIT);
        touch(t, Zone.BOTTOM, Tracker.DOWN, 0, 0, false);
        touch(t, Zone.BOTTOM, Tracker.MOVE, 360, 10, false);
        equal(t.pending && t.hintAction == HOME, true, "待ち時間中はホーム");
        touch(t, Zone.BOTTOM, Tracker.MOVE, 360, 10 + INIT.holdMs(Zone.BOTTOM) + 5, false);
        equal(!t.pending && t.haptic && t.hintAction == RECENTS, true, "止めたままで履歴へ");
    }

    private static void touchAreas() {
        // Xiaomi 15で実測したFluidの帯(1200x2670、密度3.25)
        equal(Area.touch(Zone.LEFT, INIT, 1200, 2670, 0, 3.25f), new Area(0, 1430, 47, 1084), "左");
        equal(Area.touch(Zone.RIGHT, INIT, 1200, 2670, 0, 3.25f), new Area(1179, 1241, 21, 1273), "右");
        equal(Area.touch(Zone.BOTTOM, INIT, 1200, 2670, 0, 3.25f), new Area(78, 2638, 1044, 32), "下");
        for (Zone zone : new Zone[] {Zone.LEFT, Zone.RIGHT}) {
            Area a = Area.touch(zone, INIT, 1200, 2670, 900, 3.25f);
            equal(a.y() + a.h() <= 2670 - 900, true, "キーボードの上");
        }
        Area wide = Area.touch(Zone.BOTTOM, INIT, 2670, 1200, 0, D);
        equal(wide.x(), 2670 - wide.x() - wide.w(), "横向きで中央");
        for (Zone zone : Zone.values()) {
            Area a = Area.touch(zone, INIT, 100, 100, 5000, D);
            equal(a.w() >= 0 && a.h() >= 0, true, "負にならない");
        }
    }

    private static void hintAreaStaysOnScreen() {
        for (int[] s : new int[][] {{1200, 2670}, {2670, 1200}}) {
            for (Zone zone : Zone.values()) {
                for (float[] p : new float[][] {{0, 0}, {s[0], s[1]}, {600, 1100}}) {
                    Area a = Area.hint(zone, p[0], p[1], s[0], s[1], 3.25f);
                    equal(a.x() >= 0 && a.y() >= 0 && a.x() + a.w() <= s[0] && a.y() + a.h() <= s[1] && a.w() > 0 && a.h() > 0,
                            true, "画面内 " + a);
                }
            }
        }
    }

    private static Config with(Object... pairs) {
        return new Config(s -> pick(s, s.initial, pairs), g -> pick(g, g.initial, pairs));
    }

    private static int pick(Object key, int initial, Object... pairs) {
        for (int i = 0; i < pairs.length; i += 2) if (pairs[i] == key) return (Integer) pairs[i + 1];
        return initial;
    }

    private static void settingsTakeEffect() {
        Tracker t = new Tracker(Zone.LEFT, INIT);
        t.configure(with(Setting.LEFT_SHORT_DP, 40, Setting.LEFT_LONG_DP, 150, Setting.LEFT_HOLD_MS, 300));
        equal(swipe(t, Zone.LEFT, 0, false, at(120, 10)), NONE, "短い距離を伸ばす");
        equal(swipe(t, Zone.LEFT, 0, false, at(121, 10)), BACK, "短い距離ちょうど上");
        equal(swipe(t, Zone.LEFT, 0, false, at(450, 10), at(450, 999)), BACK, "長い距離を伸ばす");
        equal(swipe(t, Zone.LEFT, 0, false, at(451, 10), at(451, 310)), BACK, "待ち時間内");
        equal(swipe(t, Zone.LEFT, 0, false, at(451, 10), at(451, 311)), QUICK_SETTINGS, "待ち時間後");
        Area a = Area.touch(Zone.LEFT, with(Setting.LEFT_THICKNESS, 60, Setting.LEFT_LENGTH, 50, Setting.LEFT_POSITION, 0), 1200, 2670, 0, D);
        equal(a, new Area(0, 144, 60, 1191), "帯の変更");
        equal(with(Setting.LEFT_SHORT_DP, 80, Setting.LEFT_LONG_DP, 60).longDp(Zone.LEFT), 100, "短い距離と長い距離の差");
        equal(with(Setting.LEFT_THICKNESS, 99999).get(Setting.LEFT_THICKNESS), 150, "上限");
        equal(with(Setting.LEFT_THICKNESS, -5).get(Setting.LEFT_THICKNESS), 8, "下限");
    }

    /** どの値を選んでも、帯が画面内に収まり、アイコンが描画領域からはみ出さない。 */
    private static void anySettingStaysSafe() {
        java.util.Random random = new java.util.Random(1);
        for (int i = 0; i < 20_000; i++) {
            Config c = new Config(s -> s.min + random.nextInt(s.max - s.min + 1),
                    g -> ALL[random.nextInt(ALL.length)]);
            boolean wide = random.nextBoolean();
            int w = wide ? 2670 : 1200, h = wide ? 1200 : 2670;
            for (Zone zone : Zone.values()) {
                Area a = Area.touch(zone, c, w, h, 0, 3.25f);
                equal(a.x() >= 0 && a.y() >= 0 && a.x() + a.w() <= w && a.y() + a.h() <= h && a.w() > 0 && a.h() > 0, true, "帯 " + a);
                Tracker t = new Tracker(zone, c);
                touch(t, zone, Tracker.DOWN, 0, 0, false);
                touch(t, zone, Tracker.MOVE, 20 + random.nextInt(1100), 10, false);
                equal(t.waveScale >= 0 && t.waveScale < 1.17f, true, "波の大きさ");
            }
        }
    }

    private static void zonesAreIndependent() {
        Config c = with(Setting.LEFT_SHORT_DP, 60, Setting.BOTTOM_SHORT_DP, 40);
        int[] expected = {60, 24, 40};
        for (Zone zone : Zone.values()) {
            Tracker t = new Tracker(zone, c);
            int limit = expected[zone.ordinal()] * 3;
            equal(swipe(t, zone, 0, false, at(limit, 10)), NONE, zone + " 独立した感度の手前");
            equal(swipe(t, zone, 0, false, at(limit + 1, 10)), INIT.shortAction(zone), zone + " 独立した感度の先");
        }
    }

    private static void bottomNeedsPause() {
        Tracker t = new Tracker(Zone.BOTTOM, INIT);
        // ゆっくりでも動き続けて離せばホーム
        long[][] moving = new long[30][];
        for (int i = 0; i < moving.length; i++) moving[i] = at(30 + i * 30, 10 + i * 50);
        equal(swipe(t, Zone.BOTTOM, 0, false, moving), HOME, "動き続ければホーム");
        // 低い位置で止めても履歴にはならない
        equal(swipe(t, Zone.BOTTOM, 0, false, at(200, 10), at(200, 900)), HOME, "低い位置で停止");
        // 止めたあとに指が動いても、離すまで履歴のまま
        equal(swipe(t, Zone.BOTTOM, 0, false, at(400, 10), at(405, 200), at(600, 220)), RECENTS, "履歴を保つ");
        equal(swipe(t, Zone.BOTTOM, 0, false, at(400, 10), at(405, 200), at(20, 400)), NONE, "下へ戻して取り消し");
    }

    private static int slide(Tracker t, float dx, float up) {
        t.onTouch(Tracker.DOWN, 600, 2660, 0, D, false);
        t.onTouch(Tracker.MOVE, 600 + dx, 2660 - up, 30, D, false);
        int shown = t.armed() ? t.hintAction : NONE;
        t.onTouch(Tracker.UP, 600 + dx, 2660 - up, 40, D, false);
        equal(t.action, shown, "横の表示と結果 " + dx + "," + up);
        return t.action;
    }

    private static void bottomSideways() {
        Tracker t = new Tracker(Zone.BOTTOM, INIT);
        equal(slide(t, 145, 0), PREVIOUS_APP, "右へ48dp超え");
        equal(slide(t, -145, 30), PREVIOUS_APP, "左へ、少し上げて");
        equal(slide(t, 144, 0), NONE, "48dpちょうど");
        equal(slide(t, 100, 200), HOME, "斜め上はホーム");
        equal(slide(t, 145, 90), PREVIOUS_APP, "横が縦の1.5倍超え");
        equal(slide(t, 900, 400), HOME, "高く上げたら切り替えない");
        for (int dx = -600; dx <= 600; dx += 25) for (int up = -10; up < 700; up += 25) slide(t, dx, up);
        Tracker left = new Tracker(Zone.LEFT, INIT);
        left.onTouch(Tracker.DOWN, 5, 2000, 0, D, false);
        left.onTouch(Tracker.MOVE, 5, 1500, 10, D, false);
        left.onTouch(Tracker.UP, 5, 1500, 20, D, false);
        equal(left.action, NONE, "左端では縦に動かしても何もしない");
    }

    private static void appHistory() {
        AppHistory h = new AppHistory();
        equal(h.candidates().isEmpty(), true, "履歴なし");
        h.onApp("a");
        equal(h.candidates().isEmpty(), true, "1つだけなら切り替え先なし");
        h.onApp("b");
        h.onApp("b");
        equal(h.candidates(), java.util.List.of("a"), "直前のアプリ");
        h.onApp("a");
        equal(h.candidates(), java.util.List.of("b"), "行き来できる");
        h.onHome();
        equal(h.candidates(), java.util.List.of("a", "b"), "ホームからは最後のアプリ");
        h.forget("a");
        equal(h.candidates(), java.util.List.of("b"), "開けないアプリを外す");
        for (int i = 0; i < 50; i++) h.onApp("x" + i);
        equal(h.candidates().size(), 7, "件数の上限");
    }

    private static void gesturesCanBeChanged() {
        Config c = with(Gesture.LEFT_SHORT, LOCK_SCREEN, Gesture.LEFT_LONG, NONE,
                Gesture.RIGHT_SHORT, NONE, Gesture.RIGHT_LONG, HOME,
                Gesture.BOTTOM_SHORT, NONE, Gesture.BOTTOM_LONG, NONE, Gesture.BOTTOM_SIDE, BACK);
        Tracker left = new Tracker(Zone.LEFT, c);
        equal(swipe(left, Zone.LEFT, 0, false, at(100, 10)), LOCK_SCREEN, "左の短い動作");
        equal(swipe(left, Zone.LEFT, 0, false, at(400, 10), at(400, 900)), LOCK_SCREEN, "長い動作がなければ短い動作のまま");
        Tracker right = new Tracker(Zone.RIGHT, c);
        equal(swipe(right, Zone.RIGHT, 0, false, at(100, 10)), NONE, "右の短い動作はなし");
        equal(right.haptic, false, "なしなら振動しない");
        equal(swipe(right, Zone.RIGHT, 0, false, at(400, 10), at(400, 900)), HOME, "右の長い動作");
        Tracker bottom = new Tracker(Zone.BOTTOM, c);
        equal(swipe(bottom, Zone.BOTTOM, 0, false, at(400, 10), at(400, 900)), NONE, "下はなし");
        equal(slide(bottom, 200, 0), BACK, "左右になぞる動作");
        equal(with(Gesture.LEFT_SHORT, 77).shortAction(Zone.LEFT), BACK, "知らない値は初期値");
        equal(c.used(Zone.LEFT) && c.used(Zone.RIGHT) && c.used(Zone.BOTTOM), true, "使う帯");
        equal(with(Gesture.LEFT_SHORT, NONE, Gesture.LEFT_LONG, NONE).used(Zone.LEFT), false, "使わない帯");
        equal(ALL.length, 8, "選べる動作の数");
    }

    private static void everyCombinationMatchesHint() {
        for (Zone zone : Zone.values()) for (int a : ALL) for (int b : ALL) for (int side : new int[] {NONE, BACK, PREVIOUS_APP}) {
            Config c = with(zone.shortGesture, a, zone.longGesture, b, Gesture.BOTTOM_SIDE, side);
            for (int far = 0; far < 500; far += 45) for (int dx : new int[] {0, 60, 200, 400}) for (int hold : new int[] {0, 400}) {
                Tracker t = new Tracker(zone, c);
                float x = zone == Zone.LEFT ? far : zone == Zone.RIGHT ? 1200 - far : 600 + dx;
                float y = zone == Zone.BOTTOM ? 2670 - far : 2000 + dx;
                float x0 = zone == Zone.LEFT ? 0 : zone == Zone.RIGHT ? 1200 : 600;
                float y0 = zone == Zone.BOTTOM ? 2670 : 2000;
                t.onTouch(Tracker.DOWN, x0, y0, 0, D, false);
                t.onTouch(Tracker.MOVE, x, y, 10, D, false);
                t.onTouch(Tracker.MOVE, x, y, 10 + hold, D, false);
                int shown = t.armed() ? t.hintAction : NONE;
                equal(!t.armed() || shown != NONE, true, "動作なしで反応しない");
                t.onTouch(Tracker.UP, x, y, 9999, D, false);
                equal(t.action, shown, zone + " " + a + "/" + b + "/" + side + " " + far + "," + dx + "," + hold);
            }
        }
    }
}
