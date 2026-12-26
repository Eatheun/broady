#!/bin/bash
# Settings scrolled for 16 s with each build in turn, 6 rounds after one to warm up, in one boot, then a picture after a scroll.
. "$(dirname "$(readlink -f "$0")")/lib.sh"
setup; install_broady "$1/base.apk"; running; sleep 6; AT[nav_settings]=$(where nav_settings)
ticks() { adb shell "cat /proc/\$(pidof $PKG)/stat" | sed 's/.*) //' | awk '{print $12 + $13}'; }
for r in 0 1 2 3 4 5 6; do
    case $((r % 3)) in 0) order="base all flat" ;; 1) order="all flat base" ;; *) order="flat base all" ;; esac
    for v in $order; do
        halt; retry adb install -r "$1/$v.apk" >/dev/null; adb shell cmd package compile -m speed -f $PKG >/dev/null 2>&1 || true
        running; sleep 5; press nav_settings; sleep 2; adb shell dumpsys gfxinfo $PKG reset >/dev/null; a=$(ticks)
        adb shell 'for i in 1 2 3 4 5 6 7 8 9 10; do input swipe 640 600 640 250 200; sleep 0.6; input swipe 640 250 640 600 200; sleep 0.6; done'
        b=$(ticks); adb shell dumpsys gfxinfo $PKG > "$OUT/scroll-$v-$r.gfx"
        echo "SCROLL $v round $r ticks $((b - a)) $(grep -E 'Total frames|Janky frames|50th|90th|95th' "$OUT/scroll-$v-$r.gfx" | head -5 | tr -d '\r' | tr '\n' ';')"
        [ "$r" != 1 ] || screencap "$OUT/scroll-$v.png"
    done
done | tee "$OUT/scroll.txt"
