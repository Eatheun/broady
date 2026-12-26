#!/bin/bash
# The builds of one job, on a checkout with the job's scripts copied over it. Use: verify/build.sh <kind> <run words>
# BT and JAR say where Android's build tools are.
set -euo pipefail
cd "$(dirname "$0")/.."; ROOT=$PWD
BEFORE=bda8546  # the last build before the fixes this branch checks
rtl() { mkdir -p res/values-ar-rXB; sed 's|\(name="language_name">\)[^<]*|\1ar-XB|' res/values/strings.xml > res/values-ar-rXB/strings.xml; }
sim() { bash ci/simapp/build.sh; }
before() { # before <apk>: that build, signed with the same key
    local d; d=$(mktemp -d); git archive $BEFORE | tar x -C "$d"; cp -R .keys "$d/"; bash "$d/build.sh"; cp "$d/build/broady.apk" "$1"; rm -rf "$d"; }
case $1 in
    plain) bash build.sh; sim ;;
    debug) BROADY_DEBUG=1 bash build.sh; sim ;;
    cards) rtl; BROADY_DEBUG=1 bash build.sh; cp build/broady.apk lab/app.apk; sim ;;
    widgets) bash ci/sweep/build.sh
        T=$(mktemp -d); git archive HEAD | tar x -C "$T"; python3 ci/sweep/trace.py "$T"; bash "$T/build.sh"; bash build.sh
        cp build/broady.apk build/plain.apk; cp "$T/build/broady.apk" build/traced.apk ;;
    paging) rtl; python3 ci/sweep/patch.py "$PWD"; bash build.sh
        python3 ci/sweep/make.py sweep-apps ;;
    apps) mkdir -p before; git archive $BEFORE | tar x -C before; bash ci/sweep/builds.sh "$2 $3" ;;
    ab) sim; mkdir -p v; bash build.sh; cp build/broady.apk v/all.apk; before "$ROOT/v/base.apk"; 
        # The same code without the one picture that Settings scrolls as.
        T=$(mktemp -d); git archive HEAD | tar x -C "$T"; cp -R .keys "$T/"; sed -i 's/layer(LAYER_TYPE_HARDWARE);/layer(LAYER_TYPE_NONE);/' "$T/src/io/github/eatheun/broady/SettingsScreen.java"
        grep -c 'layer(LAYER_TYPE_NONE)' "$T/src/io/github/eatheun/broady/SettingsScreen.java"; bash "$T/build.sh"; cp "$T/build/broady.apk" v/flat.apk
        cp v/all.apk build/broady.apk; ls -l v ;;
    look) rtl; F=debug/io/github/eatheun/broady/ui/HomeSizeCheck.java
        sed -i '/static void watch(/a\        LookDump.start(home.getContext());' $F; grep -q LookDump $F
        BROADY_DEBUG=1 bash build.sh; sim ;;
    net|proof) mkdir -p net-out srv; bash "ci/$([ "$1" = net ] && echo sweep || echo proof)/prepare.sh" "$PWD/srv"; BROADY_DEBUG=1 bash build.sh ;;
    *) echo "no such kind: $1" >&2; exit 1 ;;
esac
