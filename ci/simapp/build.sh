#!/bin/bash
# Build the test-only music and navigation simulator for ci/perf.sh.
# Use: bash ci/simapp/build.sh   -> ci/simapp/build/sim.apk
#
# No resources, so aapt2 link only, then javac and d8 as build.sh does.
# It is signed with a throwaway development key made in build/, never a
# release key, and the APK is installed only on the perf emulator.
# The package is net.osmand on purpose: Broady's navigation listener
# picks up that package, so the drive with music and navigation really
# exercises the navigation path. The simulator itself is one media
# session with large album art and a navigation notification a second.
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
javac --release 8 -classpath "$JAR" -d build/classes $(find src -name '*.java')
"$BT/d8" --release --min-api 26 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')
cp build/base.apk build/unaligned.apk
(cd build/dex && zip -q ../unaligned.apk classes.dex)
"$BT/zipalign" -f -p 4 build/unaligned.apk build/aligned.apk

# Throwaway development key in build/, made with its password together.
KS=build/sim-dev-keystore
PASS_FILE=build/sim-dev-keystore-pass
if [ ! -s "$PASS_FILE" ]; then
    (umask 077; printf '%s' "$(openssl rand -base64 48 | tr -d '/+=\n' | cut -c1-32)" > "$PASS_FILE")
fi
export KS_PASS=$(cat "$PASS_FILE")
if [ ! -f "$KS" ]; then
    (umask 077; keytool -genkeypair -keystore "$KS" -storepass:env KS_PASS -keypass:env KS_PASS \
        -alias sim-dev -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Broady sim development" \
        >/dev/null 2>&1) || { echo "Could not create the development keystore at $KS." >&2; exit 1; }
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass env:KS_PASS --key-pass env:KS_PASS \
    --out build/sim.apk build/aligned.apk
unset KS_PASS
ls -lh build/sim.apk
