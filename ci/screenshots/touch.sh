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
double_tap() { # double_tap <label> <ms between the taps>
    local at
    at=$(point "$1")
    # shellcheck disable=SC2086
    once "double tap $1" adb shell "CLASSPATH=$SIM_AT app_process /system/bin $SIM_PKG.Taps $at $2"
    sleep 3
}
# What the Home key sends to the home screen that is in front already.
home_key() {
    retry adb shell am start -n "$ACT" -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null ||
        fail "could not press Home"
    sleep 3
}
night() { # night <yes|no>: the unit's night mode, which the Auto theme follows
    retry adb shell cmd uimode night "$1" >/dev/null || fail "could not switch the unit's night mode"
    sleep 5
}
open_apps() {
    tap_key nav_apps --exact
    sleep 4
}
MANAGE=$(label sort_most_used)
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
    double_tap "$(label settings_layout_title), Solid" "$gap"
    pic "double-tap-layout-$gap"
    on_screen settings_menu_pos_title || fail "a double tap ($gap ms) on Layout did not leave its page up"
    check_pref layout solid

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
# A tap of its own still works on what came up.
tap_text "$INDONESIAN" --exact
check_pref lang in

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
tap_key nav_home --exact
sleep 2
open_apps
once "swipe to the second page" adb shell input swipe 1000 430 300 430 200
sleep 2
tap_key nav_home --exact
sleep 2
tap_key nav_apps --exact
sleep 4
pic night-new-visit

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
fresh textSize=normal
open_settings
for row in "settings_textsize_title text_normal" "settings_contrast_title toggle_off" "settings_motion_title toggle_off"; do
    read -r title choice <<<"$row"
    was=$(view_ids)
    tap_text "$(label "$title"), $(label "$choice")" --exact
    sleep 2
    now=$(view_ids)
    kept=$(LC_ALL=C comm -12 <(echo "$was") <(echo "$now") | wc -l)
    total=$(wc -l <<<"$was")
    echo "$(label "$title"), $(label "$choice"), tapped again: $kept of $total views kept"
    [ "$kept" = "$total" ] || fail "a tap on the choice already made built the screen again: $title"
done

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
