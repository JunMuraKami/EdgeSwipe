package local.edgeswipe;

/** Rust側の関数。実体は src/lib.rs。 */
final class Core {
    // touch の戻り値の読み方は src/lib.rs を参照
    static final int HAPTIC = 0x100;
    static final int ARMED = 0x200;
    static final int LONG = 0x400;
    static final int PENDING = 0x800;

    static { System.loadLibrary("edgeswipe"); }

    private Core() {}

    static native int zoneCount();
    static native long layout(int zone, int width, int height, int keyboard, float density);
    static native long hint(int zone, float x, float y, int width, int height, float density);
    static native long touch(int zone, int action, float x, float y, long time, float density, boolean fullscreen);
}
