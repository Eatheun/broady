#!/bin/bash
# Build the test-only music and navigation simulator for ci/perf.sh and ci/screenshots.sh, and the touches of ci/drawer.sh.
# Use: bash ci/simapp/build.sh   -> ci/simapp/build/sim.apk and ci/simapp/build/entries.apk
#
# No resources, so aapt2 link only, then javac and d8 as build.sh does.
# It is signed with a throwaway development key made fresh in build/ on
# every build, never a release key, and the APK is installed only on the
# CI emulators (each script uninstalls an earlier copy first).
# The package is net.osmand on purpose: Broady's navigation listener
# picks up that package, so the drive with music and navigation really
# exercises the navigation path. The simulator itself is one media
# session with large album art and a navigation notification a second,
# a receiver that changes the emulator's language, one that takes one step
# of a player or a navigation app at a time, a small window, and a double tap.
# Touch is no part of it: a tool for ci/drawer.sh that the shell runs from the APK.
# entries.apk is 24 launcher entries with no code behind them, which fill a third page of All Apps for one check of
# ci/drawer.sh. It is an APK of its own, so that no other check sees them.
set -euo pipefail
cd "$(dirname "$0")"

SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}
[ -d "$SDK" ] || { echo "Android SDK not found in $SDK (set ANDROID_HOME)." >&2; exit 1; }

if [ -z "${BT:-}" ]; then
    BT=$(ls -d "$SDK"/build-tools/*/ 2>/dev/null | tail -1); BT=${BT%/}
fi
if [ -z "${JAR:-}" ]; then
    best=0
    for f in "$SDK"/platforms/android-*/android.jar; do
        [ -f "$f" ] || continue
        n=$(basename "$(dirname "$f")"); n=${n#android-}
        case $n in (*[!0-9]*) continue ;; esac
        if [ "$n" -gt "$best" ]; then best=$n; JAR=$f; fi
    done
fi
[ -x "$BT/aapt2" ] || { echo "build-tools not found in $SDK/build-tools." >&2; exit 1; }
[ -f "${JAR:-}" ] || { echo "Android platform not found in $SDK/platforms." >&2; exit 1; }

rm -rf build
mkdir -p build/classes build/dex
"$BT/aapt2" link -o build/base.apk -I "$JAR" --manifest AndroidManifest.xml \
    --min-sdk-version 26 --target-sdk-version 29
javac --release 8 -encoding UTF-8 -classpath "$JAR" -d build/classes $(find src -name '*.java')
"$BT/d8" --release --min-api 26 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')
cp build/base.apk build/unaligned.apk
(cd build/dex && zip -q ../unaligned.apk classes.dex)
"$BT/zipalign" -f -p 4 build/unaligned.apk build/aligned.apk

{
    echo '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="broady.ci.entries">'
    echo '<application android:label="Entries" android:hasCode="false">'
    for i in $(seq -w 1 24); do
        echo "<activity android:name=\".Extra$i\" android:label=\"Extra $i\"><intent-filter>"
        echo '<action android:name="android.intent.action.MAIN" />'
        echo '<category android:name="android.intent.category.LAUNCHER" /></intent-filter></activity>'
    done
    echo '</application></manifest>'
} > build/entries.xml
"$BT/aapt2" link -o build/entries-base.apk -I "$JAR" --manifest build/entries.xml \
    --min-sdk-version 26 --target-sdk-version 29
"$BT/zipalign" -f -p 4 build/entries-base.apk build/entries-aligned.apk

# Throwaway development key, made with its password on every build.
KS=build/sim-dev-keystore
KS_PASS=$(openssl rand -base64 48 | tr -d '/+=\n' | cut -c1-32)
export KS_PASS
(umask 077; keytool -genkeypair -keystore "$KS" -storepass:env KS_PASS -keypass:env KS_PASS \
    -alias sim-dev -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Broady sim development" \
    >/dev/null 2>&1) || { echo "Could not create the development keystore at $KS." >&2; exit 1; }
"$BT/apksigner" sign --ks "$KS" --ks-pass env:KS_PASS --key-pass env:KS_PASS \
    --out build/sim.apk build/aligned.apk
"$BT/apksigner" sign --ks "$KS" --ks-pass env:KS_PASS --key-pass env:KS_PASS \
    --out build/entries.apk build/entries-aligned.apk
unset KS_PASS
ls -lh build/sim.apk build/entries.apk
