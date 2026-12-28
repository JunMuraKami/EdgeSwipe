use edgeswipe::config::{Action, ZONES};
use edgeswipe::gesture::{Phase, Tracker};
use edgeswipe::layout::{pack, place, Rect};
use edgeswipe::*;

const D: f32 = 3.0; // 24dp=72px, 102dp=306px, 16dp=48px
const NULL: *mut std::ffi::c_void = std::ptr::null_mut();

/// (距離px, 時刻ms) の順に指を内側へ動かして離す。
fn swipe(t: &mut Tracker, zone: usize, base: i64, path: &[(f32, i64)], full: bool) -> (Option<Action>, u32) {
    let z = &ZONES[zone];
    let at = |d: f32| match zone { 0 => (5.0 + d, 2000.0), 1 => (1195.0 - d, 2000.0), _ => (600.0, 2660.0 - d) };
    let (x, y) = at(0.0);
    let mut haptics = 0;
    t.on_touch(z, Phase::Down, x, y, base, D, full);
    for &(d, ms) in path {
        let (x, y) = at(d);
        haptics += t.on_touch(z, Phase::Move, x, y, base + ms, D, full).haptic as u32;
    }
    let &(d, ms) = path.last().unwrap();
    let (x, y) = at(d);
    let out = t.on_touch(z, Phase::Up, x, y, base + ms, D, full);
    (out.action, haptics + out.haptic as u32)
}

#[test]
fn short_and_long_actions_match_backup() {
    let expected = [(Action::Back, Action::QuickSettings), (Action::Back, Action::Notifications), (Action::Home, Action::Recents)];
    for (i, (short, long)) in expected.into_iter().enumerate() {
        let mut t = Tracker::new();
        assert_eq!(swipe(&mut t, i, 0, &[(30.0, 10), (100.0, 30)], false), (Some(short), 1));
        assert_eq!(swipe(&mut t, i, 1000, &[(100.0, 30), (320.0, 60), (330.0, 250)], false), (Some(long), 2));
    }
}

#[test]
fn thresholds() {
    let mut t = Tracker::new();
    assert_eq!(swipe(&mut t, 0, 0, &[(72.0, 10)], false).0, None);
    assert_eq!(swipe(&mut t, 0, 0, &[(73.0, 10)], false).0, Some(Action::Back));
    // 長い距離でも素早く離せば短い動作
    assert_eq!(swipe(&mut t, 0, 0, &[(400.0, 10), (500.0, 140)], false).0, Some(Action::Back));
    assert_eq!(swipe(&mut t, 0, 0, &[(400.0, 10), (500.0, 141)], false).0, Some(Action::QuickSettings));
    // 逆向き、または戻した場合は取り消し
    assert_eq!(swipe(&mut t, 0, 0, &[(-300.0, 10)], false).0, None);
    assert_eq!(swipe(&mut t, 0, 0, &[(200.0, 10), (20.0, 50)], false).0, None);
}

#[test]
fn cancel_and_stray_events_do_nothing() {
    let mut t = Tracker::new();
    let z = &ZONES[0];
    assert_eq!(t.on_touch(z, Phase::Up, 900.0, 0.0, 0, D, false).action, None);
    t.on_touch(z, Phase::Down, 0.0, 0.0, 0, D, false);
    t.on_touch(z, Phase::Move, 200.0, 0.0, 10, D, false);
    t.on_touch(z, Phase::Cancel, 200.0, 0.0, 20, D, false);
    assert_eq!(t.on_touch(z, Phase::Up, 200.0, 0.0, 30, D, false).action, None);
}

#[test]
fn fullscreen_needs_second_swipe() {
    let mut t = Tracker::new();
    assert_eq!(swipe(&mut t, 2, 10_000, &[(200.0, 10), (400.0, 300)], true).0, None);
    assert_eq!(swipe(&mut t, 2, 11_000, &[(200.0, 10)], true).0, Some(Action::Home));
    assert_eq!(swipe(&mut t, 2, 20_000, &[(200.0, 10)], true).0, None);
    // 全画面でなければ1回で動く
    assert_eq!(swipe(&mut t, 2, 40_000, &[(200.0, 10)], false).0, Some(Action::Home));
}

#[test]
fn layout_portrait_landscape_keyboard() {
    let (w, h) = (1200, 2670);
    // 余白48dp=144px → 使える長さ2382px
    assert_eq!(place(&ZONES[0], w, h, 0, D), Rect { x: 0, y: 1431, w: 47, h: 1095 });
    assert_eq!(place(&ZONES[1], w, h, 0, D), Rect { x: 1179, y: 1240, w: 21, h: 1286 });
    assert_eq!(place(&ZONES[2], w, h, 0, D), Rect { x: 72, y: 2638, w: 1056, h: 32 });
    for z in &ZONES[..2] {
        let r = place(z, w, h, 900, D);
        assert!(r.y + r.h <= h - 900, "キーボードに重なる: {r:?}");
    }
    let r = place(&ZONES[2], h, w, 0, D);
    assert_eq!((r.y, r.x, r.x + r.w), (1168, 567, 2103)); // 左右対称
    // 極端な値でも負にならない
    for z in &ZONES {
        let r = place(z, 100, 100, 5000, D);
        assert!(r.w >= 0 && r.h >= 0);
    }
}

#[test]
fn jni_entry_points() {
    assert_eq!(Java_local_edgeswipe_Core_zoneCount(NULL, NULL), 3);
    let p = Java_local_edgeswipe_Core_layout(NULL, NULL, 1, 1200, 2670, 0, D);
    assert_eq!(p, pack(place(&ZONES[1], 1200, 2670, 0, D)));
    assert_eq!([(p >> 48) & 0xffff, (p >> 32) & 0xffff, (p >> 16) & 0xffff, p & 0xffff], [1179, 1240, 21, 1286]);
    let touch = |z, a, x, t| Java_local_edgeswipe_Core_touch(NULL, NULL, z, a, x, 0.0, t, D, 0);
    assert_eq!(touch(0, 0, 0.0, 0), 0);
    // 端から100+64dp、短い動作(戻る)が有効
    assert_eq!(touch(0, 2, 100.0, 10), HAPTIC | ARMED | 1 << 16 | 292 << 32);
    assert_eq!(touch(0, 5, 100.0, 15), 0); // 2本目の指は無視
    assert_eq!(touch(0, 1, 100.0, 20), 1);
    assert_eq!(touch(-1, 0, 0.0, 0) | touch(9, 0, 0.0, 0), 0);
    assert_eq!(Java_local_edgeswipe_Core_layout(NULL, NULL, -1, 1, 1, 0, D), 0);
}

#[test]
fn hint_always_matches_result() {
    for (i, z) in ZONES.iter().enumerate() {
        let at = |d: f32| match i { 0 => (d, 2000.0), 1 => (1200.0 - d, 2000.0), _ => (600.0, 2670.0 - d) };
        // いろいろな距離と時間で、離す直前の表示と実行される動作を比べる
        for far in (0..700).step_by(7) {
            for hold in [0, 100, 130, 131, 400] {
                let mut t = Tracker::new();
                let (x, y) = at(0.0);
                t.on_touch(z, Phase::Down, x, y, 0, D, false);
                let (x, y) = at(far as f32);
                t.on_touch(z, Phase::Move, x, y, 10, D, false);
                let last = t.on_touch(z, Phase::Move, x, y, 10 + hold, D, false);
                let up = t.on_touch(z, Phase::Up, x, y, 9999, D, false);
                let shown = last.hint.filter(|h| h.armed).map(|h| h.action);
                assert_eq!(shown, up.action, "zone {i} far {far} hold {hold}");
                assert_eq!(up.hint, None);
            }
        }
    }
}

#[test]
fn still_finger_switches_after_recheck() {
    let mut t = Tracker::new();
    let z = &ZONES[2];
    t.on_touch(z, Phase::Down, 600.0, 2660.0, 0, D, false);
    let a = t.on_touch(z, Phase::Move, 600.0, 2300.0, 10, D, false);
    assert!(a.pending && a.hint.unwrap().action == Action::Home);
    let b = t.on_touch(z, Phase::Move, 600.0, 2300.0, 150, D, false);
    assert!(!b.pending && b.haptic && b.hint.unwrap().action == Action::Recents);
}

#[test]
fn hint_area_stays_on_screen() {
    for (w, h) in [(1200, 2670), (2670, 1200)] {
        for z in &ZONES {
            for (x, y) in [(0.0, 0.0), (w as f32, h as f32), (600.0, 1100.0)] {
                let r = layout::hint(z, x, y, w, h, 3.25);
                assert!(r.x >= 0 && r.y >= 0 && r.x + r.w <= w && r.y + r.h <= h && r.w > 0 && r.h > 0, "{r:?}");
            }
        }
    }
}
