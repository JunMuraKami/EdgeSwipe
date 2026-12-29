// LSPosedが実行時に用意するクラスの、コンパイル用の宣言だけ。APKには入れない。
package de.robv.android.xposed;

public abstract class XC_MethodHook {
    protected void afterHookedMethod(MethodHookParam param) throws Throwable {}

    public static class MethodHookParam {
        public Object thisObject;

        public Object getResult() { throw new UnsupportedOperationException(); }
    }

    public class Unhook {}
}
