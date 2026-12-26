#!/bin/bash
# before.apk is main, after.apk this branch, upload.apk with icons sent to the GPU ahead, ahead.apk with the next page built at rest (only to compare).
set -euo pipefail
ROOT=$PWD; mkdir -p apks
one() { # one <name> <dir>
    (cd "$2" && rm -rf build && bash build.sh >/dev/null && cp build/broady.apk "$ROOT/apks/$1.apk"); }
copy() { rm -rf "$RUNNER_TEMP/$1"; mkdir "$RUNNER_TEMP/$1"; git archive "$2" | tar x -C "$RUNNER_TEMP/$1"; }
copy before origin/main; copy after HEAD; copy upload HEAD; copy ahead HEAD
python3 - "$RUNNER_TEMP" <<'P'
import sys
t=sys.argv[1]; J="/src/io/github/eatheun/broady/"
def sub(f,a,b):
    s=open(f).read(); assert s.count(a)==1,(f,a); open(f,"w").write(s.replace(a,b))
for v in ("upload","ahead"):
    sub(t+"/"+v+J+"core/AppIcon.java","if (wanted) pixels();","if (wanted) { Bitmap b = pixels(); if (b != null) b.prepareToDraw(); }")
g=t+"/ahead"+J+"cards/AppGrid.java"
sub(g,"withEndAction(() -> keep(page - 1, page + 1))","withEndAction(() -> { keep(page - 1, page + 1); buildPage(page + 1); })")
P
for v in before after upload ahead; do one $v "$RUNNER_TEMP/$v" & done; wait
ls -l apks
[ "$(ls apks | wc -l)" = 4 ]
