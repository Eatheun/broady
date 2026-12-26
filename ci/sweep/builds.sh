#!/bin/bash
# before.apk is main, after.apk this branch, upload.apk with icons sent to the GPU ahead, ahead.apk with the next page built at rest (only to compare).
set -euo pipefail
ROOT=$PWD; mkdir -p apks
one() { # one <name> <dir>
    (cd "$2" && rm -rf build && bash build.sh >/dev/null && cp build/broady.apk "$ROOT/apks/$1.apk"); }
copy() { rm -rf "$RUNNER_TEMP/$1"; mkdir "$RUNNER_TEMP/$1"; git archive "$2" | tar x -C "$RUNNER_TEMP/$1"; }
copy before origin/main; copy after HEAD; copy whole HEAD
python3 - "$RUNNER_TEMP" <<'P'
import sys
t=sys.argv[1]; J="/src/io/github/eatheun/broady/"
def sub(f,a,b):
    s=open(f).read(); assert s.count(a)==1,(f,a); open(f,"w").write(s.replace(a,b))
g=t+"/whole"+J+"cards/AppGrid.java"
s=open(g).read()
s=s.replace("strip.animate().cancel();","stop();").replace("strip.setTranslationX(tx * dir);","strip.setTranslationX(Math.round(tx * dir));")
i=s.index("        strip.animate().translationX(rest())"); j=s.index(".start();",i)+len(".start();")
s=s[:i]+"""        stop();
        final android.animation.ValueAnimator v = android.animation.ValueAnimator.ofFloat(strip.getTranslationX(), rest());
        slide = v;
        v.setDuration(Ui.reduceMotion ? 0 : 220);
        v.setInterpolator(new DecelerateInterpolator());
        v.addUpdateListener(x -> {
            if (slide != v) return;
            strip.setTranslationX(Math.round((float) x.getAnimatedValue()));
            if (x.getAnimatedFraction() == 1f) { slide = null; post(() -> keep(page - 1, page + 1)); }
        });
        v.start();"""+s[j:]
s=s.replace("    private void snap(int target) {","""    private android.animation.ValueAnimator slide;
    private void stop() { android.animation.ValueAnimator v = slide; slide = null; if (v != null) v.cancel(); }
    private void snap(int target) {""")
open(g,"w").write(s)
P
for v in before after whole; do one $v "$RUNNER_TEMP/$v" & done; wait
ls -l apks
[ "$(ls apks | wc -l)" = 3 ]
