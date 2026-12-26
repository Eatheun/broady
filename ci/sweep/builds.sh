#!/bin/bash
# before.apk is main, after.apk this branch, upload.apk with icons sent to the GPU ahead, ahead.apk with the next page built at rest (only to compare).
set -euo pipefail
ROOT=$PWD; mkdir -p apks
one() { # one <name> <dir>
    (cd "$2" && rm -rf build && bash build.sh >/dev/null && cp build/broady.apk "$ROOT/apks/$1.apk"); }
copy() { rm -rf "$RUNNER_TEMP/$1"; mkdir "$RUNNER_TEMP/$1"; git archive "$2" | tar x -C "$RUNNER_TEMP/$1"; }
copy before 1f1b39abce774526c8e670fd878e012b559dcb91; copy control 1f1b39abce774526c8e670fd878e012b559dcb91; copy after fef11260452c45a6078777da76aac44814c20f79
for v in before control after; do one $v "$RUNNER_TEMP/$v" & done; wait
ls -l apks
[ "$(ls apks | wc -l)" = 3 ]
