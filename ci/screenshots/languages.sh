# The languages to download, sourced at the end of the full part. The header of ci/screenshots.sh lists the checks.

name_of() { awk -F '\t' -v tag="$1" '$1 == tag {print $2}' "$ROOT/languages.list"; }
hash_of() { awk -F '\t' -v tag="$1" '$1 == tag {print $3}' "$ROOT/languages.list"; }
saved_choice() { # saved_choice <in use> <waited for>
    check_pref lang "$1"
    check_pref langNext "$2"
}
language_page() {
    open_settings
    tap_text "$(label settings_lang_title), $(label "${1:-language_name}")" --exact
    sleep 3
}
offers() { # offers <tag> <string key>: the row of this language has a button that says so
    python3 "$HERE/expecttext.py" "$(name_of "$1"), $(label "$2")" --desc 2>/dev/null
}
row_button() { # row_button <tag> <string key>
    tap_text "$(name_of "$1"), $(label "$2")" --exact
}
# What the unit keeps of a language: 32 bytes of hash, 4 for the number of the list, then the file. A row far down the
# list is not looked for on the screen; the file on the unit says that it came.
file_of() { # file_of <tag>: copies it here, as a strings file for the checks
    adb exec-out cat "$LANGUAGES/$1" 2>/dev/null | tail -c +37 > "$TMP/$1.properties"
    printf '%s' "$TMP/$1.properties"
}
is_listed() { # is_listed <tag>: the unit has the very file the signed list names
    [ "$(sha256sum < "$(file_of "$1")" | cut -d ' ' -f 1)" = "$(hash_of "$1")" ]
}
comes() { # comes <seconds> <command...>
    local end=$((SECONDS + $1))
    shift
    until "$@"; do
        [ "$SECONDS" -lt "$end" ] || return 1
        sleep 2
    done
}
in_language() { # in_language <tag>: the Language page is up in this language, in the words of the unit's own file
    STRINGS=$(file_of "$1")
    on_screen settings_lang_title && on_screen lang_in_use
}
# Setting the time is what a person does on the unit's own page; it is told to every app.
set_time() { # set_time <seconds since 1970>
    retry adb shell service call alarm 2 i64 "${1}000" >/dev/null || fail "could not set the time"
}

log "languages: Indonesian stays without a network after a fresh install"
network disable
retry adb uninstall "$PKG" >/dev/null || fail "could not uninstall Broady"
retry adb install -r "$APK" >/dev/null || fail "could not install the APK again"
STRINGS=$EN
open_app
close_first_run
keep_indonesian
STRINGS=$ID
language_page
is_listed in || fail "the Indonesian Broady brings along is not the file the list names"
saved_choice in ""
shot languages-kept-offline settings_lang_title

log "languages: a download without a network"
row_button de action_download
comes 60 offers de action_try_again || fail "a download without a network does not say that it failed"
on_screen lang_failed || fail "the row does not say why it failed"
saved_choice in de
shot languages-failed settings_lang_title
retry adb shell am force-stop "$PKG" >/dev/null || fail "could not stop Broady"
open_app
language_page
saved_choice in de

log "languages: with the network back it comes by itself"
network enable
comes 120 is_listed de || { pic languages-not-come; fail "the language did not come once the network was back"; }
comes 20 in_language de || { pic languages-not-changed; fail "Broady is not in the language that came"; }
saved_choice de ""
shot languages-german settings_lang_title

log "languages: a wrong date"
now=$(date +%s)
set_time $((now - 20 * 365 * 86400))
row_button es action_download
comes 60 offers es action_try_again || fail "a download with a wrong date does not say that it failed"
shot languages-wrong-date settings_lang_title
set_time "$(date +%s)"
comes 120 is_listed es || { pic languages-not-come; fail "the language did not come once the date was right"; }
comes 20 in_language es || { pic languages-not-changed; fail "Broady is not in the language that came"; }

log "languages: an update"
printf 'language_name=Bahasa Indonesia\nsettings_lang_title=Lama\n' > "$TMP/old.properties"
python3 - "$TMP/old.properties" "$TMP/old" <<'PY'
import hashlib, sys
data = bytes(4) + open(sys.argv[1], "rb").read()
open(sys.argv[2], "wb").write(hashlib.sha256(data).digest() + data)
PY
retry adb push "$TMP/old" /sdcard/broady-old >/dev/null || fail "could not push the older language"
retry adb shell "cat /sdcard/broady-old > $LANGUAGES/in && rm /sdcard/broady-old" || fail "could not write the older language"
apply_prefs lang=en
STRINGS=$EN
open_app
language_page
offers in action_update && on_screen lang_update || fail "a language from an older list is offered no update"
shot languages-update settings_lang_title
row_button in action_update
comes 60 is_listed in || { pic languages-not-updated; fail "the update did not come"; }
comes 10 offers in action_use || fail "the updated language cannot be used"
saved_choice en ""

log "languages: taking one off the unit"
row_button in action_use
comes 20 in_language in || fail "Broady is not in the language that was picked"
row_button in action_remove
sleep 2
pic languages-remove
tap_key action_remove --exact --text
STRINGS=$EN
comes 20 on_screen lang_follow || fail "Broady does not follow the unit once its language is gone"
comes 10 offers in action_download || fail "a removed language is not offered again"
[ -z "$(adb shell ls "$LANGUAGES" | grep -x in)" ] || fail "the file of a removed language is still there"
shot languages-removed settings_lang_title

log "languages: the first start, with one that is downloaded"
fresh_start() { # fresh_start: Broady as on a new unit, at its languages, with German picked
    retry adb uninstall "$PKG" >/dev/null || fail "could not uninstall Broady"
    retry adb install -r "$APK" >/dev/null || fail "could not install the APK again"
    STRINGS=$EN
    open_app
    tap_text "$(name_of de)" --exact
    sleep 1
    shot "$1" language_name
    tap_key action_next --exact --desc
}
fresh_start languages-first-picked
comes 60 is_listed de || { pic languages-not-come; fail "the language picked at the first start did not come"; }
saved_choice de ""
STRINGS=$(file_of de)
comes 20 on_screen firstrun_title || { pic languages-not-changed; fail "the first-run card is not in the language that was picked"; }
shot languages-first-german firstrun_title

log "languages: the first start, without a network"
network disable
fresh_start languages-first-offline
comes 60 on_screen lang_later || fail "the first start does not say that the language did not come"
shot languages-first-later lang_later
tap_key action_next --exact --desc
sleep 3
on_screen firstrun_title || fail "the first start does not go on without the language"
saved_choice "" de
network enable
comes 120 is_listed de || { pic languages-not-come; fail "the language picked at the first start did not come later"; }
STRINGS=$(file_of de)
comes 20 on_screen firstrun_title || { pic languages-not-changed; fail "the first-run card is not in the language that came"; }
only_first_run "after its language changed"
saved_choice de ""
tap_key action_done --exact
sleep 2
! on_screen firstrun_title || fail "Done did not close the first-run card"
