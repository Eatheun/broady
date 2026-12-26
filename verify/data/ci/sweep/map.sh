#!/bin/bash
. ci/sweep/lib.sh
frames() { since BroadyMap:D '*:S' | grep -c 'map drawn'; }
# Parked, after 15 s to load: the frames the map draws and Broady's CPU ticks (100 a second) over 20 s, three times.
map() { # map <name> <tile size> <rgb|rgba> <screen>
    clean; sh_ wm size "$4"; rm -rf "$T/t"; python3 ci/sweep/tiles.py "$T/t" "$2" "$3" $LAT $LON; echo '{"url":"tiles/{z}/{x}/{y}.png"}' > "$T/tj"
    sh_ "rm -rf $FILES/tiles; mkdir -p $FILES/tiles"; adb push "$T/t/16" $FILES/tiles/ >/dev/null; adb push "$T/tj" $FILES/tiles.json >/dev/null
    start 5; fix $LAT $LON; sleep 15
    for k in 1 2 3; do p=$(pid); a=$(ticks "$p"); mark; sleep 20; f=$(frames); b=$(ticks "$p"); say "$1 at $4, parked 20 s, run $k: $f map frames, $((b - a)) CPU ticks"; done; shot "map-$2-$3-$4"; }
map "256 px opaque" 256 rgb 1280x720
map "512 px opaque" 512 rgb 1280x720
map "256 px with alpha" 256 rgba 1920x1080
map "256 px opaque" 256 rgb 1920x1080
sh_ wm size 1280x720
bash ci/sweep/apps/build.sh 300 1 "$T/a1.apk"
opens() { for k in 1 2 3; do clean; start 15; mark; python3 ci/tapbytext.py "All Apps" >/dev/null; sleep 4; say "$1, open $k: $(since Broady:I '*:S' | grep -o 'All Apps drawn.*' | tail -1)"; done; }
opens "the image's own apps"; adb install "$T/a1.apk"; sleep 5; opens "300 apps more"
for k in 1 2 3; do clean; start 15; mark; sh_ am start -n com.android.settings/.Settings >/dev/null; sleep 4; say "300 apps more, hidden $k: $(since Broady:I '*:S' | grep -o 'hidden: let go of.*' | tail -1)"; done
say done
