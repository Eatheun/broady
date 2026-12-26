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
retry adb shell am force-stop "$SIM_PKG"
screen_size 1280 720 nobar
