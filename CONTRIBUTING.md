# Contributing to Broady

Thanks for looking at this. Broady is a small codebase on purpose: plain Java, no libraries, no
Gradle, and a screen that has to stay readable at a glance in a moving car.

Read [README.md](README.md) for what the app does,
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for how the code is put together, and
[docs/VISION.md](docs/VISION.md) for where it is going. The vision file marks its plans as plans, so a
change that follows the plan is still a change that has to stand on its own.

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
CI fails if a test class does end up in there. The script needs `curl` and `sha256sum`.

Write tests for the pure rule classes. The point of that split is that logic which is easy to break -
turn instructions, GPS speed, the tile cache, the volume stepping, weather codes - can be tested
without a device. When you add logic, put it in a class with no Android imports and test it there.

Keep the existing tests passing. A change to behaviour needs a test that shows the new behaviour, and
the test should fail before the change.

## CI checks

GitHub Actions runs on every pull request and on `main`, with read-only permissions and no secrets:

- Build the APK with a pinned JDK, build-tools and platform.
- Run the unit tests.
- Fail if the APK contains any test class.
- Take screenshots of the Home, All Apps and Settings screens in both themes on an Android 10
  emulator at 1280x720, and upload them as an artifact.

The screenshot script finds buttons by the text shown on screen, so if you change an on-screen label,
update `ci/screenshots.sh` in the same pull request or the screenshot job fails.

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
- **Text on screen belongs in one place.** Today the labels are in the Java sources and they are
  Indonesian. Do not add a new hard-coded label in a second language; say what the label should be and
  it will move into string resources with the rest.
- **Keep the credits.** The licence copyright line and the credits for GoldenDash, KlikDash,
  OpenStreetMap, Open-Meteo and Material Icons stay.

## Languages and accessibility

Both are core requirements, so treat them as part of a change rather than as follow-up work. They
are not all in place yet, which is exactly why a change must not move away from them:

- Do not put a user-visible string in a place that cannot be translated later, and do not assume a
  fixed locale for dates, numbers or sorting.
- Do not assume km/h, English, or a left-to-right layout.
- Give every control you add a spoken description, and keep the custom slider exposed as an adjustable
  control. Check that text still fits at the largest system text size.
- Keep touch targets large and the contrast readable at arm's length. A change that makes the screen
  harder to read for anyone is a bug.

## Reporting a unit

Unit reports are the most useful thing an outsider can send, because the code has to work on many
head units and only one is covered today.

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

## Licence

By contributing you agree that your contribution is licensed under the [MIT licence](LICENSE) that
covers this project.
