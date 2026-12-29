// LSPosedが実行時に用意するクラスの、コンパイル用の宣言だけ。APKには入れない。
package de.robv.android.xposed;

public interface IXposedHookLoadPackage {
    void handleLoadPackage(de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam param) throws Throwable;
}
