# Contributing to Broady

Thanks for looking at this. Broady is a small codebase on purpose: plain Java, no libraries, no
Gradle, and a screen that has to stay readable at a glance in a moving car.

Read [README.md](README.md) for what the app does,
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for how the code is put together,
[docs/ADDING_A_UNIT.md](docs/ADDING_A_UNIT.md) for adding a head unit, and
[docs/VISION.md](docs/VISION.md) for the vision, the principles and the scope. A change that fits the
vision is still a change that has to stand on its own.

## Before you start

- Open an issue first for anything large. A change that adds a dependency, a new permission, or a new
  screen is worth agreeing on before it is written.
- One pull request per change, and keep it to one thing. Renames, behaviour changes and new features
  belong in separate pull requests.
- Do not rewrite history. The project is a fork and its history is part of it.

## Build

[README.md](README.md#build) lists what you need, the build command and the signing options.

The build uses the newest build-tools and platform in the SDK. To pick others, point `BT` at a
build-tools directory and `JAR` at an `android.jar`. `ANDROID_HOME` is still needed:

```bash
ANDROID_HOME=/path/to/sdk BT=$ANDROID_HOME/build-tools/35.0.0 \
  JAR=$ANDROID_HOME/platforms/android-34/android.jar ./build.sh
```

`./build.sh install` builds, installs over ADB, grants the permissions and makes Broady the default
launcher. Use `DEVICE=<unit>:5555` when more than one ADB device is attached.

R8, which comes with the build-tools, leaves out of the APK what no code uses. It does not see what is found by a name
in a text (reflection, a method a web page calls), so that needs a rule in [`shrink.pro`](shrink.pro);
`ci/check_by_name.py` fails on the usual forms of reflection, but does not know every one.

R8 also puts small methods into the ones that call them. A stack trace names Broady's own classes and methods, but some
may be missing and the lines are not those of the source. `build/mapping.txt` puts both right. The same source gives the
same file, so for a crash report check out the tag of its version and run `./build.sh` with the build-tools and platform
CI pins. The owner also has the file in the release folder ([docs/RELEASING.md](docs/RELEASING.md)); it is not on GitHub.
Then:

```bash
java -cp $ANDROID_HOME/build-tools/35.0.0/lib/d8.jar com.android.tools.r8.retrace.Retrace \
  build/mapping.txt crash.txt
```

## Test

```bash
./test.sh
```

That downloads JUnit 4.13.2 and Hamcrest 1.3 into `test/lib/`, checks their SHA-256, and runs every
`*Test` class under `test/` and `kit/test/`. Test code lives outside `src/` and `kit/src/`, so it is never compiled into the APK, and
CI fails if a test class does end up in there. The script needs `curl`, `sha256sum` and `python3`.
Before the unit tests it runs the string checks, that every translation has the same keys and the
same placeholders as the default, the colour check, that no colour is written in the code and that every palette can be
read, the kit check, that nothing more is made by hand that the kit has a part for, the check that the code finds nothing by name
(`ci/check_by_name.py`), and the test of the tool that makes the list of languages (`test/language_list_test.py`), which
also needs `git` and `openssl`.

Write tests for the pure rule classes. The point of that split is that logic which is easy to break -
turn instructions, GPS speed, the tile cache, the volume stepping, which unit a head unit is, the unit
report text, weather codes - can be tested without a device. When you add logic, put it in a class
with no Android imports and test it there.

Keep the existing tests passing. A change to behaviour needs a test that shows the new behaviour, and
the test should fail before the change.

## CI checks

GitHub Actions runs on every pull request and on `main`, with read-only permissions and no secrets:

- Build the APK with a pinned JDK, build-tools and platform.
- Run the unit tests and the string checks: a missing or extra translation key or different
  placeholders fails the run, and so does a colour written in the code or a palette that cannot be read (`ci/check_colours.py`), a
  dialog, message, button or surface made by hand beyond those still left (`ci/check_kit.py`), or something found by name
  (`ci/check_by_name.py`).
- Check `languages.list` (`ci/language_list.py check`): its signature is good for the public key in the app, it names
  exactly the language files at its commit of main, and its number is higher than the one on main when it changed.
- Fail if the APK contains any test class.
- Check `release.sh` with `ci/check_release.sh`: each reason to refuse a release, and one made with a key that is thrown
  away. A stand-in takes the calls to GitHub, so nothing is published.
- Take screenshots of Home, All Apps, Settings and the first-run card on an Android 10 emulator at
  1280x720, upload them as artifacts, and check on the way that Broady works there. Six jobs share the work, each on
  an emulator of its own. The header of
  [`ci/screenshots.sh`](ci/screenshots.sh) is the one list of what it takes and checks and what fails it;
  a change to a check changes that list. These jobs build with `BROADY_DEBUG=1`, because a release build has
  no StrictMode code and no Home size check.
- Measure performance on an Android 10 emulator at 1280x720 with `ci/perf.sh`: cold and hot
  start, memory on Home, hidden and with each arcade game open, view count, frames while parked, janky frames during a scripted
  drive with and without music and navigation, CPU ticks of Broady and of `system_server` during the
  drive with them, and APK size. Fail when memory, the view count, the map's frames while parked or
  APK size is over its budget in `ci/perf-budgets`, or when Broady, hidden behind Settings, lets go
  of no map tiles, or leaving the arcade keeps a view; the start times, memory in the arcade, all frames while parked, janky frames and the CPU ticks are
  printed as report-only, because the emulator on GitHub's runners is too slow and noisy for a
  timing budget. Run it locally the same way, against a running emulator set up as the header of
  `ci/perf.sh` describes.
- Check the arcade on an emulator of its own with `ci/arcade.sh`, with the same build as the screenshots. The header of
  [`ci/arcade.sh`](ci/arcade.sh) is the one list of what it takes and checks.
- Check All Apps on an emulator of its own with `ci/drawer.sh`: how long it takes to open, its views against their
  budget in `ci/perf-budgets`, touches and keys, search and its keyboard, and what it keeps and reads again. The header
  of [`ci/drawer.sh`](ci/drawer.sh) is the one list of what it checks.
- Boot an emulator of its own with Broady as the home screen beside two others (`ci/boot.sh`), with a PIN
  that keeps the user locked and with no lock at all, and fail when Android asks which home app to use, when
  Broady is not started before the unlock, or when Home does not come up after it with its settings, a file in
  its folder and its crash record as they were. Fail too when Broady is no longer the default home app after the
  unlock or after one more HOME press, with only home apps that can run before the unlock. Two more boots have
  one that cannot, for which Android may drop the default after the unlock, a known limit: they print whether it
  did, choose Broady and Always when Android asks, and fail when it asks before the unlock or more than once in
  a boot; one question more is let through only when Android's own chooser crashed on the first answer. The same
  build without `directBootAware` must fail to be offered, so the check is known to see the fault. Last, the page of a
  custom card must be able to call every method of the bridge, in this build as people install it.

The screenshot script finds Broady's buttons by reading the string resources by key (`ci/strkey.py`),
so changing a label's wording does not break it; renaming or removing a string key does. The
right-to-left pass uses Android's pseudo-locale `ar-XB`. The screenshot jobs add it to their own APK the
same way any language is added, with one copied file, so it never appears in a normal build.

Run `./build.sh` and `./test.sh` yourself before opening a pull request. The screenshots come from
CI, not from your machine.

## Rules the reviews hold to

- **No behaviour change unless the pull request says so.** A rename, a cleanup or a refactor keeps the
  screen looking and behaving the same.
- **Use the kit.** A dialog, a message, a button, a row or a slider is a part from `kit/`, so everything looks and
  answers the same; see [The kit](docs/ARCHITECTURE.md#the-kit). A part that is missing is made there, once, with
  nothing of Broady in it.
- **No new dependency, and no Gradle.** If a change really needs one, say why in the pull request.
- **Keep the APK small.** The NWD K2401 head unit this was written for is flagged low memory with a
  128 MB per-app limit. Optional work must cost nothing when it is unused.
- **Nothing private in the repository.** No keystore, password, IP address, host name, home path,
  e-mail address or location, in code, in comments, in commits, in issues or in screenshots. The
  signing key lives outside the repository and is never committed or printed.
- **Text on screen belongs in one place.** The labels live in `res/values/strings.xml` (English,
  the default) and `res/values-in/strings.xml` (Indonesian), with the same Indonesian texts in
  `languages/in.properties`: change both together. A new, renamed or removed label also changes every
  other file in `languages/`. `ci/check_strings.py` fails on a missing or extra key, on different
  placeholders, and when the two Indonesian files differ. Do not add a label in Java; say what the
  label should be and it goes into the string resources.
- **Keep the credits.** The licence copyright line and the credits for GoldenDash, KlikDash,
  OpenStreetMap, Open-Meteo and Material Icons stay.

## Languages and accessibility

Both are core requirements and both are now part of the app: the interface text lives in string
resources, Settings has the language, unit and accessibility choices, and the CI checks fail on a
missing translation or an undescribed control. A change must not move away from them:

- Do not put a user-visible string in a place that cannot be translated later, and do not assume a
  fixed locale for dates, numbers or sorting.
- Do not assume km/h, English, or a left-to-right layout.
- Give every control you add a spoken description, and keep the custom slider exposed as an adjustable
  control. Check that text still fits at the largest text size.
- Keep touch targets large and the contrast readable at arm's length. A change that makes the screen
  harder to read for anyone is a bug.

## Adding a language

For the app it is one file, with no Java to change:

1. Copy `res/values/strings.xml` to `res/values-<tag>/strings.xml`, where `<tag>` is Android's folder
   name for the language: `de`, `pt-rBR` for a language of one region, `b+sr+Latn` for one script.
   Three languages keep their old code: Indonesian is `in` (not `id`), Hebrew is `iw` (not `he`) and
   Yiddish is `ji` (not `yi`).
2. Translate the values. Set `language_name` to the language's own name, such as `Deutsch`. Keep the
   keys, the format placeholders (`%1$s` and so on) and the app name (`translatable="false"`)
   unchanged; the CI check fails when a key or a placeholder differs from the default.
3. Run `./test.sh`. It names every text that is too long for its place, with its width and the room it has. Such a
   text needs shorter words; the text size stays.

`build.sh` finds the new file, and the language is then on the Language page in Settings. "Follow unit"
also uses it when the unit's own locale is that language.

For the README:

1. Copy `README.md`, the English source, to `README.<code>.md`.
2. Translate it, and name the new language where the text says which language the file is in.
3. Add one link: put the new language in the row of language links at the top of every README
   file, so each version links to all of them. In the new file its own name is the bold one, and
   English becomes a link to `README.md`.

Keep the list of supported languages in the README in step with the folders in `res/`.

## Adding a group of languages to download

These languages are not in the APK. Each is one file, `languages/<tag>.properties`, and `languages.list` names all of
them with their SHA-256 and is signed; [ARCHITECTURE.md](docs/ARCHITECTURE.md) says how the app uses it. Nothing on
screen offers them yet. A group takes two pull requests, because the list names a commit of main that has the files.

**First the files.** Anyone can do this.

1. Write a `languages/<tag>.properties` for each language, with the tag as Java writes it: `de`, `pt-BR`, and `in` for
   Indonesian. Every line is `<key>=<text>`, with the keys and placeholders of `res/values/strings.xml`, and `\n` for a
   line break. `language_name` is the language's own name, which the list takes over.
2. Run `./test.sh`. It fails on a missing key, on other placeholders, and on a text that is too long for its place.
3. Open the pull request and have it merged.

**Then the list.** Only the owner of the project can do this, because it takes the private key.

1. Take the newest main and make a branch: `git fetch origin && git switch -c language-list origin/main`.
2. Make the list: `python3 ci/language_list.py make <key file>`. It names the files on `origin/main`, takes
   the next number, and writes nothing when the key is not the one that belongs to the app.
3. Commit `languages.list` alone, open the pull request and have it merged. From then on the app can fetch it.

A corrected text goes the same way. Who has that language already gets it with the next version of Broady, so make the
list before a version is built. Taking a file out of `languages/` takes the language out of the next list; it stays on
units that have it.

The private key is never in the repository, not for a moment: the tool refuses one that is. Tests make their own key.
When the key is lost or someone else has it, a new one is made, and the next version of Broady has its public half in
`LanguageDownloads.KEY` and a list signed with it, with a higher number than the last.

## Reporting a unit

Unit reports are the most useful thing an outsider can send, because the code has to work on many
head units and only one is covered today.

The easiest one is the app's own: Settings, Advanced has a Unit report row whose Copy button puts a plain summary
of the head unit on the clipboard. It is a fixed list of fields and leaves out serial numbers,
accounts, location and network details, so it is safe to paste. Ask for it when a report lacks the
unit's facts.

[Open an issue](https://github.com/Eatheun/broady/issues) with:

- the unit or head unit model, and the car it came in if that matters;
- the screen size and density, and the Android version;
- whether USB debugging is available, and whether ADB works over the network;
- what works and what does not: music, speed, map, weather, volume, brightness, the reversing camera,
  Bluetooth calls, steering wheel buttons, and going back home;
- anything in the log that looks wrong, from `adb logcat`.

Leave out anything private: no IP addresses, no host names, no account names, no location, no serial
numbers, no screenshots that show a parked address or a phone number. A screen recording of the app
itself is fine; a photo of the whole car dashboard is not.

Adding a unit of your own is described in [docs/ADDING_A_UNIT.md](docs/ADDING_A_UNIT.md).

## Licence

By contributing you agree that your contribution is licensed under the [MIT licence](LICENSE) that
covers this project.
