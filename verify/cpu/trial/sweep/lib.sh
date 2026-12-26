# Shared by the CPU sweep's scripts: emulator set up as ci/perf.sh does, with a big folder of made-up tiles, no
# network, and the feeds. Throwaway: never merged.
set -euo pipefail
PKG=io.github.eatheun.broady
ACT="$PKG/.HomeActivity"
SIM_PKG=net.osmand
HERE=$(dirname "$(readlink -f "$0")")
ROOT=$(dirname "$(dirname "$HERE")")
CI=$ROOT/ci
OUT=${PERF_OUT:-$ROOT/perf-out}
LISTENER="$PKG/$PKG.NotifListener"
DATA="/data/data/$PKG/shared_prefs"
LAT0=52.5163 LON0=13.3777
SECS=${SECS:-40}
mkdir -p "$OUT/raw"
TMP=$(mktemp -d)
fail() { echo "FAILED: $*" >&2; exit 1; }
log() { echo "== $(date +%T) $*"; }
label() { python3 "$CI/strkey.py" "$ROOT/res/values/strings.xml" "$1"; }
. "$CI/applog.sh"
FEED=
stop_feed() { if [ -n "$FEED" ]; then kill "$FEED" 2>/dev/null || true; wait "$FEED" 2>/dev/null || true; fi; FEED=; }
trap 'keep_on_exit $?; stop_feed' EXIT
# A fix a second: parked, jittering under a pixel, or 100 km/h north-east and back again every 60 s.
feed() { # feed <parked|drive>
    stop_feed
    python3 "$HERE/feed.py" "$1" "$LAT0" "$LON0" &
    FEED=$!
}
sim() { # sim [nav] [media] [state]: only these; none stops it
    adb shell am force-stop "$SIM_PKG" >/dev/null || true
    [ $# -gt 0 ] || return 0
    local x=; for a in "$@"; do x="$x --ez $a true"; done
    retry adb shell "am start-foreground-service -n $SIM_PKG/.Sim $x" >/dev/null || fail "could not start the simulator"
}
write_prefs() { # write_prefs <file name> <line>...
    local name=$1; shift
    printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" "$@" "</map>" > "$TMP/$name"
    retry adb push "$TMP/$name" "/sdcard/$name" >/dev/null
    retry adb shell "mkdir -p $DATA; cat /sdcard/$name > $DATA/$name && chown -R \$(stat -c %u:%g /data/data/$PKG) $DATA && chmod 771 $DATA && chmod 660 $DATA/$name && restorecon -R $DATA" || fail "could not write $name"
}
prefs() { # prefs [extra ui line ...]: a known state, the arcade on, weather fresh so that nothing asks the network
    write_prefs ui.xml '<boolean name="advanced" value="true" />' '<boolean name="arcade" value="true" />' '<string name="lang">en</string>' "$@"
    write_prefs firstrun.xml '<boolean name="done" value="true" />' '<int name="had" value="0" />'
    write_prefs weather.xml "$(python3 "$HERE/weather.py" "$LAT0" "$LON0")"
}
tap() { once "tap: $1" python3 "$CI/tapbytext.py" "$1" --exact; sleep 1; }
stopped() { # Broady stopped, and kept so: with its listener allowed Android would start it again
    retry adb shell cmd notification disallow_listener "$LISTENER" >/dev/null
    retry adb shell am force-stop "$PKG" >/dev/null
    adb shell input keyevent KEYCODE_HOME
}
halt() { retry adb shell am force-stop "$PKG" >/dev/null; }
running() { # Broady fresh on Home, with notification access
    halt
    retry adb shell cmd notification allow_listener "$LISTENER" >/dev/null
    start_app true
    sleep 2
}
# Where things are, found once while nothing on screen moves: uiautomator waits for a still screen, which Home is not
# while the car drives with music and navigation.
declare -A AT
where() { python3 "$CI/tapbytext.py" "$(label "$1")" --exact --where || fail "no $1 on screen"; }
places() {
    sim; stop_feed; running; sleep 6
    local k g
    for k in nav_home nav_apps nav_settings nav_arcade; do AT[$k]=$(where "$k"); done
    press nav_arcade
    for g in match3 breakout tubes; do AT[$g]=$(where "${g}_name"); done
    for g in match3 breakout tubes; do
        press "$g"
        [ -n "${AT[arcade_all]:-}" ] || AT[arcade_all]=$(where arcade_all)
        case $g in
            match3) AT[m1]=$(field_at match3 450 500); AT[m2]=$(field_at match3 550 500) ;;
            breakout) AT[b1]=$(field_at breakout 300 900); AT[b2]=$(field_at breakout 600 900) ;;
        esac
        press arcade_all
    done
    press nav_home
}
press() { # shellcheck disable=SC2086
    once "tap $1" adb shell input tap ${AT[$1]}; sleep 2; }
field_at() { # field_at <game> <x> <y> in thousandths
    python3 "$HERE/field.py" "$CI" "$(label "$1_name")" "$2" "$3"
}
host_ticks() { python3 "$HERE/host.py"; }
# Measure a window of $SECS seconds; with a command, that runs meanwhile.
measure() { # measure <scenario> <rep> [command...]
    local f="$OUT/raw/$1.$2" h0; shift 2
    adb shell dumpsys gfxinfo "$PKG" reset >/dev/null 2>&1 || true
    sleep 1
    adb shell sh /data/local/tmp/snap.sh > "$f.before"
    h0=$(host_ticks)
    if [ $# -gt 0 ]; then "$@"; else sleep "$SECS"; fi
    echo "$h0 $(host_ticks)" > "$f.host"
    adb shell sh /data/local/tmp/snap.sh > "$f.after"
    adb shell dumpsys gfxinfo "$PKG" > "$f.gfx" 2>/dev/null || true
}
setup() {
    adb wait-for-device
    for _ in $(seq 1 150); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" != 1 ] || break; sleep 2; done
    [ "$(retry adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 ] || fail "not an emulator"
    retry adb root >/dev/null || true; adb wait-for-device
    [ "$(retry adb shell id -u | tr -d '\r')" = 0 ] || fail "not root"
    retry adb shell "echo never > /sys/kernel/mm/transparent_hugepage/enabled"
    adb shell svc wifi disable || true; adb shell svc data disable || true
    retry adb shell settings put system accelerometer_rotation 0
    retry adb shell settings put system user_rotation 0
    retry adb shell settings put system screen_off_timeout 1800000
    retry adb shell wm size 1280x720; retry adb shell wm density 160
    retry adb push "$HERE/snap.sh" /data/local/tmp/snap.sh >/dev/null
    bash "$CI/simapp/build.sh" >/dev/null || fail "the simapp build failed"
    retry adb install -r "$CI/simapp/build/sim.apk" >/dev/null
}
install_broady() { # install_broady <apk>
    adb uninstall "$PKG" >/dev/null 2>&1 || true
    retry adb install -r "$1" >/dev/null || fail "could not install $1"
    retry adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION
    retry adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION
    retry adb shell appops set "$PKG" WRITE_SETTINGS allow
    adb shell cmd package compile -m speed -f "$PKG" >/dev/null 2>&1 || true
    if [ ! -e "$TMP/tiles.tar" ]; then
        python3 "$CI/maptiles.py" "$TMP/one" "$LAT0" "$LON0" >/dev/null
        python3 "$HERE/tiles.py" "$TMP" "$LAT0" "$LON0"
        printf '%s\n' '{"url": "tiles/{z}/{x}/{y}.png", "attribution": "Test tiles"}' > "$TMP/tiles.json"
        retry adb push "$TMP/tiles.tar" /data/local/tmp/tiles.tar >/dev/null
    fi
    local look="/sdcard/Android/data/$PKG/files"
    retry adb shell "mkdir -p $look && cd $look && tar xf /data/local/tmp/tiles.tar"
    retry adb push "$TMP/tiles.json" "$look/tiles.json" >/dev/null
    prefs
}
swipes() { # swipes <x0> <y0> <x1> <y1>: there and back, about one a second
    local end=$(($(date +%s) + SECS))
    while [ "$(date +%s)" -lt "$end" ]; do adb shell "input swipe $1 $2 $3 $4 200; sleep 0.7; input swipe $3 $4 $1 $2 200; sleep 0.7"; done
}
taps() { local end=$(($(date +%s) + SECS)); while [ "$(date +%s)" -lt "$end" ]; do adb shell "input tap $1; sleep 1.5; input tap $2; sleep 1.5"; done; }
