//! 帯の位置と大きさの計算。
use crate::config::{Edge, Zone};

#[derive(Clone, Copy, PartialEq, Eq, Debug, Default)]
pub struct Rect {
    pub x: i32,
    pub y: i32,
    pub w: i32,
    pub h: i32,
}

/// `keyboard` は画面下から隠れている高さ(px)。左右の帯はその上に収める。
pub fn place(zone: &Zone, w: i32, h: i32, keyboard: i32, density: f32) -> Rect {
    let dp = |v: f32| (v * density).round() as i32;
    let span = |total: i32, limit: i32, margin: i32| {
        let len = ((total.min(limit) - margin * 2).max(0) * zone.length) / 100;
        let start = margin + ((total - margin * 2 - len).max(0) * zone.position) / 100;
        (start, len)
    };
    match zone.edge {
        Edge::Left | Edge::Right => {
            let usable = (h - keyboard.max(0)).max(0);
            let (y, len) = span(usable, w.max(h), dp(48.0));
            let x = if zone.edge == Edge::Left { 0 } else { w - zone.thickness };
            Rect { x, y, w: zone.thickness, h: len }
        }
        Edge::Bottom => {
            let short_side = w.min(h);
            // 横向きでは、短辺の1.4倍までに抑えて中央に置く
            let limit = if w > h { (short_side as f32 * 1.4) as i32 } else { short_side };
            let (x, len) = span(w, limit, dp(24.0));
            Rect { x, y: h - zone.thickness, w: len, h: zone.thickness }
        }
    }
}

/// Javaへ1つの値で返すため、16bitずつ詰める。
pub fn pack(r: Rect) -> i64 {
    [r.x, r.y, r.w, r.h]
        .iter()
        .fold(0i64, |acc, &v| (acc << 16) | v.clamp(0, 0xffff) as i64)
}
