BAD=0
fail() { echo "FAILED (goes on): $*" >&2; BAD=1; }
# ---------- the weather says what is true ----------
# In a layout of one's own that shows the weather twice, in the shell and on the clock card, which must always agree.
# Weather saved 4 hours ago must not show, and weather saved an hour ago must. Location allowed while Broady is on
# screen must take "Location off" away within the minute. With a fix and no network the reason must not be the GPS.
# Weather that comes in must be in both places at once; whether it came is up to the network, so the run logs it.
log "the weather: its age, why there is none, and two places that show it"
WEATHER_PREFS="$(dirname "$PREFS")/weather.xml"
weather_reads() { # weather_reads <temperature> <condition>: exits 0 when both places say this; prints what they say
    PYTHONPATH="$HERE" python3 - "$@" <<'PY'
import re, sys
from tapbytext import dump, nodes
texts = [v["text"] for v in nodes(dump())]
temps = [t for t in texts if re.fullmatch(r"(--|-?\d+)°", t)]
print("the weather reads %s, and '%s' is there %d times" % (temps, sys.argv[2], texts.count(sys.argv[2])))
sys.exit(not (temps == [sys.argv[1]] * 2 and texts.count(sys.argv[2]) == 2))
PY
}
weather_saved() { # weather_saved <hours ago>: Broady starts next with 21 degrees and Clear saved then
    local at
    at=$(retry adb shell date +%s | tr -d '\r') || fail "could not read the emulator's clock"
    printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" \
        '    <string name="city">Hereville</string>' '    <int name="temp" value="21" />' '    <int name="code" value="0" />' \
        '    <boolean name="day" value="true" />' "    <long name=\"at\" value=\"$(((at - $1 * 3600) * 1000))\" />" \
        '    <long name="lat" value="0" />' '    <long name="lon" value="0" />' "</map>" > "$TMP/weather.xml"
    retry adb shell am force-stop "$PKG" >/dev/null || fail "could not stop Broady"
    retry adb push "$TMP/weather.xml" /sdcard/broady-weather.xml >/dev/null || fail "could not push the saved weather"
    retry adb shell "cat /sdcard/broady-weather.xml > $WEATHER_PREFS && chown \$(stat -c %u:%g $PREFS) $WEATHER_PREFS && chmod 660 $WEATHER_PREFS && restorecon $WEATHER_PREFS && rm /sdcard/broady-weather.xml" ||
        fail "could not write the saved weather"
}
no_weather_saved() {
    retry adb shell am force-stop "$PKG" >/dev/null || fail "could not stop Broady"
    retry adb shell rm -f "$WEATHER_PREFS" || fail "could not remove the saved weather"
}
network() { # network <enable|disable>
    retry adb shell svc wifi "$1" >/dev/null || fail "could not $1 the WiFi"
    retry adb shell svc data "$1" >/dev/null || fail "could not $1 the mobile data"
}
weather_fix() {
    retry adb emu geo fix 10.0 1.0 40 8 0 >/dev/null || fail "adb emu geo fix 10.0 1.0 failed"
}

apply_prefs lang=en
put_look layout.json '{"format": 2, "name": "Weather", "shell": {"edge": "top", "items": ["home", "apps", "settings", "weather"]}, "home": [{"card": "clock", "col": 1, "row": 1, "cols": 5, "rows": 4}, {"card": "speed", "col": 7, "row": 1, "cols": 4, "rows": 4}]}'
weather_saved 4
open_app
weather_shot() { # weather_shot <name>
    check_alive
    screencap "$SHOTS/weather-$1.png"
    python3 "$HERE/pngcheck.py" "$SHOTS/weather-$1.png" "$WANT_W" "$WANT_H" || fail "screenshot weather-$1 has a problem"
}
weather_shot old
weather_reads "--°" "$(label weather_waiting_gps)" || fail "weather saved 4 hours ago shows, or the two places differ"
weather_saved 1
open_app
weather_shot recent
weather_reads "21°" "$(label weather_clear)" || fail "weather saved an hour ago does not show in both places"

no_weather_saved
for grant in FINE COARSE; do
    retry adb shell pm revoke "$PKG" "android.permission.ACCESS_${grant}_LOCATION" || fail "could not take location back"
done
open_app
if on_screen firstrun_title; then tap_key action_done --exact; sleep 2; fi
weather_reads "--°" "$(label weather_allow_location)" || fail "the weather does not say that location is off"
for grant in FINE COARSE; do
    retry adb shell pm grant "$PKG" "android.permission.ACCESS_${grant}_LOCATION" || fail "could not allow location"
done
deadline=$((SECONDS + 75))
until weather_reads "--°" "$(label weather_waiting_gps)"; do
    if [ "$SECONDS" -ge "$deadline" ]; then
        weather_shot allowed
        fail "over a minute after location was allowed, the weather does not say so in both places"; break
    fi
    sleep 3
done
weather_shot allowed

network disable
no_weather_saved
weather_fix
retry adb shell settings put secure location_mode 3
open_app
deadline=$((SECONDS + 75))
until weather_reads "--°" "$(label weather_none)"; do
    if [ "$SECONDS" -ge "$deadline" ]; then
        weather_shot no-network
        fail "with a fix and no network, the weather does not say that only the weather is missing"; break
    fi
    weather_fix
    sleep 2
done
weather_shot no-network

network enable
no_weather_saved
sleep 5
open_app
came=
for _ in $(seq 1 15); do
    weather_fix
    reads=$(weather_reads x x) || true
    case $reads in
        ''|*"['--°', '--°']"*) sleep 1 ;;
        *) came=1; break ;;
    esac
done
if [ -n "$came" ]; then
    weather_shot came
    python3 - "$reads" <<'PY' || fail "the weather came in one place and not in the other: $reads"
import re, sys
temps = re.findall(r"'([^']*°)'", sys.argv[1])
sys.exit(not (len(temps) == 2 and temps[0] == temps[1]))
PY
    log "the weather came, in both places at once: $reads"
else
    log "the weather did not come, so whether both places show it at once was not checked"
fi
retry adb shell settings put secure location_mode 0
[ "$(retry adb shell settings get secure location_mode | tr -d '\r')" = 0 ] || fail "location could not be switched off"
no_weather_saved
clear_look

if [ -f "$ROOT/debug/io/github/eatheun/broady/core/DripCheck.java" ]; then
    retry adb push "$APK" /data/local/tmp/b.apk >/dev/null
    for kind in good body header; do
        adb shell "CLASSPATH=/data/local/tmp/b.apk app_process / io.github.eatheun.broady.core.DripCheck http://10.0.2.2:8099/$kind"
    done
fi
[ "$BAD" = 0 ] || { echo "a weather check failed" >&2; exit 1; }
