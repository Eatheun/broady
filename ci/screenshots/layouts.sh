# Part of ci/screenshots.sh, which sets the emulator up, has the helpers and sources this file. Its header lists the checks.

save_position

# ---------- the curated layouts at the plan's sizes ----------
# Each curated layout is picked, as a tap in Settings saves it, and Home opens on screens of
# 1280x720 and 1024x600 with the navigation bar hidden, so the window is the whole screen
# (Broady is preconfirmed, so Android's immersive-mode confirmation does not cover it),
# and of 1280x720 with the bar, a 1280x672 window. At 160 dpi a unit is a pixel. Home logs
# the layout it used, its variant and the size in units; at 1024x600 that is the small-screen
# variant of Dock and Column. At 1280x720 each is shown by night too, and All Apps with its shell by day
# and by night; at 1024x600 Solid and Dock are, and the Layout page, which must offer all three.
# The screen size and the bar are put back after.
log "the curated layouts at the plan's sizes"
STRINGS=$EN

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
        python3 "$HERE/check_edges.py" "$1" "$start" "$end" "$(label nav_home)" || fail "All Apps at $1x$2 in $layout does not have the edges of Home"
        open_settings
        WANT_W=$1 WANT_H=$2 shot "edges-settings-$layout-$1" settings_theme_title
        python3 "$HERE/check_edges.py" "$1" "$start" "$end" "$(label nav_home)" || fail "Settings at $1x$2 in $layout does not have the edges of Home"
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
    open_settings
    check_settings first "$(label settings_advanced_title)" whole
    shot "layout-$1-day-settings" settings_advanced_title
done

# The shell down the side here has no clock, so nothing on it changes but by what is drawn over it.
log "a page of apps that is not in view does not show over the shell"
put_look layout.json '{"format": 2, "name": "Side", "shell": {"edge": "start", "items": ["home", "apps", "settings"]}, "home": [{"card": "speed", "col": 1, "row": 1, "cols": 4, "rows": 3}]}'
apply_prefs lang=en
open_app
open_apps
shot apps-side-first tab_nav
once "swipe to the second page" adb shell input swipe 1000 430 300 430 200
sleep 2
shot apps-side-second tab_nav
! python3 "$HERE/samepng.py" "$SHOTS/apps-side-first.png" "$SHOTS/apps-side-second.png" 100 2>/dev/null ||
    fail "the swipe did not turn the page of All Apps"
python3 "$HERE/samepng.py" "$SHOTS/apps-side-first.png" "$SHOTS/apps-side-second.png" 0 104 ||
    fail "the shell beside All Apps does not look the same on the second page of apps"
clear_look
screen_size 1024 600 nobar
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

# A large screen is 1600x900 units at most in its tighter direction, so Home and the bar grow with the other screens.
log "a large screen"
screen_size 2160 1440 nobar
SHARED_PX=1 layout_shot solid-2160x1440 solid 2160 1440 yes "Home layout Solid, variant 0, at 1600x1067 units, from the built-in solid.json"
tap_key nav_apps --exact
sleep 4
WANT_W=2160 WANT_H=1440 shot layout-solid-2160x1440-apps tab_nav
screen_size "$WANT_W" "$WANT_H" bar
clear_look
