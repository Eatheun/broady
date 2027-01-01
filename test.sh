#!/bin/bash
# Unit-test path without Gradle: javac -> java, only for the pure rule classes.
# Use: ./test.sh          download JUnit (pinned + checksummed) then run every test
#
# Test lives outside src/ so build.sh never compiles them into the APK.
set -euo pipefail
cd "$(dirname "$0")"

# Test libraries: pinned versions, SHA-256 checked, downloaded into test/lib (ignored by git, never part of the APK).
JUNIT_VER=4.13.2
HAMCREST_VER=1.3
JUNIT_SHA=8e495b634469d64fb8acfa3495a065cbacc8a0fff55ce1e31007be4c16dc57d3
HAMCREST_SHA=66fdef91e9739348df7a096aa384a5685f4e875584cce89386a7a47251c4d8e9
MAVEN=https://repo1.maven.org/maven2
LIB=test/lib
OUT=test/out

# The string checks first: they are fast, need no device, and fail on a missing or extra
# translation key or different placeholders. So are the checks that no colour is written in the code, that
# nothing more is made by hand that the kit has a part for, and that the code finds nothing by name, which R8
# could have left out of the APK. Last, the test of the tool that makes and checks the list of the languages.
python3 ci/check_strings.py
python3 ci/check_colours.py
python3 ci/check_kit.py
python3 ci/check_by_name.py
python3 test/language_list_test.py

mkdir -p "$LIB" "$OUT"

command -v sha256sum >/dev/null || { echo "sha256sum not found; it is needed to check the test libraries." >&2; exit 1; }

check() { # check <file> <sha256>
    echo "$2  $1" | sha256sum -c --status -- || { echo "Wrong SHA-256: $1" >&2; exit 1; }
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

# android.jar is only needed to compile: Weather imports Android classes, but the methods the tests call use none.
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
[ -f "${JAR:-}" ] || { echo "Android platform not found in $SDK/platforms (set ANDROID_HOME)." >&2; exit 1; }

SRC=src/io/github/eatheun/broady
KIT=kit/src/io/github/eatheun/kit
# Pure rule classes (no Android) plus Nav, whose icon and opener are Android types the tests leave null, Weather, of
# which the tests call only methods that use no Android, as of LocalAdb, Loc, which Weather names, and Prefs, which
# both open their preference files through.
rm -rf "$OUT"; mkdir -p "$OUT"
javac -encoding UTF-8 -classpath "$JAR:$LIB/junit-$JUNIT_VER.jar:$LIB/hamcrest-core-$HAMCREST_VER.jar" \
    -d "$OUT" "$SRC/core/NotifText.java" "$SRC/core/Nav.java" "$SRC/core/MediaProgress.java" "$SRC/core/MediaKeys.java" "$SRC/core/GpsSpeed.java" "$SRC/core/AppOrder.java" "$SRC/core/LabelWords.java" "$SRC/core/TilesCache.java" "$SRC/core/Sun.java" \
    debug/io/github/eatheun/broady/ui/CarSizes.java \
    "$SRC/core/FirstRun.java" "$SRC/core/GrantPages.java" "$SRC/core/Advanced.java" "$SRC/core/MapRules.java" "$SRC/core/TileSource.java" "$SRC/core/Fetch.java" "$SRC/core/Pause.java" "$SRC/core/TileImage.java" "$SRC/core/LanguageStore.java" "$SRC/core/LanguageList.java" "$SRC/core/LanguageDownloads.java" "$SRC/core/LanguageMatch.java" "$SRC/core/LanguageLetters.java" "$SRC/core/LanguageRow.java" "$SRC/core/LanguageShelf.java" "$SRC/core/NetworkTries.java" \
    "$SRC/units/LocalAdb.java" "$SRC/units/VolumeSteps.java" "$SRC/units/UnitChoice.java" "$SRC/units/UnitReport.java" "$SRC/units/GpsRepair.java" "$SRC/units/GpsShell.java" \
    "$SRC/ui/Json.java" "$SRC/ui/TextFile.java" "$SRC/ui/RuleFile.java" "$SRC/ui/ThemeFile.java" "$SRC/ui/Palette.java" "$SRC/ui/LayoutFile.java" "$SRC/ui/TextFit.java" "$SRC/ui/ScreenRoom.java" "$SRC/AppsRoom.java" "$SRC/SetupRoom.java" "$SRC/ui/TouchPause.java" \
    "$SRC/cards/custom/CardPermissions.java" "$SRC/cards/custom/CardFile.java" \
    "$SRC/cards/custom/CardCheck.java" "$SRC/cards/custom/CardFingerprint.java" \
    "$SRC/cards/custom/BridgeRules.java" "$SRC/cards/custom/Recovery.java" \
    "$SRC/cards/custom/CardStore.java" "$SRC/cards/custom/CardRequests.java" "$SRC/cards/custom/PageWatch.java" \
    "$SRC/arcade/ArcadeGame.java" "$SRC/arcade/Table.java" "$SRC/arcade/Session.java" "$SRC/arcade/TurnRow.java" \
    "$SRC/arcade/match3/Match3Board.java" "$SRC/arcade/breakout/BreakoutRules.java" "$SRC/arcade/tubes/TubeRules.java" \
    "$SRC/HomeCards.java" "$SRC/SettingsRoom.java" "$SRC/LanguageStepRoom.java" "$SRC/UnlockWait.java" "$SRC/StorageWait.java" "$SRC/cards/ShortcutSlots.java" "$SRC/cards/TurnBox.java" "$SRC/cards/GridRules.java" "$SRC/cards/MediaBox.java" "$SRC/cards/Dial.java" "$SRC/cards/ClockFormats.java" \
    "$SRC/core/Weather.java" "$SRC/core/Loc.java" "$SRC/core/Prefs.java" \
    "$KIT/Colours.java" "$KIT/Steps.java" "$KIT/TextFit.java" "$KIT/GridFit.java" $(find test kit/test -name '*.java')

TESTS=$(for dir in test kit/test; do (cd $dir && find . -name '*Test.java'); done | sed 's|^\./||; s|\.java$||; s|/|.|g')
[ -n "$TESTS" ] || { echo "no *Test classes found under test/ and kit/test/." >&2; exit 1; }
java -classpath "$OUT:$LIB/junit-$JUNIT_VER.jar:$LIB/hamcrest-core-$HAMCREST_VER.jar" \
    org.junit.runner.JUnitCore $TESTS
