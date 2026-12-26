#!/bin/bash
# With <n> more apps: the main thread's time when the list arrives, five cold starts; then an app updated, three times
# while Broady is shown and three while it is hidden: reads of the list and Broady's processor ticks (10 ms) in 12 s.
. "$(dirname "$0")/lib.sh"; N=$1
device; install_broady; set_ui advanced=false lang=en
retry adb install -r "$SWEEP/bare/apps$N/bare.apk" >/dev/null
P0=$(retry adb shell pm list packages calendar | tr -d '\r' | sed -n 's/^package:\(com\.\(google\.\)\{0,1\}android\.calendar\)$/\1/p' | head -1)
retry adb shell cp "$(retry adb shell pm path "$P0" | tr -d '\r' | sed -n '1s/^package://p')" /data/local/tmp/c.apk; sleep 6
ticks() { retry adb shell cat "/proc/$1/stat" | tr -d '\r' | awk -F') ' '{split($2, a, " "); print a[12] + a[13]}'; }
quiet() { # wait until Broady has read nothing for 4 s
    for _ in $(seq 1 10); do mark_log; sleep 4; since_mark Broady:I | grep -q 'app list' || return 0; done; }
for r in 1 2 3 4 5; do for b in before after; do
    swap_build $b; ready; mark_log; fresh; sleep 6
    since_mark Broady:I | grep -oE 'apps changed, us: [0-9]+' | head -1 | sed "s/^/$b $r: /" | tee -a "$OUT/changes.txt"
done; done
update() { # update <build> <shown|hidden> <round>
    local p a b2; quiet; p=$(pid_of $PKG); mark_log; a=$(ticks "$p")
    retry adb shell pm install -r /data/local/tmp/c.apk >/dev/null; sleep 12; b2=$(ticks "$p")
    since_mark Broady:I > "$OUT/log-$1-$2-$3.txt"
    echo "$1 $2 $3: ticks $((b2 - a)); $(grep -oE 'app list: read.*|apps changed.*' "$OUT/log-$1-$2-$3.txt" | tr '\n' ';')" | tee -a "$OUT/changes.txt"; }
for b in before after; do
    swap_build $b; ready; fresh; sleep 8
    for r in 1 2 3; do update $b shown $r; done
    adb shell am start -n com.android.settings/.Settings >/dev/null; sleep 4
    for r in 1 2 3; do update $b hidden $r; done
done
