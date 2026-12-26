# Part of ci/screenshots.sh, which sets the emulator up, has the helpers and sources this file. Its header lists the checks.

# ---------- what players and navigation apps send ----------
# ci/simapp takes one step at a time while Broady stays in front: opening Broady again would read everything anew and
# hide what it missed. Home's text can be read only while nothing plays, as the player's time ticks each second.
signal() { # signal <step>, see ci/simapp's Signals
    retry adb shell am broadcast -f 0x20 -n "$SIM_PKG/.Signals" --es do "$1" >/dev/null || fail "could not send $1"
    sleep 3
}
shows() { python3 "$HERE/expecttext.py" "$1" "${@:3}" || fail "$2"; } # shows <text> <what is wrong without it> [--desc]

install_sim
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
shows "Arrive 10:42 PM" "a trip text split by hyphens is not shortened by its parts"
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
retry adb uninstall "$PKG" >/dev/null || fail "could not uninstall Broady"
retry adb install -r "$APK" >/dev/null || fail "could not install the APK again"
mark_log
open_app
shot first-run firstrun_title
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
lines_up
screen_size "$WANT_W" "$WANT_H" bar
