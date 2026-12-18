#!/bin/bash
# Screenshots on an Android 10 emulator (API 29, 1280x720 landscape, 160 dpi).
#
# Flow: install the APK, grant permissions, open the app, then save Home, All Apps and
# Settings in the Light and Dark themes.
#
# Fails when the app crashes, is not in front, the screen is not the one expected, the
# screenshot size is wrong, or the screenshot is blank. Pixel comparison against golden
# images does not exist yet; that is a later change.
# The emulator location is switched off, so weather, city and the live map do not change
# the pictures. The clock and date still follow the time the screenshot is taken.
set -euo pipefail

PKG=io.github.eatheun.broady
ACT="$PKG/.HomeActivity"
WANT_W=1280
WANT_H=720
DPI=160

HERE=$(dirname "$(readlink -f "$0")")
ROOT=$(dirname "$HERE")
SHOTS="$ROOT/shots"
APK="$ROOT/build/broady.apk"
mkdir -p "$SHOTS"

fail() { echo "FAILED: $*" >&2; exit 1; }
log() { echo "== $*"; }

# ---------- emulator ready ----------
log "waiting for the emulator"
adb wait-for-device
for _ in $(seq 1 150); do
    if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then break; fi
    sleep 2
done
if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" != "1" ]; then
    fail "the emulator did not finish booting"
fi

# The google_apis image may be rooted; it is only used to read the theme preference as a check.
adb root >/dev/null 2>&1 || true
adb wait-for-device

adb shell settings put global window_animation_scale 0 >/dev/null
adb shell settings put global transition_animation_scale 0 >/dev/null
adb shell settings put global animator_duration_scale 0 >/dev/null

# ---------- 1280x720 landscape at 160 dpi ----------
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 0
adb shell wm size "${WANT_W}x${WANT_H}"
adb shell wm density "$DPI"
applied() { adb shell wm "$1" | tr -d '\r' | sed -n '$s/.*: //p'; }
size=$(applied size)
density=$(applied density)
[ "$size @ $density" = "${WANT_W}x${WANT_H} @ $DPI" ] ||
    fail "screen is $size @ ${density}dpi, it must be ${WANT_W}x${WANT_H} @ ${DPI}dpi"
log "screen $size @ ${density}dpi"

# ---------- install, permissions, no real location ----------
log "installing the APK"
[ -f "$APK" ] || fail "the APK is missing at $APK"
adb install -r "$APK" >/dev/null || fail "could not install the APK"

log "granting permissions"
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION
adb shell appops set "$PKG" WRITE_SETTINGS allow
adb shell cmd notification allow_listener "$PKG/$PKG.NotifListener"

log "switching location off"
adb shell settings put secure location_mode 0
[ "$(adb shell settings get secure location_mode | tr -d '\r')" = 0 ] || fail "location could not be switched off"

adb logcat -c >/dev/null 2>&1 || true

# ---------- open the app ----------
log "opening the app"
adb shell am start -n "$ACT" >/dev/null 2>&1 || fail "could not open $ACT"
sleep 12

check_alive() {
    local crash window
    crash=$(adb logcat -d -b crash)
    if grep -qF "Process: $PKG," <<<"$crash"; then
        tail -60 <<<"$crash" >&2
        fail "the app crashed"
    fi
    window=$(adb shell dumpsys window)
    if ! grep -qE "mCurrentFocus=.* $PKG/$PKG\.HomeActivity\}" <<<"$window"; then
        grep 'mCurrentFocus' <<<"$window" >&2 || true
        fail "the app is not in front"
    fi
}

# Buttons are found by their text, so the script needs neither the stage scale nor the system bar layout.
tap_text() {
    python3 "$HERE/tapbytext.py" "$@" || fail "could not tap: $*"
}

# The theme preference is read as proof that the Light/Dark buttons really work.
check_theme() {
    local want=$1 xml got=""
    for _ in 1 2 3 4 5; do
        xml=$(adb shell cat "/data/data/$PKG/shared_prefs/ui.xml" || true)
        got=$(sed -n 's/.*<string name="theme">\([^<]*\)<.*/\1/p' <<<"$xml")
        if [ "$got" = "$want" ]; then return 0; fi
        sleep 1
    done
    [ -n "$got" ] || fail "the theme preference could not be read"
    fail "the theme is still $got, it must be $want"
}

# The screen text is still Indonesian; these are the on-screen labels the script looks for.
shot() { # shot <name> <text that only appears on that screen>
    local file="$SHOTS/$1.png"
    check_alive
    python3 "$HERE/expecttext.py" "$2" || fail "wrong screen for screenshot $1"
    adb exec-out screencap -p > "$file"
    python3 "$HERE/pngcheck.py" "$file" "$WANT_W" "$WANT_H" || fail "screenshot $1 has a problem"
    log "screenshot $1 ($(stat -c%s "$file") bytes)"
}

check_alive

# ---------- Light theme ----------
# The app opens on the Home screen, so the first screenshot is taken right there.
log "Light theme"
shot home-light "Pintasan"

tap_text "Aplikasi"; sleep 4; shot apps-light "Semua Aplikasi"

tap_text "Pengaturan"; sleep 4
tap_text "Terang" --exact; sleep 4; check_theme light; shot settings-light "Posisi menu"

# ---------- Dark theme ----------
# Still on the Settings screen, so only the theme has to change before moving screens.
log "Dark theme"
tap_text "Gelap" --exact; sleep 4; check_theme dark; shot settings-dark "Posisi menu"

tap_text "Home"; sleep 4; shot home-dark "Pintasan"

tap_text "Aplikasi"; sleep 4; shot apps-dark "Semua Aplikasi"

log "done: $(ls "$SHOTS"/*.png | wc -l) screenshots"
