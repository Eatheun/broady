#!/bin/bash
set -euo pipefail
case $1 in
    checks-*) mkdir -p build; cp "apks/${1#checks-}.apk" build/broady.apk; bash ci/drawer.sh ;;
    *) python3 -u ci/sweep/lab.py "$1" ;;
esac
