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

. "$HERE/screenshots/touch.sh"
