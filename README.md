# Broady

Broady is a light, free and open source launcher for Android car head units. It replaces the stock
home screen with one dashboard: a large clock and the weather, a GPS speedometer, turn-by-turn
instructions from the navigation app, a player card for any music app, volume and brightness
sliders, and six shortcuts you choose. Everything is reachable with a thumb, without opening
another app.

It began as a fork of [GoldenDash](https://github.com/agungpmbd/goldendash) by agungpmbd. The fork
and its history are kept; this project is a clean-out and a fresh direction, not a rewrite.

- Written in plain Java. No libraries, no Gradle, no Kotlin. The APK is under 100 KB.
- Needs Android 7.0 or newer. The layout is designed for a 1280x720 landscape screen and scales.
- No account, no ads, no analytics, and no server of its own.
- MIT licensed.

## State today

This is version 0.3.0. The home screen works, and one head unit family has unit-specific handling.
Unit tests cover the rule classes (GPS speed, turn distance, map tile cache, volume steps and
weather codes); the screens themselves are checked with screenshots taken on an Android 10 emulator
in CI. The interface text is Indonesian. There is no published release yet, so build the APK from
source.

Plans for other languages, accessibility, themes, custom cards and unit support are written down in
[docs/VISION.md](docs/VISION.md), and that file marks them as plans rather than as what the app does
now.

## What is on the home screen

The interface is Indonesian, so this file gives the on-screen label in brackets after the English
name.

| Card | What it does |
|---|---|
| Clock and weather | A large clock, the date, and the current temperature with the city name. Weather comes from [Open-Meteo](https://open-meteo.com) (free, no API key), refreshed at most every 30 minutes or when you move more than 10 km. |
| Speed and navigation | Speed from GPS on a 0-140 km/h ring. It falls back to 0 when the GPS signal is lost (a tunnel, a basement) instead of keeping a stale number. The panel behind it shows a live [OpenStreetMap](https://www.openstreetmap.org) map centred on your position, with the turn instruction from Google Maps, Waze, Sygic or OsmAnd notifications drawn over it. Tap it to open the navigation app. A Google Maps route line cannot be drawn: Android does not let a launcher show another app's screen. |
| Shortcuts (**Pintasan**) | Six app icons in a 3x2 grid. Tap the pencil, or long-press an icon, to change them. An unset slot falls back to a matching app on the unit. |
| Player | Album cover, title, artist, progress and previous/play/next controls for any app that publishes a media session (Spotify, YouTube Music, radio, and so on). The like button appears when the playing app offers one. With nothing playing, the play button and the Music button (**Musik**) open the app that played music last, or a fallback player when none is recorded. |
| Volume and brightness (**Volume**, **Kecerahan**) | Two sliders. They follow changes made elsewhere, from a knob, the steering wheel or the system. On an NWD head unit the real volume lives in the MCU, so the slider steps the volume one step at a time like the knob does. |

The sidebar holds a small clock, the WiFi and Bluetooth status, and the way to Home (**Home**), Maps
(**Maps**), music (**Musik**), All Apps (**Semua Aplikasi**) and Settings (**Pengaturan**). Settings
puts it on the left or on the right.

**All Apps** (**Semua Aplikasi**) is a searchable list with All (**Semua**), Navigation
(**Navigasi**), Media (**Media**) and System (**Sistem**) tabs, a paged 6x2 grid, a mini player, and
an Arrange menu (**Atur**) that sorts A-Z or by most opened and brings hidden apps back. Long-press
an icon to add it to a shortcut (**Tambahkan ke Pintasan**), open its app info (**Info aplikasi**),
or hide it (**Sembunyikan**).

**Settings** (**Pengaturan**) holds the theme (**Tema**): Light (**Terang**), Dark (**Gelap**), or
Auto (**Otomatis**), which is dark from 18:00 to 06:00. It also holds the menu position (**Posisi
menu**), left (**Kiri**) or right (**Kanan**), whether to show the speedometer (**Speedometer**), and
a row for each permission you grant yourself, with its current status and a button to grant it.

## What works on which unit

Broady needs Android 7.0 or newer (`minSdkVersion 24`) and targets Android 10. All positions are
written in 1280x720 design units and scaled by `Ui.px()`, so another landscape screen keeps the same
proportions.

| Unit | Status |
|---|---|
| Android 10 emulator, 1280x720 | Checked automatically: CI builds the app, runs the unit tests and takes screenshots of all three screens in both themes on every pull request. |
| Units running NWD K2401 firmware | The firmware the head-unit-specific code was written for. It is the only one with special handling today. |
| Any other Android head unit | Nothing unit-specific applies, so it gets the generic Android paths: the standard Home app choice and the standard Android volume. Not tested yet. |

These reports were made for GoldenDash, before the fork. Broady itself has not been tested on these
units yet:

| Unit | Report for GoldenDash |
|---|---|
| Audioteq AQ-A9 (NWD K2401) | Home, player, turn hints and brightness tested. MCU volume not yet tested. |
| Peerless AI Box (Cello Audio) | Reported working by a user. |

Three places in the code are NWD-specific today:

- `HomeSwitch` changes the `persist.nwd.launcher.default` system property, because NWD firmware
  picks the launcher from that property at boot instead of from Android's Home app choice.
- `SliderCard` and `VolumeSteps` step the MCU volume, because on that firmware the Android volume is
  locked at maximum and the real volume is stored by the MCU.
- `./build.sh install` sets the same property after installing, which is the computer-driven way of
  doing what the "make it the main display" button (**Jadikan utama**) in Settings does.

Reports from other head units are welcome. [Open an issue](https://github.com/Eatheun/broady/issues)
with the unit model, the screen size and the Android version, and leave out anything private - see
[CONTRIBUTING.md](CONTRIBUTING.md).

## Build

You need a JDK (17 or newer), an Android SDK with `build-tools` and one `platforms/android-*`
installed, the `zip` and `openssl` commands, and `adb` on the PATH for installing. Point
`ANDROID_HOME` at the SDK, or set `BT` and `JAR` by hand.

```bash
export ANDROID_HOME=/path/to/android-sdk
./build.sh          # -> build/broady.apk
./test.sh           # download pinned JUnit, then run the unit tests
```

`build.sh` runs aapt2, javac, d8, zip, zipalign and apksigner directly. There is no Gradle and no
wrapper to download. `test.sh` downloads JUnit 4.13.2 and Hamcrest 1.3 into `test/lib/`, checks their
SHA-256, and runs the tests in `test/`. Test code lives outside `src/`, so it never reaches the APK.

### Signing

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

## Install

From a USB stick, without a computer:

1. Copy `build/broady.apk` to the stick.
2. On the head unit, open the APK with a file manager, tap INSTALL, then OPEN. Allow installs from
   unknown sources if it asks.
3. Allow Location when it asks.
4. Open Settings (**Pengaturan**) in Broady and use the button on each row you need:
   - notification access (**Akses notifikasi**), for the player card and turn instructions;
   - modify system settings (**Ubah kecerahan layar**), so the brightness slider covers the whole
     system;
   - make it the main display (**Jadikan tampilan utama**), so Broady shows every time the unit
     starts.
5. With the car parked, run the checks in [Before you drive](#before-you-drive) below.

On NWD firmware the unit picks its launcher from the `persist.nwd.launcher.default` property at boot,
not from Android's Home choice, so until you make Broady the main display it goes back to the stock
launcher every time the car starts. The button on the "make it the main display" row (**Jadikan
tampilan utama**) changes that property through the unit's own ADB, with no computer:

1. Turn on USB debugging: Android Settings, About device, tap Build number seven times, then
   Developer options, USB debugging.
2. Tap the button (**Jadikan utama**) on that row in Broady's Settings (**Pengaturan**).
3. When "Allow USB debugging?" appears, tick "Always allow", then tap OK.

If a message mentions port 5555 (common on Android 11 and later), the unit has not opened its ADB to
apps. From a computer that already reaches the unit over ADB, by USB cable or wireless debugging, run
`adb tcpip 5555` once and tap the button again, or run `./build.sh install` instead. If the message
appears when you switch back to the stock launcher, run `adb tcpip 5555` the same way, or use the
commands in [the undo section](#what-broady-changes-on-the-unit-and-how-to-undo-it).

Once is enough; the choice is stored. The same button, now shown as active (**Aktif**), goes back to
the stock launcher.

With ADB from a computer, which also grants the permissions in one go:

```bash
adb connect <your-head-unit-ip>:5555
./build.sh install
```

To update Broady, install the new APK over the old one. Settings, shortcuts and the theme are kept.

The application ID is `io.github.eatheun.broady`. It stays the same for good, so a new Broady APK
signed with the same key installs over the Broady you already have.

### Coming from GoldenDash

Broady has its own application ID, so it does not update GoldenDash: it installs as a separate app
beside it. GoldenDash's settings, shortcuts and permissions are not carried over, so set them again
in Broady, including the "make it the main display" row (**Jadikan tampilan utama**).

## What Broady changes on the unit, and how to undo it

Broady does not remove, disable or change other apps. This is everything it changes:

| Change | When | How to undo it |
|---|---|---|
| NWD default launcher, `persist.nwd.launcher.default=io.github.eatheun.broady` | The "make it the main display" button (**Jadikan utama**), or `./build.sh install` | Tap the same button, now shown as active (**Aktif**), and confirm with Go back (**Kembali**), or run the `setprop` command below |
| Android's Home app choice | The same button, `./build.sh install`, or your own choice in Android Settings | Android Settings, Apps, Default apps, Home app |
| Broady's ADB key | When you tick "Always allow" under "Allow USB debugging?" | Developer options, Revoke USB debugging authorizations. This also removes the computers you allowed. Turn USB debugging off too if you do not need it |
| Location permission | When you allow it, or `./build.sh install` | Android Settings, Apps, Broady, Permissions |
| Modify system settings permission | When you allow it, or `./build.sh install` | Android Settings, Apps, Broady, Modify system settings |
| Notification access | When you allow it, or `./build.sh install` | Android Settings, Notification access, Broady |
| System screen brightness | When you move the brightness slider | Move it again, or set it in Android Settings |

**Switch back to the stock launcher before you uninstall Broady**, and before you revoke the ADB key.
On NWD firmware the property otherwise keeps naming an app that is no longer there.

From a computer, switching back and uninstalling looks like this. The `setprop` line is for NWD
firmware only:

```bash
adb shell setprop persist.nwd.launcher.default com.android.launcher
adb shell cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME   # find the stock launcher
adb shell cmd package set-home-activity <package>/<activity>
adb uninstall io.github.eatheun.broady
```

## Permissions, and why each is needed

| Permission | Why |
|---|---|
| Fine and coarse location | The speedometer, the live map and the weather all need your position. It is read only while Broady is in front. The speedometer uses it on the unit only; the map and the weather send it out as described in [Privacy](#privacy). |
| Internet | To download map tiles from OpenStreetMap and current weather from Open-Meteo. |
| Network state | To draw the WiFi status icon in the sidebar, and to download map tiles only when the unit is online. |
| Bluetooth | To draw the Bluetooth status icon in the sidebar. |
| Modify system settings | So the brightness slider changes the system brightness, not just Broady's own window. Without it the slider still works, but only for Broady's window. |
| Notification access | To read media sessions (title, artist, cover) and the navigation notifications of Google Maps, Waze, Sygic and OsmAnd. Other apps' notifications are not read. |

You grant three of them yourself: location, modify system settings and notification access. Each is
optional: the screen still works without it, and only the feature that needs it is limited or
unavailable. Settings (**Pengaturan**) has a row for each, with its status and a button to grant it:
**Lokasi (GPS)**, **Ubah kecerahan layar** and **Akses notifikasi**. Android grants Internet, network
state and Bluetooth when Broady is installed, so they have no row there.

## Privacy

- No account, no ads, no analytics, and no Broady server. Nothing is collected.
- The speedometer uses your location on the unit only. The map and the weather send it to the
  services below. They start once you allow location, and there is no separate switch for them; if you
  do not allow location, none of it is sent.
- The map downloads 256 px tiles for the area around the car from the OpenStreetMap tile server, so
  that server can tell roughly where the car is. Tiles are kept in an 8 MB memory cache and a disk
  cache that lives 7 days and is trimmed to about 40 MB.
- For the weather, your coordinates rounded to 4 decimals (about 11 m) go to
  [Open-Meteo](https://open-meteo.com), at most every 30 minutes, or sooner when you move more than
  10 km.
- The city name comes from Android's own Geocoder, which gets the same position and may look it up
  through a network service on the unit.
- The only other connection is the optional USB debugging one to the unit's own ADB, which the "make
  it the main display" button (**Jadikan utama**) uses and which stays on 127.0.0.1.
- Map tiles are © OpenStreetMap contributors and the attribution is drawn on the map.

## Checks

GitHub Actions runs on every pull request and on `main`:

- Build the APK and run the unit tests.
- Fail if any test class ended up inside the APK.
- Take screenshots of the three screens in both themes on an Android 10 emulator at 1280x720 and
  upload them as an artifact.

The workflow asks for read-only permissions and holds no secrets.

## Before you drive

Use this at your own risk. The software is provided "as it is", without any warranty (see
[LICENSE](LICENSE)).

> Test with the car parked. After installing Broady, check that all of these still work: the
> reversing camera, Bluetooth phone calls, audio and the steering wheel buttons, navigation, and the
> Home button taking you back home. Do not use the screen while the car is moving.

## Credits

- [GoldenDash](https://github.com/agungpmbd/goldendash) by agungpmbd (MIT): the project Broady began
  as a fork of.
- [KlikDash](https://github.com/ashafizullah/klikdash) (MIT): the inspiration for the lightweight
  no-Gradle launcher approach on NWD head units, its build method, the ISRG root certificates for
  Android 7.0, and the local ADB client used by the "make it the main display" button (**Jadikan utama**).
- [Material Icons](https://fonts.google.com/icons) by Google (Apache 2.0) for the interface icons.
- [OpenStreetMap](https://www.openstreetmap.org/copyright) (data © OpenStreetMap contributors, ODbL)
  for the map.
- [Open-Meteo](https://open-meteo.com) (CC BY 4.0) for the weather.

Broady is not affiliated with NWD, Google, Waze, Spotify or any other brand mentioned here. All
trademarks belong to their owners.

## Licence

[MIT](LICENSE) © 2026 agungpmbd

See [CONTRIBUTING.md](CONTRIBUTING.md) for how to build, test and report, and
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for how the code is put together.
