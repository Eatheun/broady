#!/bin/bash
# Apps installed, updated and removed, and Broady hidden and shown, while the list is being read: it must end up right.
. "$(dirname "$0")/lib.sh"; N=$1
device; install_broady; swap_build after; ready; fresh; sleep 8
base=$(retry adb logcat -d -s Broady:I | grep -oE 'app list: read [0-9]+ of [0-9]+' | tail -1 | awk '{print $NF}'); echo "apps to start with: $base"
retry adb push "$SWEEP/bare/apps$N/bare.apk" /data/local/tmp/n.apk >/dev/null
ends() { # ends <count> <what>
    local got; for _ in $(seq 1 20); do got=$(retry adb logcat -d -s Broady:I | grep -oE 'app list: read [0-9]+ of [0-9]+' | tail -1 | awk '{print $NF}'); [ "$got" = "$1" ] && break; sleep 1; done
    echo "$2: $got apps, expected $1" | tee -a "$OUT/churn.txt"; [ "$got" = "$1" ] || fail "$2: the list ended with $got apps, not $1"; }
S="am start -n com.android.settings/.Settings"; B="am start -n $ACT"
for r in 1 2 3; do
    adb shell "pm install -r /data/local/tmp/n.apk; $S; $B" >/dev/null; ends $((base + N)) "round $r, installed, then hidden and shown at once"
    adb shell "pm uninstall org.example.apps$N; sleep 1.1; $S; pm install -r /data/local/tmp/n.apk; pm uninstall org.example.apps$N; $B; pm install -r /data/local/tmp/n.apk" >/dev/null; ends $((base + N)) "round $r, removed, installed and removed while hidden, installed as it is shown"
    adb shell "$S; pm uninstall org.example.apps$N; $B" >/dev/null; ends "$base" "round $r, removed while hidden"
done
crashed && fail "Broady crashed"; echo "churn: PASS"
