#!/bin/bash
# Broady as the home screen at boot, on an Android 10 (API 29) emulator. Shell and adb only.
#
# Android asks for the home screen before it unlocks the user, and offers only apps that can run before the unlock
# (android:directBootAware). A home app that cannot is left out, even when it is the default, and with two others to
# choose from Android asks which to use.
#
# Use: bash ci/boot.sh
#   Builds the APK first when build/broady.apk is missing, and the same sources without directBootAware, the control.
#   Installs two bare home apps that can run before the unlock, as a head unit's own launchers can, and the control;
#   disables the emulator's own home apps, which may not be able to; makes Broady the home screen, with the dark theme
#   saved and a layout.json in its folder; then boots six times:
#     control, PIN     the user stays locked until the PIN is typed. Android must not offer Broady and must ask
#                      instead, which is the fault; once unlocked, Broady must be the default again
#     control, no PIN  as on a head unit with no screen lock: Android must ask, without Broady in the list
#     Broady, PIN      Broady must be the home screen while the user is locked, with nothing asked, and wait. It is
#                      killed three times then, as often as crashes turn recovery mode on. After the PIN, Home must
#                      come up in the saved theme and layout, with no setting changed and no crash counted
#     Broady, no PIN   Broady must be the home screen from before the unlock, with nothing asked, and draw Home after it
#                      In these two boots, with only home apps that can run before the unlock, Broady must still be the
#                      default home app after the unlock and after one more HOME press
#     extra home, twice, with the PIN  a third home app is installed, one that cannot run before the unlock, so Android
#                      offers more home apps after it than before, and may drop the default for that: a known limit,
#                      which the Install section of README.md tells. Broady must be the home screen before the unlock, with nothing asked. After
#                      it the script prints whether Broady is still the default and whether its first-run card came up,
#                      presses HOME, chooses Broady and Always if Android asks, and closes the card. The next HOME press
#                      must open Home with nothing asked. Android's questions are counted, and more than one in a boot
#                      fails; two are let through only when Android's own chooser crashed on the first answer, by its
#                      crash log. Home, its settings and the crash record must be as saved here too
#   Last, a custom card is put in the layout and allowed, and its page must be able to call every method of the bridge.
#   This is the job that runs the APK people install through a first start, a boot and a custom card.
#   The home apps offered are printed before and after the unlock, but for the boots with no PIN, where the time before
#   it is too short to ask.
#   Screenshots and raw output are kept in $PERF_OUT (perf-out/ by default), and Android's log too when the run fails or
#   Android itself goes down; ci/applog.sh names the files. The script exits non-zero when a check fails, and also when
#   the emulator does not keep the user locked, as then nothing was tested.
#   An adb call that gets no answer in $ADB_SECONDS s ends the run at once. The last line then names the call and the
#   step, and hung-host.txt and hung-device.txt say what the emulator, adb and Android were doing.
#
# The emulator must already be running, on an image that allows `adb root` (google_apis). The script leaves it with a
# PIN and without its own home apps, and reboots it, so it has a CI job of its own.
set -euo pipefail

PKG=io.github.eatheun.broady
ACT="$PKG/.HomeActivity"
RESOLVER=com.android.internal.app.ResolverActivity
HOME_INTENT=(-a android.intent.action.MAIN -c android.intent.category.HOME)
PIN=1357
LAYOUT="Boot check"
KILLS=3
# The slowest whole step of a good run, of several calls, takes about 60 s.
ADB_SECONDS=90

HERE=$(dirname "$(readlink -f "$0")")
ROOT=$(dirname "$HERE")
OUT=${PERF_OUT:-$ROOT/perf-out}
APK=$ROOT/build/broady.apk
DATA=/data/data/$PKG/shared_prefs
mkdir -p "$OUT"
TMP=$(mktemp -d)

STEP=
log() { STEP=$*; echo "== $*"; }
fail() { echo "FAILED: $*" >&2; exit 1; }

# adb has no time limit of its own, and neither has all it can wait for, such as `am start -W` in Android 10. A call with
# no answer held the job until its limit, with no log kept, as in https://github.com/Eatheun/broady/actions/runs/51957037881.
# The cause of that hang is not found; the limit here makes the next one name its call. It ends the run, and the call is
# not made again: that would hide what held it. helper puts the same limit on each adb call of a Python helper.
exec 3>&2
adb() {
    local status=0
    [ ! -e "$TMP/hung" ] || return 124
    timeout --foreground "$ADB_SECONDS" adb "$@" || status=$?
    if [ "$status" = 124 ]; then
        echo "adb $*" > "$TMP/hung"
        # The script itself, as this can be a subshell of it.
        kill -TERM $$
    fi
    return "$status"
}
helper() { # helper <script.py> <argument...>
    local status=0
    [ ! -e "$TMP/hung" ] || return 124
    ADB_SECONDS=$ADB_SECONDS ADB_HUNG=$TMP/hung python3 "$HERE/$1" "${@:2}" || status=$?
    [ ! -e "$TMP/hung" ] || kill -TERM $$
    return "$status"
}
hung() {
    # Caught, not ignored: what is started while TERM is ignored ignores it too, and the runner's timeout could not end it.
    trap : TERM
    # A check that only asks sends its output nowhere.
    exec >&3 2>&3
    echo "no answer in $ADB_SECONDS s: $(cat "$TMP/hung")"
    {
        ps -eo pid,ppid,stat,pcpu,etime,wchan:30,args | grep -E '[q]emu-system|[a]db' || true
        timeout 20 adb devices -l || true
        timeout 20 adb emu avd status || true
        cat "/tmp/adb.$(id -u).log" || true
    } > "$OUT/hung-host.txt" 2>&1
    {
        timeout --foreground 20 adb shell 'date; uptime; ps -A -o PID,PPID,STAT,WCHAN,NAME,ARGS' || true
        # Where each thread of Android's system server waits.
        timeout --foreground 60 adb shell 'debuggerd -j $(pidof system_server)' || true
        timeout --foreground 30 adb shell dumpsys activity activities || true
    } > "$OUT/hung-device.txt" 2>&1
    fail "no answer in $ADB_SECONDS s to '$(cat "$TMP/hung")', in the step '$STEP'"
}
trap hung TERM
# No mark is ever put in the log here, so since_mark reads all of this boot's log.
. "$HERE/applog.sh"
. "$HERE/firstlanguage.sh"
trap 'keep_on_exit $?; rm -rf "$TMP"' EXIT
label() { python3 "$HERE/strkey.py" "$ROOT/res/values/strings.xml" "$1"; }
shot() { screencap "$OUT/$1.png"; }
on_screen() { helper expecttext.py "$1" 2>/dev/null; }

# Try a command once a second, up to this many times.
wait_for() { # wait_for <times> <command ...>
    local n=$1
    shift
    for _ in $(seq 1 "$n"); do
        if "$@" >/dev/null 2>&1; then return 0; fi
        sleep 1
    done
    return 1
}

# ---------- the emulator, and booting it again ----------
# prop and boot_id are one try each, for the waits while the emulator boots; elsewhere they go through retry.
prop() { adb shell getprop "$1" | tr -d '\r'; }
booted() { [ "$(prop sys.boot_completed)" = 1 ]; }
boot_id() { adb shell cat /proc/sys/kernel/random/boot_id | tr -d '\r'; }
be_root() {
    adb root >/dev/null 2>&1 || true
    adb wait-for-device
    [ "$(adb shell id -u | tr -d '\r')" = 0 ]
}
booted_again() { # booted_again <boot id before>
    local now
    now=$(boot_id) && [ -n "$now" ] && [ "$now" != "$1" ] && booted
}
# Android writes a changed default home app to the disk 10 s later, and `adb reboot` does not wait for that.
restart() {
    local before
    sleep 12
    before=$(retry boot_id) || fail "could not read the boot id"
    keep_if_restarted
    once "reboot the emulator" adb reboot
    wait_for 300 booted_again "$before" || fail "the emulator did not boot again"
    wait_for 10 be_root || fail "adb is not root after the boot"
    set_screen
}
# 1280x720 at 160 dpi, set again after each boot, as the size does not outlive one on this image. Turning the upright
# screen instead does not last either: after each boot the emulator itself switches auto-rotate on.
set_screen() {
    retry adb shell wm size 1280x720 || fail "could not set the screen size"
    retry adb shell wm density 160 || fail "could not set the screen density"
}

user_state() { retry adb shell am get-started-user-state 0 | tr -d '\r'; }
in_state() { [ "$(user_state)" = "$1" ]; }
# The home activity Android starts now: a home app's, or its own chooser.
home_now() { retry adb shell cmd package resolve-activity --brief "${HOME_INTENT[@]}" | tr -d '\r' | tail -1; }
home_is() { [ "$(home_now)" = "$1" ]; }
# Broady is made the home screen when Android starts it as one, whatever the command answers: when Android has other
# default apps to set first, as after a first boot, it answers after 15 s that it failed, and still does it later, as in
# https://github.com/Eatheun/broady/actions/runs/51857091015.
set_home() { adb shell cmd package set-home-activity "$ACT"; home_is "$ACT"; }
make_home() { wait_for 10 set_home || fail "could not make Broady the home screen, Android starts $(home_now)"; }
# Every home activity Android offers now, one to a line.
homes() { retry adb shell cmd package query-activities --brief "${HOME_INTENT[@]}" | tr -d '\r' | grep -oE '[^ ]+/[^ ]+' | sort; }
offered() { # offered <boot> <before|after>: print and keep the home apps Android offers now
    homes > "$OUT/$1-homes-$2.txt" || fail "$1: Android offers no home app $2 the unlock"
    echo "$1: the home apps offered $2 the unlock:"
    sed 's/^/    /' "$OUT/$1-homes-$2.txt"
}

# This boot's log, in a file, so each check reads the same lines.
read_log() { retry adb logcat -d -v threadtime | tr -d '\r' > "$OUT/$1-log.txt" || fail "could not read the log"; }
# The line number of the first line of that log with this, or empty.
line_of() { grep -nm1 -E "$2" "$OUT/$1-log.txt" | cut -d: -f1 || true; }
STARTS_HOME='ActivityTaskManager: START .*android\.intent\.category\.HOME.* cmp='
ASKS="${STARTS_HOME}android/$RESOLVER"
UNLOCKED='ActivityManager: User 0 state changed from RUNNING_UNLOCKING to RUNNING_UNLOCKED'
WAITS='Broady *: started before the unlock'

before_unlock() { # before_unlock <boot> <pattern> <what it is>: that log has it, and before the unlock if there was one
    local at unlock
    at=$(line_of "$1" "$2")
    [ -n "$at" ] || fail "$1: not in the log: $3"
    unlock=$(line_of "$1" "$UNLOCKED")
    if [ -z "$unlock" ]; then
        in_state RUNNING_LOCKED || fail "$1: the user is unlocked, but the log does not say when"
    else
        [ "$at" -lt "$unlock" ] || fail "$1: only after the unlock: $3"
    fi
}
asked() { # asked <boot>: before the unlock, Android started its chooser as the home screen
    read_log "$1"
    before_unlock "$1" "$ASKS" "Android asks which home app to use, which is the fault"
}
started_first() { # started_first <boot>: by the log read last, Android started Broady as the home screen before the unlock
    before_unlock "$1" "$STARTS_HOME$PKG/" "Android starts Broady as the home screen"
    before_unlock "$1" "$WAITS" "Broady waits for the unlock"
}
# Every start of a home app in this boot so far, or of Android's chooser in its place.
home_starts() {
    local lines
    lines=$(since_mark ActivityTaskManager:I) || return 1
    grep -E "$STARTS_HOME" <<<"$lines" || true
}
more_home_starts() { [ "$(home_starts | wc -l)" -gt "$1" ]; }
press_home() { # press_home <boot>: the HOME key, and what Android starts for it
    local starts
    starts=$(home_starts | wc -l) || fail "could not read the log"
    once "press HOME" adb shell input keyevent KEYCODE_HOME
    wait_for 10 more_home_starts "$starts" || fail "$1: Android started nothing for the HOME press"
    sleep 3
}
asks_now() {
    local starts
    starts=$(home_starts) || fail "could not read the log"
    grep -qE "$ASKS" <<<"$(tail -1 <<<"$starts")"
}
says() { grep -qE "$1" <<<"$(since_mark Broady:I)"; }
never_says() { # a log that cannot be read fails the run: it must not pass for one without the line
    local lines
    lines=$(since_mark Broady:I) || fail "could not read the log"
    ! grep -qE "$1" <<<"$lines"
}
no_crash() { ! crashed || fail "Broady crashed"; }

type_pin() {
    local try
    for try in 1 2 3; do
        retry adb shell input keyevent KEYCODE_WAKEUP || fail "could not wake the screen"
        retry adb shell wm dismiss-keyguard || fail "could not bring up the PIN screen"
        sleep 2
        once "type the PIN" adb shell input text "$PIN"
        once "press Enter after the PIN" adb shell input keyevent KEYCODE_ENTER
        if wait_for 20 in_state RUNNING_UNLOCKED; then return 0; fi
        echo "the PIN did not unlock the user (try $try)"
    done
    fail "the user is not unlocked: $(user_state)"
}

log "waiting for the emulator"
adb wait-for-device
wait_for 300 booted || fail "the emulator did not finish booting"
[ "$(retry prop ro.kernel.qemu)" = 1 ] || fail "the device is not an emulator"
wait_for 10 be_root || fail "adb is not root; the image must allow it"
crypto=$(retry prop ro.crypto.type) || fail "could not read how the storage is encrypted"
echo "storage encryption: $(retry prop ro.crypto.state) $crypto"
if [ "$crypto" != file ]; then
    # Without file encryption a PIN does not keep the user locked; Android can act as if there were.
    log "emulating file encryption, which boots the emulator again"
    before=$(retry boot_id) || fail "could not read the boot id"
    keep_if_restarted
    adb shell sm set-emulate-fbe true || true
    wait_for 300 booted_again "$before" || fail "the emulator did not boot again with emulated file encryption"
    wait_for 10 be_root || fail "adb is not root after the boot"
fi
set_screen
retry adb shell settings put global stay_on_while_plugged_in 7 || fail "could not keep the screen on"
retry adb shell settings put secure location_mode 0 || fail "could not switch location off"
# Room for the whole boot in the log.
retry adb shell setprop persist.logd.size 16M || fail "could not set the size of the log"

# ---------- the apps ----------
# In CI, the build-tools and platform the APK itself was built with; otherwise build.sh's own pick.
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}
if [ -n "${BT_VERSION:-}" ] && [ -n "${PLATFORM:-}" ]; then
    export BT="$SDK/build-tools/$BT_VERSION" JAR="$SDK/platforms/$PLATFORM/android.jar"
fi
[ -f "$APK" ] || bash "$ROOT/build.sh" >/dev/null || fail "build.sh failed"

log "building the control: Broady without directBootAware"
mkdir "$TMP/control"
# With the development key, so Broady can be installed over it.
cp -R "$ROOT/AndroidManifest.xml" "$ROOT/build.sh" "$ROOT/version" "$ROOT/languages.list" "$ROOT/shrink.pro" "$ROOT/src" "$ROOT/kit" "$ROOT/res" "$ROOT/.keys" "$TMP/control"
sed '/android:directBootAware="true"/d' "$ROOT/AndroidManifest.xml" > "$TMP/control/AndroidManifest.xml"
! cmp -s "$ROOT/AndroidManifest.xml" "$TMP/control/AndroidManifest.xml" || fail "Broady's manifest has no directBootAware"
bash "$TMP/control/build.sh" >/dev/null || fail "the control did not build"

# A home app with no code of its own: its one activity is Android's empty one.
home_app() { # home_app <package> <name> <directBootAware: true or false>
    local bt=${BT:-} jar=${JAR:-}
    [ -n "$bt" ] || bt=$(ls -d "$SDK"/build-tools/*/ | tail -1)
    [ -n "$jar" ] || jar=$(ls "$SDK"/platforms/android-*/android.jar | tail -1)
    cat > "$TMP/$1.xml" <<XML
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$1">
    <application android:label="$2" android:hasCode="false">
        <activity android:name="android.app.Activity" android:directBootAware="$3">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.HOME" />
                <category android:name="android.intent.category.DEFAULT" />
            </intent-filter>
        </activity>
    </application>
</manifest>
XML
    "$bt/aapt2" link -o "$TMP/$1.unaligned" -I "$jar" --manifest "$TMP/$1.xml" \
        --min-sdk-version 24 --target-sdk-version 29 || fail "the test home app $1 did not link"
    "$bt/zipalign" -f 4 "$TMP/$1.unaligned" "$TMP/$1.apk" || fail "the test home app $1 was not aligned"
    "$bt/apksigner" sign --ks "$ROOT/.keys/broady-dev-keystore" \
        --ks-pass "file:$ROOT/.keys/broady-dev-keystore-pass" "$TMP/$1.apk" || fail "the test home app $1 was not signed"
    retry adb install -r "$TMP/$1.apk" >/dev/null || fail "could not install the test home app $1"
}
home_app io.github.eatheun.testhome.one "Test home one" true
home_app io.github.eatheun.testhome.two "Test home two" true

log "disabling the emulator's own home apps"
own=$(homes | cut -d/ -f1 | sort -u) || fail "Android offers no home app"
for app in $own; do
    case $app in
        # Settings has the empty home screen Android falls back to, which can run before the unlock.
        "$PKG" | io.github.eatheun.testhome.* | com.android.settings) ;;
        *) retry adb shell pm disable-user --user 0 "$app" || fail "could not disable $app" ;;
    esac
done

# ---------- the control: the fault ----------
log "installing the control and making it the home screen"
retry adb install -r "$TMP/control/build/broady.apk" >/dev/null || fail "could not install the control"
retry adb shell pm clear "$PKG" >/dev/null || fail "could not clear Broady's data"
retry adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION || fail "could not grant fine location"
retry adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION || fail "could not grant coarse location"
retry adb shell appops set "$PKG" WRITE_SETTINGS allow || fail "could not allow WRITE_SETTINGS"
retry adb shell cmd notification allow_listener "$PKG/$PKG.NotifListener" || fail "could not allow the notification listener"
start_app true
wait_for 60 says "Home drawn" || fail "Home was not drawn"
first_language helper || fail "the language step is not up after a fresh install"
wait_for 10 on_screen "$(label firstrun_title)" || fail "the first-run card is not up after a fresh install"
once "close the first-run card" helper tapbytext.py "$(label action_done)" --exact
sleep 2

# A setting and a file of the user's own, to find again after the boots. Broady is not the home screen yet, so Android
# does not start it again before they are written.
retry adb shell am force-stop "$PKG" || fail "could not stop Broady"
cat > "$TMP/ui.xml" <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="theme">dark</string>
    <boolean name="advanced" value="false" />
</map>
XML
retry adb push "$TMP/ui.xml" /sdcard/ui.xml >/dev/null || fail "could not push the settings"
retry adb shell "cat /sdcard/ui.xml > $DATA/ui.xml" || fail "could not save the dark theme"
sed "s/\"Solid\"/\"$LAYOUT\"/" "$ROOT/res/raw/solid.json" > "$TMP/layout.json"
grep -qF "\"$LAYOUT\"" "$TMP/layout.json" || fail "solid.json has no name to change"
retry adb push "$TMP/layout.json" "/sdcard/Android/data/$PKG/files/layout.json" >/dev/null || fail "could not put layout.json in Broady's folder"
make_home

stays_locked() {
    in_state RUNNING_LOCKED ||
        fail "the emulator does not keep the user locked with a PIN ($(user_state)), so a start before the unlock is not tested"
}

log "control, PIN"
retry adb shell locksettings set-pin "$PIN" || fail "could not set a PIN"
restart
stays_locked
offered control-pin before
! grep -F "$PKG/" "$OUT/control-pin-homes-before.txt" || fail "control: Android offers Broady before the unlock"
grep -qF io.github.eatheun.testhome.one/ "$OUT/control-pin-homes-before.txt" || fail "control: Android does not offer the test home apps"
home_is "android/$RESOLVER" || fail "control: the home screen before the unlock is $(home_now), not Android's chooser"
asked control-pin
type_pin
wait_for 30 home_is "$ACT" || fail "control: the home screen after the unlock is $(home_now), not Broady"
offered control-pin after
echo "control: not offered before the unlock, the default again after it"

log "control, no PIN"
retry adb shell locksettings clear --old "$PIN" || fail "could not clear the PIN"
retry adb shell locksettings set-disabled true || fail "could not switch the lock screen off"
restart
wait_for 60 in_state RUNNING_UNLOCKED || fail "control: the user is not unlocked: $(user_state)"
asked control-no-pin
wait_for 10 on_screen "Test home one" || fail "control: Android's chooser is not on screen"
shot boot-control-asks
# Android lists the home apps again when any app changes, as the emulator's own do after a boot, so this is not a check.
if on_screen "$(label app_name)"; then echo "control: Broady joined the list after the unlock"; fi
echo "control: Android asks which home app to use, and keeps asking after the unlock"

# ---------- Broady ----------
log "installing Broady over the control"
retry adb install -r "$APK" >/dev/null || fail "could not install Broady over the control"
# Not start_app, which does not start it as the home screen, and without -W, which in Android 10 has no time limit. That
# Home is drawn is checked next.
retry adb shell am start "${HOME_INTENT[@]}" -n "$ACT" >/dev/null || fail "could not start $ACT"
wait_for 60 says "Home drawn" || fail "Home was not drawn"
no_crash
home_is "$ACT" || fail "the home screen is $(home_now), not Broady"
sleep 5
saved() { # saved <file>: every setting, and the crash record, as they are on disk
    retry adb shell "cd $DATA && cat ui.xml cards.xml firstrun.xml" | tr -d '\r' > "$OUT/$1" || fail "could not read the settings"
}
saved boot-settings-before.txt
grep -qF '<string name="theme">dark</string>' "$OUT/boot-settings-before.txt" || fail "the dark theme is not saved"
kept() { # kept <boot>
    saved "$1-settings.txt"
    diff "$OUT/boot-settings-before.txt" "$OUT/$1-settings.txt" >&2 || fail "$1: a setting or the crash record changed"
    never_says "recovery mode|crash marked" || fail "$1: a start before the unlock counted as a crash"
    says "Home layout $LAYOUT, " || fail "$1: Home does not use the layout.json in Broady's folder"
}
raw_screen() { adb exec-out screencap > "$1"; }
# Home, or Broady's first-run card, which covers it: a screen reader, and so on_screen, finds nothing of Home behind the card.
broady_up() { on_screen "$(label shortcuts_title)" || on_screen "$(label firstrun_title)"; }
close_card() { # close_card: the first-run card, if it is up
    if on_screen "$(label firstrun_title)"; then
        once "close the first-run card" helper tapbytext.py "$(label action_done)" --exact
        sleep 2
    fi
}
home_up() { # home_up <boot>: Home was drawn and it or the first-run card over it is on screen, in the dark theme
    wait_for 60 says "Home drawn" || fail "$1: Home was not drawn after the unlock"
    wait_for 10 broady_up || fail "$1: Home is not on screen"
    sleep 3
    shot "$1"
    retry raw_screen "$TMP/screen.raw" || fail "could not read the screen"
    python3 - "$TMP/screen.raw" <<'PY' || fail "$1: Home is not in the dark theme"
import struct
import sys
data = open(sys.argv[1], "rb").read()
width, height = struct.unpack("<II", data[:8])
# RGBA after a short header: every 97th pixel is plenty for the mean.
pixels = data[len(data) - width * height * 4:]
some = [sum(pixels[i:i + 3]) / 3 for i in range(0, len(pixels), 4 * 97)]
mean = sum(some) / len(some)
print("mean level of Home: %.0f of 255" % mean)
sys.exit(mean > 100)
PY
}

still_default() { # still_default <boot> <when>
    home_is "$ACT" || fail "$1, $CASE: Broady is no longer the default home app $2, Android starts $(home_now)"
}
set_pin() {
    retry adb shell locksettings set-disabled false || true
    retry adb shell locksettings set-pin "$PIN" || fail "could not set a PIN"
}
boot_locked() { # boot_locked <boot>: Broady is the home screen while the user is locked, and waits
    restart
    stays_locked
    offered "$1" before
    grep -qxF "$ACT" "$OUT/$1-homes-before.txt" || fail "$1: Android does not offer Broady before the unlock"
    still_default "$1" "before the unlock"
    wait_for 30 says "started before the unlock" || fail "$1: Broady did not wait for the unlock"
}
opens_home() { # opens_home <boot> <when>: the last HOME press opened Broady, as the default home app
    still_default "$1" "$2"
    wait_for 10 on_screen "$(label shortcuts_title)" || fail "$1, $CASE: Home is not on screen $2"
}
after_unlock() { # after_unlock <boot>: Home comes up as it was saved, Broady stays the default, and nothing was asked
    offered "$1" after
    still_default "$1" "after the unlock"
    home_up "boot-$1"
    ! on_screen "$(label firstrun_title)" || fail "$1: the first-run card came back"
    kept "boot-$1"
    press_home "$1"
    opens_home "$1" "after one more HOME press"
    no_crash
    read_log "$1"
    ! grep -E "START .*$RESOLVER" "$OUT/$1-log.txt" >&2 || fail "$1: Android asked which home app to use"
    started_first "$1"
}

CASE="with only home apps that can run before the unlock"
log "Broady, PIN, $CASE"
set_pin
boot_locked broady-pin
# Home is asked for until a new process of Broady says that it waits. Asked for once, it can be lost: right after a kill
# Android may still give the start to the dying process, and then starts the new one with no Home in it, as in
# https://github.com/Eatheun/broady/actions/runs/51702907097.
waits_again() { # waits_again <process killed>
    local now
    for _ in $(seq 1 30); do
        retry adb shell am start "${HOME_INTENT[@]}" >/dev/null || fail "could not ask for the home screen"
        now=$(pid_now) || exit 1
        if [ -n "$now" ] && [ "$now" != "$1" ] && logged_by "$now" "started before the unlock"; then return 0; fi
        sleep 1
    done
    echo "the process killed was '$1', now it is '$now'" >&2
    return 1
}
for i in $(seq 1 "$KILLS"); do
    old=$(pid_now)
    [ -n "$old" ] || fail "Broady is not running before the unlock"
    retry adb shell kill -9 "$old" || fail "could not kill Broady"
    waits_again "$old" || fail "Broady did not come back and wait for the unlock after kill $i"
done
stays_locked
no_crash
never_says "Home built|Home layout|recovery mode" || fail "Broady went on before the unlock"
type_pin
after_unlock broady-pin
diff "$OUT/broady-pin-homes-before.txt" "$OUT/broady-pin-homes-after.txt" ||
    fail "the unlock changed the home apps offered, so the case $CASE is not tested"
echo "Broady: the home screen while locked, through $KILLS kills, and Home as it was saved after the PIN"

log "Broady, no PIN, $CASE"
retry adb shell locksettings clear --old "$PIN" || fail "could not clear the PIN"
retry adb shell locksettings set-disabled true || fail "could not switch the lock screen off"
restart
wait_for 60 in_state RUNNING_UNLOCKED || fail "the user is not unlocked: $(user_state)"
after_unlock broady-no-pin
echo "Broady: the home screen from before the unlock, with nothing asked and nothing tapped"

CASE="with a home app that cannot run before the unlock"
log "installing a third home app and making Broady the home screen again"
home_app io.github.eatheun.testhome.three "Test home three" false
make_home
set_pin
choose_broady() { # choose_broady <boot>: Broady and Always in Android's chooser, as a driver would
    local app
    app=$(label app_name)
    shot "boot-$1-asks"
    for _ in $(seq 1 10); do
        # The chooser names the app chosen last above its buttons and leaves it out of its list; any other is tapped first.
        if on_screen "$app"; then helper tapbytext.py "$app" --exact || true; fi
        helper tapbyid.py '^android:id/button_always$' || true
        sleep 2
        if broady_up; then return 0; fi
    done
    fail "$1: Broady and Always could not be chosen in Android's chooser"
}
# Android's own chooser crashed on a tap on Always or Just once, and saved nothing, as in
# https://github.com/Eatheun/broady/actions/runs/51696443861. Probably its list of home apps changed under the tap.
chooser_crashed() {
    local crash
    crash=$(retry adb logcat -d -b crash) || fail "could not read the crash log"
    grep -qF "Process: system:ui," <<<"$crash" && grep -qF "$RESOLVER.onButtonClick(" <<<"$crash"
}
after_unlock_as_driver() { # after_unlock_as_driver <boot>: Home comes up as it was saved, and Android asks no more than it may
    local unlock before after allowed=1
    offered "$1" after
    grep -qF testhome.three/ "$OUT/$1-homes-after.txt" || fail "$1: Android does not offer the third home app after the unlock"
    if home_is "$ACT"; then echo "$1: Broady is still the default home app after the unlock"
    else echo "$1: known limit: Broady is no longer the default home app after the unlock, Android starts $(home_now)"; fi
    home_up "boot-$1"
    if wait_for 5 on_screen "$(label firstrun_title)"; then echo "$1: Broady's own first-run card came up"
    else echo "$1: Broady's own first-run card did not come up"; fi
    press_home "$1"
    if asks_now; then
        echo "$1: Android asks which home app to use at the HOME press"
        choose_broady "$1"
        if ! wait_for 5 home_is "$ACT"; then
            chooser_crashed || fail "$1: Broady is not the default home app after Broady and Always were chosen, Android starts $(home_now)"
            echo "$1: Android's own chooser crashed on Always and saved nothing, so it asks once more"
            allowed=2
            press_home "$1"
            choose_broady "$1"
            wait_for 5 home_is "$ACT" || fail "$1: Broady is not the default home app after it was chosen twice, Android starts $(home_now)"
        fi
    else
        echo "$1: Android asks nothing at the HOME press"
    fi
    # Only now that Broady is the default again: Done saves the grants Broady has, and kept wants them as they were.
    close_card
    press_home "$1"
    read_log "$1"
    unlock=$(line_of "$1" "$UNLOCKED")
    [ -n "$unlock" ] || fail "$1: the log does not say when the user was unlocked"
    before=$(head -n "$unlock" "$OUT/$1-log.txt" | grep -cE "$ASKS" || true)
    after=$(tail -n "+$unlock" "$OUT/$1-log.txt" | grep -cE "$ASKS" || true)
    echo "$1: questions Android asked: $before before the unlock, $after after it"
    [ $((before + after)) -le "$allowed" ] ||
        fail "$1: Android asked $((before + after)) times in one boot, MORE THAN THE DOCUMENTED LIMIT of once after a restart"
    [ "$before" = 0 ] || fail "$1: Android asked which home app to use before the unlock"
    opens_home "$1" "after the HOME press that followed"
    kept "boot-$1"
    no_crash
    started_first "$1"
}
for boot in extra-home-1 extra-home-2; do
    log "$boot, $CASE"
    boot_locked "$boot"
    ! grep -F testhome.three/ "$OUT/$boot-homes-before.txt" || fail "$boot: Android offers the third home app before the unlock"
    type_pin
    after_unlock_as_driver "$boot"
done
echo "Broady: the home screen from before the unlock on two boots $CASE, and Android asked no more than it may in each"

# ---------- a custom card, in the build people install ----------
# The screenshots jobs check the custom cards in a debug build. Here the page of one calls every method of the bridge, by
# the names in the source, as R8 would leave them all out without the rules in shrink.pro.
log "a custom card in the release build"
FILES="/sdcard/Android/data/$PKG/files"
calls=$(sed -nE 's/.*@JavascriptInterface public [a-zA-Z]+ ([a-zA-Z]+)\((\)|String ).*/broady.\1(\2/p' \
    "$ROOT/src/io/github/eatheun/broady/cards/custom/BroadyBridge.java" | sed -e 's/(String $/("")/' -e 's/$/;/')
[ "$(wc -l <<<"$calls")" = "$(grep -c '@JavascriptInterface public' "$ROOT/src/io/github/eatheun/broady/cards/custom/BroadyBridge.java")" ] ||
    fail "not every method of the bridge was found in BroadyBridge.java"
mkdir "$TMP/bridge"
echo '{"format": 1, "id": "bridge", "title": "Bridge (test card)", "permissions": ["speed"]}' > "$TMP/bridge/card.json"
cat > "$TMP/bridge/index.html" <<HTML
<!DOCTYPE html><html><body><h1>Bridge</h1><script>
$calls
broadyBase.white(false);
console.error("the bridge answered " + broady.getSpeedUnit());
</script></body></html>
HTML
echo '{"format": 1, "default": [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}, {"id": "custom:bridge", "x": 20, "y": 106, "w": 330, "h": 220}, {"id": "shortcuts", "x": 20, "y": 370, "w": 264, "h": 264}]}' > "$TMP/layout.json"
sed 's/name="advanced" value="false"/name="advanced" value="true"/' "$TMP/ui.xml" > "$TMP/advanced.xml"
retry adb shell mkdir -p "$FILES/cards/bridge" || fail "could not make a folder for the card"
retry adb push "$TMP/bridge/." "$FILES/cards/bridge/" >/dev/null || fail "could not put the card in Broady's folder"
retry adb push "$TMP/layout.json" "$FILES/layout.json" >/dev/null || fail "could not put a layout with the card in Broady's folder"
retry adb push "$TMP/advanced.xml" /sdcard/ui.xml >/dev/null || fail "could not push the settings"
retry adb shell "cat /sdcard/ui.xml > $DATA/ui.xml" || fail "could not switch Advanced on"
retry adb shell am force-stop "$PKG" || fail "could not stop Broady"
retry adb shell am start "${HOME_INTENT[@]}" -n "$ACT" >/dev/null || fail "could not start $ACT"
wait_for 60 broady_up || fail "Home is not on screen with a custom card"
close_card
note=$(label card_denied)
note=${note/'%1$s'/Bridge (test card)}
wait_for 20 on_screen "$note" || fail "the card that is not allowed yet shows no note"
once "tap the card's note" helper tapbytext.py "$note" --exact
wait_for 20 on_screen "$(label card_approve_button)" || fail "the card does not ask to be allowed"
once "allow the card" helper tapbytext.py "$(label card_approve_button)" --exact
wait_for 30 says 'the bridge answered "(kmh|mph)"' || { since_mark Broady:I >&2; fail "the page of the card could not call every method of the bridge"; }
# The page is drawn only after its script has run.
sleep 3
shot boot-custom-card
no_crash
echo "the page of a custom card called every method of the bridge"

log "boot: PASS"
