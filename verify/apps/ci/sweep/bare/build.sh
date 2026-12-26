#!/bin/bash
# Build the control for the memory sweep: an app with one activity and Broady's theme, and optionally N launcher
# entries (LAUNCHERS=n) that stand in for n installed apps. Signed with a throwaway key, for the emulator only.
set -euo pipefail
cd "$(dirname "$0")"
SDK=$ANDROID_HOME
OUT=${OUT:-build}; N=${LAUNCHERS:-0}; NAME=${NAME:-org.example.bare}
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/gen" "$OUT/res/values" "$OUT/res/drawable" "$OUT/res/drawable-xxxhdpi"
cp ../../../res/values/styles.xml "$OUT/res/values/"
cp ../../../res/drawable/ic_*.xml "$OUT/res/drawable/"
python3 - "$OUT" "$N" "$NAME" <<'P'
import random, struct, sys, zlib
out, n, name = sys.argv[1], int(sys.argv[2]), sys.argv[3]
alias = ""
def png(path, seed):
    # 192 px, like a real launcher icon: a coloured shape with a gradient, so the PNG is not trivially small.
    r = random.Random(seed); a = [r.randrange(256) for _ in range(6)]
    rows = b""
    for y in range(192):
        rows += b"\0" + bytes(v for x in range(192) for v in (
            (a[0] + x * a[3] // 192) % 256, (a[1] + y * a[4] // 192) % 256, (a[2] + (x ^ y)) % 256,
            255 if (x - 96) ** 2 + (y - 96) ** 2 < 92 ** 2 else 0))
    c = lambda k, d: struct.pack(">I", len(d)) + k + d + struct.pack(">I", zlib.crc32(k + d))
    open(path, "wb").write(b"\x89PNG\r\n\x1a\n" + c(b"IHDR", struct.pack(">IIBBBBB", 192, 192, 8, 6, 0, 0, 0))
                           + c(b"IDAT", zlib.compress(rows, 9)) + c(b"IEND", b""))
for i in range(n):
    png("%s/res/drawable-xxxhdpi/app%d.png" % (out, i), i)
    alias += ('<activity-alias android:name=".A%d" android:targetActivity=".Bare" android:exported="true" android:label="Demo %03d"'
              ' android:icon="@drawable/app%d"><intent-filter><action android:name="android.intent.action.MAIN"/>'
              '<category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity-alias>\n' % (i, i, i))
open(out + "/AndroidManifest.xml", "w").write('''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="%s">
<application android:label="Bare" android:theme="@style/Broady" android:hardwareAccelerated="true">
<activity android:name="org.example.bare.Bare" android:exported="true" android:launchMode="singleTask"/>
%s</application></manifest>''' % (name, alias.replace('".Bare"', '"org.example.bare.Bare"')))
P
"$BT/aapt2" compile --dir "$OUT/res" -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$JAR" --manifest "$OUT/AndroidManifest.xml" --min-sdk-version 24 \
    --target-sdk-version 29 --java "$OUT/gen" --custom-package org.example.bare "$OUT/res.zip"
javac --release 8 -g:none -Xlint:-options -encoding UTF-8 -classpath "$JAR" -d "$OUT/classes" $(find src "$OUT/gen" -name '*.java')
"$BT/d8" --release --min-api 24 --lib "$JAR" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
cp "$OUT/base.apk" "$OUT/un.apk"; (cd "$OUT/dex" && zip -q ../un.apk classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/un.apk" "$OUT/al.apk"
export KS_PASS=sweep-throwaway
keytool -genkeypair -keystore "$OUT/ks" -storepass:env KS_PASS -keypass:env KS_PASS -alias k -keyalg RSA -keysize 2048 \
    -validity 100 -dname "CN=sweep" >/dev/null 2>&1
"$BT/apksigner" sign --ks "$OUT/ks" --ks-pass env:KS_PASS --out "$OUT/bare.apk" "$OUT/al.apk"
