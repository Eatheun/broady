# Shared by the two sweep jobs. Every step goes on when one fails: this measures, it does not judge.
PKG=io.github.eatheun.broady; ACT=$PKG/.HomeActivity; D=/data/data/$PKG; FILES=/sdcard/Android/data/$PKG/files; LAT=52.5163; LON=13.3777
OUT=$PWD/perf-out; mkdir -p "$OUT"; T=$(mktemp -d); R=$OUT/results.txt
say() { echo "[$(date +%T)] $*" | tee -a "$R"; }
sh_() { timeout 60 adb shell "$@" 2>&1 | tr -d '\r'; }
shot() { timeout 30 adb exec-out screencap -p > "$OUT/$1.png"; }
stop() { sh_ am force-stop $PKG; sleep 1; }
mark() { M="mk$(date +%s%N)"; sh_ "logcat -G 8M; log -t Sweep $M" >/dev/null; sleep 1; }
since() { # the lines after the mark; says so when the mark itself cannot be read, so nothing read is never taken for nothing logged
    timeout 40 adb logcat -d -b main -b system -b crash Sweep:I "$@" 2>/dev/null | tr -d '\r' > "$T/log"
    grep -q "$M" "$T/log" || { echo "MARK LOST" | tee -a "$R" >&2; return; }
    sed "1,/$M/d" "$T/log"; }
fix() { timeout 10 adb emu geo fix "$2" "$1" 40 8 "${3:-0}" >/dev/null; }
pid() { sh_ "pidof $PKG" | awk '{print $1}'; }
ticks() { sh_ cat "/proc/$1/stat" | awk -F') ' '{split($2,a," "); print a[12]+a[13]}'; }
pref() { # pref <file> <xml inside map>: written as Broady would have saved it, while it is stopped
    printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map>%s</map>\n' "$2" > "$T/$1.xml"
    adb push "$T/$1.xml" "$D/shared_prefs/$1.xml" >/dev/null; own "$D/shared_prefs/$1.xml"; }
own() { sh_ "chown -R $(sh_ stat -c %u:%g $D/shared_prefs) $1; restorecon -R $1"; }
UI='<boolean name="advanced" value="true" /><boolean name="arcade" value="true" />'
clean() { stop; sh_ "rm -rf $FILES/*"; pref ui "$UI"; pref firstrun '<boolean name="done" value="true" /><int name="had" value="0" />'; pref cards '<string name="crashes"></string>'; }
start() { sh_ am start -W -n $ACT >/dev/null; sleep "${1:-6}"; }
crashes() { since AndroidRuntime:E '*:S' | grep -A3 "Process: $PKG" | grep -vE '^--|Process:' | sed 's/.*AndroidRuntime: //' | head -2 | tr '\n' ' '; }
drawn() { for _ in $(seq 60); do l=$(since ActivityTaskManager:I '*:S' | grep -o "Fully drawn $ACT: .*" | tail -1); [ -n "$l" ] && { echo "${l##*: }"; return; }; sleep 1; done; echo "not drawn in 60 s"; }
adb wait-for-device; for _ in $(seq 100); do [ "$(sh_ getprop sys.boot_completed)" = 1 ] && break; sleep 2; done
adb root >/dev/null; sleep 2; adb wait-for-device
sh_ settings put system accelerometer_rotation 0; sh_ settings put system user_rotation 0; sh_ wm size 1280x720; sh_ wm density 160
sh_ setprop log.tag.BroadyMap DEBUG
adb install -r build/broady.apk; for p in FINE COARSE; do sh_ pm grant $PKG android.permission.ACCESS_${p}_LOCATION; done
start 8; stop; sh_ mkdir -p $FILES
say "heap $(sh_ getprop dalvik.vm.heapsize), memory $(sh_ grep MemTotal /proc/meminfo)"
mark; sh_ log -t Broady selftest; sleep 1; say "log reading works: $(since Broady:I '*:S' | grep -c selftest) (1 expected)"
