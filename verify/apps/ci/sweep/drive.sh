#!/bin/bash
# A drive over fresh tiles, before and after in turn, then Android's memory warnings with Home in front.
. "$(dirname "$0")/lib.sh"
device; install_broady; wide_tiles; set_ui advanced=false lang=en
for r in 1 2 3; do for b in before after; do
    swap_build $b; ready; geo $LON $LAT; fresh; sleep 15; sample drive-$b-start-$r
    for i in $(seq 1 60); do adb emu geo fix "$(awk -v i=$i -v a=$LON 'BEGIN{printf "%.6f", a - 0.1 + i * 0.0033}')" $LAT 40 8 54 >/dev/null; sleep 0.8; done
    sleep 3; sample drive-$b-end-$r; parked drive-$b-$r 10
    for t in RUNNING_LOW RUNNING_CRITICAL; do adb shell am send-trim-memory $PKG $t; sleep 3; sample trim-$b-$t-$r; done
done; done
echo "drive: done"
