# Broady

[![CI status](https://github.com/Eatheun/broady/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Eatheun/broady/actions/workflows/ci.yml) [![Latest release](https://img.shields.io/github/v/release/Eatheun/broady)](https://github.com/Eatheun/broady/releases) [![Licence: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE) [![Android 7.0 or newer](https://img.shields.io/badge/Android-7.0+-green.svg)](docs/UNITS.md)

**English** | [Bahasa Indonesia](README.id.md) | [Deutsch](README.de.md) | [Español](README.es.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Tiếng Việt](README.vi.md) | [Русский](README.ru.md) | [தமிழ்](README.ta.md) | [日本語](README.ja.md) | [简体中文](README.zh-CN.md)

Broady is a light, free and open source launcher for Android car head units. It replaces the stock
home screen with one dashboard: a map across the whole screen; the clock, the weather and
volume and brightness buttons along the top; and, floating over the map, a GPS speedometer,
turn-by-turn instructions from the navigation app, a player card for any music app and four shortcuts
you choose. Everything is reachable with a thumb, without opening another app.

It began as a fork of [GoldenDash](https://github.com/agungpmbd/goldendash) by agungpmbd. The fork
and its history are kept; this project is a clean-out and a fresh direction, not a rewrite.

- Written in plain Java. No libraries, no Gradle, no Kotlin. The APK is 227 KB.
- Needs Android 7.0 or newer. Every screen fills any landscape screen, with no letterbox.
- No account, no ads, no analytics, and no server of its own.
- MIT licensed.

![Home by day in the Solid layout: the bar along the top with clock, weather, volume and brightness; the speedometer, the player and four shortcuts as cards.](docs/screenshots/home-day.png)

## Screenshots

| | |
|---|---|
| ![The same Home by night, light text on black.](docs/screenshots/home-night.png)<br>Home by night | ![A turn instruction at the top left: 300 m, turn at Example Street, with an arrow to the left; arrival time and time left beside the speedometer.](docs/screenshots/turn.png)<br>A turn instruction |
| ![The Dock layout: speedometer and player at the left, an open map at the right, the bar along the bottom with favourite apps.](docs/screenshots/layout-dock.png)<br>The Dock layout | ![The Column layout: a narrow bar down the left side, speedometer and player beside it, an open map at the right.](docs/screenshots/layout-column.png)<br>The Column layout |
| ![The Colours page with seven palettes: Stone, Clay, Honey, Fern, Lake, Dusk and Wattle.](docs/screenshots/colours.png)<br>Seven palettes | ![The Settings page with theme, speedometer, layout, language, text size, reduced motion, high contrast, permissions, colours and advanced.](docs/screenshots/settings.png)<br>Settings |

Pictures of version 0.4.0 on an Android 10 emulator, without map tiles.

## What it does

- A map fills the screen, with the clock, the weather and volume and brightness buttons along the top, and cards floating over it. Broady ships no map tiles: without a tile source you choose, the map is a plain backdrop.
- A player card for any app that publishes a media session.
- Turn-by-turn instructions from the navigation app.
- A GPS speedometer, in km/h or mph as chosen in Settings.
- Three home layouts, Solid, Dock and Column, and seven palettes.
- Eleven more languages to download.
- Custom cards as HTML, CSS and JavaScript in one folder.

See [What is on the home screen](docs/HOME_SCREEN.md) for every card and screen.

## State today

This is version 0.4.0. The home screen works, and one head unit family has unit-specific handling.
Unit tests cover the pure rule classes listed in
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#what-is-tested); the screens themselves are checked with
screenshots taken on an Android 10 emulator in CI. The interface is in English, with eleven more languages to
download; see [Languages and accessibility](docs/LANGUAGES.md).
Released versions, each with an APK to install, are on the [release page](https://github.com/Eatheun/broady/releases).
While none is listed there, [build the APK from source](#build).

## Install

Get the APK first:

- **A released version:** download `broady-<version>.apk` from the
  [release page](https://github.com/Eatheun/broady/releases). To check the download, get the `.sha256` file beside it too and
  run `sha256sum -c --ignore-missing broady-<version>.sha256` in the folder with both.
- **From source:** while no version is listed there, or for a build of your own, follow [Build](#build). The APK is
  `build/broady.apk`.

Then install it from a USB stick; the unit needs no computer for this:

1. Copy the APK to the stick.
2. On the head unit, open the APK with a file manager, tap INSTALL, then OPEN. Allow installs from
   unknown sources if it asks.
3. Pick a language and go on with the arrow. Then, on the first-run card, tap the button on each row and
   confirm in Android's own screen: Make home screen, so Broady shows every time the unit starts;
   Location; and Notification access, for the player card and turn instructions. Then tap Done.
4. Open Settings, Permissions in Broady and use the Change screen brightness row, so the brightness
   control covers the whole system. That page also has a row for each grant you skipped on the card.
5. With the car parked, run the checks in [Before you drive](#before-you-drive) below.

With another home app installed that cannot run before Android unlocks the unit, Android may ask for the
home app once after each restart: choose Broady and Always. If the question closes without an answer,
Android asks again at the next HOME press; choose them again. Removing that app avoids the question.

On NWD firmware the unit picks its launcher from the `persist.nwd.launcher.default` property at boot,
not from Android's Home choice, so until you make Broady the home screen it goes back to the stock
launcher every time the car starts. The "Make default" button on the "Make home screen" row changes
that property through the unit's own ADB, with no computer:

1. Turn on USB debugging: Android Settings, About device, tap Build number seven times, then
   Developer options, USB debugging.
2. Tap the button on that row in Broady's Settings, Permissions.
3. When "Allow USB debugging?" appears, tick "Always allow", then tap OK.

If a message mentions port 5555 (common on Android 11 and later), the unit has not opened its ADB to
apps. From a computer that already reaches the unit over ADB, by USB cable or wireless debugging, run
`adb tcpip 5555` once and tap the button again, or run `./build.sh install` instead. If the message
appears when you switch back to the stock launcher, run `adb tcpip 5555` the same way, or use the
commands in [the undo section](docs/UNDO.md).

Once is enough; the choice is stored. The same button, now shown as active, goes back to the stock
launcher.

With ADB from a computer, which also grants the permissions in one go:

```bash
adb connect <your-head-unit-ip>:5555
./build.sh install
```

To update Broady, install the new APK over the old one. Settings, shortcuts and the theme are kept. Android refuses an
APK signed with another key, such as a released version over a build of your own: then
[go back to the stock launcher](docs/UNDO.md), uninstall Broady and install the new
one. That loses the settings.

The application ID is `io.github.eatheun.broady`. It stays the same for good, so a new Broady APK
signed with the same key installs over the Broady you already have.

### Coming from GoldenDash

Broady has its own application ID, so it does not update GoldenDash: it installs as a separate app
beside it. GoldenDash's settings, shortcuts and permissions are not carried over, so set them again
in Broady, including the "Make home screen" row.

## Before you drive

Use this at your own risk. The software is provided "as it is", without any warranty (see
[LICENSE](LICENSE)).

> Test with the car parked. After installing Broady, check that all of these still work: the
> reversing camera, Bluetooth phone calls, audio and the steering wheel buttons, navigation, and the
> Home button taking you back home. Do not use the screen while the car is moving.

## What Broady changes on the unit, and how to undo it

Broady does not remove, disable or change other apps. A custom card you allow to set the volume or
brightness, or to run system commands, can change more (see
[docs/CUSTOM_CARDS.md](docs/CUSTOM_CARDS.md#permissions)).

**Switch back to the stock launcher before you uninstall Broady**, and before you revoke the ADB key. On NWD firmware the property otherwise keeps naming an app that is no longer there.

The full list, with the way back for each and the commands for a computer, is in [docs/UNDO.md](docs/UNDO.md).

## Privacy

- No account, no ads, no analytics, and no Broady server. Nothing is collected.
- The weather gets your position once you allow location, and there is no separate switch for it.
- A map tile source on the internet, if you set one, gets your position once you allow location, and there is no separate switch for it.

Looking up the city name, downloading a language and custom cards you add can use the internet too. [docs/PRIVACY.md](docs/PRIVACY.md) says exactly what is sent, where and when.

## Build

```bash
export ANDROID_HOME=/path/to/android-sdk
./build.sh          # -> build/broady.apk
./test.sh           # run the source checks, download pinned JUnit, then run the unit tests
```

See [docs/BUILDING.md](docs/BUILDING.md) for what you need, signing and checks.

## Documentation

| Document | What it is for |
|---|---|
| [HOME_SCREEN.md](docs/HOME_SCREEN.md) | What is on the home screen |
| [LANGUAGES.md](docs/LANGUAGES.md) | Languages and accessibility |
| [UNITS.md](docs/UNITS.md) | Which head units it was tried on |
| [PERMISSIONS.md](docs/PERMISSIONS.md) | Permissions, and why each is needed |
| [PRIVACY.md](docs/PRIVACY.md) | What leaves the unit, where to and when |
| [UNDO.md](docs/UNDO.md) | What Broady changes on the unit, and how to undo it |
| [THEMING.md](docs/THEMING.md) | Colours, fonts, CSS and scripts of your own |
| [LAYOUTS.md](docs/LAYOUTS.md) | Writing a layout of your own for Home |
| [CUSTOM_CARDS.md](docs/CUSTOM_CARDS.md) | Making a custom card, and what it can reach |
| [ARCADE.md](docs/ARCADE.md) | The arcade games |
| [BUILDING.md](docs/BUILDING.md) | Building, signing and checks |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Contributing to Broady |
| [ADDING_A_UNIT.md](docs/ADDING_A_UNIT.md) | Adding a head unit |
| [ARCHITECTURE.md](docs/ARCHITECTURE.md) | How the code is put together, and what is tested |
| [RELEASING.md](docs/RELEASING.md) | Making a release |
| [VISION.md](docs/VISION.md) | The vision, the principles and the scope |

## Credits

- [GoldenDash](https://github.com/agungpmbd/goldendash) by agungpmbd (MIT): the project Broady began
  as a fork of.
- [KlikDash](https://github.com/ashafizullah/klikdash) (MIT): the inspiration for the lightweight
  no-Gradle launcher approach on NWD head units, its build method, the ISRG root certificates for
  Android 7.0, and the local ADB client used by the "Make home screen" row.
- [Material Icons](https://fonts.google.com/icons) by Google (Apache 2.0) for the interface icons.
- [OpenStreetMap](https://www.openstreetmap.org/copyright) (data © OpenStreetMap contributors, ODbL)
  for the map data most tile sources draw from.
- [Open-Meteo](https://open-meteo.com) (CC BY 4.0) for the weather.

Broady is not affiliated with NWD, Google, Waze, Spotify or any other brand mentioned here. All
trademarks belong to their owners.

## Licence

[MIT](LICENSE) © 2026 agungpmbd

See [CONTRIBUTING.md](CONTRIBUTING.md) for how to build, test, report and add a language, and
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for how the code is put together.
