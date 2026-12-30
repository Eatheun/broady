# Build

You need a JDK (17 or newer), an Android SDK with `build-tools` and one `platforms/android-*`
installed, the `zip`, `openssl` and `perl` commands, and `adb` on the PATH for installing. Point
`ANDROID_HOME` at the SDK.

```bash
export ANDROID_HOME=/path/to/android-sdk
./build.sh          # -> build/broady.apk
./test.sh           # run the source checks, download pinned JUnit, then run the unit tests
```

`build.sh` runs aapt2, javac, R8, zip, zipalign and apksigner directly. There is no Gradle and no
wrapper to download. [CONTRIBUTING.md](../CONTRIBUTING.md#test) describes the unit tests.

## Signing

A release build takes the keystore and the password file from the environment:

```bash
BROADY_KEYSTORE=/path/to/broady.jks BROADY_KEYSTORE_PASS_FILE=/path/to/pass.txt ./build.sh
```

Both must be set together, and both files must exist; setting one alone, or naming a file that is
not there, stops the build with a clear error. The password is read into the environment and is
never printed.

With neither variable set, `build.sh` makes a throwaway development key under `.keys/` (ignored by
git) so that a build always works, and says clearly that it is not a release key. An APK signed with
that key cannot update an app installed with the release key.

Back up your release keystore. Without the same key, a new APK cannot update an app that is already
installed.

The version is in the file `version`. [docs/RELEASING.md](RELEASING.md) says how a release is made and published.

## Checks

GitHub Actions builds the app, runs the unit tests, fails on a missing translation, fails on a control
without a spoken description, and takes emulator screenshots in several languages on every pull request
and on `main`. [CONTRIBUTING.md](../CONTRIBUTING.md#ci-checks) lists each check.

## How the code is split

The code is split into `core`, `ui`, `cards`, `units` and `arcade`, beside the parts kit in `kit/`, and unit-specific code has one home in
`units`; [docs/ADDING_A_UNIT.md](ADDING_A_UNIT.md) says how to add another head unit. Themes and
custom cards are built: the theme and Home layout come from files, and a custom card is HTML, CSS and
JavaScript in one folder, with the format in [docs/CUSTOM_CARDS.md](CUSTOM_CARDS.md). The vision,
the principles and the scope are in [docs/VISION.md](VISION.md).
