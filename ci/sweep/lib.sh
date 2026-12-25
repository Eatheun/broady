# Shared by the memory sweep's scripts: the device as ci/perf.sh sets it, Broady installed the same way, and readings.
set -euo pipefail
PKG=io.github.eatheun.broady; ACT="$PKG/.HomeActivity"; SIM_PKG=net.osmand
SWEEP=$(dirname "$(readlink -f "${BASH_SOURCE[0]}")"); HERE=$(dirname "$SWEEP"); ROOT=$(dirname "$HERE")
OUT=${PERF_OUT:-$ROOT/perf-out}; mkdir -p "$OUT"
LAT=52.5163 LON=13.3777
APK=${APK:-$ROOT/build/broady.apk}
fail() { echo "FAILED: $*" >&2; exit 1; }
log() { echo "== $(date +%T) $*"; }
. "$HERE/applog.sh"
TMP=$(mktemp -d); trap 'keep_on_exit $?; rm -rf "$TMP"' EXIT
label() { python3 "$HERE/strkey.py" "$ROOT/res/values/strings.xml" "$1"; }
at() { python3 "$HERE/tapbytext.py" "$1" --exact --where; }          # where a control is, as "x y"
tap() { once "tap: $1" python3 "$HERE/tapbytext.py" "$1" --exact >/dev/null; sleep 1.5; }
pid_of() { retry adb shell "pidof $1 || true" | tr -d '\r' | awk '{print $1}'; }
geo() { retry adb emu geo fix "$1" "$2" 40 8 "${3:-0}" >/dev/null; }

device() { # device [w h dpi]
    adb wait-for-device
    for _ in $(seq 1 150); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 2; done
    retry adb root >/dev/null || true; adb wait-for-device
    [ "$(retry adb shell id -u | tr -d '\r')" = 0 ] || fail "adb is not root"
    [ "$(retry adb shell getprop dalvik.vm.heapsize | tr -d '\r')" = 576m ] || echo "note: heapsize is not 576m"
    retry adb shell "echo never > /sys/kernel/mm/transparent_hugepage/enabled"
    for s in window_animation_scale transition_animation_scale animator_duration_scale; do
        retry adb shell settings put global $s "${ANIM:-1}"; done
    retry adb shell settings put system accelerometer_rotation 0; retry adb shell settings put system user_rotation 0
    retry adb shell settings put system screen_off_timeout 2147483647; retry adb shell svc power stayon true
    retry adb shell wm size "${1:-1280}x${2:-720}"; retry adb shell wm density "${3:-160}"; sleep 3
}
install_broady() { # install_broady [compile filter]
    retry adb install -r "$APK" >/dev/null; retry adb shell pm clear $PKG >/dev/null
    retry adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION
    retry adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION
    retry adb shell appops set $PKG WRITE_SETTINGS allow
    retry adb shell cmd notification disallow_listener $PKG/$PKG.NotifListener
    [ "${1:-speed}" = none ] || adb shell cmd package compile -m "${1:-speed}" -f $PKG >/dev/null 2>&1 || true
    python3 "$HERE/maptiles.py" "$TMP/tiles" $LAT $LON >/dev/null
    printf '%s\n' '{"url": "tiles/{z}/{x}/{y}.png", "attribution": "Test tiles"}' > "$TMP/tiles.json"
    local d=/sdcard/Android/data/$PKG/files
    retry adb shell mkdir -p $d; retry adb push "$TMP/tiles" $d/ >/dev/null; retry adb push "$TMP/tiles.json" $d/tiles.json >/dev/null
    fresh
    for t in 1 2 3 4 5; do sleep 2; python3 "$HERE/tapbytext.py" "$(label action_done)" --exact >/dev/null 2>&1 && break; done
    sleep 2; fresh; geo $LON $LAT; sleep 5
    retry adb shell cmd notification allow_listener $PKG/$PKG.NotifListener; sleep 2
}
ready() { retry adb shell am force-stop $PKG; sleep 2; }
fresh() { start_app ready; }
set_ui() { # set_ui name=value...: Broady's ui preferences, written while it is stopped
    local d=/data/data/$PKG/shared_prefs kv lines=()
    for kv in "$@"; do case ${kv#*=} in
        true|false) lines+=("<boolean name=\"${kv%%=*}\" value=\"${kv#*=}\" />");;
        *) lines+=("<string name=\"${kv%%=*}\">${kv#*=}</string>");; esac; done
    retry adb shell am force-stop $PKG
    printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" "${lines[@]}" "</map>" > "$TMP/ui.xml"
    retry adb push "$TMP/ui.xml" /data/local/tmp/ui.xml >/dev/null
    retry adb shell "rm -f $d/ui.xml.bak; cat /data/local/tmp/ui.xml > $d/ui.xml; chown \$(stat -c %u:%g $d) $d/ui.xml; chmod 660 $d/ui.xml; restorecon $d/ui.xml"
}
# One settled reading of a process, as ci/perf.sh takes it, appended to readings.tsv; keeps meminfo and smaps.
sample() { # sample <label> [package]
    local l=$1 p=${2:-$PKG} pid now before= i
    for i in $(seq 1 10); do
        pid=$(pid_of "$p"); [ -n "$pid" ] || fail "$p is not running: $l"
        retry adb shell kill -USR1 "$pid"; sleep 4
        retry adb shell dumpsys meminfo -d "$p" > "$OUT/mem-$l.txt"
        now=$(awk '/^ *TOTAL:/ {print $2}' "$OUT/mem-$l.txt" | tail -1)
        if [ -n "$before" ] && [ $((now - before)) -le 300 ] && [ $((before - now)) -le 300 ]; then break; fi
        before=$now
    done
    retry adb shell cat "/proc/$pid/smaps" | gzip > "$OUT/smaps-$l.gz"
    retry adb shell dumpsys gfxinfo "$p" > "$OUT/gfx-$l.txt"
    python3 "$SWEEP/reading.py" "$l" "$OUT/mem-$l.txt" "$OUT/gfx-$l.txt" "$(counts "$pid" "$p")" | tee -a "$OUT/readings.tsv"
}
counts() { # counts <pid> <package>: threads, open files, registered receivers, content observers, location listeners
    local th fd rx ob
    th=$(retry adb shell "ls /proc/$1/task | wc -l" | tr -d '\r '); fd=$(retry adb shell "ls /proc/$1/fd | wc -l" | tr -d '\r ')
    rx=$(retry adb shell dumpsys activity broadcasts | sed '/Receiver Resolver Table/,$d' | grep -c "^  \* ReceiverList{.* $1 $2" || true)
    ob=$(retry adb shell dumpsys content | grep -c "pid=$1 " || true)
    echo "$th $fd $rx $ob"
}
javadump() { # javadump <label> [package]
    local f=/data/local/tmp/h.hprof a=-1 b
    retry adb shell "rm -f $f"; retry adb shell am dumpheap -g "${2:-$PKG}" $f
    for _ in $(seq 1 60); do sleep 1; b=$(adb shell "stat -c %s $f 2>/dev/null || echo 0" | tr -d '\r'); [ "$b" = "$a" ] && [ "$b" -gt 1000 ] && break; a=$b; done
    retry adb pull $f "$OUT/$1.hprof" >/dev/null; gzip -f "$OUT/$1.hprof"
}
threads() { local p; p=$(pid_of "${2:-$PKG}"); retry adb shell "for t in /proc/$p/task/*; do echo \$(cat \$t/comm)::\$(cut -d' ' -f14,15 \$t/stat | tail -1); done" > "$OUT/threads-$1.txt"; }
wide_tiles() { # The made-up tile over 48 by 28 places instead of 8 by 6, for a drive or a very large screen.
    python3 - "$TMP/tiles" <<'P'
import os, shutil, sys
z = os.path.join(sys.argv[1], "16"); xs = sorted(map(int, os.listdir(z))); ys = sorted(int(f[:-4]) for f in os.listdir(os.path.join(z, str(xs[0]))))
src = os.path.join(z, str(xs[0]), "%d.png" % ys[0]); data = open(src, "rb").read()
for x in range(xs[4] - 24, xs[4] + 24):
    os.makedirs(os.path.join(z, str(x)), exist_ok=True)
    for y in range(ys[3] - 14, ys[3] + 14): open(os.path.join(z, str(x), "%d.png" % y), "wb").write(data)
P
    retry adb push "$TMP/tiles" /sdcard/Android/data/$PKG/files/ >/dev/null
}
swap_build() { retry adb install -r "$ROOT/build/$1.apk" >/dev/null; adb shell cmd package compile -m speed -f $PKG >/dev/null 2>&1 || true; } # keeps the data
parked() { # parked <label> <seconds>: frames drawn, processor ticks and bytes read while nothing changes
    local p a b; p=$(pid_of $PKG); snap() { adb shell "dumpsys gfxinfo $PKG | grep 'Total frames'; cut -d' ' -f14,15 /proc/$p/stat; grep rchar /proc/$p/io" | tr -d '\r' | tr '\n' ' ' | sed 's/Total frames rendered: //; s/rchar: //'; }
    a=$(snap); sleep "$2"; b=$(snap); echo "$1 before: $a after: $b (frames user system bytes) over ${2}s" | tee -a "$OUT/parked.txt"
}
