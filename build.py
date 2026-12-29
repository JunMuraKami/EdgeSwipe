"""テスト、APKの作成と署名をまとめて行う。使い方: python build.py"""
import os, pathlib, re, secrets, shutil, subprocess, zipfile
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parent
SDK = pathlib.Path(os.environ.get("ANDROID_SDK", "X:/tools/sdk"))
JDK = pathlib.Path(os.environ.get("ANDROID_JDK", "X:/tools/jdk-17.0.21+9"))
BT = SDK / "build-tools/36.0.0"
JAR = SDK / "platforms/android-36/android.jar"
OUT, SIGN = ROOT / "out", ROOT / "signing"
env = dict(os.environ, JAVA_HOME=str(JDK))

def run(*args):
    subprocess.run([str(a) for a in args], check=True, cwd=ROOT, env=env)

def strings(folder):
    """翻訳する文言を、名前と%の記号の組で返す"""
    return {s.get("name"): sorted(re.findall(r"%[\d$]*[a-z%]", s.text)) for s in ET.parse(ROOT / f"res/{folder}/strings.xml").iter("string")
            if s.get("translatable") != "false"}

if strings("values") != strings("values-ja"):
    raise SystemExit("英語と日本語の文言がそろっていません")
shutil.rmtree(OUT, ignore_errors=True)
(OUT / "classes").mkdir(parents=True)
# 判定と配置の計算はAndroidなしでコンパイルし、PC上でテストする
APP = ROOT / "java/org/edgeswipe"
run(JDK / "bin/javac.exe", "-Xlint:all", "-encoding", "UTF-8", "--release", "17", "-d", OUT / "test",
    *(APP / f"{name}.java" for name in ("Setting", "Gesture", "Config", "Zone", "Area", "Tracker", "AppHistory")), *ROOT.glob("test/**/*.java"))
run(JDK / "bin/java.exe", "-cp", OUT / "test", "org.edgeswipe.BehaviorTest")
run(BT / "aapt2.exe", "compile", "--dir", "res", "-o", OUT / "res.zip")
run(BT / "aapt2.exe", "link", "-I", JAR, "--manifest", "AndroidManifest.xml", "--java", OUT / "gen", "-A", "assets",
    "-o", OUT / "base.apk", OUT / "res.zip")
# LSPosedのクラスは実行時に渡されるので、宣言だけでコンパイルし、APKには入れない
run(JDK / "bin/javac.exe", "-encoding", "UTF-8", "--release", "17", "-d", OUT / "stubs", *ROOT.glob("stubs/**/*.java"))
run(JDK / "bin/javac.exe", "-Xlint:all,-deprecation,-options", "-encoding", "UTF-8", "--release", "17",
    "-classpath", f"{JAR}{os.pathsep}{OUT / 'stubs'}",
    "-d", OUT / "classes", *ROOT.glob("java/**/*.java"), *OUT.glob("gen/**/*.java"))
run(BT / "d8.bat", "--release", "--min-api", "33", "--lib", JAR, "--classpath", OUT / "stubs", "--output", OUT, *OUT.glob("classes/**/*.class"))
with zipfile.ZipFile(OUT / "base.apk", "a") as apk:
    apk.write(OUT / "classes.dex", "classes.dex", zipfile.ZIP_DEFLATED)
run(BT / "zipalign.exe", "-f", "4", OUT / "base.apk", OUT / "aligned.apk")
key, pw = SIGN / "edgeswipe.keystore", SIGN / "password.txt"
if not key.exists():
    SIGN.mkdir(exist_ok=True)
    pw.write_text(secrets.token_urlsafe(24))
    run(JDK / "bin/keytool.exe", "-genkeypair", "-keystore", key, "-alias", "edgeswipe", "-keyalg", "RSA", "-keysize", "3072",
        "-validity", "10000", "-dname", "CN=EdgeSwipe", "-storepass:file", pw)
apk = OUT / "edgeswipe.apk"
run(BT / "apksigner.bat", "sign", "--ks", key, "--ks-pass", f"file:{pw}", "--out", apk, OUT / "aligned.apk")
run(BT / "apksigner.bat", "verify", "--verbose", apk)
run(BT / "zipalign.exe", "-c", "4", apk)
print("OK", apk, apk.stat().st_size, "bytes")
