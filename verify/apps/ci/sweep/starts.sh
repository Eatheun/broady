#!/bin/bash
# Cold and hot starts, and a parked minute on Home, before and after in turn in one boot; the first round only warms up.
. "$(dirname "$0")/lib.sh"
device; install_broady; set_ui advanced=false lang=en
drawn() { local t; for _ in $(seq 1 60); do t=$(since_mark ActivityTaskManager:I | grep -F "Fully drawn $ACT" | tail -1) || true; [ -z "$t" ] || break; sleep 0.5; done; echo "${t##*: }"; }
for r in $(seq 0 10); do
    o="before after"; [ $((r % 2)) = 0 ] || o="after before"
    for b in $o; do
        swap_build $b; adb shell input keyevent KEYCODE_HOME; sleep 2; adb shell am force-stop $PKG; sleep 1
        retry adb shell 'sync; echo 3 > /proc/sys/vm/drop_caches'; sleep 1; mark_log; start_app true; c=$(drawn); sleep 5
        h=
        for _ in 1 2 3; do adb shell am start -n com.android.settings/.Settings >/dev/null; sleep 2
            h="$h $(adb shell am start -W -n $ACT | tr -d '\r' | sed -n 's/^TotalTime: //p')"; sleep 1; done
        [ $r = 0 ] || echo "$b $r cold ${c} hot$h" | tee -a "$OUT/starts.txt"
    done
done
echo "starts: done"
