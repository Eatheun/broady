#!/bin/bash
# An app with <count> launcher entries, each with the icon and label of its own: apps/build.sh <count> <version> <out.apk>
set -euo pipefail
cd "$(dirname "$0")"; B=build; rm -rf $B; mkdir -p $B/src/sweep/apps $B/res/drawable $B/classes $B/dex
python3 - "$1" <<'P'
import sys, colorsys, random
n = int(sys.argv[1]); random.seed(4); m = []
for i in range(n):
    c = "#%02x%02x%02x" % tuple(int(v * 255) for v in colorsys.hsv_to_rgb(i / n, .7, .8))
    p = "".join("M%d,%dh%dv%dh-%dz" % (x, y, w, h, w) for x, y, w, h in [(random.randrange(70), random.randrange(70), random.randrange(8, 30), random.randrange(8, 30)) for _ in range(12)])
    open("build/res/drawable/i%d.xml" % i, "w").write('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="96dp" android:height="96dp" android:viewportWidth="100" android:viewportHeight="100"><path android:fillColor="%s" android:pathData="M4,4h92v92h-92z"/><path android:fillColor="#ffffff" android:pathData="%s"/></vector>' % (c, p))
    m.append('<activity-alias android:name=".A%d" android:targetActivity=".Main" android:label="App %d %s" android:icon="@drawable/i%d"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity-alias>' % (i, i, random.choice(["Maps", "Notes", "Files", "Mail"]), i))
open("build/AndroidManifest.xml", "w").write('<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="sweep.apps"><application android:label="Many"><activity android:name=".Main"/>%s</application></manifest>' % "".join(m))
open("build/src/sweep/apps/Main.java", "w").write("package sweep.apps; public class Main extends android.app.Activity { }")
P
"$BT/aapt2" compile --dir $B/res -o $B/res.zip
"$BT/aapt2" link -o $B/base.apk -I "$JAR" --manifest $B/AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 29 --version-code "$2" $B/res.zip
javac --release 8 -classpath "$JAR" -d $B/classes $B/src/sweep/apps/Main.java 2>/dev/null
"$BT/d8" --min-api 26 --lib "$JAR" --output $B/dex $B/classes/sweep/apps/Main.class
(cd $B/dex && zip -q ../base.apk classes.dex); "$BT/zipalign" -f 4 $B/base.apk $B/a.apk
[ -f ks ] || keytool -genkeypair -keystore ks -storepass sweepsweep -alias k -keyalg RSA -validity 9999 -dname CN=sweep >/dev/null 2>&1
"$BT/apksigner" sign --ks ks --ks-pass pass:sweepsweep --out "$3" $B/a.apk; rm -rf $B
