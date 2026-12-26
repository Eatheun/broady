#!/bin/bash
# What each widget costs while it is shown or hidden: CPU ticks and frames over 40 s, 3 times each, on the plain build.
. "$(dirname "$(readlink -f "$0")")/lib.sh"
boot "$ROOT/build/plain.apk"
adb shell cmd package compile -m speed -f $PKG >/dev/null 2>&1
S=40
ticks() { sh_ cat "/proc/$1/stat" | awk -F') ' '{split($2,a," "); print a[12]+a[13]}'; }
cost() { # cost <name> [command run at the start]
    local n=$1 k p q a b f; shift
    for k in 1 2 3; do
        [ $# -eq 0 ] || "$@"; sleep 3
        p=$(pid_now); q=$(sh_ pidof system_server); adb shell dumpsys gfxinfo $PKG reset >/dev/null
        a=$(ticks $p); b=$(ticks $q); sleep $S
        a=$(($(ticks $p) - a)); b=$(($(ticks $q) - b)); f=$(sh_ dumpsys gfxinfo $PKG | awk '/^Total frames rendered:/{print $4; exit}')
        echo "$n | run $k | app ticks $a | system_server ticks $b | frames $f" | tee -a "$OUT/costs.txt"
    done
}
play() { media --es title "Track" --es artist "Test Artist" --es art plain --el dur 3600000; }
pause() { media --es title "Track" --es artist "Test Artist" --es art plain --ei state 2; }
down() { nav --ez countdown true --es text "Turn left onto Example Street" --es sub "12 min · 8.4 km · ETA 09:12" --ei count 45; }
same() { nav --es title "300 m" --es text "Turn left onto Example Street" --es sub "12 min · 8.4 km · ETA 09:12" --ei count 45; }
quiet() { player --es op release; say_to net.osmand --es op navcancel --ei id 1; }
home() { ui layout=$1 theme=light lang=en speedUnit=kmh; open_ 15; quiet; }
sh_ settings put secure location_mode 0
home solid
cost "solid idle"; cost "solid paused" pause; cost "solid playing" play; quiet; cost "solid nav counting down" down; sleep 6; cost "solid nav same text" same; sleep 6; quiet
size 1024 600; home solid; cost "small solid playing, compact card" play; size 1280 720
home column; cost "column nav counting down" down; sleep 6; quiet
home solid; adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 5
cost "hidden idle"; cost "hidden playing" play; quiet; cost "hidden nav counting down" down; sleep 6; cost "hidden nav same text" same; quiet
log done
