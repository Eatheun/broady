#!/bin/bash
# 100 rounds of each change, with a settled count of what is held before, half way and after. GROUP picks which.
. "$(dirname "$0")/lib.sh"
ANIM=0 device; install_broady
retry adb install -r "$SWEEP/bare/build/bare.apk" >/dev/null
ROUNDS=${ROUNDS:-100}
S=/data/local/tmp/round.sh
rounds() { # rounds <label>: reads the device commands of one round from standard input; replays them on the device
    { echo 'n=$1; i=0; t() { input tap $1 $2; sleep ${3:-0.45}; }'; echo 'while [ $i -lt $n ]; do i=$((i+1))'; cat; echo done; } > "$TMP/round.sh"
    retry adb push "$TMP/round.sh" $S >/dev/null; mark_log
    timeout 60 adb shell sh $S 3 || fail "warm-up of $1"; sleep 1; sample "$1-before"
    once "50 rounds of $1" adb shell sh $S $((ROUNDS / 2)); sleep 1; sample "$1-half"
    once "50 rounds of $1" adb shell sh $S $((ROUNDS / 2)); sleep 1; sample "$1-after"
    since_mark Broady:I | sed -E 's/^.*Broady *: //; s/[0-9]+/N/g' | sort | uniq -c | sort -rn | head -12 | sed "s/^/$1: /" | tee -a "$OUT/leak-log.txt" || true
    screencap "$OUT/leak-$1.png"
    ! crashed || fail "Broady crashed in $1"
}
begin() { set_ui "$@"; fresh; sleep 12; }
HOME_AT= ; nav() { HOME_AT=$(at "$(label nav_home)"); APPS=$(at "$(label nav_apps)"); SET=$(at "$(label nav_settings)"); }
if [ "$GROUP" = screens ]; then
    begin advanced=true arcade=true lang=en; nav; ARC=$(at "$(label nav_arcade)")
    rounds screens <<<"t $APPS; t $SET; t $ARC; t $HOME_AT"; javadump leak-screens
    tap "$(label nav_arcade)"; G=(); for g in match3 breakout tubes; do G+=("$(python3 "$HERE/tapbytext.py" "$(label ${g}_name)" --exact --where)"); done; tap "$(label nav_home)"
    rounds games <<<"t $ARC; t ${G[0]}; t $HOME_AT; t $ARC; t ${G[1]}; t $HOME_AT; t $ARC; t ${G[2]}; t $HOME_AT"; javadump leak-games
elif [ "$GROUP" = theme ]; then
    begin advanced=false lang=en; nav; tap "$(label nav_settings)"
    L=$(at "$(label settings_theme_title), $(label theme_light)"); D=$(at "$(label settings_theme_title), $(label theme_dark)")
    rounds theme <<<"t $D; t $HOME_AT; t $SET; t $L; t $HOME_AT; t $SET"; javadump leak-theme
    tap "$(label nav_home)"
    rounds hide <<<"am start -n com.android.settings/.Settings >/dev/null; sleep 1.2; am start -n $ACT >/dev/null; sleep 1.2"
    # Android destroys the activity each time it is hidden: the activity itself must go. Android reads this as it starts.
    adb shell settings put global always_finish_activities 1; adb shell setprop sys.boot_completed 0; adb shell "stop; start"
    for _ in $(seq 1 90); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 1; done
    sleep 10; adb shell input keyevent 82 || true; begin advanced=false lang=en
    rounds recreate <<<"am start -n com.android.settings/.Settings >/dev/null; sleep 1.5; am start -n $ACT >/dev/null; sleep 1.8"; javadump leak-recreate
elif [ "$GROUP" = choices ]; then
    begin advanced=false lang=en; nav; tap "$(label nav_settings)"
    LB=$(python3 - "$HERE" <<'P'
import sys; sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
v = [n for n in nodes(dump()) if n["content-desc"].startswith("Language, ")][0]["bounds"]
print((v[0]+v[2])//2, (v[1]+v[3])//2)
P
)
    adb shell input tap $LB; sleep 1.5; EN_AT=$(at English); ID_AT=$(at "$(python3 "$HERE/strkey.py" "$ROOT/res/values-in/strings.xml" language_name)"); adb shell input tap $EN_AT; sleep 1.5
    rounds language <<<"t $LB 0.8; t $ID_AT; t $HOME_AT; t $SET; t $LB 0.8; t $EN_AT; t $HOME_AT; t $SET"; javadump leak-language
    [ -z "${ONLY:-}" ] || { echo "leaks language only: done"; exit 0; }
    X=(); for k in "textsize_title:text_large" "textsize_title:text_normal" "contrast_title:toggle_on" "contrast_title:toggle_off" "motion_title:toggle_on" "motion_title:toggle_off" "speedo_title:toggle_off" "speedo_title:unit_kmh"; do X+=("$(at "$(label settings_${k%:*}), $(label ${k#*:})")"); done
    rounds choices <<<"$(for x in "${X[@]}"; do echo "t $x"; done; echo "t $HOME_AT; t $SET")"
else
    # Layouts: each has its own shell, so one round is found once and then replayed.
    begin advanced=false lang=en layout=solid; R=
    for l in Dock Column Solid; do
        s=$(at "$(label nav_settings)"); tap "$(label nav_settings)"; b=$(python3 - "$HERE" <<'P'
import sys; sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
v = [n for n in nodes(dump()) if n["content-desc"].startswith("Layout, ")][0]["bounds"]
print((v[0]+v[2])//2, (v[1]+v[3])//2)
P
); adb shell input tap $b; sleep 1.5; p=$(at "$(label settings_layout_title), $l"); adb shell input tap $p; sleep 2; h=$(at "$(label nav_home)"); adb shell input tap $h; sleep 1.5
        R="$R t $s; t $b; t $p 0.8; t $h 0.6;"
    done
    rounds layout <<<"$R"; javadump leak-layout
    # The app list loaded again: an app changed. The control app's own activity is switched off and on.
    begin advanced=false lang=en
    rounds applist <<<"pm disable org.example.bare/.Bare >/dev/null; sleep 1; pm enable org.example.bare/.Bare >/dev/null; sleep 1"; javadump leak-applist
    V=$(at "$(label volume)"); tap "$(label volume)"; C=$(at "$(label action_close)" || echo "850 160"); adb shell input keyevent BACK; sleep 1
    rounds dialog <<<"t $V 0.6; input keyevent BACK; sleep 0.4"; javadump leak-dialog
fi
echo "leaks $GROUP: done"
