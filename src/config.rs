//! ジェスチャー設定。Fluidのバックアップ(2026-12-29)から読み取った値。
//! 変更したらビルドし直す。

#[derive(Clone, Copy, PartialEq, Eq, Debug)]
pub enum Edge {
    Left,
    Right,
    Bottom,
}

/// 値はAndroidの AccessibilityService.GLOBAL_ACTION_* と同じ。
#[derive(Clone, Copy, PartialEq, Eq, Debug)]
#[repr(i32)]
pub enum Action {
    Back = 1,
    Home = 2,
    Recents = 3,
    Notifications = 4,
    QuickSettings = 5,
}

pub struct Zone {
    pub edge: Edge,
    /// 反応する帯の太さ(px)
    pub thickness: i32,
    /// 帯の長さ(使える範囲に対する%)
    pub length: i32,
    /// 帯の位置(0=上/左、100=下/右)
    pub position: i32,
    /// 短いスワイプ
    pub short: Action,
    /// 長く引いて少し止めるスワイプ
    pub long: Action,
}

pub const ZONES: [Zone; 3] = [
    Zone { edge: Edge::Left, thickness: 47, length: 46, position: 100, short: Action::Back, long: Action::QuickSettings },
    Zone { edge: Edge::Right, thickness: 21, length: 54, position: 100, short: Action::Back, long: Action::Notifications },
    Zone { edge: Edge::Bottom, thickness: 32, length: 100, position: 50, short: Action::Home, long: Action::Recents },
];

/// 短いスワイプとみなす距離(dp)
pub const SHORT_DP: f32 = 24.0;
/// 長いスワイプとみなす距離(dp)
pub const LONG_DP: f32 = 102.0;
/// 長いスワイプの距離に達してから切り替わるまでの時間(ms)
pub const LONG_HOLD_MS: i64 = 130;

/// 操作中のアイコンを出し始める距離(dp)
pub const HINT_FROM_DP: f32 = 8.0;
/// 指からアイコンの中心までの距離(dp)。指で隠れないよう、先に出す。
pub const HINT_AHEAD_DP: f32 = 64.0;
/// アイコンを描く領域の幅と奥行き(dp)
pub const HINT_WIDTH_DP: f32 = 80.0;
pub const HINT_DEPTH_DP: f32 = 320.0;
/// アイコンの中心から領域の端までに残す余白(dp)
pub const HINT_MARGIN_DP: f32 = 32.0;

/// 全画面表示中は、1回目のスワイプでは動作させない。
pub const FULLSCREEN_GUARD: bool = true;
pub const GUARD_DP: f32 = 16.0;
/// 1回目のあと、この時間内(ms)のスワイプは動作させる。
pub const GUARD_WINDOW_MS: i64 = 2500;
