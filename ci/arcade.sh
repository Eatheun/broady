#!/bin/bash
# Checks and screenshots of the arcade on an Android 10 (API 29) emulator, 160 dpi. Shell and
# adb only. It runs in a CI job of its own, beside ci/screenshots.sh and with the same build: a
# debug build with the right-to-left test language in it.
#
# Use: bash ci/arcade.sh
#   Builds the APK first when build/broady.apk is missing, installs it, picks English, closes the first-run card,
#   then checks, in order:
#     off by default  Home has no Arcade button, and nothing of the arcade is in the window
#     the switch      Settings, Advanced has an Arcade row; On puts the button on Home
#     the passes      in English by day and by night, Indonesian, the right-to-left test
#                     language, at the largest text size and in high contrast: the button on
#                     Home, the list, and each game in the middle of a saved game, played on
#                     by a tap, with a picture of each. A move in Gem Swap must score. Every
#                     clickable must have a spoken description, and no two may partly overlap
#                     or leave the screen
#     letting go      leaving a game for its list, for Home, for All Apps and for another app
#                     must each log that the game was let go and leave no view of the arcade in
#                     the window; the game must wait in the list, and come back up with Broady
#     the power goes  Broady killed in the middle of each game: the move or the brick, and the new
#                     record, must be on the disk and come back, with a picture of Gem Swap before
#                     and after
#     standing still  a game in which nothing moves draws no frame, nor does Settings after a
#                     ball was left flying
#     next turn       with ci/simapp navigating, a picture of a game with the turn beside it
#     1920x720        a picture of the list, which must start and end where the cards of Home do, as measured
#                     on it (ci/check_edges.py), with its mini player in view
#     1024x600        no layout's bar has room for the button: All Apps has a tile for the
#                     arcade and is marked while it is up. In Column the list and each game, where
#                     the move in Gem Swap is a slide of the piece that is picked; in Solid, whose
#                     bar along the top leaves a lower field, the list, Brick Break and Liquid Tubes.
#                     Under a format 1 Home the list and Settings must start and end where the mini
#                     player of All Apps does, with a picture of the list
#     StrictMode      no disk or exec work on the main thread in any of this
#   Pictures and raw output are kept in $PERF_OUT (perf-out/ by default), and Android's log too when
#   the run fails or Android itself goes down; ci/applog.sh names the files. The script exits non-zero
#   when a check fails.
#
# The emulator must already be running, on an image that allows `adb root` (google_apis).
set -euo pipefail

PKG=io.github.eatheun.broady
ACT="$PKG/.HomeActivity"
SIM_PKG=net.osmand
DATA="/data/data/$PKG/shared_prefs"

HERE=$(dirname "$(readlink -f "$0")")
ROOT=$(dirname "$HERE")
OUT=${PERF_OUT:-$ROOT/perf-out}
APK=$ROOT/build/broady.apk
SIM_APK="$HERE/simapp/build/sim.apk"
EN="$ROOT/res/values/strings.xml"
STRINGS=$EN
GAMES=(match3 breakout tubes)
mkdir -p "$OUT"
TMP=$(mktemp -d)

fail() { echo "FAILED: $*" >&2; exit 1; }
log() { echo "== $*"; }
label() { python3 "$HERE/strkey.py" "$STRINGS" "$1"; }

# mark_log and since_mark: each step puts a mark in the log, and reads only what comes after the last one.
. "$HERE/applog.sh"
. "$HERE/firstlanguage.sh"
trap 'keep_on_exit $?; rm -rf "$TMP"' EXIT

# Try a command up to 20 times, half a second apart.
wait_for() {
    for _ in $(seq 1 20); do
        if "$@" >/dev/null 2>&1; then return 0; fi
        sleep 0.5
    done
    return 1
}

# ---------- emulator ready ----------
adb wait-for-device
booted() { [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; }
for _ in $(seq 1 30); do if wait_for booted; then break; fi; done
retry booted || fail "the emulator did not finish booting"
[ "$(retry adb shell getprop ro.kernel.qemu | tr -d '\r')" = 1 ] || fail "the device is not an emulator"
retry adb root >/dev/null || true
adb wait-for-device
[ "$(retry adb shell id -u | tr -d '\r')" = 0 ] || fail "adb is not root; writing the preferences needs it"
for scale in window_animation_scale transition_animation_scale animator_duration_scale; do
    retry adb shell settings put global "$scale" 0 || fail "could not set $scale"
done
retry adb shell settings put system accelerometer_rotation 0 || fail "could not switch auto-rotate off"
retry adb shell settings put system user_rotation 0 || fail "could not set the rotation"
retry adb shell settings put secure location_mode 0 || fail "could not switch location off"
retry adb shell wm size 1280x720 || fail "could not set the screen size"
retry adb shell wm density 160 || fail "could not set the screen density"
W=1280 H=720

# ---------- install ----------
[ -f "$APK" ] || BROADY_DEBUG=1 bash "$ROOT/build.sh" >/dev/null || fail "build.sh failed"
retry adb install -r "$APK" >/dev/null || fail "could not install the APK"
retry adb shell pm clear "$PKG" >/dev/null || fail "could not clear Broady's data"
retry adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION || fail "could not grant fine location"
retry adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION || fail "could not grant coarse location"
retry adb shell cmd notification allow_listener "$PKG/$PKG.NotifListener" || fail "could not allow the notification listener"

# ---------- what is logged ----------
logged() { grep -qF "$1" <<<"$(since_mark Broady:I)"; }

# ---------- what is on screen ----------
on_screen() { python3 "$HERE/expecttext.py" "$@" 2>/dev/null; }
off_screen() { python3 "$HERE/expecttext.py" "$@" --gone; } # fails too when the screen cannot be read
tap() { once "tap: $1" python3 "$HERE/tapbytext.py" "$@" --exact; } # tap <text> [--desc]
in_front() { grep -qE "mCurrentFocus=.* $PKG/" <<<"$(retry adb shell dumpsys window)"; }

# Broady's window, whose bar shows that it was read, holds no view of the arcade's, shown or not.
no_arcade_views() {
    local window
    window=$(retry adb shell dumpsys activity "$ACT") && grep -qF "$PKG.cards.Shell{" <<<"$window" &&
        ! grep -qF "$PKG.arcade." <<<"$window"
}

open_app() {
    mark_log
    start_app true
    wait_for logged "Home drawn" || fail "Home was not drawn"
    sleep 2
}

picture() { # picture <name>: of a screen on which every control has a spoken description
    in_front || fail "$1: Broady is not in front, or it crashed"
    screencap "$OUT/arcade-$1.png"
    python3 "$HERE/pngcheck.py" "$OUT/arcade-$1.png" "$W" "$H" || fail "the picture $1 has a problem"
    python3 "$HERE/check_a11y.py" || fail "$1: a control has no spoken description"
}

shot() { # shot <name>: a picture of a screen that does not scroll, whose controls also keep apart
    picture "$1"
    python3 "$HERE/check_overlap.py" "$W" "$H" || fail "$1: controls overlap or leave the screen"
}

# Where to tap the field of the open game, as "x y", at two shares of its width and height in thousandths. The field
# is the one view described by the game's name alone.
field_at() { # field_at <game> <x> <y>
    python3 - "$HERE" "$(label "$1_name")" "$2" "$3" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
at = [v["bounds"] for v in nodes(dump()) if v["content-desc"] == sys.argv[2] and not v["text"]]
if len(at) != 1:
    sys.exit("%d fields of %r" % (len(at), sys.argv[2]))
l, t, r, b = at[0]
print(l + (r - l) * int(sys.argv[3]) // 1000, t + (b - t) * int(sys.argv[4]) // 1000)
PY
}
tap_field() { # tap_field <game> <x> <y>
    local at
    at=$(field_at "$@") || fail "could not find the field of $1"
    once "tap the field of $1" adb shell input tap $at
}

# ---------- preferences ----------
# Written the way the app writes them, so each pass starts from a known state. A stop in the middle of a save leaves
# the app's backup of the file, which Android would put back over what is written here, so that goes first.
write_prefs() { # write_prefs <file name> <line>...
    local name=$1
    shift
    printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" "$@" "</map>" > "$TMP/$name"
    retry adb push "$TMP/$name" "/sdcard/$name" >/dev/null || fail "could not push $name"
    retry adb shell "rm -f $DATA/$name.bak && cat /sdcard/$name > $DATA/$name && chown \$(stat -c %u:%g $DATA) $DATA/$name && chmod 660 $DATA/$name && restorecon $DATA/$name" ||
        fail "could not write $name"
    retry adb shell rm -f "/sdcard/$name" || fail "could not remove the pushed $name"
}

# A game of each half way, for the field Solid leaves at this size, and what is played next: Gem Swap's piece in
# the fourth row and fifth column lines up three with the one after it, and the first of the Liquid Tubes pours into
# the fifth.
saved_games() { # saved_games <Gem Swap's board>
    write_prefs arcade.xml "<string name=\"match3.kept\">$1</string>" '<int name="match3.value" value="1240" />' \
        '<int name="match3.record" value="8310" />' \
        '<string name="breakout.kept">230,2,0,11111111111110110111110000101110000001100000000100</string>' \
        '<int name="breakout.value" value="230" />' '<int name="breakout.record" value="1260" />' \
        '<string name="tubes.kept">9,13222000333.111.2...0...</string>' '<int name="tubes.value" value="9" />' \
        '<int name="tubes.record" value="4" />'
}
WIDE_BOARD=10x7,1240,3202401423414412401324214203241200402320342031241314432034243131421103
SMALL_BOARD=8x7,1240,03234413343232422141204443322001304004002203022310103440

start_with() { # start_with <Gem Swap's board> [name=value ...]: Broady with the arcade on and these choices
    local board=$1 kv lines=()
    shift
    retry adb shell am force-stop "$PKG" || fail "could not stop Broady"
    for kv in advanced=true arcade=true "$@"; do
        case ${kv#*=} in
            true|false) lines+=("<boolean name=\"${kv%%=*}\" value=\"${kv#*=}\" />") ;;
            *) lines+=("<string name=\"${kv%%=*}\">${kv#*=}</string>") ;;
        esac
    done
    write_prefs ui.xml "${lines[@]}"
    saved_games "$board"
    open_app
}

# ---------- a game, opened and played on ----------
open_game() { # open_game <game>
    tap "$(label "$1_name")"
    wait_for logged "arcade: opened $1" || fail "$1 did not open"
    sleep 1
}

play() { # play <game> <Gem Swap's columns>
    case $1 in
        # Pick the piece, and take the picture with it picked.
        match3) tap_field match3 $((4500 / $2 + 1)) 500 ;;
        # The ball flies for a second or so.
        breakout) tap_field breakout 300 900; sleep 0.7 ;;
        # Pour, then pick a tube up for the picture.
        tubes) tap_field tubes 90 500; tap_field tubes 750 500; sleep 0.5
            # The tenth pour, in the digits of the language: ar-XB writes them as Arabic does.
            on_screen 10 || on_screen ١٠ || fail "a pour did not count"
            tap_field tubes 250 500 ;;
    esac
    sleep 0.3
}

# The score Gem Swap was saved with, as the language of the pass writes it on screen. Whether ar-XB has the digits of
# Arabic or of English depends on the locale data of the image.
saved_score() { # saved_score <pass>
    local n written=(1,240)
    case $1 in
        in) written=(1.240) ;;
        arxb) written=(1,240 ١٬٢٤٠) ;;
    esac
    for n in "${written[@]}"; do
        if on_screen "$n"; then echo "$n"; return 0; fi
    done
    return 1
}

arcade_shots() { # arcade_shots <pass> <Gem Swap's columns> [game ...]: the list, and each game, or these, in play
    local game score from to games=("${@:3}")
    [ $# -gt 2 ] || games=("${GAMES[@]}")
    on_screen "$(label match3_line)" || fail "$1: the list of games did not come up"
    shot "$1-list"
    for game in "${games[@]}"; do
        mark_log
        open_game "$game"
        play "$game" "$2"
        shot "$1-$game"
        if [ "$game" = match3 ]; then
            score=$(saved_score "$1") || fail "$1: Gem Swap does not show the score it was saved with"
            from=$(field_at match3 $((4500 / $2 + 1)) 500) || fail "could not find the field of match3"
            to=$(field_at match3 $((5500 / $2 + 1)) 500) || fail "could not find the field of match3"
            if [ "$1" = small ]; then once "slide a piece of Gem Swap" adb shell input swipe $from $to 300
            else once "tap a piece of Gem Swap" adb shell input tap $to; fi
            sleep 2
            off_screen "$score" || fail "$1: a swap that lines up three did not score"
        fi
        tap "$(label arcade_all)"
        wait_for logged "arcade: let go of $game" || fail "$1: $game was not let go for the list"
    done
}

take_pass() { # take_pass <name> <strings file> [name=value ...]
    log "pass $1"
    STRINGS=$2
    start_with "$WIDE_BOARD" "${@:3}"
    shot "$1-home"
    tap "$(label nav_arcade)"
    sleep 1
    arcade_shots "$1" 10
}

# ---------- off by default, and the switch ----------
log "off by default"
open_app
first_language || fail "the language step is not up at the first start"
if on_screen "$(label firstrun_title)"; then tap "$(label action_done)"; sleep 2; fi
off_screen "$(label nav_arcade)" --desc || fail "Home has an Arcade button before the arcade was switched on"
no_arcade_views || fail "the window holds a view of the arcade before it was opened"

log "the switch in Settings"
tap "$(label nav_settings)"
sleep 2
# A slow page is waited for; the tap is not made again.
wait_for on_screen "$(label settings_theme_title)" || fail "Settings did not open"
tap "$(label settings_advanced_title)"
wait_for on_screen "$(label settings_arcade_desc)" || fail "the Advanced page did not open"
tap "$(label settings_advanced_title)" --desc
sleep 2
picture settings
tap "$(label settings_arcade_title), $(label settings_arcade_desc)" --desc
sleep 2
on_screen "$(label nav_arcade)" --desc || fail "the bar has no Arcade button once the arcade is on"
tap "$(label nav_home)"
sleep 2
on_screen "$(label nav_arcade)" --desc || fail "Home has no Arcade button once the arcade is on"
no_arcade_views || fail "the window holds a view of the arcade before it was opened"

# ---------- the passes ----------
take_pass day "$EN" lang=en
take_pass night "$EN" lang=en theme=dark
take_pass in "$ROOT/res/raw/carried_in.properties" lang=in
take_pass arxb "$EN" lang=ar-XB
take_pass largetext "$EN" lang=en textSize=large
take_pass contrast "$EN" lang=en highContrast=true
STRINGS=$EN

# ---------- letting go ----------
gone() { # gone <after what>
    wait_for logged "arcade: let go of breakout" || fail "Brick Break was not let go after $1"
    sleep 1
    no_arcade_views || fail "the window still holds a view of the arcade after $1"
}
# A screen that scrolls shows its scroll bar as it comes up, and Android fades that out from 1.2 s to 1.45 s later, a
# frame at a time. So the count starts once the screen that came up is at rest.
frames() { # frames: how many Broady draws in 5 s
    sleep 2
    retry adb shell dumpsys gfxinfo "$PKG" reset >/dev/null || fail "could not start the count of frames"
    sleep 5
    retry adb shell dumpsys gfxinfo "$PKG" > "$OUT/arcade-gfxinfo.txt" || fail "could not read the count of frames"
    awk '/^Total frames rendered:/ {print $4; exit}' "$OUT/arcade-gfxinfo.txt"
}
# A ball flies for two seconds or so before it is lost, and reading the screen waits for it to rest. So what leaves the
# game is found before the ball is sent off, and tapped while it flies.
fly() { # fly [control]: Brick Break with its ball flying, left by a tap on the control
    local ball leave=
    tap "$(label nav_arcade)"
    sleep 1
    mark_log
    open_game breakout
    ball=$(field_at breakout 300 900) || fail "could not find the field of breakout"
    if [ $# -gt 0 ]; then
        leave=$(python3 "$HERE/tapbytext.py" "$(label "$1")" --exact --where) || fail "could not find $1"
        leave=" && input tap $leave"
    fi
    once "send off the ball${1:+, then tap $(label "$1")}" adb shell "input tap $ball$leave"
}

log "leaving a flying ball for Home, All Apps and another app"
start_with "$WIDE_BOARD" lang=en
fly nav_home
gone "Home"
tap "$(label nav_arcade)"
sleep 1
# Its score may have grown by a brick, so only the words are looked for.
python3 "$HERE/tapbytext.py" "$(label arcade_carry_score | sed 's/%1.*//')" --where >/dev/null || fail "the game that was left does not wait in the list"
shot waiting
tap "$(label nav_home)"
sleep 1
fly nav_apps
gone "All Apps"
fly
retry adb shell am start -W -a android.settings.SETTINGS >/dev/null || fail "could not open the Android settings"
gone "another app"
mark_log
start_app true
wait_for logged "arcade: opened breakout" || fail "the game did not come back up with Broady"
sleep 1
shot back

# A head unit goes off with the engine: nobody leaves the game, and Broady gets no word of it. SIGKILL does the same to
# the process. Each record starts where the game does, so the first move or brick beats it; that of Liquid Tubes counts
# solved puzzles, and a pour leaves it.
log "the power goes in the middle of a game"
on_disk() { # on_disk <game> <value|record>
    retry adb shell cat "$DATA/arcade.xml" | sed -n "s/.*name=\"$1\\.$2\" value=\"\\([0-9]*\\)\".*/\\1/p"
}
power_goes() { # power_goes <game> <number it starts with> <game as it is saved>
    local pid value record
    retry adb shell am force-stop "$PKG" || fail "could not stop Broady"
    write_prefs arcade.xml "<string name=\"$1.kept\">$3</string>" "<int name=\"$1.value\" value=\"$2\" />" \
        "<int name=\"$1.record\" value=\"$2\" />"
    open_app
    tap "$(label nav_arcade)"
    sleep 1
    open_game "$1"
    case $1 in
        match3) tap_field match3 451 500; tap_field match3 551 500; sleep 3; shot power-before ;;
        # Under a whole wall the ball meets a brick at once, and that is written down 2 s later or when the ball is lost.
        breakout) tap_field breakout 300 900; sleep 5 ;;
        tubes) tap_field tubes 90 500; tap_field tubes 750 500; sleep 2 ;;
    esac
    pid=$(pid_now)
    [ -n "$pid" ] || fail "Broady is not running"
    retry adb shell kill -9 "$pid" || fail "could not kill Broady"
    value=$(on_disk "$1" value) record=$(on_disk "$1" record)
    echo "$1 started at $2; on the disk after the kill: $value, record $record"
    [ "${value:-0}" -gt "$2" ] || fail "$1 lost what was played when the power went"
    [ "$1" = tubes ] || [ "${record:-0}" -ge "$value" ] || fail "$1 lost its new record when the power went"
}
power_goes breakout 230 "230,2,0,$(printf '1%.0s' $(seq 50))"
power_goes tubes 9 9,13222000333.111.2...0...
power_goes match3 1240 "$WIDE_BOARD"
score=$(python3 -c 'import sys; print(format(int(sys.argv[1]), ","))' "$(on_disk match3 value)")
retry adb shell am force-stop "$PKG" || fail "could not stop Broady"
open_app
tap "$(label nav_arcade)"
sleep 1
open_game match3
on_screen "$score" || fail "Gem Swap does not carry on with the score it had when the power went"
shot power-after

log "standing still"
tap "$(label arcade_all)"
sleep 1
open_game match3
still=$(frames)
echo "frames in 5 s of a Gem Swap in which nothing moves: $still"
[ "$still" -le 5 ] || fail "Gem Swap draws while nothing moves"
tap "$(label arcade_all)"
sleep 1
tap "$(label nav_home)"
sleep 1
fly nav_settings
gone "Settings"
left=$(frames)
echo "frames in 5 s of Settings after a ball was left flying: $left"
[ "$left" -le 5 ] || fail "something still draws after the arcade was left"

# ---------- the next turn beside a game ----------
# The simulator changes its notification every second, so the screen is never idle, which reading it waits for: the
# game is opened first, and the turn is checked in the picture.
log "the next turn beside a game"
[ -f "$SIM_APK" ] || bash "$HERE/simapp/build.sh" >/dev/null || fail "the simapp build failed"
adb uninstall "$SIM_PKG" >/dev/null 2>&1 || true
retry adb install -r "$SIM_APK" >/dev/null || fail "could not install the simapp"
for game in match3 breakout; do
    theme=light
    [ "$game" = match3 ] || theme=dark
    start_with "$WIDE_BOARD" lang=en theme="$theme"
    tap "$(label nav_arcade)"
    sleep 1
    open_game "$game"
    retry adb shell am start-foreground-service -n "$SIM_PKG/.Sim" >/dev/null || fail "could not start the navigation simulator"
    sleep 5
    in_front || fail "Broady is not in front with a route on"
    screencap "$OUT/arcade-turn-$game.png"
    retry adb shell am force-stop "$SIM_PKG" || fail "could not stop the navigation simulator"
done
retry adb uninstall "$SIM_PKG" >/dev/null || fail "could not uninstall the simapp"

# ---------- 1920x720 ----------
log "a wide screen, where the list has the edges of Home"
W=1920
retry adb shell wm size "${W}x${H}" || fail "could not set the screen size"
retry adb shell settings put global policy_control "immersive.navigation=$PKG:immersive.preconfirms=$PKG" || fail "could not hide the navigation bar"
start_with "$WIDE_BOARD" lang=en layout=solid
speed=$(python3 "$HERE/check_edges.py" "$W" --card "$(label nav_hint)") || fail "could not measure the first card of Home"
media=$(python3 "$HERE/check_edges.py" "$W" --card "$(label media_nothing_playing)") || fail "could not measure the last card of Home"
tap "$(label nav_arcade)"
sleep 1
on_screen "$(label match3_line)" || fail "the list of games did not come up at ${W}x$H"
on_screen "$(label media_nothing_playing)" || fail "the list of games at ${W}x$H does not show its mini player"
shot wide-list
python3 "$HERE/check_edges.py" "$W" "${speed% *}" "${media#* }" "$(label nav_home)" || fail "the list of games at ${W}x$H does not have the edges of Home"

# ---------- 1024x600 ----------
log "a small screen, where the way in is a tile in All Apps"
W=1024 H=600
retry adb shell wm size "${W}x${H}" || fail "could not set the screen size"
small_arcade() { # small_arcade <pass> <layout> <its name> <its variant>: the arcade of a layout, opened from All Apps
    start_with "$SMALL_BOARD" lang=en layout="$2"
    logged "Home layout $3, variant $4, at ${W}x$H units" || fail "$1: Home does not use $3"
    off_screen "$(label nav_arcade)" --desc || fail "$1: the bar has an Arcade button it has no room for"
    tap "$(label nav_apps)"
    sleep 2
    picture "$1-apps"
    tap "$(label nav_arcade)"
    sleep 1
}
small_arcade small column Column 1
arcade_shots small 8
small_arcade small-solid solid Solid 0
arcade_shots small-solid 9 breakout tubes

# The stage is scaled on this screen and the arcade is not, so a gap in the wrong units shows.
log "a format 1 Home, where the list has the edges of All Apps and Settings"
LOOK="/sdcard/Android/data/$PKG/files"
printf '%s\n' '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}]}' > "$TMP/layout.json"
retry adb shell mkdir -p "$LOOK" >/dev/null || fail "could not make Broady's folder: $LOOK"
retry adb push "$TMP/layout.json" "$LOOK/layout.json" >/dev/null || fail "could not put layout.json in Broady's folder"
start_with "$SMALL_BOARD" lang=en
logged "Home layout of format 1, variant 0, at ${W}x$H units, from layout.json" || fail "Home does not use the format 1 layout"
tap "$(label nav_apps)"
sleep 2
edges=$(python3 "$HERE/check_edges.py" "$W" --card "$(label media_nothing_playing)") || fail "could not measure the mini player of All Apps"
tap "$(label nav_arcade)"
sleep 1
on_screen "$(label match3_line)" || fail "the list of games did not come up under a format 1 Home"
shot format-1-list
python3 "$HERE/check_edges.py" "$W" $edges "$(label nav_home)" || fail "under a format 1 Home the list of games does not have the edges of All Apps"
tap "$(label nav_settings)"
sleep 2
on_screen "$(label settings_theme_title)" || fail "Settings did not come up under a format 1 Home"
python3 "$HERE/check_edges.py" "$W" $edges "$(label nav_home)" || fail "under a format 1 Home Settings does not have the edges of All Apps"
retry adb shell rm -f "$LOOK/layout.json" || fail "could not remove layout.json"

# ---------- StrictMode ----------
log "StrictMode in the arcade"
start_with "$SMALL_BOARD" lang=en layout=column
logged "StrictMode enabled" || fail "StrictMode is not on: this needs a debug build (BROADY_DEBUG=1)"
tap "$(label nav_apps)"
sleep 2
mark_log
tap "$(label nav_arcade)"
sleep 1
for game in "${GAMES[@]}"; do
    open_game "$game"
    play "$game" 8
    tap "$(label arcade_all)"
    sleep 1
done
tap "$(label nav_home)"
sleep 2
pid=$(pid_now)
[ -n "$pid" ] || fail "Broady is not running"
strict=$(since_mark StrictMode:D) || fail "could not read what StrictMode logged in the arcade"
strict=$(awk -v pid="$pid" '$3 == pid' <<<"$strict")
if grep -qF 'StrictMode policy violation' <<<"$strict"; then
    printf '%s\n' "$strict" >&2
    fail "StrictMode reported a disk or exec violation on the main thread in the arcade"
fi

! crashed || fail "Broady crashed"
echo "arcade: PASS"
