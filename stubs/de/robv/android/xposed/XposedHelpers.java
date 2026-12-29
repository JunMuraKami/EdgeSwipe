// LSPosedが実行時に用意するクラスの、コンパイル用の宣言だけ。APKには入れない。
package de.robv.android.xposed;

public final class XposedHelpers {
    public static Class<?> findClassIfExists(String name, ClassLoader loader) { throw new UnsupportedOperationException(); }
    public static XC_MethodHook.Unhook findAndHookMethod(Class<?> type, String method, Object... parametersAndCallback) { throw new UnsupportedOperationException(); }
    public static Object getObjectField(Object target, String name) { throw new UnsupportedOperationException(); }
    public static int getIntField(Object target, String name) { throw new UnsupportedOperationException(); }
    public static Object callMethod(Object target, String name, Object... args) { throw new UnsupportedOperationException(); }
}
