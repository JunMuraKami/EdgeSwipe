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
                let mut out = self.update(zone, x, y, now, density, fullscreen);
                if phase == Phase::Up {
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
                return Outcome { action: None, haptic: true };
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
        Outcome { action: None, haptic }
    }
}
