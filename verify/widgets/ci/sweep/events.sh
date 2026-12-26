#!/bin/bash
# What the widgets do as things change, from log lines added to a traced build. Each event is made 3 times.
. "$(dirname "$(readlink -f "$0")")/lib.sh"
boot "$ROOT/build/traced.apk"
ev() { # ev <name> <seconds> <command...>
    local n=$1 s=$2; shift 2; mark_log; "$@"; sleep "$s"
    echo "#### $n" >> "$OUT/events.txt"; since_mark Sweep:I Probe:I ActivityTaskManager:I | grep -vE "beginning of|Fully drawn" | cut -c7-18,31- >> "$OUT/events.txt"
}
windows() { sh_ dumpsys window windows | grep -c "Window #.* $PKG/" ; }
three() { local n=$1 s=$2 k; shift 2; for k in 1 2 3; do ev "$n #$k" "$s" "$@"; done; }
sh_ settings put secure location_mode 3
ui layout=solid theme=light lang=en speedUnit=kmh; fix 0 2000; open_
log music
ev "first session appears" 3 media --es title "Track 1" --es artist "Test Artist" --es art plain --ez like true
NEXT=$(at Next); PLAY=$(at Pause); echo "next $NEXT play $PLAY"
three "next tapped" 3 touch_ tap $NEXT 1 0 60
three "pause tapped" 3 touch_ tap $PLAY 1 0 60
media --es title "Track" --es artist "Test Artist"; sleep 2
three "pause double tapped, 100 ms apart" 3 touch_ tap $PLAY 2 100 40
media --es title "Track" --es artist "Test Artist" --el lag 400; sleep 2
three "pause double tapped, slow player" 4 touch_ tap $PLAY 2 100 40
media --es title "Track" --es artist "Test Artist"; sleep 2
three "next tapped 5 times" 4 touch_ tap $NEXT 5 60 40
ev "steady playing, 10 s" 10 true
ev "paused, 10 s" 10 media --es title "Track" --es artist "Test Artist" --ei state 2
log "two players"
player --es op release; sleep 1
for k in 1 2 3; do
    media --es s b --es title "B" --es artist "b" --ei state 2; media --es s a --es title "A" --es artist "a"; sleep 2
    ev "A pauses #$k" 2 media --es s a --es title "A" --es artist "a" --ei state 2
    ev "B plays, both listed #$k" 3 media --es s b --es title "B" --es artist "b"
    snap two-$k-b-playing
    ev "A plays too #$k" 2 media --es s a --es title "A" --es artist "a"
    snap two-$k-both-playing
    ev "A released #$k" 2 player --es op release --es s a
    snap two-$k-a-gone; player --es op release; sleep 1
done
media --es title "Track" --es artist "Test Artist"
log navigation
three "10 posts of the same text" 12 nav --es title "300 m" --es text "Turn left" --es sub "12 min · 8.4 km · ETA 09:12" --ei count 10
three "same text, other arrow" 2 nav --es title "300 m" --es text "Turn left" --es sub "12 min · 8.4 km · ETA 09:12" --es icon left
nav --es title "300 m" --es text "Turn left"; sleep 2
three "10 posts counting down" 12 nav --ez countdown true --es text "Turn left" --es sub "12 min · 8.4 km · ETA 09:12" --ei count 10
ev "second navigation app notice, then gone" 3 nav --ei id 2 --es title "50 m" --es text "Second"
ev "second gone" 3 say_to net.osmand --es op navcancel --ei id 2
ev "navigation ends" 3 say_to net.osmand --es op navcancel --ei id 1
log hidden
adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 4
three "hidden: 10 posts counting down" 12 nav --ez countdown true --es text "Turn left" --ei count 10
three "hidden: track skipped" 3 player --es op skip
ev "hidden: clock minute" 65 true
say_to net.osmand --es op navcancel --ei id 1
open_ 4
log speed
three "fixes at 100 km/h stop" 12 fix 100 4000
fix 100 60000; sleep 2; ev "network fix while GPS runs" 4 true; say_to com.example.player --es op fixoff
three "a fix without a speed" 5 fix -1 1000
log clock
three "time set" 3 sh_ date 010112002027.00
for z in Asia/Tokyo Etc/UTC Europe/London; do ev "zone $z" 3 sh_ service call alarm 3 s16 $z; done
ev "over midnight" 15 sh_ date 010123592027.50
log "levels, Dock"
ui layout=dock theme=light lang=en speedUnit=kmh; adb shell media volume --stream 3 --set 5 >/dev/null; open_
UP=$(at "Volume up"); VOL=$(at Volume); BRI=$(at Brightness); echo "up $UP vol $VOL bri $BRI"
for k in 1 2 3; do
    adb shell media volume --stream 3 --set 5 >/dev/null; sleep 1
    ev "volume up tapped 6 times #$k" 3 touch_ tap $UP 6 70 30
    adb shell media volume --stream 3 --get 2>&1 | grep "volume is" >> "$OUT/events.txt"
done
for gap in 20 60 120 200 400; do for k in 1 2 3; do
    ev "volume button double tapped, $gap ms #$k" 2 touch_ tap $VOL 2 $gap 40
    echo "Broady windows: $(windows)" >> "$OUT/events.txt"; adb exec-out screencap -p > "$OUT/double-$gap-$k.png"
    adb shell input keyevent 4; sleep 1; w=$(windows); echo "after one Back: $w" >> "$OUT/events.txt"
    [ "$w" -le 1 ] || adb shell input keyevent 4; sleep 1
done; done
for k in 1 2 3; do
    adb shell media volume --stream 3 --set 7 >/dev/null; press Volume --exact; sleep 2
    ev "volume dragged up a quarter #$k" 2 touch_ drag 640 340 640 260 600 150; snap drag-vol-$k
    ev "volume tapped #$k" 2 touch_ tap 640 200 1 0 60; adb shell input keyevent 4; sleep 1
    adb shell settings put system screen_brightness 100; press Brightness --exact; sleep 2
    ev "brightness dragged to the end #$k" 2 touch_ drag 640 340 640 690 600 150; snap drag-bri-$k
    adb shell settings get system screen_brightness >> "$OUT/events.txt"
    ev "brightness tapped at the bottom #$k" 2 touch_ tap 640 495 1 0 60; snap drag-bri-tap-$k; adb shell input keyevent 4; sleep 1
done
log "quick taps on cards"
CARD=$(at Play || at Pause); read -r px py <<<"$CARD"
for k in 1 2 3; do ev "player card double tapped #$k" 4 touch_ tap $((px + 20)) $((py - 120)) 2 90 40; open_ 3; done
ui layout=solid theme=light lang=en; open_; F=$(at "Fold shortcuts")
three "fold tapped 5 times" 2 touch_ tap $F 5 60 40; snap fold-after
log "done"
