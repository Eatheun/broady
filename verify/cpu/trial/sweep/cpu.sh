#!/bin/bash
# CPU ticks a minute by scenario, REPS runs of each, in one boot. Use: cpu.sh <home|away>
. "$(dirname "$(readlink -f "$0")")/lib.sh"
REPS=${REPS:-3}
setup
install_broady "${APK:-$ROOT/build/broady.apk}"
[ "$1" != front ] || places
retry adb shell "echo sweep > /sys/power/wake_lock"  # a real drive keeps the unit awake; the emulator may sleep with the screen off
log "settling"; sleep 45
pic() { [ "$r" != 1 ] || screencap "$OUT/$1.png"; }
wake() { adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 2; }
for r in $(seq 1 "$REPS"); do
    log "round $r"
    if [ "$1" = home ]; then
        feed drive; sim; stopped; sleep 8; measure ctl_drive "$r"
        sim nav media; sleep 8; measure ctl_drive_mn "$r"
        sim nav media state; sleep 8; measure ctl_drive_mns "$r"
        sim; stop_feed; running; sleep 15; measure home_nofix "$r"
        feed parked; sleep 8; measure home_parked "$r"
        feed drive; sleep 8; measure home_drive "$r"
        sim nav media; sleep 8; measure home_drive_mn "$r"
        sim nav; sleep 8; measure home_drive_n "$r"
        sim media; sleep 8; measure home_drive_m "$r"
        sim nav media state; sleep 8; measure home_drive_mns "$r"; pic home_drive
    else
      if [ "$1" = back ]; then
        feed drive; sim nav media; stopped; sleep 8; measure ctl_front_mn "$r"
        adb shell input keyevent KEYCODE_SLEEP; sleep 8; measure ctl_off_mn "$r"; wake
        running; sleep 10
      else
        feed drive; sim nav media
        running; sleep 10
        press nav_settings; sleep 5; measure settings_mn "$r"; pic settings
        measure settings_scroll_mn "$r" swipes 640 600 640 250
        press nav_apps; sleep 5; measure apps_mn "$r"; pic apps
        measure apps_paging_mn "$r" swipes 1000 430 300 430
        for g in tubes match3 breakout; do
            press nav_arcade; press "$g"; sleep 3
            case $g in
                tubes) measure tubes_still_mn "$r" ;;
                match3) measure match3_play_mn "$r" taps "${AT[m1]}" "${AT[m2]}" ;;
                breakout) measure breakout_play_mn "$r" taps "${AT[b1]}" "${AT[b2]}" ;;
            esac
            pic "$g"
        done
      fi
      if [ "$1" = back ]; then
        adb shell input keyevent KEYCODE_HOME; sleep 8; measure hidden_mn "$r"; pic hidden
        sim nav media state; sleep 8; measure hidden_mns "$r"
        sim nav media
        adb shell input keyevent KEYCODE_SLEEP; sleep 8; measure off_mn "$r"; wake
      fi
    fi
done
python3 "$HERE/cpu_table.py" "$OUT/raw" | tee "$OUT/cpu-$1.txt"
