# What the CI scripts share: trying an adb call again, keeping Android's log when a run fails or Android itself goes
# down, starting Broady, and reading what was logged, from a point on, by one process or of a crash, with the stack
# traces as the source has them. The scripts that source this file set pipefail, define ROOT, PKG, ACT, OUT, fail and
# log, and call keep_on_exit from their EXIT trap.

# Run an adb command, a few tries at most, and print what it said: on a busy emulator one call fails now and then. Only
# for a call that can be run twice and does not fail because of what Broady did.
retry() { # retry <command...>
    local out status
    for _ in 1 2 3 4 5; do
        if out=$("$@" 2>&1); then
            [ -z "$out" ] || printf '%s\n' "$out"
            return 0
        else
            status=$?
        fi
        ! went_down "$status" "$out" || keep_down
        sleep 2
    done
    printf '%s\n' "$out" >&2
    return 1
}

# Keep all of Android's log, and its own records of crashes (/data/tombstones and /data/system/dropbox, which need adb
# root), as <name>-log.txt and <name>-crashes.tar in $OUT. The name is failed for a run that failed, which keeps the
# screen as failed.png too; android-down for the first call to be tried again because Android went down; and
# android-restarted for a restart of Android that failed nothing. The limits are for a device that is gone.
keep_android() { # keep_android <name>
    timeout 30 adb logcat -d -b all > "$OUT/$1-log.txt" 2>/dev/null || true
    timeout 30 adb exec-out 'cd /data && tar -cf - tombstones system/dropbox 2>/dev/null' \
        > "$OUT/$1-crashes.tar" 2>/dev/null || true
}

# A command failed because Android itself went down. 224 is -32, a broken pipe, which can come without a word.
went_down() { # went_down <exit status> <what it said>
    [ "$1" -eq 224 ] ||
        grep -qE "DeadSystemException|DeadObjectException|Failure calling service|Can't find service|is the system running" <<<"$2"
}

# Keep the log at the first sign that Android went down: it is back within seconds, and the run can then pass.
rm -f "$OUT"/android-down-* "$OUT"/android-restarted-*
keep_down() {
    [ ! -e "$OUT/android-down-log.txt" ] || return 0
    echo "Android itself went down; its log is kept as android-down-log.txt" >&2
    keep_android android-down
}

# Keep the log when Android restarted since the boot, though nothing failed. For the end, and before a reboot, which
# empties the log and counts the starts anew.
keep_if_restarted() {
    local starts
    starts=$(timeout --foreground 30 adb shell getprop sys.system_server.start_count 2>/dev/null | tr -d '\r') || true
    case $starts in ''|0|1|*[!0-9]*) return 0 ;; esac
    echo "Android's system server started $starts times since the boot; the log is kept as android-restarted-log.txt" >&2
    keep_android android-restarted
}

# For the EXIT trap, so that a failure of any kind keeps the screen and the log, not only one that goes through fail.
keep_on_exit() { # keep_on_exit <exit status>
    if [ "$1" -eq 0 ]; then keep_if_restarted; return 0; fi
    timeout 30 adb exec-out screencap -p > "$OUT/failed.png" 2>/dev/null || rm -f "$OUT/failed.png"
    # A reboot takes root away.
    if [ "$(timeout --foreground 30 adb shell getprop ro.kernel.qemu 2>/dev/null | tr -d '\r')" = 1 ]; then
        timeout 30 adb root >/dev/null 2>&1 || true
    fi
    timeout 30 adb wait-for-device >/dev/null 2>&1 || true
    keep_android failed
}

# Do something on the screen, once: a second tap, swipe or text could change what is checked. When it fails because
# Android itself went down, the run says so. It is not done again even then, as that could hide Broady bringing it down.
once() { # once <what it does> <command...>
    local what=$1 out status why=
    shift
    if out=$("$@" 2>&1); then
        [ -z "$out" ] || printf '%s\n' "$out"
        return 0
    else
        status=$?
    fi
    printf '%s\n' "$out" >&2
    if went_down "$status" "$out"; then why=", because Android itself went down"; fi
    fail "could not ${what//$'\n'/ }$why"
}

png_screen() { adb exec-out screencap -p > "$1"; }
screencap() { # screencap <file>
    retry png_screen "$1" || fail "could not take the screenshot $1"
}

# Broady crashed since the boot, in Java or in native code; prints the end of the crash log then. A crash log that cannot
# be read fails the run.
crashed() {
    local lines
    lines=$(retry adb logcat -d -b crash) || fail "could not read the crash log"
    grep -qF -e "Process: $PKG," -e ">>> $PKG <<<" <<<"$lines" || return 1
    tail -60 <<<"$lines" >&2
}

# Make Broady ready for a start with the command given, start it with am start -W, and keep what am said in AM_SAID.
# When am start itself fails, which may leave Broady started, all of it is done again, START_RETRIES times at most over
# the whole run. A crash of Broady is never repeated: it fails the run.
START_RETRIES=2
start_app() { # start_app <command...>
    local status
    while :; do
        "$@"
        if AM_SAID=$(adb shell am start -W -n "$ACT" 2>&1 | tr -d '\r'); then return 0; else status=$?; fi
        ! went_down "$status" "$AM_SAID" || keep_down
        adb wait-for-device
        ! crashed || fail "Broady crashed at a start"
        [ "$START_RETRIES" -gt 0 ] || fail "am start -W failed, with no start left to repeat: $AM_SAID"
        START_RETRIES=$((START_RETRIES - 1))
        log "am start -W failed, so the whole start is repeated ($START_RETRIES more allowed): $AM_SAID"
    done
}

# The log is never cleared to tell new lines from old: `adb logcat -c` fails now and then on CI's emulator, and one that
# reports success can still leave old lines there, which a check then reads as new ones. In
# https://github.com/Eatheun/broady/actions/runs/51656208486 it left an old line in 206 of 212 tries. Instead a mark
# goes in the log, and only what comes after the last mark is read.
LOG_MARK=

# Start reading from here. Returns once the mark can be read back.
mark_log() {
    local lines
    LOG_MARK="mark-$(date +%s%N)"
    for _ in $(seq 1 10); do
        # Room enough that the mark is not dropped for newer lines before it is read.
        adb shell "logcat -G 4M; log -t BroadyCI $LOG_MARK" >/dev/null 2>&1 || true
        lines=$(adb logcat -d -s BroadyCI:I 2>&1) || true
        if grep -qF "$LOG_MARK" <<<"$lines"; then return 0; fi
        sleep 1
    done
    fail "could not put a mark in the log: $lines"
}

# The lines since the last mark, or the whole log when LOG_MARK is empty, as after a boot. Returns 1 when they cannot be
# told, so that a line that is not there is never one that could not be read.
since_mark() { # since_mark <logcat filter>...
    local lines
    lines=$(retry adb logcat -d -s BroadyCI:I "$@" | tr -d '\r') || { echo "the log could not be read" >&2; return 1; }
    if [ -z "$LOG_MARK" ]; then printf '%s\n' "$lines"; return 0; fi
    grep -qF "$LOG_MARK" <<<"$lines" || { echo "the mark $LOG_MARK is not in the log any more" >&2; return 1; }
    sed "1,/$LOG_MARK/d" <<<"$lines"
}

# Read a log on standard input and write it with the stack traces of build/broady.apk as the source has them: the methods
# R8 put into their caller are back, and so are the file names and lines. A check that looks for a method in a stack
# trace must read it through this, or it never finds one that R8 moved.
retraced() {
    local sdk tools
    sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}
    tools=${BT_VERSION:+$sdk/build-tools/$BT_VERSION}
    [ -n "$tools" ] || tools=$(ls -d "$sdk"/build-tools/*/ | tail -1)
    java -cp "$tools/lib/d8.jar" com.android.tools.r8.retrace.Retrace "$ROOT/build/mapping.txt"
}

# A process logged this as Broady. A log that cannot be read fails the run.
logged_by() { # logged_by <process> <text>
    local lines
    lines=$(retry adb logcat -d --pid="$1" -s Broady:I) || fail "could not read the log of process $1"
    grep -qF "$2" <<<"$lines"
}
wait_logged_by() { # wait_logged_by <process> <text>
    for _ in $(seq 1 60); do
        if logged_by "$1" "$2"; then return 0; fi
        sleep 0.5
    done
    adb logcat -d -s Broady:I >&2 || true
    return 1
}

# Broady's process now, or empty when it is not running. For a moment, as Broady starts another program such as getprop,
# that has Broady's name too, so this waits until one process has it; two that stay are both printed.
pid_now() {
    local pids
    for _ in $(seq 1 20); do
        pids=$(retry adb shell "pidof $PKG || true" | tr -d '\r') || fail "could not ask for Broady's process"
        case $pids in *' '*) sleep 0.2 ;; *) break ;; esac
    done
    printf '%s\n' "$pids"
}
