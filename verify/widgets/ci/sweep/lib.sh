# Shared by the widgets sweep's scripts.
set -uo pipefail
PKG=io.github.eatheun.broady
ACT="$PKG/.HomeActivity"
CI=$(dirname "$(dirname "$(readlink -f "${BASH_SOURCE[0]}")")")
ROOT=$(dirname "$CI")
OUT=$ROOT/sweep-out; mkdir -p "$OUT"
D=/data/data/$PKG/shared_prefs
LOOK=/sdcard/Android/data/$PKG/files
fail() { echo "FAILED: $*" >&2; exit 1; }
log() { echo "== $(date +%T) $*"; }
. "$CI/applog.sh"
trap 'keep_on_exit $?' EXIT
sh_() { adb shell "$@" | tr -d '\r'; }

boot() { # boot <broady apk>
    adb wait-for-device
    for _ in $(seq 1 150); do [ "$(sh_ getprop sys.boot_completed 2>/dev/null)" = 1 ] && break; sleep 2; done
    retry adb root >/dev/null; adb wait-for-device; sleep 2
    for s in window_animation_scale transition_animation_scale animator_duration_scale; do retry adb shell settings put global $s 0; done
    retry adb shell settings put system accelerometer_rotation 0
    retry adb shell settings put system user_rotation 0
    retry adb shell settings put global auto_time 0; retry adb shell settings put global auto_time_zone 0
    size 1280 720; retry adb shell wm density 160
    retry adb install -r "$1" >/dev/null || fail "install"
    retry adb install -r "$CI/sweep/build/nav.apk" >/dev/null || fail "install nav"
    retry adb install -r "$CI/sweep/build/player.apk" >/dev/null || fail "install player"
    TOUCH=$(sh_ pm path net.osmand | sed 's/package://')
    for p in $PKG com.example.player; do
        retry adb shell pm grant $p android.permission.ACCESS_FINE_LOCATION
    done
    retry adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION
    retry adb shell appops set $PKG WRITE_SETTINGS allow
    retry adb shell appops set com.example.player android:mock_location allow
    retry adb shell settings put secure location_mode 3
    retry adb shell am start-foreground-service -n com.example.player/net.osmand.Keep >/dev/null
    access on
    adb shell am start -W -n "$ACT" >/dev/null; sleep 12
    put_prefs firstrun '<boolean name="done" value="true" />'
}
size() { retry adb shell wm size "${1}x$2"; W=$1; H=$2; sleep 2; }
access() { if [ "$1" = on ]; then retry adb shell cmd notification allow_listener "$PKG/$PKG.NotifListener"
    else retry adb shell cmd notification disallow_listener "$PKG/$PKG.NotifListener"; fi; sleep 2; }
# Write one preferences file while Broady is stopped.
put_prefs() { # put_prefs <name> <xml inside map>
    adb shell am force-stop $PKG
    printf "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>%s</map>\n" "$2" > "/tmp/$1.xml"
    retry adb push "/tmp/$1.xml" "/data/local/tmp/$1.xml" >/dev/null
    retry adb shell "cat /data/local/tmp/$1.xml > $D/$1.xml; chown \$(stat -c %u:%g $D) $D/$1.xml; chmod 660 $D/$1.xml; restorecon $D/$1.xml"
}
ui() { # ui [name=value ...]: string prefs, or name=true/false
    local x= kv v; for kv in "$@"; do v=${kv#*=}; case $v in true|false) x+="<boolean name=\"${kv%%=*}\" value=\"$v\" />" ;; *) x+="<string name=\"${kv%%=*}\">$v</string>" ;; esac; done
    put_prefs ui "$x"
}
own_layout() { printf '%s' "$1" > /tmp/layout.json; adb shell mkdir -p $LOOK; retry adb push /tmp/layout.json $LOOK/layout.json >/dev/null; }
no_layout() { adb shell rm -f $LOOK/layout.json; }
open_() { adb shell am start -W -n "$ACT" >/dev/null 2>&1; sleep "${1:-7}"; }
restart() { adb shell am force-stop $PKG; sleep 1; open_; }
# Broadcasts to the stand-ins; every value is quoted for the device's shell.
say_to() { # say_to <package> <am extras...>
    local p=$1 a cmd; shift; cmd="am broadcast -f 0x10000020 -n $p/net.osmand.Probe"
    for a in "$@"; do cmd+=" '${a//\'/\'\\\'\'}'"; done
    adb shell "$cmd" >/dev/null || echo "broadcast failed: $*" >&2
}
nav() { say_to net.osmand --es op nav "$@"; }
media() { say_to com.example.player --es op media "$@"; }
player() { say_to com.example.player "$@"; }
fix() { say_to com.example.player --es op fix --ef kmh "$1" --el ms "${2:-600000}"; }
touch_() { adb shell "CLASSPATH=$TOUCH app_process /system/bin net.osmand.Touch $*"; }
at() { python3 "$CI/tapbytext.py" "$1" --exact --where; }
press() { python3 "$CI/tapbytext.py" "$@" || echo "MISSING $*"; }
N=0
snap() { # snap <name>
    N=$((N + 1)); adb exec-out screencap -p > "$OUT/$1.png"
    # Reading the texts waits for the screen to rest, which a playing track never lets it do.
    [ -n "${NOTEXT:-}" ] || python3 "$CI/sweep/texts.py" > "$OUT/$1.txt" 2>&1 || true
    if crashed >/dev/null 2>&1; then echo "CRASH seen at $1"; adb logcat -d -b crash > "$OUT/crash-$1.txt"; fi
}
sheet() { # sheet <out> <box> <cols> <glob prefix>
    local o=$1 b=$2 c=$3; shift 3; python3 "$CI/sweep/sheet.py" "$OUT/$o.png" "$b" "$c" $(for g in "$@"; do ls "$OUT"/$g*.png; done) || true
}
