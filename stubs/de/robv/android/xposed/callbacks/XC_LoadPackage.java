// LSPosedが実行時に用意するクラスの、コンパイル用の宣言だけ。APKには入れない。
package de.robv.android.xposed.callbacks;

public abstract class XC_LoadPackage {
    public static final class LoadPackageParam {
        public String packageName;
        public String processName;
        public ClassLoader classLoader;
    }
}
