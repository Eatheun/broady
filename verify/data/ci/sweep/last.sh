#!/bin/bash
. ci/sweep/lib.sh
python3 -c "print('['*16000,end='')" > "$T/deep"
say "a deep file in layouts/, the first-run card up, which holds the layout picker"
for k in 1 2; do clean; pref firstrun ''; sh_ mkdir -p $FILES/layouts; adb push "$T/deep" $FILES/layouts/deep.json >/dev/null; mark; start 9; shot first-run-deep-$k; say " try $k: Home drawn $(since Broady:I '*:S' | grep -c 'Home drawn'), crash: $(crashes)"; done
say "the same file, the Layout page of Settings"
for k in 1 2; do clean; sh_ mkdir -p $FILES/layouts; adb push "$T/deep" $FILES/layouts/deep.json >/dev/null; start 7; mark; python3 ci/tapbytext.py Settings --exact; sleep 3; python3 ci/tapbytext.py Layout --exact; sleep 2; python3 ci/tapbytext.py Solid --exact; sleep 5; shot layout-page-deep-$k; say " try $k: crash: $(crashes)"; done
# Stopped only once the card has loaded, as a stop during loading counts as a crash (docs/CUSTOM_CARDS.md).
LAY='{"format":2,"shell":{"edge":"top","items":["home","apps","settings","clock"]},"backdrop":"plain","home":[{"card":"media","col":1,"row":1,"cols":6,"rows":6},{"card":"custom:hello","col":7,"row":1,"cols":6,"rows":6}]}'
clean; printf %s "$LAY" > "$T/lay"; sh_ mkdir -p $FILES/cards; adb push examples/cards/hello $FILES/cards/ >/dev/null; adb push "$T/lay" $FILES/layout.json >/dev/null
for mb in 0 50 200; do [ $mb = 0 ] || sh_ dd if=/dev/urandom of=$FILES/cards/hello/video.bin bs=1048576 count=$mb >/dev/null; start 25; python3 ci/tapbytext.py "is not allowed yet" >/dev/null 2>&1; sleep 2; python3 ci/tapbytext.py Allow --exact >/dev/null 2>&1; sleep 15; shot card-$mb; stop
    for k in 1 2 3; do sh_ 'sync; echo 3 > /proc/sys/vm/drop_caches'; mark; start 20; p=$(pid); say "card folder with $mb MB more, cold start $k: $(drawn), $(ticks "$p") CPU ticks in 20 s"; stop; done; shot card-$mb-after
    say " private copy: $(sh_ du -sh $D/files/card-snapshots | awk '{print $1}')"; done
bash ci/sweep/apps/build.sh 300 1 "$T/a1.apk"; adb install "$T/a1.apk"; sleep 5
for k in 1 2 3; do clean; start 25; mark; sh_ am start -n com.android.settings/.Settings >/dev/null; sleep 4; say "300 apps more, hidden $k: $(since Broady:I '*:S' | grep -o 'hidden: let go of.*' | head -1)"; done
say done
