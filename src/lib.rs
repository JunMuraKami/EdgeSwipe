//! Javaの Core クラスから呼ばれる入口。値の受け渡しは数値だけで、JNIEnvは使わない。
pub mod config;
pub mod gesture;
pub mod layout;

use config::ZONES;
use gesture::{Phase, Tracker};
use std::ffi::c_void;
use std::sync::Mutex;

static TRACKERS: [Mutex<Tracker>; ZONES.len()] = [const { Mutex::new(Tracker::new()) }; ZONES.len()];

/// 動作番号に加えるビット。立っていれば振動させる。
pub const HAPTIC: i32 = 0x100;

#[no_mangle]
pub extern "system" fn Java_local_edgeswipe_Core_zoneCount(_env: *mut c_void, _class: *mut c_void) -> i32 {
    ZONES.len() as i32
}

#[no_mangle]
pub extern "system" fn Java_local_edgeswipe_Core_layout(
    _env: *mut c_void, _class: *mut c_void,
    zone: i32, width: i32, height: i32, keyboard: i32, density: f32,
) -> i64 {
    match ZONES.get(zone as usize) {
        Some(z) => layout::pack(layout::place(z, width, height, keyboard, density)),
        None => 0,
    }
}

/// `action` は MotionEvent.getActionMasked() の値。
#[no_mangle]
pub extern "system" fn Java_local_edgeswipe_Core_touch(
    _env: *mut c_void, _class: *mut c_void,
    zone: i32, action: i32, x: f32, y: f32, time: i64, density: f32, fullscreen: u8,
) -> i32 {
    let phase = match action {
        0 => Phase::Down,
        1 => Phase::Up,
        2 => Phase::Move,
        3 => Phase::Cancel,
        _ => return 0,
    };
    let (Some(z), Some(tracker)) = (ZONES.get(zone as usize), TRACKERS.get(zone as usize)) else {
        return 0;
    };
    let mut tracker = tracker.lock().unwrap_or_else(|e| e.into_inner());
    let out = tracker.on_touch(z, phase, x, y, time, density, fullscreen != 0);
    out.action.map_or(0, |a| a as i32) | if out.haptic { HAPTIC } else { 0 }
}
