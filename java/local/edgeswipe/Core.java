package local.edgeswipe;

/** Rust側の関数。実体は src/lib.rs。 */
final class Core {
    static final int HAPTIC = 0x100;

    static { System.loadLibrary("edgeswipe"); }

    private Core() {}

    static native int zoneCount();
    static native long layout(int zone, int width, int height, int keyboard, float density);
    static native int touch(int zone, int action, float x, float y, long time, float density, boolean fullscreen);
}
