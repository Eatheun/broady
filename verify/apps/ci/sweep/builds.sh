#!/bin/bash
# The builds and stand-in apps of a job, side by side. Use: builds.sh <job>
set -euo pipefail
cd "$(dirname "$0")/../.."; mkdir -p build .keys; L=$(mktemp -d); PIDS=()
part() { local n=$1; shift; "$@" > "$L/$n" 2>&1 & PIDS+=("$!:$n"); }
one() { # one <name>
    local d; d=$(mktemp -d); case $1 in before|picker) cp -R "$1/." "$d/";; *) cp -R AndroidManifest.xml build.sh res src debug "$d/";; esac
    [ "$1" = asis ] || [ "$1" = picker ] || python3 ci/sweep/variant.py "$d" "$1"
    cp -R .keys "$d/"; bash "$d/build.sh"; cp "$d/build/broady.apk" "build/$1.apk"; [ -n "$(ls .keys)" ] || cp -R "$d/.keys/." .keys/; }
one asis >"$L/asis" 2>&1 || { cat "$L/asis"; exit 1; }   # first: it makes the key the others are signed with
cp build/asis.apk build/broady.apk
case $1 in
    drawer*) v=${1#drawer }; [ "$v" = asis ] || part "$v" one "$v";;
    leaks*) bash ci/sweep/bare/build.sh; bash ci/simapp/build.sh;;
    *) part before one before; part after one after
       for n in ${1#* }; do [ "$n" = 0 ] || part apps$n env OUT=apps$n LAUNCHERS=$n NAME=org.example.apps$n bash ci/sweep/bare/build.sh; done;;
esac
for p in "${PIDS[@]}"; do wait "${p%%:*}" || { echo "FAILED ${p#*:}"; cat "$L/${p#*:}"; exit 1; }; done
ls -l build/*.apk
