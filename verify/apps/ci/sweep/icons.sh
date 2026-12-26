#!/bin/bash
# Memory with <n> more apps, three rounds, before and after in turn: Home, Home after every page of All Apps, hidden.
. "$(dirname "$0")/lib.sh"; N=$1
device; install_broady; set_ui advanced=false lang=en
[ "$N" = 0 ] || { retry adb install -r "$SWEEP/bare/apps$N/bare.apk" >/dev/null; sleep 6; }
for r in 1 2 3; do for b in before after; do
    swap_build $b; ready; fresh; sleep 15; sample "$b-home-$N-$r"; A=$(at "$(label nav_apps)")
    [ $r != 1 ] || screencap "$OUT/$b-home-$N.png"
    if [ "$N" != 300 ]; then
        # shellcheck disable=SC2086
        adb shell input tap $A; sleep 2; adb shell dumpsys gfxinfo $PKG reset >/dev/null
        for i in $(seq 1 $((N / 12 + 2))); do adb shell input swipe 1000 400 250 400 200; sleep 0.6; done
        adb shell dumpsys gfxinfo $PKG | grep -E "Total frames|Janky|percentile" | tr -d '\r' | tr '\n' ' ' | sed "s/^/$b $r: /" >> "$OUT/frames.txt"; echo >> "$OUT/frames.txt"
        tap "$(label nav_home)"; sleep 1; sample "$b-homeafter-$N-$r"
        [ $r != 1 ] || screencap "$OUT/$b-homeafter-$N.png"
    fi
    adb shell am start -n com.android.settings/.Settings >/dev/null; sleep 5; sample "$b-hidden-$N-$r"
done; done
cut -f1,2 "$OUT/readings.tsv"; cat "$OUT/frames.txt" 2>/dev/null || true
