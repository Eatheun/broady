#!/bin/bash
# With <n> more apps, before and after: a film of All Apps opening, a swipe, going Home, and an app updated on Home.
. "$(dirname "$0")/lib.sh"; N=$1
device; install_broady; set_ui advanced=false lang=en; retry adb install -r "$SWEEP/bare/apps$N/bare.apk" >/dev/null; sleep 6
for b in before after; do
    swap_build $b; ready; fresh; sleep 10; screencap "$OUT/$b-home.png"; A=$(at "$(label nav_apps)")
    adb shell "screenrecord --time-limit 14 --bit-rate 20000000 /data/local/tmp/$b.mp4" & F=$!; sleep 2
    # shellcheck disable=SC2086
    adb shell input tap $A; sleep 2; adb shell input swipe 1000 400 250 400 200; sleep 2
    H=$(at "$(label nav_home)"); adb shell input tap $H; sleep 2; adb shell input tap $A; sleep 2; wait $F
    adb pull /data/local/tmp/$b.mp4 "$OUT/$b.mp4" >/dev/null; screencap "$OUT/$b-apps.png"; adb shell input tap $H; sleep 1; screencap "$OUT/$b-back.png"
    adb shell "screenrecord --time-limit 10 --bit-rate 20000000 /data/local/tmp/$b-hide.mp4" & F=$!; sleep 1
    adb shell "am start -n com.android.settings/.Settings >/dev/null; sleep 3; am start -n $ACT >/dev/null"; wait $F
    adb pull /data/local/tmp/$b-hide.mp4 "$OUT/$b-hide.mp4" >/dev/null; screencap "$OUT/$b-shown-again.png"
done
