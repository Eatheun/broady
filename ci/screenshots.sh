#!/bin/bash
# Screenshots on an Android 10 emulator (API 29, 1280x720 landscape, 160 dpi).
#
# Use: bash ci/screenshots.sh <screens|touch|files|layouts|full|device>
#
# This header is the one list of what the screenshots jobs take and check; CONTRIBUTING.md and
# docs/ARCHITECTURE.md point here. Change it with the checks.
#
# The run is split into six parts, each a CI job on an emulator of its own, so they run side by side. This file
# sets the emulator up and has what the parts share; ci/screenshots/<part>.sh has the part's own checks. A part
# relies on nothing another part did. Keep each shorter than the slowest of the other jobs.
#
# Every part: install the APK (a debug build, so StrictMode is on), grant permissions, pick English
# at the first start (ci/firstlanguage.sh) and close the first-run card that comes after it.
#
# screens: before that card is closed, check that StrictMode reports no disk or exec violation at start or
# resume. Then use the Settings buttons the way a user does: choose Light and Dark, save
# the three screens in the dark theme, pick every palette on the Colours page, which must colour the screen at once,
# mark the tile tapped alone and hold after a restart, tap each Speedometer button, which alone must then be
# selected (ci/check_choice.py), and change to English and back on the Language page.
# After that, for each pass, start the app with the pass's preferences and save Home, All
# Apps and Settings: its first page, with 9 rows or fewer before Advanced, the last one (ci/check_settings.py), its
# Layout page, which must offer no menu position under Solid, its Colours page, which must have a tile for every
# palette, its Permissions and Language pages, and its Advanced page, whose rows can be used only
# while its switch is on (ci/check_switch.py), but for USB debugging, which is on in the emulator. The passes are English, Indonesian, the
# right-to-left test language ar-XB, the largest text size, and the high-contrast theme.
# Then comes the Home screen in the dark high-contrast theme.
# Last, a night switch must close an open list and keep the page and the tab of All Apps.
#
# touch: touches and rebuilds. A double tap on Permissions, Layout, Manage or Language must
# leave what its first tap opened, and nothing else, one on a layout must pick that one, and one on Allow must answer the
# card's prompt and not reach the card under it, or the system command warning it brings up. The Home key must close the
# Manage list, an app's menu, the shortcut picker and the volume dialog; each must first
# have a name on every control and one that closes it. A double tap on Volume must leave its dialog open, a later
# tap beside it must close it, the dialog must show the level the unit took, as the bar does, and say how it works only
# until the first drag. Settings must come back from a page scrolled as it was, a
# tap on the choice already made must keep every view, and Home must follow another density in a window of the same size
# at once.
#
# files: the look files and the custom cards. A layout.json put in Broady's own folder must change Home, and stay there
# through a theme switch while shared storage is gone, and come back with that storage when custom files are switched off
# and on without it; a layout in the layouts folder there must be offered in Settings, go on Home as it is tapped and be
# saved as the pick, and give way to Column once its file is gone; a
# broken theme.css must leave the built-in theme, a broken layout.json must bring up the
# built-in fallback layout, Column, and Home must still open; and a damaged setting that
# makes the shortcuts card throw as it is attached must leave that card out, and Home must
# still open; the stack trace it logs must name the lines of the source once it is read with
# build/mapping.txt. A theme.css of 300 MB and a layout.json and a tiles.json of nothing but brackets must be named in the
# log with Home up. A theme.css from before the palettes must still colour the screens over the palette picked, with its
# names that have no place any more in the log, and its content edge past the far side must leave Settings as it is.
# Then the custom cards: a broken card.json, a card over the limit and a card whose script throws
# must leave Home up, Broady must keep no copy of a card over the limit or removed, Home must come
# back with its card and read no card file on the main thread
# when the unit's language changes while Broady is hidden, a card's file is saved, also after a second activity
# took over, with which an updated app must be read too, or Home was dropped behind Settings, a language change must
# close an open list, a card whose script loops forever, once its page has loaded or from
# the start, must be taken off with Home still usable and no file written on the main thread, cards that are not
# approved must ask nothing by themselves, not over the first-run card either, and each show a note with its title that
# asks on a tap, "Not now" must leave that note, after a restart too, and so must the Home key on either prompt, which
# allows nothing, "Not now" on the system command warning must still approve the rest of a card, a page's own dialogs
# must not show or hold it, a volume or brightness that is no number must change nothing, a card with no background must
# have the theme's, with text to read on it, a card with a white background and no text colour must keep dark text at
# night, also when its script sets that background after the page has loaded, and so must one with a see-through
# background, with white under it, a rule a card's script adds to its first style sheet must show, no white may show
# under a dark card whose page is still loading, a card's web view must live only while the card is on screen,
# three kills while a card loads must turn recovery mode on while a kill once it has stayed up counts for nothing, and
# recovery mode must load no card and use the built-in look whatever files are in Broady's folder, with the row
# that ends it the only one to be used on the Advanced page while Advanced is off. With Advanced off, an
# approved card must not load, and an update from a Broady without that switch must start with it on
# for a unit that has a card, with the card still approved.
#
# layouts: first, with location on, Broady must save a position sent to it, and gets the time to fetch the weather
# there; the run logs whether that came. Location goes off again, and Home must start from the saved position in
# every picture of this part and of full, which begins the same way, so the car is on the map.
#
# Then the curated layouts, Solid, Dock and Column, picked as Settings saves it, each at 1280x720 and
# 1024x600 with the navigation bar hidden and at 1280x720 with it, a 1280x672 window, by day and at
# 1280x720 by night too, with All Apps; Solid and Dock also by night at 1024x600: Home must log the
# layout it used and its variant, and no two controls may partly overlap or leave the screen
# (ci/check_overlap.py). The play button must stand clear of the edge of its card, the player's icon must be level with
# its name, and no level may run into the text beside it (ci/check_look.py).
# The first page of Settings must be whole in each at 1280x720. A shell down the side must look the same on the second
# page of All Apps as on the first (ci/samepng.py).
# At 2160x1440 Home must be at 1600x1067 units. In Solid and Column, at 1280x720 with the navigation bar and at
# 1920x720, All Apps, with its mini player, and Settings must start and end where the cards of Home do, as measured on
# it (ci/check_edges.py), with a picture of all three. At 1024x600 the Layout page must offer all three, by day and by night.
#
# full: Home with as much on it as it gets. First a position and its weather are saved, as in layouts. Then Solid and Dock
# at 1024x600 with both levels at 100% in large text, with the checks layouts makes of a Home. Then the
# shortcuts card there, in Solid and in a layout of one's own that has favourites too, with five
# shortcuts saved, at both text sizes: it must show the first four and not the fifth, the favourites must
# be the same four in the same order, and what is saved must not change. Then Home under each curated
# layout, and under Solid and Dock at 1024x600 too, while ci/simapp navigates and plays music, so the size
# lint judges the turn panels and the like button too. The turn and the trip must be 32 units or more and not cut, and a
# new distance or second must not lay Home out again. Behind Settings or another app no text on Home may change, and Home
# must come up again with the turn and the track. In Solid and Dock a turn with no distance or with one in words must show
# whole, and one in Arabic and Chinese must have no line cut through; in Dock at 1024x600 one in Chinese, with its
# distance, must show whole.
# Then the languages (ci/screenshots/languages.sh). Without a network, whoever was in Indonesian must keep it after a
# fresh install, and a language to download must say that it failed and stay the chosen one, after a restart too. Once
# the network is back it must come by itself, as the very file the signed list names, and Broady must be in it. With a
# wrong date a download must fail too, and once the date is right the language must come by itself. A language from an
# older list must be offered an update, and get it. One taken off the unit must be gone, with Broady in the unit's own
# language if it was in it. Last, the first start with German picked: with a network the first-run card must come up in
# German; without one the step must say so and go on in English, and the card must change to German once it came. These
# downloads are real ones, from the project.
#
# device: first, Home is hidden behind another app and shown again: Broady must say it let go of its app
# icons, and Home must come back the same below the clock and date, every pixel to within a few
# levels a channel but for a few at the corners of shapes a partial redraw clips (ci/samepng.py).
#
# Then the weather, in a layout that shows it in the shell and on the clock card, which must agree: weather
# saved 4 hours ago must not show and weather saved an hour ago must, "Location off" must go within the minute
# once location is allowed, a fix with no network and only weather that is too old must say "No weather" and not "No GPS",
# and once the network is back the weather must come within 3 minutes with no new fix, in both places at once. When it
# does not come with a new fix either, the network is at fault, and the run logs that this was not checked.
#
# Then the Auto theme must follow the sun at a geo fix: light where it is solar noon,
# dark where it is solar midnight, and light again. Then the map, with made-up tiles kept in
# Broady's folder and named in tiles.json (ci/maptiles.py): they must show, muted in the
# theme's colours, by day and by night, and the map must draw no frame for a parked car's
# fixes, which move it by under a pixel, and draw again for a move of a few pixels. With tiles of 512 px and the
# same picture Home must look the same, and the parked map must draw no frame. Low memory must free only tiles
# the map does not draw, and the log must say once why tiles are missing. A speed that is lost while driving
# must not look like standing still, and the map must go on behind a small window that pauses Broady.
#
# Then ci/simapp takes the steps players and navigation apps take, with Broady in front throughout: a second player
# that starts must take the card from a paused one, skipping a track must look like playing, a blank title must
# count as none on Home and in All Apps, a tap on the speed card and on the drive card's map must open Android's
# page for notification access while Broady has none, the player must come back once that access does, a download, a
# "running" notice or a trip recording must not be shown as a turn, a new arrow must be drawn though the words stay
# the same, the same turn posted again must change nothing, an arrow on a solid background must keep its colours, and a
# trip text split by hyphens must lose whole parts. A player that names no state must not be called paused, and one that
# handles media buttons only must start with a tap on play. The mini player must hold no line (ci/check_look.py). With no
# player open, play, next and previous must each open one.
#
# Last, a fresh install: first the languages must come up, at 1024x600 too, with nothing picked and an arrow that does
# nothing yet (ci/check_look.py), and after English and the arrow the first-run card must come up, by day and by night, one tap each in it must
# make Broady the home screen, allow location and allow notification access, a tap on each curated
# layout must put it on Home, Done must end level with the layout tiles, the card must offer all three at 1024x600 too, a screen reader
# must find the card alone, with no part of Home, also after a new layout, a turn of the theme, a new start and a new
# language (ci/check_look.py), Done must bring up Home, and a
# grant taken back must bring the card back. Before that, on the Permissions page of Settings, a tap on Allowed must open
# Android's own page for the location, notification access and the brightness, and one on Active must ask before the home
# screen is given back, where Cancel must change nothing. Advanced must start off. The run logs the taps it took in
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
# the pictures; only the start of the layouts and full parts and the weather, Auto theme, map and boot checks switch
# it on, and back off after. The pictures of those two parts show the weather saved at their start, which
# is real, so it differs from run to run.
# The clock and date still follow the time the screenshot is taken.
set -euo pipefail

PKG=io.github.eatheun.broady
ACT="$PKG/.HomeActivity"
WANT_W=1280
WANT_H=720
DPI=160

HERE=$(dirname "$(readlink -f "$0")")
PART=${1:-}
case $PART in
    screens|touch|files|layouts|full|device) ;;
    *) echo "use: bash ci/screenshots.sh <screens|touch|files|layouts|full|device>" >&2; exit 2 ;;
esac
ROOT=$(dirname "$HERE")
SHOTS="$ROOT/shots"
OUT=$SHOTS
PREFS="/data/data/$PKG/shared_prefs/ui.xml"
CARD_PREFS="/data/data/$PKG/shared_prefs/cards.xml"
CARD_MARK="/data/data/$PKG/files/card-loading"
APK="$ROOT/build/broady.apk"
EN="$ROOT/res/values/strings.xml"
# The Indonesian this version brings along for whoever was in it.
ID="$ROOT/res/raw/carried_in.properties"
LANGUAGES="/data/data/$PKG/files/languages"
mkdir -p "$SHOTS"

fail() { echo "FAILED: $*" >&2; exit 1; }
log() { echo "== $*"; }

# With mark_log and since_mark each check reads only what was logged since its own start.
. "$HERE/applog.sh"
. "$HERE/firstlanguage.sh"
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

# Have Indonesian on the unit, as one has it that was in it before: Broady puts the file it brings along there.
keep_indonesian() {
    apply_prefs lang=in
    open_app
    adb shell "[ -s $LANGUAGES/in ]" || fail "Broady did not put Indonesian on the unit"
}

network() { # network <enable|disable>
    retry adb shell svc wifi "$1" >/dev/null || fail "could not $1 the WiFi"
    retry adb shell svc data "$1" >/dev/null || fail "could not $1 the mobile data"
}

# Broady as on a new unit. It is stopped first: a broadcast, such as the one that the network changed, that reaches it
# while Android takes it off finds its permissions gone already, and Broady crashes on its way out.
install_afresh() {
    retry adb shell am force-stop "$PKG" >/dev/null || fail "could not stop Broady"
    retry adb uninstall "$PKG" >/dev/null || fail "could not uninstall Broady"
    retry adb install -r "$APK" >/dev/null || fail "could not install the APK again"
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

# A custom card that is not approved shows a note with its title, and asks only when that is tapped.
card_note() { # card_note <title>
    local text
    text=$(label card_denied)
    printf '%s' "${text/'%1$s'/$1}"
}
noted() { python3 "$HERE/expecttext.py" "$(card_note "$1")" 2>/dev/null; } # noted <title>: the card's note is on screen
ask_card() { # ask_card <title>
    tap_text "$(card_note "$1")" --exact
    sleep 2
}
allow_card() { # allow_card <title>
    ask_card "$1"
    tap_key card_approve_button --exact
}

# Open Settings from the shell. A slow page is waited for; the tap is not made again.
open_settings() {
    tap_key nav_settings --exact
    sleep 4
    for _ in $(seq 1 10); do
        if python3 "$HERE/expecttext.py" "$(label settings_theme_title)" 2>/dev/null; then return 0; fi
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

# The Advanced page of Settings, from its first page.
open_advanced() {
    tap_key settings_advanced_title --exact
    sleep 3
    on_screen settings_report_title || fail "the Advanced page did not open"
}

# A row of the Advanced page that is a switch, as a screen reader names it.
advanced_row() { # advanced_row <custom_cards|arcade|devmode>
    printf '%s, %s' "$(label "settings_$1_title")" "$(label "settings_$1_desc")"
}

# Tap a switch, or the row it stands in, which must show at once what it was tapped to.
turn() { # turn <description> <on|off>
    tap_text "$1" --exact --desc
    sleep 3
    python3 "$HERE/check_switch.py" "$1" "$2" || fail "'$1' was not turned $2"
}

# Switch Advanced on its page, which is up, and check which of its rows can be used then. The emulator has USB debugging
# on, so that row can be used with Advanced off too, and its warning must be as strong as its title (ci/check_warning.py).
set_advanced() { # set_advanced <on|off>
    turn "$(label settings_advanced_title)" "$1"
    if [ "$1" = on ]; then
        check_settings advanced on
        return
    fi
    check_settings advanced off "$(label settings_usb_title)"
    screencap "$TMP/advanced-off.png"
    python3 "$HERE/check_warning.py" "$TMP/advanced-off.png" "$(label settings_usb_title)" "$(label settings_usb_warning)" ||
        fail "the warning about USB debugging is too faint with Advanced off"
}

check_settings() { # check_settings <what ci/check_settings.py takes>
    python3 "$HERE/check_settings.py" "$@" || fail "Settings shows the wrong rows"
}

# The Layout page of Settings is up: it offers Column, which its row shows only while Column is in use.
on_layout_page() {
    python3 "$HERE/expecttext.py" "$(label settings_layout_title), Column" --desc 2>/dev/null
}

# The palettes on the Colours page.
PALETTES="stone clay honey fern lake dusk wattle"

# Settings as it opens, then each of its pages, Advanced with its switch on, which is switched off again. Together the
# pictures show every row.
shot_settings() { # shot_settings <name>
    check_settings first "$(label settings_advanced_title)"
    shot "settings-$1" settings_theme_title
    tap_text "$(label settings_layout_title), Solid" --exact
    sleep 3
    on_layout_page || fail "the Layout page did not open"
    ! on_screen settings_menu_pos_title || fail "Solid has no bar down the side, but its Layout page offers a menu position"
    shot "settings-layout-$1" action_go_back
    tap_key action_go_back --exact
    sleep 3
    tap_text "$(label settings_colours_title), $(label palette_stone)" --exact
    sleep 3
    for palette in $PALETTES; do
        python3 "$HERE/expecttext.py" "$(label settings_colours_title), $(label "palette_$palette")" --desc ||
            fail "the Colours page has no tile for $palette"
    done
    shot "settings-colours-$1" action_go_back
    tap_key action_go_back --exact
    sleep 3
    tap_text "$(label settings_permissions_title), $(label action_open)" --exact
    sleep 3
    shot "settings-permissions-$1" settings_android_title
    tap_key action_go_back --exact
    sleep 3
    tap_key settings_lang_title --exact
    sleep 3
    shot "settings-language-$1" lang_in_use
    tap_key action_go_back --exact
    sleep 3
    open_advanced
    set_advanced on
    shot "settings-advanced-$1" settings_devmode_title
    set_advanced off
    tap_key action_go_back --exact
    sleep 3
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

fresh() { # fresh [preference name=value ...]
    apply_prefs lang=en "$@"
    mark_log
    open_app
}
pic() { # pic <name>: a picture for a reader, taken before the check that may fail the run
    screencap "$SHOTS/$1.png"
}
open_apps() {
    tap_key nav_apps --exact
    sleep 4
}
sees() { python3 "$HERE/expecttext.py" "$1" 2>/dev/null; } # sees <text>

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

# What the Home key sends to the home screen that is in front already.
home_key() {
    retry adb shell am start -n "$ACT" -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null ||
        fail "could not press Home"
    sleep 3
}

# The first start is up, in English.
close_first_run() {
    first_language || fail "the language step is not up at the first start"
    on_screen firstrun_title || fail "the first-run card is not up at the first start"
    tap_key action_done --exact
    sleep 2
    ! on_screen firstrun_title || fail "Done did not close the first-run card"
}

# What a screen reader finds is what uiautomator writes down. With the first-run card up that must be the card alone.
only_first_run() { # only_first_run <when>
    local key texts=()
    for key in firstrun_title settings_make_home_title settings_location_title settings_notif_title action_make_default \
        action_allow status_active status_allowed settings_layout_title action_done; do
        texts+=("$(label "$key")")
    done
    python3 "$HERE/check_look.py" setup "${texts[@]}" Solid Dock Column ||
        fail "a screen reader finds more than the first-run card $1"
}

# The unit's night mode, which the Auto theme follows. With no fix Auto is dark in the evening too, by the unit's clock,
# so between midday and any_time the unit is in a time zone where it is past noon now.
night() { # night <yes|no>
    retry adb shell cmd uimode night "$1" >/dev/null || fail "could not switch the unit's night mode"
    sleep 5
}
midday() {
    local hour
    hour=$(retry adb shell date -u +%H | tr -d '\r')
    ZONE=$(retry adb shell getprop persist.sys.timezone | tr -d '\r')
    retry adb shell service call alarm 3 s16 "Etc/GMT$(printf '%+d' $((10#$hour - 12)))" >/dev/null || fail "could not set the time zone"
    hour=$(retry adb shell date +%H | tr -d '\r')
    case $hour in 12|13) ;; *) fail "it is $hour o'clock in the time zone set, not midday" ;; esac
}
any_time() { retry adb shell service call alarm 3 s16 "${ZONE:-GMT}" >/dev/null || fail "could not set the time zone back"; }

on_screen() { # on_screen <string key>
    python3 "$HERE/expecttext.py" "$(label "$1")" 2>/dev/null
}

screen_size() { # screen_size <width> <height> <bar|nobar>
    retry adb shell wm size "${1}x${2}"
    if [ "$3" = nobar ]; then
        retry adb shell settings put global policy_control "immersive.navigation=$PKG:immersive.preconfirms=$PKG"
    else
        retry adb shell settings delete global policy_control >/dev/null
    fi
    [ "$(applied size)" = "${1}x${2}" ] || fail "the screen is $(applied size), it must be ${1}x${2}"
}

offers_all() { # the layout picker on screen has a tile for each curated layout
    local name
    for name in Solid Dock Column; do
        python3 "$HERE/expecttext.py" "$(label settings_layout_title), $name" --desc ||
            fail "$name is not offered at 1024x600"
    done
}

# ---------- a saved position and its weather ----------
FIX_LAT=1.0001
FIX_LON=10.0
SAVED_FIX="position: the fix saved before this start"
send_fix() {
    retry adb emu geo fix "$FIX_LON" "$FIX_LAT" 40 8 0 >/dev/null || fail "adb emu geo fix $FIX_LON $FIX_LAT failed"
}
saved_there() { # saved_there <fix|weather>: Broady's file of that name was saved for the position sent
    local xml
    xml=$(adb shell cat "$(dirname "$PREFS")/$1.xml" 2>/dev/null) || return 1
    python3 - "$FIX_LAT" "$FIX_LON" "$xml" <<'PY'
import re, struct, sys
saved = dict(re.findall(r'name="(lat|lon)" value="(-?\d+)"', sys.argv[3]))
there = [abs(struct.unpack("<d", struct.pack("<q", int(saved.get(k, 0))))[0] - float(v)) < 0.001
         for k, v in zip(("lat", "lon"), sys.argv[1:3])]
sys.exit(not all(there))
PY
}
save_position() { # for the parts whose pictures show Home with the car on the map
    log "a position and its weather, saved for the pictures"
    send_fix
    retry adb shell settings put secure location_mode 3
    [ "$(retry adb shell settings get secure location_mode | tr -d '\r')" != 0 ] || fail "location could not be switched on"
    local deadline=$((SECONDS + 45))
    open_app
    check_alive
    until { saved_there fix && saved_there weather; } || [ "$SECONDS" -ge "$deadline" ]; do
        send_fix
        sleep 1
    done
    saved_there fix || fail "Broady did not save the position sent within 45 s"
    if saved_there weather; then
        log "the weather for the position came, and the pictures show it"
    else
        log "the weather for the position did not come within 45 s, so the pictures show none"
    fi
    retry adb shell settings put secure location_mode 0
    [ "$(retry adb shell settings get secure location_mode | tr -d '\r')" = 0 ] || fail "location could not be switched off"
}

SOLID="Home layout Solid, variant 0, at 1024x600 units, from the built-in solid.json"
DOCK="Home layout Dock, variant 1, at 1024x600 units, from the built-in dock.json"
# [TEXT_SIZE=large] [THEME=dark] [SHARED_PX=1] layout_shot <name> <curated layout, or a file for layout.json> <screen width> <screen height> <shortcuts: yes|no> <log line>...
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
    logged "$SAVED_FIX" || fail "$name: Home did not start from the saved position"
    check_home_sizes
    if [ "$shortcuts" = yes ]; then
        on_screen shortcuts_title || fail "$name: the shortcuts card is not on Home"
    else
        ! on_screen shortcuts_title || fail "$name: Home shows the shortcuts card, which this layout has not"
    fi
    screencap "$file"
    python3 "$HERE/pngcheck.py" "$file" "$w" "$h" || fail "screenshot layout-$name has a problem"
    check_a11y
    python3 "$HERE/check_overlap.py" "$w" "$h" "${SHARED_PX:-0}" || fail "$name: controls overlap or leave the screen"
    if python3 "$HERE/expecttext.py" "$(label cd_play)" --desc 2>/dev/null; then
        python3 "$HERE/check_look.py" home "$w" "$h" "$(label cd_play)" || fail "$name: Home does not line up"
    fi
    log "screenshot layout-$name ($(stat -c%s "$file") bytes)"
}

# ---------- StrictMode: no disk or exec work on the main thread ----------
# These jobs build with BROADY_DEBUG=1, so HomeActivity switches StrictMode on at the start of onCreate.
# Start, hide behind another app and resume, then fail on any violation StrictMode logged for Broady's
# process in that window; a getprop run shows as a disk read of its output. Only Broady's process is
# read, so StrictMode lines from other apps on the emulator do not count. A release build carries no
# StrictMode code at all.
# It must see the first start of all, so it comes before the first-run card is closed.
if [ "$PART" = screens ]; then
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
fi

# ---------- the first-run card ----------
# The first start on a fresh emulator has no stored settings, so the first-run card must be up over Home. Done
# closes it, and nothing is taken back during the run, so it stays closed. The first run
# itself, from a fresh install, is checked last in the device part.
log "closing the first-run card"
open_app
close_first_run

. "$HERE/screenshots/$PART.sh"

adb shell rm -f /sdcard/broady-ui.xml >/dev/null 2>&1 || true
log "done, $PART: $(ls "$SHOTS"/*.png | wc -l) screenshots"
