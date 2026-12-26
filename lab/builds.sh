#!/bin/bash
# Scratch, never merged. The APKs: the change, main, and the change without the layer while Settings scrolls.
set -euo pipefail
OUT=$PWD/pack; mkdir -p "$OUT"
build() { # build <folder> <name>
    (cd "$1" && bash build.sh >/dev/null) && cp "$1/build/broady.apk" "$OUT/$2.apk"
    mkdir -p "$1/res/values-ar-rXB"
    sed 's|\(name="language_name">\)[^<]*|\1ar-XB|' "$1/res/values/strings.xml" > "$1/res/values-ar-rXB/strings.xml"
    (cd "$1" && BROADY_DEBUG=1 bash build.sh >/dev/null) && cp "$1/build/broady.apk" "$OUT/$2-debug.apk"
    rm -r "$1/res/values-ar-rXB"
}
for v in new old flat; do
    mkdir -p "/tmp/$v"
    if [ $v = old ]; then git archive origin/main; else git archive HEAD; fi | tar x -C "/tmp/$v"
done
sed -i '/^        layer(LAYER_TYPE_HARDWARE);$/d' /tmp/flat/src/io/github/eatheun/broady/SettingsScreen.java
! cmp -s /tmp/flat/src/io/github/eatheun/broady/SettingsScreen.java /tmp/new/src/io/github/eatheun/broady/SettingsScreen.java
build /tmp/new new
for v in old flat; do cp -r /tmp/new/.keys "/tmp/$v/"; build "/tmp/$v" "$v"; done
ls -l "$OUT"
