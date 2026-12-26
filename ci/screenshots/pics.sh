install_sim
retry adb shell media volume --stream 3 --set 15 >/dev/null
retry adb shell settings put system screen_brightness 255
sim() { retry adb shell "am force-stop $SIM_PKG && am start-foreground-service -n $SIM_PKG/.Sim" >/dev/null; }
home_pic() { # name prefs...
    local n=$1; shift
    apply_prefs "$@"
    mark_log
    open_app
    screencap "$SHOTS/$n.png"
    echo "$n: $(since_mark Broady:I | grep -F 'Home texts cut' | tail -1)"
}
sim
for l in solid dock column; do for t in normal large; do home_pic "music-$l-$t" lang=en layout=$l textSize=$t; done; done
home_pic music-id lang=in layout=solid
home_pic music-dark lang=en layout=solid theme=dark
home_pic music-arxb lang=ar-XB layout=solid
screen_size 1024 600 nobar
for l in solid dock column; do home_pic "music-$l-1024" lang=en layout=$l textSize=large; done
screen_size 2160 1440 nobar
home_pic music-2160 lang=en layout=solid
screen_size 1920 1080 nobar
home_pic music-1920x1080 lang=en layout=dock
screen_size 1920 720 nobar
home_pic music-1920x720 lang=en layout=solid
retry adb shell am force-stop "$SIM_PKG"
screen_size 1280 720 nobar
for th in light dark; do
    apply_prefs lang=en theme=$th
    open_app
    tap_key nav_apps --exact; sleep 4; screencap "$SHOTS/apps-$th.png"
    tap_key nav_settings --exact; sleep 4; screencap "$SHOTS/settings-$th.png"
done
