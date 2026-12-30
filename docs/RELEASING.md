# Making a release

From a green `main` to an APK, and the custom cards that go with it, that everyone can download. `release.sh` does it in
two steps, and the test in the car comes between them:

```
./release.sh prepare 0.4.0     checks, builds, signs and checks again; the result stays on this computer
./release.sh publish 0.4.0     puts that result on GitHub for everyone
```

0.4.0 stands for the version in every example here. Releases are made on the computer of the owner, who has the key;
GitHub Actions has no key and makes no release.

## Once, before the first release

1. **Back up the key.** Keep the keystore and its password in two places that do not fail together, neither of them this
   repository. Without the key no later APK can update the Broady people have: they would have to uninstall it and lose
   their settings.
2. **Fill in `release-certificate`** through a pull request. It holds the SHA-256 fingerprint of the certificate, which is
   public, as every APK carries it. Read it from the backup, which also shows that the backup works; the command asks for
   the password:

   ```bash
   keytool -list -v -keystore /path/to/broady.jks | grep SHA256:
   ```

   Until it is filled in, `prepare` refuses to make a release.

## 1. Set the version

The file [`version`](../version) is the one place for the name and the code, and `build.sh` reads it. Change it in a pull
request of its own:

- `VERSION_NAME`: the last number goes up when faults were mended, the middle one when something new came.
- `VERSION_CODE`: one more than the last. Android updates only to a higher code, so a code that was published is never used
  again, and a bad release uses one up too. The tags v0.1.0 to v0.3.0 have the codes 1 to 4, so the next one is 5.
- When a screen has changed, put new pictures of it in `docs/screenshots/` and name the new version on the line under the table in
  `README.md`.

In the same pull request change the version that the app tells a tile server (`Broady/0.4.0` in `core/Tiles.java`;
`prepare` refuses when it differs) and the one under "State today" in `README.md`.

When a file in `languages/` changed since the last release, [make the signed list](../CONTRIBUTING.md#languages-to-download)
before this pull request: a corrected text reaches people only with a version that has it in its own list.

For the first release the same pull request also changes `README.md`: it no longer says that there is no published release,
and its Install section tells how to install the downloaded APK. It cannot wait until after the release, because the notes
link to the README of the tagged commit.

## 2. Prepare

Merge that pull request and wait until CI is green on `main`. You need what [BUILDING.md](BUILDING.md) lists for a
build, with the build-tools and the platform that `.github/workflows/ci.yml` pins, and [`gh`](https://cli.github.com),
signed in. JDK 21 is the one CI builds with. Then:

```bash
git switch main && git pull
export ANDROID_HOME=/path/to/android-sdk
BROADY_KEYSTORE=/path/to/broady.jks BROADY_KEYSTORE_PASS_FILE=/path/to/pass.txt ./release.sh prepare 0.4.0
```

It stops with the reason when something is not right: a change that is not committed, a commit that is not on `main` or not
green, a version that is tagged, a code that is not higher than that of every tag, an offered card that is not there or
has another id than its folder, no release key, or a finished APK with another signature, package or version than it should
have. It makes everything from the commit alone, so no other file of yours gets into the APK or a card.

The result is in `release/0.4.0/`, which git ignores:

| File | What it is |
|---|---|
| `broady-0.4.0.apk` | The signed APK |
| `broady-card-clock-0.4.0.zip`, `broady-card-hello-0.4.0.zip` | The custom cards on offer, each as its folder. The line `CARDS` at the top of `release.sh` says which |
| `broady-0.4.0.sha256` | The checksums of the APK and the cards, for `sha256sum -c` |
| `broady-0.4.0-mapping.txt` | Turns the stack trace of a crash report back into the lines of the source ([how](../CONTRIBUTING.md#build)); it is not published |
| `notes.md` | The draft of the release notes |
| `commit` | The commit it was built from, which gets the tag |

**Shorten the notes.** The draft lists the titles of the merged pull requests. Make a few lines of them that a driver
understands: what is new, what works better, what to do differently now. Leave out everything a driver does not notice, and
the names of parts of the code. Then delete the comment at the top; `publish` refuses while it is there.

## 3. Test in the car

Test the APK from `release/0.4.0/`, not another build, with the car parked:

1. Install it over the last release, as people will, and check that the settings, the shortcuts and the theme are still
   there. A Broady signed with another key, such as a build of your own, has to be uninstalled first:
   [go back to the stock launcher](UNDO.md) before that.
2. Do the checks in [Before you drive](../README.md#before-you-drive).
3. Switch the unit off and on. Broady comes up by itself.
4. Try what is new in the notes, by day and by night colours.
5. Add both cards from their zip files, as [Custom cards](CUSTOM_CARDS.md#two-cards-to-download) tells people to.

When something is wrong, mend it on `main`, delete `release/0.4.0/` and prepare again. The version and the code can stay,
because nobody has them yet.

## 4. Publish

```bash
./release.sh publish 0.4.0
```

It checks the commit, the APK and the cards once more, shows the tag, the files and the notes, and goes on only when you
type the version. Then it makes the tag and the release on GitHub. This cannot be taken back: people may have the APK a
minute later.

Afterwards:

- Download all the files from the release page and check them with `sha256sum -c`. Someone who has only the APK adds
  `--ignore-missing`.
- Keep `release/0.4.0/` with your backups: its mapping reads crash reports, and the same tag builds it again.

## When a release is bad

A phone or a head unit takes no older version over a newer one, so the way out is always forward:

1. Write what is wrong at the top of its notes on GitHub, and what to do until it is mended. When it is unsafe or does not
   start, also delete its APK there, so that nobody else installs it.
2. Mend it on `main` and make a new release, with a higher version and a higher code.
3. Leave the tag and the version as they are. Never put another APK under a version that was public: its checksum is known,
   and the same version would mean two things.

Someone who has to go back before that uninstalls Broady, after
[going back to the stock launcher](UNDO.md), and installs the older
APK. The settings are lost.

If the **key is lost**, no update is possible any more. If **someone else has it**, they can make an APK that installs over
Broady. In both cases stop releasing and say so on the release page first. A release with a new key comes after that, and
everyone has to uninstall Broady to install it.
