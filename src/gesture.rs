//! 1本の指の動きから動作を決める。
use crate::config::*;

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Phase {
    Down,
    Move,
    Up,
    Cancel,
}

#[derive(Clone, Copy, PartialEq, Eq, Debug, Default)]
pub struct Outcome {
    pub action: Option<Action>,
    pub haptic: bool,
    pub hint: Option<Hint>,
    /// 長いスワイプの待ち時間中。指が止まっていても、あとで判定し直す必要がある。
    pub pending: bool,
}

/// 操作中に見せる内容。指を離したときに実行される動作と必ず一致させる。
#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub struct Hint {
    pub action: Action,
    /// 今離せば実行される
    pub armed: bool,
    pub long: bool,
    /// 画面端からアイコンの中心まで(px)
    pub depth: i32,
}

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
enum Selected {
    None,
    Short,
    Long,
}

pub struct Tracker {
    active: bool,
    suppressed: bool,
    start: (f32, f32),
    long_since: Option<i64>,
    selected: Selected,
    guard_opened: Option<i64>,
}

impl Tracker {
    pub const fn new() -> Self {
        Tracker {
            active: false,
            suppressed: false,
            start: (0.0, 0.0),
            long_since: None,
            selected: Selected::None,
            guard_opened: None,
        }
    }

    pub fn reset(&mut self) {
        self.active = false;
        self.suppressed = false;
        self.long_since = None;
        self.selected = Selected::None;
    }

    pub fn on_touch(&mut self, zone: &Zone, phase: Phase, x: f32, y: f32, now: i64, density: f32, fullscreen: bool) -> Outcome {
        match phase {
            Phase::Down => {
                self.reset();
                self.active = true;
                self.start = (x, y);
                Outcome::default()
            }
            Phase::Cancel => {
                self.reset();
                Outcome::default()
            }
            Phase::Move | Phase::Up if !self.active || self.suppressed => {
                if phase == Phase::Up {
                    self.reset();
                }
                Outcome::default()
            }
            Phase::Move | Phase::Up => {
                let before = self.selected;
                let mut out = self.update(zone, x, y, now, density, fullscreen);
                if phase == Phase::Up {
                    // 表示がまだ短い動作なら、離した瞬間に長い動作へ変えない
                    if self.selected == Selected::Long && before != Selected::Long {
                        self.selected = Selected::Short;
                        out.haptic = before == Selected::None;
                    }
                    out.hint = None;
                    out.pending = false;
                    if !self.suppressed {
                        out.action = match self.selected {
                            Selected::None => None,
                            Selected::Short => Some(zone.short),
                            Selected::Long => Some(zone.long),
                        };
                    }
                    self.reset();
                }
                out
            }
        }
    }

    fn update(&mut self, zone: &Zone, x: f32, y: f32, now: i64, density: f32, fullscreen: bool) -> Outcome {
        let (dx, dy) = (x - self.start.0, y - self.start.1);

        if FULLSCREEN_GUARD && fullscreen && dx.abs().max(dy.abs()) > GUARD_DP * density {
            let open = self.guard_opened.is_some_and(|t| now - t <= GUARD_WINDOW_MS);
            if !open {
                self.guard_opened = Some(now);
                self.suppressed = true;
                self.selected = Selected::None;
                return Outcome { haptic: true, ..Outcome::default() };
            }
        }

        // 画面の内側へ引いた距離
        let pulled = match zone.edge {
            Edge::Left => dx,
            Edge::Right => -dx,
            Edge::Bottom => -dy,
        };
        let next = if pulled <= SHORT_DP * density {
            Selected::None
        } else if pulled > LONG_DP * density {
            let since = *self.long_since.get_or_insert(now);
            if now - since > LONG_HOLD_MS { Selected::Long } else { Selected::Short }
        } else {
            Selected::Short
        };
        let haptic = next != self.selected && next != Selected::None;
        self.selected = next;
        let long = next == Selected::Long;
        let hint = (pulled > HINT_FROM_DP * density).then(|| Hint {
            action: if long { zone.long } else { zone.short },
            armed: next != Selected::None,
            long,
            depth: (pulled + HINT_AHEAD_DP * density).min((HINT_DEPTH_DP - HINT_MARGIN_DP) * density) as i32,
        });
        Outcome { action: None, haptic, hint, pending: !long && pulled > LONG_DP * density }
    }
}
