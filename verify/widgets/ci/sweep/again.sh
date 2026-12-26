#!/bin/bash
CI_SWEEP=$(dirname "$(readlink -f "$0")")
. "$CI_SWEEP/states-lib.sh"
NOTEXT=
adb shell cmd package set-home-activity "$ACT"
weather() { # weather <city or -> <temp> <code> <day> <age in minutes>
    local x= now; now=$(sh_ date +%s)
    [ "$1" = - ] || x="<string name=\"city\">$1</string>"
    x+="<int name=\"temp\" value=\"$2\" /><int name=\"code\" value=\"$3\" /><boolean name=\"day\" value=\"$4\" /><long name=\"at\" value=\"$(((now - $5 * 60) * 1000))\" />"
    x+="<long name=\"lat\" value=\"4607182418800017408\" /><long name=\"lon\" value=\"4626322717216342016\" />"
    put_prefs weather "$x"; open_ 6
}
CARDS='{"format":2,"name":"Levels","shell":{"edge":"top","items":["home","apps","settings","clock","weather","volume","brightness","volume-down","volume-up","links"]},"home":[{"card":"clock","col":1,"row":1,"cols":5,"rows":4},{"card":"volume","col":6,"row":1,"cols":4,"rows":2},{"card":"brightness","col":6,"row":3,"cols":4,"rows":2}]}'
sh_ settings put secure location_mode 0; own_layout "$CARDS"
adb shell rm -f $D/weather.xml $D/fix.xml
for k in 1 2 3; do
    adb shell am force-stop $PKG; adb shell pm revoke $PKG android.permission.ACCESS_FINE_LOCATION; adb shell pm revoke $PKG android.permission.ACCESS_COARSE_LOCATION
    ui theme=light lang=en speedUnit=kmh; adb shell rm -f $D/weather.xml; open_
    adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION; sleep 63; snap grant-$k
    adb shell settings put system screen_brightness 100; adb shell media volume --stream 3 --set 7 >/dev/null; press Brightness --exact; sleep 2
    touch_ drag 640 180 640 500 600 200; sleep 2; snap bridlg-$k; adb shell input keyevent 4; sleep 1; snap bridlg-$k-closed
    adb shell settings get system screen_brightness >> "$OUT/levels.txt"
    press Volume --exact; sleep 2; touch_ drag 640 340 640 315 400 200; sleep 2; snap voldlg-$k; adb shell media volume --stream 3 --get 2>&1 | grep "volume is" >> "$OUT/levels.txt"
    adb shell input keyevent 3; sleep 2; snap homekey-$k; adb shell input keyevent 4; sleep 1
    adb shell settings put system screen_brightness 100; sleep 1; touch_ drag 757 391 640 391 500 200; sleep 2; snap slider-$k
done
no_layout; ui layout=solid theme=light lang=en
put_prefs shortcuts '<string name="s0">com.example.player/.Gone</string><string name="s1">net.osmand/.Face</string><string name="s2">com.android.settings/.Settings</string>'; open_
snap picker-0; press Edit --exact; sleep 1; press Pick --exact; sleep 3; snap picker-1; adb shell input keyevent 4; sleep 1; snap picker-2
for k in 1 2 3; do weather "Example City" 21 0 true 43200; snap oldweather-$k; done
sheet sheet-grant 0,0,1280,480 2 grant- slider-; sheet sheet-dlgs 440,0,400,720 6 bridlg voldlg homekey; sheet sheet-picker 0,0,1280,720 2 picker
log "done, $N snaps"
