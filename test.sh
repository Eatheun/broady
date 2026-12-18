#!/bin/bash
# Jalur unit test tanpa Gradle: javac -> java, hanya untuk kelas aturan yang murni.
# Pakai: ./test.sh          unduh JUnit (dipatok + dicek) lalu jalankan semua test
#
# Test lives outside src/ so build.sh never compiles them into the APK.
set -euo pipefail
cd "$(dirname "$0")"

# Pustaka test: versi dipatok, SHA-256 dicek, diunduh ke test/lib (diabaikan git, tidak pernah masuk APK).
JUNIT_VER=4.13.2
HAMCREST_VER=1.3
JUNIT_SHA=8e495b634469d64fb8acfa3495a065cbacc8a0fff55ce1e31007be4c16dc57d3
HAMCREST_SHA=66fdef91e9739348df7a096aa384a5685f4e875584cce89386a7a47251c4d8e9
MAVEN=https://repo1.maven.org/maven2
LIB=test/lib
OUT=test/out

mkdir -p "$LIB" "$OUT"

command -v sha256sum >/dev/null || { echo "sha256sum tidak ditemukan; dibutuhkan untuk memeriksa pustaka test." >&2; exit 1; }

check() { # check <file> <sha256>
    echo "$2  $1" | sha256sum -c --status -- || { echo "SHA-256 salah: $1" >&2; exit 1; }
}

fetch() { # fetch <url> <file> <sha256>
    local url=$1 file=$2 sha=$3
    if [ -f "$file" ]; then check "$file" "$sha"; return; fi
    curl -fsSL "$url" -o "$file.part"
    check "$file.part" "$sha"
    mv "$file.part" "$file"
}

fetch "$MAVEN/junit/junit/$JUNIT_VER/junit-$JUNIT_VER.jar" "$LIB/junit-$JUNIT_VER.jar" "$JUNIT_SHA"
fetch "$MAVEN/org/hamcrest/hamcrest-core/$HAMCREST_VER/hamcrest-core-$HAMCREST_VER.jar" \
    "$LIB/hamcrest-core-$HAMCREST_VER.jar" "$HAMCREST_SHA"

# android.jar hanya untuk compile: Weather masih mengimpor kelas Android walau kind()/desc() murni.
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}
JAR=${JAR:-}
if [ -z "$JAR" ]; then
    best=0
    for f in "$SDK"/platforms/android-*/android.jar; do
        [ -f "$f" ] || continue
        n=$(basename "$(dirname "$f")"); n=${n#android-}
        case $n in (*[!0-9]*) continue ;; esac
        if [ "$n" -gt "$best" ]; then best=$n; JAR=$f; fi
    done
fi
[ -f "${JAR:-}" ] || { echo "platform Android tidak ditemukan di $SDK/platforms (atur ANDROID_HOME)." >&2; exit 1; }

SRC=src/com/goldendash/launcher
# Kelas aturan murni (tanpa Android) plus Weather, yang kind()/desc()-nya murni walau kelasnya lain.
rm -rf "$OUT"; mkdir -p "$OUT"
javac -encoding UTF-8 -classpath "$JAR:$LIB/junit-$JUNIT_VER.jar:$LIB/hamcrest-core-$HAMCREST_VER.jar" \
    -d "$OUT" "$SRC/NotifText.java" "$SRC/GpsSpeed.java" "$SRC/TilesCache.java" \
    "$SRC/VolumeSteps.java" "$SRC/Weather.java" $(find test -name '*.java')

TESTS=$(cd test && find . -name '*Test.java' | sed 's|^\./||; s|\.java$||; s|/|.|g')
[ -n "$TESTS" ] || { echo "tidak ada kelas *Test di test/." >&2; exit 1; }
java -classpath "$OUT:$LIB/junit-$JUNIT_VER.jar:$LIB/hamcrest-core-$HAMCREST_VER.jar" \
    org.junit.runner.JUnitCore $TESTS
