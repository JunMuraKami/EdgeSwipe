package local.edgeswipe;

/** 画面上の四角い領域(px)と、その計算。Androidには依存しない。 */
record Area(int x, int y, int w, int h) {
    /** 波の端に沿った長さ(dp) */
    static final float WAVE_LENGTH_DP = 286;
    static final float BOTTOM_WAVE_LENGTH_DP = 160;
    /** 波を描く領域の、端からの奥行き(dp)。波が一番伸びたときより大きくする。 */
    static final float WAVE_DEPTH_DP = 40;
    static final float BOTTOM_WAVE_DEPTH_DP = 40;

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
        if (zone == Zone.BOTTOM) {
            int width = Math.min((int) (BOTTOM_WAVE_LENGTH_DP * density), w);
            int depth = Math.min((int) (BOTTOM_WAVE_DEPTH_DP * density), h);
            return new Area(along(x, width, w), h - depth, width, depth);
        }
        int height = Math.min((int) (WAVE_LENGTH_DP * density), h);
        int depth = Math.min((int) (WAVE_DEPTH_DP * density), w);
        return new Area(zone == Zone.LEFT ? 0 : w - depth, along(y, height, h), depth, height);
    }

    private static int along(float position, int width, int total) {
        return Math.max(0, Math.min((int) position - width / 2, Math.max(0, total - width)));
    }
}
