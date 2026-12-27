#!/bin/bash
# Check release.sh: each reason to refuse, one real prepare, and publish. Nothing leaves this computer: a copy of this
# tree in a temporary folder is the repository, with another folder as its origin, and gh is a stand-in that only writes
# down how it was called. The keys are made here for one run and go with the folder.
# Use: ANDROID_HOME=/path/to/sdk bash ci/check_release.sh
set -euo pipefail
cd "$(dirname "$0")/.."

T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
REPO=$T/repo
OUT=$REPO/release/0.4.0
unset BROADY_KEYSTORE BROADY_KEYSTORE_PASS_FILE VERSION_NAME VERSION_CODE BT JAR GH_TOKEN GITHUB_TOKEN
export GIT_CONFIG_GLOBAL=/dev/null GIT_AUTHOR_NAME=Test GIT_AUTHOR_EMAIL=test@example.org
export GIT_COMMITTER_NAME=Test GIT_COMMITTER_EMAIL=test@example.org

fail() { echo "FAILED: $1. It said:" >&2; cat "$T/said" >&2; exit 1; }

mkdir "$T/bin" "$T/keys" "$REPO"
cat > "$T/bin/gh" <<END
#!/bin/bash
printf '%s\n' "\$@" "--end--" >> "$T/calls"
if [ "\$1 \$2" = "run list" ]; then echo "\${GH_CI:-completed success}"; fi
END
chmod +x "$T/bin/gh"

# key <name> <whose>: a keystore, and its fingerprint in $T/keys/<name>.sha256
export KS_PASS=throwaway-$RANDOM$RANDOM
printf '%s' "$KS_PASS" > "$T/keys/pass"
key() {
    keytool -genkeypair -keystore "$T/keys/$1" -storepass:env KS_PASS -keypass:env KS_PASS -alias test \
        -keyalg RSA -keysize 2048 -validity 2 -dname "CN=$2" 2>/dev/null
    keytool -list -v -keystore "$T/keys/$1" -storepass:env KS_PASS 2>/dev/null |
        sed -n 's/^.*SHA256: //p' > "$T/keys/$1.sha256"
}
key release "Broady release test"
key development "Broady development"

# The repository: an old tag, whose version code is in build.sh, this tree, a few merges, and the version to release.
in_repo() { git -C "$REPO" "$@"; }
merge() { in_repo commit --quiet --allow-empty --all -m "$1"; }
git init --quiet --bare "$T/origin"
git init --quiet -b main "$REPO"
in_repo remote add origin "$T/origin"
echo 'VERSION_CODE=${VERSION_CODE:-4}' > "$REPO/build.sh"
in_repo add build.sh
merge "The last version"
in_repo tag v0.3.0
git ls-files -z --cached --others --exclude-standard | tar --null -T - -cf - | tar -xf - -C "$REPO"
in_repo add --all
merge "feat(ui): show a first thing (#1)"
merge "fix(cards): mend a second thing (#2)"
merge "ci: change a third thing (#3)"
merge "chore(languages): add the fourth texts (#4)"
version() { printf 'VERSION_NAME=%s\nVERSION_CODE=%s\n' "$1" "$2" > "$REPO/version"; }
certificate() { cp "$T/keys/$1.sha256" "$REPO/release-certificate"; }
version 0.4.0 5
certificate release
grep -rlE 'Broady/[0-9]' "$REPO/src" | xargs sed -i.old -E 's#Broady/[0-9.]+#Broady/0.4.0#'
find "$REPO/src" -name '*.old' -delete
merge "chore: set the version to 0.4.0 (#5)"
good=$(in_repo rev-parse HEAD)

back() { in_repo reset --quiet --hard "$good"; in_repo push --quiet --force --tags origin main; }
main_is() { merge "a change"; in_repo push --quiet --force origin main; }

run() { # run <command>...: what it says is in $T/said
    (cd "$REPO" && PATH=$T/bin:$PATH "$@") > "$T/said" 2>&1
}
refuses() { # refuses <when> <what it says> <command>...
    local when=$1 words=$2; shift 2
    if run "$@"; then fail "release.sh did not refuse $when"; fi
    grep -qF -- "$words" "$T/said" || fail "release.sh did not give the reason $when"
    [ ! -e "$OUT" ] || [ "${KEEP:-}" ] || fail "release.sh left a folder $when"
    echo "ok: refuses $when"
}
KEYED=(env BROADY_KEYSTORE="$T/keys/release" BROADY_KEYSTORE_PASS_FILE="$T/keys/pass")
PREPARE=("${KEYED[@]}" ./release.sh prepare 0.4.0)

back
refuses "without a command" "prepare 0.4.0" ./release.sh 0.4.0
refuses "with a command it does not know" "prepare 0.4.0" ./release.sh release 0.4.0
refuses "a version that is no version" "three numbers" ./release.sh prepare v0.4
echo "// changed" >> "$REPO/README.md"
refuses "with a changed file" "not committed" "${PREPARE[@]}"
back; echo new > "$REPO/new"
refuses "with a new file" "not committed" "${PREPARE[@]}"
rm "$REPO/new"; merge "not pushed"
refuses "a commit that is not on main" "not on origin/main" "${PREPARE[@]}"
back
for ci in "completed failure" "in_progress " "null null"; do
    refuses "when CI says '$ci'" "not green" env GH_CI="$ci" "${PREPARE[@]}"
done
in_repo tag v0.4.0
refuses "a version that is tagged" "tagged already" "${PREPARE[@]}"
in_repo tag -d v0.4.0 >/dev/null
refuses "a version that the file does not say" "does not say 0.5.0" "${KEYED[@]}" ./release.sh prepare 0.5.0
version 0.4.0 4; main_is
refuses "a version code that was used" "4 is not higher than 4" "${PREPARE[@]}"
back; grep -rlE 'Broady/0' "$REPO/src" | xargs sed -i.old -E 's#Broady/0.4.0#Broady/0.3.0#'
find "$REPO/src" -name '*.old' -delete; main_is
refuses "when the code names another version" "still names the version above" "${PREPARE[@]}"
back; printf '# The fingerprint goes below.\nNOT-FILLED-IN-YET\n' > "$REPO/release-certificate"; main_is
refuses "without the certificate of the release key" "not filled in yet" "${PREPARE[@]}"
back; in_repo rm -rq examples/cards/hello; main_is
refuses "without a card it offers" "no card in examples/cards/hello" "${PREPARE[@]}"
back; sed -i.old 's/"clock"/"clock2"/' "$REPO/examples/cards/clock/card.json"
rm "$REPO/examples/cards/clock/card.json.old"; main_is
refuses "a card with another id than its folder" "is not clock, the name of its folder" "${PREPARE[@]}"
back
refuses "without a key" "no release key is set" ./release.sh prepare 0.4.0
refuses "with a keystore that is not there" "is not there" env BROADY_KEYSTORE="$T/keys/none" \
    BROADY_KEYSTORE_PASS_FILE="$T/keys/pass" ./release.sh prepare 0.4.0
if grep -qF "$T/keys" "$T/said"; then fail "release.sh told where the key is"; fi
refuses "without the SDK that CI builds with" "needs build-tools" env ANDROID_HOME="$T" "${PREPARE[@]}"
refuses "to publish what was not prepared" "Run ./release.sh prepare" ./release.sh publish 0.4.0

# One real prepare, with files git ignores where the build and a card would pack them, and with settings of a test build around it.
mkdir -p "$REPO/res/drawable-nodpi"
echo "packed by mistake" > "$REPO/res/drawable-nodpi/wall_dark.jpg"
echo "*.secret" >> "$REPO/.git/info/exclude"
echo "packed by mistake" > "$REPO/examples/cards/clock/my.secret"
run env BROADY_DEBUG=1 VERSION_NAME=9.9.9 VERSION_CODE=99 "${PREPARE[@]}" || fail "release.sh did not prepare"
if grep -qF -e "$T/keys" -e "$KS_PASS" "$T/said"; then fail "release.sh told where the key is, or its password"; fi
[ "$(LC_ALL=C ls "$OUT" | tr '\n' ' ')" = "broady-0.4.0-mapping.txt broady-0.4.0.apk broady-0.4.0.sha256 \
broady-card-clock-0.4.0.zip broady-card-hello-0.4.0.zip commit notes.md " ] ||
    fail "the release has other files"
(cd "$OUT" && sha256sum -c broady-0.4.0.sha256) > "$T/said" 2>&1 || fail "a checksum is wrong"
[ "$(tr '\n' ' ' < "$T/said")" = "broady-0.4.0.apk: OK broady-card-clock-0.4.0.zip: OK broady-card-hello-0.4.0.zip: OK " ] ||
    fail "the checksums are of other files"
mkdir "$T/cards"
for id in clock hello; do python3 -m zipfile -e "$OUT/broady-card-$id-0.4.0.zip" "$T/cards"; done
rm "$REPO/examples/cards/clock/my.secret"
[ "$(LC_ALL=C ls -A "$T/cards" | tr '\n' ' ')" = "clock hello " ] || fail "the zips hold other folders"
for id in clock hello; do
    diff -r "$REPO/examples/cards/$id" "$T/cards/$id" > "$T/said" 2>&1 || fail "the zip of $id is not the card"
done
[ "$(cat "$OUT/commit")" = "$good" ] || fail "the commit is wrong"
[ -z "$(in_repo status --porcelain)" ] || fail "git does not ignore the release"
python3 - "$OUT/broady-0.4.0.apk" > "$T/said" 2>&1 <<'END' || fail "the APK is not a clean release build"
import sys, zipfile
apk = zipfile.ZipFile(sys.argv[1])
if any(b"packed by mistake" in apk.read(name) for name in apk.namelist()):
    sys.exit("A file that git ignores is in it.")
if b"detectDiskReads" in apk.read("classes.dex"):
    sys.exit("It is a debug build.")
END
grep -q . "$OUT/broady-0.4.0-mapping.txt" || fail "the mapping is empty"
tr '\n' ' ' < "$OUT/notes.md" > "$T/said"
for words in "<!-- DRAFT" "- ci: change a third thing (#3)" "## New  - Show a first thing (#1)" \
    "## Better than before  - Mend a second thing (#2)" "## Languages  - Add the fourth texts (#4)" \
    "$(head -n 1 "$OUT/broady-0.4.0.sha256" | cut -d ' ' -f 1)" "## Cards to add" \
    "- \`broady-card-clock-0.4.0.zip\`: a big clock" "- \`broady-card-hello-0.4.0.zip\`: your speed" \
    "Android/data/io.github.eatheun.broady/files/cards/" "blob/v0.4.0/docs/CUSTOM_CARDS.md" "/compare/v0.3.0...v0.4.0"; do
    grep -qF -- "$words" "$T/said" || fail "the notes lack: $words"
done
echo "ok: prepares a release"
KEEP=1
refuses "to prepare it again over the notes" "is there already" "${PREPARE[@]}"

# Publish, which calls the stand-in.
publish() { ./release.sh publish 0.4.0 <<<"$1"; }
export -f publish
refuses "to publish the draft of the notes" "still the draft" bash -c 'publish 0.4.0'
echo "A few plain words." > "$OUT/notes.md"
for typed in "" yes 0.4 v0.4.0; do
    refuses "to publish when '$typed' is typed" "is not 0.4.0" bash -c "publish '$typed'"
done
refuses "to publish when CI is not green" "not green" env GH_CI="completed failure" bash -c 'publish 0.4.0'
cp "$OUT/broady-0.4.0.apk" "$T/good.apk"
echo changed >> "$OUT/broady-0.4.0.apk"
refuses "to publish another APK" "not the one that prepare made" bash -c 'publish 0.4.0'
cp "$T/good.apk" "$OUT/broady-0.4.0.apk"
cp "$OUT/broady-card-hello-0.4.0.zip" "$T/good.zip"
echo changed >> "$OUT/broady-card-hello-0.4.0.zip"
refuses "to publish another card" "not the one that prepare made" bash -c 'publish 0.4.0'
rm "$OUT/broady-card-hello-0.4.0.zip"
refuses "to publish without a card" "not the one that prepare made" bash -c 'publish 0.4.0'
cp "$T/good.zip" "$OUT/broady-card-hello-0.4.0.zip"
if grep -qx release "$T/calls"; then fail "gh was asked for a release too early"; fi
run bash -c 'publish 0.4.0' || fail "release.sh did not publish"
cat > "$T/wanted" <<END
release
create
v0.4.0
-R
Eatheun/broady
--target
$good
--title
Broady 0.4.0
--notes-file
release/0.4.0/notes.md
release/0.4.0/broady-0.4.0.apk
release/0.4.0/broady-card-clock-0.4.0.zip
release/0.4.0/broady-card-hello-0.4.0.zip
release/0.4.0/broady-0.4.0.sha256
--end--
END
[ "$(sed -n '/^release$/,$p' "$T/calls")" = "$(cat "$T/wanted")" ] || { cp "$T/calls" "$T/said"; fail "gh got another call"; }
for words in "Tag      v0.4.0, new, on commit $good" "Files    broady-0.4.0.apk" "Code     5," \
    "           broady-card-clock-0.4.0.zip" "           broady-card-hello-0.4.0.zip" "           broady-0.4.0.sha256" "| A few plain words." "passed the test in the car"; do
    grep -qF -- "$words" "$T/said" || fail "publish does not show: $words"
done
if grep -qF mapping "$T/said" "$T/calls"; then fail "publish names the mapping"; fi
echo "ok: publishes after the version is typed"

# The checks of the finished APK. Here a build.sh that only copies one stands in for the build.
KEEP=
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}
signer=$sdk/build-tools/$(sed -n 's/^  BT_VERSION: "\(.*\)"$/\1/p' .github/workflows/ci.yml)/apksigner
gives() { # gives <apk>: the build makes this one
    rm -rf "$REPO/release"; back
    printf '#!/bin/bash\nset -e\nmkdir build\ncp "%s" build/broady.apk\ntouch build/mapping.txt\n' "$1" > "$REPO/build.sh"
}
gives "$T/good.apk"; main_is
run env TZ=Asia/Tokyo "${PREPARE[@]}" || fail "release.sh did not prepare in Tokyo"
mv "$OUT" "$T/first"
sleep 2 # a zip counts time in steps of two seconds
run env TZ=America/New_York "${PREPARE[@]}" || fail "release.sh did not prepare in New York"
diff -r "$T/first" "$OUT" > "$T/said" 2>&1 || fail "the same commit gave other files"
echo "ok: the same commit gives the same files"
gives "$T/good.apk"; sed -i.old 's/^CARDS=.*/CARDS=/' "$REPO/release.sh"; rm "$REPO/release.sh.old"; main_is
run "${PREPARE[@]}" || fail "release.sh did not prepare without cards"
[ "$(cut -d ' ' -f 3 "$OUT/broady-0.4.0.sha256")" = broady-0.4.0.apk ] || fail "an app without cards has other files"
if grep -qi card "$OUT/notes.md"; then fail "the notes of an app without cards name cards"; fi
echo "ok: prepares an app without cards"
gives "$T/good.apk"; certificate development; main_is
refuses "an APK signed with another key" "not signed with the key" "${PREPARE[@]}"
"$signer" sign --ks "$T/keys/development" --ks-pass env:KS_PASS --key-pass env:KS_PASS --v1-signing-enabled false \
    --out "$T/development.apk" "$T/good.apk"
gives "$T/development.apk"; certificate development; main_is
refuses "an APK signed with the throwaway key of build.sh" "throwaway development key" "${PREPARE[@]}"
gives "$T/good.apk"; version 0.4.0 6; main_is
refuses "an APK with another version code" "with version code 6, but: package:" "${PREPARE[@]}"
gives "$T/good.apk"; sed -i.old 's/^PKG=.*/PKG=org.example.other/' "$REPO/release.sh"; rm "$REPO/release.sh.old"; main_is
refuses "an APK of another app" "not org.example.other 0.4.0" "${PREPARE[@]}"
python3 - "$T/good.apk" "$T/broken.apk" <<'END'
import sys
b = bytearray(open(sys.argv[1], "rb").read())
b[len(b) // 3] ^= 1
open(sys.argv[2], "wb").write(b)
END
gives "$T/broken.apk"; main_is
refuses "an APK changed after it was signed" "signature of the APK is not valid" "${PREPARE[@]}"
gives "$T/none.apk"; main_is
refuses "when the build fails" "the build failed" "${PREPARE[@]}"
echo "release.sh does what it should."
