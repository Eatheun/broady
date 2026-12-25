#!/bin/bash
# Screenshots on an Android 10 emulator (API 29, 1280x720 landscape, 160 dpi).
#
# This header is the one list of what the screenshots job takes and checks; CONTRIBUTING.md and
# docs/ARCHITECTURE.md point here. Change it with the checks.
#
# Flow: install the APK (a debug build, so StrictMode is on), grant permissions, check that
# StrictMode reports no disk or exec violation at start or resume, close the first-run card
# that the first start shows, then use the Settings buttons the way a user does: choose Light and Dark, save
# the three screens in the dark theme, tap each Speedometer button, which alone must then be
# selected (ci/check_choice.py), and change the language with the Language row.
# After that, for each pass, start the app with the pass's preferences and save Home, All
# Apps and Settings: its everyday rows, which must be 8 or fewer and fit on one screen with
# Advanced off (ci/check_settings.py), its Layout and Permissions pages, and its last rows with Advanced
# on. The passes are English, Indonesian, the
# right-to-left test language ar-XB, the largest text size, and the high-contrast theme.
# Then comes the Home screen in the dark high-contrast theme.
#
# Last, the look files. A layout.json put in Broady's own folder must change Home; a layout in the
# layouts folder there must be offered in Settings, go on Home as it is tapped and be saved as the pick,
# and give way to Column once its file is gone; a
# broken theme.css must leave the built-in theme, a broken layout.json must bring up the
# built-in fallback layout, Column, and Home must still open; and a damaged setting that
# makes the shortcuts card throw as it is attached must leave that card out, and Home must
# still open. Then the custom cards: a broken card.json and a card whose script throws
# must leave Home up, Home must come back with its card and read no card file on the main thread
# when the unit's language changes while Broady is hidden, a card's file is saved or Home was
# dropped behind Settings, a card whose script loops forever, once its page has loaded or from
# the start, must be taken off with Home still usable, "Not now" must leave a note that
# asks again on a tap, "Not now" on the system command warning must still approve the rest
# of a card, a card's web view must live only while the card is on screen, three kills while a
# card loads must turn recovery mode on while a kill once it has stayed up counts for nothing, and recovery
# mode must load no card and use the built-in look whatever files are in Broady's folder, with the row
# that ends it in Settings while Advanced is off. With Advanced off, an
# approved card must not load, and an update from a Broady without that switch must start with it on
# for a unit that has a card, with the card still approved.
#
# Then Home is hidden behind another app and shown again: Broady must say it let go of its app
# icons, and Home must come back the same below the clock and date, every pixel to within a few
# levels a channel but for a few at the corners of shapes the icons' redraw clips (ci/samepng.py).
#
# Then the Auto theme must follow the sun at a geo fix: light where it is solar noon,
# dark where it is solar midnight, and light again. Then the map, with made-up tiles kept in
# Broady's folder and named in tiles.json (ci/maptiles.py): they must show, muted in the
# theme's colours, by day and by night, and the map must draw no frame for a parked car's
# fixes, which move it by under a pixel, and draw again for a move of a few pixels.
#
# Then the curated layouts, Solid, Dock and Column, picked as Settings saves it, each at 1280x720 and
# 1024x600 with the navigation bar hidden and at 1280x720 with it, a 1280x672 window, by day and at
# 1280x720 by night too, with All Apps; Solid and Dock also by night at 1024x600: Home must log the
# layout it used and its variant, and no two controls may partly overlap or leave the screen
# (ci/check_overlap.py). At 1024x600 the Layout page must offer all three, by day and by night. Then the
# shortcuts card there, in Solid and in a layout of one's own that has favourites too, with five
# shortcuts saved, at both text sizes: it must show the first four and not the fifth, the favourites must
# be the same four in the same order, and what is saved must not change. Then Home under each curated
# layout, and under Solid and Dock at 1024x600 too, while ci/simapp navigates and plays music, so the size
# lint judges the turn panels and the like button too.
#
# Finally, a fresh install: the first-run card must come up, by day and by night, one tap each in it must
# make Broady the home screen, allow location and allow notification access, a tap on each curated
# layout must put it on Home, the card must offer all three at 1024x600 too, Done must bring up Home, and a
# grant taken back must bring the card back. Advanced must start off. The run logs the taps it took in
# Broady and in Android's own screens. After that the emulator boots again with location
# off, and Home, which Broady now is, must show the position saved before the boot.
#
# Broady's buttons and screen checks are resolved from the strings files by key
# (ci/strkey.py), and Android's own dialogs by resource-id (ci/tapbyid.py), so the
# script works in every language. ar-XB is Android's pseudo-locale and is a check only.
# The APK needs a res/values-ar-rXB/strings.xml for it, which the workflow adds
# before this build; it is not in the repository, so a normal build never offers it.
#
# Android's log is kept with the screenshots when the run fails or Android itself goes down; ci/applog.sh names the files.
#
# Fails when the app crashes, is not in front, the screen is not the one expected, the
# screenshot size is wrong, the screenshot is blank, a setting is not stored, the last
# Settings row cannot be scrolled to, a clickable or adjustable control has no spoken
# description (ci/check_a11y.py), the right-to-left layout is wrong (ci/check_rtl.py), or Home
# does not come back the same after being hidden (ci/samepng.py).
# The F13 size lint runs on Home in a debug build of the app and logs its verdict: a clickable under 76 units or
# text under 24 units fails the run here, as does a layout that does not load as expected.
# The run stops too when Android's own system server restarted under it, and says that no check of Broady failed.
#
# Pixel comparison against golden images does not exist yet; that is a later change.
# The emulator location is switched off, so weather, city and the live map do not change
# the pictures; only the Auto theme, map and boot checks switch it on, and back off after.
# The clock and date still follow the time the screenshot is taken.
set -euo pipefail

PKG=io.github.eatheun.broady
ACT="$PKG/.HomeActivity"
WANT_W=1280
WANT_H=720
DPI=160

HERE=$(dirname "$(readlink -f "$0")")
ROOT=$(dirname "$HERE")
SHOTS="$ROOT/shots"
OUT=$SHOTS
PREFS="/data/data/$PKG/shared_prefs/ui.xml"
CARD_PREFS="/data/data/$PKG/shared_prefs/cards.xml"
CARD_MARK="/data/data/$PKG/files/card-loading"
APK="$ROOT/build/broady.apk"
EN="$ROOT/res/values/strings.xml"
ID="$ROOT/res/values-in/strings.xml"
mkdir -p "$SHOTS"

fail() { echo "FAILED: $*" >&2; exit 1; }
log() { echo "== $*"; }

# With mark_log and since_mark each check reads only what was logged since its own start.
. "$HERE/applog.sh"
trap 'keep_on_exit $?' EXIT

# ---------- emulator ready ----------
log "waiting for the emulator"
adb wait-for-device
for _ in $(seq 1 150); do
    if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then break; fi
    sleep 2
done
if [ "$(retry adb shell getprop sys.boot_completed | tr -d '\r')" != "1" ]; then
    fail "the emulator did not finish booting"
fi

# The google_apis image is rooted; the script needs root to write each pass's preferences.
retry adb root >/dev/null || true
adb wait-for-device

retry adb shell settings put global window_animation_scale 0 >/dev/null
retry adb shell settings put global transition_animation_scale 0 >/dev/null
retry adb shell settings put global animator_duration_scale 0 >/dev/null

# ---------- 1280x720 landscape at 160 dpi ----------
retry adb shell settings put system accelerometer_rotation 0
retry adb shell settings put system user_rotation 0
retry adb shell wm size "${WANT_W}x${WANT_H}"
retry adb shell wm density "$DPI"
applied() { retry adb shell wm "$1" | tr -d '\r' | sed -n '$s/.*: //p'; }
size=$(applied size)
density=$(applied density)
[ "$size @ $density" = "${WANT_W}x${WANT_H} @ $DPI" ] ||
    fail "screen is $size @ ${density}dpi, it must be ${WANT_W}x${WANT_H} @ ${DPI}dpi"
log "screen $size @ ${density}dpi"

# Android's own system server can die on CI's emulator. It starts again by itself, but without the screen size set above,
# and with Broady closed. Every opening of Broady checks for that, so the run stops with the reason.
android_starts() { retry adb shell getprop sys.system_server.start_count | tr -d '\r'; }
STARTS=$(android_starts)
same_android() {
    local now
    now=$(android_starts) || fail "could not read how often Android's system server started"
    [ "$now" = "$STARTS" ] ||
        fail "Android's own system server restarted during the run, which undoes the screen size; it is not a check of Broady that failed"
}

# ---------- install, permissions, no real location ----------
log "installing the APK"
[ -f "$APK" ] || fail "the APK is missing at $APK"
retry adb install -r "$APK" >/dev/null || fail "could not install the APK"

log "granting permissions"
retry adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION
retry adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION
retry adb shell appops set "$PKG" WRITE_SETTINGS allow
retry adb shell cmd notification allow_listener "$PKG/$PKG.NotifListener"

log "switching location off"
retry adb shell settings put secure location_mode 0
[ "$(retry adb shell settings get secure location_mode | tr -d '\r')" = 0 ] || fail "location could not be switched off"

mark_log

TMP=$(mktemp -d)
trap 'keep_on_exit $?; rm -rf "$TMP"' EXIT

# The strings file of the pass in progress; ar-XB has no strings of its own, so it
# reads the English file and shows the English interface in a mirrored layout.
STRINGS=$EN

# The on-screen text of a string key in the language of the current pass.
label() { python3 "$HERE/strkey.py" "$STRINGS" "$1"; }

# Write a ui preferences file in the format the app reads at start. Pure, no adb, so
# the format can be checked without a device.
prefs_xml() { # prefs_xml <file> [name=value ...]
    local xml=$1 kv name value
    shift
    {
        printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>"
        printf '%s\n' "<map>"
        for kv in "$@"; do
            name=${kv%%=*} value=${kv#*=}
            case $name in
                highContrast|reducedMotion|advanced) printf '    <boolean name="%s" value="%s" />\n' "$name" "$value" ;;
                *) printf '    <string name="%s">%s</string>\n' "$name" "$value" ;;
            esac
        done
        printf '%s\n' "</map>"
    } > "$xml"
}

# Stop the app, write its ui preferences, so the pass starts from a known state. The
# file is the one the app made itself when a Settings button was tapped, written in place
# so it keeps its owner and the app can still store settings. Needs adb root; the
# google_apis image has it. The custom-card state is reset the same way: no approvals, no
# recent crashes, and recovery mode only when RECOVERY=true. Advanced is off unless the pass
# names it.
apply_prefs() { # [RECOVERY=true] apply_prefs [name=value ...]
    local xml="$TMP/ui.xml" cards="$TMP/cards.xml"
    retry adb shell am force-stop "$PKG" >/dev/null || fail "could not stop Broady"
    retry adb shell rm -f "$CARD_MARK" || fail "could not remove the mark of a loading card"
    case " $* " in *" advanced="*) ;; *) set -- "$@" advanced=false ;; esac
    prefs_xml "$xml" "$@"
    printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" \
        "    <boolean name=\"recovery\" value=\"${RECOVERY:-false}\" />" "</map>" > "$cards"
    retry adb push "$xml" /sdcard/broady-pass.xml >/dev/null || fail "could not push the preferences file"
    retry adb shell "cat /sdcard/broady-pass.xml > $PREFS" ||
        fail "could not write the preferences; adb root must work on this emulator"
    retry adb push "$cards" /sdcard/broady-cards.xml >/dev/null || fail "could not push the custom-card state"
    retry adb shell "if [ -f $CARD_PREFS ]; then cat /sdcard/broady-cards.xml > $CARD_PREFS; fi" ||
        fail "could not write the custom-card state"
    adb shell rm -f /sdcard/broady-pass.xml /sdcard/broady-cards.xml >/dev/null 2>&1 || true
}

# The stored value is read as proof that a Settings button really works.
check_pref() { # check_pref <name> <value>
    local xml got=""
    for _ in 1 2 3 4 5; do
        xml=$(adb shell cat "$PREFS" || true)
        got=$(sed -n "s/.*<string name=\"$1\">\([^<]*\)<.*/\1/p" <<<"$xml")
        if [ "$got" = "$2" ]; then return 0; fi
        sleep 1
    done
    fail "the stored $1 is '$got', it must be '$2'"
}

open_app() {
    retry adb shell am start -n "$ACT" >/dev/null || fail "could not open $ACT"
    sleep 12
    same_android
}

check_alive() {
    local window
    ! crashed || fail "the app crashed"
    window=$(retry adb shell dumpsys window) || fail "could not read which app is in front"
    if ! grep -qE "mCurrentFocus=.* $PKG/$PKG\.HomeActivity\}" <<<"$window"; then
        grep 'mCurrentFocus' <<<"$window" >&2 || true
        fail "the app is not in front"
    fi
}

# Buttons are found by their text, so the script needs neither the stage scale nor the
# system bar layout. The text comes from the strings file of the current pass.
tap_text() {
    once "tap: $*" python3 "$HERE/tapbytext.py" "$@"
}

tap_key() { # tap_key <string key> [tapbytext flags]
    local key=$1; shift
    tap_text "$(label "$key")" "$@"
}

# Open Settings from the shell. A slow page is waited for; the tap is not made again.
open_settings() {
    tap_key nav_settings --exact
    sleep 4
    for _ in $(seq 1 10); do
        if python3 "$HERE/expecttext.py" "$(label settings_advanced_title)" 2>/dev/null; then return 0; fi
        sleep 1
    done
    fail "Settings did not open"
}

# A clickable or adjustable control with no spoken description fails the run.
check_a11y() {
    python3 "$HERE/check_a11y.py" || fail "a control has no spoken description"
}

# The app wrote this to the log since the last mark. A log that cannot be read fails the run: it must not pass for one
# without the line.
logged() { # logged <text>
    local lines
    lines=$(since_mark Broady:I) || fail "could not read the log"
    grep -qF "$1" <<<"$lines"
}

# The F13 size lint, logged by Home each time it is laid out: any Home laid out since the last
# mark that failed it fails the run, and at least one must have passed.
check_home_sizes() {
    if logged "Home size check failed"; then
        since_mark Broady:I | grep -F "Home size check" >&2 || true
        fail "Home has a clickable under 76 units or text under 24 units"
    fi
    logged "Home size check OK" || fail "Home did not log its size check"
}

shot() { # shot <name> <string key that only appears on that screen>
    local file="$SHOTS/$1.png"
    check_alive
    python3 "$HERE/expecttext.py" "$(label "$2")" || fail "wrong screen for screenshot $1"
    screencap "$file"
    python3 "$HERE/pngcheck.py" "$file" "$WANT_W" "$WANT_H" || fail "screenshot $1 has a problem"
    check_a11y
    log "screenshot $1 ($(stat -c%s "$file") bytes)"
}

# Swipe Settings until a row is on screen. x=640 is clear of a start shell on either side
# and of the buttons in the rows.
scroll_to() { # scroll_to <string key> <swipe from y> <swipe to y> [swipe ms]
    local row
    row=$(label "$1")
    for _ in 1 2 3; do
        once "swipe" adb shell input swipe 640 "$2" 640 "$3" "${4:-300}"
        sleep 2
        if python3 "$HERE/expecttext.py" "$row"; then return 0; fi
    done
    fail "the Settings row '$row' is not on screen after 3 swipes"
}

# Switch Advanced with its row in Settings, and check the rows that leaves.
set_advanced() { # set_advanced <on|off>
    tap_text "$(label settings_advanced_title), $(label "toggle_$1")" --exact
    sleep 3
    check_settings "$1"
}

check_settings() { # check_settings <on|off> [label of the row recovery mode adds with Advanced off]
    python3 "$HERE/check_settings.py" "$(label settings_advanced_title)" "$@" || fail "Settings shows the wrong rows"
}

# Settings as it opens, with Advanced off: every row, on one screen. Then the Layout and Permissions
# pages, and the last rows with Advanced on, which is switched off again. Together the pictures show every row.
shot_settings() { # shot_settings <name>
    check_settings off
    shot "settings-$1" settings_advanced_title
    tap_text "$(label settings_layout_title), Solid" --exact
    sleep 3
    shot "settings-layout-$1" settings_menu_pos_title
    tap_key action_go_back --exact
    sleep 3
    tap_text "$(label settings_permissions_title), $(label action_open)" --exact
    sleep 3
    shot "settings-permissions-$1" settings_android_title
    tap_key action_go_back --exact
    sleep 3
    set_advanced on
    scroll_to settings_report_title 600 120
    shot "settings-advanced-$1" settings_devmode_title
    set_advanced off
}

take_pass() { # take_pass <name> <strings file> [preference name=value ...]
    local name=$1
    STRINGS=$2
    shift 2
    log "pass $name"
    apply_prefs "$@"
    mark_log
    open_app
    check_home_sizes
    # The app opens on the Home screen, so the first screenshot is taken right there.
    shot "home-$name" shortcuts_title
    tap_key nav_apps --exact
    sleep 4
    shot "apps-$name" tab_nav
    open_settings
    shot_settings "$name"
}

# A start shell must be on the given side of a mirrored Settings screen, and on it only once.
check_rtl() { # check_rtl <left|right>
    python3 "$HERE/check_rtl.py" "$(label nav_apps)" "$1" "$(label settings_menu_pos_title)" "$WANT_W" ||
        fail "the right-to-left layout is wrong"
}

LOOK="/sdcard/Android/data/$PKG/files"

# ci/simapp: the test-only music and navigation simulator, which can also change the unit's language.
SIM_PKG=net.osmand
SIM_APK="$HERE/simapp/build/sim.apk"
install_sim() {
    [ -f "$SIM_APK" ] || bash "$HERE/simapp/build.sh" >/dev/null || fail "the simapp build failed"
    adb uninstall "$SIM_PKG" >/dev/null 2>&1 || true
    retry adb install -r "$SIM_APK" >/dev/null || fail "could not install the simapp"
}

put_look() { # put_look <file name> <text>
    mkdir -p "$(dirname "$TMP/$1")"
    printf '%s\n' "$2" > "$TMP/$1"
    adb shell mkdir -p "$(dirname "$LOOK/$1")" >/dev/null 2>&1 || true
    retry adb push "$TMP/$1" "$LOOK/$1" >/dev/null || fail "could not put $1 in Broady's folder"
}

clear_look() {
    retry adb shell rm -rf "$LOOK/theme.css" "$LOOK/layout.json" "$LOOK/layouts" "$LOOK/tiles.json" "$LOOK/tiles" >/dev/null ||
        fail "could not clear Broady's folder"
}

# ---------- StrictMode: no disk or exec work on the main thread ----------
# This job builds with BROADY_DEBUG=1, so HomeActivity switches StrictMode on at the start of onCreate.
# Start, hide behind another app and resume, then fail on any violation StrictMode logged for Broady's
# process in that window; a getprop run shows as a disk read of its output. Only Broady's process is
# read, so StrictMode lines from other apps on the emulator do not count. A release build carries no
# StrictMode code at all.
log "StrictMode at start and resume"
mark_log
open_app
check_alive
retry adb shell am start -a android.settings.SETTINGS >/dev/null || fail "could not open the Android settings for the StrictMode resume check"
sleep 4
open_app
check_alive
logged "StrictMode enabled" ||
    fail "StrictMode was not enabled in the debug build"
pid=$(pid_now)
[ -n "$pid" ] || fail "Broady's process was not found for the StrictMode check"
strict=$(retry adb logcat -d --pid="$pid" -s StrictMode:D) || fail "could not read what StrictMode logged"
if grep -qF 'StrictMode policy violation' <<<"$strict"; then
    printf '%s\n' "$strict" >&2
    fail "StrictMode reported a disk or exec violation on the main thread at start or resume"
fi

# ---------- the first-run card ----------
# The first start on a fresh emulator has no stored settings, so the first-run card must be up over Home. Done
# closes it, and nothing is taken back during the run, so it stays closed. The first run
# itself, from a fresh install, is checked last.
log "closing the first-run card"
open_app
python3 "$HERE/expecttext.py" "$(label firstrun_title)" || fail "the first-run card is not up at the first start"
tap_key action_done --exact
sleep 2
! python3 "$HERE/expecttext.py" "$(label firstrun_title)" 2>/dev/null || fail "Done did not close the first-run card"

# ---------- Settings buttons ----------
# No setting is stored yet: the emulator's own language, English, and the light theme.
log "choosing the theme"
open_app
open_settings
tap_key theme_light --exact
check_pref theme light
tap_key theme_dark --exact
check_pref theme dark
sleep 4
shot_settings dark
tap_key nav_home --exact
sleep 4
shot home-dark shortcuts_title
tap_key nav_apps --exact
sleep 4
shot apps-dark tab_nav

log "choosing the speedometer"
open_settings
# km/h first, so that each tap after it is a change: the emulator's own locale starts on mph.
for key in unit_kmh unit_mph toggle_off unit_kmh; do
    tap_text "$(label settings_speedo_title), $(label "$key")" --exact
    sleep 2
    python3 "$HERE/check_choice.py" "$(label settings_speedo_title)" "$(label "$key")" \
        "$(label unit_kmh)" "$(label unit_mph)" "$(label toggle_off)" ||
        fail "the Speedometer row does not show the button just tapped"
    if [ "$key" = unit_mph ]; then shot settings-speedometer-mph settings_speedo_title; fi
done

log "choosing the language"
tap_key lang_follow --exact
sleep 2
STRINGS=$ID
tap_key language_name --exact
check_pref lang in
sleep 4
python3 "$HERE/expecttext.py" "$(label settings_layout_title)" || fail "the Language row did not change the language"
check_alive

# ---------- passes ----------
# English is the default language; Indonesian is the first translation. ar-XB is the
# right-to-left check only. The largest text size and the high-contrast theme run in
# English, on top of the default settings.
take_pass en "$EN" lang=en
take_pass in "$ID" lang=in
take_pass arxb "$EN" lang=ar-XB
# The menu position, on the Layout page, moves a shell on the start edge only, so the side is checked under
# Column, the curated layout with that shell.
log "right-to-left menu position, under Column"
apply_prefs lang=ar-XB layout=column
open_app
open_settings
tap_text "$(label settings_layout_title), Column" --exact
sleep 3
check_rtl left
tap_key side_right --exact
sleep 4
check_rtl right
take_pass largetext "$EN" lang=en textSize=large
take_pass contrast "$EN" lang=en highContrast=true

log "dark high contrast"
apply_prefs lang=en theme=dark highContrast=true
open_app
shot home-dark-contrast shortcuts_title

# ---------- look files and a card that throws ----------
STRINGS=$EN

on_screen() { # on_screen <string key>
    python3 "$HERE/expecttext.py" "$(label "$1")" 2>/dev/null
}

log "a layout file of its own, saved with a byte-order mark first"
apply_prefs lang=en
put_look layout.json $'\xEF\xBB\xBF''{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "speed", "x": 20, "y": 218, "w": 264, "h": 140}]}'
open_app
check_alive
on_screen nav_hint || fail "Home does not show the speed panel the layout file names"
! on_screen shortcuts_title || fail "Home did not follow the layout file: the shortcuts are still there"

log "a layout in the layouts folder, picked in Settings"
clear_look
apply_prefs lang=en
put_look layouts/errands.json '{"format": 2, "name": "Errands", "shell": {"edge": "bottom", "items": ["home", "apps", "settings"]}, "home": [{"card": "speed", "col": 1, "row": 1, "cols": 3, "rows": 2}]}'
put_look layouts/broken.json '{"format": 2'
mark_log
open_app
on_screen shortcuts_title || fail "a layout in the layouts folder changed Home before it was picked"
open_settings
tap_text "$(label settings_layout_title), Solid" --exact
sleep 3
logged "layouts/broken.json is not offered: it is not a JSON object" ||
    fail "the broken file in the layouts folder was not reported in the log"
tap_text "$(label settings_layout_title), Errands" --exact
sleep 3
logged "Home layout Errands, variant 0, at " || fail "a tap on a layout in the layouts folder did not put it on Home"
check_pref layout layouts/errands.json
shot settings-layout-folder settings_menu_pos_title
tap_key nav_home --exact
sleep 4
shot home-layout-folder nav_hint
check_home_sizes
! on_screen shortcuts_title || fail "Home did not follow the layout picked from the layouts folder"
retry adb shell am force-stop "$PKG"
mark_log
open_app
logged "units, from layouts/errands.json" || fail "the layout picked from the layouts folder did not outlive a restart"
retry adb shell am force-stop "$PKG"
retry adb shell rm -f "$LOOK/layouts/errands.json" || fail "could not remove the picked layout"
mark_log
open_app
check_alive
logged "layouts/errands.json is not used at " || fail "the missing picked layout was not reported in the log"
logged "Home layout Column, variant 0, at " || fail "Column did not come up for a picked layout whose file is gone"
clear_look

log "a broken theme and a broken layout"
apply_prefs lang=en
put_look theme.css 'day { text: red; }'
put_look layout.json '{"format": 1, "default": [{"id": "nope"'
mark_log
open_app
# A layout that cannot be used brings up the built-in fallback, Column: drive and media,
# no shortcuts.
shot home-broken-look media_no_music
! on_screen shortcuts_title || fail "the broken layout.json did not bring up the built-in fallback"
logged "theme.css was not read" || fail "the broken theme.css was not reported in the log"
logged "layout.json is not used at " || fail "the broken layout.json was not reported in the log"
logged "Home layout Column, variant 0, at " || fail "the built-in fallback did not come up for the broken layout.json"
clear_look

log "a card that throws as it is attached"
apply_prefs lang=en shortcutsFolded=broken
mark_log
open_app
check_alive
on_screen nav_hint || fail "Home did not open without the shortcuts card"
! on_screen shortcuts_title || fail "the shortcuts card that throws was not left out"
logged "the shortcuts card was left out" || fail "the card that throws was not reported in the log"
apply_prefs lang=en

# Custom cards: a broken card.json and a card whose script throws must both leave Home up, with the
# rest of the layout standing. The cards come from examples/cards, as a user would put them in.
# Every one of these runs with Advanced on; without it no card loads, which is checked after them.
log "custom cards: a broken card.json"
CARDS="$LOOK/cards"
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:hello", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}'
adb shell mkdir -p "$CARDS/hello" >/dev/null 2>&1 || true
printf '{\n  "format": 1,\n  "id": "hello\n}\n' > "$TMP/card.json"
retry adb push "$TMP/card.json" "$CARDS/hello/card.json" >/dev/null || fail "could not put a broken card.json"
apply_prefs lang=en advanced=true
mark_log
open_app
check_alive
on_screen shortcuts_title || fail "Home did not open with a broken card.json"
logged "card.json is broken at line" || fail "the broken card.json was not reported in the log"

log "custom cards: a script that throws"
adb shell rm -rf "$CARDS/hello" >/dev/null 2>&1 || true
adb shell mkdir -p "$CARDS/crashy" >/dev/null 2>&1 || true
retry adb push "$ROOT/examples/cards/crashy/." "$CARDS/crashy/" >/dev/null || fail "could not put the crashy card"
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:crashy", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}'
apply_prefs lang=en advanced=true
mark_log
open_app
# The card asks first; once it is allowed, its script runs, is denied the volume it never
# listed, and throws.
tap_key card_approve_button --exact
sleep 6
check_alive
on_screen shortcuts_title || fail "Home did not stay up with the crashing card"
logged "card crashy script error" || fail "the crashing card's script did not run"

# A card whose script loops forever must be taken off, with Home up and usable. The watchdog
# asks every 10 seconds, and the stuck page does not answer.
check_loop() { # check_loop <card id> <folder with the card's files>
    adb shell mkdir -p "$CARDS/$1" >/dev/null 2>&1 || true
    retry adb push "$2/." "$CARDS/$1/" >/dev/null || fail "could not put the $1 card"
    put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:'"$1"'", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}'
    apply_prefs lang=en advanced=true
    mark_log
    open_app
    tap_key card_approve_button --exact
    sleep 30
    check_alive
    logged "card $1 stopped responding" || fail "the $1 card, which loops forever, was not stopped"
    on_screen shortcuts_title || fail "Home did not stay up with the $1 card, which loops forever"
    tap_key nav_apps --exact
    sleep 4
    on_screen tab_nav || fail "Home did not stay usable with the $1 card, which loops forever"
    tap_key nav_home --exact
    sleep 2
    adb shell rm -rf "$CARDS/$1" >/dev/null 2>&1 || true
}

log "custom cards: a script that loops forever once the page has loaded"
adb shell rm -rf "$CARDS/crashy" >/dev/null 2>&1 || true
check_loop loop "$ROOT/examples/cards/loop"

log "custom cards: a script that loops from the start, while the page loads"
mkdir -p "$TMP/loopstart"
printf '{"format": 1, "id": "loopstart", "title": "Loop from the start (test card)", "permissions": []}\n' > "$TMP/loopstart/card.json"
printf '<!DOCTYPE html>\n<html><body><p>Loop from the start</p>\n<script>while (true) { }</script>\n</body></html>\n' > "$TMP/loopstart/index.html"
check_loop loopstart "$TMP/loopstart"

log "custom cards: Not now asks again on a tap, and Not now on the system command warning still approves the rest"
mkdir -p "$TMP/sys"
printf '{"format": 1, "id": "sys", "title": "System test", "permissions": ["speed", "system-commands"]}\n' > "$TMP/sys/card.json"
printf '<!DOCTYPE html>\n<html><body><p>System test</p></body></html>\n' > "$TMP/sys/index.html"
adb shell mkdir -p "$CARDS/sys" >/dev/null 2>&1 || true
retry adb push "$TMP/sys/." "$CARDS/sys/" >/dev/null || fail "could not put the system test card"
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:sys", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}'
apply_prefs lang=en advanced=true
mark_log
open_app
tap_key card_deny_button --exact
sleep 2
on_screen card_denied || fail "Not now did not leave a note on the card"
tap_key card_denied --exact
sleep 2
tap_key card_approve_button --exact
sleep 2
on_screen card_sys_warn_title || fail "system commands were not asked about separately"
tap_key card_deny_button --exact
sleep 4
check_alive
logged "card sys approved without system commands" ||
    fail "Not now on the system command warning did not approve the card without them"

# The web view lives only while the card is on screen: Home shown and Broady in front. Choosing
# a theme in Settings rebuilds Settings and drops Home behind it, and that must not start the card
# either.
log "custom cards: the web view lives only while the card is on screen"
adb shell rm -rf "$CARDS/sys" >/dev/null 2>&1 || true
adb shell mkdir -p "$CARDS/hello" >/dev/null 2>&1 || true
retry adb push "$ROOT/examples/cards/hello/." "$CARDS/hello/" >/dev/null || fail "could not put the hello card"
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:hello", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}'
apply_prefs lang=en theme=dark advanced=true
mark_log
open_app
tap_key card_approve_button --exact
sleep 4
logged "card hello web view made" || fail "the card made no web view on Home"
mark_log
open_settings
logged "card hello web view let go" || fail "the card kept its web view behind Settings"
# Only what the rebuild does may count: the log is read again from once the card is off screen, not
# while Home still showed it, when making a web view is allowed.
mark_log
tap_key theme_light --exact
check_pref theme light
sleep 4
! logged "card hello web view made" || fail "a rebuild behind Settings started the card's web view"
tap_key nav_home --exact
sleep 4
logged "card hello web view made" || fail "the card did not start again when Home came back"
mark_log
retry adb shell am start -a android.settings.SETTINGS >/dev/null || fail "could not open the Android settings"
sleep 4
logged "card hello web view let go" || fail "the card kept its web view with another app in front"
mark_log
open_app
check_alive
logged "card hello web view made" || fail "the card did not start again when Broady came back"

# Every Home build must leave the card's files to a background thread: after the unit's language changes while
# Broady is hidden, after a card's file is saved while Home is up, and when Home, dropped behind Settings, is
# opened again. StrictMode names the stack of each read, so any with the card check in it, on the main thread,
# fails this. Each change must bring up one Home, with the card.
log "custom cards: every Home build checks them off the main thread"
card_shot() { # card_shot <name>
    local file="$SHOTS/$1.png"
    check_alive
    screencap "$file"
    python3 "$HERE/pngcheck.py" "$file" "$WANT_W" "$WANT_H" || fail "screenshot $1 has a problem"
    log "screenshot $1 ($(stat -c%s "$file") bytes)"
}
one_home() { # one_home <after what>
    local lines built strict
    lines=$(since_mark Broady:I) || fail "could not read the log"
    built=$(grep -cF "Home built" <<<"$lines" || true)
    [ "$built" = 1 ] || fail "$built Homes were built after $1, it must be 1"
    strict=$(since_mark StrictMode:D) || fail "could not read StrictMode's lines from the log"
    if grep -qE 'CustomCards\.load\(|CardStore\.load\(' <<<"$strict"; then
        printf '%s\n' "$strict" >&2
        fail "a custom card was checked on the main thread after $1"
    fi
}
unit_language() { # unit_language <tag> <as Android logs it>
    retry adb shell am broadcast -f 0x20 -n "$SIM_PKG/.Language" --es tag "$1" >/dev/null || fail "could not send the language"
    local config
    for _ in $(seq 1 15); do
        config=$(adb shell dumpsys activity | grep -F "mGlobalConfiguration" || true)
        if grep -qF "$2" <<<"$config"; then return 0; fi
        sleep 1
    done
    fail "the unit's language did not change to $1"
}
install_sim
retry adb shell settings put global hidden_api_policy 1 >/dev/null
retry adb shell pm grant "$SIM_PKG" android.permission.CHANGE_CONFIGURATION || fail "could not let the simapp change the language"
retry adb shell appops set "$SIM_PKG" WRITE_SETTINGS allow

# Broady follows the unit's language here.
apply_prefs theme=light advanced=true
mark_log
open_app
logged "StrictMode enabled" || fail "StrictMode was not enabled for the custom card builds"
tap_key card_approve_button --exact
sleep 4
card_shot custom-card-before
retry adb shell am start -a android.settings.SETTINGS >/dev/null || fail "could not open the Android settings"
sleep 4
mark_log
unit_language id-ID in_ID
STRINGS=$ID
open_app
on_screen shortcuts_title || fail "Home did not follow the unit's language, changed while it was hidden"
one_home "a language change while hidden"
logged "card hello web view made" || fail "the card did not come back after a language change while hidden"
card_shot custom-card-language-hidden

mark_log
printf '#card { border: 12px solid red; }\n' > "$TMP/edit.css"
cat "$ROOT/examples/cards/hello/style.css" "$TMP/edit.css" > "$TMP/style.css"
retry adb push "$TMP/style.css" "$CARDS/hello/style.css" >/dev/null || fail "could not save the card's style"
sleep 6
on_screen card_approve_button || fail "the saved card did not come up, to be approved again"
one_home "a card's file was saved"
tap_key card_approve_button --exact
sleep 4
card_shot custom-card-file-saved

open_settings
tap_key theme_dark --exact
check_pref theme dark
sleep 4
mark_log
tap_key nav_home --exact
sleep 6
on_screen shortcuts_title || fail "Home did not open again after it was dropped"
one_home "Home was dropped and opened again"
logged "card hello web view made" || fail "the card did not come back after Home was dropped"
card_shot custom-card-home-dropped

STRINGS=$EN
unit_language en-US en_US
retry adb shell settings delete global hidden_api_policy >/dev/null
retry adb uninstall "$SIM_PKG" >/dev/null || fail "could not uninstall the simapp"
apply_prefs lang=en theme=dark advanced=true
open_app
tap_key card_approve_button --exact
sleep 4

# The hello card is approved and on Home now. Off, Advanced must take it off and keep it from loading
# at the next start too, with its files and approval kept.
log "Advanced off: no custom card loads"
open_settings
mark_log
set_advanced off
tap_key nav_home --exact
sleep 4
on_screen shortcuts_title || fail "Home did not open with Advanced off"
logged "custom card hello not loaded: Advanced is off" || fail "Home did not leave the card out with Advanced off"
retry adb shell am force-stop "$PKG"
mark_log
open_app
check_alive
on_screen shortcuts_title || fail "Home did not open at a start with Advanced off"
logged "custom card hello not loaded: Advanced is off" || fail "the start with Advanced off did not leave the card out"
! logged "card hello web view made" || fail "the card's web view was made with Advanced off"

# An update from a Broady without the switch: the same saved files, without its value.
log "an update with a custom card in use: Advanced starts on, and the card is still approved"
retry adb shell am force-stop "$PKG"
retry adb shell "grep -v 'name=\"advanced\"' $PREFS > /sdcard/broady-pass.xml && cat /sdcard/broady-pass.xml > $PREFS" ||
    fail "could not take the Advanced value out of the preferences"
stored=$(retry adb shell cat "$PREFS") || fail "could not read the preferences"
! grep -qF 'name="advanced"' <<<"$stored" || fail "the Advanced value is still in the preferences"
mark_log
open_app
check_alive
logged "Advanced starts on" || fail "Advanced did not start on for a unit that uses a custom card"
logged "card hello web view made" || fail "the card in use did not come up after the update"
! on_screen card_approve_button || fail "the card in use asked for approval again after the update"

# A crash Java never sees, such as a page that takes Broady's own process down on Android 7: the process is
# killed outright, so no exception is marked, and all that is left is the mark of the card that was loading.
# The hello card is approved and on Home now, and its mark must go once it has loaded and stayed up.
# Android starts Broady again by itself as soon as it is killed, so what the killed process logged and what the
# new one logs are told apart by the process, not by a mark in the log.
log "custom cards: a kill once a card has stayed up is no crash, and three while it loads turn recovery mode on"
marked() {
    local there
    there=$(retry adb shell "[ ! -e $CARD_MARK ] || echo yes") || fail "could not look for the mark of a loading card"
    grep -q '^yes' <<<"$there"
}
RUN=$(pid_now)
[ -n "$RUN" ] || fail "Broady is not running before the kills"
kill_and_open() {
    local old=$RUN
    retry adb shell kill -9 "$old" >/dev/null || fail "could not kill Broady"
    for _ in $(seq 1 60); do RUN=$(pid_now); [ "$RUN" = "$old" ] || break; sleep 0.5; done
    # Home too, not only the process: Android may start that for the notification listener alone.
    retry adb shell am start -n "$ACT" >/dev/null || fail "could not open $ACT"
    for _ in $(seq 1 60); do
        RUN=$(pid_now)
        if [ -n "$RUN" ] && [ "$RUN" != "$old" ]; then return 0; fi
        sleep 0.5
    done
    fail "Broady did not start again after a kill"
}
for _ in $(seq 1 30); do marked || break; sleep 1; done
! marked || fail "the mark of a loading card is still there after the card stayed up"
kill_and_open
wait_logged_by "$RUN" "card hello web view made" || fail "the card did not start again after a kill"
! logged_by "$RUN" "marked as a crash" || fail "a kill once the card had stayed up was marked as a crash"
for n in 1 2 3; do
    marked || fail "no mark while the card is loading, before kill $n"
    kill_and_open
    wait_logged_by "$RUN" "while a custom card was loading; marked as a crash" || fail "kill $n while the card was loading was not marked as a crash"
    if [ "$n" -lt 3 ]; then wait_logged_by "$RUN" "card hello web view made" || fail "the card did not start again after kill $n"; fi
done
wait_logged_by "$RUN" "recovery mode on: all custom files are off" || fail "three kills while a card was loading did not turn recovery mode on"
wait_logged_by "$RUN" "Home drawn" || fail "Home was not drawn in recovery mode"
sleep 8
check_alive
pid=$(pid_now)
[ "$pid" = "$RUN" ] || fail "Broady did not stay up in recovery mode"
on_screen shortcuts_title || fail "Home did not open in recovery mode after three kills"
! logged_by "$RUN" "card hello web view made" || fail "the card was loaded in recovery mode"

log "recovery mode: the built-in look, whatever files are in Broady's folder"
adb shell rm -rf "$CARDS" >/dev/null 2>&1 || true
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "speed", "x": 20, "y": 218, "w": 264, "h": 140}]}'
RECOVERY=true apply_prefs lang=en
mark_log
open_app
check_alive
on_screen shortcuts_title || fail "recovery mode still used the layout file in Broady's folder"
logged "recovery mode is on: layout.json is not read" || fail "recovery mode did not report the layout file it left off"
open_settings
check_settings off "$(label settings_custom_cards_title)"
tap_text "$(label settings_custom_cards_title), $(label toggle_off)" --exact
sleep 4
check_settings off
tap_key nav_home --exact
sleep 4
check_alive
on_screen nav_hint || fail "Home did not open once recovery mode was turned off in Settings"
! on_screen shortcuts_title || fail "Home did not follow the layout file once recovery mode was turned off in Settings"

clear_look
apply_prefs lang=en

# ---------- hidden, then shown again ----------
# Hidden behind another app, Broady frees the pixels of its app icons and its map tiles, and
# draws them again when Home is back: the icons from a saved copy, the tiles from the disk cache
# or Broady's folder. The shortcuts show app icons, so Home must look the same as before it was
# hidden. The icons are decoded off the main thread, so Home draws once without them and again as they
# come in; that partial redraw may anti-alias a few corner pixels of the shapes it clips differently.
# The shell along the top is left out of the comparison, because the clock and date change
# with the time; it ends above row 100 on this screen. No tiles.json is set yet, so there is no
# tile to let go of here; ci/perf.sh hides Home with tiles loaded from Broady's folder and
# measures what is freed, tiles and icons.
log "Home hidden behind another app, and shown again"
open_app
shot home-before-hidden shortcuts_title
mark_log
retry adb shell am start -a android.settings.SETTINGS >/dev/null || fail "could not open the Android settings"
sleep 4
lines=$(since_mark Broady:I) || fail "could not read the log"
grep -qE "hidden: let go of [0-9]+ map tiles and [1-9][0-9]* app icons" <<<"$lines" ||
    fail "Broady did not let go of its app icons when it was hidden"
open_app
shot home-after-hidden shortcuts_title
python3 "$HERE/samepng.py" "$SHOTS/home-before-hidden.png" "$SHOTS/home-after-hidden.png" 100 ||
    fail "Home did not come back the same after being hidden"

# ---------- the Auto theme follows the sun ----------
# Two places on the equator, where the sun is up from about 06:00 to 18:00 local solar time all
# year: one where it is solar noon now and one where it is solar midnight. Auto must be light at
# the first and dark at the second, which the clock rule, the fallback while there is no fix,
# cannot give within a few minutes. The app checks the theme as soon as the first fix comes and
# then every minute, so each place gets a fix a second until the app logs the theme the sun gives
# there. Noon, midnight and noon again make both switches the fixes' doing, whatever position the
# emulator knew before.
log "the Auto theme follows the sun at a geo fix"
now=$(retry adb shell date -u +%s | tr -d '\r')
case "$now" in ''|*[!0-9]*) fail "could not read the emulator's clock: '$now'" ;; esac
NOON_LON=$(awk -v t="$now" 'BEGIN { l = (12 - (t % 86400) / 3600) * 15; if (l >= 180) l -= 360; printf "%.4f", l }')
NIGHT_LON=$(awk -v l="$NOON_LON" 'BEGIN { l += 180; if (l >= 180) l -= 360; printf "%.4f", l }')

sun_theme() { # sun_theme <longitude> <light|dark> <up|down>
    local i
    for i in $(seq 1 90); do
        retry adb emu geo fix "$1" 1 40 8 0 >/dev/null || fail "adb emu geo fix $1 1 failed"
        sleep 1
        if logged "auto theme: $2, from the sun"; then
            log "Auto turned $2 after $i s of fixes"
            return 0
        fi
    done
    fail "the Auto theme did not turn $2 within 90 s of fixes where the sun is $3"
}

apply_prefs lang=en theme=auto
retry adb shell settings put secure location_mode 3
[ "$(retry adb shell settings get secure location_mode | tr -d '\r')" != 0 ] || fail "location could not be switched on"
mark_log
open_app
check_alive
sun_theme "$NOON_LON" light up
shot home-auto-sun-day shortcuts_title
mark_log
sun_theme "$NIGHT_LON" dark down
shot home-auto-sun-night shortcuts_title
mark_log
sun_theme "$NOON_LON" light up

# ---------- the map with tiles kept on the unit ----------
# Broady ships no tile source; an owner names one in tiles.json in Broady's folder. Here it is a
# folder of made-up tiles there, so no provider is used and nothing is downloaded. LiveMap logs
# each frame it draws while log.tag.BroadyMap is DEBUG, which it reads as Broady starts.
log "the map with tiles from Broady's folder, by day and by night"
TILE_LAT=1.0
TILE_LON=10.0
python3 "$HERE/maptiles.py" "$TMP/tiles" "$TILE_LAT" "$TILE_LON" || fail "could not draw the test tiles"
adb shell mkdir -p "$LOOK" >/dev/null 2>&1 || true
retry adb push "$TMP/tiles" "$LOOK/" >/dev/null || fail "could not put the test tiles in Broady's folder"
put_look tiles.json '{"url": "tiles/{z}/{x}/{y}.png", "attribution": "Test tiles"}'
retry adb shell setprop log.tag.BroadyMap DEBUG || fail "could not set log.tag.BroadyMap"

fixes_at() { # fixes_at <latitude> <seconds>: a parked car's fix there every second
    local i
    for i in $(seq 1 "$2"); do
        retry adb emu geo fix "$TILE_LON" "$1" 40 8 0 >/dev/null || fail "adb emu geo fix $TILE_LON $1 failed"
        sleep 1
    done
}
map_frames() {
    local lines
    lines=$(since_mark BroadyMap:D) || fail "could not read the map's frames from the log"
    grep -c 'map drawn' <<<"$lines" || true
}

for theme in light dark; do
    apply_prefs lang=en theme=$theme
    open_app
    check_alive
    fixes_at "$TILE_LAT" 8
    shot "home-map-tiles-$theme" shortcuts_title
done

log "the map draws no frame for a parked car's fixes, and draws again when it moves"
mark_log
JITTER_LAT=$(awk -v a="$TILE_LAT" 'BEGIN { printf "%.6f", a + 0.000005 }')
for _ in $(seq 1 8); do
    fixes_at "$JITTER_LAT" 1
    fixes_at "$TILE_LAT" 1
done
frames=$(map_frames)
[ "$frames" = 0 ] || fail "the map drew $frames frames for 16 fixes that moved it by under a pixel"
fixes_at "$(awk -v a="$TILE_LAT" 'BEGIN { printf "%.6f", a + 0.0001 }')" 3
frames=$(map_frames)
[ "$frames" -ge 1 ] || fail "the map drew no frame when the position moved about 11 m"
log "parked: 0 map frames for 16 fixes under a pixel apart; $frames after a move of about 11 m"
check_alive
clear_look
adb shell setprop log.tag.BroadyMap "''" >/dev/null 2>&1 || true
retry adb shell settings put secure location_mode 0
apply_prefs lang=en

# ---------- the curated layouts at the plan's sizes ----------
# Each curated layout is picked, as a tap in Settings saves it, and Home opens on screens of
# 1280x720 and 1024x600 with the navigation bar hidden, so the window is the whole screen
# (Broady is preconfirmed, so Android's immersive-mode confirmation does not cover it),
# and of 1280x720 with the bar, a 1280x672 window. At 160 dpi a unit is a pixel. Home logs
# the layout it used, its variant and the size in units; at 1024x600 that is the small-screen
# variant of each. At 1280x720 each is shown by night too, and All Apps with its shell by day
# and by night; at 1024x600 Solid and Dock are, and the Layout page, which must offer all three.
# The screen size and the bar are put back after, for the fresh install.
log "the curated layouts at the plan's sizes"
STRINGS=$EN
screen_size() { # screen_size <width> <height> <bar|nobar>
    retry adb shell wm size "${1}x${2}"
    if [ "$3" = nobar ]; then
        retry adb shell settings put global policy_control "immersive.navigation=$PKG:immersive.preconfirms=$PKG"
    else
        retry adb shell settings delete global policy_control >/dev/null
    fi
    [ "$(applied size)" = "${1}x${2}" ] || fail "the screen is $(applied size), it must be ${1}x${2}"
}

# [TEXT_SIZE=large] [THEME=dark] layout_shot <name> <curated layout, or a file for layout.json> <screen width> <screen height> <shortcuts: yes|no> <log line>...
layout_shot() {
    local name=$1 layout=$2 file="$SHOTS/layout-$1.png" w=$3 h=$4 shortcuts=$5 line
    shift 5
    adb shell mkdir -p "$LOOK" >/dev/null 2>&1 || true
    if [ -f "$layout" ]; then
        retry adb push "$layout" "$LOOK/layout.json" >/dev/null || fail "could not put the $name layout in Broady's folder"
        layout=solid
    fi
    apply_prefs lang=en textSize="${TEXT_SIZE:-normal}" theme="${THEME:-light}" layout="$layout"
    mark_log
    open_app
    check_alive
    for line in "$@"; do
        logged "$line" || { since_mark Broady:I | grep -F layout >&2 || true; fail "$name: Home did not log '$line'"; }
    done
    check_home_sizes
    if [ "$shortcuts" = yes ]; then
        on_screen shortcuts_title || fail "$name: the shortcuts card is not on Home"
    else
        ! on_screen shortcuts_title || fail "$name: Home shows the shortcuts card, which this layout has not"
    fi
    screencap "$file"
    python3 "$HERE/pngcheck.py" "$file" "$w" "$h" || fail "screenshot layout-$name has a problem"
    check_a11y
    python3 "$HERE/check_overlap.py" "$w" "$h" || fail "$name: controls overlap or leave the screen"
    log "screenshot layout-$name ($(stat -c%s "$file") bytes)"
}

for size in "1280 720 nobar 1280x720" "1280 720 bar 1280x672"; do
    set -- $size
    screen_size "$1" "$2" "$3"
    layout_shot "solid-$4" solid "$1" "$2" yes "Home layout Solid, variant 0, at $4 units, from the built-in solid.json"
    layout_shot "dock-$4" dock "$1" "$2" no "Home layout Dock, variant 0, at $4 units, from the built-in dock.json"
    layout_shot "column-$4" column "$1" "$2" no "Home layout Column, variant 0, at $4 units, from the built-in column.json"
done
screen_size 1280 720 nobar
for layout in "solid yes Solid" "dock no Dock" "column no Column"; do
    set -- $layout
    THEME=dark layout_shot "$1-night-1280x720" "$1" 1280 720 "$2" "Home layout $3, variant 0, at 1280x720 units, from the built-in $1.json"
    tap_key nav_apps --exact
    sleep 4
    shot "layout-$1-night-apps" tab_nav
    apply_prefs lang=en layout="$1"
    open_app
    tap_key nav_apps --exact
    sleep 4
    shot "layout-$1-day-apps" tab_nav
done
screen_size 1024 600 nobar
offers_all() { # the layout picker on screen has a tile for each curated layout
    local name
    for name in Solid Dock Column; do
        python3 "$HERE/expecttext.py" "$(label settings_layout_title), $name" --desc ||
            fail "$name is not offered at 1024x600"
    done
}
SOLID="Home layout Solid, variant 1, at 1024x600 units, from the built-in solid.json"
DOCK="Home layout Dock, variant 1, at 1024x600 units, from the built-in dock.json"
layout_shot column-1024x600 column 1024 600 no "Home layout Column, variant 1, at 1024x600 units, from the built-in column.json"
for theme in light dark; do
    night=; [ "$theme" = light ] || night=-night
    THEME=$theme layout_shot "solid$night-1024x600" solid 1024 600 yes "$SOLID"
    THEME=$theme layout_shot "dock$night-1024x600" dock 1024 600 no "$DOCK"
    # The Layout page, with a tile and a drawing for each layout that fits the window.
    open_settings
    tap_text "$(label settings_layout_title), Dock" --exact
    sleep 3
    offers_all
    WANT_W=1024 WANT_H=600 shot "settings-layout$night-1024x600" settings_menu_pos_title
done

# Five of the six slots are saved here, the first left empty: the card must show the first four picks and not
# the fifth, in Solid and in a layout of one's own, which can have favourites in its shell too: those must be
# the same four in the same order. What is saved must stay as it is, the pick that is not shown too. The picks
# are apps of the emulator's image, with the names Android gives them.
log "more saved shortcuts than the card shows, at 1024x600"
SHORTCUTS="$TMP/shortcuts-layout.json"
printf '%s\n' '{"format": 2, "name": "Shortcuts", "shell": {"edge": "top", "items": ["home", "apps", "settings", "favourites"]}, "home": [{"card": "shortcuts", "col": 1, "row": 1, "cols": 4, "rows": 4}]}' > "$SHORTCUTS"
SAVED_PREFS="$(dirname "$PREFS")/shortcuts.xml"
names=(Chrome Drive Gmail Maps Messages)
packages=(com.android.chrome com.google.android.apps.docs com.google.android.gm com.google.android.apps.maps
    com.google.android.apps.messaging)
launchers=$(retry adb shell cmd package query-activities --brief -a android.intent.action.MAIN \
    -c android.intent.category.LAUNCHER | tr -d '\r')
saved=(s0=)
for package in "${packages[@]}"; do
    pick=$(grep -m1 -oE "$package/[A-Za-z0-9._$]+" <<<"$launchers") || fail "the emulator has no $package to pick"
    saved+=("s${#saved[@]}=$pick")
done
prefs_xml "$TMP/shortcuts.xml" "${saved[@]}"
retry adb shell am force-stop "$PKG"
retry adb push "$TMP/shortcuts.xml" /sdcard/broady-shortcuts.xml >/dev/null || fail "could not push the saved shortcuts"
retry adb shell "cat /sdcard/broady-shortcuts.xml > $SAVED_PREFS && chown \$(stat -c %u:%g $PREFS) $SAVED_PREFS && chmod 660 $SAVED_PREFS && restorecon $SAVED_PREFS" ||
    fail "could not write the saved shortcuts"
first_picks() { # the shortcuts card on screen shows the first four picks and not the fifth
    local name
    for name in "${names[@]:0:4}"; do
        python3 "$HERE/expecttext.py" "$name" || fail "the shortcuts card does not show $name, one of its first four picks"
    done
    ! python3 "$HERE/expecttext.py" "${names[4]}" 2>/dev/null || fail "the shortcuts card shows ${names[4]}, its fifth pick"
}
for text in normal large; do
    TEXT_SIZE=$text layout_shot "solid-shortcuts-1024x600-$text" solid 1024 600 yes "$SOLID"
    first_picks
done
for text in normal large; do
    TEXT_SIZE=$text layout_shot "shortcuts-1024x600-$text" "$SHORTCUTS" 1024 600 yes "Home layout Shortcuts, variant 0, at 1024x600 units, from layout.json"
    first_picks
    PYTHONPATH="$HERE" python3 - "${names[@]}" <<'PY' || fail "the favourites are not the shortcuts card's apps in its order"
import sys
from tapbytext import dump, nodes
names = sys.argv[1:]
apps = [v for v in nodes(dump()) if v["content-desc"] in names]
# The shell is 96 pixels deep on this screen; the card is under it.
bar = [v["content-desc"] for v in sorted(apps, key=lambda v: v["bounds"][0]) if v["bounds"][1] < 96]
card = [v["content-desc"] for v in sorted(apps, key=lambda v: (v["bounds"][1], v["bounds"][0])) if v["bounds"][1] >= 96]
print("favourites %s, shortcuts card %s" % (bar, card))
sys.exit(not bar == card == names[:4])
PY
done
stored=$(retry adb shell cat "$SAVED_PREFS") || fail "could not read the saved shortcuts"
tr -d '\r' <<<"$stored" | cmp - "$TMP/shortcuts.xml" || fail "Home changed the saved shortcuts"
retry adb shell am force-stop "$PKG"
retry adb shell rm -f "$SAVED_PREFS" /sdcard/broady-shortcuts.xml
screen_size "$WANT_W" "$WANT_H" bar
clear_look

# ---------- Home while navigating with music on ----------
# ci/simapp posts a navigation notification every second and plays a track with a like button, so
# the turn card, the drive card's turn box and the like button come up. Home is laid out again then,
# and the size lint names what it judged, which must hold all of them. The instruction and the
# elapsed time change every second, so the screen is never idle, which uiautomator waits for: this
# reads only the log and the picture.
# The size lint passed a Home that had every one of these texts and controls at once.
sizes_passed_with() { # sizes_passed_with <text or spoken description>...
    local lines item
    lines=$(since_mark Broady:I) || fail "could not read the log"
    lines=$(grep -F "Home size check OK" <<<"$lines") || return 1
    for item in "$@"; do
        lines=$(grep -F "| $item |" <<<"$lines") || return 1
    done
}

nav_shot() { # nav_shot <curated layout> [ending of the picture's name]
    local file="$SHOTS/nav-$1${2:-}.png" try
    apply_prefs lang=en layout="$1"
    mark_log
    open_app
    for try in $(seq 1 30); do
        if sizes_passed_with "Turn right onto Example Street" "Long Drive Home" "$(label cd_like)" "$(label cd_pause)"; then
            break
        fi
        if [ "$try" = 30 ]; then
            since_mark Broady:I | grep -F "Home size check" >&2 || true
            fail "$1: the size check judged no Home with the turn instruction and the playing track"
        fi
        sleep 2
    done
    check_home_sizes
    check_alive
    screencap "$file"
    python3 "$HERE/pngcheck.py" "$file" "$WANT_W" "$WANT_H" || fail "screenshot nav-$1 has a problem"
    log "screenshot nav-$1 ($(stat -c%s "$file") bytes)"
}

log "Home while navigating with music on"
install_sim
retry adb shell "am force-stop $SIM_PKG && am start-foreground-service -n $SIM_PKG/.Sim" >/dev/null ||
    fail "could not start the music and navigation simulator"
nav_shot solid
nav_shot dock
nav_shot column
screen_size 1024 600 nobar
for layout in solid dock; do WANT_W=1024 WANT_H=600 nav_shot "$layout" -1024x600; done
screen_size "$WANT_W" "$WANT_H" bar
retry adb uninstall "$SIM_PKG" >/dev/null || fail "could not uninstall the simapp"
apply_prefs lang=en

# ---------- a fresh install: the first run ----------
# Broady is installed again from scratch, with nothing granted and nothing stored, as on a
# new head unit. The first-run card must come up over Home. One tap each in it must make
# Broady the home screen, allow location and allow notification access, and Done is the
# fourth tap. Android confirms each grant in its own screens; those are tapped by
# resource-id, or by Broady's name in the home app and notification access lists, and
# counted apart.
# Then a grant taken back must bring the card back, and Done on it must let that be.
# Broady stays the home screen afterwards, so this check runs last.
log "a fresh install: the first run"
STRINGS=$EN
retry adb uninstall "$PKG" >/dev/null || fail "could not uninstall Broady"
retry adb install -r "$APK" >/dev/null || fail "could not install the APK again"
mark_log
open_app
shot first-run firstrun_title
# USB debugging is on here, as adb needs it, and a fresh install must still start with Advanced off.
stored=$(retry adb shell cat "$PREFS") || fail "could not read the preferences"
grep -qF '<boolean name="advanced" value="false" />' <<<"$stored" ||
    fail "Advanced is not off after a fresh install"

# Each curated layout goes on Home, behind the card, as it is tapped, and is saved; Solid, the default,
# last. These taps are the driver's choice, so they are not counted.
for pick in Dock Column Solid; do
    mark_log
    tap_text "$(label settings_layout_title), $pick" --exact
    sleep 3
    check_alive
    logged "Home layout $pick, variant 0, at " || fail "a tap on $pick did not put it on Home"
    check_pref layout "$(tr '[:upper:]' '[:lower:]' <<<"$pick")"
    [ "$pick" = Solid ] || shot "first-run-$(tr '[:upper:]' '[:lower:]' <<<"$pick")" firstrun_title
done

# The card by night, for the layout previews on it, then by day again. Broady is not the home screen yet,
# so Android does not start it again before the preferences are written.
apply_prefs theme=dark
open_app
shot first-run-dark firstrun_title
# And at 1024x600, where the card must offer all three layouts too.
screen_size 1024 600 nobar
apply_prefs
open_app
offers_all
WANT_W=1024 WANT_H=600 shot first-run-1024x600 firstrun_title
screen_size "$WANT_W" "$WANT_H" bar
apply_prefs
open_app

BROADY_TAPS=0
ANDROID_TAPS=0
in_broady() { # in_broady <spoken description of a button on the first-run card>
    BROADY_TAPS=$((BROADY_TAPS + 1))
    tap_text "$1" --exact
    sleep 4
}
in_android() { # in_android <resource-id pattern> <what it is>
    ANDROID_TAPS=$((ANDROID_TAPS + 1))
    once "tap $2" python3 "$HERE/tapbyid.py" "$1"
    sleep 4
}
card_shows() { # card_shows <row title key> <button key>: the row's button says this
    python3 "$HERE/expecttext.py" "$(label "$1"), $(label "$2")" --desc ||
        fail "the first-run card does not show '$(label "$1")' as '$(label "$2")'"
}
# Another app in front, then the Home key: Broady must come back as the home screen.
back_home() {
    retry adb shell am start -a android.settings.SETTINGS >/dev/null || fail "could not open the Android settings"
    sleep 4
    once "press Home" adb shell input keyevent KEYCODE_HOME
    sleep 6
    check_alive
}

in_broady "$(label settings_make_home_title), $(label action_make_default)"
# Android 10's home app dialog lists the home apps with the current default picked, and its
# Set as default stays disabled until another one is: Broady in the list first, then Set as
# default.
ANDROID_TAPS=$((ANDROID_TAPS + 1))
tap_text "$(label app_name)" --exact
sleep 2
in_android '^android:id/button1$' "Set as default in Android's home app dialog"
check_alive
card_shows settings_make_home_title status_active

in_broady "$(label settings_location_title), $(label action_allow)"
in_android ':id/permission_allow' "Allow in Android's location dialog"
check_alive
card_shows settings_location_title status_allowed

# Android 10 opens its list of apps with notification access: Broady's switch, Allow on
# the warning, then Back to Broady.
in_broady "$(label settings_notif_title), $(label action_allow)"
ANDROID_TAPS=$((ANDROID_TAPS + 1))
tap_text "$(label app_name)" --exact
sleep 3
in_android '^android:id/button1$' "Allow on Android's notification access warning"
ANDROID_TAPS=$((ANDROID_TAPS + 1))
once "press Back" adb shell input keyevent KEYCODE_BACK
sleep 4
check_alive
card_shows settings_notif_title status_allowed
shot first-run-granted firstrun_title

in_broady "$(label action_done)"
check_alive
on_screen shortcuts_title || fail "Home is not up after Done on the first-run card"
! on_screen firstrun_title || fail "Done did not close the first-run card"
log "first run: Home after $BROADY_TAPS taps in Broady and $ANDROID_TAPS in Android's own screens"
back_home
! on_screen firstrun_title || fail "the first-run card came back with every grant in place"

log "a grant taken back brings the first-run card back"
retry adb shell cmd notification disallow_listener "$PKG/$PKG.NotifListener" ||
    fail "could not take back notification access"
back_home
on_screen firstrun_title || fail "the first-run card did not come back when notification access was taken back"
card_shows settings_notif_title action_allow
card_shows settings_make_home_title status_active
shot first-run-again firstrun_title
tap_key action_done --exact
sleep 2
back_home
! on_screen firstrun_title || fail "the first-run card came back after Done, with nothing more taken back"

# ---------- the position at boot, with GPS off ----------
# Broady is the home screen now. It gets a fix, then location goes off, as in a garage, and the
# emulator boots again: the Home it comes up on must show the fix saved before, at once. The log
# property for the map's frames must outlive the boot, so it is the persist one. The lock screen
# is switched off before the boot and dismissed after it, so Home is in front.
log "the position at boot, with GPS off"
retry adb shell settings put secure location_mode 3
[ "$(retry adb shell settings get secure location_mode | tr -d '\r')" != 0 ] || fail "location could not be switched on"
# Away and back, so Broady asks for fixes again with location on.
back_home
for _ in $(seq 1 5); do
    retry adb emu geo fix 20.0 1.0 40 8 0 >/dev/null || fail "adb emu geo fix 20.0 1.0 failed"
    sleep 1
done
# Another app in front: Broady saves the fix as it goes to the background, if it has not yet.
retry adb shell am start -a android.settings.SETTINGS >/dev/null || fail "could not open the Android settings"
sleep 4
retry adb shell settings put secure location_mode 0
[ "$(retry adb shell settings get secure location_mode | tr -d '\r')" = 0 ] || fail "location could not be switched off"
retry adb shell setprop persist.log.tag.BroadyMap DEBUG || fail "could not set persist.log.tag.BroadyMap"
boot_id() { retry adb shell cat /proc/sys/kernel/random/boot_id | tr -d '\r'; }
before=$(boot_id)
adb shell locksettings set-disabled true >/dev/null 2>&1 || true
keep_if_restarted
adb reboot || fail "the emulator did not take the reboot"
sleep 10
adb wait-for-device
for _ in $(seq 1 150); do
    if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then break; fi
    sleep 2
done
[ "$(retry adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ] || fail "the emulator did not boot again"
after=$(boot_id)
[ "$after" != "$before" ] || fail "the emulator did not boot again: the boot id is the same"
retry adb root >/dev/null || true
adb wait-for-device
# The log is a new one, without the mark: all of it is read. The system server's starts are counted anew too.
LOG_MARK=
STARTS=$(android_starts)
[ "$(retry adb shell settings get secure location_mode | tr -d '\r')" = 0 ] || fail "location is on after the boot"
# The forced screen size does not outlive the boot on this image (the density does), so both are set again.
retry adb shell wm size "${WANT_W}x${WANT_H}"
retry adb shell wm density "$DPI"
[ "$(applied size) @ $(applied density)" = "${WANT_W}x${WANT_H} @ $DPI" ] ||
    fail "screen is $(applied size) @ $(applied density)dpi after the boot, it must be ${WANT_W}x${WANT_H} @ ${DPI}dpi"
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb shell input keyevent 82 >/dev/null 2>&1 || true
sleep 20
check_alive
logged "position: the fix saved before this start" || fail "Broady did not start from the saved fix after the boot"
lines=$(since_mark BroadyMap:D) || fail "could not read the map's frames from the log"
grep -qF "map drawn at a position" <<<"$lines" ||
    fail "the map did not draw the saved position after the boot"
shot home-boot-gps-off shortcuts_title
adb shell setprop persist.log.tag.BroadyMap "''" >/dev/null 2>&1 || true

adb shell rm -f /sdcard/broady-ui.xml >/dev/null 2>&1 || true
log "done: $(ls "$SHOTS"/*.png | wc -l) screenshots"
