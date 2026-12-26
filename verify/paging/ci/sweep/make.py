#!/usr/bin/env python3
"""Test apps for the sweep: many.apk with 300 launcher entries, and small one-entry apps, plus the touch tool.
Use: make.py <out dir>   with BT and JAR set."""
from concurrent.futures import ThreadPoolExecutor
import os, struct, subprocess, sys, zipfile, zlib
BT, JAR = os.environ["BT"], os.environ["JAR"]
OUT = os.path.abspath(sys.argv[1]); HERE = os.path.dirname(os.path.abspath(__file__))
os.makedirs(OUT, exist_ok=True)
run = lambda *a, **k: subprocess.run(a, check=True, stdout=subprocess.DEVNULL, **k)

def png(path, n, seed):
    rows = b""
    r, g, b = 60 + seed * 53 % 180, 60 + seed * 97 % 180, 60 + seed * 31 % 180
    for y in range(n):
        row = bytearray([0])
        for x in range(n):
            d = ((x - n / 2) ** 2 + (y - n / 2) ** 2) ** .5
            v = 255 if d < n * (.12 + seed % 5 * .04) else 0
            k = (x * 40 // n + y * 40 // n)
            row += bytes([max(v, min(255, r + k)), max(v, min(255, g + k)), max(v, b), 255 if d < n * .5 else 0])
        rows += bytes(row)
    ch = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
    open(path, "wb").write(b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", n, n, 8, 6, 0, 0, 0))
                           + ch(b"IDAT", zlib.compress(rows)) + ch(b"IEND", b""))

KS = OUT + "/ks"
if not os.path.exists(KS):
    run("keytool", "-genkeypair", "-keystore", KS, "-storepass", "sweepsweep", "-keypass", "sweepsweep", "-alias", "s",
        "-keyalg", "RSA", "-keysize", "2048", "-validity", "9999", "-dname", "CN=sweep", stderr=subprocess.DEVNULL)

def addzip(z, f):
    with zipfile.ZipFile(z, "a", zipfile.ZIP_DEFLATED) as q: q.write(f, os.path.basename(f))

def dex(src, out):
    os.makedirs(out + "/c", exist_ok=True)
    run("javac", "--release", "8", "-Xlint:-options", "-cp", JAR, "-d", out + "/c", src, stderr=subprocess.DEVNULL)
    cls = [os.path.join(d, f) for d, _, fs in os.walk(out + "/c") for f in fs]
    run(BT + "/d8", "--release", "--min-api", "26", "--lib", JAR, "--output", out, *cls)

def app(pkg, labels, icons):
    d = OUT + "/" + pkg
    os.makedirs(d + "/res/drawable-xxxhdpi", exist_ok=True); os.makedirs(d + "/res/values", exist_ok=True)
    for i in range(icons): png(d + "/res/drawable-xxxhdpi/i%d.png" % i, 192, i + len(pkg))
    esc = lambda s: s.replace("&", "&amp;").replace("<", "&lt;").replace("'", "\\'").replace('"', "&quot;")
    open(d + "/res/values/s.xml", "w").write("<resources>" + "".join(
        '<string name="l%d">%s</string>' % (i, esc(l)) for i, l in enumerate(labels)) + "</resources>")
    f = '<intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter>'
    al = "".join('<activity-alias android:name=".A%03d" android:targetActivity="sweep.A" android:exported="true" android:label="@string/l%d" android:icon="@drawable/i%d">%s</activity-alias>'
                 % (i, i, i % icons, f) for i in range(len(labels)))
    open(d + "/AndroidManifest.xml", "w").write('<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="%s">'
        '<application android:hasCode="true"><activity android:name="sweep.A" android:exported="true" android:noHistory="true" android:theme="@android:style/Theme.DeviceDefault"/>%s</application></manifest>' % (pkg, al))
    run(BT + "/aapt2", "compile", "--dir", d + "/res", "-o", d + "/r.zip")
    run(BT + "/aapt2", "link", "-o", d + "/b.apk", "-I", JAR, "--manifest", d + "/AndroidManifest.xml",
        "--min-sdk-version", "26", "--target-sdk-version", "29", d + "/r.zip")
    addzip(d + "/b.apk", OUT + "/stub/classes.dex")
    run(BT + "/zipalign", "-f", "4", d + "/b.apk", d + "/a.apk")
    run(BT + "/apksigner", "sign", "--ks", KS, "--ks-pass", "pass:sweepsweep", "--out", OUT + "/" + pkg + ".apk", d + "/a.apk")

os.makedirs(OUT + "/stub", exist_ok=True)
open(OUT + "/stub/A.java", "w").write("package sweep; public class A extends android.app.Activity {"
    " @Override protected void onResume() { super.onResume(); android.util.Log.i(\"SWEEP\", \"opened \" + getIntent().getComponent().flattenToShortString()); } }")
dex(OUT + "/stub/A.java", OUT + "/stub")
os.makedirs(OUT + "/touch", exist_ok=True)
dex(HERE + "/touch/Touch.java", OUT + "/touch")
if os.path.exists(OUT + "/touch.jar"): os.remove(OUT + "/touch.jar")
addzip(OUT + "/touch.jar", OUT + "/touch/classes.dex")

odd = ["Mm A very long application name that never fits a cell", "Café Ébène", "İstanbul Kart", "خرائط المدينة", "车载音乐播放器中心",
       "Zz🚗 Car", "Same name", "Same name", "Bluetooth Radio Player Extra", "Supercalifragilisticexpialidocious"]
app("sweep.many", odd + ["App %03d" % i for i in range(len(odd), 300)], 30)
small = [("sweep.solo", "Zzz Solo"), ("sweep.first", "Aaa First"), ("sweep.other", "Aab Other")]
small += [("sweep.pk%02d" % i, "Pack %02d" % i) for i in range(40)]
# Four at a time: each is a few short Java runs of its own, with nothing shared but the key.
with ThreadPoolExecutor(4) as pool: list(pool.map(lambda a: app(a[0], [a[1]], 1), small))
