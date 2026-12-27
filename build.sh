#!/bin/bash
# Build Broady without Gradle: aapt2 -> javac -> R8 -> zipalign -> apksigner.
# Use: ./build.sh            build only                     -> build/broady.apk
#        BROADY_DEBUG=1 ./build.sh
#                                   debug build: StrictMode reports disk and exec work on the main
#                                   thread (see DebugStrict below), and the size check in debug/ logs
#                                   whether Home keeps the car sizes; CI's screenshots jobs build this way.
#                                   A plain build is a release build: no StrictMode code and no size check.
#                                   Everything else is the same in both, the shrinking by R8 too.
#        ./build.sh install    build, install on the head unit over ADB, grant permissions, make it the default launcher
#        DEVICE=<unit-ip>:5555 ./build.sh install   when more than one ADB device is attached
#
# Signing: point BROADY_KEYSTORE at a keystore and BROADY_KEYSTORE_PASS_FILE at a file holding its password.
# With neither set, this script makes a throwaway development key under .keys/ so a build always works; that key
# is not a release key and must never be used to update an app other people installed.
set -euo pipefail
cd "$(dirname "$0")"

PKG=io.github.eatheun.broady
# The file version is the one place for both; docs/RELEASING.md says how the next one is set.
VERSION_NAME=${VERSION_NAME:-$(sed -n 's/^VERSION_NAME=//p' version)}
VERSION_CODE=${VERSION_CODE:-$(sed -n 's/^VERSION_CODE=//p' version)}
MODE=${1:-}

SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}
[ -d "$SDK" ] || { echo "Android SDK not found in $SDK (set ANDROID_HOME)." >&2; exit 1; }

# Newest installed build-tools and platform (can be overridden with BT=... and JAR=...)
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
mkdir -p build/kit build/sample build/classes build/dex build/gen

# The theme and the colours of the kit go in without their comments and the layouts without their descriptions, which are
# for whoever reads the source, the first two without their indentation and the layouts without theirs and their line
# breaks: about 1 KB smaller.
cp -R res build/res
for f in res/raw/*.css; do sed -e '/^ *\/\*.*\*\/ *$/d' -e '/^ *\/\*/,/\*\/ *$/d' -e 's/^ *//' "$f" > "build/$f"; done
for f in res/raw/*.json; do sed -e '/^ *"description":/d' -e 's/^ *//' "$f" | tr -d '\n' > "build/$f"; done
"$BT/aapt2" compile --dir build/res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$JAR" --manifest AndroidManifest.xml \
    --min-sdk-version 24 --target-sdk-version 29 --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" \
    --java build/gen --proguard build/manifest.pro build/res.zip
# Inside the APK only: every resource keeps its ID, but the files get short paths (res/drawable/ic_home.xml becomes
# res/3T.xml) and the names in the resource table, stored uncompressed, become one shared name. About 6 KB smaller.
# Broady looks up no resource by name or path, and its own views have no resource-ids; ci/ reads res/ from the source.
"$BT/aapt2" optimize --shorten-resource-paths --collapse-resource-names --deduplicate-entry-values \
    -o build/optimized.apk build/base.apk
mv build/optimized.apk build/base.apk

# The languages Settings offers: English from res/values, then every res/values-<language> with a strings.xml.
TAGS='"en"'
for f in res/values-*/strings.xml; do
    [ -f "$f" ] || continue
    tag=$(basename "$(dirname "$f")"); tag=${tag#values-}
    case $tag in
        b+*) tag=${tag#b+}; tag=${tag//+/-} ;;   # b+sr+Latn -> sr-Latn
        *) tag=${tag/-r/-} ;;                    # pt-rBR -> pt-BR
    esac
    TAGS="$TAGS, \"$tag\""
done
# A language file has its texts by name (core/Texts.java), and the APK has no names any more, so they go in here in the
# order of their numbers, which aapt2 gives without a gap. Not by reflection on R.string: with that class kept, the APK is
# 1.6 KB larger, and without it no text is found and nothing says so.
TEXTS=$(perl -ne '
    if (/ class string \{/ .. /^  \}/) { $name{hex $2} = $1 if / int (\w+)=(0x\w+);/ }
    END {
        my @ids = sort { $a <=> $b } keys %name;
        die "The texts have no numbers in a row in R.java.\n" unless @ids && $ids[-1] - $ids[0] == $#ids;
        print "    public static final int FIRST_TEXT = $ids[0];\n";
        print "    public static final String TEXTS = \"@name{@ids}\";";
    }' "build/gen/$(tr . / <<<"$PKG")/R.java")
# The list of the languages to download that this version of Broady comes with, for a start with no internet. Its
# signature is of the very bytes in the file, and those are what the text gives again as UTF-8.
LIST=$(perl -0777 -pe 's/([\\"])/\\$1/g; s/\n/\\n/g; s/\t/\\t/g' languages.list)
cat > "build/gen/$(tr . / <<<"$PKG")/Languages.java" <<EOF
package $PKG;

/** Made by build.sh from the strings.xml files in res/ and from languages.list. */
public final class Languages {
    public static final String[] TAGS = {$TAGS};
    /** The number of the first text in R.string, and the names of all of them in the order of their numbers. */
$TEXTS
    /** The signed list of the languages to download (core/LanguageDownloads.java). */
    public static final String LIST = "$LIST";
}
EOF

# StrictMode exists only in a debug build: build.sh generates DebugStrict with the real policy when
# BROADY_DEBUG=1 and a no-op when it is not set, so a release APK contains no StrictMode reference at all.
# The Home size check is the same: a debug build compiles debug/, and a release build a no-op HomeSizeCheck.
SOURCES=(src build/gen)
if [ "${BROADY_DEBUG:-0}" = "1" ]; then
    SOURCES+=(debug)
    cat > "build/gen/$(tr . / <<<"$PKG")/DebugStrict.java" <<EOF
package $PKG;

import android.os.StrictMode;
import android.util.Log;

/**
 * Made by build.sh for a debug build: disk and exec work on the main thread, logged so CI can fail on it. A getprop
 * run shows as a disk read of its output. Added to the policy Android set, so its checks and penalties stay, and only
 * builder calls that exist on Android 7.0 are used.
 */
public final class DebugStrict {
    private DebugStrict() { }

    public static void enable() {
        StrictMode.setThreadPolicy(new StrictMode.ThreadPolicy.Builder(StrictMode.getThreadPolicy())
                .detectDiskReads()
                .detectDiskWrites()
                .penaltyLog()
                .build());
        Log.i("Broady", "StrictMode enabled: disk and exec on the main thread are logged");
    }
}
EOF
else
    cat > "build/gen/$(tr . / <<<"$PKG")/DebugStrict.java" <<EOF
package $PKG;

/** Made by build.sh for a release build: no StrictMode in a release APK. */
public final class DebugStrict {
    private DebugStrict() { }

    public static void enable() { }
}
EOF
    mkdir -p "build/gen/$(tr . / <<<"$PKG")/ui"
    cat > "build/gen/$(tr . / <<<"$PKG")/ui/HomeSizeCheck.java" <<EOF
package $PKG.ui;

/** Made by build.sh for a release build: no size check in a release APK. */
public final class HomeSizeCheck {
    private HomeSizeCheck() { }

    public static void watch(android.view.View home) { }
}
EOF
fi

# compile <out> <class path> <folder>...
compile() {
    javac --release 8 -encoding UTF-8 -Xlint:-options -classpath "$2" -d "$1" $(find "${@:3}" -name '*.java')
}
# The kit first, with only Android beside it: a use of anything of Broady's in it stops the build here. Then a screen
# made of it that is not Broady's, which shows that it can be used elsewhere and does not go into the APK.
compile build/kit "$JAR" kit/src
compile build/sample "$JAR:build/kit" kit/sample
compile build/classes "$JAR:build/kit" "${SOURCES[@]}"
# R8, which comes with the build-tools, makes the dex: it leaves out what nothing uses, the R classes too, as javac has
# already written each resource's ID where the code names it, and simplifies the rest. shrink.pro has what it must keep.
# Any warning stops the build, and so does a rule that fits nothing. mapping.txt turns the lines of a stack trace back
# into those of the source; the same source gives the same file again.
java -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 --release --min-api 24 --lib "$JAR" --output build/dex \
    --map-diagnostics warning error --map-diagnostics:UnusedProguardKeepRuleDiagnostic info error \
    --pg-conf shrink.pro --pg-conf build/manifest.pro --pg-map-output build/mapping.txt \
    $(find build/kit build/classes -name '*.class')

cp build/base.apk build/unaligned.apk
# The date aapt2 gives the other files, so the same source gives the same APK at any time.
touch -t 198001010000 build/dex/classes.dex
(cd build/dex && zip -qX ../unaligned.apk classes.dex)
# -z recompresses every deflated entry with Zopfli: about 9 KB smaller than zip's and aapt2's own deflate, with
# the same files inside. apksigner pads the APK to whole 4 KB pages, so a few bytes can cost a whole page.
"$BT/zipalign" -f -p -z 4 build/unaligned.apk build/aligned.apk

# Signing key. A release build takes both paths from the environment; a plain build makes a development key.
# Back a release keystore up: without the same key a new APK cannot update an app that is already installed.
DEV_KEYS=.keys
DEV_KEYSTORE=$DEV_KEYS/broady-dev-keystore
DEV_PASS_FILE=$DEV_KEYS/broady-dev-keystore-pass
if [ -n "${BROADY_KEYSTORE:-}" ] || [ -n "${BROADY_KEYSTORE_PASS_FILE:-}" ]; then
    if [ -z "${BROADY_KEYSTORE:-}" ]; then
        echo "BROADY_KEYSTORE_PASS_FILE is set but BROADY_KEYSTORE is not. Set both, or neither for a development key." >&2
        exit 1
    fi
    if [ -z "${BROADY_KEYSTORE_PASS_FILE:-}" ]; then
        echo "BROADY_KEYSTORE is set but BROADY_KEYSTORE_PASS_FILE is not. Set both, or neither for a development key." >&2
        exit 1
    fi
    [ -f "$BROADY_KEYSTORE" ] || { echo "Keystore not found: $BROADY_KEYSTORE" >&2; exit 1; }
    [ -f "$BROADY_KEYSTORE_PASS_FILE" ] || { echo "Keystore password file not found: $BROADY_KEYSTORE_PASS_FILE" >&2; exit 1; }
    [ -s "$BROADY_KEYSTORE_PASS_FILE" ] || { echo "Keystore password file is empty: $BROADY_KEYSTORE_PASS_FILE" >&2; exit 1; }
    KS=$BROADY_KEYSTORE
    export KS_PASS=$(cat "$BROADY_KEYSTORE_PASS_FILE")
    echo "Signing with the release key named by BROADY_KEYSTORE."
else
    mkdir -p "$DEV_KEYS"
    chmod 700 "$DEV_KEYS"
    # A keystore without its password file can never be opened again, so the pair is made together.
    REPLACED=
    if [ -f "$DEV_KEYSTORE" ] && [ ! -s "$DEV_PASS_FILE" ]; then
        rm -f "$DEV_KEYSTORE"
        REPLACED=1
    fi
    if [ ! -s "$DEV_PASS_FILE" ]; then
        (umask 077; printf '%s' "$(openssl rand -base64 48 | tr -d '/+=\n' | cut -c1-32)" > "$DEV_PASS_FILE")
    fi
    [ -s "$DEV_PASS_FILE" ] || { echo "Development keystore password file is empty: $DEV_PASS_FILE" >&2; exit 1; }
    export KS_PASS=$(cat "$DEV_PASS_FILE")
    if [ ! -f "$DEV_KEYSTORE" ]; then
        (umask 077; keytool -genkeypair -keystore "$DEV_KEYSTORE" -storepass:env KS_PASS -keypass:env KS_PASS \
            -alias broady-dev -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Broady development" \
            >/dev/null 2>&1) || { echo "Could not create the development keystore at $DEV_KEYSTORE." >&2; exit 1; }
        if [ -n "$REPLACED" ]; then
            echo "The development keystore had no password file, so a new pair was made." >&2
        fi
    fi
    KS=$DEV_KEYSTORE
    echo "WARNING: $KS is a throwaway development key made by build.sh, not a release key." >&2
    echo "         An APK signed with it cannot update an app installed with the release key." >&2
    echo "         For a release set BROADY_KEYSTORE and BROADY_KEYSTORE_PASS_FILE." >&2
fi
# No v1 (JAR) signature: Android 7.0 (API 24), the oldest Broady runs on, checks the v2 and v3 schemes and
# ignores v1 when they are there, and the v1 files cost about 4 KB.
"$BT/apksigner" sign --ks "$KS" --ks-pass env:KS_PASS --key-pass env:KS_PASS --v1-signing-enabled false \
    --out build/broady.apk build/aligned.apk
unset KS_PASS
wc -c build/broady.apk   # not ls -l, which would name the account in a log

if [ "$MODE" = "install" ]; then
    ADB=(adb); [ -n "${DEVICE:-}" ] && ADB=(adb -s "$DEVICE")
    "${ADB[@]}" install -r build/broady.apk
    run() { "${ADB[@]}" shell "$@" || true; }
    run pm grant $PKG android.permission.ACCESS_FINE_LOCATION
    run pm grant $PKG android.permission.ACCESS_COARSE_LOCATION
    run appops set $PKG WRITE_SETTINGS allow
    run cmd notification allow_listener $PKG/$PKG.NotifListener
    # Ahead-of-time now: background dexopt waits for the device to be idle and charging, which a head unit almost never is
    run cmd package compile -m speed -f $PKG
    run cmd package set-home-activity $PKG/.HomeActivity
    # NWD firmware picks the launcher from this property (undo with: setprop persist.nwd.launcher.default com.android.launcher)
    run setprop persist.nwd.launcher.default $PKG
    run am start -a android.intent.action.MAIN -c android.intent.category.HOME
fi
