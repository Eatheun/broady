# Part of ci/screenshots.sh, which sets the emulator up, has the helpers and sources this file. Its header lists the checks.

# ---------- look files and a card that throws ----------
STRINGS=$EN

log "a layout file of its own, saved with a byte-order mark first"
apply_prefs lang=en
put_look layout.json $'\xEF\xBB\xBF''{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "speed", "x": 20, "y": 218, "w": 264, "h": 140}]}'
open_app
check_alive
on_screen nav_hint || fail "Home does not show the speed panel the layout file names"
! on_screen shortcuts_title || fail "Home did not follow the layout file: the shortcuts are still there"

# While shared storage is gone the screen cannot be read, as the view dump goes there: the log tells instead.
log "a theme switch while shared storage is gone keeps the layout file"
midday
night no
apply_prefs lang=en theme=auto
open_app
mark_log
retry adb shell sm unmount emulated >/dev/null || fail "could not unmount shared storage"
sleep 3
night yes
screencap "$SHOTS/storage-gone.png"
logged "auto theme: dark" || fail "the theme did not switch while shared storage was gone"
swapped=
! logged "from the built-in" || swapped=1
retry adb shell sm mount emulated >/dev/null || fail "could not mount shared storage"
sleep 10
screencap "$SHOTS/storage-back.png"
[ -z "$swapped" ] || fail "the built-in layout took the place of the layout file while shared storage was gone"
check_alive
logged "units, from layout.json" || fail "the files were not read again once shared storage was back"
on_screen nav_hint || fail "Home does not show the speed panel once shared storage is back"
! on_screen shortcuts_title || fail "Home lost the layout file when shared storage was gone"
night no
any_time

# In a theme that does not follow the time, so nothing else has the files read again. The row is found first.
log "custom files switched off and on while shared storage is gone are read once it is back"
apply_prefs lang=en theme=light advanced=true
open_app
open_settings
off_at=$(python3 "$HERE/tapbytext.py" "$(label settings_custom_cards_title), $(label toggle_off)" --exact --where) &&
    on_at=$(python3 "$HERE/tapbytext.py" "$(label settings_custom_cards_title), $(label toggle_on)" --exact --where) ||
    fail "the Custom cards row is not on screen"
retry adb shell sm unmount emulated >/dev/null || fail "could not unmount shared storage"
sleep 3
mark_log
for to in "$off_at" "$on_at"; do
    # shellcheck disable=SC2086
    once "switch custom files" adb shell input tap $to
    sleep 3
done
missed=
logged "from the built-in solid.json" && ! logged "units, from layout.json" || missed=1
mark_log
retry adb shell sm mount emulated >/dev/null || fail "could not mount shared storage"
sleep 10
screencap "$SHOTS/storage-back-switched.png"
[ -z "$missed" ] || fail "the custom files were not switched while shared storage was gone"
check_alive
logged "units, from layout.json" || fail "the files were not read again once shared storage was back, after the switch"
tap_key nav_home --exact
sleep 4
on_screen nav_hint || fail "Home does not show the speed panel after custom files were switched without shared storage"
! on_screen shortcuts_title || fail "Home lost the layout file when custom files were switched without shared storage"

log "a layout in the layouts folder, picked in Settings"
clear_look
apply_prefs lang=en
put_look layouts/errands.json '{"format": 2, "name": "Errands", "shell": {"edge": "bottom", "items": ["home", "apps", "settings"]}, "home": [{"card": "speed", "col": 1, "row": 1, "cols": 3, "rows": 2}]}'
put_look layouts/broken.json '{"format": 2'
mark_log
open_app
on_screen shortcuts_title || fail "a layout in the layouts folder changed Home before it was picked"
open_settings
tap_text "$(label settings_layout_title), Solid" --exact
sleep 3
logged "layouts/broken.json is not offered: it is not a JSON object" ||
    fail "the broken file in the layouts folder was not reported in the log"
# Three tiles fill the width, so this one is scrolled to.
once "swipe to the layouts of the folder" adb shell input swipe 1100 300 200 300 300
sleep 2
shot settings-layout-folder-tiles action_go_back
tap_text "$(label settings_layout_title), Errands" --exact
sleep 3
logged "Home layout Errands, variant 0, at " || fail "a tap on a layout in the layouts folder did not put it on Home"
check_pref layout layouts/errands.json
shot settings-layout-folder action_go_back
tap_key nav_home --exact
sleep 4
shot home-layout-folder nav_hint
check_home_sizes
! on_screen shortcuts_title || fail "Home did not follow the layout picked from the layouts folder"
retry adb shell am force-stop "$PKG"
mark_log
open_app
logged "units, from layouts/errands.json" || fail "the layout picked from the layouts folder did not outlive a restart"
retry adb shell am force-stop "$PKG"
retry adb shell rm -f "$LOOK/layouts/errands.json" || fail "could not remove the picked layout"
mark_log
open_app
check_alive
logged "layouts/errands.json is not used at " || fail "the missing picked layout was not reported in the log"
logged "Home layout Column, variant 0, at " || fail "Column did not come up for a picked layout whose file is gone"
clear_look

log "a broken theme and a broken layout"
apply_prefs lang=en
put_look theme.css 'day { text: red; }'
put_look layout.json '{"format": 1, "default": [{"id": "nope"'
mark_log
open_app
# A layout that cannot be used brings up the built-in fallback, Column: drive and media,
# no shortcuts.
shot home-broken-look media_no_music
! on_screen shortcuts_title || fail "the broken layout.json did not bring up the built-in fallback"
logged "theme.css was not read" || fail "the broken theme.css was not reported in the log"
logged "layout.json is not used at " || fail "the broken layout.json was not reported in the log"
logged "Home layout Column, variant 0, at " || fail "the built-in fallback did not come up for the broken layout.json"
clear_look

log "files made to break Broady: a theme.css of 300 MB, and a layout.json and a tiles.json of nothing but brackets"
apply_prefs lang=en
put_look theme.css ''
retry adb shell truncate -s 300M "$LOOK/theme.css" || fail "could not make the huge theme.css"
put_look layout.json "$(printf '%016000d' 0 | tr 0 '[')"
put_look tiles.json "$(printf '%0100000d' 0 | tr 0 '[')"
mark_log
open_app
check_alive
logged "theme.css is over 256 KB" || fail "the huge theme.css was not reported in the log"
logged "layout.json is not used at " || fail "the deeply nested layout.json was not reported in the log"
logged "tiles.json was not read" || fail "the deeply nested tiles.json was not reported in the log"
logged "Home layout Column, variant 0, at " || fail "Home did not come up in the fallback for the deeply nested layout.json"
clear_look

log "a theme.css from before the palettes, with a content edge past the far side"
apply_prefs lang=en theme=light layout=column palette=wattle
put_look theme.css "$(cat "$ROOT/test/old-theme.css"; echo 'both { content-edge: 99999; } day { window: #204060; }')"
mark_log
open_app
open_settings
logged "theme.css: content-edge is out of its range" || fail "the content edge out of its range was not reported in the log"
logged "theme.css: these names have no place any more and change nothing: [accent-light, " ||
    fail "the names that have no place any more were not reported in the log"
shot settings-old-theme settings_theme_title
python3 "$HERE/palettes.py" "$SHOTS/settings-old-theme.png" "#204060" || fail "the old theme.css does not win over the palette"
clear_look

log "a card that throws as it is attached"
apply_prefs lang=en shortcutsFolded=broken
mark_log
open_app
check_alive
on_screen nav_hint || fail "Home did not open without the shortcuts card"
! on_screen shortcuts_title || fail "the shortcuts card that throws was not left out"
logged "the shortcuts card was left out" || fail "the card that throws was not reported in the log"
# The checks below look for methods in stack traces. This one is always there, so it shows that they can be found.
raw=$(since_mark Broady:W) && trace=$(retraced <<<"$raw") || fail "could not read the stack trace of the card that throws"
printf '%s\n' "As logged:" "$raw" "As the source has it:" "$trace"
grep -qE 'HomeScreen\.[a-zA-Z]+\(HomeScreen\.java:[0-9]+\)' <<<"$trace" ||
    fail "the stack trace of the card that throws does not name its lines in the source"
apply_prefs lang=en

# Custom cards: a broken card.json and a card whose script throws must both leave Home up, with the
# rest of the layout standing. The cards come from examples/cards, as a user would put them in.
# Every one of these runs with Advanced on; without it no card loads, which is checked after them.
log "custom cards: a broken card.json"
CARDS="$LOOK/cards"
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:hello", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}'
adb shell mkdir -p "$CARDS/hello" >/dev/null 2>&1 || true
printf '{\n  "format": 1,\n  "id": "hello\n}\n' > "$TMP/card.json"
retry adb push "$TMP/card.json" "$CARDS/hello/card.json" >/dev/null || fail "could not put a broken card.json"
apply_prefs lang=en advanced=true
mark_log
open_app
check_alive
on_screen shortcuts_title || fail "Home did not open with a broken card.json"
logged "card.json is broken at line" || fail "the broken card.json was not reported in the log"

log "custom cards: one over the limit is not copied, and the copy of a removed one goes"
SNAPSHOTS="/data/data/$PKG/files/card-snapshots"
kept() { # kept <card id>: whether Broady has files of its own for the card
    local there
    there=$(retry adb shell "[ ! -e $SNAPSHOTS/$1 ] || echo yes") || fail "could not look for Broady's copy of the $1 card"
    grep -q '^yes' <<<"$there"
}
# With Broady stopped, or it would load the card before the big file is in it.
retry adb shell am force-stop "$PKG"
retry adb push "$ROOT/examples/cards/hello/." "$CARDS/hello/" >/dev/null || fail "could not put the hello card"
retry adb shell truncate -s 200M "$CARDS/hello/video.mp4" || fail "could not put a big file in the hello card"
retry adb shell rm -rf "$SNAPSHOTS" || fail "could not clear Broady's copies of the cards"
mark_log
open_app
check_alive
on_screen shortcuts_title || fail "Home did not open with a card over the limit"
logged "card hello: cards/hello is over 5 MB" || fail "the card over the limit was not reported in the log"
! kept hello || fail "the card over the limit was copied"
retry adb shell rm "$CARDS/hello/video.mp4" || fail "could not take the big file out of the hello card"
sleep 6
kept hello || fail "the hello card did not load once it was under the limit"
retry adb shell rm -rf "$CARDS/hello" || fail "could not remove the hello card"
sleep 6
! kept hello || fail "Broady's copy of the hello card is still there after the card was removed"

log "custom cards: a script that throws"
adb shell mkdir -p "$CARDS/crashy" >/dev/null 2>&1 || true
retry adb push "$ROOT/examples/cards/crashy/." "$CARDS/crashy/" >/dev/null || fail "could not put the crashy card"
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:crashy", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}'
apply_prefs lang=en advanced=true
mark_log
open_app
# Once the card is allowed, its script runs, is denied the volume it never listed, and throws.
allow_card "Crashy (test card)"
sleep 6
check_alive
on_screen shortcuts_title || fail "Home did not stay up with the crashing card"
logged "card crashy script error" || fail "the crashing card's script did not run"

# A card whose script loops forever must be taken off, with Home up and usable. The watchdog
# asks every 10 seconds, and the stuck page does not answer.
check_loop() { # check_loop <card id> <title> <folder with the card's files>
    local strict
    adb shell mkdir -p "$CARDS/$1" >/dev/null 2>&1 || true
    retry adb push "$3/." "$CARDS/$1/" >/dev/null || fail "could not put the $1 card"
    put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:'"$1"'", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}'
    apply_prefs lang=en advanced=true
    mark_log
    open_app
    allow_card "$2"
    sleep 30
    check_alive
    logged "card $1 stopped responding" || fail "the $1 card, which loops forever, was not stopped"
    strict=$(since_mark StrictMode:D | retraced) || fail "could not read StrictMode's lines from the log"
    ! grep -F "CardStore.markHung(" <<<"$strict" || fail "the $1 card, which loops forever, was marked on the main thread"
    [ "$(retry adb shell "[ ! -e $SNAPSHOTS/$1/hung ] || echo yes" | tr -d '\r')" = yes ] ||
        fail "the $1 card, which loops forever, was not marked"
    on_screen shortcuts_title || fail "Home did not stay up with the $1 card, which loops forever"
    tap_key nav_apps --exact
    sleep 4
    on_screen tab_nav || fail "Home did not stay usable with the $1 card, which loops forever"
    tap_key nav_home --exact
    sleep 2
    adb shell rm -rf "$CARDS/$1" >/dev/null 2>&1 || true
}

log "custom cards: a script that loops forever once the page has loaded"
adb shell rm -rf "$CARDS/crashy" >/dev/null 2>&1 || true
check_loop loop "Loop (test card)" "$ROOT/examples/cards/loop"

log "custom cards: a script that loops from the start, while the page loads"
mkdir -p "$TMP/loopstart"
printf '{"format": 1, "id": "loopstart", "title": "Loop from the start (test card)", "permissions": []}\n' > "$TMP/loopstart/card.json"
printf '<!DOCTYPE html>\n<html><body><p>Loop from the start</p>\n<script>while (true) { }</script>\n</body></html>\n' > "$TMP/loopstart/index.html"
check_loop loopstart "Loop from the start (test card)" "$TMP/loopstart"

# Three things a page does by mistake, in one card: its own dialogs, levels that are no numbers, and no background.
# Its only style is a CSS reset that has everything inherit its colour, and its text must still be light at night.
# It says what it got as an error in the log. Beside it, three cards with a background and no text colour, whose text must
# stay dark at night: a white one, from a file of its own, a see-through image, which must have white under it, and a
# white one that a script sets a second after the page has loaded. The first one's script then adds a rule to the page's
# first style sheet, which must be that file: its heading must turn blue.
# The last card has a dark look and a background image that is not there, and keeps its page loading for 30 seconds with
# small pictures of its own, one after the other: no white may show under it in that time.
log "custom cards: a page's dialogs, wrong levels and missing colours"
mkdir -p "$TMP/slip"
printf '{"format": 1, "id": "slip", "title": "Slip (test card)", "permissions": ["volume", "brightness"]}\n' > "$TMP/slip/card.json"
cat > "$TMP/slip/index.html" <<'EOF'
<!DOCTYPE html>
<html><head><style>* { color: inherit; }</style></head><body><h1>Slip</h1>
<script>
alert("x");
var said = [confirm("x"), prompt("x")];
var before = broady.getVolume();
var wrong = [undefined, null, "loud", NaN, {}];
for (var i = 0; i < wrong.length; i++) said.push(broady.setVolume(wrong[i]), broady.setBrightness(wrong[i]));
setTimeout(function () {
  said.push(broady.getVolume() === before, broady.setBrightness(0.5), broady.setVolume(1));
  console.error("slip got " + said.join());
}, 2000);
</script></body></html>
EOF
adb shell mkdir -p "$CARDS/slip" >/dev/null 2>&1 || true
retry adb push "$TMP/slip/." "$CARDS/slip/" >/dev/null || fail "could not put the slip card"
put_look cards/paper/card.json '{"format": 1, "id": "paper", "title": "Paper (test card)"}'
put_look cards/paper/index.html '<!DOCTYPE html><html><head><link rel="stylesheet" href="style.css"></head><body><h1>Paper</h1>
<script>
window.onload = function () {
  setTimeout(function () { document.styleSheets[0].insertRule("h1 { background: #06c; }", 0); }, 1000);
};
</script></body></html>'
put_look cards/paper/style.css 'body { background: #fff; }'
put_look cards/glass/card.json '{"format": 1, "id": "glass", "title": "Glass (test card)"}'
put_look cards/glass/index.html '<!DOCTYPE html><html><body style="background: linear-gradient(rgba(0,0,0,.05), rgba(0,0,0,.05))"><h1>Glass</h1></body></html>'
put_look cards/late/card.json '{"format": 1, "id": "late", "title": "Late (test card)"}'
put_look cards/late/index.html '<!DOCTYPE html><html><body><h1>Late</h1>
<script>
window.onload = function () { setTimeout(function () { document.body.style.background = "#fff"; }, 1000); };
</script></body></html>'
put_look cards/photo/card.json '{"format": 1, "id": "photo", "title": "Photo (test card)"}'
put_look cards/photo/dot.svg '<svg xmlns="http://www.w3.org/2000/svg" width="1" height="1"/>'
put_look cards/photo/index.html '<!DOCTYPE html><html><body style="background: url(night.png); color: #fff"><h1>Photo</h1>
<script>
var from = Date.now(), n = 0;
function hold() {
  if (Date.now() - from > 30000) return;
  var dot = new Image();
  dot.onload = dot.onerror = hold;
  dot.src = "dot.svg?" + n++;
}
hold();
window.onload = function () { console.error("photo has loaded"); };
</script></body></html>'
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:slip", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "custom:paper", "x": 370, "y": 106, "w": 330, "h": 220}, {"id": "custom:glass", "x": 720, "y": 106, "w": 330, "h": 220}, {"id": "custom:photo", "x": 370, "y": 370, "w": 330, "h": 220}, {"id": "custom:late", "x": 720, "y": 370, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}'
apply_prefs lang=en theme=dark advanced=true
mark_log
open_app
allow_card "Paper (test card)"
sleep 2
allow_card "Glass (test card)"
sleep 2
allow_card "Late (test card)"
sleep 2
allow_card "Slip (test card)"
sleep 2
allow_card "Photo (test card)"
sleep 8
screencap "$SHOTS/custom-card-photo.png"
! logged "photo has loaded" || fail "the photo card finished loading too early to be checked"
sleep 15
screencap "$SHOTS/custom-card-slip.png"
check_alive
! logged "card slip stopped responding" || fail "a card that calls alert() was taken for one that hangs"
logged "slip got false,,false,false,false,false,false,false,false,false,false,false,true,true,true" ||
    fail "a page's dialog or a level that is no number did not come back as nothing done"
python3 - "$HERE" "$SHOTS/custom-card-slip.png" "$SHOTS/custom-card-photo.png" <<'PY' || fail "a card does not look at night as its own styles and the theme say"
import collections, sys
sys.path.insert(0, sys.argv[1])
from palettes import blocks
from samepng import pixels
want = bytes.fromhex(blocks()["stone night"]["card"][1:])
settled, loading = pixels(sys.argv[2]), pixels(sys.argv[3])
def card(name, left, right, want, shot=settled, top=115):
    _, _, bpp, rows = shot
    seen = collections.Counter(bytes(rows[y][x * bpp:x * bpp + 3]) for y in range(top, top + 170) for x in range(left, right))
    most = seen.most_common(1)[0][0]
    if max(abs(a - b) for a, b in zip(most, want)) > 3:
        sys.exit("the %s card is %s, it must be %s" % (name, most.hex(), want.hex()))
    return seen
if not any(min(p) > 200 for p in card("slip", 75, 355, want)):
    sys.exit("the text on the slip card, which has a CSS reset, is not light")
paper = card("paper", 415, 675, b"\xff\xff\xff")
if not any(max(p) < 60 for p in paper):
    sys.exit("the text on the paper card is not dark")
if not any(max(abs(a - b) for a, b in zip(p, b"\x00\x66\xcc")) <= 3 for p in paper):
    sys.exit("the rule the paper card's script added to its own style sheet does not show")
if not any(max(p) < 60 for p in card("glass", 741, 1001, b"\xf2\xf2\xf2")):
    sys.exit("the text on the glass card is not dark")
if not any(max(p) < 60 for p in card("late", 741, 1001, b"\xff\xff\xff", top=375)):
    sys.exit("the text on the late card is not dark")
if not any(min(p) > 200 for p in card("photo", 415, 675, want, loading, 375)):
    sys.exit("the text on the photo card is not light")
PY
adb shell rm -rf "$CARDS/slip" "$CARDS/paper" "$CARDS/glass" "$CARDS/late" "$CARDS/photo" >/dev/null 2>&1 || true

# Three cards at once, with the first-run card still to come: it must be alone on screen, and once it is closed each
# card must have a note that names it, with nothing asked.
log "custom cards: three new cards name themselves and ask nothing"
for n in One Two Three; do
    put_look "cards/${n,,}/card.json" '{"format": 1, "id": "'"${n,,}"'", "title": "'"$n"' (test card)"}'
    put_look "cards/${n,,}/index.html" '<!DOCTYPE html><html><body><p>Test card</p></body></html>'
done
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:one", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "custom:two", "x": 370, "y": 106, "w": 330, "h": 220}, {"id": "custom:three", "x": 720, "y": 106, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}'
apply_prefs lang=en advanced=true
retry adb shell rm -f "/data/data/$PKG/shared_prefs/firstrun.xml" || fail "could not forget the first run"
open_app
screencap "$SHOTS/custom-cards-first-run.png"
on_screen firstrun_title || fail "the first-run card did not come up"
! on_screen card_approve_title || fail "a card asked over the first-run card"
tap_key action_done --exact
sleep 2
screencap "$SHOTS/custom-cards-new.png"
! on_screen card_approve_title || fail "a new card asked by itself"
for n in One Two Three; do noted "$n (test card)" || fail "the new card $n has no note with its title"; done
adb shell rm -rf "$CARDS/one" "$CARDS/two" "$CARDS/three" >/dev/null 2>&1 || true

log "custom cards: Not now asks again only on a tap, and Not now on the system command warning still approves the rest"
mkdir -p "$TMP/sys"
printf '{"format": 1, "id": "sys", "title": "System test", "permissions": ["speed", "system-commands"], "internet": ["example.com"]}\n' > "$TMP/sys/card.json"
printf '<!DOCTYPE html>\n<html><body><p>System test</p></body></html>\n' > "$TMP/sys/index.html"
adb shell mkdir -p "$CARDS/sys" >/dev/null 2>&1 || true
retry adb push "$TMP/sys/." "$CARDS/sys/" >/dev/null || fail "could not put the system test card"
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:sys", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}'
apply_prefs lang=en advanced=true
mark_log
open_app
ask_card "System test"
screencap "$SHOTS/custom-card-prompt.png"
tap_key card_deny_button --exact
sleep 2
noted "System test" || fail "Not now did not leave a note on the card"
retry adb shell am force-stop "$PKG"
open_app
! on_screen card_approve_title || fail "a card asked again after Not now and a restart"
allow_card "System test"
sleep 2
on_screen card_sys_warn_title || fail "system commands were not asked about separately"
tap_key card_deny_button --exact
sleep 4
check_alive
logged "card sys approved without system commands" ||
    fail "Not now on the system command warning did not approve the card without them"

# It closes them without an answer, so the card must say it was not allowed, also when only the system command warning
# was left.
log "custom cards: the Home key closes a prompt, which allows nothing"
apply_prefs lang=en advanced=true
mark_log
open_app
ask_card "System test"
on_screen card_approve_title || fail "the card did not ask"
home_key
screencap "$SHOTS/home-key-approval.png"
noted "System test" || fail "the Home key did not close the card's prompt, or left no note on the card"
allow_card "System test"
sleep 2
on_screen card_sys_warn_title || fail "system commands were not asked about separately"
home_key
noted "System test" || fail "the Home key did not close the system command warning, or left no note on the card"
! logged "card sys approved" || fail "the Home key on a prompt approved the card"

# The web view lives only while the card is on screen: Home shown and Broady in front. Choosing
# a theme in Settings rebuilds Settings and drops Home behind it, and that must not start the card
# either.
log "custom cards: the web view lives only while the card is on screen"
adb shell rm -rf "$CARDS/sys" >/dev/null 2>&1 || true
adb shell mkdir -p "$CARDS/hello" >/dev/null 2>&1 || true
retry adb push "$ROOT/examples/cards/hello/." "$CARDS/hello/" >/dev/null || fail "could not put the hello card"
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:hello", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}'
apply_prefs lang=en theme=dark advanced=true
mark_log
open_app
allow_card "Hello speed"
sleep 4
logged "card hello web view made" || fail "the card made no web view on Home"
mark_log
open_settings
logged "card hello web view let go" || fail "the card kept its web view behind Settings"
# Only what the rebuild does may count: the log is read again from once the card is off screen, not
# while Home still showed it, when making a web view is allowed.
mark_log
tap_key theme_light --exact
check_pref theme light
sleep 4
! logged "card hello web view made" || fail "a rebuild behind Settings started the card's web view"
tap_key nav_home --exact
sleep 4
logged "card hello web view made" || fail "the card did not start again when Home came back"
mark_log
retry adb shell am start -a android.settings.SETTINGS >/dev/null || fail "could not open the Android settings"
sleep 4
logged "card hello web view let go" || fail "the card kept its web view with another app in front"
mark_log
open_app
check_alive
logged "card hello web view made" || fail "the card did not start again when Broady came back"

# Every Home build must leave the card's files to a background thread: after the unit's language changes while
# Broady is hidden, after a card's file is saved while Home is up, and when Home, dropped behind Settings, is
# opened again. StrictMode names the stack of each read, so any with the card check in it, on the main thread,
# fails this. Each change must bring up one Home, with the card.
log "custom cards: every Home build checks them off the main thread"
card_shot() { # card_shot <name>
    local file="$SHOTS/$1.png"
    check_alive
    screencap "$file"
    python3 "$HERE/pngcheck.py" "$file" "$WANT_W" "$WANT_H" || fail "screenshot $1 has a problem"
    log "screenshot $1 ($(stat -c%s "$file") bytes)"
}
one_home() { # one_home <after what>
    local lines built strict
    lines=$(since_mark Broady:I) || fail "could not read the log"
    built=$(grep -cF "Home built" <<<"$lines" || true)
    [ "$built" = 1 ] || fail "$built Homes were built after $1, it must be 1"
    strict=$(since_mark StrictMode:D | retraced) || fail "could not read StrictMode's lines from the log"
    if grep -qE 'CustomCards\.load\(|CardStore\.load\(' <<<"$strict"; then
        printf '%s\n' "$strict" >&2
        fail "a custom card was checked on the main thread after $1"
    fi
}
unit_language() { # unit_language <tag> <as Android logs it>
    retry adb shell am broadcast -f 0x20 -n "$SIM_PKG/.Language" --es tag "$1" >/dev/null || fail "could not send the language"
    local config
    for _ in $(seq 1 15); do
        config=$(adb shell dumpsys activity | grep -F "mGlobalConfiguration" || true)
        if grep -qF "$2" <<<"$config"; then return 0; fi
        sleep 1
    done
    fail "the unit's language did not change to $1"
}
install_sim
retry adb shell settings put global hidden_api_policy 1 >/dev/null
retry adb shell pm grant "$SIM_PKG" android.permission.CHANGE_CONFIGURATION || fail "could not let the simapp change the language"
retry adb shell appops set "$SIM_PKG" WRITE_SETTINGS allow

# Broady follows the unit's language here.
apply_prefs theme=light advanced=true
mark_log
open_app
logged "StrictMode enabled" || fail "StrictMode was not enabled for the custom card builds"
allow_card "Hello speed"
sleep 4
card_shot custom-card-before
retry adb shell am start -a android.settings.SETTINGS >/dev/null || fail "could not open the Android settings"
sleep 4
mark_log
unit_language id-ID in_ID
STRINGS=$ID
open_app
on_screen shortcuts_title || fail "Home did not follow the unit's language, changed while it was hidden"
one_home "a language change while hidden"
logged "card hello web view made" || fail "the card did not come back after a language change while hidden"
card_shot custom-card-language-hidden

mark_log
printf '#card { border: 12px solid red; }\n' > "$TMP/edit.css"
cat "$ROOT/examples/cards/hello/style.css" "$TMP/edit.css" > "$TMP/style.css"
retry adb push "$TMP/style.css" "$CARDS/hello/style.css" >/dev/null || fail "could not save the card's style"
sleep 6
noted "Hello speed" || fail "the saved card did not come up, to be approved again"
one_home "a card's file was saved"
allow_card "Hello speed"
sleep 4
card_shot custom-card-file-saved

# A second activity takes over in the same process, and the first one goes only after that.
was=$(pid_now)
retry adb shell am start --activity-clear-task -n "$ACT" >/dev/null || fail "could not start Broady with its task cleared"
sleep 12
[ "$(pid_now)" = "$was" ] || fail "Broady is in another process after a start with its task cleared"
mark_log
cat "$TMP/style.css" - > "$TMP/style2.css" <<<'#card { border: 12px solid blue; }'
retry adb push "$TMP/style2.css" "$CARDS/hello/style.css" >/dev/null || fail "could not save the card's style"
sleep 6
one_home "a card's file was saved, with a second activity"
allow_card "Hello speed"
sleep 4
# Apps that change are read only while Broady is shown, which the first activity must not have ended.
mark_log
retry adb install -r "$SIM_APK" >/dev/null || fail "could not update the simapp"
sleep 6
logged "app list: read " || fail "an updated app was not read, with a second activity"

open_settings
tap_key theme_dark --exact
check_pref theme dark
sleep 4
mark_log
tap_key nav_home --exact
sleep 6
on_screen shortcuts_title || fail "Home did not open again after it was dropped"
one_home "Home was dropped and opened again"
logged "card hello web view made" || fail "the card did not come back after Home was dropped"
card_shot custom-card-home-dropped

log "a language change closes an open list"
tap_key nav_apps --exact
sleep 4
tap_key apps_manage --exact
sleep 2
on_screen sort_most_used || fail "the Manage list did not open"
STRINGS=$EN
unit_language en-US en_US
sleep 4
screencap "$SHOTS/list-language.png"
on_screen tab_nav || fail "an open list stayed up in the old language"
retry adb shell settings delete global hidden_api_policy >/dev/null
retry adb uninstall "$SIM_PKG" >/dev/null || fail "could not uninstall the simapp"
apply_prefs lang=en theme=dark advanced=true
open_app
allow_card "Hello speed"
sleep 4

# The hello card is approved and on Home now. Off, Advanced must take it off and keep it from loading
# at the next start too, with its files and approval kept.
log "Advanced off: no custom card loads"
open_settings
mark_log
set_advanced off
tap_key nav_home --exact
sleep 4
on_screen shortcuts_title || fail "Home did not open with Advanced off"
logged "custom card hello not loaded: Advanced is off" || fail "Home did not leave the card out with Advanced off"
retry adb shell am force-stop "$PKG"
mark_log
open_app
check_alive
on_screen shortcuts_title || fail "Home did not open at a start with Advanced off"
logged "custom card hello not loaded: Advanced is off" || fail "the start with Advanced off did not leave the card out"
! logged "card hello web view made" || fail "the card's web view was made with Advanced off"

# An update from a Broady without the switch: the same saved files, without its value.
log "an update with a custom card in use: Advanced starts on, and the card is still approved"
retry adb shell am force-stop "$PKG"
retry adb shell "grep -v 'name=\"advanced\"' $PREFS > /sdcard/broady-pass.xml && cat /sdcard/broady-pass.xml > $PREFS" ||
    fail "could not take the Advanced value out of the preferences"
stored=$(retry adb shell cat "$PREFS") || fail "could not read the preferences"
! grep -qF 'name="advanced"' <<<"$stored" || fail "the Advanced value is still in the preferences"
mark_log
open_app
check_alive
logged "Advanced starts on" || fail "Advanced did not start on for a unit that uses a custom card"
logged "card hello web view made" || fail "the card in use did not come up after the update"
! noted "Hello speed" || fail "the card in use asked for approval again after the update"

# A crash Java never sees, such as a page that takes Broady's own process down on Android 7: the process is
# killed outright, so no exception is marked, and all that is left is the mark of the card that was loading.
# The hello card is approved and on Home now, and its mark must go once it has loaded and stayed up.
# Android starts Broady again by itself as soon as it is killed, so what the killed process logged and what the
# new one logs are told apart by the process, not by a mark in the log.
log "custom cards: a kill once a card has stayed up is no crash, and three while it loads turn recovery mode on"
marked() {
    local there
    there=$(retry adb shell "[ ! -e $CARD_MARK ] || echo yes") || fail "could not look for the mark of a loading card"
    grep -q '^yes' <<<"$there"
}
RUN=$(pid_now)
[ -n "$RUN" ] || fail "Broady is not running before the kills"
kill_and_open() {
    local old=$RUN
    retry adb shell kill -9 "$old" >/dev/null || fail "could not kill Broady"
    for _ in $(seq 1 60); do RUN=$(pid_now); [ "$RUN" = "$old" ] || break; sleep 0.5; done
    # Home too, not only the process: Android may start that for the notification listener alone.
    retry adb shell am start -n "$ACT" >/dev/null || fail "could not open $ACT"
    for _ in $(seq 1 60); do
        RUN=$(pid_now)
        if [ -n "$RUN" ] && [ "$RUN" != "$old" ]; then return 0; fi
        sleep 0.5
    done
    fail "Broady did not start again after a kill"
}
for _ in $(seq 1 30); do marked || break; sleep 1; done
! marked || fail "the mark of a loading card is still there after the card stayed up"
kill_and_open
wait_logged_by "$RUN" "card hello web view made" || fail "the card did not start again after a kill"
! logged_by "$RUN" "marked as a crash" || fail "a kill once the card had stayed up was marked as a crash"
for n in 1 2 3; do
    marked || fail "no mark while the card is loading, before kill $n"
    kill_and_open
    wait_logged_by "$RUN" "while a custom card was loading; marked as a crash" || fail "kill $n while the card was loading was not marked as a crash"
    if [ "$n" -lt 3 ]; then wait_logged_by "$RUN" "card hello web view made" || fail "the card did not start again after kill $n"; fi
done
wait_logged_by "$RUN" "recovery mode on: all custom files are off" || fail "three kills while a card was loading did not turn recovery mode on"
wait_logged_by "$RUN" "Home drawn" || fail "Home was not drawn in recovery mode"
sleep 8
check_alive
pid=$(pid_now)
[ "$pid" = "$RUN" ] || fail "Broady did not stay up in recovery mode"
on_screen shortcuts_title || fail "Home did not open in recovery mode after three kills"
! logged_by "$RUN" "card hello web view made" || fail "the card was loaded in recovery mode"

log "recovery mode: the built-in look, whatever files are in Broady's folder"
adb shell rm -rf "$CARDS" >/dev/null 2>&1 || true
put_look layout.json '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "speed", "x": 20, "y": 218, "w": 264, "h": 140}]}'
RECOVERY=true apply_prefs lang=en
mark_log
open_app
check_alive
on_screen shortcuts_title || fail "recovery mode still used the layout file in Broady's folder"
logged "recovery mode is on: layout.json is not read" || fail "recovery mode did not report the layout file it left off"
open_settings
check_settings off "$(label settings_custom_cards_title)"
tap_text "$(label settings_custom_cards_title), $(label toggle_on)" --exact
sleep 4
check_settings off
tap_key nav_home --exact
sleep 4
check_alive
on_screen nav_hint || fail "Home did not open once recovery mode was turned off in Settings"
! on_screen shortcuts_title || fail "Home did not follow the layout file once recovery mode was turned off in Settings"

clear_look
apply_prefs lang=en
