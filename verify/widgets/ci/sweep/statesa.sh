#!/bin/bash
CI_SWEEP=$(dirname "$(readlink -f "$0")")
. "$CI_SWEEP/states-lib.sh"
ui layout=solid theme=dark lang=en speedUnit=mph textSize=large; restart
navs nav-large; speeds speed-large
size 1024 600; ui layout=solid theme=light lang=en speedUnit=kmh; restart
music music-small short; navs nav-small; speeds speed-small
size 1280 720; ui layout=solid theme=light lang=en speedUnit=kmh; restart; navs nav-again; speeds speed-again; music music-again
sheet sheet-nav-large 0,96,330,390 6 nav-large; sheet sheet-speed 0,290,330,190 8 speed-large speed-again; sheet sheet-music-small 560,96,464,260 4 music-small
sheet sheet-nav-small 0,90,340,160 6 nav-small; sheet sheet-tripsmall 670,390,354,170 6 nav-small speed-small; sheet sheet-nav-again 0,96,330,390 6 nav-again; sheet sheet-music-again 860,100,420,280 5 music-again
log "done, $N snaps"
