#!/bin/bash
# Make a release in two steps, with the test in the car between them. docs/RELEASING.md has the whole way.
# Use: ./release.sh prepare 0.4.0    check, build, sign and check again -> release/0.4.0/; nothing leaves this computer
#      ./release.sh publish 0.4.0    put that folder on GitHub for everyone, once the version is typed in again
set -euo pipefail
cd "$(dirname "$0")"

# What is Broady's own. An app that goes with it takes this script and changes only these lines.
NAME=Broady
PKG=io.github.eatheun.broady
REPO=Eatheun/broady
BUILT=build/broady.apk
KEYSTORE=${BROADY_KEYSTORE:-}
PASS_FILE=${BROADY_KEYSTORE_PASS_FILE:-}
CARDS="examples/cards/clock examples/cards/hello" # the custom cards offered beside the APK; may be empty
about_card() { # about_card <id>: what the release notes say it is
    case $1 in
        clock) echo "a big clock in the accent colour of your theme." ;;
        hello) echo "your speed, and whether the look is day or night. It is small on purpose: start from it to write a card of your own." ;;
    esac
}
build() { BROADY_KEYSTORE=$KEYSTORE BROADY_KEYSTORE_PASS_FILE=$PASS_FILE BROADY_DEBUG=0 ./build.sh; }

die() { echo "STOPPED, nothing was published: $*" >&2; exit 1; }
usage() { sed -n '3,4s/^# *//p' "${0##*/}" >&2; exit 2; }

[ $# = 2 ] || usage
V=$2
OUT=release/$V
APP=$(tr '[:upper:]' '[:lower:]' <<<"$NAME")
FILE=$APP-$V
SUMS=$FILE.sha256 # of every file that gets published
[[ $V =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || die "a version is three numbers, such as 0.4.0."

# version_code <commit>: before the file version came, build.sh held the number.
version_code() {
    { git show "$1:version" 2>/dev/null || git show "$1:build.sh"; } |
        sed -nE 's/^VERSION_CODE=(\$\{VERSION_CODE:-)?([0-9]+)\}?$/\2/p' || true
}

# check_commit <commit>: the commit can become version V. Sets CODE.
check_commit() {
    local ci tag old
    git fetch --quiet --tags origin main
    git merge-base --is-ancestor "$1" origin/main || die "the commit is not on origin/main."
    ci=$(gh run list -R "$REPO" --workflow ci.yml --branch main --event push --commit "$1" --limit 1 \
        --json status,conclusion --jq '.[0] | "\(.status) \(.conclusion)"')
    [ "$ci" = "completed success" ] || die "CI on main is not green for this commit (it says: $ci)."
    if git rev-parse --quiet --verify "refs/tags/v$V" >/dev/null; then die "v$V is tagged already."; fi
    git show "$1:version" | grep -qxF "VERSION_NAME=$V" || die "the file version does not say $V."
    CODE=$(version_code "$1")
    [ -n "$CODE" ] || die "the file version has no version code."
    for tag in $(git tag -l 'v*'); do
        old=$(version_code "$tag")
        [ -n "$old" ] || die "the version code of $tag cannot be read."
        [ "$CODE" -gt "$old" ] || die "version code $CODE is not higher than $old, the one of $tag."
    done
}

# check_apk <apk>: signed with the release key, and the package and version it should be.
check_apk() {
    local certs info
    certs=$("$BT/apksigner" verify --print-certs "$1") || die "the signature of the APK is not valid."
    if grep -q "CN=$NAME development" <<<"$certs"; then die "the APK is signed with the throwaway development key."; fi
    [ "$(sed -n 's/.*certificate SHA-256 digest: //p' <<<"$certs" | sort -u)" = "$CERTIFICATE" ] ||
        die "the APK is not signed with the key that release-certificate names."
    info=$("$BT/aapt2" dump badging "$1")
    [[ $info == "package: name='$PKG' versionCode='$CODE' versionName='$V' "* ]] ||
        die "the APK is not $PKG $V with version code $CODE, but: ${info%%$'\n'*}"
}

# check_cards <commit>: each offered card is in the commit, under its own id.
check_cards() {
    local card
    for card in $CARDS; do
        git cat-file -e "$1:$card/card.json" 2>/dev/null || die "there is no card in $card."
        git show "$1:$card/card.json" | grep -qE "\"id\"[[:space:]]*:[[:space:]]*\"${card##*/}\"" ||
            die "the id in $card/card.json is not ${card##*/}, the name of its folder."
    done
}

# pack_cards <commit> <folder>: one zip for each offered card, with the card's folder in it. The same commit gives the same
# bytes: a zip holds local times, so the time zone is fixed, and nothing is compressed, so no zlib can differ.
pack_cards() {
    local card
    for card in $CARDS; do
        TZ=UTC git -C "${card%/*}" archive -0 --format=zip "$1" "${card##*/}" > "$2/$APP-card-${card##*/}-$V.zip"
    done
}

# notes <commit> <checksum>: a draft from the titles of the pull requests merged since the last tag. GitHub shows each line
# break of a release's notes, so a paragraph is one line.
notes() {
    local last title text card new= fixed= languages= rest=
    last=$(git describe --tags --abbrev=0 --match 'v*' "$1")
    while IFS= read -r title; do
        text=${title#*: }
        text="- $(tr '[:lower:]' '[:upper:]' <<<"${text:0:1}")${text:1}"$'\n'
        case $title in
            *"(languages): "*"(#"*) languages+=$text ;;
            *"(build): "* | *"(ci): "*) rest+="- $title"$'\n' ;;
            feat*": "*"(#"*) new+=$text ;;
            fix*": "*"(#"*) fixed+=$text ;;
            *) rest+="- $title"$'\n' ;;
        esac
    done < <(git log --first-parent --reverse --format=%s "$last..$1")
    cat <<END
<!-- DRAFT for a person: put the lists below into a few plain words that a driver understands, then delete this comment.
     Publishing is refused while it is here. The numbers lead to the pull requests.

Left out, because a driver should notice nothing of it:
${rest:-- nothing
}-->
END
    [ -z "$new" ] || printf '## New\n\n%s\n' "$new"
    [ -z "$fixed" ] || printf '## Better than before\n\n%s\n' "$fixed"
    [ -z "$languages" ] || printf '## Languages\n\n%s\n' "$languages"
    cat <<END
## Install

Download \`$FILE.apk\` and follow [Install](https://github.com/$REPO/blob/v$V/README.md#install). It goes over an earlier release and keeps your settings.

With the car parked, do the checks in [Before you drive](https://github.com/$REPO/blob/v$V/README.md#before-you-drive).

SHA-256 of the APK: \`$2\`

END
    if [ -n "$CARDS" ]; then
        printf '## Cards to add\n\nThese are extras. Broady works without them.\n\n'
        for card in $CARDS; do
            printf -- '- `%s`: %s\n' "$APP-card-${card##*/}-$V.zip" "$(about_card "${card##*/}")"
        done
        cat <<END

Unpack the file and put the folder that is in it into \`Android/data/$PKG/files/cards/\` on the unit. The card shows once Advanced is on in Settings and a layout of yours names it. [Custom cards](https://github.com/$REPO/blob/v$V/docs/CUSTOM_CARDS.md#two-cards-to-download) says how to do both.

END
    fi
    cat <<END
[Every change since $last](https://github.com/$REPO/compare/$last...v$V)
END
}

prepare() {
    local commit sdk pinned platform tmp sum
    [ -z "$(git status --porcelain)" ] || die "there are changes that are not committed."
    [ ! -e "$OUT" ] || die "$OUT is there already. Delete it to make it again, with its notes."
    commit=$(git rev-parse HEAD)
    check_commit "$commit"
    if git grep -hoE "$NAME/[0-9]+(\.[0-9]+)+" -- src | grep -vxF "$NAME/$V"; then
        die "src/ still names the version above."
    fi
    check_cards "$commit"
    CERTIFICATE=$(grep -v '^#' release-certificate | tr -d ': \n' | tr '[:upper:]' '[:lower:]')
    [[ $CERTIFICATE =~ ^[0-9a-f]{64}$ ]] || die "release-certificate is not filled in yet: it needs 64 hex digits."

    # No message here says where the key is.
    [ -n "$KEYSTORE" ] && [ -n "$PASS_FILE" ] ||
        die "no release key is set (docs/BUILDING.md, Signing), and a release is never signed with the throwaway key."
    [ -f "$KEYSTORE" ] && [ -s "$PASS_FILE" ] || die "the keystore or its password file is not there, or is empty."
    [[ $KEYSTORE == /* ]] || KEYSTORE=$PWD/$KEYSTORE
    [[ $PASS_FILE == /* ]] || PASS_FILE=$PWD/$PASS_FILE

    sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}
    pinned=$(sed -n 's/^  BT_VERSION: "\(.*\)"$/\1/p' .github/workflows/ci.yml)
    platform=$(sed -n 's/^  PLATFORM: "\(.*\)"$/\1/p' .github/workflows/ci.yml)
    BT=$sdk/build-tools/$pinned
    [ -n "$pinned" ] && [ -x "$BT/apksigner" ] && [ -n "$platform" ] && [ -f "$sdk/platforms/$platform/android.jar" ] ||
        die "the Android SDK needs build-tools $pinned and platforms/$platform, which CI builds with."

    # From the commit alone, in a folder of its own: a file that git ignores would go into the APK too.
    tmp=$(mktemp -d)
    trap "rm -rf '$tmp'" EXIT
    mkdir "$tmp/source" "$tmp/out"
    git archive "$commit" | tar -x -C "$tmp/source"
    (
        cd "$tmp/source" || exit 1
        export ANDROID_HOME=$sdk BT JAR=$sdk/platforms/$platform/android.jar VERSION_NAME=$V VERSION_CODE=$CODE
        build
    ) || die "the build failed."
    check_apk "$tmp/source/$BUILT"

    cp "$tmp/source/$BUILT" "$tmp/out/$FILE.apk"
    cp "$tmp/source/build/mapping.txt" "$tmp/out/$FILE-mapping.txt"
    (cd "$tmp/out" && sha256sum "$FILE.apk" > "$SUMS")
    read -r sum _ < "$tmp/out/$SUMS"
    pack_cards "$commit" "$tmp/out"
    [ -z "$CARDS" ] || (cd "$tmp/out" && sha256sum "$APP"-card-*.zip >> "$SUMS")
    notes "$commit" "$sum" > "$tmp/out/notes.md"
    echo "$commit" > "$tmp/out/commit"
    mkdir -p release
    mv "$tmp/out" "$OUT"
    echo "$NAME $V, version code $CODE, is in $OUT. Nothing is published."
    echo "Next: shorten $OUT/notes.md and test $FILE.apk in the car (docs/RELEASING.md)."
}

publish() {
    local commit typed name
    local files=()
    [ -d "$OUT" ] || die "there is no $OUT. Run ./release.sh prepare $V first."
    (cd "$OUT" && sha256sum -c --status "$SUMS") || die "a file is not the one that prepare made."
    while read -r _ name; do files+=("$OUT/$name"); done < "$OUT/$SUMS"
    if grep -q '<!-- DRAFT' "$OUT/notes.md"; then die "$OUT/notes.md is still the draft."; fi
    commit=$(cat "$OUT/commit")
    check_commit "$commit"
    cat <<END
This makes $NAME $V public on https://github.com/$REPO/releases, where everyone can download it at once:

  Tag      v$V, new, on commit $commit
  Files    $(sed '1!s/^/           /' <(printf '%s\n' "${files[@]##*/}"))
           $SUMS
  Code     $CODE, the version code of the APK
  SHA-256  $(sed '1!s/^/           /' "$OUT/$SUMS")

$(sed 's/^/  | /' "$OUT/notes.md")

Go on only if this same APK passed the test in the car (docs/RELEASING.md).
END
    read -r -p "Type the version to publish it, or anything else to stop: " typed || true
    [ "$typed" = "$V" ] || die "that is not $V."
    gh release create "v$V" -R "$REPO" --target "$commit" --title "$NAME $V" --notes-file "$OUT/notes.md" \
        "${files[@]}" "$OUT/$SUMS"
}

case $1 in
    prepare) prepare ;;
    publish) publish ;;
    *) usage ;;
esac
