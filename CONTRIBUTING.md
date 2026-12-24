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

## Test

```bash
./test.sh
```

That downloads JUnit 4.13.2 and Hamcrest 1.3 into `test/lib/`, checks their SHA-256, and runs every
`*Test` class under `test/`. Test code lives outside `src/`, so it is never compiled into the APK, and
CI fails if a test class does end up in there. The script needs `curl`, `sha256sum` and `python3`.
Before the unit tests it runs the string checks, that every translation has the same keys and the
same placeholders as the default, and the colour check, that no colour is written in the code.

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
  placeholders fails the run, and so does a colour written in the code (`ci/check_colours.py`).
- Fail if the APK contains any test class.
- Take screenshots of the Home, All Apps and Settings screens in English, Indonesian, the
  right-to-left test language `ar-XB`, the dark theme, at the largest text size and in high contrast
  on an Android 10 emulator at 1280x720, and upload them as an artifact. This job builds with
  `BROADY_DEBUG=1` (a release build has no StrictMode code and no Home size check) and fails when
  StrictMode reports a disk or exec violation on the main thread at start or resume. Fail when a clickable or
  adjustable control has no spoken description, when Home has a clickable under 76 units or text under
  24 units, when Settings shows more than 8 rows before its Advanced switch or does not fit on one
  screen with it off, when the theme or Language buttons in Settings do not store and show the choice, when a tapped
  Speedometer button is not at once the only one selected, or when
  the right-to-left layout is wrong. Fail too when Home does not follow a `layout.json` put in
  Broady's folder or a layout picked from its `layouts` folder, or does not open with a broken `theme.css` and `layout.json` or with a card that
  throws, or does not stay up and usable with a custom card that is
  broken, throws or loops forever, or checks a custom card on the main thread when it is built again. Fail too when the Auto theme does not follow the sun at a geo fix,
  when Home does not come back the same after it was hidden behind another app, or when the map,
  given made-up tiles in Broady's folder through a `tiles.json`, draws a frame for a parked car's
  fixes that move it by under a pixel, or none for a move of a few pixels; the tiles are taken by day
  and by night. Open each curated Home layout, Solid, Dock and Column, at 1280x720, by day and by
  night, 1280x672 and 1024x600, and fail when Home does not log the layout it should use there, or when two controls
  partly overlap or leave the screen (`ci/check_overlap.py`). Check the sizes on Home again while
  `ci/simapp`, a test-only simulator, navigates and plays music. Then install the APK afresh, and fail
  unless the first-run card comes up, a tap on each layout puts it on Home, its three one-tap grants and Done bring up a working Home, and
  a grant taken back brings the card back; the run logs the taps it took in Broady and in Android's
  own screens. Last, boot the emulator again with location off, and fail unless Home comes up drawing
  the map at the fix saved before.
- Measure performance on an Android 10 emulator at 1280x720 with `ci/perf.sh`: cold and hot
  start, memory on Home, hidden and with each arcade game open, view count, frames while parked, janky frames during a scripted
  drive with and without music and navigation, CPU ticks of Broady and of `system_server` during the
  drive with them, and APK size. Fail when memory, the view count, the map's frames while parked or
  APK size is over its budget in `ci/perf-budgets`, or when Broady, hidden behind Settings, lets go
  of no map tiles, or leaving the arcade keeps a view; the start times, memory in the arcade, all frames while parked, janky frames and the CPU ticks are
  printed as report-only, because the emulator on GitHub's runners is too slow and noisy for a
  timing budget. Run it locally the same way, against a running emulator set up as the header of
  `ci/perf.sh` describes.
- Check the arcade on an emulator of its own with `ci/arcade.sh`, with the same build as the screenshots: take the
  list and each game in the middle of play in every language and look and at 1024x600, and fail when the arcade shows
  before it is switched on, when leaving a game keeps a view of it, when something draws while nothing moves, or when
  StrictMode reports disk work.
- Check All Apps on an emulator of its own with `ci/drawer.sh`: print how long it takes to open, and
  fail when a page is built before it is shown, when an app just opened does not lead the grid or the
  search results, or when search takes text while the car moves or its speed is unknown.
- Boot an emulator of its own with Broady as the home screen beside two others (`ci/boot.sh`), with a PIN
  that keeps the user locked and with no lock at all, and fail when Android asks which home app to use, when
  Broady is not started before the unlock, or when Home does not come up after it with its settings, a file in
  its folder and its crash record as they were. Fail too when Broady is no longer the default home app after the
  unlock or after one more HOME press, with only home apps that can run before the unlock. Two more boots have
  one that cannot, for which Android may drop the default after the unlock, a known limit: they print whether it
  did, choose Broady and Always when Android asks, and fail when it asks more than once in a boot or before the
  unlock. The same build without `directBootAware` must fail to be offered, so the check is known to see the fault.

The screenshot script finds Broady's buttons by reading the string resources by key (`ci/strkey.py`),
so changing a label's wording does not break it; renaming or removing a string key does. The
right-to-left pass uses Android's pseudo-locale `ar-XB`. The screenshot job adds it to its own APK the
same way any language is added, with one copied file, so it never appears in a normal build.

Run `./build.sh` and `./test.sh` yourself before opening a pull request. The screenshots come from
CI, not from your machine.

## Rules the reviews hold to

- **No behaviour change unless the pull request says so.** A rename, a cleanup or a refactor keeps the
  screen looking and behaving the same.
- **No new dependency, and no Gradle.** If a change really needs one, say why in the pull request.
- **Keep the APK small.** The NWD K2401 head unit this was written for is flagged low memory with a
  128 MB per-app limit. Optional work must cost nothing when it is unused.
- **Nothing private in the repository.** No keystore, password, IP address, host name, home path,
  e-mail address or location, in code, in comments, in commits, in issues or in screenshots. The
  signing key lives outside the repository and is never committed or printed.
- **Text on screen belongs in one place.** The labels live in `res/values/strings.xml` (English,
  the default) and `res/values-in/strings.xml` (Indonesian). `ci/check_strings.py` fails on a
  missing or extra key, or different placeholders. Do not add a label in Java; say what the label
  should be and it goes into the string resources.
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

`build.sh` finds the new file, and the language is then in the Language list in Settings. "Follow unit"
also uses it when the unit's own locale is that language.

For the README:

1. Copy `README.md`, the English source, to `README.<code>.md`.
2. Translate it, and name the new language where the text says which language the file is in.
3. Add one link: put the new language in the row of language links at the top of every README
   file, so each version links to all of them. In the new file its own name is the bold one, and
   English becomes a link to `README.md`.

Keep the list of supported languages in the README in step with the folders in `res/`.

## Reporting a unit

Unit reports are the most useful thing an outsider can send, because the code has to work on many
head units and only one is covered today.

The easiest one is the app's own: Settings, Advanced has a "Copy unit report" button that puts a plain summary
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
