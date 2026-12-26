#!/bin/bash
# The same drive with each build in turn, three rounds in one boot. Use: ab.sh <news|state|large|unseen> <folder of variants.sh>
. "$(dirname "$(readlink -f "$0")")/lib.sh"
CI=$ROOT/ci
SECS=${SECS:-40}
setup
install_broady "$2/base.apk"
retry adb shell "echo sweep > /sys/power/wake_lock"
sleep 20
use() { halt; retry adb install -r "$2/$1.apk" >/dev/null || fail "could not install $1"; adb shell cmd package compile -m speed -f "$PKG" >/dev/null 2>&1 || true; }
if [ "$1" = large ]; then prefs '<string name="textSize">large</string>'; fi
if [ "$1" = unseen ]; then sim; stop_feed; running; sleep 6; for k in nav_home nav_settings; do AT[$k]=$(where "$k"); done; fi
feed drive
for r in 1 2 3; do
    log "round $r"
    case $1 in
        news) for v in base all; do use "$v" "$2"; running; sim nav media; sleep 10; measure "news-$v" "$r"; screencap "$OUT/news-$v-$r.png"; done ;;
        state) for v in base all; do use "$v" "$2"; running; sim nav media state; sleep 10; measure "state-$v" "$r"; done ;;
        large) for v in base all; do use "$v" "$2"; running; sim nav media; sleep 10; measure "large-$v" "$r"; screencap "$OUT/large-$v-$r.png"; done ;;
        unseen) for v in base all; do
            use "$v" "$2"; running; sim nav media state; sleep 8
            press nav_settings; sleep 4; measure "settings-$v" "$r"; press nav_home
            adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 8; measure "hidden-$v" "$r"
        done ;;
    esac
done
python3 "$HERE/cpu_table.py" "$OUT/raw" | tee "$OUT/ab-$1.txt"
