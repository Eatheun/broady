#!/bin/bash
# One job: "drawer <build>" runs ci/drawer.sh with that build, else "<script> <stand-in apps>".
set -euo pipefail
cd "$(dirname "$0")/../.."
set -- $1
if [ "$1" = drawer ]; then cp "build/$2.apk" build/broady.apk; exec bash ci/drawer.sh; fi
if [ "$1" = leaks ]; then export GROUP=$2; fi
exec bash "ci/sweep/$1.sh" "$2"
