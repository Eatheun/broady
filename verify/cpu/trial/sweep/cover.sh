#!/bin/bash
# Driving, with a window of Android's own over part of Broady: what the speedometer says. Each kind twice, and again after.
. "$(dirname "$(readlink -f "$0")")/lib.sh"
setup
install_broady "$ROOT/build/broady.apk"
feed drive; sim nav media; running; sleep 20
for r in 1 2 3; do
    for k in chooser volume; do
        screencap "$OUT/$k-$r-before.png"
        case $k in
            chooser) adb shell input keyevent KEYCODE_HOME ;;
            volume) adb shell am start -a android.settings.panel.action.VOLUME ;;
        esac
        sleep 8
        screencap "$OUT/$k-$r-covered.png"
        adb shell dumpsys activity activities | grep -E "mResumedActivity|Run #|state=" | head -12 > "$OUT/$k-$r.txt"
        adb shell dumpsys location | grep -E "gps $PKG|UpdateRecord\[gps" | head -4 >> "$OUT/$k-$r.txt" || true
        adb shell input keyevent KEYCODE_BACK; sleep 6
    done
done
screencap "$OUT/after.png"
