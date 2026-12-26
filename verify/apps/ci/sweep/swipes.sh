#!/bin/bash
# With <n> more apps and Android's animations on: the frames of a swipe to a page not seen yet, back, and there again,
# before and after in turn in one boot. The first round only warms up.
. "$(dirname "$0")/lib.sh"; N=$1
device; install_broady; set_ui advanced=false lang=en; retry adb install -r "$SWEEP/bare/apps$N/bare.apk" >/dev/null; sleep 6
one() { # one <label> <from x> <to x>
    adb shell dumpsys gfxinfo $PKG reset >/dev/null; adb shell input swipe $2 400 $3 400 200; sleep 1.2
    adb shell dumpsys gfxinfo $PKG framestats | tr -d '\r' | python3 -c "
import re,sys
t=sys.stdin.read(); g=lambda k:(re.search(k+r': (\d+)',t) or [0,'-1'])[1]; ms=[]
for r in t.splitlines():
    c=r.split(',')
    if len(c)>13 and c[0]=='0' and c[1].isdigit(): ms.append((int(c[13])-int(c[1]))/1e6)
print('$1 frames',g('Total frames rendered'),'late',g('Janky frames'),'p50',g('50th percentile'),'p90',g('90th percentile'),'worst',*[round(x) for x in sorted(ms)[-3:]])" | tee -a "$OUT/swipes.txt"; }
for r in $(seq 0 8); do o="before after"; [ $((r % 2)) = 0 ] || o="after before"
    for b in $o; do swap_build $b; ready; fresh; sleep 8; A=$(at "$(label nav_apps)")
        # shellcheck disable=SC2086
        adb shell input tap $A; sleep 3; one "$b $r new" 1000 400; one "$b $r back" 400 1000; one "$b $r again" 1000 400; one "$b $r back2" 400 1000; done; done
echo "swipes: done"
