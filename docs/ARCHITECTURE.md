# Architecture

How the code is put together today. Plans for a different shape are at the end of this file and in
[VISION.md](VISION.md); everything before that section describes what is in the repository now.

## Shape

One Android package, `io.github.eatheun.broady`, 35 small Java files and no libraries. There is
no Gradle: `build.sh` calls `aapt2`, `javac`, `d8`, `zip`, `zipalign` and `apksigner` directly,
and `test.sh` calls `javac` and the JUnit runner. Everything the app needs is in the APK; nothing is
downloaded at run time except map tiles and weather.

```
AndroidManifest.xml        the HOME activity and the notification listener service
build.sh                   build, and optionally install over ADB
test.sh, test/             unit tests, outside src/ so they never reach the APK
ci/, .github/workflows/    build, unit tests, string checks and emulator screenshots on GitHub Actions
res/                       vector icons, the strings, the theme, the network security config, ISRG roots
src/io/github/eatheun/broady/
```

## The one activity

`HomeActivity` is the app's only activity and it is the HOME activity. It holds three screens - Home,
All Apps and Settings - plus the sidebar, all inside a single 1280x720 "stage" that is scaled to the
real screen. Switching screens only changes visibility, so there is no activity transition and no
second activity to bring back.

The stage is rebuilt from scratch when the screen size changes, when the theme changes, when the menu
position changes, when the speedometer is shown or hidden, when the language, speed unit, text size,
high contrast or reduced motion choice changes, and when the unit's own locale changes. That is cheap
because building a screen is only adding views, and it keeps the code free of incremental-update bugs.

`onResume` starts the GPS and the media watch, `onPause` stops the GPS, and pressing HOME while
Broady is already in front goes back to the Home screen.

## Layout and theme

Every position in the code is written in 1280x720 design units and turned into pixels by `Ui.px()`,
which scales by the smaller of the width and height ratios. The numbers in the source therefore match
the mockup on any landscape screen.

`Ui` also holds the theme. Colours are tokens (`TEXT`, `ACCENT`, `CARD_T`, and so on) that `Ui.theme()`
sets for Light or Dark, with stronger values on top when high contrast is on. Views read the tokens
when they are built, which is why changing the theme means rebuilding the interface rather than
repainting it. The card gradients, glass panels and ripples are all built in `Ui`, so a card is a
layout plus a few `Ui` calls.

`SilkBackground` draws the whole-screen background once into a bitmap when the size or the theme
changes, so an idle screen costs no CPU. The Dark theme can use an optional
`res/drawable-nodpi/wall_dark.jpg`; without that file it draws fabric folds instead. The file is
looked up by name, not by resource id, so the build works without it and git ignores it.

The interface language is a choice in shared preferences, not a system setting: `Ui.locale` reads
it, `HomeActivity.applyLocale` points the resources at it, and `Ui.rtl` decides the layout direction
from it. The system overwrites the resources on every configuration change, so `HomeActivity` points
them at the language again each time. A right-to-left language mirrors the layout because `Ui.at`
measures x from the right edge and the stage is set to right-to-left. The menu bar keeps its physical
side, and the map, the speedometer and the player controls keep their direction. The labels live in
`res/values/strings.xml` (English, the default) with `res/values-in/strings.xml` (Indonesian) as the
first translation. `build.sh` writes the list of languages into `build/gen` as `Languages.java`, from
the `res/values-*` folders that hold a `strings.xml`; there is no list to keep by hand.

At the large text size, `Ui.add` lets a text box that is too low grow upwards, and `Ui.textIn` holds a
long line back to what fits its box.

## Cards

A card is a `FrameLayout` subclass that builds its own children. `HomeScreen` is six lines that place
them: the clock card, the drive card, the shortcuts card, the player card, and the two sliders.

- `ClockCard`, `Clock`, `WeatherIcon`, `Weather` - the clock, the date, the weather icon and the
  current weather.
- `DriveCard`, `SpeedGauge`, `Nav`, `LiveMap`, `Tiles`, `TilesCache`, `MapDecor` - the speedometer,
  the live map and the turn instruction.
- `ShortcutsCard`, `Shortcuts`, `AppPicker` - the six shortcuts.
- `MediaCard`, `MiniPlayer`, `Controls`, `Media` - the player.
- `SliderCard`, `VolumeSteps` - volume and brightness.

## Where the data comes from

- `Loc` reads GPS fixes and is only running while home is in front. `GpsSpeed` turns a fix into a
  speed and treats a fix older than four seconds, or one that is not from GPS, as no speed at all.
- `Tiles` downloads 256 px map tiles from the OpenStreetMap tile server. It keeps them in an 8 MB
  memory cache and a disk cache that lives 7 days and is trimmed to about 40 MB. One download thread
  works through a queue of at most 24 tiles, newest first, because the car keeps moving. `TilesCache`
  holds the queue, the ages and the retry delay as pure rules; `LiveMap` turns light tiles into dark
  ones with a colour matrix.
- `Weather` asks Open-Meteo for the current weather at most every 30 minutes, or when the position has
  moved more than 10 km, and keeps the last result so it shows immediately after a restart. The city
  name comes from Android's own Geocoder.
- `Media` follows the active media session for the player card and the mini player, and remembers the
  app that played music last so the play button has somewhere to go when nothing is playing.
- `NotifListener` is a notification listener service used for exactly two things: media sessions and
  the navigation notifications of Google Maps, Waze, Sygic and OsmAnd. `NotifText` picks the distance
  out of that notification text as a pure rule.
- `Apps` loads the installed app list on a background thread, sorts it, categorises it and reloads it
  when an app is installed, updated or removed.

## Preferences

User settings live in shared preferences, one file per area: `ui` (theme, menu position,
speedometer, language, speed unit, text size, high contrast, reduced motion, and the previous NWD
launcher property so it can be restored), `shortcuts`, `apps` (hidden apps, sort order and how often
each app was opened), `media` (the app that played last), `volume` (the learned MCU maximum and
method), and `weather` (the last result).

## Unit-specific code

Three places know about one particular head unit today:

- `HomeSwitch` changes the `persist.nwd.launcher.default` property, because NWD firmware picks the
  launcher from that property at boot rather than from Android's Home app choice. It runs the command
  through `LocalAdb`, the unit's own ADB on 127.0.0.1:5555, so it needs no computer. `LocalAdb`
  speaks the ADB wire protocol and its authentication is adapted from KlikDash's `Tweaks.java`.
- `SliderCard` and `VolumeSteps` step the MCU volume, because on that firmware the Android volume is
  locked at maximum and the real volume is stored by the MCU. `SliderCard` also watches the MCU value
  and a unit-specific volume broadcast, because the knob changes it without an Android broadcast.
  `VolumeSteps` holds the stepping rules as pure code and remembers which method moved the volume.
- `build.sh install` sets the same property after installing, which is the computer-driven way of
  doing what the button does.

Everything else goes through ordinary Android APIs, so another unit gets the generic behaviour.

## What is tested

`test.sh` compiles and runs the pure rule classes only, because they hold the logic that is easiest to
break and needs no device:

- `NotifText` - picking the distance out of a navigation notification.
- `GpsSpeed` - when a fix counts as a speed.
- `TilesCache` - the request queue, retry delay, age and disk trimming.
- `VolumeSteps` - the order of the volume methods and what is learned from them.
- `Weather` - WMO weather codes to icon shapes and to the keys of the translated texts.

The screen itself is checked in CI by the emulator screenshots - in English, Indonesian, a
right-to-left test language, the dark theme, at the largest text size and in high contrast - and by the
checks that fail on a missing translation or a control without a spoken description, not by unit tests.
A screen reader pass on a real head unit is still to be done.

## Planned split

The single package is small enough to restructure safely, and the plan is to split it into four
modules so that unit-specific code has one home and optional parts stay out of the way:

- `core` - media, location, weather and the app list, with no views.
- `ui` - the design units, the theme tokens, the view builders and the background.
- `cards` - the built-in cards, and later the custom ones.
- `units` - one `Unit` interface, a `GenericUnit` for any Android unit, and one implementation per
  real head unit holding everything specific to it.

`HomeSwitch` and the MCU volume code move into `units`. The split is a plan, not a description of the
code today.
