# Part of ci/screenshots.sh, which sets the emulator up, has the helpers and sources this file. Its header lists the checks.

# ---------- hidden, then shown again ----------
# Hidden behind another app, Broady frees the pixels of its app icons and its map tiles, and
# draws them again when Home is back: the icons from a saved copy, the tiles from the disk cache
# or Broady's folder. The shortcuts show app icons, so Home must look the same as before it was
# hidden, but for the few pixels that ci/samepng.py lets differ and says why.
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

# ---------- the weather says what is true ----------
# In a layout of one's own that shows the weather twice, in the shell and on the clock card, which must always agree.
# Weather saved 4 hours ago must not show, and weather saved an hour ago must. Location allowed while Broady is on
# screen must take "Location off" away within the minute. With a fix, no network and only the weather saved there 4 hours
# ago, the reason must not be the GPS. Once the network is back the weather must come within 3 minutes with no new fix, in
# both places at once. Whether it can come is up to the network, so when it does not, a start with new fixes tells whose
# fault that is.
log "the weather: its age, why there is none, and two places that show it"
WEATHER_PREFS="$(dirname "$PREFS")/weather.xml"
weather_reads() { # weather_reads <temperature> <condition>: exits 0 when both places say this; prints what they say
    PYTHONPATH="$HERE" python3 - "$@" <<'PY'
import re, sys
from tapbytext import dump, nodes
texts = [v["text"] for v in nodes(dump())]
temps = [t for t in texts if re.fullmatch(r"(--|-?\d+)°", t)]
print("the weather reads %s, and '%s' is there %d times" % (temps, sys.argv[2], texts.count(sys.argv[2])))
sys.exit(not (temps == [sys.argv[1]] * 2 and texts.count(sys.argv[2]) == 2))
PY
}
weather_saved() { # weather_saved <hours ago>: Broady starts next with 21 degrees and Clear saved then, where weather_fix is
    local at
    at=$(retry adb shell date +%s | tr -d '\r') || fail "could not read the emulator's clock"
    printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" \
        '    <string name="city">Hereville</string>' '    <int name="temp" value="21" />' '    <int name="code" value="0" />' \
        '    <boolean name="day" value="true" />' "    <long name=\"at\" value=\"$(((at - $1 * 3600) * 1000))\" />" \
        '    <long name="lat" value="4607182418800017408" />' '    <long name="lon" value="4621819117588971520" />' "</map>" > "$TMP/weather.xml"
    retry adb shell am force-stop "$PKG" >/dev/null || fail "could not stop Broady"
    retry adb push "$TMP/weather.xml" /sdcard/broady-weather.xml >/dev/null || fail "could not push the saved weather"
    retry adb shell "cat /sdcard/broady-weather.xml > $WEATHER_PREFS && chown \$(stat -c %u:%g $PREFS) $WEATHER_PREFS && chmod 660 $WEATHER_PREFS && restorecon $WEATHER_PREFS && rm /sdcard/broady-weather.xml" ||
        fail "could not write the saved weather"
}
no_weather_saved() {
    retry adb shell am force-stop "$PKG" >/dev/null || fail "could not stop Broady"
    retry adb shell rm -f "$WEATHER_PREFS" || fail "could not remove the saved weather"
}
weather_fix() {
    retry adb emu geo fix 10.0 1.0 40 8 0 >/dev/null || fail "adb emu geo fix 10.0 1.0 failed"
}
weather_comes() { # weather_comes <seconds> [command before each look]: exits 0 once it came, in both places at once
    local end=$((SECONDS + $1)) reads
    shift
    while [ "$SECONDS" -lt "$end" ]; do
        "$@"
        reads=$(weather_reads x x) || true
        case $reads in
            ''|*"['--°', '--°']"*) sleep 1; continue ;;
        esac
        weather_shot came
        python3 - "$reads" <<'PY' || fail "the weather came in one place and not in the other: ${reads%%, and*}"
import re, sys
temps = re.findall(r"'([^']*°)'", sys.argv[1])
sys.exit(not (len(temps) == 2 and temps[0] == temps[1]))
PY
        log "the weather came, in both places at once: ${reads%%, and*}"
        return 0
    done
    return 1
}

apply_prefs lang=en
put_look layout.json '{"format": 2, "name": "Weather", "shell": {"edge": "top", "items": ["home", "apps", "settings", "weather"]}, "home": [{"card": "clock", "col": 1, "row": 1, "cols": 5, "rows": 4}, {"card": "speed", "col": 7, "row": 1, "cols": 4, "rows": 4}]}'
weather_saved 4
open_app
weather_shot() { # weather_shot <name>
    check_alive
    screencap "$SHOTS/weather-$1.png"
    python3 "$HERE/pngcheck.py" "$SHOTS/weather-$1.png" "$WANT_W" "$WANT_H" || fail "screenshot weather-$1 has a problem"
}
weather_shot old
weather_reads "--°" "$(label weather_waiting_gps)" || fail "weather saved 4 hours ago shows, or the two places differ"
weather_saved 1
open_app
weather_shot recent
weather_reads "21°" "$(label weather_clear)" || fail "weather saved an hour ago does not show in both places"

no_weather_saved
for grant in FINE COARSE; do
    retry adb shell pm revoke "$PKG" "android.permission.ACCESS_${grant}_LOCATION" || fail "could not take location back"
done
open_app
if on_screen firstrun_title; then tap_key action_done --exact; sleep 2; fi
weather_reads "--°" "$(label weather_allow_location)" || fail "the weather does not say that location is off"
for grant in FINE COARSE; do
    retry adb shell pm grant "$PKG" "android.permission.ACCESS_${grant}_LOCATION" || fail "could not allow location"
done
deadline=$((SECONDS + 75))
until weather_reads "--°" "$(label weather_waiting_gps)"; do
    if [ "$SECONDS" -ge "$deadline" ]; then
        weather_shot allowed
        fail "over a minute after location was allowed, the weather does not say so in both places"
    fi
    sleep 3
done
weather_shot allowed

network disable
weather_saved 4
weather_fix
retry adb shell settings put secure location_mode 3
open_app
deadline=$((SECONDS + 75))
until weather_reads "--°" "$(label weather_none)"; do
    if [ "$SECONDS" -ge "$deadline" ]; then
        weather_shot no-network
        fail "with a fix and no network, the weather does not say that only the weather is missing"
    fi
    weather_fix
    sleep 2
done
weather_shot no-network

retry adb shell settings put secure location_mode 0 || fail "location could not be switched off"
network enable
if ! weather_comes 180; then
    no_weather_saved
    retry adb shell settings put secure location_mode 3
    open_app
    ! weather_comes 60 weather_fix || fail "once the network was back, the weather came only with a new fix"
    log "the weather did not come with a new fix either, so whether it comes without one was not checked"
fi
retry adb shell settings put secure location_mode 0
[ "$(retry adb shell settings get secure location_mode | tr -d '\r')" = 0 ] || fail "location could not be switched off"
no_weather_saved
clear_look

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
put_look tiles.json '{"url": "tiles/{z}/{x}/{y}.png", "attribution": "© Test tiles, © OpenStreetMap contributors"}'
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

# Tiles of 512 px, as many providers offer, with the same picture. They must look as the 256 px ones did,
# with no holes, and leave the parked map as quiet: when they did not all fit in memory, each one loaded
# pushed out another and the map drew for ever.
log "the same map with 512 px tiles"
python3 "$HERE/maptiles.py" "$TMP/large/tiles" "$TILE_LAT" "$TILE_LON" 512 || fail "could not draw the 512 px tiles"
retry adb push "$TMP/large/tiles" "$LOOK/" >/dev/null || fail "could not put the 512 px tiles in Broady's folder"
apply_prefs lang=en theme=dark
open_app
check_alive
fixes_at "$TILE_LAT" 8
mark_log
fixes_at "$TILE_LAT" 10
shot home-map-tiles-512 shortcuts_title
frames=$(map_frames)
[ "$frames" = 0 ] || fail "the parked map drew $frames frames with 512 px tiles"
python3 "$HERE/samepng.py" "$SHOTS/home-map-tiles-dark.png" "$SHOTS/home-map-tiles-512.png" 100 ||
    fail "the map does not look the same with 512 px tiles"
check_alive

# A row of tiles to the north and back leaves tiles in memory that the map does not draw. Those go when Android says
# memory is short, and the map keeps its own. Far to the north there are no tiles, which the log says, once a run.
log "low memory takes only the tiles the map does not draw, and the log says why tiles are missing"
fixes_at "$(awk -v a="$TILE_LAT" 'BEGIN { printf "%.6f", a + 0.0055 }')" 4
fixes_at "$TILE_LAT" 4
screencap "$SHOTS/home-map-before-trim.png"
mark_log
retry adb shell am send-trim-memory "$PKG" RUNNING_LOW >/dev/null || fail "could not tell Broady that memory is short"
sleep 2
lines=$(since_mark Broady:I) || fail "could not read the log"
grep -qE "memory is low: let go of [1-9][0-9]* map tiles" <<<"$lines" || fail "low memory freed no map tile"
fixes_at "$(awk -v a="$TILE_LAT" 'BEGIN { printf "%.6f", a + 0.00002 }')" 2
fixes_at "$TILE_LAT" 2
screencap "$SHOTS/home-map-after-trim.png"
python3 "$HERE/samepng.py" "$SHOTS/home-map-before-trim.png" "$SHOTS/home-map-after-trim.png" 100 ||
    fail "low memory took tiles the map draws"
mark_log
fixes_at "$(awk -v a="$TILE_LAT" 'BEGIN { printf "%.6f", a + 0.03 }')" 3
fixes_at "$(awk -v a="$TILE_LAT" 'BEGIN { printf "%.6f", a + 0.05 }')" 3
lines=$(since_mark Broady:I) || fail "could not read the log"
[ "$(grep -c "a map tile could not be loaded: FileNotFoundException" <<<"$lines" || true)" = 1 ] ||
    fail "the log does not say once why the map has no tiles"
fixes_at "$TILE_LAT" 3
check_alive

# The emulator repeats the last fix each second until location is switched off. The last number of a fix acts as metres
# a second here: with 28 the speedometer was measured to show 63 mph, about 100 km/h, on CI's emulator.
drive_at() { # drive_at <latitude> <metres a second> <seconds>
    local i
    for i in $(seq 1 "$3"); do
        retry adb emu geo fix "$TILE_LON" "$1" 40 8 "$2" >/dev/null || fail "adb emu geo fix $TILE_LON $1 failed"
        sleep 1
    done
}
differ() { # differ <first picture> <second picture> [first row, columns]: Home below the shell is not the same in the two
    local said
    ! said=$(python3 "$HERE/samepng.py" "$SHOTS/$1.png" "$SHOTS/$2.png" "${@:3}" 2>&1) || return 1
    grep -q 'pixels differ by more' <<<"$said" || fail "could not compare $1 and $2: $said"
}

# Only the speedometer is compared, in the first 150 columns from row 300 down: the car on the map turns to an arrow as
# it moves. Location off stops the fixes, as a tunnel does.
log "a speed that is lost while driving does not read as standing still"
drive_at "$TILE_LAT" 0 4
# At once: reading the screen first takes longer than a fix counts as recent.
screencap "$SHOTS/home-speed-parked.png"
drive_at "$TILE_LAT" 28 4
screencap "$SHOTS/home-speed-driving.png"
retry adb shell settings put secure location_mode 0
sleep 8
shot home-speed-lost shortcuts_title
differ home-speed-parked home-speed-driving 300 150 || fail "the speedometer does not show a speed of 100 km/h"
differ home-speed-parked home-speed-lost 300 150 || fail "the speedometer shows a lost speed as standing still"
differ home-speed-driving home-speed-lost 300 150 || fail "the speedometer still shows a speed that was lost"
retry adb shell settings put secure location_mode 3

# Android's own boxes, such as the one that asks for the home app, cover part of Home and pause Broady. What is still
# seen must go on: the map draws a frame for each move, so frames tell that fixes still come.
log "the speed and the map go on behind a small window"
install_sim
retry adb shell am start -n "$SIM_PKG/.Cover" >/dev/null || fail "could not open the small window"
sleep 6
window=$(retry adb shell dumpsys window) || fail "could not read which app is in front"
grep -qE "mCurrentFocus=.* $SIM_PKG/$SIM_PKG\.Cover\}" <<<"$window" || fail "the small window is not in front"
mark_log
for step in 1 2 3 4 5; do
    drive_at "$(awk -v a="$TILE_LAT" -v s="$step" 'BEGIN { printf "%.6f", a + s * 0.0002 }')" 28 1
done
screencap "$SHOTS/home-behind-window.png"
frames=$(map_frames)
[ "$frames" -ge 1 ] || fail "the map stood still behind a small window while the car moved"
retry adb shell am force-stop "$SIM_PKG" || fail "could not close the small window"
# Broady is not the home app here, so the window leaves Android's own launcher in front.
open_app
check_alive
clear_look
adb shell setprop log.tag.BroadyMap "''" >/dev/null 2>&1 || true
retry adb shell settings put secure location_mode 0
apply_prefs lang=en

# ---------- what players and navigation apps send ----------
# ci/simapp takes one step at a time while Broady stays in front: opening Broady again would read everything anew and
# hide what it missed. Home's text can be read only while nothing plays, as the player's time ticks each second.
signal() { # signal <step>, see ci/simapp's Signals
    retry adb shell am broadcast -f 0x20 -n "$SIM_PKG/.Signals" --es do "$1" >/dev/null || fail "could not send $1"
    sleep 3
}
shows() { python3 "$HERE/expecttext.py" "$1" "${@:3}" || fail "$2"; } # shows <text> <what is wrong without it> [--desc]

open_app
log "skipping to another track shows as playing"
signal first-plays
screencap "$SHOTS/player-playing.png"
signal first-skips
screencap "$SHOTS/player-skipping.png"
python3 "$HERE/samepng.py" "$SHOTS/player-playing.png" "$SHOTS/player-skipping.png" 100 ||
    fail "the card changes while a player skips to another track"

log "a second player that starts takes the card"
signal first-pauses
shows "First Song" "the card does not show the first player"
signal second-plays
screencap "$SHOTS/player-second.png"
signal second-pauses
shows "Second Song" "a second player that started is not shown while the first is paused"

log "a player that starts after notification access was taken away and given back"
retry adb shell cmd notification disallow_listener "$PKG/$PKG.NotifListener" || fail "could not take back notification access"
sleep 4
shows "$(label media_allow_notif_short)" "the card does not ask for the notification access that was taken away"
shot player-no-access shortcuts_title
# Without the access, a tap on the speed card or on the drive card's map asks for it, as one on the player does. Broady is
# not opened again for this, as it has to notice by itself that the access is back.
opens_page() { # opens_page <what to tap> <page of Android's settings> <what it is>: the tap opens that page, and Back leaves it
    local window
    tap_text "$1" --exact
    sleep 4
    window=$(retry adb shell dumpsys window) || fail "could not read which app is in front"
    if ! grep -qE "mCurrentFocus=.* com\.android\.settings/[^ }]*$2" <<<"$window"; then
        grep 'mCurrentFocus' <<<"$window" >&2 || true
        fail "a tap on $3 does not open Android's page $2"
    fi
    once "press Back" adb shell input keyevent KEYCODE_BACK
    sleep 4
    check_alive
}
change_layout() { # change_layout <the one in use> <the one to pick>: in Settings, and back to Home
    open_settings
    tap_text "$(label settings_layout_title), $1" --exact
    sleep 3
    tap_text "$(label settings_layout_title), $2" --exact
    sleep 3
    check_pref layout "$(tr '[:upper:]' '[:lower:]' <<<"$2")"
    tap_key nav_home --exact
    sleep 4
}
opens_page "$(label nav_need_notif)" NotificationAccessSettings "the speed card without notification access"
# The access that is gone brings the first-run card up once Broady comes back.
tap_key action_done --exact
sleep 2
change_layout Solid Dock
opens_page "$(label nav_need_notif)" NotificationAccessSettings "the drive card's map without notification access"
change_layout Dock Solid
check_alive
on_screen shortcuts_title || fail "Home is not back in Solid"
retry adb shell am force-stop "$SIM_PKG" || fail "could not close the players"
retry adb shell cmd notification allow_listener "$PKG/$PKG.NotifListener" || fail "could not give notification access back"
sleep 5
signal first-plays
screencap "$SHOTS/player-access-back.png"
signal first-pauses
shows "First Song" "the player stays empty after notification access is given back"

log "a title and an artist of only spaces count as missing"
signal first-blank
# By the whole spoken description, as Home names a player that is not in All Apps "Music" too.
music=$(label media_music)
open_player=$(label cd_open_player)
shows "$music, $(label media_paused), $music, $open_player" "a blank title leaves an empty line" --desc
shot player-blank shortcuts_title
tap_key nav_apps --exact
sleep 4
shows "$music, $open_player" "the mini player has the wrong words for a paused track with a blank title" --desc
shot player-blank-apps tab_nav
signal first-plays
shows "$(label media_playing), $open_player" "the mini player has the wrong words for a playing track with a blank title" --desc
signal first-pauses
tap_key nav_home --exact
sleep 4

log "a player that names no state is not called paused"
signal first-stateless
shows "$music, $music, $open_player" "a player that names no state has words for one" --desc
shot player-stateless shortcuts_title
signal first-pauses
shows "$music, $(label media_paused), $music, $open_player" "a player that names no state at first is not called paused once it is" --desc
log "a player that handles media buttons only gets the press of one"
signal first-stateless
tap_key cd_play --exact
sleep 3
shows "$music, $(label media_now_playing), $(label media_playing), $open_player" "the play button does not reach a player that handles media buttons only" --desc
signal first-pauses

log "nothing but the player is in the mini player"
tap_key nav_apps --exact
sleep 4
python3 "$HERE/check_look.py" mini "$(label cd_play)" || fail "the mini player has something with no use"
tap_key nav_home --exact
sleep 4

log "notices that are not turns are not shown as one"
for step in download running recording; do
    signal "$step"
    shot "nav-$step" shortcuts_title
    shows "$(label nav_off_short)" "a notice that is not a turn ($step) is shown as one"
done

log "a new arrow is drawn when the words stay the same, and the trip text is shortened"
signal turn-right
shot nav-turn-right shortcuts_title
shows "Turn at Example Street" "the turn is not shown"
shows "Arrive 10:42 PM 1 hr 12 min" "a trip text split by hyphens is not shortened by its parts"
signal turn-right
shot nav-turn-right-again shortcuts_title
python3 "$HERE/samepng.py" "$SHOTS/nav-turn-right.png" "$SHOTS/nav-turn-right-again.png" 100 ||
    fail "the same turn posted again changed Home"
signal turn-left
shot nav-turn-left shortcuts_title
differ nav-turn-right nav-turn-left 100 || fail "the old arrow stays when only the arrow changes"
signal turn-drawn
shot nav-turn-drawn shortcuts_title
signal turn-drawn-other
shot nav-turn-drawn-other shortcuts_title
differ nav-turn-drawn nav-turn-drawn-other 100 || fail "the old arrow stays when only a drawn arrow changes"
log "an arrow on a solid background keeps its colours"
signal turn-solid
shot nav-turn-solid shortcuts_title
signal turn-solid-other
shot nav-turn-solid-other shortcuts_title
differ nav-turn-solid nav-turn-solid-other 100 || fail "an arrow on a solid background is a square of one colour"
retry adb uninstall "$SIM_PKG" >/dev/null || fail "could not uninstall the simapp"

log "with no player open, each button of the player opens one"
for key in cd_play cd_next cd_prev; do
    retry adb shell am force-stop com.google.android.music || fail "could not close the player"
    apply_prefs lang=en
    open_app
    shows "$(label media_nothing_playing)" "a player is still open"
    tap_key "$key" --exact
    sleep 5
    window=$(retry adb shell dumpsys window) || fail "could not read which app is in front"
    ! grep -qE "mCurrentFocus=.* $PKG/" <<<"$window" || fail "a tap on '$(label "$key")' with no player open does nothing"
done
retry adb shell am force-stop com.google.android.music || fail "could not close the player"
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
install_afresh
mark_log
open_app
languages_up() { # languages_up <name of the screenshot>: every language, nothing picked, and no way on yet
    python3 "$HERE/check_look.py" languages "$(label action_next)" "$(($(cat "$ROOT/languages.list" "$ROOT"/res/values*/strings.xml | grep -c -e $'\t' -e 'name="language_name"')))" ||
        fail "the first start does not ask for the language as it should"
    shot "$1" language_name
}
languages_up first-language
first_language || fail "English cannot be picked at the first start"
BROADY_TAPS=2
check_pref lang en
shot first-run firstrun_title
only_first_run "at the first start"
lines_up() { # Done and the layout tiles end level
    python3 "$HERE/check_look.py" firstrun "$(label action_done)" "$(label settings_layout_title)" ||
        fail "Done does not line up with the layout tiles"
}
lines_up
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
only_first_run "after another layout was picked"

# The card by night, for the layout previews on it, then by day again. Broady is not the home screen yet,
# so Android does not start it again before the preferences are written.
apply_prefs lang=en theme=dark
open_app
shot first-run-dark firstrun_title
only_first_run "after a new start"

# The theme turns while the card is up, which builds both the card and Home again.
midday
night no
apply_prefs lang=en theme=auto
open_app
mark_log
night yes
logged "auto theme: dark, from the unit's night mode" || fail "the theme did not turn with the first-run card up"
only_first_run "after the theme turned"
night no
any_time
# And at 1024x600, where the card must offer all three layouts too.
screen_size 1024 600 nobar
apply_prefs lang=en
open_app
offers_all
WANT_W=1024 WANT_H=600 shot first-run-1024x600 firstrun_title
lines_up
# The languages have to fit there as well. Nothing is chosen any more, so they come up again.
apply_prefs
open_app
WANT_W=1024 WANT_H=600 languages_up first-language-1024x600
screen_size "$WANT_W" "$WANT_H" bar
apply_prefs lang=en
open_app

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

# Nothing is taken back on Android's pages, as the checks after this one need every grant.
log "what is allowed opens Android's page for it in Settings, and the home screen is asked about first"
retry adb shell appops set "$PKG" WRITE_SETTINGS allow || fail "could not allow WRITE_SETTINGS"
open_settings
# With every grant in place the row on the first page says so.
tap_text "$(label settings_permissions_title), $(label status_allowed)" --exact
sleep 3
allowed_opens() { # allowed_opens <row title key> <page of Android's settings>
    opens_page "$(label "$1"), $(label status_allowed)" "$2" "Allowed for '$(label "$1")'"
}
allowed_opens settings_location_title InstalledAppDetails
allowed_opens settings_notif_title NotificationAccessSettings
allowed_opens settings_brightness_title AppWriteSettings
home_active="$(label settings_make_home_title), $(label status_active)"
tap_text "$home_active" --exact
sleep 3
shows "$(label homeswitch_restore_message)" "a tap on Active does not ask before the home screen is given back"
# The space around the card is described as Cancel too, and its centre lies under the card.
tap_key action_cancel --exact --text
sleep 3
check_alive
python3 "$HERE/expecttext.py" "$(label homeswitch_restore_message)" --gone || fail "Cancel did not close the question"
shows "$home_active" "Broady is not the home screen any more after Cancel" --desc
back_home
on_screen shortcuts_title || fail "the Home key does not lead to Home after Cancel"
! on_screen firstrun_title || fail "the first-run card came up with every grant still in place"

log "a grant taken back brings the first-run card back"
retry adb shell cmd notification disallow_listener "$PKG/$PKG.NotifListener" ||
    fail "could not take back notification access"
back_home
on_screen firstrun_title || fail "the first-run card did not come back when notification access was taken back"
card_shows settings_notif_title action_allow
card_shows settings_make_home_title status_active
shot first-run-again firstrun_title
only_first_run "when it came back"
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
