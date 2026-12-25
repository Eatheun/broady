#!/bin/bash
# Performance and safety checks for All Apps, the app drawer, on an Android 10 (API 29)
# emulator at 1280x720, 160 dpi. Shell and adb only, a minute or two once the emulator is up.
#
# Use: bash ci/drawer.sh
#   Builds the APK first when build/broady.apk is missing, installs it, clears its data, closes
#   the first-run card, then checks, in order:
#     open time       median of 5 first visits, each in a new process, and of 5 second visits:
#                     from the tap's handling to the first frame, the screen's building
#                     included, from the "All Apps drawn" line Broady logs. The tap waits until
#                     Home's Settings shortcut has its name, which comes from the loaded app list.
#                     Report-only: timing on GitHub's runners is too noisy for a budget
#     views           Broady's views with the first page open, and after a swipe to the second.
#                     The second page's cells must appear only then, so an open that builds
#                     hidden pages fails. Counted again when Android had Broady reload its app
#                     list in between, which rebuilds the grid. Both counts are checked against
#                     their budgets in ci/perf-budgets
#     recent first    an app opened from the drawer must have the first cell on the next visit,
#                     with the A to Z part following it on the same row
#     search          with GPS fixes at about 100 km/h, search must be off and a tap on it must
#                     bring up no keyboard; with fixes that stand still it must take text and
#                     show the apps that match, the app opened last first; when the car moves
#                     off, the keyboard and the text must go; and with location off, so with no
#                     speed, it must be off again
#   Screenshots and raw output are kept in $PERF_OUT (perf-out/ by default), and Android's log too
#   when the run fails or Android itself goes down; ci/applog.sh names the files. The script exits
#   non-zero when a check fails or a measurement cannot be taken.
#
# The emulator must already be running, on an image that allows `adb root` (google_apis). It is
# the setup ci/perf.sh uses; the two run in separate CI jobs, so neither changes the other's state.
set -euo pipefail

PKG=io.github.eatheun.broady
ACT="$PKG/.HomeActivity"
RUNS=5
LAT=52.5163
LON=13.3777

HERE=$(dirname "$(readlink -f "$0")")
ROOT=$(dirname "$HERE")
OUT=${PERF_OUT:-$ROOT/perf-out}
APK=$ROOT/build/broady.apk
mkdir -p "$OUT"

fail() { echo "FAILED: $*" >&2; exit 1; }
log() { echo "== $*"; }
label() { python3 "$HERE/strkey.py" "$ROOT/res/values/strings.xml" "$1"; }
shot() { screencap "$OUT/$1.png"; }
median() { sort -n "$1" | awk '{a[NR]=$1} END {if (NR == 0) exit 1; print a[int((NR + 1) / 2)]}'; }

. "$HERE/applog.sh"
trap 'keep_on_exit $?' EXIT

# Try a command up to 30 times, half a second apart.
wait_for() {
    for _ in $(seq 1 30); do
        if "$@" >/dev/null 2>&1; then return 0; fi
        sleep 0.5
    done
    return 1
}

# ---------- budgets ----------
budget() { # budget <name>
    grep -xE "$1=[0-9]+" "$HERE/perf-budgets" | cut -d= -f2 | grep . || fail "no budget for $1 in ci/perf-budgets"
}
VIEWS_BUDGET=$(budget views_drawer)
VIEWS_TWO_BUDGET=$(budget views_drawer_two_pages)

# ---------- GPS ----------
# A fix a second in the background until the next feed, at a speed in knots: 54 is about 100 km/h.
FEED=
stop_feed() {
    if [ -n "$FEED" ]; then
        kill "$FEED" 2>/dev/null || true
        wait "$FEED" 2>/dev/null || true
    fi
    FEED=
}
feed() { # feed <knots>
    stop_feed
    (
        while :; do
            [ "$1" -eq 0 ] || LAT=$(awk -v a="$LAT" 'BEGIN { printf "%.6f", a + 0.00025 }')
            retry adb emu geo fix "$LON" "$LAT" 40 8 "$1" >/dev/null || exit 1
            sleep 1
        done
    ) &
    FEED=$!
}
trap 'keep_on_exit $?; stop_feed' EXIT

# ---------- emulator ready ----------
adb wait-for-device
booted() { [ "$(retry adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; }
for _ in $(seq 1 20); do if wait_for booted; then break; fi; done
booted || fail "the emulator did not finish booting"
[ "$(retry adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 ] || fail "the device is not an emulator"
retry adb root >/dev/null || true
adb wait-for-device
[ "$(retry adb shell id -u | tr -d '\r')" = 0 ] || fail "adb is not root; counting views needs it"
retry adb shell settings put system accelerometer_rotation 0
retry adb shell settings put system user_rotation 0
retry adb shell wm size 1280x720
retry adb shell wm density 160
# The emulator has a hardware keyboard; show the one on screen as a head unit does.
retry adb shell settings put secure show_ime_with_hard_keyboard 1

# ---------- install ----------
[ -f "$APK" ] || bash "$ROOT/build.sh" >/dev/null || fail "build.sh failed"
retry adb install -r "$APK" >/dev/null || fail "could not install the APK"
retry adb shell pm clear "$PKG" >/dev/null || fail "could not clear Broady's data"
retry adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION
retry adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION
adb shell cmd package compile -m speed -f "$PKG" >/dev/null 2>&1 || true

# Start Broady in a new process and wait until that has drawn Home. Stopping Broady brings the stock launcher to the
# front, and am start -W now and then waits for that one's first frame instead, so it returns before Broady's process is
# there. So the process is waited for; what am and Android logged is printed then, and a crash of Broady fails the run.
new_process() {
    local old pid waited=
    start_app stop_old
    for _ in $(seq 1 30); do
        pid=$(pid_now)
        if [ -n "$pid" ] && [ "$pid" != "$old" ]; then break; fi
        waited=1
        sleep 0.5
    done
    if [ -n "$waited" ]; then
        echo "no new process right after the start: it was '$old', now '$pid'; am start said: $AM_SAID"
        echo "the system server was started $(adb shell getprop sys.system_server.start_count | tr -d '\r') times; the last events:"
        adb logcat -d -b events | grep -E 'am_(proc|kill|crash|anr|low_memory|finish|create|restart)' | tail -30 || true
        ! crashed || fail "Broady crashed at a start"
    fi
    [ -n "$pid" ] && [ "$pid" != "$old" ] || fail "Broady is not in a new process: it was '$old', now '$pid'"
    wait_logged_by "$pid" "Home drawn" || fail "Home was not drawn"
}
stop_old() { # stops Broady, and keeps its process in new_process's old
    old=$(pid_now)
    retry adb shell am force-stop "$PKG" >/dev/null || fail "could not stop Broady"
}
new_process
wait_for python3 "$HERE/expecttext.py" "$(label firstrun_title)" || fail "the first-run card is not up after a fresh install"
once "close the first-run card" python3 "$HERE/tapbytext.py" "$(label action_done)" --exact
sleep 1

# The shell's two buttons, found once, so the timed taps wait for no view dump.
where() { # where <string key>: tap that button and print where it is
    once "tap $(label "$1")" python3 "$HERE/tapbytext.py" "$(label "$1")" --exact | sed -n 's/.* at \([0-9]* [0-9]*\)$/\1/p'
}
APPS_AT=$(where nav_apps)
[ -n "$APPS_AT" ] || fail "no All Apps button"
sleep 1
HOME_AT=$(where nav_home)
[ -n "$HOME_AT" ] || fail "no Home button"
sleep 1

# The newest "All Apps drawn" line, with its time and process, or empty.
last_open() {
    local lines
    lines=$(retry adb logcat -d -s Broady:I | tr -d '\r') || return 1
    grep 'All Apps drawn, ms: [0-9][0-9]*$' <<<"$lines" | tail -1 || true
}
# Open the drawer from Home and print the milliseconds Broady logs for it. Only a line newer than the last one
# counts, as older ones are still in the log.
open_drawer() {
    local before now
    before=$(last_open) || fail "could not read the log"
    # shellcheck disable=SC2086
    once "tap All Apps" adb shell input tap $APPS_AT
    for _ in $(seq 1 30); do
        now=$(last_open) || fail "could not read the log"
        if [ -n "$now" ] && [ "$now" != "$before" ]; then
            echo "$now" >> "$OUT/drawer-log.txt"
            echo "${now##*ms: }"
            return 0
        fi
        sleep 0.5
    done
    fail "All Apps was not drawn"
}
go_home() {
    # shellcheck disable=SC2086
    once "tap Home" adb shell input tap $HOME_AT
    sleep 0.5
}

# ---------- open time ----------
log "All Apps: $RUNS first and second visits"
: > "$OUT/drawer-first.txt"
: > "$OUT/drawer-again.txt"
: > "$OUT/drawer-log.txt"
for _ in $(seq 1 "$RUNS"); do
    new_process
    wait_for python3 "$HERE/expecttext.py" Settings || fail "the app list did not load: Home shows no Settings shortcut"
    sleep 1
    open_drawer >> "$OUT/drawer-first.txt"
    go_home
    open_drawer >> "$OUT/drawer-again.txt"
done
first_ms=$(median "$OUT/drawer-first.txt") || fail "no open time"
again_ms=$(median "$OUT/drawer-again.txt") || fail "no second open time"

# ---------- views ----------
# After a collection, which SIGUSR1 asks of an app's process, so dropped views do not count.
views() { # views <out file>
    local pid
    pid=$(pid_now) || exit 1
    [ -n "$pid" ] || fail "Broady's process was not found"
    retry adb shell kill -10 "$pid" >/dev/null || fail "could not make Broady collect its garbage"
    sleep 1
    retry adb shell dumpsys meminfo "$PKG" > "$OUT/$1" || fail "dumpsys meminfo failed"
    awk '$1 == "Views:" {print $2; exit}' "$OUT/$1"
}
# The views in Broady's window, shown or not, one a line, each with the identity it keeps while it lives.
in_window() { # in_window <out file>
    retry adb shell dumpsys activity "$ACT" > "$OUT/$1" || fail "could not list the views in Broady's window"
    sed -nE 's/^ *([[:alnum:]_.$]+\{[0-9a-f]+) [VIG][F.].*/\1/p' "$OUT/$1" | LC_ALL=C sort -u | grep . ||
        fail "no views in Broady's window"
}
# When an app is installed or changed, Broady loads its app list again and only the page in view gets cells. The
# emulator's own apps change for a while after boot. Such a reload between the counts takes the first page's cells
# away, so the counts are compared only when every view from before the first is still there after the second.
log "views with one page, then two"
same=
for _ in $(seq 1 5); do
    new_process
    sleep 1
    open_drawer >/dev/null
    wait_for python3 "$HERE/expecttext.py" Calendar || fail "the app list did not load: All Apps shows no Calendar app"
    sleep 1
    before=$(in_window drawer-window1.txt)
    one=$(views drawer-page1.txt)
    shot drawer-page1
    once "swipe to the second page" adb shell input swipe 1000 430 300 430 200
    sleep 1
    two=$(views drawer-page2.txt)
    shot drawer-page2
    after=$(in_window drawer-window2.txt)
    [ -n "$one" ] && [ -n "$two" ] || fail "no view count"
    gone=$(LC_ALL=C comm -23 <(echo "$before") <(echo "$after") | wc -l)
    if [ "$gone" -eq 0 ]; then same=1; break; fi
    echo "$gone views from before the swipe are gone ($one views, then $two): counting again"
done
[ -n "$same" ] || fail "views from before the swipe were gone after it every time: the page left loses its cells, or the app list keeps reloading"
# A cell is three views.
[ "$two" -ge $((one + 3)) ] ||
    fail "the second page added no cells ($one views, then $two): it was built before it was shown, or there is none"

# ---------- recent apps first ----------
clock_leads() { # clock_leads [text]: Clock has the first cell, before Calendar, and every cell's name has the text
    python3 - "$HERE" "${1:-}" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
def cell(b):
    # As big as Clock's cell, but for a pixel of rounding.
    return abs(b[2] - b[0] - clock[2] + clock[0]) <= 2 and abs(b[3] - b[1] - clock[3] + clock[1]) <= 2
described = [(v["content-desc"], v["bounds"]) for v in nodes(dump()) if v["content-desc"]]
at = dict(described)
clock, calendar = at["Clock"], at["Calendar"]
cells = [(b[1], b[0], name) for name, b in described if cell(b)]
names = [name for _, _, name in sorted(cells)]
print("Clock at %s, Calendar at %s, cells: %s" % (clock, calendar, ", ".join(names)))
sys.exit(not (names[0] == "Clock" and clock[1] == calendar[1] and clock[0] < calendar[0]
              and all(sys.argv[2] in name.lower() for name in names)))
PY
}
log "an app opened from the drawer leads it"
go_home
open_drawer >/dev/null
once "tap Clock in the drawer" python3 "$HERE/tapbytext.py" Clock --exact
in_front() { # in_front <text>
    local windows
    windows=$(adb shell dumpsys window) || return 1
    grep -qF "$1" <<<"$(grep -F mCurrentFocus <<<"$windows")"
}
wait_for in_front deskclock || fail "the Clock app did not open"
start_app true
wait_for in_front "$PKG" || fail "Broady did not come back"
sleep 1
shot drawer-recent
clock_leads || fail "the app opened last does not lead the drawer"

# ---------- search only while parked ----------
input_shown() { # input_shown <true|false>
    local state
    state=$(retry adb shell dumpsys input_method) || return 1
    grep -qF "mInputShown=$1" <<<"$state"
}
keyboard() { input_shown true; }
no_keyboard() { input_shown false; }
says() { python3 "$HERE/expecttext.py" "$(label "$1")"; }

log "moving: search is off"
feed 54
sleep 3
says apps_search_parked || fail "search is not off while the car moves"
once "tap search while the car moves" python3 "$HERE/tapbytext.py" "$(label apps_search_parked)" --exact
sleep 2
no_keyboard || fail "a tap on search while the car moves: the keyboard is up, or its state is unknown"
shot drawer-moving

log "parked: search takes text, and the app opened last leads the results"
feed 0
wait_for says apps_search_hint || fail "search is not on while the car is parked"
once "tap search while the car is parked" python3 "$HERE/tapbytext.py" "$(label apps_search_hint)" --exact
wait_for keyboard || fail "a tap on search brought up no keyboard while the car is parked"
once "type in search" adb shell input text c
wait_for python3 "$HERE/expecttext.py" c || fail "search took no text while the car is parked"
clock_leads c || fail "the results for \"c\" are not the matching apps with the app opened last first"
shot drawer-parked

log "moving off: the keyboard and the text go"
feed 54
wait_for no_keyboard || fail "the keyboard stayed up as the car moved off, or its state is unknown"
wait_for says apps_search_parked || fail "search stayed on as the car moved off"

log "speed unknown: search is off"
feed 0
wait_for says apps_search_hint || fail "search is not on again while the car is parked"
stop_feed
retry adb shell settings put secure location_mode 0
wait_for says apps_search_parked || fail "search stayed on with no speed"
retry adb shell settings put secure location_mode 3

# ---------- verdict ----------
echo "drawer_open_ms=$first_ms report-only"
echo "drawer_reopen_ms=$again_ms report-only"
over=0
within() { # within <name> <value> <budget>
    if [ "$2" -le "$3" ]; then echo "$1=$2 budget=$3 PASS"; else echo "$1=$2 budget=$3 FAIL"; over=1; fi
}
within views_drawer "$one" "$VIEWS_BUDGET"
within views_drawer_two_pages "$two" "$VIEWS_TWO_BUDGET"
[ "$over" = 0 ] || fail "All Apps is over its view budget"
echo "drawer: PASS"
