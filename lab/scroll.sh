#!/bin/bash
# Scratch, never merged: Settings scrolled for 20 s with and without the layer, in turn, 4 rounds in one boot.
set -euo pipefail
PKG=io.github.eatheun.broady; ACT="$PKG/.HomeActivity"; HERE=$PWD/ci; OUT=$PWD/perf-out; mkdir -p "$OUT"
fail() { echo "FAILED: $*" >&2; exit 1; }
. "$HERE/applog.sh"
label() { python3 "$HERE/strkey.py" res/values/strings.xml "$1"; }
adb wait-for-device; adb root >/dev/null; sleep 2; adb wait-for-device
adb shell wm size 1280x720; adb shell wm density 160
adb install -r pack/new.apk >/dev/null
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION
adb shell am start -W -n "$ACT" >/dev/null; sleep 8
python3 "$HERE/tapbytext.py" "$(label action_done)" --exact; sleep 1
python3 "$HERE/tapbytext.py" "$(label nav_settings)" --exact; sleep 2
python3 "$HERE/tapbytext.py" "$(label settings_advanced_title), $(label toggle_on)" --exact; sleep 2
SETTINGS=$(python3 "$HERE/tapbytext.py" "$(label nav_settings)" --exact --where)
ticks() { adb shell "cat /proc/\$(pidof $PKG)/stat" | sed 's/.*) //' | awk '{print $12 + $13}'; }
gfx_kb() { adb shell dumpsys meminfo $PKG | awk '/TOTAL:|TOTAL /{print $2; exit}'; }
for r in 1 2 3 4; do
    case $r in 1|3) order="flat new" ;; *) order="new flat" ;; esac
    for v in $order; do
        adb install -r pack/$v.apk >/dev/null
        adb shell cmd package compile -m speed -f $PKG >/dev/null 2>&1
        adb shell am force-stop $PKG; adb shell am start -W -n "$ACT" >/dev/null; sleep 7
        adb shell input tap $SETTINGS; sleep 3
        adb shell dumpsys gfxinfo $PKG reset >/dev/null
        a=$(ticks)
        adb shell 'for i in 1 2 3 4 5 6 7 8 9 10; do input swipe 640 600 640 250 200; sleep 0.6; input swipe 640 250 640 600 200; sleep 0.6; done'
        b=$(ticks)
        adb shell dumpsys gfxinfo $PKG > "$OUT/$v-$r.gfx"
        echo "SCROLL $v round $r ticks $((b - a)) $(grep -E 'Total frames|Janky frames|50th|90th|95th' "$OUT/$v-$r.gfx" | head -5 | tr -d '\r' | tr '\n' ';') pss after $(gfx_kb)"
    done
done | tee "$OUT/scroll.txt"
