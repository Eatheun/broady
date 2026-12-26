# Part of ci/screenshots.sh: ci/screenshots/screens.sh sources this file last. Its header lists the checks.
# Each check starts Broady anew, so none relies on what another left.

fresh() { # fresh [preference name=value ...]
    apply_prefs lang=en "$@"
    mark_log
    open_app
}
pic() { # pic <name>: a picture for a reader, taken before the check that may fail the run
    screencap "$SHOTS/$1.png"
}
point() { # point <label>: where it is, as "x y"
    python3 "$HERE/tapbytext.py" "$1" --exact --where || fail "'$1' is not on screen"
}
double_tap() { # double_tap <label> <ms between the taps> [pixels right of the middle]
    local at
    at=$(point "$1")
    at="$((${at% *} + ${3:-0})) ${at#* }"
    # shellcheck disable=SC2086
    once "double tap $1" adb shell "CLASSPATH=$SIM_AT app_process /system/bin $SIM_PKG.Taps $at $2"
    sleep 3
}
open_apps() {
    tap_key nav_apps --exact
    sleep 4
}
MANAGE=$(label sort_most_used)
HINT=$(label level_hint)
INDONESIAN=$(python3 "$HERE/strkey.py" "$ID" language_name)
sees() { python3 "$HERE/expecttext.py" "$1" 2>/dev/null; }

install_sim
SIM_AT=$(retry adb shell pm path "$SIM_PKG" | tr -d '\r' | sed -n 's/^package://p')
[ -n "$SIM_AT" ] || fail "the simapp has no path"

# ---------- double taps ----------
log "a double tap does not land on what its first tap opened"
for gap in 60 120 200; do
    fresh layout=solid
    open_settings
    double_tap "$(label settings_permissions_title), $(label action_open)" "$gap"
    pic "double-tap-permissions-$gap"
    check_alive
    on_screen settings_android_title || fail "a double tap ($gap ms) on Permissions did not leave its page up"

    fresh layout=solid
    open_settings
    # Right of the middle, where the page has the tile of another layout.
    double_tap "$(label settings_layout_title), Solid" "$gap" 60
    pic "double-tap-layout-$gap"
    on_screen settings_menu_pos_title || fail "a double tap ($gap ms) on Layout did not leave its page up"
    check_pref layout solid

    fresh layout=dock
    open_settings
    tap_text "$(label settings_layout_title), Dock" --exact
    sleep 3
    # Left of the middle, where the tile of Dock is once Column has its bar down the side.
    double_tap "$(label settings_layout_title), Column" "$gap" -75
    pic "double-tap-layout-tile-$gap"
    check_pref layout column

    fresh
    open_apps
    double_tap "$(label apps_manage)" "$gap"
    pic "double-tap-manage-$gap"
    sees "$MANAGE" || fail "a double tap ($gap ms) on Manage did not leave its list open"
    retry adb shell input keyevent BACK
    sleep 2
    ! sees "$MANAGE" || fail "a double tap ($gap ms) on Manage opened two lists"
    on_screen tab_nav || fail "All Apps is not up once the Manage list is closed"

    open_settings
    double_tap "$(label settings_lang_title), $(label language_name)" "$gap"
    pic "double-tap-language-$gap"
    sees "$INDONESIAN" || fail "a double tap ($gap ms) on Language did not leave its list open"
    check_pref lang en
done
# The second tap lands beside the volume dialog, where one of its own closes it.
for gap in 60 120 200 400; do
    fresh layout=dock
    double_tap "$(label volume)" "$gap"
    pic "double-tap-volume-$gap"
    sees "$HINT" || fail "a double tap ($gap ms) on Volume did not leave its dialog open"
    retry adb shell input keyevent BACK
    sleep 2
    ! sees "$HINT" || fail "a double tap ($gap ms) on Volume opened two dialogs"
done
tap_key volume --exact
sleep 2
sees "$HINT" || fail "the volume dialog did not open"
once "tap beside the dialog" adb shell input tap 100 200
sleep 2
! sees "$HINT" || fail "a tap beside the volume dialog does not close it"

# A unit has whole levels, and no black screen, so it may not be at the level the finger left.
log "the level dialog shows the level the unit took, as the bar does"
track() { # the level dialog's track, as "x top bottom"
    python3 - "$HERE" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
l, t, r, b = next(v["bounds"] for v in nodes(dump()) if v["class"].endswith("SeekBar"))
print((l + r) // 2, t, b)
PY
}
percent() { # percent [label of a button]: the percentage in it, or the only one on screen
    python3 - "$HERE" "$@" <<'PY'
import re, sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
views = nodes(dump())
box = next(v["bounds"] for v in views if v["content-desc"] == sys.argv[2]) if len(sys.argv) > 2 else (0, 0, 9999, 9999)
print(*[v["text"] for v in views if re.fullmatch(r"\d+%", v["text"]) and box[0] <= v["bounds"][0] and v["bounds"][2] <= box[2]
        and box[1] <= v["bounds"][1] and v["bounds"][3] <= box[3]])
PY
}
dialog_agrees() { # dialog_agrees <volume|brightness> <pixels to drag up, or down when negative>
    local x top bottom from said bar
    tap_key "$1" --exact
    sleep 2
    read -r x top bottom <<<"$(track)"
    from=$(((top + bottom) / 2))
    once "drag the $1" adb shell input swipe "$x" "$from" "$x" $((from - $2)) 600
    sleep 1
    pic "level-$1-$2"
    said=$(percent)
    retry adb shell input keyevent BACK
    sleep 2
    bar=$(percent "$(label "$1")")
    echo "$1, dragged by $2: $said in the dialog, $bar in the bar"
    [ -n "$said" ] && [ "$said" = "$bar" ] || fail "the $1 dialog says '$said' and the bar '$bar'"
}
for by in 37 -61 83; do dialog_agrees volume "$by"; done
dialog_agrees brightness -400
dialog_agrees brightness 130

log "a tap in the language list"
fresh
open_settings
tap_text "$(label settings_lang_title), $(label language_name)" --exact
sleep 2
# A tap of its own still works on what came up.
tap_text "$INDONESIAN" --exact
check_pref lang in

# Two cards that are not approved ask at once, one prompt on top of the other, with Allow in the same place. A double
# tap on Allow must answer the one on top alone, whether that closes it or opens the system command warning.
log "a double tap on a card's prompt does not answer the prompt under it"
prompts() { # prompts <permission>: Home with two cards that want it
    local id
    for id in one two; do
        put_look "cards/$id/card.json" '{"format": 1, "id": "'"$id"'", "title": "Test card", "permissions": ["'"$1"'"]}'
        put_look "cards/$id/index.html" '<!DOCTYPE html><html><body><p>Test card</p></body></html>'
    done
    fresh advanced=true
    on_screen card_approve_title || fail "the cards did not ask"
    double_tap "$(label card_approve_button)" 200
}
approvals() { # how many cards were approved since the mark
    local lines
    lines=$(since_mark Broady:I) || fail "could not read the log"
    grep -cE 'card (one|two) approved' <<<"$lines" || true
}
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:one", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "custom:two", "x": 20, "y": 370, "w": 330, "h": 220}]}'
prompts speed
pic double-tap-prompt
on_screen card_approve_title || fail "a double tap on Allow answered the prompt under it too"
[ "$(approvals)" = 1 ] || fail "a double tap on Allow approved $(approvals) cards, it must be 1"
prompts system-commands
pic double-tap-prompt-system
on_screen card_sys_warn_title || fail "system commands were not asked about separately"
tap_key card_deny_button --exact
sleep 2
on_screen card_approve_title || fail "a double tap on Allow answered the prompt under the system command warning"
[ "$(approvals)" = 1 ] || fail "$(approvals) cards were approved, it must be the one on top alone"
clear_look
retry adb shell rm -rf "$LOOK/cards" || fail "could not remove the cards"

# ---------- the Home key ----------
log "the Home key closes an open dialog"
closes() { # closes <name> <a text of the dialog>
    sees "$2" || fail "the dialog did not open: $1"
    home_key
    pic "home-key-$1"
    on_screen shortcuts_title || fail "the Home key left a dialog on top of Home: $1"
}
last_at() { # last_at <label>: the match furthest from the shell, as "x y"
    python3 - "$HERE" "$1" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
hits = [v["bounds"] for v in nodes(dump()) if v["content-desc"] == sys.argv[2]]
if not hits:
    sys.exit("%r is not on screen" % sys.argv[2])
l, t, r, b = max(hits, key=lambda b: min(b[0], b[1]))
print((l + r) // 2, (t + b) // 2)
PY
}
long_press() { # long_press <label>
    local at
    at=$(last_at "$1") || fail "nothing to press"
    # shellcheck disable=SC2086
    once "long press $1" adb shell input swipe $at $at 1000
    sleep 3
}
fresh
open_apps
tap_key apps_manage --exact
sleep 2
closes manage "$MANAGE"
open_apps
long_press Calendar
closes app-menu "$(label menu_app_info)"
open_settings
tap_text "$(label settings_lang_title), $(label language_name)" --exact
sleep 2
closes language "$INDONESIAN"
long_press Settings
closes shortcut-picker "$(label action_clear)"
tap_key volume --exact
sleep 2
closes volume "$(label level_hint)"

# ---------- day and night ----------
log "a night switch closes an open list, and All Apps keeps its page"
app_names() { # the names of the cells in view
    python3 - "$HERE" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
print("|".join(v["content-desc"] for v in nodes(dump())
               if v["content-desc"] and v.get("long-clickable") == "true" and v["bounds"][1] > 250))
PY
}
midday
night no
fresh theme=auto
open_apps
first=$(app_names)
once "swipe to the second page" adb shell input swipe 1000 430 300 430 200
sleep 2
second=$(app_names)
[ -n "$second" ] && [ "$second" != "$first" ] || fail "All Apps did not turn to its second page: '$first', then '$second'"
pic night-page-day
mark_log
night yes
pic night-page-night
logged "auto theme: dark" || fail "the Auto theme did not follow the unit's night mode"
now=$(app_names)
[ "$now" = "$second" ] || fail "a night switch left the page of All Apps: it showed '$second', now '$now'"
tap_key tab_media --exact
sleep 2
media=$(app_names)
tap_key apps_manage --exact
sleep 2
sees "$MANAGE" || fail "the Manage list did not open"
night no
pic night-manage
! sees "$MANAGE" || fail "an open list stayed up in the old theme"
[ "$(app_names)" = "$media" ] || fail "a night switch left the Media tab"
tap_key tab_all --exact
sleep 2
once "swipe to the second page" adb shell input swipe 1000 430 300 430 200
sleep 2
tap_key nav_home --exact
sleep 2
tap_key nav_apps --exact
sleep 4
pic night-new-visit
[ "$(app_names)" = "$first" ] || fail "a new visit to All Apps does not start on its first page"
any_time

# ---------- Settings keeps its place ----------
log "Settings comes back from a page where it was left"
fresh advanced=true
open_settings
once "scroll Settings" adb shell input swipe 640 500 640 380 400
sleep 2
row="$(label settings_permissions_title), $(label action_open)"
was=$(point "$row")
tap_text "$row" --exact
sleep 3
on_screen settings_android_title || fail "the Permissions page did not open"
tap_key action_go_back --exact
sleep 3
pic settings-back
now=$(point "$row")
[ "$now" = "$was" ] || fail "Settings came back at another place: Permissions was at $was, and is at $now"

log "a tap on the choice already made builds nothing"
view_ids() {
    retry adb shell dumpsys activity "$ACT" | sed -nE 's/^ *([[:alnum:]_.$]+\{[0-9a-f]+) [VIG][F.].*/\1/p' |
        LC_ALL=C sort -u | grep . || fail "no views in Broady's window"
}
builds_nothing() { # builds_nothing <label of the choice already made>
    local was now kept total
    was=$(view_ids)
    tap_text "$1" --exact
    sleep 2
    now=$(view_ids)
    kept=$(LC_ALL=C comm -12 <(echo "$was") <(echo "$now") | wc -l)
    total=$(wc -l <<<"$was")
    echo "$1, tapped again: $kept of $total views kept"
    [ "$kept" = "$total" ] || fail "a tap on the choice already made built the screen again: $1"
}
fresh layout=solid textSize=normal
open_settings
for row in "settings_textsize_title text_normal" "settings_contrast_title toggle_off" "settings_motion_title toggle_off"; do
    read -r title choice <<<"$row"
    builds_nothing "$(label "$title"), $(label "$choice")"
done
tap_text "$(label settings_layout_title), Solid" --exact
sleep 3
on_screen settings_menu_pos_title || fail "the Layout page did not open"
builds_nothing "$(label settings_layout_title), Solid"

# ---------- another density in the same window ----------
log "another density is followed at once, with the window's size as it was"
screen_size 1280 720 nobar
fresh
logged "at 1280x720 units" || fail "Home is not laid out for the whole screen"
mark_log
retry adb shell wm density 213
sleep 6
pic density-213
logged "at 1067x600 units" || fail "Home was not laid out again for another density"
mark_log
retry adb shell wm density "$DPI"
sleep 6
pic density-back
logged "at 1280x720 units" || fail "Home was not laid out again when the density came back"
check_alive
screen_size "$WANT_W" "$WANT_H" bar
retry adb uninstall "$SIM_PKG" >/dev/null || fail "could not uninstall the simapp"
