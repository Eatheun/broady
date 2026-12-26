#!/bin/bash
# Large screens whose map needs many tiles, before and after in turn, parked at four places within a tile.
. "$(dirname "$0")/lib.sh"
device; install_broady; wide_tiles; set_ui advanced=false lang=en
for r in 1 2 3; do for dpi in 160 120; do for b in before after; do
    swap_build $b; ready; retry adb shell wm size 2160x1600; retry adb shell wm density $dpi; sleep 3; geo $LON $LAT; fresh; sleep 12
    for o in 0 0.0014 0.0028 0.0041; do geo "$(awk -v a=$LON -v o=$o 'BEGIN{printf "%.6f",a+o}')" "$(awk -v a=$LAT -v o=$o 'BEGIN{printf "%.6f",a+o*0.6}')"; sleep 8; parked $b-$dpi-$o-$r 10; done
    sample thrash-$b-$dpi-$r; [ $r -gt 1 ] || screencap "$OUT/thrash-$b-$dpi.png"
done; done; done
echo "thrash: done"
