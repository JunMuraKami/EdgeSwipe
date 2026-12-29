// LSPosedが実行時に用意するクラスの、コンパイル用の宣言だけ。APKには入れない。
package de.robv.android.xposed;

public final class XposedBridge {
    public static void log(String text) {}
    public static void log(Throwable error) {}
}
