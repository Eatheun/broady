#!/bin/bash
# Performance and safety checks for All Apps, the app drawer, on an Android 10 (API 29)
# emulator at 1280x720, 160 dpi. Shell, adb and ci/simapp, about five minutes once the emulator is up.
#
# Use: bash ci/drawer.sh
#   Builds the APK first when build/broady.apk is missing, and ci/simapp's two when either is,
#   installs Broady, clears its data, picks English, closes the first-run card, then checks, in order:
#     open time       median of 5 first visits, each in a new process, and of 5 second visits:
#                     from the tap's handling to the first frame, the screen's building
#                     included, from the "All Apps drawn" line Broady logs. The tap waits until
#                     Home's Settings shortcut has its name, which comes from the loaded app list.
#                     Report-only: timing on GitHub's runners is too noisy for a budget
#     views           Broady's views with the first page open, and after a swipe to the second.
#                     The second page's cells must appear only then, so an open that builds
#                     hidden pages fails. Counted again when the app list changed in between,
#                     which rebuilds the grid. Both counts are checked against their budgets in
#                     ci/perf-budgets
#     touch and keys  exact touches from ci/simapp's Touch: a slide that a finger or a long press stops
#                     goes on to its page; a fling back stays; a touch Android takes over, a second
#                     finger and a finger still down behind an app's menu turn no page; two fingers on
#                     two apps open one; with one page of apps a swipe opens nothing. Right and left at the end
#                     of a row turn the page. An app list that changes under a finger waits for it. On
#                     Home the second page's cells are gone. Down from the tabs and up from the mini player
#                     reach the apps of the third page, which ci/simapp's entries.apk fills for this check
#                     alone. Every one is tried before the run fails
#     recent first    an app opened from the drawer must have the first cell on the next visit,
#                     with the A to Z part following it on the same row
#     search          with GPS fixes at about 100 km/h, search must be off and a tap on it must
#                     bring up no keyboard; with fixes that stand still it must take text and
#                     show the apps that match, the app opened last first; when the car moves
#                     off, the keyboard and the text must go; and with location off, so with no
#                     speed, it must be off again, and without the text. In between All Apps is
#                     built again for another window size, which must keep the text
#     keyboard        parked, at 1280x720 and 1024x600: a tap on the magnifier must bring up the
#                     keyboard, a whole row of results and "No apps" must show above it, and
#                     the next visit must start without the text. With the Media tab chosen, "maps" must find
#                     Maps and leave the All tab selected, and a tap on Media after that must narrow the results
#     messages        the message that an app is hidden must leave the mini player's buttons free,
#                     and an app's menu must close when that app is removed. An app removed while the
#                     shortcut picker lists it must not be saved in the slot by a tap on it there
#     icons           what Broady logs that it let go of as it was hidden: on Home only the icons Home
#                     shows may have pixels, and no more after two pages of All Apps were looked at,
#                     nor after the app picker of a shortcut was opened and closed on Home after that
#     app changes     an app updated while Broady is shown must be read again once and alone, and one
#                     updated while it is hidden not before it is shown again, then once. Each has
#                     three tries, but a read while Broady is hidden fails at once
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
SIM_APK=$HERE/simapp/build/sim.apk
ENTRIES=broady.ci.entries
ENTRIES_APK=$HERE/simapp/build/entries.apk
mkdir -p "$OUT"

fail() { echo "FAILED: $*" >&2; exit 1; }
log() { echo "== $*"; }
label() { python3 "$HERE/strkey.py" "$ROOT/res/values/strings.xml" "$1"; }
shot() { screencap "$OUT/$1.png"; }
median() { sort -n "$1" | awk '{a[NR]=$1} END {if (NR == 0) exit 1; print a[int((NR + 1) / 2)]}'; }

. "$HERE/applog.sh"
. "$HERE/firstlanguage.sh"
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
# A fix a second in the background until the next feed, at a speed in metres a second: 28 is about 100 km/h.
FEED=
stop_feed() {
    if [ -n "$FEED" ]; then
        kill "$FEED" 2>/dev/null || true
        wait "$FEED" 2>/dev/null || true
    fi
    FEED=
}
feed() { # feed <metres a second>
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
{ [ -f "$SIM_APK" ] && [ -f "$ENTRIES_APK" ]; } || bash "$HERE/simapp/build.sh" >/dev/null || fail "the simapp build failed"
adb uninstall "$ENTRIES" >/dev/null 2>&1 || true
retry adb push "$SIM_APK" /data/local/tmp/sim.apk >/dev/null || fail "could not copy the touch tool"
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
first_language || fail "the language step is not up after a fresh install"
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
# When an app that is installed or updated changes the app list, the grid is rebuilt and only the page in view gets
# cells. The emulator's own apps change for a while after boot. Such a change between the counts takes the first page's
# cells away, so the counts are compared only when every view from before the first is still there after the second.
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
[ "$two" -gt "$one" ] ||
    fail "the second page added no cells ($one views, then $two): it was built before it was shown, or there is none"

# ---------- touch and keys ----------
touch_it() { # touch_it <words of ci/simapp's Touch>
    once "touch the grid" adb shell "CLASSPATH=/data/local/tmp/sim.apk app_process /system/bin net.osmand.Touch $1"
}
# The grid's cells in view with their left edges, so a page that is not at rest reads differently; with "focus", only the
# names of cells that have the focus.
grid_now() { # grid_now [focus]
    python3 - "$HERE" "${1:-}" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
for v in nodes(dump()):
    left, top, right, bottom = v["bounds"]
    if (v["package"] == "io.github.eatheun.broady" and v["clickable"] == "true" and v["name"]
            and top > 190 and bottom - top >= 100 and (sys.argv[2] != "focus" or v["focused"] == "true")):
        print("%s@%d,%d" % (v["name"], left, top))
PY
}
wrong=0
wrong() { echo "WRONG: $*" >&2; wrong=$((wrong + 1)); }
# After a touch the grid must be at rest on the page given, with Broady in front; then the first page is up again.
stays_on() { # stays_on <page as grid_now prints it> <what was done>
    local now
    sleep 0.7
    now=$(grid_now)
    if in_front "$PKG/" && [ "$now" = "$1" ]; then echo "ok: $2"; else
        wrong "$2: the grid shows $(tr '\n' ' ' <<<"$now")"
        shot "drawer-wrong-$wrong"
    fi
    [ "$now" = "$PAGE1" ] && in_front "$PKG/" || first_page
}
first_page() {
    start_app true
    go_home
    open_drawer >/dev/null
    sleep 0.5
}
in_front() { # in_front <text>
    local windows
    windows=$(adb shell dumpsys window) || return 1
    grep -qF "$1" <<<"$(grep -F mCurrentFocus <<<"$windows")"
}
log "touches and keys on the grid"
# CI switches Android's animations off, and with them the slide between pages.
SCALE=$(retry adb shell settings get global animator_duration_scale | tr -d '\r')
retry adb shell settings put global animator_duration_scale 1
new_process
sleep 1
first_page
PAGE1=$(grid_now)
touch_it "d 0 1000 430 m 0 500 430 200 u 0"
sleep 0.7
PAGE2=$(grid_now)
[ -n "$PAGE1" ] && [ -n "$PAGE2" ] && [ "$PAGE1" != "$PAGE2" ] || fail "a swipe does not turn the page"
first_page
at() { sed 's/.*@\([0-9]*\),\([0-9]*\)$/\1 \2/'; } # where a cell of grid_now is
read -r CELL_X CELL_Y <<<"$(head -1 <<<"$PAGE1" | at)"
read -r END_X LOW_Y <<<"$(tail -1 <<<"$PAGE1" | at)"
ROW_Y=$((CELL_Y + 60)); CELL_X=$((CELL_X + 90)); END_X=$((END_X + 190)); LOW_Y=$((LOW_Y + 60))
# On the way to the second page no app comes by at the end of its lower row, which must have two at the most.
[ "$(wc -l <<<"$PAGE2")" -le 8 ] || fail "the second page has too many apps for a touch between them: $(tr '\n' ' ' <<<"$PAGE2")"
SLIDE="d 0 1000 $ROW_Y m 0 600 $ROW_Y 60 u 0 w 60"
touch_it "$SLIDE d 0 $END_X $LOW_Y w 40 u 0"
stays_on "$PAGE2" "a touch beside the apps during a slide"
touch_it "$SLIDE d 0 $CELL_X $ROW_Y w 900 u 0"
sleep 0.5
once "press Back" adb shell input keyevent KEYCODE_BACK
stays_on "$PAGE2" "a long press during a slide"
touch_it "d 0 1100 $ROW_Y m 0 400 $ROW_Y 500 m 0 700 $ROW_Y 60 u 0"
stays_on "$PAGE1" "a fling back after a drag"
touch_it "d 0 1000 $ROW_Y m 0 600 $ROW_Y 200 c"
stays_on "$PAGE1" "a touch that Android takes over"
touch_it "d 0 1100 $ROW_Y m 0 1000 $ROW_Y 300 w 100 d 1 500 $ROW_Y w 100 u 0 w 50 m 1 490 $ROW_Y 100 w 100 u 1"
stays_on "$PAGE1" "a drag that goes on with a second finger"
touch_it "d 0 $CELL_X $ROW_Y w 900 m 0 $((CELL_X + 600)) $ROW_Y 100 m 0 $CELL_X $ROW_Y 300 w 100 u 0"
once "press Back" adb shell input keyevent KEYCODE_BACK
stays_on "$PAGE1" "a finger that moves behind the app's menu"
mark_log
touch_it "d 0 $CELL_X $ROW_Y d 1 $((CELL_X + 190)) $ROW_Y w 60 u 1 u 0"
sleep 2
opened=$(since_mark ActivityTaskManager:I | grep -c "START u0.*LAUNCHER" || true)
if [ "$opened" -eq 1 ]; then echo "ok: two fingers on two apps open one"; else wrong "two fingers on two apps opened $opened"; fi
first_page

once "tap the Navigation tab" python3 "$HERE/tapbytext.py" "$(label tab_nav)" --exact
sleep 0.5
NAV=$(grid_now)
[ -n "$NAV" ] && [ "$(wc -l <<<"$NAV")" -le 12 ] || fail "no single page of navigation apps to swipe on"
for move in "$((CELL_X + 60)) $ROW_Y" "$CELL_X $((ROW_Y - 50))"; do
    touch_it "d 0 $CELL_X $((ROW_Y + 50)) m 0 $move 200 u 0"
    sleep 1
    if in_front "$PKG/"; then echo "ok: a swipe to $move on the only page opens nothing"; else
        wrong "a swipe to $move on the only page opened an app"
        start_app true
        sleep 1
        once "tap the Navigation tab" python3 "$HERE/tapbytext.py" "$(label tab_nav)" --exact
    fi
done
once "tap the All tab" python3 "$HERE/tapbytext.py" "$(label tab_all)" --exact
first_page
PAGE1=$(grid_now)

for _ in $(seq 1 10); do
    once "press a key" adb shell input keyevent KEYCODE_DPAD_DOWN
    [ -z "$(grid_now focus)" ] || break
done
[ -n "$(grid_now focus)" ] || fail "no app on the grid can be reached with keys"
once "press a key" adb shell input keyevent DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT DPAD_RIGHT
sleep 0.7
at=$(grid_now focus)
shot drawer-keys
if [ -n "$at" ] && [ "$(grid_now | sed 's/@.*//' | sort)" != "$(sed 's/@.*//' <<<"$PAGE1" | sort)" ]; then
    echo "ok: right at the end of a row turns the page, to $at"
else
    wrong "right at the end of a row turns no page: the focus is on '$at'"
fi
once "press a key" adb shell input keyevent DPAD_LEFT DPAD_LEFT DPAD_LEFT DPAD_LEFT DPAD_LEFT DPAD_LEFT
stays_on "$PAGE1" "left at the start of a row"

# Calendar goes from the list while a finger holds the page a little to the side, so that no long press comes.
HELD=$(retry adb shell pm list packages calendar | tr -d '\r' | sed -n 's/^package:\(com\.\(google\.\)\{0,1\}android\.calendar\)$/\1/p' | head -1)
[ -n "$HELD" ] || fail "no Calendar app to take off the list"
before=$(in_window drawer-window3.txt)
mark_log
touch_it "d 0 1000 $ROW_Y m 0 970 $ROW_Y 100 w 12000 u 0" &
finger=$!
sleep 1
retry adb shell pm disable-user "$HELD" >/dev/null || fail "could not disable Calendar"
for _ in $(seq 1 16); do
    lines=$(since_mark Broady:I) || fail "could not read the log"
    ! grep -q 'app list: read' <<<"$lines" || break
    sleep 0.5
done
grep -q 'app list: read' <<<"$lines" || fail "the app list was not read again without Calendar"
kill -0 "$finger" 2>/dev/null || fail "the finger was up before the app list was read"
gone=$(LC_ALL=C comm -23 <(echo "$before") <(in_window drawer-window4.txt) | wc -l)
kill -0 "$finger" 2>/dev/null || fail "the finger was up before the views were read"
if [ "$gone" -eq 0 ]; then echo "ok: an app list that changes waits for the finger"; else
    wrong "an app list that changed took $gone views away under the finger"
fi
wait "$finger" || fail "the finger did not come up"
wait_for python3 "$HERE/expecttext.py" Calendar --gone || wrong "the new app list is not shown once the finger is up"
retry adb shell pm enable "$HELD" >/dev/null || fail "could not enable Calendar"
wait_for python3 "$HERE/expecttext.py" Calendar || fail "Calendar did not come back"

touch_it "d 0 1000 $ROW_Y m 0 500 $ROW_Y 200 u 0"
sleep 0.7
with_two=$(in_window drawer-window5.txt | wc -l)
go_home
sleep 0.5
at_home=$(in_window drawer-window6.txt | wc -l)
echo "views in the window: $with_two with two pages, $at_home on Home after them"
if [ "$at_home" -lt "$with_two" ]; then echo "ok: the second page's cells are gone on Home"; else
    wrong "the second page's cells are still there on Home"
fi

# The emulator's own apps fill less than two pages.
FULL=36
listed() { # listed <-ge|-lt> <apps>: how many apps the newest read of the list since the mark found
    local lines n
    lines=$(since_mark Broady:I) || return 1
    n=$(sed -n 's/.*app list: read [0-9]* of \([0-9]*\) apps.*/\1/p' <<<"$lines" | tail -1)
    [ -n "$n" ] && [ "$n" "$1" "$2" ]
}
focused() { # the text or the description of what has the focus
    python3 - "$HERE" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
for v in nodes(dump()):
    if v["focused"] == "true":
        print(v["name"])
PY
}
enters() { # enters <key> <from where>: one press of it must bring the focus to an app of the third page, still at rest
    local at
    once "press a key" adb shell input keyevent "$1"
    sleep 0.5
    at=$(grid_now focus)
    if [ -n "$at" ] && grep -qxF -- "$at" <<<"$PAGE3"; then echo "ok: $2 a key goes to $at on the third page"; else
        wrong "$2 a key does not go to the apps of the third page: the focus is on '$(focused)'"
        shot "drawer-wrong-$wrong"
    fi
}
mark_log
retry adb install -r "$ENTRIES_APK" >/dev/null || fail "could not install the launcher entries"
wait_for listed -ge "$FULL" || fail "the app list does not fill three pages with the launcher entries"
first_page
one_page=$(grid_now)
SWIPE="d 0 1000 $ROW_Y m 0 500 $ROW_Y 200 u 0"
touch_it "$SWIPE"
sleep 0.7
two_pages=$(grid_now)
touch_it "$SWIPE"
sleep 0.7
PAGE3=$(grid_now)
[ "$one_page" != "$two_pages" ] && [ "$two_pages" != "$PAGE3" ] && [ "$(wc -l <<<"$PAGE3")" -eq 12 ] ||
    fail "two swipes do not lead to a full third page: $(tr '\n' ' ' <<<"$PAGE3")"
TAB=$(label tab_all)
for _ in $(seq 1 30); do
    once "press a key" adb shell input keyevent KEYCODE_TAB
    now=$(focused)
    [ "$now" != "$TAB" ] || break
done
[ "$now" = "$TAB" ] || fail "the tabs cannot be reached with keys: the focus is on '$now'"
enters KEYCODE_DPAD_DOWN "down from the tabs"
PLAYER=$(label cd_open_player)
for _ in $(seq 1 5); do
    now=$(focused)
    [[ $now != *"$PLAYER" ]] || break
    once "press a key" adb shell input keyevent KEYCODE_DPAD_DOWN
done
[[ $now = *"$PLAYER" ]] || fail "the mini player cannot be reached with keys: the focus is on '$now'"
enters KEYCODE_DPAD_UP "up from the mini player"
mark_log
retry adb uninstall "$ENTRIES" >/dev/null || fail "could not uninstall the launcher entries"
wait_for listed -lt "$FULL" || fail "the launcher entries are still in the app list"
retry adb shell settings put global animator_duration_scale "$SCALE"
[ "$wrong" -eq 0 ] || fail "$wrong of the touches and keys on the grid went wrong; see the lines above"

# ---------- recent apps first ----------
clock_leads() { # clock_leads [text]: Clock has the first cell, before Calendar, and every cell's name has the text
    python3 - "$HERE" "${1:-}" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
def cell(b):
    # As big as Clock's cell, but for a pixel of rounding.
    return abs(b[2] - b[0] - clock[2] + clock[0]) <= 2 and abs(b[3] - b[1] - clock[3] + clock[1]) <= 2
described = [(v["name"], v["bounds"]) for v in nodes(dump()) if v["name"]]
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
feed 28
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

# Where the keyboard starts, in pixels from the top: Android names what its window leaves free above the keys.
keyboard_top() {
    local windows
    windows=$(retry adb shell dumpsys window windows) || return 1
    python3 -c '
import re, sys
part = next(p for p in re.split(r"\n  Window #", sys.stdin.read()) if re.match(r"\d+ Window\{\S+ \S+ InputMethod\}", p))
frame = re.search(r"mFrame=\[-?\d+,(-?\d+)\]", part)
inset = re.search(r"mGivenContentInsets=\[\d+,(\d+)\]", part)
print(int(frame.group(1)) + int(inset.group(1)))' <<<"$windows"
}
above_keyboard() { # above_keyboard <row|empty>: a whole row of results with their names, or "No apps", is over the keys
    local top
    top=$(keyboard_top) || fail "could not read where the keyboard starts"
    python3 - "$HERE" "$1" "$top" "$(label apps_empty)" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
what, keys, empty = sys.argv[2], int(sys.argv[3]), sys.argv[4]
views = [v for v in nodes(dump()) if v["package"] == "io.github.eatheun.broady"]
if what == "row":
    found = [(v["name"], v["bounds"]) for v in views if v.get("long-clickable") == "true" and v["name"]
             and v["class"] == "android.widget.Button"]
else:
    found = [(v["text"], v["bounds"]) for v in views if v["text"] == empty]
print("the keyboard starts at %d; on screen: %s" % (keys, found))
# "No apps" stands in the middle of its view.
low = [b[3] if what == "row" else (b[1] + b[3]) // 2 + 12 for _, b in found]
sys.exit(not found or max(low) > keys)
PY
}
once "press Back" adb shell input keyevent KEYCODE_BACK
wait_for no_keyboard || fail "Back did not close the keyboard"
for size in 1280x720 1024x600; do
    log "parked, at $size: what is found shows above the keyboard"
    retry adb shell wm size "$size"
    sleep 4
    start_app true
    once "tap Home" python3 "$HERE/tapbytext.py" "$(label nav_home)" --exact
    sleep 1
    once "tap All Apps" python3 "$HERE/tapbytext.py" "$(label nav_apps)" --exact
    sleep 2
    if says apps_search_hint; then echo "ok: a new visit has an empty search"; else
        wrong "a new visit to All Apps shows the search before it"
        shot "drawer-old-search-$size"
        retry adb shell am force-stop "$PKG"
        start_app true
        sleep 4
        once "tap All Apps" python3 "$HERE/tapbytext.py" "$(label nav_apps)" --exact
        wait_for says apps_search_hint || fail "search is not on while the car is parked"
    fi
    # The magnifier is in the field, 28 units wide after 20 units of air.
    at=$(python3 - "$HERE" "$(label apps_search_hint)" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
box = next(v["bounds"] for v in nodes(dump()) if v["text"] == sys.argv[2])
print(box[0] + 34, (box[1] + box[3]) // 2)
PY
    ) || fail "the search field is not on screen"
    # shellcheck disable=SC2086
    once "tap the magnifier" adb shell input tap $at
    if wait_for keyboard; then echo "ok: the magnifier brings up the keyboard"; else
        wrong "a tap on the magnifier brought up no keyboard at $size"
        once "tap search" python3 "$HERE/tapbytext.py" "$(label apps_search_hint)" --exact
        wait_for keyboard || fail "a tap on search brought up no keyboard at $size"
    fi
    once "type in search" adb shell input text c
    sleep 2
    shot "drawer-found-$size"
    if above_keyboard row; then echo "ok: a whole row shows above the keyboard"; else
        wrong "the keyboard hides the names of the apps found at $size"
    fi
    once "type in search" adb shell input text zzz
    sleep 2
    shot "drawer-none-$size"
    if above_keyboard empty; then echo "ok: No apps shows above the keyboard"; else
        wrong "the keyboard hides the No apps message at $size"
    fi
    once "press Back" adb shell input keyevent KEYCODE_BACK
    wait_for no_keyboard || fail "Back did not close the keyboard"
    sleep 1
    shot "drawer-none-no-keyboard-$size"
    says tab_nav || wrong "the tabs did not come back with the keyboard gone at $size"
done
retry adb shell wm size 1280x720
sleep 4
new_process
sleep 1
first_page

log "parked, with Media chosen: a search covers every app"
wait_for says apps_search_hint || fail "search is not on while the car is parked"
selected_tab() { # selected_tab <string key>: that tab alone is selected
    python3 - "$HERE" "$(label "$1")" "$(label tab_all)" "$(label tab_nav)" "$(label tab_media)" "$(label tab_system)" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
on = [v["text"] for v in nodes(dump()) if v["text"] in sys.argv[3:] and v["selected"] == "true"]
print("selected tabs: %s" % on)
sys.exit(on != [sys.argv[2]])
PY
}
once "tap the Media tab" python3 "$HERE/tapbytext.py" "$(label tab_media)" --exact
wait_for selected_tab tab_media || fail "a tap on the Media tab did not select it"
once "tap search" python3 "$HERE/tapbytext.py" "$(label apps_search_hint)" --exact
wait_for keyboard || fail "a tap on search brought up no keyboard with Media chosen"
once "type in search" adb shell input text maps
if wait_for python3 "$HERE/expecttext.py" Maps; then echo "ok: maps finds Maps with Media chosen"; else
    wrong "maps does not find Maps with Media chosen"
fi
shot drawer-media-maps
once "press Back" adb shell input keyevent KEYCODE_BACK
wait_for no_keyboard || fail "Back did not close the keyboard"
if wait_for selected_tab tab_all; then echo "ok: the results are those of the All tab"; else
    wrong "All is not the tab selected after a search that covers every app"
fi
shot drawer-media-maps-no-keyboard
once "tap the Media tab" python3 "$HERE/tapbytext.py" "$(label tab_media)" --exact
if wait_for python3 "$HERE/expecttext.py" Maps --gone; then echo "ok: a tab tapped after that narrows the results"; else
    wrong "the Media tab does not narrow the results of a search"
fi
new_process
sleep 1
first_page

log "messages and menus"
cell_at() { # cell_at <app>: where it is on the grid
    grid_now | sed -n "s/^$1@\([0-9]*\),\([0-9]*\)\$/\1 \2/p" | head -1
}
long_press() { # long_press <app>
    local x y
    read -r x y <<<"$(cell_at "$1")"
    [ -n "$y" ] || fail "$1 is not on the grid"
    once "long press $1" adb shell input swipe $((x + 90)) $((y + 40)) $((x + 90)) $((y + 40)) 900
    wait_for says menu_hide || fail "the menu of $1 did not open"
}
player_top() {
    python3 - "$HERE" "$(label cd_open_player)" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
print(next(v["bounds"][1] for v in nodes(dump()) if v["content-desc"].endswith(sys.argv[2])))
PY
}
toast_low() { # the lower edge of the message on screen
    local windows
    windows=$(adb shell dumpsys window windows) || return 1
    python3 -c '
import re, sys
part = next(p for p in re.split(r"\n  Window #", sys.stdin.read()) if re.match(r"\d+ Window\{\S+ \S+ Toast\}", p))
print(re.search(r"mFrame=\[-?\d+,-?\d+\]\[-?\d+,(-?\d+)\]", part).group(1))' <<<"$windows"
}
top=$(player_top) || fail "the mini player is not on screen"
long_press Camera
at=$(python3 "$HERE/tapbytext.py" "$(label menu_hide)" --exact --where) || fail "no Hide in the menu"
# shellcheck disable=SC2086
once "tap Hide" adb shell input tap $at
sleep 0.7
shot drawer-hidden-message
low=$(toast_low) || fail "no message that Camera is hidden"
if [ "$low" -le "$top" ]; then echo "ok: the message ends at $low, above the mini player at $top"; else
    wrong "the message that an app is hidden ends at $low, over the mini player at $top"
fi
long_press Clock
mark_log
CLOCK=$(retry adb shell pm list packages deskclock | tr -d '\r' | sed -n '1s/^package://p')
retry adb shell pm disable-user "$CLOCK" >/dev/null || fail "could not disable Clock"
sleep 4
if says menu_hide; then
    wrong "the menu of an app that was removed stays up"
    shot drawer-removed-app
    once "press Back" adb shell input keyevent KEYCODE_BACK
else echo "ok: the menu of an app that was removed closes"; fi
retry adb shell pm enable "$CLOCK" >/dev/null || fail "could not enable Clock"
wait_for python3 "$HERE/expecttext.py" Clock || fail "Clock did not come back"
go_home
once "tap the empty shortcut" python3 "$HERE/tapbytext.py" "$(label shortcut_add)" --exact
wait_for python3 "$HERE/expecttext.py" Calendar || fail "the app picker is not up, or does not list Calendar"
at=$(python3 "$HERE/tapbytext.py" Calendar --exact --where) || fail "Calendar is not in the app picker"
retry adb shell pm disable-user "$HELD" >/dev/null || fail "could not disable Calendar"
# shellcheck disable=SC2086
once "tap Calendar in the picker" adb shell input tap $at
wait_for python3 "$HERE/expecttext.py" "$(label action_cancel)" --desc --gone || fail "a tap on Calendar did not close the app picker"
sleep 2
slots=$(retry adb shell "cat /data/data/$PKG/shared_prefs/shortcuts.xml 2>/dev/null; true") || fail "could not read the saved shortcuts"
if grep -qF "$HELD" <<<"$slots"; then wrong "an app removed while the shortcut picker was open was saved as a shortcut"; else
    echo "ok: an app removed while the shortcut picker was open is not saved"
fi
retry adb shell pm enable "$HELD" >/dev/null || fail "could not enable Calendar"
open_drawer >/dev/null
wait_for python3 "$HERE/expecttext.py" Calendar || fail "Calendar did not come back"
[ "$wrong" -eq 0 ] || fail "$wrong of the checks of search, messages and menus went wrong; see the lines above"
once "tap search" python3 "$HERE/tapbytext.py" "$(label apps_search_hint)" --exact
once "type in search" adb shell input text c
wait_for keyboard || fail "a tap on search brought up no keyboard while the car is parked"

log "moving off: the keyboard and the text go"
feed 28
wait_for no_keyboard || fail "the keyboard stayed up as the car moved off, or its state is unknown"
wait_for says apps_search_parked || fail "search stayed on as the car moved off"

log "speed unknown: search is off"
feed 0
wait_for says apps_search_hint || fail "search is not on again while the car is parked"
once "tap search again" python3 "$HERE/tapbytext.py" "$(label apps_search_hint)" --exact
once "type in search again" adb shell input text c
wait_for python3 "$HERE/expecttext.py" c || fail "search took no text while the car is parked"
retry adb shell wm size 1280x700
sleep 3
wait_for python3 "$HERE/expecttext.py" c || fail "All Apps lost the search text as it was built again"
retry adb shell wm size 1280x720
sleep 3
stop_feed
retry adb shell settings put secure location_mode 0
wait_for says apps_search_parked || fail "search stayed on with no speed"
retry adb shell settings put secure location_mode 3

# ---------- icons ----------
# Hide Broady behind Android's settings and print how many icons it let go of. Home shows at most six apps.
icons_held() {
    local line=
    mark_log
    retry adb shell am start -n com.android.settings/.Settings >/dev/null || fail "could not open Android's settings"
    for _ in $(seq 1 30); do
        line=$(since_mark Broady:I | grep -m1 -oE 'map tiles and [0-9]+ app icons') || true
        [ -z "$line" ] || break
        sleep 0.5
    done
    [ -n "$line" ] || fail "Broady did not log what it let go of as it was hidden"
    awk '{print $4}' <<<"$line"
}
log "only the icons on Home have pixels"
new_process
wait_for python3 "$HERE/expecttext.py" Settings || fail "the app list did not load: Home shows no Settings shortcut"
sleep 1
held=$(icons_held)
start_app true
sleep 2
open_drawer >/dev/null
once "swipe to the second page" adb shell input swipe 1000 430 300 430 200
sleep 1
go_home
sleep 1
shot drawer-left
held_after=$(icons_held)
# All Apps is still built, with the cells of its first page, and the picker lists the same apps. An empty shortcut opens it.
start_app true
sleep 2
once "tap the empty shortcut" python3 "$HERE/tapbytext.py" "$(label shortcut_add)" --exact
wait_for python3 "$HERE/expecttext.py" Calendar || fail "the app picker is not up, or does not list Calendar"
shot drawer-picker
once "press Back" adb shell input keyevent KEYCODE_BACK
wait_for python3 "$HERE/expecttext.py" Calendar --gone || fail "the app picker did not close"
sleep 1
held_picker=$(icons_held)
echo "icons with pixels on Home: $held, $held_after after All Apps, and $held_picker after the app picker"
[ "$held" -ge 1 ] && [ "$held" -le 6 ] || fail "$held icons had pixels on Home, which shows 1 to 6 apps"
[ "$held_after" -le "$held" ] || fail "All Apps was left and kept the pixels of icons: $held_after, against $held before it"
[ "$held_picker" -le "$held" ] || fail "the app picker was closed and kept the pixels of icons: $held_picker, against $held before it"

# ---------- app changes ----------
# Calendar is installed over itself, which Android tells as an update.
CALENDAR=$(retry adb shell pm list packages calendar | tr -d '\r' | sed -n 's/^package:\(com\.\(google\.\)\{0,1\}android\.calendar\)$/\1/p' | head -1)
[ -n "$CALENDAR" ] || fail "no Calendar app to update"
CALENDAR_APK=$(retry adb shell pm path "$CALENDAR" | tr -d '\r' | sed -n '1s/^package://p')
retry adb shell cp "$CALENDAR_APK" /data/local/tmp/calendar.apk || fail "could not copy the Calendar app"
update_calendar() { retry adb shell pm install -r /data/local/tmp/calendar.apk >/dev/null || fail "could not update Calendar"; }
reads() { # the app list reads logged since the mark
    local lines
    lines=$(since_mark Broady:I) || fail "could not read the log"
    grep -oE 'app list: read [0-9]+ of [0-9]+ apps' <<<"$lines" || true
}
# The emulator's own apps change now and then, which adds a read, so another try is let through. Two reads for one
# update would come every time. While Broady is hidden no change may be read, so a read then has no other try.
log "an app updated while Broady is shown is read once"
start_app true
for try in 1 2 3; do
    sleep 3
    mark_log
    update_calendar
    sleep 6
    seen=$(reads)
    echo "$seen"
    if [[ $seen =~ ^"app list: read 1 of "[0-9]+" apps"$ ]]; then break; fi
    [ "$try" -lt 3 ] || fail "one updated app was not read once and alone"
done
log "an app updated while Broady is hidden is read once it is shown"
for try in 1 2 3; do
    icons_held >/dev/null
    sleep 3
    mark_log
    update_calendar
    sleep 6
    seen=$(reads)
    [ -z "$seen" ] || fail "the app list was read while Broady was hidden: $seen"
    start_app true
    sleep 4
    seen=$(reads)
    echo "$seen"
    if [ "$(grep -c . <<<"$seen")" = 1 ]; then break; fi
    [ "$try" -lt 3 ] || fail "the app list was not read once when Broady was shown again"
done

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
