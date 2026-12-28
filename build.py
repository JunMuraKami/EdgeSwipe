"""テスト、Rustのビルド、APKの作成と署名をまとめて行う。使い方: python build.py"""
import os, pathlib, secrets, shutil, subprocess, zipfile

ROOT = pathlib.Path(__file__).resolve().parent
SDK = pathlib.Path(os.environ.get("ANDROID_SDK", "X:/tools/sdk"))
JDK = pathlib.Path(os.environ.get("ANDROID_JDK", "X:/tools/jdk-17.0.21+9"))
BT = SDK / "build-tools/36.0.0"
JAR = SDK / "platforms/android-36/android.jar"
CLANG = SDK / "ndk/27.2.12479018/toolchains/llvm/prebuilt/windows-x86_64/bin/aarch64-linux-android33-clang.cmd"
OUT, SIGN = ROOT / "out", ROOT / "signing"
env = dict(os.environ, JAVA_HOME=str(JDK), CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=str(CLANG),
           CARGO_TARGET_AARCH64_LINUX_ANDROID_RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384")

def run(*args):
    subprocess.run([str(a) for a in args], check=True, cwd=ROOT, env=env)

shutil.rmtree(OUT, ignore_errors=True)
(OUT / "classes").mkdir(parents=True)
run("cargo", "test", "--quiet")
run("cargo", "build", "--release", "--target", "aarch64-linux-android")
run(BT / "aapt2.exe", "compile", "--dir", "res", "-o", OUT / "res.zip")
run(BT / "aapt2.exe", "link", "-I", JAR, "--manifest", "AndroidManifest.xml", "--java", OUT / "gen",
    "-o", OUT / "base.apk", OUT / "res.zip")
run(JDK / "bin/javac.exe", "-Xlint:all,-deprecation,-options", "-encoding", "UTF-8", "--release", "11", "-classpath", JAR,
    "-d", OUT / "classes", *ROOT.glob("java/**/*.java"), *OUT.glob("gen/**/*.java"))
run(BT / "d8.bat", "--release", "--min-api", "33", "--lib", JAR, "--output", OUT, *OUT.glob("classes/**/*.class"))
with zipfile.ZipFile(OUT / "base.apk", "a") as apk:
    apk.write(OUT / "classes.dex", "classes.dex", zipfile.ZIP_DEFLATED)
    # 展開せずに読み込めるよう、ライブラリは無圧縮で入れる
    apk.write(ROOT / "target/aarch64-linux-android/release/libedgeswipe.so", "lib/arm64-v8a/libedgeswipe.so", zipfile.ZIP_STORED)
run(BT / "zipalign.exe", "-f", "-P", "16", "4", OUT / "base.apk", OUT / "aligned.apk")
key, pw = SIGN / "edgeswipe.keystore", SIGN / "password.txt"
if not key.exists():
    SIGN.mkdir(exist_ok=True)
    pw.write_text(secrets.token_urlsafe(24))
    run(JDK / "bin/keytool.exe", "-genkeypair", "-keystore", key, "-alias", "edgeswipe", "-keyalg", "RSA", "-keysize", "3072",
        "-validity", "10000", "-dname", "CN=EdgeSwipe", "-storepass:file", pw)
apk = OUT / "edgeswipe.apk"
run(BT / "apksigner.bat", "sign", "--ks", key, "--ks-pass", f"file:{pw}", "--out", apk, OUT / "aligned.apk")
run(BT / "apksigner.bat", "verify", "--verbose", apk)
run(BT / "zipalign.exe", "-c", "-P", "16", "4", apk)
print("OK", apk, apk.stat().st_size, "bytes")
