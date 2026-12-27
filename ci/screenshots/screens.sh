# Part of ci/screenshots.sh, which sets the emulator up, has the helpers and sources this file. Its header lists the checks.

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

log "choosing a palette"
open_settings
in_palette() { # in_palette <palette> <day|night>: Settings, which is on screen, has the colours of this palette
    screencap "$TMP/ground.png"
    python3 "$HERE/palettes.py" "$TMP/ground.png" "$@" || fail "Settings is not in the colours of $1"
}
in_palette stone night
tap_text "$(label settings_colours_title), $(label palette_stone)" --exact
sleep 3
names=()
for palette in $PALETTES; do names+=("$(label "palette_$palette")"); done
for palette in ${PALETTES#stone }; do
    tap_text "$(label settings_colours_title), $(label "palette_$palette")" --exact
    sleep 3
    python3 "$HERE/check_choice.py" "$(label settings_colours_title)" "$(label "palette_$palette")" "${names[@]}" ||
        fail "the Colours page does not show the palette just tapped"
    check_pref palette "$palette"
    in_palette "$palette" night
done
shot settings-colours-dark-wattle action_go_back
tap_key nav_home --exact
sleep 4
shot home-dark-wattle shortcuts_title
retry adb shell am force-stop "$PKG"
open_app
open_settings
in_palette wattle night
tap_text "$(label settings_colours_title), $(label palette_wattle)" --exact
sleep 3
tap_text "$(label settings_colours_title), $(label palette_stone)" --exact
check_pref palette stone
tap_key action_go_back --exact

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
keep_indonesian
STRINGS=$ID
indonesian=$(label language_name)
open_settings
tap_key settings_lang_title --exact
sleep 2
change_language() { # change_language <its name> <tag> <strings file>
    tap_text "$1, $(label action_use)" --exact
    STRINGS=$3
    check_pref lang "$2"
    sleep 4
    on_screen settings_lang_title || fail "a tap on $1 did not change the language"
    on_screen lang_in_use || fail "the Language page does not say which language is in use"
    check_alive
}
change_language English en "$EN"
change_language "$indonesian" in "$ID"

# ---------- passes ----------
# English is the language of the app itself, and Indonesian one that is kept on the unit. ar-XB is the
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

# ---------- day and night ----------
log "a night switch closes an open list, and All Apps keeps its page"
app_names() { # the names of the cells in view
    python3 - "$HERE" <<'PY'
import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
print("|".join(v["name"] for v in nodes(dump())
               if v["name"] and v.get("long-clickable") == "true" and v["class"] == "android.widget.Button"))
PY
}
MANAGE=$(label sort_most_used)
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
