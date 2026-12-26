#!/bin/bash
. ci/sweep/lib.sh
deep() { python3 -c "print('['*$1,end='')" > "$T/deep"; }
# Each damaged file, twice from a clean state: what the start did, and whether Home came.
try() { # try <name> <file in Broady's folder> <local file>
    for k in 1 2; do clean; mark; sh_ mkdir -p "$(dirname "$FILES/$2")" >/dev/null; adb push "$3" "$FILES/$2" >/dev/null; start 7
        say "$1, try $k: Home drawn $(since Broady:I '*:S' | grep -c 'Home drawn') times; crash: $(crashes)"; done; shot "$4"; }
for n in 500 1000 2000 4000 16000; do deep $n; try "layout.json nested $n" layout.json "$T/deep" "deep-layout-$n"; done
deep 100000; try "tiles.json nested 100000" tiles.json "$T/deep" deep-tiles
say "crash loop: starts until recovery"; clean; deep 16000; adb push "$T/deep" $FILES/layout.json >/dev/null
for k in 1 2 3 4 5; do mark; start 5; say " start $k: drawn $(since Broady:I '*:S' | grep -c 'Home drawn'), crash: $(crashes) $(since Broady:W '*:S' | grep -o 'recovery mode on.*' | head -1)"; stop; done
say "a deep file in layouts/ and the Layout page"; for k in 1 2; do clean; sh_ mkdir -p $FILES/layouts; adb push "$T/deep" $FILES/layouts/deep.json >/dev/null; start 7; mark; python3 ci/tapbytext.py Settings --exact >/dev/null; sleep 3; python3 ci/tapbytext.py Layout >/dev/null; sleep 5; say " try $k: crash: $(crashes)"; done
# Oversized files.
say "theme.css of 300 MB"; for k in 1 2; do clean; sh_ dd if=/dev/zero of=$FILES/theme.css bs=1048576 count=300 >/dev/null; mark; start 15; say " try $k: drawn $(since Broady:I '*:S' | grep -c 'Home drawn'), crash: $(crashes)"; done; sh_ rm $FILES/theme.css
LAY='{"format":2,"shell":{"edge":"top","items":["home","apps","settings","clock"]},"backdrop":"plain","home":[{"card":"media","col":1,"row":1,"cols":6,"rows":6},{"card":"custom:hello","col":7,"row":1,"cols":6,"rows":6}]}'
clean; printf %s "$LAY" > "$T/lay"; sh_ mkdir -p $FILES/cards; adb push examples/cards/hello $FILES/cards/ >/dev/null; adb push "$T/lay" $FILES/layout.json >/dev/null; start 12; shot card-small
for mb in 0 50 200; do [ $mb = 0 ] || sh_ dd if=/dev/urandom of=$FILES/cards/hello/video.bin bs=1048576 count=$mb >/dev/null; start 25; python3 ci/tapbytext.py "is not allowed yet" >/dev/null 2>&1; sleep 2; python3 ci/tapbytext.py Allow --exact >/dev/null 2>&1; sleep 5; shot card-$mb; stop
    for k in 1 2 3; do stop; sh_ 'sync; echo 3 > /proc/sys/vm/drop_caches'; mark; start 1; say "card folder with $mb MB more, cold start $k: $(drawn)"; done
    say " private copy: $(sh_ du -sh $D/files/card-snapshots | awk '{print $1}')"; done
python3 - "$T/p" <<'P'
import sys; open(sys.argv[1],"w").write('{"format":2,"shell":{"edge":"start","items":["home","apps","settings"]},"backdrop":"map","panels":[' + ",".join(['{"col":1,"row":1,"cols":12,"rows":6}']*420) + '],"home":[{"card":"clock","col":1,"row":1,"cols":6,"rows":4}]}')
P
try "420 full-screen panels" layout.json "$T/p" panels
# A saved game with an extra layer above a hole: tube 1 is poured into tube 6.
say "damaged Liquid Tubes game"; for k in 1 2; do clean; pref arcade '<string name="tubes.kept">3,3111332022010032.....011</string><int name="tubes.value" value="3" />'; start 6; mark; python3 ci/tapbytext.py Arcade --exact >/dev/null; sleep 3; python3 ci/tapbytext.py "Liquid Tubes" >/dev/null; sleep 4; shot tubes-damaged
    for f in 0 1 2 3; do for t in 5 4; do for c in $f $t; do sh_ input tap $((410 + c * 145)) 420; sleep 0.4; done; done; done; sleep 1; shot tubes-after-$k; say " try $k: crash: $(crashes)"; done
say done
