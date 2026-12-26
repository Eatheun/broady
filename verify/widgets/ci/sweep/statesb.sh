#!/bin/bash
CI_SWEEP=$(dirname "$(readlink -f "$0")")
. "$CI_SWEEP/states-lib.sh"
ui layout=column theme=light lang=en speedUnit=kmh; restart
navs drive; speeds speed-drive; music music-column short
size 1024 600; ui layout=column theme=light lang=in speedUnit=kmh textSize=large; restart
navs drive-small; speeds speed-drive-small; music music-colsmall short
sheet sheet-drive 104,0,596,336 4 drive-0 drive-1; sheet sheet-speed-drive 104,0,200,336 9 speed-drive-0 speed-drive-1 speed-drive-2 speed-drive-stale
sheet sheet-music-column 104,336,596,336 4 music-column; sheet sheet-drive-small 104,0,620,260 4 drive-small speed-drive-small; sheet sheet-music-colsmall 104,240,620,260 4 music-colsmall
log "done, $N snaps"
