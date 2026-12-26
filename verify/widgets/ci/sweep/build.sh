#!/bin/bash
# Build the sweep's stand-in app twice: net.osmand for navigation, com.example.player for music and positions.
set -euo pipefail
cd "$(dirname "$0")"
rm -rf build; mkdir -p build/classes build/dex
javac --release 8 -encoding UTF-8 -classpath "$JAR" -d build/classes src/net/osmand/*.java
"$BT/d8" --release --min-api 26 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')
keytool -genkeypair -keystore build/ks -storepass throwaway1 -keypass throwaway1 -alias k -keyalg RSA -keysize 2048 \
    -validity 1000 -dname "CN=Sweep" >/dev/null 2>&1
one() { # one <package> <label> <out>
    sed "s|@LABEL@|$2|" AndroidManifest.xml > build/AndroidManifest.xml
    "$BT/aapt2" link -o build/u.apk -I "$JAR" --manifest build/AndroidManifest.xml --rename-manifest-package "$1" \
        --min-sdk-version 26 --target-sdk-version 29
    (cd build/dex && zip -q ../u.apk classes.dex)
    "$BT/zipalign" -f -p 4 build/u.apk "build/$3"
    "$BT/apksigner" sign --ks build/ks --ks-pass pass:throwaway1 "build/$3"
}
one net.osmand "Example Maps" nav.apk
one com.example.player "Example Music and Podcasts" player.apk
ls -l build/*.apk
