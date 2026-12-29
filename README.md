# Broady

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

## State today

This is version 0.4.0. The home screen works, and one head unit family has unit-specific handling.
Unit tests cover the pure rule classes listed in
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#what-is-tested); the screens themselves are checked with
screenshots taken on an Android 10 emulator in CI. The interface is in English, with eleven more languages to
download; see [Languages and accessibility](#languages-and-accessibility) below.
Released versions, each with an APK to install, are on the [release page](https://github.com/Eatheun/broady/releases).
While none is listed there, [build the APK from source](#build).

The code is split into `core`, `ui`, `cards`, `units` and `arcade`, beside the parts kit in `kit/`, and unit-specific code has one home in
`units`; [docs/ADDING_A_UNIT.md](docs/ADDING_A_UNIT.md) says how to add another head unit. Themes and
custom cards are built: the theme and Home layout come from files, and a custom card is HTML, CSS and
JavaScript in one folder, with the format in [docs/CUSTOM_CARDS.md](docs/CUSTOM_CARDS.md). The vision,
the principles and the scope are in [docs/VISION.md](docs/VISION.md).

## What is on the home screen

Names below are the English on-screen labels; the interface language is a choice in Settings, as
described under [Languages and accessibility](#languages-and-accessibility).

| Card | What it does |
|---|---|
| Shell | Home's one bar, on the edge its layout names, across the top in the built-in layout: Home, Maps, music, All Apps and Settings as icons, the clock and date, the current weather, a Volume and a Brightness button, and the WiFi and Bluetooth status. A layout may also give it favourites, the same apps in the same order as the Shortcuts card, and a minus and a plus for the volume, as Dock does. Weather comes from [Open-Meteo](https://open-meteo.com) (free, no API key), refreshed at most every 30 minutes or when you move more than 10 km, and no longer shown once it is 3 hours old. |
| Volume and brightness | The shell's Volume and Brightness buttons each show their level and open a tall slider to drag. A tap beside it closes it. A tap on the slider moves the level one step toward the tap, and a drag starts from the current level, so the level never jumps. Both follow changes made elsewhere, from a knob, the steering wheel or the system. A minus and a plus in the shell move the volume by the same step for each tap. On an NWD head unit Broady asks the firmware for its real volume, as the unit's own slider does, one level at a time, and leaves it alone during a call. That request was tried on a K2401 and works; how the volume follows a drag is not tested on the unit yet. |
| Map | The map fills the screen and the cards float over it; in Column it is a card of its own beside them. It is centred on your position, with a car marker, and the last position is kept, so the map shows it as soon as the unit starts, even with GPS off. Broady ships no map tiles: with no tile source set, the map is a plain backdrop in the theme's map colour with the car marker. With a source you set in `tiles.json` (below), it shows those tiles, muted in the theme's colours. It draws again only when the picture changes, so a parked car costs no map frames. |
| Turn | The turn instruction from Google Maps, Waze, Sygic or OsmAnd notifications, shown while navigation runs. Tap it to open the navigation app. A Google Maps route line cannot be drawn: Android does not let a launcher show another app's screen. |
| Speed | Speed from GPS on a 0-140 km/h ring, with the number in km/h or mph as chosen in Settings. It shows a dash in an empty ring when the GPS signal is lost (a tunnel, a basement) instead of 0 or a stale number. Beside it is what the navigation app says about the trip. Tap it to open the navigation app, or, without notification access, Android's page to allow that. |
| Shortcuts | Four app icons in a 2x2 grid as wide as the card, with room for their names. Tap the title bar to fold them away or bring them back. Tap the pencil, or long-press an icon, to change them. An unset slot falls back to a matching app on the unit. Six can be saved: the apps you picked are shown before the unset ones, in the order they are saved, and one that does not fit stays saved. Clear a shown one to bring it up, or see all six with Add to Shortcuts in All Apps, which marks the ones not on the Shortcuts card. |
| Player | Album cover, title, artist, progress and previous/play/next controls for any app that publishes a media session (Spotify, YouTube Music, radio, and so on). The like button appears when the playing app offers one. With no player open, previous, play, next and the Music button each open the app that played music last, or a fallback player when none is recorded. |

All Apps, Settings and the arcade carry the same shell, on the same edge with the same items, so there is one way
around. Settings puts a shell on the start edge on the left or on the right.

All Apps lists up to six apps you opened last, then the rest A-Z, in a paged 6x2 grid. It has All,
Navigation, Media and System tabs, a mini player, and a Manage menu that can sort by most opened
instead and brings hidden apps back. Long-press an icon to add it to a shortcut, open its app info,
or hide it. Search works only while GPS says the car stands still: it is off while the car moves and
while the speed is unknown, as in a tunnel or with location off. It finds a name with or without its accents.

Settings holds the theme: Light, Dark, or Auto, which is dark from sunset to sunrise at the last GPS
position, worked out on the unit with no network, and from 18:00 to 06:00 until there is a position.
Auto is also dark whenever Android's night mode is on, which some head units switch on with the
headlights; no unit has been checked to do so yet. It also holds the Home layout, on a
page with a preview of each and, while one with the bar down the side is in use, the side it is on (left or right),
the speedometer (km/h, mph or off), the text size, high contrast, reduced motion and language choices
described under [Languages and accessibility](#languages-and-accessibility), and Permissions, which
opens a page with a row for each permission you grant yourself, its current status and a button to
grant it or take it back. On a 1280x720 screen each page fits without scrolling.

The Advanced switch, on the last page of them, is off by default. The page has a Custom cards row, whose long press
turns every custom file off, an Arcade row, a Developer mode row that skips card approvals until the next restart, a
USB debugging row that warns while USB debugging is on, and the unit report. While the switch is off the rows can be read
but not used, except for USB debugging while it is on, so that you can always turn that off. While it is off, too, no
[custom card](docs/CUSTOM_CARDS.md) is loaded, and its files and approval are kept. A unit that
already had an approved card or a card folder before the switch existed starts with it on.

The Arcade row puts a button for the arcade in the bar, right after All Apps, or a tile in All Apps where the bar
has no room. The arcade has three small games for passengers: Gem Swap (line up three), Brick Break and
Liquid Tubes. A game waits when it is left and is carried on later. The games run at any speed, with the next
turn beside them while a route is on. The driver can see this screen too, so check the rules on games in the
car where you drive. Nothing of the arcade is loaded until it is opened; [docs/ARCADE.md](docs/ARCADE.md)
says how it works and how to add a game.

The Custom cards row can also be used with Advanced off while recovery mode is on: after three crashes
within ten minutes Broady turns every custom file off, your theme, layout and map tiles too, and the
switch in that row turns them back on.

After a fresh install, Broady first shows its languages by their own names, the one of the unit in front. Pick one and go
on with the arrow: English is there at once, and any other is downloaded. When it does not come, Broady says so, goes on in
English and tries again later. Then a first-run card over the whole screen asks for the three things Home needs: to be the
home screen, location, and notification access. Each is one tap on the card, then Android's own
confirmation, and Done closes the card, so with the two for the language Home works after six taps in Broady. The card also offers
three Home layouts, each with a preview: Solid, with one bar across the top; Dock, with a bar along the
bottom and your favourite apps in it; and Column, with everything on the driver's side beside an open map. A
tap puts one on Home, and Layout in Settings changes it later. If
Android later takes back one of the three, the card comes back once, and Done lets it be.

Broady comes in seven palettes, Stone, Clay, Honey, Fern, Lake, Dusk and Wattle, each by day, by night and in high
contrast. Colours in Settings shows a small Home in each, and a tap puts one on every screen.

The look itself ships as small files rather than as numbers in the code: `res/raw/palettes.css` for
the colours, and a layout file for Home's bar, backdrop and cards, placed on a
grid that fills the screen. A head unit can be given colours and fonts of its own with a `theme.css` in
`Android/data/io.github.eatheun.broady/files`, and layouts of its own in the `layouts` folder there, which
Layout in Settings then offers beside the three. Without that file, or with a damaged one, the
palette is all there is, and a layout that is damaged or does not fit the screen falls back to Column, instead of
stopping the launcher. [docs/THEMING.md](docs/THEMING.md) and [docs/LAYOUTS.md](docs/LAYOUTS.md) have every rule
and field, with examples to copy, and show how to add your own CSS and scripts.

The map's tiles come from a third file in that folder, `tiles.json`, which names a tile provider you
choose, with your own key if it needs one, or tiles you keep on the unit. Broady ships no tile source
and no key. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#map-tiles) for the file.

## Languages and accessibility

English is in the app. Eleven more languages can be downloaded: Bahasa Indonesia, Deutsch, Español, Français, Italiano,
Português (Brasil), Tiếng Việt, Русский, தமிழ், 日本語 and 简体中文. The Language row in Settings opens a page with all of
them by their own names. Download gets one, and Broady changes to it as soon as it is there; from then on it needs no
internet. Without internet, or with a wrong date on the unit, the row says that it failed, and Broady tries again by itself
once there is a network or another date. A downloaded language can be taken off the unit again, and one that a new version of
Broady has better texts for is updated. The page can also follow the unit's own language: then Broady is in it once it is
downloaded, and in English until then. A language the unit has no letters for is not offered.

Dates and app sorting follow the chosen language. The time format, 12 or 24 hours, follows the unit. The speed unit starts from the
region set on the unit itself - mph in the United States, the United Kingdom, Liberia and Myanmar,
km/h everywhere else - and a choice in Settings always wins. A right-to-left language mirrors the
layout. A shell on the start edge stays on the side chosen in Settings, and the map, the speedometer
and the player controls keep their direction.

Settings also holds the accessibility choices: text size (normal or larger), a high-contrast
theme for bright sunlight, and reduced motion. Every control that has no readable text carries a
spoken description, the volume and brightness level tracks are exposed as proper adjustable
controls with their value, and Broady lays its own screens out with text of at least 24 units and
touch targets of at least 76 units, its dialogs and messages too (a question too long for the screen gets
smaller text, of at least 16 units, and the map's credit line for its tile provider stays small fine print), a unit being a pixel on a 1280x720 screen at
160 dpi. Every screen keeps those sizes on any head unit, but for a Home from a layout file of the old format 1:
that is laid out for 1280x720 and scaled to fit, so on a screen of fewer units, such as 1024x600, it comes out smaller.
The automated checks cover translations, spoken descriptions, the text and target sizes on Home, and the
target sizes on two pages of Settings, the first and Advanced. The Home size check measures a format 1 Home in 1280x720 stage units, before it is scaled, so
it passes a format 1 Home that comes out smaller on such a screen. A screen reader pass on a real
head unit is still to be done, so treat accessibility as not fully checked yet.

Each of these languages has a short page of its own, linked at the top of this file.
[CONTRIBUTING.md](CONTRIBUTING.md#languages-to-download) says how to add a language and how to correct a text.

## What works on which unit

Broady needs Android 7.0 or newer (`minSdkVersion 24`) and targets Android 10. Positions are written
in units, one density-independent pixel each unless the screen would then be smaller than 1024x600
units, or larger than 1600x900 in both directions. Home's layout fills the screen on a grid, and every other
screen fills it too.

| Unit | Status |
|---|---|
| Android 10 emulator, 1280x720 | Checked automatically: CI builds the app, runs the unit tests and the string checks, fails on a control without a spoken description, and takes screenshots of Home, All Apps, Settings and the arcade in English, Indonesian, a right-to-left test language, the dark theme, at the largest text size and in high contrast on every pull request. It also opens each curated Home layout at 1280x720, 1280x672 and 1024x600 and fails when two controls overlap. |
| Units running NWD K2401 firmware | The firmware the head-unit-specific code was written for. It is the only one with special handling today. |
| Any other Android head unit | Nothing unit-specific applies, so it gets the generic Android paths: the standard Home app choice and the standard Android volume. Not tested yet. |

Broady itself has been tried on one head unit so far, the first row below. The other reports were
made for GoldenDash, before the fork:

| Unit | Tried with | Report |
|---|---|---|
| NWD K2401, 1280x720 | Broady 0.3.0, 2026-12-25 | Home, All Apps and Settings open, brightness changes the screen, and Home brings Broady back from another app. The volume request was tried later and works; how the volume follows a drag is not tested on the unit yet. |
| Audioteq AQ-A9 (NWD K2401) | GoldenDash | Home, player, turn hints and brightness tested. Volume not tested. |
| Peerless AI Box (Cello Audio) | GoldenDash | Reported working by a user. |

The NWD handling covers two things: choosing the launcher at boot and setting the unit's real
volume through the firmware's own volume request. Unit-specific code lives in one package, `units`,
and [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md#units) says where each part is;
[docs/ADDING_A_UNIT.md](docs/ADDING_A_UNIT.md) is the guide for another unit.

Reports from other head units are welcome. Settings, Advanced has a Unit report row whose Copy button puts a plain
summary of the head unit on the clipboard, with no location, accounts or network details in it.
[Open an issue](https://github.com/Eatheun/broady/issues) with that report, the unit model, the
screen size and the Android version, and leave out anything private - see
[CONTRIBUTING.md](CONTRIBUTING.md).

## Build

You need a JDK (17 or newer), an Android SDK with `build-tools` and one `platforms/android-*`
installed, the `zip`, `openssl` and `perl` commands, and `adb` on the PATH for installing. Point
`ANDROID_HOME` at the SDK.

```bash
export ANDROID_HOME=/path/to/android-sdk
./build.sh          # -> build/broady.apk
./test.sh           # run the source checks, download pinned JUnit, then run the unit tests
```

`build.sh` runs aapt2, javac, R8, zip, zipalign and apksigner directly. There is no Gradle and no
wrapper to download. [CONTRIBUTING.md](CONTRIBUTING.md#test) describes the unit tests.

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

The version is in the file `version`. [docs/RELEASING.md](docs/RELEASING.md) says how a release is made and published.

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
commands in [the undo section](#what-broady-changes-on-the-unit-and-how-to-undo-it).

Once is enough; the choice is stored. The same button, now shown as active, goes back to the stock
launcher.

With ADB from a computer, which also grants the permissions in one go:

```bash
adb connect <your-head-unit-ip>:5555
./build.sh install
```

To update Broady, install the new APK over the old one. Settings, shortcuts and the theme are kept. Android refuses an
APK signed with another key, such as a released version over a build of your own: then
[go back to the stock launcher](#what-broady-changes-on-the-unit-and-how-to-undo-it), uninstall Broady and install the new
one. That loses the settings.

The application ID is `io.github.eatheun.broady`. It stays the same for good, so a new Broady APK
signed with the same key installs over the Broady you already have.

### Coming from GoldenDash

Broady has its own application ID, so it does not update GoldenDash: it installs as a separate app
beside it. GoldenDash's settings, shortcuts and permissions are not carried over, so set them again
in Broady, including the "Make home screen" row.

## What Broady changes on the unit, and how to undo it

Broady does not remove, disable or change other apps. A custom card you allow to set the volume or
brightness, or to run system commands, can change more (see
[docs/CUSTOM_CARDS.md](docs/CUSTOM_CARDS.md#permissions)). This is everything Broady itself changes:

| Change | When | How to undo it |
|---|---|---|
| NWD default launcher, `persist.nwd.launcher.default=io.github.eatheun.broady` | The "Make default" button on the "Make home screen" row, or `./build.sh install` | Tap the same button, now shown as active, and confirm with Go back, or run the `setprop` command below |
| Android's Home app choice | The same button, `./build.sh install`, or your own choice in Android Settings | Android Settings, Apps, Default apps, Home app |
| Broady's ADB key | When you tick "Always allow" under "Allow USB debugging?" | Developer options, Revoke USB debugging authorizations. This also removes the computers you allowed. Turn USB debugging off too if you do not need it |
| Location permission | When you allow it, or `./build.sh install` | Android Settings, Apps, Broady, Permissions |
| Modify system settings permission | When you allow it, or `./build.sh install` | Android Settings, Apps, Broady, Modify system settings |
| Notification access | When you allow it, or `./build.sh install` | Android Settings, Notification access, Broady |
| System screen brightness | When you change the brightness level | Change it again, or set it in Android Settings |
| Volume | When you change the volume level | Change it again, in Broady or with the knob or the steering wheel buttons |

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
| Fine and coarse location | The speedometer, the map, the weather and the Auto theme all need your position, and search in All Apps needs the GPS speed. It is read only while Broady is on screen, also when a small window covers part of it. The speedometer, the Auto theme, the map and search use it on the unit only; the weather, and a map tile source on the internet if you set one, send it out as described in [Privacy](#privacy). |
| Internet | To download current weather from Open-Meteo, and map tiles from the tile source you set, if it is on the internet; to download a language you choose; and for a custom card you add, to reach the sites its `card.json` lists. |
| Network state | To draw the WiFi status icon in the shell, to download map tiles only when the unit is online, and to try a language again once it is. |
| Bluetooth | To draw the Bluetooth status icon in the shell. |
| Modify system settings | So the brightness control changes the system brightness, not just Broady's own window. Without it the control still works, but only for Broady's window. |
| Notification access | To read media sessions (title, artist, cover) and the navigation notifications of Google Maps, Waze, Sygic and OsmAnd. Other apps' notifications are not read. |

You grant three of them yourself: location, modify system settings and notification access. Each is
optional: the screen still works without it, and only the feature that needs it is limited or
unavailable. Settings, Permissions has a row for each: Location (GPS), Change screen brightness and Notification
access. Its button says Allow while the grant is missing and Allowed once it is there. Only Android can give a grant or
take one back, so both lead to Android's own question or page for it. Android grants Internet, network state and
Bluetooth when Broady is installed, so they have no row there.

## Privacy

- No account, no ads, no analytics, and no Broady server. Nothing is collected.
- The speedometer, the Auto theme, the map and search in All Apps use your location on the unit only.
  The weather, and a map tile source on the internet if you set one, send it to the services below.
  They start once you allow location, and there is no separate switch for them; if you do not allow
  location, none of it is sent.
- The last position is kept in Broady's private data on the unit, so the map and the Auto theme have
  it at the next start, even with GPS off. It is used only while location is allowed, and only on the
  unit by the map and the Auto theme: the weather waits for a live fix. If you set a tile source on
  the internet, the map may ask it for the tiles around that saved position.
- Broady ships no map tile source. If you set one on the internet in `tiles.json`, the map downloads
  tiles for the area around the car from it, with your key if the file gives one, so that
  provider can tell roughly where the car is. The tiles around the screen are kept in memory, and all
  of them in a disk cache that is trimmed to about 40 MB; one older than 7 days is asked for again.
  Tiles kept on the unit send nothing.
- For the weather, your coordinates rounded to 4 decimals (about 11 m) go to
  [Open-Meteo](https://open-meteo.com), at most every 30 minutes, or sooner when you move more than
  10 km.
- The city name comes from Android's own Geocoder, which gets the same position and may look it up
  through a network service on the unit.
- A custom card you add can reach the sites its `card.json` lists, and through WebRTC other hosts too;
  the approval prompt names the sites, says that they can run code with the card's permissions and, for
  a card that reads the speed, music, weather or navigation, warns about this. Broady installs no custom card. See
  [What a card can reach](docs/CUSTOM_CARDS.md#what-a-card-can-reach).
- A language you choose is downloaded from this project's files on GitHub, and so is the list of the languages there are,
  when you open the Language page. GitHub then sees the internet address of the unit and which language was asked for,
  and nothing else about you or the car. The app checks that each file is the very one the project signed. With English,
  and as long as that page stays closed, nothing is asked for.
- The only other connection is the optional USB debugging one to the unit's own ADB, which the button
  on the "Make home screen" row and a custom card's system commands use, and which stays on 127.0.0.1.
- The map draws the attribution that your tile source's file gives; most providers require one.

## Checks

GitHub Actions builds the app, runs the unit tests, fails on a missing translation, fails on a control
without a spoken description, and takes emulator screenshots in several languages on every pull request
and on `main`. [CONTRIBUTING.md](CONTRIBUTING.md#ci-checks) lists each check.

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
