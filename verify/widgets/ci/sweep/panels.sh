#!/bin/bash
# The clock, weather, level, shortcuts and link widgets in every state.
. "$(dirname "$(readlink -f "$0")")/lib.sh"
boot "$ROOT/build/plain.apk"
ALL='{"format":2,"name":"Every widget","shell":{"edge":"top","items":["home","apps","settings","clock","weather","volume","brightness","volume-down","volume-up","links"]},"backdrop":"map","home":[{"card":"clock","col":1,"row":1,"cols":5,"rows":4},{"card":"volume","col":6,"row":1,"cols":4,"rows":2},{"card":"brightness","col":6,"row":3,"cols":4,"rows":2},{"card":"turn","col":10,"row":1,"cols":3,"rows":2},{"card":"speed","col":10,"row":3,"cols":3,"rows":2}]}'
TODAY=$(sh_ date +%m%d)
clock() { sh_ date "$1" >/dev/null; sleep 2; }
zone() { sh_ service call alarm 3 s16 "$1" >/dev/null; sleep 2; }
h24() { sh_ settings put system time_12_24 "$1"; adb shell am broadcast -a android.intent.action.TIME_SET --ei android.intent.extra.TIME_PREF_24_HOUR_FORMAT $([ "$1" = 24 ] && echo 1 || echo 0) >/dev/null; sleep 2; }
weather() { # weather <city or -> <temp> <code> <day> <age in minutes>
    local x= now; now=$(sh_ date +%s)
    [ "$1" = - ] || x="<string name=\"city\">$1</string>"
    x+="<int name=\"temp\" value=\"$2\" /><int name=\"code\" value=\"$3\" /><boolean name=\"day\" value=\"$4\" /><long name=\"at\" value=\"$(((now - $5 * 60) * 1000))\" />"
    x+="<long name=\"lat\" value=\"4607182418800017408\" /><long name=\"lon\" value=\"4626322717216342016\" />"
    put_prefs weather "$x"; open_ 6
}
clocks() { # clocks <prefix>
    clock 093023592026.50; snap $1-01-2359; sleep 14; snap $1-02-midnight
    h24 24; snap $1-03-24h; clock 093009592026.55; sleep 8; snap $1-04-ten
    h24 12; clock 112312592026.00; snap $1-05-1259
    zone Asia/Tokyo; snap $1-06-tokyo; zone Etc/UTC; snap $1-07-utc
    clock 010100002027.00; snap $1-08-newyear; clock 022900002028.00; snap $1-09-leap
}
sheets() { sheet sheet-$1 0,0,1280,720 3 "$1-"; }
own_layout "$ALL"
sh_ settings put secure location_mode 0
log clock; ui theme=light lang=en speedUnit=kmh; zone Etc/UTC; h24 12; open_; snap all-first; clocks clock
log "clock, Indonesian, large"; ui theme=dark lang=in speedUnit=kmh textSize=large; open_; clocks clockin; h24 12
log weather; ui theme=light lang=en speedUnit=kmh
weather "Example City" 21 0 true 5; snap w-01-clear-day
weather "Example City" 21 0 false 5; snap w-02-clear-night
weather "Example City" -18 75 true 5; snap w-03-snow
weather "Example City" 48 2 true 5; snap w-04-partly
weather "Saint Example-upon-the-Very-Long-River" 0 65 true 5; snap w-05-longcity
weather - 9 3 true 5; snap w-06-nocity
weather "Example City" 21 45 true 5; snap w-07-fog
weather "Example City" 21 95 true 5; snap w-08-storm
weather "Example City" 21 0 true 43200; snap w-09-thirtydaysold
weather $'\u6771\u4eac\u90fd \U0001F327' 21 51 true 5; snap w-10-script
log "location"; sh_ pm clear $PKG >/dev/null; sleep 2; access on; open_ 8; put_prefs firstrun '<boolean name="done" value="true" />'; own_layout "$ALL"; ui theme=light lang=en
adb shell pm revoke $PKG android.permission.ACCESS_FINE_LOCATION; adb shell pm revoke $PKG android.permission.ACCESS_COARSE_LOCATION
open_; snap loc-01-notallowed
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION; sleep 5; snap loc-02-granted-5s
sleep 65; snap loc-03-granted-70s; press Settings --exact; sleep 3; press Home --exact; sleep 3; snap loc-04-back
log levels; ui theme=light lang=en speedUnit=kmh; open_
vol() { adb shell media volume --stream 3 --set $1 >/dev/null 2>&1; sleep 1; }
bri() { adb shell settings put system screen_brightness $1; sleep 1; }
adb shell settings put system screen_brightness_mode 0
for v in 0 1 7 15; do vol $v; snap lev-vol-$v; done
for b in 0 1 5 128 255; do bri $b; snap lev-bri-$b; done
dlg() { press "$1" --exact; sleep 2; }
for v in 0 7 15; do vol $v; dlg Volume; snap dlg-vol-$v; adb shell input keyevent 4; sleep 1; done
for b in 0 128 255; do bri $b; dlg Brightness; snap dlg-bri-$b; adb shell input keyevent 4; sleep 1; done
log "dialog drags"
bri 128; dlg Brightness; touch_ drag 640 340 640 640 600 200; sleep 2; snap dlg-bri-dragged-to-bottom
touch_ tap 640 490 1 100 60; sleep 1; snap dlg-bri-tap-at-bottom; adb shell settings get system screen_brightness > "$OUT/bri-after-bottom.txt"; adb shell input keyevent 4; sleep 1; snap dlg-bri-closed
vol 7; dlg Volume; touch_ drag 640 340 640 325 300 200; sleep 2; snap dlg-vol-dragged-a-bit; adb shell input keyevent 4; sleep 1; snap dlg-vol-closed
vol 7; dlg Volume; vol 12; snap dlg-vol-outside; adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME -n "$ACT" >/dev/null; sleep 2; snap dlg-home-pressed
adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 3; open_ 3; snap dlg-back-from-app; adb shell input keyevent 4
log "slider cards"
S=$(python3 "$CI/sweep/texts.py" | grep "D='Volume'" | tail -1); echo "volume slider: $S"
vol 7; read -r x1 y1 x2 y2 <<<"$(sed 's/^(\([^)]*\)).*/\1/; s/,//g' <<<"$S")"
touch_ drag $(((x1+x2)/2)) $(((y1+y2)/2)) $((x1-60)) $(((y1+y2)/2)) 500 100; sleep 1; snap sl-vol-low
touch_ drag $((x1+30)) $(((y1+y2)/2)) $((x1+43)) $(((y1+y2)/2)) 500 100; sleep 1; snap sl-vol-half-step; adb shell media volume --stream 3 --get > "$OUT/vol-half-step.txt" 2>&1
S=$(python3 "$CI/sweep/texts.py" | grep "D='Brightness'" | tail -1)
bri 128; read -r x1 y1 x2 y2 <<<"$(sed 's/^(\([^)]*\)).*/\1/; s/,//g' <<<"$S")"
touch_ drag $(((x1+x2)/2)) $(((y1+y2)/2)) $((x1-60)) $(((y1+y2)/2)) 500 100; sleep 1; snap sl-bri-low
bri 128
log links; sh_ svc wifi disable; sleep 5; snap links-wifi-off; sh_ svc wifi enable; sleep 12; snap links-wifi-on; sh_ svc bluetooth disable; sleep 5; snap links-bt-off; sh_ svc bluetooth enable; sleep 5; snap links-bt-on
log "large text, dark, every widget"; ui theme=dark lang=en textSize=large speedUnit=mph; vol 15; bri 255; open_; fix 188 8000; nav --es title "300 m" --es text "Turn right onto Example Street" --es sub "12 min · 8.4 km · ETA 09:12"; sleep 2; snap all-large-full
dlg Volume; snap dlg-large; adb shell input keyevent 4
sh_ settings put secure location_mode 0
log shortcuts; no_layout; ui layout=solid theme=light lang=en
P=com.example.player/net.osmand.Face; M=net.osmand/net.osmand.Face
short() { local x= i=0 v; for v in "$@"; do x+="<string name=\"s$i\">$v</string>"; i=$((i+1)); done; put_prefs shortcuts "$x"; open_ 6; }
python3 "$CI/tapbytext.py" "All Apps" --exact --where >/dev/null 2>&1
short "" "" "" "" "" ""; snap sc-01-empty
short "$P" "$M" "com.android.settings/com.android.settings.Settings" "com.gone/com.gone.Main" "" ""; snap sc-02-longnames
press Edit --exact; sleep 1; snap sc-03-editing; press Done --exact; sleep 1
press "Fold shortcuts" --exact; sleep 1; snap sc-04-folded; press "Unfold shortcuts" --exact; sleep 1
press Edit --exact; press "Fold shortcuts" --exact; sleep 1; snap sc-05-editing-folded; press Done --exact; press "Unfold shortcuts" --exact; sleep 1
press "Example Maps" --exact; sleep 3; open_ 3
press Edit --exact; sleep 1; press "Example Maps" --exact; sleep 2; snap sc-06-picker; adb shell input keyevent 4; sleep 1; snap sc-07-after-cancel; press Done --exact
adb uninstall com.example.player >/dev/null; sleep 5; snap sc-08-uninstalled
size 1024 600; ui layout=solid theme=dark lang=en textSize=large; open_; snap sc-09-small-large
sheet sheet-clock 0,0,1280,560 3 clock-; sheet sheet-clockin 0,0,1280,560 3 clockin-
sheet sheet-weather 0,0,1280,560 3 w-0 w-1; sheet sheet-loc 0,0,1280,560 2 loc-
sheet sheet-lev 0,0,1280,560 3 lev-; sheet sheet-dlg 440,0,400,720 6 dlg-; sheet sheet-sl 0,0,1280,560 2 sl- links-
sheet sheet-sc 860,380,420,340 4 sc-0
log "done, $N snaps"
