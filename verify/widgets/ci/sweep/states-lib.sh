# The music, navigation and speed widgets in every state, in pictures and texts.
. "$CI_SWEEP/lib.sh"
NOTEXT=1
boot "$ROOT/build/plain.apk"
LONG="Symphony No. 9 in D minor, Op. 125 Choral: IV. Presto - Allegro assai (Live, Remastered Deluxe Edition)"
ARTIST="The Example Philharmonic Orchestra and Chorus with a Very Long List of Guests"
MIX=$'\U0001F697\U0001F3B5 \u8fd9\u662f\u4e2d\u6587 \u0e40\u0e1e\u0e25\u0e07 \u0939\u093f\u0928\u094d\u0926\u0940'
ARAB=$'\u0623\u063a\u0646\u064a\u0629 \u0637\u0648\u064a\u0644\u0629 (Live)'

music() { # music <prefix> [short]
    local p=$1
    player --es op release; sleep 1; snap $p-01-nosession
    media --es title "Long Drive Home" --es artist "Test Artist" --es art plain --ez like true; sleep 1; snap $p-02-playing
    media --es title "$LONG" --es artist "$ARTIST" --es art plain --ez like true; sleep 1; snap $p-03-long-like
    media --es title "$LONG" --es artist "$ARTIST"; sleep 1; snap $p-04-long-noart
    media --es title "$MIX" --es artist "$ARAB" --es art wide; sleep 1; snap $p-05-scripts-wide
    media --es title "A" --es artist "B" --es art tiny; sleep 1; snap $p-06-short-tiny
    media --es title " " --es artist " " --es art clear; sleep 1; snap $p-07-blank-clear
    media --ez nometa true; sleep 1; snap $p-08-nometa
    media --es title "Live Radio" --es artist "Example FM" --el dur -1; sleep 1; snap $p-09-live
    media --es title "Audio book" --es artist "Reader" --el dur 36000000 --el pos 35998000 --es art plain; sleep 1; snap $p-10-tenhours
    media --es title "Past the end" --es artist "X" --el dur 60000 --el pos 90000; sleep 1; snap $p-11-pastend
    media --es title "Huge art" --es artist "X" --es art huge --ez like true; sleep 3; snap $p-12-hugeart
    media --es title $'Two\nlines' --es artist $'By\tme' ; sleep 1; snap $p-13-newline
    [ "${2:-}" = short ] && return
    media --es title "Paused track" --es artist "X" --es art plain --ei state 2; sleep 1; snap $p-14-paused
    media --es title "Skipping track" --es artist "X" --es art plain --ei state 10; sleep 1; snap $p-15-skipping
    media --es title "Buffering track" --es artist "X" --es art plain --ei state 6; sleep 1; snap $p-16-buffering
    media --es title "Forward track" --es artist "X" --es art plain --ei state 4; sleep 3; snap $p-17-forward
    media --es title "Error track" --es artist "X" --ei state 7; sleep 1; snap $p-18-error
    media --es title "Stopped track" --es artist "X" --ei state 1; sleep 1; snap $p-19-stopped
    media --es title "No state" --es artist "X" --ez nostate true; sleep 1; snap $p-20-nostate
}
navs() { # navs <prefix>
    local p=$1
    say_to net.osmand --es op navcancel --ei id 1; sleep 1; snap $p-01-none
    nav --es title "300 m" --es text "Turn right onto Example Street" --es sub "12 min · 8.4 km · ETA 09:12"; sleep 1; snap $p-02-normal
    nav --es title "300 m" --es text "At the roundabout take the third exit onto Jalan Jenderal Example Boulevard towards the North Interchange" --es sub "1 hr 42 min · 128.4 km · ETA 11:59 PM"; sleep 1; snap $p-03-long
    nav --es title "Turn right onto Jalan Jenderal Example" --es sub "12 min · 8.4 km · ETA 09:12"; sleep 1; snap $p-04-titleonly
    nav --es title "Turn right onto Example Street" --es text "in 300 m"; sleep 1; snap $p-05-in300
    nav --es title "1.234,5 km" --es text "Straight on"; sleep 1; snap $p-06-far
    nav --es title "300 m" --es text "Turn left"; sleep 1; snap $p-07-nofooter
    nav --es title "300 m" --es text "Turn left" --es sub "Arrive 10:42 PM - 1 hr 12 min - 128.4 km - via Example Highway"; sleep 1; snap $p-08-dashes
    nav --es title $'300\u00a0m' --es text $'\u0627\u0646\u0639\u0637\u0641 \u064a\u0645\u064a\u0646\u0627 \u8fd9\u662f\u4e2d\u6587 \U0001F697' --es sub $'12\u00a0min \u00b7 8.4\u00a0km \u00b7 09:12'; sleep 1; snap $p-09-scripts
    nav --es title "300 m" --es text "Solid icon" --es icon solid; sleep 1; snap $p-10-solidicon
    nav --es title "300 m" --es text "No icon" --es icon none; sleep 1; snap $p-11-noicon
    nav --es title "Downloading Example Region" --es text "45% of 210 MB" --es cat none; sleep 1; snap $p-12-download
    nav --es title "Example Maps is running" --es text "Tap to open" --es cat service --es icon none; sleep 1; snap $p-13-running
    nav --es title "300 feet" --es text "Turn left"; sleep 1; snap $p-14-feet
    nav --es title "Turn left" --es text $'300\u00a0m' ; sleep 1; snap $p-15-swapnbsp
    nav --es title "300 m" --es text "Same words" --es icon right; sleep 2; nav --es title "300 m" --es text "Same words" --es icon left; sleep 1; snap $p-16-newicon
    nav --es title "300 m" --es text "Other words" --es icon left; sleep 1; snap $p-17-newicon-newwords
    say_to net.osmand --es op navcancel --ei id 1; sleep 1
}
speeds() { # speeds <prefix>
    local p=$1 s
    for s in 0 9 10 99 100 188 250; do fix $s 20000; sleep 3; snap $p-$(printf %03d $s); done
    fix 100 1000; sleep 1; adb exec-out screencap -p > "$OUT/$p-stale-0s.png"; sleep 8; snap $p-stale-8s
    say_to com.example.player --es op fixoff
}

