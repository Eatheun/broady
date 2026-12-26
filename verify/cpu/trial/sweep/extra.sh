#!/bin/bash
# Other settings: no tile source (as Broady ships), Dock, Column, large text, and the app list read again when a
# package changes, shown and hidden. REPS runs of each in one boot, then one method trace of each setting.
. "$(dirname "$(readlink -f "$0")")/lib.sh"
REPS=${REPS:-3}
setup
install_broady "$ROOT/build/broady.apk"
LOOK="/sdcard/Android/data/$PKG/files"
log "settling"; sleep 45
set_to() { # set_to <setting>: Broady stopped, then started with it
    halt
    retry adb shell "test ! -e $LOOK/off.json || mv $LOOK/off.json $LOOK/tiles.json"
    case $1 in
        notiles) retry adb shell mv "$LOOK/tiles.json" "$LOOK/off.json"; prefs ;;
        dock|column) prefs "<string name=\"layout\">$1</string>" ;;
        large) prefs '<string name="textSize">large</string>' ;;
        *) prefs ;;
    esac
    running
}
change() { # a package changes: Android's own Calendar is switched off and on
    adb shell pm disable-user --user 0 com.google.android.calendar >/dev/null 2>&1 || adb shell pm disable-user --user 0 com.android.calendar >/dev/null 2>&1 || true
    sleep 8
    adb shell pm enable com.google.android.calendar >/dev/null 2>&1 || adb shell pm enable com.android.calendar >/dev/null 2>&1 || true
    sleep 8
}
quiet() { sleep 17; }
feed drive
for r in $(seq 1 "$REPS"); do
    log "round $r"
    for s in solid notiles dock column large; do
        set_to "$s"; sim nav media; sleep 12; measure "home_mn-$s" "$r"
        [ "$r" != 1 ] || screencap "$OUT/home_mn-$s.png"
    done
    set_to solid; sim; stop_feed; sleep 8
    measure reload_shown "$r" change; measure reload_shown-quiet "$r" quiet
    adb shell input keyevent KEYCODE_HOME; sleep 5
    measure reload_hidden "$r" change; measure reload_hidden-quiet "$r" quiet
    feed drive
done
mkdir -p "$OUT/profile"
for s in notiles dock column large; do
    set_to "$s"; sim nav media; sleep 8
    adb shell am profile start --streaming "$PKG" "/data/local/tmp/$s.trace"; sleep 12; adb shell am profile stop "$PKG"; sleep 4
    adb pull "/data/local/tmp/$s.trace" "$TMP/$s.trace" >/dev/null
    python3 "$HERE/trace_counts.py" "$TMP/$s.trace" "$s" > "$OUT/profile/$s.counts.txt" || true
    adb shell dumpsys activity "$ACT" > "$OUT/profile/tree-$s.txt" || true
done
python3 "$HERE/cpu_table.py" "$OUT/raw" | tee "$OUT/extra.txt"
