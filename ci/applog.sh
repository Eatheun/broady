# Reading what Broady logged, from a point on or by its process, for the CI scripts that source this file and define PKG
# and fail.
#
# Never by clearing the log: `adb logcat -c` fails now and then on CI's emulator, and one that reports success can still
# leave old lines there, which a check then reads as new ones. In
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
    lines=$(adb logcat -d -s BroadyCI:I "$@" | tr -d '\r') || { echo "the log could not be read" >&2; return 1; }
    if [ -z "$LOG_MARK" ]; then printf '%s\n' "$lines"; return 0; fi
    grep -qF "$LOG_MARK" <<<"$lines" || { echo "the mark $LOG_MARK is not in the log any more" >&2; return 1; }
    sed "1,/$LOG_MARK/d" <<<"$lines"
}

# Broady's process now, or empty when it is not running. For a moment, as Broady starts another program such as getprop,
# that has Broady's name too, so this waits until one process has it; two that stay are both printed.
pid_now() {
    local pids
    for _ in $(seq 1 20); do
        pids=$(adb shell pidof "$PKG" | tr -d '\r') || true
        case $pids in *' '*) sleep 0.2 ;; *) break ;; esac
    done
    printf '%s\n' "$pids"
}
