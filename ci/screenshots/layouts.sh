# Part of ci/screenshots.sh, which sets the emulator up, has the helpers and sources this file. Its header lists the checks.

# ---------- a saved position and its weather ----------
log "a position and its weather, saved for the pictures"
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
send_fix
retry adb shell settings put secure location_mode 3
[ "$(retry adb shell settings get secure location_mode | tr -d '\r')" != 0 ] || fail "location could not be switched on"
deadline=$((SECONDS + 45))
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

# ---------- the curated layouts at the plan's sizes ----------
# Each curated layout is picked, as a tap in Settings saves it, and Home opens on screens of
# 1280x720 and 1024x600 with the navigation bar hidden, so the window is the whole screen
# (Broady is preconfirmed, so Android's immersive-mode confirmation does not cover it),
# and of 1280x720 with the bar, a 1280x672 window. At 160 dpi a unit is a pixel. Home logs
# the layout it used, its variant and the size in units; at 1024x600 that is the small-screen
# variant of each. At 1280x720 each is shown by night too, and All Apps with its shell by day
# and by night; at 1024x600 Solid and Dock are, and the Layout page, which must offer all three.
# The screen size and the bar are put back after.
log "the curated layouts at the plan's sizes"
STRINGS=$EN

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

for size in "1280 720 nobar 1280x720" "1280 720 bar 1280x672"; do
    set -- $size
    screen_size "$1" "$2" "$3"
    layout_shot "solid-$4" solid "$1" "$2" yes "Home layout Solid, variant 0, at $4 units, from the built-in solid.json"
    layout_shot "dock-$4" dock "$1" "$2" no "Home layout Dock, variant 0, at $4 units, from the built-in dock.json"
    layout_shot "column-$4" column "$1" "$2" no "Home layout Column, variant 0, at $4 units, from the built-in column.json"
done
# All Apps and Settings start and end where Home's cards do. Solid has a card at both ends. Column, whose shell is down
# the side, has none at the far end, so what it leaves there is what Solid does.
card_edges() { # card_edges <screen width> <string key of a text on a card of Home>: where that card starts and ends
    python3 "$HERE/check_edges.py" "$1" --card "$(label "$2")" || fail "could not measure the card of Home with $2"
}
for size in "1280 720 bar" "1920 720 nobar"; do
    set -- $size
    screen_size "$1" "$2" "$3"
    for layout in solid column; do
        apply_prefs lang=en layout="$layout"
        open_app
        WANT_W=$1 WANT_H=$2 shot "edges-home-$layout-$1" media_nothing_playing
        media=$(card_edges "$1" media_nothing_playing)
        if [ "$layout" = solid ]; then
            speed=$(card_edges "$1" nav_hint)
            start=${speed% *} end=${media#* }
        else
            start=${media% *}
        fi
        tap_key nav_apps --exact
        sleep 4
        WANT_W=$1 WANT_H=$2 shot "edges-apps-$layout-$1" tab_nav
        on_screen media_nothing_playing || fail "All Apps at $1x$2 does not show its mini player"
        python3 "$HERE/check_edges.py" "$1" "$start" "$end" || fail "All Apps at $1x$2 in $layout does not have the edges of Home"
        open_settings
        WANT_W=$1 WANT_H=$2 shot "edges-settings-$layout-$1" settings_advanced_title
        python3 "$HERE/check_edges.py" "$1" "$start" "$end" || fail "Settings at $1x$2 in $layout does not have the edges of Home"
    done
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
    WANT_W=1024 WANT_H=600 shot "settings-layout$night-1024x600" action_go_back
done

# The widest the levels get, beside each other and beside the clock.
log "levels at 100% in large text"
levels() { # levels <volume> <brightness>
    retry adb shell media volume --stream 3 --set "$1" >/dev/null || fail "could not set the volume"
    retry adb shell settings put system screen_brightness "$2" || fail "could not set the brightness"
}
volume=$(retry adb shell media volume --stream 3 --get | tr -d '\r' | sed -nE 's/.*volume is ([0-9]+) in range.*/\1/p')
brightness=$(retry adb shell settings get system screen_brightness | tr -d '\r')
levels 15 255
TEXT_SIZE=large layout_shot solid-full-1024x600 solid 1024 600 yes "$SOLID"
TEXT_SIZE=large layout_shot dock-full-1024x600 dock 1024 600 no "$DOCK"
python3 "$HERE/expecttext.py" "100%" || fail "the levels are not at 100%"
levels "$volume" "$brightness"

# A large screen is 1600x900 units at most in its tighter direction, so Home and the bar grow with the other screens.
log "a large screen"
screen_size 2160 1440 nobar
SHARED_PX=1 layout_shot solid-2160x1440 solid 2160 1440 yes "Home layout Solid, variant 0, at 1600x1067 units, from the built-in solid.json"
tap_key nav_apps --exact
sleep 4
WANT_W=2160 WANT_H=1440 shot layout-solid-2160x1440-apps tab_nav
screen_size 1024 600 nobar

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

# Wait for such a Home, a minute at most.
wait_sizes_passed_with() { # wait_sizes_passed_with <where> <text or spoken description>...
    local where=$1
    shift
    for _ in $(seq 1 30); do
        if sizes_passed_with "$@"; then return 0; fi
        sleep 2
    done
    since_mark Broady:I | grep -F "Home size check" | tail -1 >&2 || true
    fail "$where: the size check passed no Home with all of: $(printf '"%s" ' "$@")"
}

nav_shot() { # nav_shot <curated layout> [ending of the picture's name]
    local file="$SHOTS/nav-$1${2:-}.png" lines
    apply_prefs lang=en layout="$1"
    mark_log
    open_app
    wait_sizes_passed_with "nav-$1" "Turn right onto Example Street" "Long Drive Home" "$(label cd_like)" "$(label cd_pause)"
    # What is read while driving: the turn and the trip, at least 32 units and whole.
    ! driving_text "Home texts under 32 units" || fail "nav-$1: driving text is under 32 units"
    ! driving_text "Home texts cut" || fail "nav-$1: driving text is cut"
    ! driving_text "Home texts past their box" || fail "nav-$1: driving text is drawn past its box"
    logged "$SAVED_FIX" || fail "nav-$1: Home did not start from the saved position"
    check_home_sizes
    check_alive
    screencap "$file"
    python3 "$HERE/pngcheck.py" "$file" "$WANT_W" "$WANT_H" || fail "screenshot nav-$1 has a problem"
    log "screenshot nav-$1 ($(stat -c%s "$file") bytes)"
    # A new distance and a new second of the track each change one text in place: Home is not laid out again for them.
    mark_log
    sleep 10
    lines=$(since_mark Broady:I) || fail "could not read the log"
    passes=$(grep -c "Home size check" <<<"$lines" || true)
    log "nav-$1: Home was laid out $passes times in 10 s"
    [ "$passes" -le 2 ] || fail "nav-$1: Home is laid out again for news that moves nothing: $passes times in 10 s"
}

# Home's last line of this kind names a text about the turn or the trip.
driving_text() { # driving_text <start of the line in the log>
    local lines
    lines=$(since_mark Broady:I) || fail "could not read the log"
    lines=$(grep -F "$1" <<<"$lines" | tail -1)
    [ -n "$lines" ] || fail "Home did not log '$1'"
    grep -E '\| ((in )?[0-9]+ (m|米)|[^|]*(Example Street|人民路|ETA 09:12)[^|]*) \|' <<<"$lines"
}

start_sim() {
    retry adb shell "am force-stop $SIM_PKG && am start-foreground-service -n $SIM_PKG/.Sim" >/dev/null ||
        fail "could not start the music and navigation simulator"
}

unseen_stays() { # unseen_stays <what covers Home>: no text on Home changes in 8 s, though the news goes on
    local lines
    sleep 3
    mark_log
    sleep 8
    lines=$(since_mark Broady:W) || fail "could not read the log"
    ! grep -F "Home changed a text that nobody can see" <<<"$lines" || fail "Home fills in its texts behind $1"
}

log "Home while navigating with music on"
install_sim
start_sim
nav_shot solid
nav_shot dock
nav_shot column
screen_size 1024 600 nobar
for layout in solid dock; do WANT_W=1024 WANT_H=600 nav_shot "$layout" -1024x600; done
screen_size "$WANT_W" "$WANT_H" bar

log "nothing on Home is filled in while it cannot be seen"
# The simulator starts once Settings is up: the Settings button cannot be looked up while Home moves each second.
for layout in solid dock; do
    retry adb shell am force-stop "$SIM_PKG" || fail "could not stop the simulator"
    apply_prefs lang=en layout="$layout"
    open_app
    open_settings
    start_sim
    unseen_stays "Settings, in $layout"
    retry adb shell am start -a android.settings.SETTINGS >/dev/null || fail "could not open the Android settings"
    unseen_stays "another app, in $layout"
    # The news did reach Broady: Home comes up with the turn and the track.
    mark_log
    home_key
    wait_sizes_passed_with "$layout, shown again" "Turn right onto Example Street" "Long Drive Home"
done

# A step is sent before Home opens, so Home is laid out, and judged, with it.
log "turns with no distance, with one in words, and in scripts with tall letters"
retry adb shell am force-stop "$SIM_PKG" || fail "could not stop the simulator"
turn_step() { # turn_step <curated layout> <step> [ending of the picture's name]
    local file="$SHOTS/nav-$1-$2${3:-}.png" turn
    case $2 in
        turn-street) turn=("Turn right onto Example Street") ;;
        turn-in) turn=("in 300 m" "Turn right onto Example Street") ;;
        turn-scripts) turn=("300 m" "انعطف يمينا 中文 Example Street") ;;
        turn-chinese) turn=("300 米" "右转进入人民路") ;;
    esac
    retry adb shell am broadcast -f 0x20 -n "$SIM_PKG/.Signals" --es do "$2" >/dev/null || fail "could not send $2"
    apply_prefs lang=en layout="$1"
    mark_log
    open_app
    wait_sizes_passed_with "$1, $2" "${turn[@]}"
    check_alive
    ! driving_text "Home texts past their box" || fail "$1, $2: a line of the instruction is cut through"
    # Two lines of tall letters may not fit; then the first shows whole.
    [ "$2" = turn-scripts ] || ! driving_text "Home texts cut" || fail "$1, $2: the instruction is cut though it has room"
    screencap "$file"
    python3 "$HERE/pngcheck.py" "$file" "$WANT_W" "$WANT_H" || fail "screenshot nav-$1-$2${3:-} has a problem"
}
for layout in solid dock; do
    for step in turn-street turn-in turn-scripts; do turn_step "$layout" "$step"; done
done
# The lowest turn box of the three: a distance in tall letters keeps its place beside the arrow there.
screen_size 1024 600 nobar
WANT_W=1024 WANT_H=600 turn_step dock turn-chinese -1024x600
screen_size "$WANT_W" "$WANT_H" bar
retry adb uninstall "$SIM_PKG" >/dev/null || fail "could not uninstall the simapp"
apply_prefs lang=en
