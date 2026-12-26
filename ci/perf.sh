#!/bin/bash
# Performance measurements for Broady on an Android 10 (API 29) emulator
# at 1280x720, 160 dpi, with CPU drawing (SwiftShader). Shell and adb only.
#
# Use: bash ci/perf.sh
#   Builds the APK first when build/broady.apk is missing, installs it,
#   clears its data, puts made-up map tiles in Broady's folder, closes
#   the first-run card that the first start shows, primes Home once with
#   a GPS fix, then measures, in order:
#     cold start      median of 8 times to Home after force-stop and a
#                     cache drop, each one a COLD launch: from the launch
#                     to the first frame that draws Home, from the "Fully
#                     drawn" line Android logs when Broady reports that
#                     frame (reportFullyDrawn). `am start -W` TotalTime
#                     ends at the window's first frame, which on a cold
#                     start is the plain backdrop shown while Home's files
#                     load. When `am start -W` fails, that whole start is
#                     made again, here and in every phase below, twice at
#                     most over the run.
#                     Taken before notification access is allowed:
#                     Home starts without it, so Media.start neither
#                     watches media sessions nor scans notifications
#     hot start       median of 5 starts from Settings, each one a HOT
#                     launch
#     memory on Home  TOTAL PSS after 90 s on Home, collected and settled
#                     (below), and the view count
#     memory hidden   TOTAL PSS after 60 s behind Settings, collected and
#                     settled, and what Broady logs that it let go of as
#                     it was hidden, which must include map tiles
#     the arcade      TOTAL PSS, collected and settled, with the arcade
#                     switched on but not opened, with its list up, with
#                     each game open and back on Home. Leaving must bring
#                     back the view count of a Home it was left for
#                     before, so no view of a game is kept
#     parked          frames over 60 s on Home with a GPS fix a second
#                     that jitters by under a pixel, as a parked car's
#                     does: all of Broady's frames, and the map's own,
#                     which LiveMap logs while the log.tag.BroadyMap
#                     property is DEBUG
#     drive           janky frames over a 60 s scripted drive
#                     (`adb emu geo fix` once a second), after 20 s on Home
#     drive + music   the same drive with ci/simapp running: a playing
#                     media session with large album art and a navigation
#                     notification every second; CPU ticks per minute of
#                     Broady and of system_server over that drive
#     APK size        build/broady.apk
#   Raw dumpsys output is kept in $PERF_OUT (perf-out/ by default), and
#   Android's log too when the run fails or Android itself goes down;
#   ci/applog.sh names the files.
#   One line per metric is printed at the end. Memory on Home and
#   hidden, the view count, the map's frames while parked and APK size
#   are checked against their budgets in ci/perf-budgets; cold and hot
#   start, memory in the arcade, all frames while parked, janky frames
#   and the CPU ticks are printed as report-only, with no budget. The
#   script exits non-zero when a checked value is over budget, when a
#   measurement cannot be taken at all, when memory does not settle, when
#   Broady lets go of no map tiles as it is hidden, or when leaving the
#   arcade keeps a view.
#
# Every run starts from the same state: Broady's data is cleared after
# install, so no saved fix, weather or settings carry over from an
# earlier run, and Home gets a GPS fix at the drive's start point before
# the cold starts. Broady ships no map tile source; as the screenshot run
# does, perf.sh puts made-up tiles from ci/maptiles.py around the start
# point in Broady's folder and names them in tiles.json, so Home's map has
# tiles in memory and the hidden phase lets go of them. Nothing is
# downloaded. The header of ci/perf-budgets names the runs that set the
# budgets and the margin each budget adds to them, and says why the
# timing metrics are report-only.
#
# Memory is read in one fixed state, so that one build reads the same on
# every run:
#   - The kernel's transparent huge pages are off. With them, one byte
#     touched in a large mapping makes 2 MB of it resident when the kernel
#     has 2 MB free in one piece, and 4 KB when it has not, so the reading
#     followed how the emulator's memory lay: 2 to 16 MB of Broady's
#     memory was in huge pages, by the run.
#   - The emulator has 4 GB of memory. With its default 2 GB it swaps, and
#     how much of what Broady shares with other apps is swapped out
#     differs by the run.
#   - Broady collects its garbage before each reading, and the reading
#     counts once two in a row agree. Reading the app list at the start,
#     and an app again when Android reports that it changed, leaves icon
#     pictures behind that count until they are collected.
# So a budget holds what Broady keeps, not garbage on its way out.
#
# The harness runs only on the emulator and checks that it is one before
# it changes anything: the drive needs `adb emu geo fix`, and the screen
# size, density, animation and huge page settings it sets are left as
# they are.
# Numbers for the K2401 head unit need a different setup, not this script.
#
# The emulator must already be running, on an image that allows
# `adb root` (google_apis, for the cache drop, the log property and the huge
# pages), with 4 GB of memory (`-memory 4096`), CPU drawing
# (`-gpu swiftshader_indirect`), and the stock launcher as the default Home: with Broady as Home, the
# HOME key starts it again and no start is cold. Point adb at it with
# ANDROID_SERIAL, as the evidence runs did (emulator-5580); without it,
# adb uses its default device, which is what CI's emulator runner sets
# up. ci/simapp is a test-only simulator, built by this script when
# ci/simapp/build/sim.apk is missing, installed for the drive and
# uninstalled after it; it is never part of the APK.
set -euo pipefail

PKG=io.github.eatheun.broady
ACT="$PKG/.HomeActivity"
SIM_PKG=net.osmand
WANT_W=1280
WANT_H=720
DPI=160
COLD_RUNS=8
HOT_RUNS=5
IDLE_SECONDS=90
HIDDEN_SECONDS=60
# Two memory readings in a row this close, in KB, are settled; at most this many are taken.
SETTLED_KB=300
SETTLE_READINGS=12
# A 4 GB emulator reports a little less than 4 GB, in KB.
MIN_RAM_KB=3800000
PARKED_SECONDS=60
DRIVE_SECONDS=60
WARM_SECONDS=20
START_LAT=52.5163
START_LON=13.3777

HERE=$(dirname "$(readlink -f "$0")")
ROOT=$(dirname "$HERE")
OUT=${PERF_OUT:-$ROOT/perf-out}
BUDGETS_FILE=$HERE/perf-budgets
APK=$ROOT/build/broady.apk
SIM_APK=$HERE/simapp/build/sim.apk
mkdir -p "$OUT"

fail() { echo "FAILED: $*" >&2; exit 1; }
log() { echo "== $*"; }

# ---------- budgets ----------
declare -A BUDGETS
[ -f "$BUDGETS_FILE" ] || fail "the budgets file is missing: $BUDGETS_FILE"
while IFS='=' read -r key value || [ -n "$key" ]; do
    case "$key" in ''|'#'*) continue ;; esac
    case "$value" in ''|*[!0-9.]*|*.*.*) fail "bad budget line in $BUDGETS_FILE: $key=$value" ;; esac
    BUDGETS[$key]=$value
done < "$BUDGETS_FILE"
# Enforced metrics fail the run when over budget. The timing metrics are
# report-only: on GitHub's runners the emulator is too slow and noisy for
# a timing budget to hold.
ENFORCED=(mem_home_mb mem_hidden_mb views map_frames_parked apk_kb)
REPORT_ONLY=(cold_start_ms hot_start_ms mem_arcade_unopened_mb mem_arcade_list_mb mem_arcade_match3_mb mem_arcade_breakout_mb mem_arcade_tubes_mb mem_arcade_left_mb parked_frames_per_min janky_drive_pct janky_drive_music_nav_pct cpu_app_ticks_per_min cpu_system_server_ticks_per_min)
for metric in "${ENFORCED[@]}"; do
    [ -n "${BUDGETS[$metric]:-}" ] || fail "no budget for $metric in $BUDGETS_FILE"
done

declare -A RESULTS
record() { RESULTS[$1]=$2; }

# Median of the numbers in a file, rounded to a whole number.
median() {
    sort -n "$1" | awk '{a[NR]=$1} END {
        if (NR == 0) exit 1
        m = (NR % 2) ? a[(NR + 1) / 2] : (a[NR / 2] + a[NR / 2 + 1]) / 2
        printf "%d\n", m + 0.5
    }'
}

# TOTAL PSS in KB from a dumpsys meminfo dump.
mem_total_kb() {
    local kb
    kb=$(grep -E '^[[:space:]]*TOTAL:' "$1" | awk '{print $2}' | tail -1)
    [ -n "$kb" ] || fail "no TOTAL PSS in $1"
    echo "$kb"
}

views_count() {
    local n
    n=$(grep -E '^[[:space:]]*Views:' "$1" | awk '{print $2}' | head -1)
    [ -n "$n" ] || fail "no view count in $1"
    echo "$n"
}

# All frames rendered, from a dumpsys gfxinfo dump; 0 is a count too.
frames_total() {
    local total
    total=$(awk '/^Total frames rendered:/ {print $4; exit}' "$1")
    case "$total" in ''|*[!0-9]*) fail "no frame count in $1" ;; esac
    echo "$total"
}

# Janky frames as a percentage, from the frame counts in a dumpsys gfxinfo dump.
janky_pct() {
    local total janky
    total=$(awk '/^Total frames rendered:/ {print $4; exit}' "$1")
    janky=$(awk '/^Janky frames:/ {print $3; exit}' "$1")
    [ -n "${total:-}" ] && [ -n "${janky:-}" ] || fail "no frame counts in $1"
    [ "$total" -gt 0 ] || fail "no frames rendered in $1"
    awk -v j="$janky" -v t="$total" 'BEGIN { printf "%.1f", 100 * j / t }'
}

# CPU ticks (utime + stime, in clock ticks) of one process, from /proc/<pid>/stat, or empty when
# it is not running: after the comm in parentheses, utime is the 12th field and stime the 13th.
cpu_ticks() { # cpu_ticks <pid>
    retry adb shell cat "/proc/$1/stat" | tr -d '\r' | awk -F') ' '{split($2, a, " "); print a[12] + a[13]}' || true
}

# First pid of a process name, or empty when it is not running.
pid_of() {
    retry adb shell "pidof $1 || true" | tr -d '\r' | awk '{print $1}' || fail "could not ask for the process of $1"
}

# Ticks per minute from two samples taken <seconds> apart.
cpu_ticks_per_min() { # cpu_ticks_per_min <ticks before> <ticks after> <seconds>
    awk -v b="$1" -v a="$2" -v s="$3" 'BEGIN { printf "%d", (a - b) * 60 / s + 0.5 }'
}

# Decimal MB or KB from a KB or byte count, as in the measured numbers.
decimal() {
    case "$1" in ''|*[!0-9]*) fail "not a whole count: '$1'" ;; esac
    awk -v v="$1" -v d="$2" 'BEGIN { printf "%.1f", v / d }'
}

# Milliseconds from a duration as Android's TimeUtils.formatDuration writes it: +612ms, +1s234ms, +1m2s3ms.
duration_ms() { # duration_ms <duration>
    printf '%s\n' "$1" | awk '{
        s = $0; sub(/^\+/, "", s); total = 0
        while (match(s, /^[0-9]+(ms|d|h|m|s)/)) {
            tok = substr(s, 1, RLENGTH); s = substr(s, RLENGTH + 1); n = tok + 0
            if (tok ~ /ms$/) total += n
            else if (tok ~ /s$/) total += n * 1000
            else if (tok ~ /m$/) total += n * 60000
            else if (tok ~ /h$/) total += n * 3600000
            else total += n * 86400000
        }
        if (s != "") exit 1
        print total
    }'
}

# mark_log and since_mark: each phase reads only what was logged since its own start.
. "$HERE/applog.sh"
trap 'keep_on_exit $?' EXIT

# A dumpsys meminfo dump of Broady, collected and settled: SIGUSR1 makes Android's runtime collect garbage, and the
# dump is taken again until two in a row agree.
settled_meminfo() { # settled_meminfo <out file> <where Broady is>
    local pid now before=
    for _ in $(seq 1 "$SETTLE_READINGS"); do
        pid=$(pid_of "$PKG")
        [ -n "$pid" ] || fail "Broady is not running $2"
        retry adb shell kill -USR1 "$pid" >/dev/null || fail "could not make Broady collect its garbage $2"
        sleep 5
        retry adb shell dumpsys meminfo "$PKG" > "$1" || fail "dumpsys meminfo failed $2"
        now=$(mem_total_kb "$1")
        echo "memory $2: $now KB" >> "$OUT/meminfo-readings.txt"
        if [ -n "$before" ] && [ $((now - before)) -le "$SETTLED_KB" ] && [ $((before - now)) -le "$SETTLED_KB" ]; then
            return 0
        fi
        before=$now
    done
    fail "Broady's memory $2 did not settle within $SETTLED_KB KB in $SETTLE_READINGS readings, last $now KB"
}

# The time from the launch to the first frame that draws Home, from the "Fully drawn" line Android logs when
# Broady calls reportFullyDrawn, since the mark put in the log before the launch.
drawn_ms() {
    local lines line=
    for _ in $(seq 1 30); do
        lines=$(since_mark ActivityTaskManager:I ActivityManager:I) || fail "could not read the log after a cold start"
        line=$(grep -F "Fully drawn $ACT: " <<<"$lines" | tail -1) || true
        [ -z "$line" ] || break
        sleep 1
    done
    [ -n "$line" ] || fail "Android logged no 'Fully drawn' line for $ACT within 30 s: Home was not drawn"
    duration_ms "${line##*Fully drawn $ACT: }" || fail "could not read the time in: $line"
}

# Before a cold start: Broady stopped and the page cache dropped.
ready_cold() {
    adb shell input keyevent KEYCODE_HOME >/dev/null || true
    sleep 3
    stop_app
    retry adb shell 'sync; echo 3 > /proc/sys/vm/drop_caches' >/dev/null || fail "could not drop the page cache"
    sleep 1
    mark_log
}

# Before a hot start: Broady behind Settings, with its window gone. Android 10 takes the window away only once Settings is
# idle, which on a busy emulator can be after the 3 s. A start before that finds Home still visible, so there is nothing to
# wait for, and `am start -W` says TotalTime 0, as in https://github.com/Eatheun/broady/actions/runs/51988029672.
ready_hot() {
    local dump
    retry adb shell am start -n com.android.settings/.Settings >/dev/null || fail "could not open Settings"
    sleep 3
    for _ in $(seq 1 30); do
        dump=$(retry adb shell dumpsys activity activities) || fail "could not read whether Home is still visible"
        # nowVisible is what `am start -W` goes by.
        if awk -v act=" $ACT " '/\* Hist #/ { home = index($0, act) } home && /nowVisible=false/ { gone = 1 } END { exit !gone }' <<<"$dump"; then
            return 0
        fi
        sleep 1
    done
    fail "Home is still visible to Android 30 s after Settings covered it"
}

# Start Broady, check that the launch was of the expected kind, and keep its time: to the first
# frame that draws Home for a COLD launch, and `am start -W` TotalTime for a HOT one, where Home
# is already built. A launch of the wrong kind or no Home drawn fails the run.
start_timed() { # start_timed <COLD|HOT> <out file>
    local state t
    if [ "$1" = COLD ]; then start_app ready_cold; else start_app ready_hot; fi
    state=$(printf '%s\n' "$AM_SAID" | awk -F': ' '/^LaunchState:/ {print $2; exit}')
    [ "$state" = "$1" ] ||
        fail "expected a $1 launch, am start -W reported '${state:-no LaunchState}' (COLD needs Broady's process gone before the launch, HOT needs Home still alive behind Settings)"
    if [ "$1" = COLD ]; then
        t=$(drawn_ms) || exit 1
    else
        t=$(printf '%s\n' "$AM_SAID" | awk -F': ' '/^TotalTime:/ {print $2; exit}')
    fi
    case "$t" in ''|0|*[!0-9]*) fail "no $1 start time, or 0: '$t'" ;; esac
    echo "$t" >> "$2"
}

# Force-stop Broady and confirm its process is gone, a few tries at most.
stop_app() {
    local pid=
    for _ in 1 2 3 4 5; do
        adb shell am force-stop "$PKG" >/dev/null || true
        sleep 1
        pid=$(pid_of "$PKG")
        if [ -z "$pid" ]; then return 0; fi
    done
    fail "Broady's process survived 5 force-stops (pid $pid): something starts it again, such as the HOME key when Broady is the default Home; make the stock launcher the default"
}

ready_fresh() {
    retry adb shell am force-stop "$PKG" >/dev/null || fail "could not stop Broady"
    sleep 2
}
fresh_start() { start_app ready_fresh; }

# `adb emu` talks to the emulator console on the host; there is no `emu`
# command on the device itself. The speed is in metres a second:
# 28 is about 100 km/h, and 0 is parked.
geo_fix() { # geo_fix <lon> <lat> [metres a second]
    retry adb emu geo fix "$1" "$2" 40 8 "${3:-28}" >/dev/null || fail "adb emu geo fix $1 $2 failed"
}

# A parked car: a fix a second at the start point that jitters by 0.5 m
# north and back, under a pixel of the map at zoom 16 (about 1.5 m there),
# as GPS does while the car stands still.
park() {
    local lat i
    for i in $(seq 1 "$PARKED_SECONDS"); do
        lat=$START_LAT
        [ $((i % 2)) -eq 0 ] || lat=$(awk -v a="$START_LAT" 'BEGIN { printf "%.6f", a + 0.000005 }')
        geo_fix "$START_LON" "$lat" 0
        sleep 1
    done
}

# One fix a second from the start point, about 100 km/h north-east, as
# the evidence runs did.
drive() {
    local lat=$START_LAT lon=$START_LON i
    for i in $(seq 1 "$DRIVE_SECONDS"); do
        lat=$(awk -v a="$lat" 'BEGIN { printf "%.6f", a + 0.00018 }')
        lon=$(awk -v a="$lon" 'BEGIN { printf "%.6f", a + 0.00030 }')
        geo_fix "$lon" "$lat"
        sleep 1
    done
}

# ---------- emulator ready ----------
log "waiting for the emulator"
adb wait-for-device
for _ in $(seq 1 150); do
    if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then break; fi
    sleep 2
done
[ "$(retry adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ] ||
    fail "the emulator did not finish booting"
[ "$(retry adb shell getprop ro.kernel.qemu | tr -d '\r')" = "1" ] ||
    fail "the device is not an emulator; ci/perf.sh runs only on the API 29 emulator"

retry adb root >/dev/null || true
adb wait-for-device
[ "$(retry adb shell id -u | tr -d '\r')" = "0" ] ||
    fail "adb is not root; the cache drop, the log property and the huge pages need an image that allows adb root"
ram_kb=$(retry adb shell cat /proc/meminfo | tr -d '\r' | awk '/^MemTotal:/ {print $2}')
[ "${ram_kb:-0}" -ge "$MIN_RAM_KB" ] ||
    fail "the emulator has ${ram_kb:-no known} KB of memory; it must have 4 GB (-memory 4096), or it swaps and the memory readings differ by the run"
# Before Broady starts: a page that is already huge stays so.
HUGE=/sys/kernel/mm/transparent_hugepage/enabled
retry adb shell "echo never > $HUGE" || fail "could not turn off transparent huge pages"
case "$(retry adb shell cat "$HUGE" | tr -d '\r')" in
    *"[never]"*) ;;
    *) fail "transparent huge pages are still on" ;;
esac
# LiveMap reads this once, as Broady starts: from then on it logs each frame the map draws.
retry adb shell setprop log.tag.BroadyMap DEBUG || fail "could not set log.tag.BroadyMap"
retry adb shell settings put global window_animation_scale 1 >/dev/null
retry adb shell settings put global transition_animation_scale 1 >/dev/null
retry adb shell settings put global animator_duration_scale 1 >/dev/null

log "setting ${WANT_W}x${WANT_H} at ${DPI} dpi"
retry adb shell settings put system accelerometer_rotation 0 >/dev/null
retry adb shell settings put system user_rotation 0 >/dev/null
retry adb shell wm size "${WANT_W}x${WANT_H}"
retry adb shell wm density "$DPI"
applied() { retry adb shell wm "$1" | tr -d '\r' | sed -n '$s/.*: //p'; }
size=$(applied size); density=$(applied density)
[ "$size @ $density" = "${WANT_W}x${WANT_H} @ $DPI" ] ||
    fail "screen is $size @ ${density}dpi, it must be ${WANT_W}x${WANT_H} @ ${DPI}dpi"

retry adb shell dumpsys SurfaceFlinger > "$OUT/surfaceflinger.txt" || fail "dumpsys SurfaceFlinger failed"
gles=$(grep -E '^[[:space:]]*GLES:' "$OUT/surfaceflinger.txt" | tr -d '\r' | head -1) || true
case "$gles" in
    *SwiftShader*) ;;
    *) fail "the renderer must be SwiftShader (CPU drawing), it is: ${gles:-not in dumpsys SurfaceFlinger}" ;;
esac

# ---------- install ----------
if [ ! -f "$APK" ]; then
    log "building the APK"
    bash "$ROOT/build.sh" >/dev/null || fail "build.sh failed"
fi
[ -f "$APK" ] || fail "the APK is missing at $APK"
apk_bytes=$(wc -c < "$APK" | tr -d ' ')
apk_kb=$(decimal "$apk_bytes" 1000)
record apk_kb "$apk_kb"

log "installing the APK and clearing its data"
retry adb install -r "$APK" >/dev/null || fail "could not install the APK"
retry adb shell pm clear "$PKG" >/dev/null || fail "could not clear Broady's data"
retry adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION || fail "could not grant fine location"
retry adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION || fail "could not grant coarse location"
retry adb shell appops set "$PKG" WRITE_SETTINGS allow || fail "could not allow WRITE_SETTINGS"
# Notification access is allowed only after the cold starts, below; an earlier run's is
# taken back first.
LISTENER="$PKG/$PKG.NotifListener"
retry adb shell cmd notification disallow_listener "$LISTENER" || fail "could not disallow the notification listener"
# Ahead-of-time, as build.sh install does: background dexopt waits for the device to be idle.
adb shell cmd package compile -m speed -f "$PKG" >/dev/null 2>&1 || true

# ---------- map tiles in Broady's folder ----------
# Put there after its data is cleared, which empties the folder, and before Broady first starts.
log "putting made-up map tiles in Broady's folder"
LOOK="/sdcard/Android/data/$PKG/files"
TMP=$(mktemp -d)
trap 'keep_on_exit $?; rm -rf "$TMP"' EXIT
python3 "$HERE/maptiles.py" "$TMP/tiles" "$START_LAT" "$START_LON" >/dev/null || fail "could not draw the test tiles"
printf '%s\n' '{"url": "tiles/{z}/{x}/{y}.png", "attribution": "Test tiles"}' > "$TMP/tiles.json"
retry adb shell mkdir -p "$LOOK" >/dev/null || fail "could not make Broady's folder: $LOOK"
retry adb push "$TMP/tiles" "$LOOK/" >/dev/null || fail "could not put the test tiles in Broady's folder"
retry adb push "$TMP/tiles.json" "$LOOK/tiles.json" >/dev/null || fail "could not put tiles.json in Broady's folder"

# ---------- the same starting state on every run ----------
# With its data cleared, Broady starts on the first-run card over Home. Done closes it, as
# a driver who leaves the rest for later would; it stays closed while nothing Broady had is
# taken back. That is why notification access waits: allowed now, it would be a grant the
# cold starts take back.
log "closing the first-run card"
fresh_start
label() { python3 "$HERE/strkey.py" "$ROOT/res/values/strings.xml" "$1"; }
for try in 1 2 3 4 5; do
    sleep 2
    if python3 "$HERE/tapbytext.py" "$(label action_done)" --exact >/dev/null 2>&1; then break; fi
    [ "$try" -lt 5 ] || fail "the first-run card's Done button could not be tapped"
done
sleep 2
! python3 "$HERE/expecttext.py" "$(label firstrun_title)" 2>/dev/null || fail "Done did not close the first-run card"

log "priming Home with a GPS fix at the drive's start"
fresh_start
geo_fix "$START_LON" "$START_LAT" 0
sleep 5

# ---------- cold and hot starts ----------
# Cold starts are measured before the notification listener is allowed:
# while it is allowed, the system rebinds it within about a second of a
# force-stop, which starts Broady's process again, so no start could be
# confirmed cold. So cold_start_ms measures Home without notification
# access: Media.start does not register the media-session listener and
# no notifications are scanned, work Home does at a start with access.
# It is allowed right after the cold starts.
log "cold starts: $COLD_RUNS runs, without notification access"
: > "$OUT/cold.txt"
for _ in $(seq 1 "$COLD_RUNS"); do
    start_timed COLD "$OUT/cold.txt"
    sleep 4
done
retry adb shell cmd notification allow_listener "$LISTENER" || fail "could not allow the notification listener"
cold_ms=$(median "$OUT/cold.txt")
record cold_start_ms "$cold_ms"

log "hot starts: $HOT_RUNS runs"
: > "$OUT/hot.txt"
for _ in $(seq 1 "$HOT_RUNS"); do
    start_timed HOT "$OUT/hot.txt"
    sleep 2
done
hot_ms=$(median "$OUT/hot.txt")
record hot_start_ms "$hot_ms"

# ---------- memory on Home, then hidden ----------
log "Home for ${IDLE_SECONDS} s"
fresh_start
sleep "$IDLE_SECONDS"
: > "$OUT/meminfo-readings.txt"
settled_meminfo "$OUT/meminfo.txt" "on Home"
home_kb=$(mem_total_kb "$OUT/meminfo.txt")
home_mb=$(decimal "$home_kb" 1000)
record mem_home_mb "$home_mb"
views=$(views_count "$OUT/meminfo.txt")
record views "$views"

log "hidden behind Settings for ${HIDDEN_SECONDS} s"
mark_log
retry adb shell am start -n com.android.settings/.Settings >/dev/null || fail "could not open Settings"
sleep "$HIDDEN_SECONDS"
settled_meminfo "$OUT/meminfo-bg.txt" "hidden"
hidden_kb=$(mem_total_kb "$OUT/meminfo-bg.txt")
hidden_mb=$(decimal "$hidden_kb" 1000)
record mem_hidden_mb "$hidden_mb"
# onStop lets go first; a later onTrimMemory finds nothing left to let go of.
since_mark Broady:I > "$OUT/hidden-log.txt" || fail "could not read the log while hidden"
let_go=$(grep -m1 -oE 'hidden: let go of [0-9]+ map tiles and [0-9]+ app icons' "$OUT/hidden-log.txt") ||
    fail "Broady did not log what it let go of as it was hidden"
log "$let_go"
[ "$(printf '%s\n' "$let_go" | awk '{print $5}')" -gt 0 ] ||
    fail "Broady let go of no map tiles as it was hidden, so Home's map had none in memory"
retry adb shell am start -n "$ACT" >/dev/null || fail "could not open $ACT"
sleep 3

# ---------- the arcade ----------
# Report-only: the arcade is off by default and costs memory only while it is open, so the budgets hold Home without
# it. What it must not do is keep anything: a game and its panel are more than ten views, so after each was left Home
# must hold as many as before, but for the 3 the views budget allows too.
tap() { once "tap: $1" python3 "$HERE/tapbytext.py" "$1" --exact >/dev/null; sleep 2; }
arcade_mem() { # arcade_mem <metric> <where Broady is>
    settled_meminfo "$OUT/meminfo-$1.txt" "$2"
    record "mem_arcade_$1_mb" "$(decimal "$(mem_total_kb "$OUT/meminfo-$1.txt")" 1000)"
}
log "the arcade"
tap "$(label nav_settings)"
# A slow page is waited for; the tap is not made again.
for try in $(seq 1 10); do
    if python3 "$HERE/expecttext.py" "$(label settings_advanced_title)" 2>/dev/null; then break; fi
    [ "$try" -lt 10 ] || fail "Settings did not open"
    sleep 1
done
tap "$(label settings_advanced_title), $(label toggle_on)"
for _ in 1 2 3; do
    once "swipe" adb shell input swipe 640 600 640 250 300
    sleep 2
    if python3 "$HERE/expecttext.py" "$(label settings_arcade_title), $(label toggle_on)" --desc 2>/dev/null; then break; fi
done
tap "$(label settings_arcade_title), $(label toggle_on)"
fresh_start
sleep "$WARM_SECONDS"
arcade_mem unopened "on Home with the arcade on"
# The first visit away from Home builds the shell of the other screens, which stays.
tap "$(label nav_arcade)"
arcade_mem list "in the list of games"
tap "$(label nav_home)"
settled_meminfo "$OUT/meminfo-arcade-before.txt" "on Home after the list of games"
views_before=$(views_count "$OUT/meminfo-arcade-before.txt")
for game in match3 breakout tubes; do
    tap "$(label nav_arcade)"
    tap "$(label "${game}_name")"
    arcade_mem "$game" "in $game"
    tap "$(label nav_home)"
done
arcade_mem left "on Home after every game"
views_after=$(views_count "$OUT/meminfo-left.txt")
log "views on Home: $views_before before any game, $views_after after each was opened and left"
[ "$views_after" -le $((views_before + 3)) ] || fail "leaving the arcade kept $((views_after - views_before)) views"

# ---------- parked ----------
# No budget can hold all of Broady's frames on a runner, so that count is
# report-only; the map's own frames are a count with no noise in it.
log "parked on Home for ${PARKED_SECONDS} s"
fresh_start
sleep "$WARM_SECONDS"
mark_log
adb shell dumpsys gfxinfo "$PKG" reset >/dev/null || true
park
retry adb shell dumpsys gfxinfo "$PKG" > "$OUT/gfx-parked.txt" || fail "dumpsys gfxinfo failed while parked"
since_mark BroadyMap:D > "$OUT/map-parked.txt" || fail "could not read the map's frames from the log"
record parked_frames_per_min "$(frames_total "$OUT/gfx-parked.txt")"
record map_frames_parked "$(grep -c 'map drawn' "$OUT/map-parked.txt" || true)"

# ---------- drive, then drive with music and navigation ----------
log "installing the music and navigation simulator"
if [ ! -f "$SIM_APK" ]; then
    log "building ci/simapp"
    bash "$HERE/simapp/build.sh" >/dev/null || fail "the simapp build failed"
fi
[ -f "$SIM_APK" ] || fail "the simapp APK is missing at $SIM_APK"
# Each simapp build has a new key, so an earlier run's copy cannot be updated in place.
adb uninstall "$SIM_PKG" >/dev/null 2>&1 || true
retry adb install -r "$SIM_APK" >/dev/null || fail "could not install the simapp"

log "drive for ${DRIVE_SECONDS} s"
fresh_start
sleep "$WARM_SECONDS"
adb shell dumpsys gfxinfo "$PKG" reset >/dev/null || true
drive
retry adb shell dumpsys gfxinfo "$PKG" > "$OUT/gfx-drive.txt" || fail "dumpsys gfxinfo failed on the drive"
janky_drive=$(janky_pct "$OUT/gfx-drive.txt")
record janky_drive_pct "$janky_drive"

log "drive with music and navigation for ${DRIVE_SECONDS} s"
retry adb shell "am force-stop $SIM_PKG && am start-foreground-service -n $SIM_PKG/.Sim" >/dev/null ||
    fail "could not start the music and navigation simulator"
sleep 5
adb shell dumpsys gfxinfo "$PKG" reset >/dev/null || true
app_pid=$(pid_of "$PKG")
sys_pid=$(pid_of system_server)
[ -n "$app_pid" ] || fail "Broady's process was not found for the CPU measurement"
[ -n "$sys_pid" ] || fail "system_server's process was not found for the CPU measurement"
app_ticks_before=$(cpu_ticks "$app_pid")
sys_ticks_before=$(cpu_ticks "$sys_pid")
case "$app_ticks_before" in ''|*[!0-9]*) fail "could not read Broady's CPU ticks before the drive: '$app_ticks_before'" ;; esac
case "$sys_ticks_before" in ''|*[!0-9]*) fail "could not read system_server's CPU ticks before the drive: '$sys_ticks_before'" ;; esac
start_s=$(date +%s)
drive
end_s=$(date +%s)
app_ticks_after=$(cpu_ticks "$app_pid")
sys_ticks_after=$(cpu_ticks "$sys_pid")
case "$app_ticks_after" in ''|*[!0-9]*) fail "could not read Broady's CPU ticks after the drive: '$app_ticks_after'" ;; esac
case "$sys_ticks_after" in ''|*[!0-9]*) fail "could not read system_server's CPU ticks after the drive: '$sys_ticks_after'" ;; esac
elapsed=$((end_s - start_s))
[ "$elapsed" -gt 0 ] || fail "the music and navigation drive took ${elapsed} s"
record cpu_app_ticks_per_min "$(cpu_ticks_per_min "$app_ticks_before" "$app_ticks_after" "$elapsed")"
record cpu_system_server_ticks_per_min "$(cpu_ticks_per_min "$sys_ticks_before" "$sys_ticks_after" "$elapsed")"
retry adb shell dumpsys gfxinfo "$PKG" > "$OUT/gfx-drive-music-nav.txt" ||
    fail "dumpsys gfxinfo failed on the drive with music and navigation"
janky_music_nav=$(janky_pct "$OUT/gfx-drive-music-nav.txt")
record janky_drive_music_nav_pct "$janky_music_nav"
retry adb uninstall "$SIM_PKG" >/dev/null || fail "could not uninstall the simapp"

# ---------- verdict ----------
log "raw output in $OUT"
for metric in "${REPORT_ONLY[@]}" "${ENFORCED[@]}"; do
    [ -n "${RESULTS[$metric]:-}" ] || fail "no measurement for $metric"
done
for metric in "${REPORT_ONLY[@]}"; do
    echo "$metric=${RESULTS[$metric]} report-only"
done
over=0
for metric in "${ENFORCED[@]}"; do
    value=${RESULTS[$metric]}
    if awk -v a="$value" -v b="${BUDGETS[$metric]}" 'BEGIN { exit !(a > b) }'; then
        echo "$metric=$value budget=${BUDGETS[$metric]} FAIL"
        over=$((over + 1))
    else
        echo "$metric=$value budget=${BUDGETS[$metric]} PASS"
    fi
done
if [ "$over" -gt 0 ]; then
    echo "perf: FAIL ($over over budget)" >&2
    exit 1
fi
echo "perf: PASS"
