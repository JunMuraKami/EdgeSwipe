package local.edgeswipe;

import static local.edgeswipe.Zone.Action.*;

/** 判定と配置のテスト。build.py から実行する。 */
public final class BehaviorTest {
    private static final float D = 3; // 24dp=72px、102dp=306px、16dp=48px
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
            Tracker t = new Tracker(zone);
            equal(swipe(t, zone, 0, false, at(30, 10), at(100, 30)), expected[zone.ordinal()][0], zone + " short");
            equal(swipe(t, zone, 1000, false, at(320, 60), at(330, 250)), expected[zone.ordinal()][1], zone + " long");
        }
    }

    private static void thresholds() {
        Tracker t = new Tracker(Zone.LEFT);
        equal(swipe(t, Zone.LEFT, 0, false, at(72, 10)), NONE, "24dpちょうど");
        equal(swipe(t, Zone.LEFT, 0, false, at(73, 10)), BACK, "24dp超え");
        equal(swipe(t, Zone.LEFT, 0, false, at(400, 10), at(500, 140)), BACK, "130msちょうど");
        equal(swipe(t, Zone.LEFT, 0, false, at(400, 10), at(500, 141)), QUICK_SETTINGS, "130ms超え");
        equal(swipe(t, Zone.LEFT, 0, false, at(-300, 10)), NONE, "逆向き");
        equal(swipe(t, Zone.LEFT, 0, false, at(200, 10), at(20, 50)), NONE, "戻して取り消し");
    }

    private static void cancelAndStrayEvents() {
        Tracker t = new Tracker(Zone.LEFT);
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
        Tracker t = new Tracker(Zone.BOTTOM);
        equal(swipe(t, Zone.BOTTOM, 10_000, true, at(200, 10), at(400, 300)), NONE, "全画面1回目");
        equal(swipe(t, Zone.BOTTOM, 11_000, true, at(200, 10)), HOME, "全画面2回目");
        equal(swipe(t, Zone.BOTTOM, 20_000, true, at(200, 10)), NONE, "時間切れ後");
        equal(swipe(t, Zone.BOTTOM, 40_000, false, at(200, 10)), HOME, "通常画面");
    }

    private static void hintAlwaysMatchesResult() {
        for (Zone zone : Zone.values()) {
            for (int far = 0; far < 700; far += 7) {
                for (long hold : new long[] {0, 100, 130, 131, 400}) {
                    Tracker t = new Tracker(zone);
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
        Tracker t = new Tracker(Zone.BOTTOM);
        touch(t, Zone.BOTTOM, Tracker.DOWN, 0, 0, false);
        touch(t, Zone.BOTTOM, Tracker.MOVE, 360, 10, false);
        equal(t.pending && t.hintAction == HOME, true, "待ち時間中はホーム");
        touch(t, Zone.BOTTOM, Tracker.MOVE, 360, 10 + Tracker.LONG_HOLD_MS + 5, false);
        equal(!t.pending && t.haptic && t.hintAction == RECENTS, true, "止めたままで履歴へ");
    }

    private static void touchAreas() {
        // Xiaomi 15で実測したFluidの帯(1200x2670、密度3.25)
        equal(Area.touch(Zone.LEFT, 1200, 2670, 0, 3.25f), new Area(0, 1430, 47, 1084), "左");
        equal(Area.touch(Zone.RIGHT, 1200, 2670, 0, 3.25f), new Area(1179, 1241, 21, 1273), "右");
        equal(Area.touch(Zone.BOTTOM, 1200, 2670, 0, 3.25f), new Area(78, 2638, 1044, 32), "下");
        for (Zone zone : new Zone[] {Zone.LEFT, Zone.RIGHT}) {
            Area a = Area.touch(zone, 1200, 2670, 900, 3.25f);
            equal(a.y() + a.h() <= 2670 - 900, true, "キーボードの上");
        }
        Area wide = Area.touch(Zone.BOTTOM, 2670, 1200, 0, D);
        equal(wide.x(), 2670 - wide.x() - wide.w(), "横向きで中央");
        for (Zone zone : Zone.values()) {
            Area a = Area.touch(zone, 100, 100, 5000, D);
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
}
