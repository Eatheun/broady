#!/bin/bash
# Performance measurements for Broady on an Android 10 (API 29) emulator
# at 1280x720, 160 dpi, with CPU drawing (SwiftShader). Shell and adb only.
#
# Use: bash ci/perf.sh
#   Builds the APK first when build/broady.apk is missing, then installs
#   it and measures, in order:
#     cold start      median of 8 `am start -W` TotalTime values after
#                     force-stop and a cache drop
#     hot start       median of 5 starts from Settings
#     memory on Home  TOTAL PSS after 90 s on Home, and the view count
#     memory hidden   TOTAL PSS after 60 s behind Settings
#     drive           janky frames over a 60 s scripted drive
#                     (`adb emu geo fix` once a second)
#     drive + music   the same drive with ci/simapp running: a playing
#                     media session with large album art and a navigation
#                     notification every second
#     APK size        build/broady.apk
#   Raw dumpsys output is kept in $PERF_OUT (perf-out/ by default).
#   One line per metric is printed at the end, each against its budget
#   in ci/perf-budgets; the script exits non-zero when a value is over
#   budget, or when a measurement cannot be taken at all.
#
# The budgets start at the numbers measured for the build at PR 8 on
# this same setup, with a small margin for emulator noise, and tighten
# in place as later foundation PRs land. They are not set from the K2401
# head unit: run this on the unit (if it allows adb) to get its numbers.
#
# The emulator must already be running. Point adb at it with
# ANDROID_SERIAL, as the evidence runs did (emulator-5580); without it,
# adb uses its default device, which is what CI's emulator runner sets
# up. The drive needs `adb emu geo fix`, so a real device does not work.
# ci/simapp is a test-only simulator built and installed by this script
# (or PERF_SIM_APK names a prebuilt one); it is never part of the APK.
#
# Knobs, all optional: PERF_COLD_RUNS (8), PERF_HOT_RUNS (5),
# PERF_IDLE_SECONDS (90), PERF_HIDDEN_SECONDS (60), PERF_DRIVE_SECONDS
# (60), PERF_WARM_SECONDS (20), PERF_OUT, PERF_BUDGETS, PERF_SIM_APK.
set -euo pipefail

PKG=io.github.eatheun.broady
ACT="$PKG/.HomeActivity"
SIM_PKG=net.osmand
WANT_W=1280
WANT_H=720
DPI=160
PERF_COLD_RUNS=${PERF_COLD_RUNS:-8}
PERF_HOT_RUNS=${PERF_HOT_RUNS:-5}
PERF_IDLE_SECONDS=${PERF_IDLE_SECONDS:-90}
PERF_HIDDEN_SECONDS=${PERF_HIDDEN_SECONDS:-60}
PERF_DRIVE_SECONDS=${PERF_DRIVE_SECONDS:-60}
PERF_WARM_SECONDS=${PERF_WARM_SECONDS:-20}

HERE=$(dirname "$(readlink -f "$0")")
ROOT=$(dirname "$HERE")
OUT=${PERF_OUT:-$ROOT/perf-out}
BUDGETS_FILE=${PERF_BUDGETS:-$HERE/perf-budgets}
APK=$ROOT/build/broady.apk
SIM_APK=${PERF_SIM_APK:-$HERE/simapp/build/sim.apk}
mkdir -p "$OUT"

if [ -n "${ANDROID_SERIAL:-}" ]; then
    ADB=(adb -s "$ANDROID_SERIAL")
else
    ADB=(adb)
fi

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
METRICS=(cold_start_ms hot_start_ms mem_home_mb mem_hidden_mb views
         janky_drive_pct janky_drive_music_nav_pct apk_kb)
for metric in "${METRICS[@]}"; do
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

# Janky frames as a percentage, from the frame counts in a dumpsys gfxinfo dump.
janky_pct() {
    local total janky
    total=$(awk '/^Total frames rendered:/ {print $4; exit}' "$1")
    janky=$(awk '/^Janky frames:/ {print $3; exit}' "$1")
    [ -n "${total:-}" ] && [ -n "${janky:-}" ] || fail "no frame counts in $1"
    [ "$total" -gt 0 ] || fail "no frames rendered in $1"
    awk -v j="$janky" -v t="$total" 'BEGIN { printf "%.1f", 100 * j / t }'
}

# Decimal MB or KB from a KB or byte count, as in the measured numbers.
decimal() { awk -v v="$1" -v d="$2" 'BEGIN { printf "%.1f", v / d }'; }

start_timed() { # start_timed <out file>
    local t
    t=$("${ADB[@]}" shell am start -W -n "$ACT" 2>/dev/null | tr -d '\r' |
        awk -F': ' '/TotalTime/{print $2; exit}' || true)
    case "$t" in ''|*[!0-9]*) fail "am start -W gave no TotalTime" ;; esac
    echo "$t" >> "$1"
}

fresh_start() {
    "${ADB[@]}" shell am force-stop "$PKG" >/dev/null || true
    sleep 2
    "${ADB[@]}" shell am start -W -n "$ACT" >/dev/null || fail "could not start $ACT"
}

# 60 fixes, one a second, about 100 km/h north-east, as the evidence runs did.
# `adb emu` talks to the emulator console on the host; there is no `emu`
# command on the device itself.
drive() {
    local lat=52.5163 lon=13.3777 i
    for i in $(seq 1 "$PERF_DRIVE_SECONDS"); do
        lat=$(awk -v a="$lat" 'BEGIN { printf "%.6f", a + 0.00018 }')
        lon=$(awk -v a="$lon" 'BEGIN { printf "%.6f", a + 0.00030 }')
        "${ADB[@]}" emu geo fix "$lon" "$lat" 40 8 54 >/dev/null || true
        sleep 1
    done
}

# ---------- emulator ready ----------
log "waiting for the emulator"
"${ADB[@]}" wait-for-device
for _ in $(seq 1 150); do
    if [ "$("${ADB[@]}" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then break; fi
    sleep 2
done
[ "$("${ADB[@]}" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] ||
    fail "the emulator did not finish booting"

"${ADB[@]}" root >/dev/null 2>&1 || true
"${ADB[@]}" wait-for-device
"${ADB[@]}" shell settings put global window_animation_scale 1 >/dev/null
"${ADB[@]}" shell settings put global transition_animation_scale 1 >/dev/null
"${ADB[@]}" shell settings put global animator_duration_scale 1 >/dev/null

log "setting ${WANT_W}x${WANT_H} at ${DPI} dpi"
"${ADB[@]}" shell settings put system accelerometer_rotation 0 >/dev/null
"${ADB[@]}" shell settings put system user_rotation 0 >/dev/null
"${ADB[@]}" shell wm size "${WANT_W}x${WANT_H}"
"${ADB[@]}" shell wm density "$DPI"
applied() { "${ADB[@]}" shell wm "$1" | tr -d '\r' | sed -n '$s/.*: //p'; }
size=$(applied size); density=$(applied density)
[ "$size @ $density" = "${WANT_W}x${WANT_H} @ $DPI" ] ||
    fail "screen is $size @ ${density}dpi, it must be ${WANT_W}x${WANT_H} @ ${DPI}dpi"

# ---------- install ----------
if [ ! -f "$APK" ]; then
    log "building the APK"
    bash "$ROOT/build.sh" >/dev/null || fail "build.sh failed"
fi
[ -f "$APK" ] || fail "the APK is missing at $APK"
record apk_kb "$(decimal "$(stat -c%s "$APK")" 1000)"

log "installing the APK"
"${ADB[@]}" install -r "$APK" >/dev/null || fail "could not install the APK"
"${ADB[@]}" shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION || fail "could not grant fine location"
"${ADB[@]}" shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION || fail "could not grant coarse location"
"${ADB[@]}" shell appops set "$PKG" WRITE_SETTINGS allow || fail "could not allow WRITE_SETTINGS"
"${ADB[@]}" shell cmd notification allow_listener "$PKG/$PKG.NotifListener" || fail "could not allow the notification listener"
# Ahead-of-time, as build.sh install does: background dexopt waits for the device to be idle.
"${ADB[@]}" shell cmd package compile -m speed -f "$PKG" >/dev/null 2>&1 || true

# ---------- cold and hot starts ----------
log "cold starts: $PERF_COLD_RUNS runs"
: > "$OUT/cold.txt"
for _ in $(seq 1 "$PERF_COLD_RUNS"); do
    "${ADB[@]}" shell am force-stop "$PKG" >/dev/null || true
    "${ADB[@]}" shell input keyevent KEYCODE_HOME >/dev/null || true
    sleep 3
    "${ADB[@]}" shell 'sync; echo 3 > /proc/sys/vm/drop_caches' >/dev/null 2>&1 || true
    sleep 1
    start_timed "$OUT/cold.txt"
    sleep 4
done
record cold_start_ms "$(median "$OUT/cold.txt")"

log "hot starts: $PERF_HOT_RUNS runs"
: > "$OUT/hot.txt"
for _ in $(seq 1 "$PERF_HOT_RUNS"); do
    "${ADB[@]}" shell am start -n com.android.settings/.Settings >/dev/null || true
    sleep 3
    start_timed "$OUT/hot.txt"
    sleep 2
done
record hot_start_ms "$(median "$OUT/hot.txt")"

# ---------- memory on Home, then hidden ----------
log "Home for ${PERF_IDLE_SECONDS} s"
fresh_start
sleep "$PERF_IDLE_SECONDS"
"${ADB[@]}" shell dumpsys meminfo "$PKG" > "$OUT/meminfo.txt" || fail "dumpsys meminfo failed on Home"
record mem_home_mb "$(decimal "$(mem_total_kb "$OUT/meminfo.txt")" 1000)"
record views "$(views_count "$OUT/meminfo.txt")"

log "hidden behind Settings for ${PERF_HIDDEN_SECONDS} s"
"${ADB[@]}" shell am start -n com.android.settings/.Settings >/dev/null || fail "could not open Settings"
sleep "$PERF_HIDDEN_SECONDS"
"${ADB[@]}" shell dumpsys meminfo "$PKG" > "$OUT/meminfo-bg.txt" || fail "dumpsys meminfo failed while hidden"
record mem_hidden_mb "$(decimal "$(mem_total_kb "$OUT/meminfo-bg.txt")" 1000)"
"${ADB[@]}" shell am start -n "$ACT" >/dev/null || true
sleep 3

# ---------- drive, then drive with music and navigation ----------
log "installing the music and navigation simulator"
if [ ! -f "$SIM_APK" ] && [ -z "${PERF_SIM_APK:-}" ]; then
    log "building ci/simapp"
    bash "$HERE/simapp/build.sh" >/dev/null || fail "the simapp build failed"
fi
[ -f "$SIM_APK" ] || fail "the simapp APK is missing at $SIM_APK"
"${ADB[@]}" install -r "$SIM_APK" >/dev/null || fail "could not install the simapp"
"${ADB[@]}" shell am force-stop "$SIM_PKG" >/dev/null || true

log "drive for ${PERF_DRIVE_SECONDS} s"
fresh_start
sleep "$PERF_WARM_SECONDS"
"${ADB[@]}" shell dumpsys gfxinfo "$PKG" reset >/dev/null || true
drive
"${ADB[@]}" shell dumpsys gfxinfo "$PKG" > "$OUT/gfx-drive.txt" || fail "dumpsys gfxinfo failed on the drive"
record janky_drive_pct "$(janky_pct "$OUT/gfx-drive.txt")"

log "drive with music and navigation for ${PERF_DRIVE_SECONDS} s"
"${ADB[@]}" shell am start-foreground-service -n "$SIM_PKG/.Sim" >/dev/null ||
    fail "could not start the music and navigation simulator"
sleep 5
"${ADB[@]}" shell dumpsys gfxinfo "$PKG" reset >/dev/null || true
drive
"${ADB[@]}" shell dumpsys gfxinfo "$PKG" > "$OUT/gfx-drive-music-nav.txt" ||
    fail "dumpsys gfxinfo failed on the drive with music and navigation"
record janky_drive_music_nav_pct "$(janky_pct "$OUT/gfx-drive-music-nav.txt")"
"${ADB[@]}" shell am force-stop "$SIM_PKG" >/dev/null || true

# ---------- verdict ----------
log "raw output in $OUT"
over=0
for metric in "${METRICS[@]}"; do
    value="${RESULTS[$metric]:-}"
    [ -n "$value" ] || fail "no measurement for $metric"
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
