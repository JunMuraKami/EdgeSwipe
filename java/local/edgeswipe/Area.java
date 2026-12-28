package local.edgeswipe;

/** 画面上の四角い領域(px)と、その計算。Androidには依存しない。 */
record Area(int x, int y, int w, int h) {
    /** 操作中のアイコンを描く領域の幅と奥行き(dp) */
    static final float HINT_WIDTH_DP = 80;
    static final float HINT_DEPTH_DP = 320;

    /** 反応する帯。`keyboard` は画面下から隠れている高さで、左右の帯はその上に収める。 */
    static Area touch(Zone zone, Config config, int w, int h, int keyboard, float density) {
        int thickness = config.get(zone.thickness);
        if (zone == Zone.BOTTOM) {
            // 横向きでは、短辺の1.4倍までに抑えて中央に置く
            int limit = w > h ? (int) (h * 1.4f) : w;
            int margin = Math.round(24 * density);
            int length = length(zone, config, Math.min(w, limit), margin);
            return new Area(start(zone, config, w, margin, length), h - thickness, length, thickness);
        }
        int usable = Math.max(0, h - Math.max(0, keyboard));
        int margin = Math.round(48 * density);
        int length = length(zone, config, usable, margin);
        int x = zone == Zone.LEFT ? 0 : w - thickness;
        return new Area(x, start(zone, config, usable, margin, length), thickness, length);
    }

    private static int length(Zone zone, Config config, int total, int margin) {
        return Math.max(0, total - margin * 2) * config.get(zone.length) / 100;
    }

    private static int start(Zone zone, Config config, int total, int margin, int length) {
        return margin + Math.max(0, total - margin * 2 - length) * config.get(zone.position) / 100;
    }

    /** 操作中のアイコンを描く領域。触れた位置に合わせ、画面からはみ出さないようにする。 */
    static Area hint(Zone zone, float x, float y, int w, int h, float density) {
        int width = (int) (HINT_WIDTH_DP * density);
        int depth = (int) (HINT_DEPTH_DP * density);
        return switch (zone) {
            case LEFT -> new Area(0, along(y, width, h), Math.min(depth, w), width);
            case RIGHT -> new Area(Math.max(0, w - depth), along(y, width, h), Math.min(depth, w), width);
            case BOTTOM -> new Area(along(x, width, w), Math.max(0, h - depth), width, Math.min(depth, h));
        };
    }

    private static int along(float position, int width, int total) {
        return Math.max(0, Math.min((int) position - width / 2, Math.max(0, total - width)));
    }
}
