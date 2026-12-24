# Architecture

How the code is put together today. Everything in this file describes what is in the repository now;
the vision, the principles and the scope are in [VISION.md](VISION.md).

## Shape

One Android package root, `io.github.eatheun.broady`, with four sub-packages and no libraries: `core`
(media, location, weather, apps), `ui` (the design units, the theme and the view builders), `cards`
(the built-in cards) and `units` (one `Unit` per real head unit). The activity and the notification
listener stay in the root package, because the manifest names them and a firmware's default launcher
setting follows the activity's name; the screens stay next to them. There is no
Gradle: `build.sh` calls `aapt2`, `javac`, `d8`, `zip`, `zipalign` and `apksigner` directly, and
`test.sh` calls `javac` and the JUnit runner. Everything the app needs is in the APK; nothing is
downloaded at run time except weather, and map tiles from a tile source the owner sets.

```
AndroidManifest.xml        the HOME activity and the notification listener service
build.sh                   build, and optionally install over ADB
debug/                     the Home size check, compiled into a debug build only
test.sh, test/             unit tests, outside src/ so they never reach the APK
ci/, .github/workflows/    build, unit tests, string checks, emulator screenshots and performance checks on GitHub Actions
res/                       vector icons, the strings, the theme, the network security config, ISRG roots
src/io/github/eatheun/broady/
                           HomeActivity, the three screens, NotifListener
src/io/github/eatheun/broady/core/    media, location, weather, apps, tiles, Env: no views
src/io/github/eatheun/broady/ui/      design units, theme tokens, view builders
src/io/github/eatheun/broady/cards/   the built-in cards, and custom/ for HTML cards
src/io/github/eatheun/broady/units/   the Unit interface and one implementation per head unit
```

Views and view builders never go in `core`, and `core` imports nothing from `ui`, `cards` or `units`.
Apart from the generated `R` and `Languages`, the one class it names in the root package is
`NotifListener`, in `Media`: the listener must keep its class name there, because the user's
notification access is tied to it. [ADDING_A_UNIT.md](ADDING_A_UNIT.md) says how to add a head unit.

## The one activity

`HomeActivity` is the app's only activity and it is the HOME activity. It holds three screens - Home,
All Apps and Settings - and one navigation: the shell the layout places, on every screen. A format 2
Home fills the whole window. All Apps, Settings and a format 1 Home live in a single 1280x720 "stage"
that is scaled about its centre to fit the window; the first-run card has a stage of its own, over the
whole window. All Apps and Settings carry the same shell as Home, where Home has it: a format 2 shell
over the window in window units, the same depth, items and text, and a format 1 Home's shell across
the top of the stage. Their content is laid out on the stage to clear it. Switching screens only
changes visibility, so there is no activity transition and no second activity to bring back.

Only what is shown is built. `onCreate` loads, on a background thread, what Home is built from: the
preference files, the crash marks and recovery mode, the user's `theme.css`, `layout.json` and
`tiles.json`, and, with Advanced on, the custom cards that layout names, checked. Until they are in,
the window shows a plain backdrop in the built-in light theme's window colour, which the manifest theme sets; then Home, with its shell, is built once, in the theme and layout
those files give, at the window's size. The log line `Home drawn` (tag `Broady`) marks the first frame
that draws Home, and Broady reports that frame to Android with `reportFullyDrawn`, which logs it as
`Fully drawn`; `ci/perf.sh` times cold starts to it. All Apps, Settings and their shell are built on
their first visit.

Nothing is updated in place: a change builds again only what it touches. When the screen size, the
theme, the language, the text size, high contrast, reduced motion, the custom files switch or the
unit's own locale changes, the stage is rebuilt from scratch with only the screen that is up, and the
others are built on their next visit. Showing or hiding the speedometer, changing the speed unit and
saving a custom card's file rebuild only Home, now if it is up or else on its next visit; changing
the menu position rebuilds All Apps, Settings and their shell, and Home, whose shell follows it when it
is on the start edge. The Advanced switch rebuilds Settings, and Home on its next visit; opening or
closing the Permissions page rebuilds only Settings. That is cheap because building a
screen is only adding views, and it keeps the code free of incremental-update bugs.

`onResume` starts the GPS and the media watch, `onPause` stops the GPS, and pressing HOME while
Broady is already in front goes back to the Home screen.

`onResume` also reads, off the UI thread, the three grants Home needs: being the home screen,
location, and notification access. `FirstRunCard` comes up over the whole window, which it dims once and
takes every touch in, after a fresh install, with
one tap each for the three, the Home layout with a preview of the one Home uses, and Done; it is built
only while it is up, and a rebuilt stage gets a new one. `FirstRun` holds the rule for when it is up,
as pure code: until Done is first tapped, and again when a grant Broady had is taken back. Broady has
a grant once it has seen it while the card is down, or when Done is tapped, so a grant the driver
never gave does not bring the card back; nor does the home screen or notification access given up
through Broady's own Settings rows, which drop it from the grants Broady had. Making Broady the home
screen goes through the unit's own way: on Android 10 or newer, unless the NWD property decides, that
is Android's home app dialog, and once that dialog has come back without Broady as the home screen,
the next tap goes the way the unit has without it.
Location is asked for from the card or the Settings row only, never at start; once Android stops
asking, the next ask opens Broady's app info instead.

Nothing that only showing needs is kept while Broady is hidden. `onStop` lets go of the map tiles in
memory, the map's waiting tile requests and the pixels of the app icons (`HomeActivity.letGo`, which
logs `hidden: let go of ...`); a tile or an app list that finishes loading while hidden keeps no
pixels either. `onTrimMemory` at `TRIM_MEMORY_UI_HIDDEN` or above does the same, but Android sends it
only once the process has dropped to the background, and the notification listener, once it has
access, keeps the process above that. When Home is shown again, the map asks for its tiles again from
the disk cache or Broady's folder, and each icon is decoded again, on a background thread, from its PNG copy as it is drawn.
Android drops the drawn frames of a hidden window itself, and the timers of the cards and All Apps - the
player's 1 s progress, and the speedometer's and search's checks for a fix that stopped - stop whenever
their card or screen is not seen.

## Layout and theme

Every position in the code is written in units and turned into pixels by `Env.px()`. A unit is one
density-independent pixel, unless the window would then be less than 1024x600 units, the smallest screen
Broady supports; then the window is that many units in its tighter direction (`LayoutFile.scale`). So text
and targets keep their size, and nothing is scaled to fit. Home's format 2 layout fills the window in units,
`Ui.screenW` by `Ui.screenH`. The other screens are still written for the 1280x720-unit stage, which
`HomeActivity` scales about its centre to fit the window (`Ui.stageScale`), so their numbers match the
mockup. `Env` is the small class in `core` for what every package shares and no view is built for: the
scale, the language choice, and opening another screen or app.

`Ui` holds the theme. Colours are tokens (`TEXT`, `ACCENT`, `CARD_T`, and so on) that `Ui.theme()`
takes from the day or night block of the theme file, with stronger values on top when high contrast
is on; the theme file is the only place the look is defined. Views read the tokens
when they are built, which is why changing the theme means rebuilding the interface rather than
repainting it. The card gradients, glass panels and ripples are all built in `Ui`, so a card is a
layout plus a few `Ui` calls.

The whole-screen background is the theme's `window` colour, set as the window background by
`HomeActivity.windowColors()`: no bitmap is drawn behind the screens. Where a map has no tiles
to draw, the theme's `map` colour takes that place instead; with no tile source, that colour and the
car marker are all the map is.

The interface language is a choice in shared preferences, not a system setting: `Env.locale` reads
it, `HomeActivity.applyLocale` points the resources at it, and `Ui.rtl` decides the layout direction
from it. The system overwrites the resources on every configuration change, so `HomeActivity` points
them at the language again each time. A right-to-left language mirrors the layout because `Ui.at`
measures x from the right edge and the stage and Home are set to right-to-left. A shell on the start edge keeps
the physical side the menu position names, and the map, the speedometer and the player controls keep their
direction. The labels live in
`res/values/strings.xml` (English, the default) with `res/values-in/strings.xml` (Indonesian) as the
first translation. `build.sh` writes the list of languages into `build/gen` as `Languages.java`, from
the `res/values-*` folders that hold a `strings.xml`; there is no list to keep by hand.

Text is 24 units or more and touch targets 76 units or more on every screen Broady draws; Android's own
dialogs, such as the app menus All Apps opens, keep the system's sizes. The one smaller text Broady draws is
the map's attribution, the tile provider's credit line: it stays small fine print in a corner, a legal line
rather than text to read while driving. The sizes hold on screen on a format 2
Home and in its shell, which are drawn unscaled. All Apps, Settings and a format 1 Home are laid out on
the 1280x720 stage and scale with it, so on a screen of fewer units they come out smaller: at 1024x600
units the stage is scaled by 0.8, a 76-unit target is about 61 and 24-unit text about 19. The text size
choice is Normal or Large, with nothing smaller. At the large text size, `Ui.add` lets a text box that is too low grow upwards,
and `Ui.textIn` holds a long line, or a text wrapped over a few lines, back to what fits its box.

### The theme and layout files

The built-in look ships as files rather than as numbers scattered through the code, so the look
can be changed without rebuilding, and so a head unit can be given its own without a new build:

- `res/raw/theme.css` - colours for the day and night themes, and the few shared numbers and fonts.
- `res/raw/layout.json` - the built-in Home layout, Solid: its shell, its backdrop and its cards.
- `res/raw/fallback.json` - the built-in fallback, Column, which Home uses when the active layout
  cannot be used on the screen.

All are read by `ui/Look.java`: the user's files once when the activity starts, on its background
thread, and again, also off the main thread, when the day or night theme changes; the theme is made from them once, and only the
active layout, once for each window size, so nothing is read while the interface is idle. A unit can override `theme.css` or `layout.json` by putting a file of the
same name in Broady's own files directory, `Android/data/io.github.eatheun.broady/files` on its
shared storage, which wins over the one in the APK unless recovery mode is on (see
[Custom cards](#custom-cards)).

With no user file, the built-in copy is used: for the layout, that is Solid. A user's file that is
unreadable or damaged is not an error: `Look` falls back to the built-in theme, or for a layout to
the built-in fallback, Column, which is also used when the active layout does not fit the screen,
and writes a line to the log each time it does. Broady still starts. The built-in `theme.css` is
the only definition of the look, so it has to read; `ThemeFileTest` checks that it does.

**theme.css is not CSS.** It is a small grammar of its own, read by `ui/ThemeFile.java`, and it
understands only what Broady needs:

```
/* a comment */
both {                    /* applies to either theme, so it comes first */
  corner-card: 26;        /* design units, not pixels; numbers and fonts go here only */
  font-bold: sans-serif;
  ...
}
day {
  window: #E9DCCB;        /* #RGB, #RRGGBB or #RRGGBBAA, which becomes #AARRGGBB */
  text: #16161A;
  ...
}
night { ... }             /* later rules win, so day and night can change a colour from both */
```

There are blocks named `day`, `night` and `both`, and `name: value;` rules inside them. Colours may
go in any block; the corners, spacing and fonts only in `both`. Unknown rule names, a rule in the
wrong block, a missing rule or a broken value all mean the built-in look, not a half-applied file.
The one exception is a colour added after files were first written, listed in `ThemeFile.ADDED`
(today `map` and `map-ink`): a user's file may leave it out and takes the built-in value, so it
still reads.
The set of numbers is deliberately small - the corner radii and the content edge, which All Apps and
Settings start their content at beside a start shell - so a later change can widen it without breaking
files written now. `sidebar-width`, the old menu bar's width, is no longer used but still read, so a
file written for it still loads.

**layout.json** names Home's shell, its backdrop and its cards, and where they go. Format 2, the
blueprint, fills the screen:

```json
{
  "format": 2,
  "name": "Column",
  "shell": { "edge": "start", "items": ["home", "maps", "apps", "settings", "clock", "volume", "brightness"] },
  "backdrop": "map",
  "panels": [{ "col": 1, "row": 1, "cols": 6, "rows": 6 }],
  "home": [
    { "card": "drive", "col": 1, "row": 1, "cols": 6, "rows": 3 },
    { "card": "media", "col": 1, "row": 4, "cols": 6, "rows": 3 }
  ],
  "variants": [
    { "maxWidth": 1199, "panels": [...], "home": [...] }
  ]
}
```

- **The grid.** Outside the shell, the window is 12 columns by 6 rows with a 16-unit margin and gutter,
  stretched to fill it. Nothing is scaled to fit, so nothing is letterboxed.
- **The shell.** One bar on the `top` (96 units deep), the `bottom` or the `start` edge (104 deep). It
  holds the `items` it lists, in order: `home`, `maps`, `music`, `apps`, `settings`, `clock`,
  `weather`, `volume`, `brightness`, `links` (the WiFi and Bluetooth status) and `favourites`, the
  first 4 saved shortcut slots, or `favourites:<n>` for the first 1 to 6; the shortcuts card may show
  others. The shell is the only way between Home,
  All Apps and Settings, so every shell, a variant's too, must hold `home`, `apps` and `settings`. A
  start shell follows the menu position:
  on the right, the whole grid is mirrored so the shell stays beside the cards it was placed by.
- **The backdrop.** `map` or `plain` (the default) under the grid, with solid `panels` over grid areas;
  a panel reaches into the margin and gutters around its area, so the cards on it sit inside it.
- **The cards.** Each `home` card takes the area of `col`, `row`, `cols` and `rows`, counted from 1 at the
  start edge and the top: `turn`, `speed`, `drive`, `media`, `shortcuts`, `clock`, `volume`,
  `brightness` or `custom:<id>`. `drive`, `media`, `shortcuts` and a custom card fill their area; each other
  card keeps the size it draws at, centred in its area. Each needs at least this much room: turn 264x100, speed
  264x140, drive 518x200, media 330x220, shortcuts 264x248, clock 410x280, volume and brightness 340x90
  units (`LayoutFile.min`). Media below 400x260 is the compact card: no cover, player state or times.
- **Variants.** Each entry in `variants` has a `maxWidth`; the first whose `maxWidth` the window is no
  wider than replaces the shell, backdrop, panels or cards it gives, and keeps the rest.
- **The look.** A layout never sets a colour; the look comes from `theme.css` only.

`LayoutFile` checks the layout when it is read, for the size of the window. Anything wrong, in any
variant, refuses the whole file: a file of 16 KB or more, a `format` other than 1 or 2, no shell, a shell
without `home`, `apps` and `settings`, a name
it does not know, a grid place that is not a whole number or leaves the grid, more than 6 cards, or two
cards that overlap. For the variant the window uses, a card given less room than it needs, or shell
items longer than the shell, refuses the file on that screen. A refused layout is logged with the
reason (tag `Broady`, `adb logcat -s Broady`), and the built-in fallback, Column, is used instead; every
layout used is logged with its name, its variant (0 for none) and the window size in units. Column loads
on every screen of 1024x600 units or more, which `BlueprintTest` checks; below 1200 units wide it
switches to its variant. Other keys, such as `name` and `description`, are notes for people. The third
curated layout, Dock, is `examples/layouts/dock.json`: a unit uses it by copying it to its folder as
`layout.json`.

Format 1 is still read, on the 1280x720 stage under a shell across the top that holds design A's menu:

```json
{
  "format": 1,
  "default": [
    { "id": "map", "x": 0, "y": 0, "w": 1280, "h": 720 },
    { "id": "turn", "x": 20, "y": 106, "w": 264, "h": 100 }
  ],
  "screens": [
    {
      "width": 1280, "height": 672,
      "cards": [
        { "id": "map", "x": 0, "y": 0, "w": 1280, "h": 720 },
        { "id": "speed", "x": 20, "y": 218, "w": 264, "h": 140 }
      ]
    }
  ]
}
```

`default` is the list of cards for any screen size, in design units. Cards are added in the order they
are listed, so the first is furthest back: that is how the map becomes the screen and the panels float
over it. `screens` may be left out; each entry in it names one screen size with `width` and `height`
and gives its own list in `cards`, and the first entry whose size matches is used instead of `default`.
Those are the pixels of the area Broady is drawn in: the screen less any system bar that stays on it, so
a 1280x720 unit with a 48-pixel navigation bar is 1280x672. Any of these, in any of the lists, means the
whole file is refused and the built-in fallback is used: a missing `default`, a card whose name is
unknown, a card missing a number or with a `w` or `h` of zero or less, or a screen entry missing its
`width`, `height` or `cards`.

A card that is named but throws while it is built, attached or measured, or while Home draws it, is
left out and the rest are still placed. A card that throws later, when it redraws itself alone, is
not caught: catching that would mean drawing Home in software, which a weak unit cannot afford.

### Map tiles

Broady ships no map tile source, no provider and no key: heavy tile servers set their own terms, and
the owner picks one. Without a source the map is a plain backdrop in the theme's `map` colour with
the car marker at the position, and nothing fetches tiles at all. The owner names a source in a third
file in Broady's folder, `tiles.json`, read by `Look.tiles` and `core/TileSource.java`:

```json
{
  "url": "https://tiles.example.com/{z}/{x}/{y}.png?key={key}",
  "key": "your own key",
  "attribution": "© the provider, © OpenStreetMap contributors"
}
```

`url` is the provider's tile address with `{z}`, `{x}` and `{y}` in it, and must be https; `{key}`
in it, if there is one, becomes `key`, so the key is written once and never goes to the log. Or
`url` is a path inside Broady's folder, such as `tiles/{z}/{x}/{y}.png`, for tiles kept on the unit,
which are read from there and never downloaded. `attribution` is drawn small in a top corner of the
map, as most providers require. A file with no `url`, a `url` without the three places, an address
that is not https or a path that leaves the folder, or a `{key}` with no `key` is not read: the log
says so, and the map stays plain. Like the other files, `tiles.json` is read once at start and again
when the day or night theme changes, and not at all in recovery mode. The map asks for 256 px tiles
at zoom 16, as most providers serve them.

The tiles are drawn muted in the theme's colours: `MapRules.muted` makes a colour matrix that draws
a tile's light parts in `map` and its dark parts in `map-ink`, by their brightness, so in the night
look light tiles turn dark. The alpha of `map-ink` says how strongly: opaque leaves only the two
theme colours, and lower keeps that share of the tiles' own colours.

## Cards

A card is a `FrameLayout` subclass that builds its own children. `HomeScreen` places the backdrop,
panels, cards and shell the layout names; the built-in layout is Solid: a shell across the top, the map,
the turn panel, the speed panel, the player and the shortcuts. `Shell` is not a card: it is Home's one
bar, on the edge the layout names, and All Apps and Settings carry the same shell.

- `Shell`, `Clock`, `ClockFormats`, `WeatherIcon`, `Weather` - the shell and its items: the menu, the clock
  and date, the weather, the level buttons, the link status and the favourites.
- `Menu` - what the shell's items do and show: the Maps and Music buttons, and the WiFi and
  Bluetooth icons with the broadcasts that change them.
- `LevelDialog` - the volume or brightness dialog the shell opens, with a vertical track.
- `LevelSteps` - how a tap or a drag moves a level bar, in the level dialog and on `SliderCard`.
- `MapBackdrop`, `LiveMap`, `MapRules`, `TileSource`, `Tiles`, `TilesCache` - the map that fills
  Home.
- `TurnCard`, `Nav` - the turn instruction.
- `SpeedCard`, `SpeedGauge` - the speedometer and what the navigation app says about the trip.
- `ShortcutsCard`, `Shortcuts`, `ShortcutSlots`, `AppPicker` - the six saved shortcuts and the four of them
  the card shows, which fold away.
- `MediaCard`, `MiniPlayer`, `Controls`, `Media`, `MediaProgress` - the player.
- `ClockCard`, `DriveCard`, `SliderCard` - the clock card, the drive card (the gauge, the map and the
  navigation, laid out for whatever area it is given) and the sliders. A layout names them as `clock`,
  `drive`, `volume` and `brightness`; `SliderCard.Source` is also what the level dialog moves.

### Custom cards

A layout file may name `custom:<id>` for a card in Broady's own folder, `files/cards/<id>/`, with a
`card.json` and an `index.html`; the format is [CUSTOM_CARDS.md](CUSTOM_CARDS.md). The pure rules live in
`cards/custom` with no Android imports: `CardFile` reads `card.json` (format 1, unknown keys logged once and
ignored), `CardCheck` balances `index.html`, the scripts and styles inside it and the card's own ones it
references, `CardFingerprint` ties an approval to the exact files, `CardStore` copies a new version into
private storage, checks the copy and keeps it as the snapshot the card is served from (so a broken edit never
runs, and the last working version survives a restart) and marks a version that stopped responding so it stays
off until its files change, `CardRequests` gives each card a host of its own and decides what its page may
reach, `PageWatch` decides when a running page is taken off Home, `BridgeRules` decides every `broady` call
and every load, and `Recovery` decides when repeated crashes mean recovery mode. `CustomCards` is the only
place that reads those folders: it asks `CardStore` for the version to show, keeps approvals and the recovery
flag, and, while Home's layout names a custom card, watches the folder and its subfolders so saving a file
reloads Home, even for a card that is not on screen. The cards Home's layout names are checked off the main
thread at start and when the day or night theme changes, and the folders to watch are listed off it. `CustomCard` creates the web view, and asks for approval,
only while the card is on screen - Home shown and Broady in front - and destroys it when Home is hidden,
another app comes in front, or the card leaves, so a layout without a `custom:` card never loads the engine;
it serves the page from the snapshot and answers every request the engine asks about through `CardRequests`
(WebRTC does not ask, which the approval prompt says). A watchdog asks the page for an answer the whole time
the card is on screen; a page that stops responding is taken off Home, and on Android 10 and later its
renderer is stopped. A page that keeps throwing uncaught errors is taken off too. `BroadyBridge` is the
`broady` object in the page, one method group per permission, checked on every call, with its actions run on
the main thread. System commands go through `Unit.systemCommand` (the unit's own ADB) and work only with their
separate approval, or while developer mode is on, and only while USB debugging is on. Developer mode skips
approvals for one run only. Three crashes within ten minutes - an uncaught exception handler that `CustomCards`
puts in place at start marks each one, and a run that dies while a custom card loads leaves a mark on disk, which
counts as one at the next start unless the unit restarted in between; any other run counts for nothing - or a long
press on the Custom cards row in Settings, Advanced, turns every custom file off - custom cards, and `Look` then reads
only the built-in theme and layout - until the user turns them back on with a tap on that row.

All of this is behind the Advanced switch in Settings (`Ui.advanced`), off by default. While it is off,
`CustomCards.load` reads no card and Home watches no folder, so no web view, bridge or system command can
start, and Settings does not build the rows for them; the user's theme and layout files still apply. Recovery
mode turns those files off too, so while it is on, Settings builds the Custom cards row, which ends it, with
Advanced off as well. At the first start with the switch, `CustomCards.startup` settles it by the rule in
`Advanced`: on only when Broady ran on the unit before and it has a card folder or an approved card.

The local ADB shell is behind Advanced with one explicit exception: making Broady the home screen, and
restoring the previous one, from the first-run card or Settings, Permissions. The first run depends on it, so
its `LocalAdb` commands (see [Units](#units)) run with Advanced off too, and only when the user taps that button.

## Where the data comes from

- `Loc` reads GPS fixes and is only running while Broady is in front. `GpsSpeed` turns a fix into a
  speed and treats a fix older than four seconds, or one that is not from GPS, as no speed at all.
  The car counts as parked only while a fix with a speed reads 0 (`GpsSpeed.parked`), so with no
  speed search in All Apps is off.
  `Loc` saves the last fix in Broady's private data: the first fix of a run at once, then when one is
  at least 50 m from the saved one and 30 s have passed (`MapRules.saveDue`), and as Home goes to the
  background. The next start, with GPS still off or not fixed yet, begins from it, while location is
  allowed; it is never a speed. Its provider is `Loc.SAVED`: the map and the Auto theme use it on the
  unit, and the weather waits for a live fix (`Weather.update` sends no saved fix to Open-Meteo or the
  Geocoder). With a tile source on the internet, the map may ask it for the tiles around the saved
  position.
- `LiveMap` draws the map at the position, and draws again only when its picture changes: the first
  position, a turn of the marker, a tile that arrives, or, with tiles, a move of at least a whole
  pixel (`MapRules.moved`). Without tiles a move changes nothing on screen, so it draws nothing. A
  parked car draws no map frames. With the `log.tag.BroadyMap` property set to `DEBUG` before Broady
  starts, it logs each frame it draws, which is how CI counts them.
- The Auto theme follows the sun at the last fix: `Sun` works out sunrise and sunset there, offline,
  and `Ui.wantDark` makes the theme dark from sunset to sunrise. Until the first fix it falls back to
  dark from 18:00 to 06:00 by the unit's clock. Before either, Auto is dark whenever Android's night
  mode (`Configuration.uiMode`) says night, which some head-unit firmwares set from the headlight or
  illumination wire; no head unit has been checked to drive it from the headlights yet.
  `HomeActivity` checks every minute, once more as soon as the first fix comes, and whenever the
  night mode changes.
- `Tiles` fetches 256 px map tiles from the owner's `TileSource`, and starts only once there is one.
  It keeps them in an 8 MB memory cache while Broady can be seen, and tiles it downloads also in a disk
  cache that lives 7 days and is trimmed to about 40 MB. One thread works through a queue of at most 24
  tiles, newest first, because the car keeps moving. A tile that failed may be asked for again once
  30 s have passed, the next time the map draws; with a source on the internet, also at once when a
  network comes up or first gains internet: a network callback clears the failed marks and the map
  draws once to ask for them. A one-off failure on a network that already has internet waits for the
  map's next draw. Nothing times a retry, so a parked car draws no other map frames. `TilesCache`
  holds the queue, the ages and the retry delay as pure rules. The disk cache of the builds before
  tile sources, `cacheDir/tiles`, is deleted at start.
- `Weather` asks Open-Meteo for the current weather at most every 30 minutes, or when the position has
  moved more than 10 km, and keeps the last result so it shows immediately after a restart. The city
  name comes from Android's own Geocoder.
- `Media` follows the active media session for the player card and the mini player, and remembers the
  app that played music last so the play button has somewhere to go when nothing is playing. The cards
  read the metadata and state it holds from the session's callbacks, not the session itself, and
  `MediaProgress` works out the position from the last reported position and speed as a pure rule.
- `NotifListener` is a notification listener service used for exactly two things: media sessions and
  the navigation notifications of Google Maps, Waze, Sygic and OsmAnd. A repost of the notification
  whose instruction `Nav` holds is read on its own, and redraws the cards only when its text changed.
  The active notifications are gone through, in the system's order, only when the listener connects,
  when a navigation app's notification is removed, when another navigation notification posts while
  one is held, or when the held one no longer carries an instruction. `NotifText` picks the distance
  out of that notification text, and shortens its trip text to what fits a card, never leaving out the
  arrival time, as pure rules.
- `Apps` loads the installed app list on a background thread, sorts it, categorises it and reloads it
  when an app is installed, updated or removed. Each icon is an `AppIcon`: a PNG copy made on that
  background thread, and pixels that are freed while Broady is hidden and decoded again, on a background
  thread, from the copy the next time a view draws it.

## Preferences

User settings live in shared preferences, one file per area: `ui` (theme, menu position,
speedometer, language, speed unit, text size, high contrast, reduced motion, Advanced, and the previous NWD
launcher property so it can be restored), `shortcuts`, `apps` (hidden apps, sort order, how often each
app was opened and the last 18 apps opened), `media` (the app that played last), `volume` (the
learned MCU maximum and method), `weather` (the last result), `fix` (the last position, which `Loc`
saves for the next start), `cards` (custom-card approvals, recent crashes and recovery mode;
developer mode is never saved), and `firstrun` (whether the first-run card was closed with Done, and the
grants Broady had then and since). Each is opened through the application context (`Prefs.get`), and
`HomeActivity` loads them on its start thread before it builds Home, so the main thread never waits for
one to be read from disk.

## Units

One `Unit` interface says what Broady needs to know about a head unit: detection, volume, brightness,
the home screen choice, a system command and repairs. `Units.get` picks one at start and keeps it for
the process. The system properties detection needs are read once, on a background thread, and cached
(`HomeSwitch.preload`), because each `getprop` starts a process; nothing is forked on the main thread
or read again while the app is idle. The start thread picks the unit before Home is built, so the main
thread never waits for the properties either. A debug build (`BROADY_DEBUG=1`) switches StrictMode on at the
start of `HomeActivity.onCreate`, so disk and exec work on the main thread is logged and the
screenshots job fails on it at start and resume. The Home size check (`HomeSizeCheck`, in `debug/`) is
in a debug build only too; a release build gets a class of that name that does nothing.

- `GenericUnit` is what any Android head unit does: the media volume, the system brightness and
  Android's own Home app choice: from Android 10 Android's home app dialog; before Android 10, or
  once that dialog has come back without Broady, `set-home-activity` over `LocalAdb` first, then
  Android's home settings.
- `NwdUnit` extends it and holds everything specific to the NWD K2401 firmware: the
  `persist.nwd.launcher.default` property the firmware reads at boot, the MCU volume and its knob
  broadcast, and the volume stepping. `VolumeSteps` holds the stepping rules as pure code and
  remembers which method moved the volume.
- `UnitChoice` holds the detection rules as pure code with no Android imports, so unit selection is
  tested without a device.
- `LocalAdb` runs a shell command through the unit's own ADB on 127.0.0.1:5555, so it needs no
  computer; it speaks the ADB wire protocol and its authentication is adapted from KlikDash's
  `Tweaks.java`. Broady runs a system command to switch the home screen, and, with Advanced on, an
  approved custom card can run one through its `broady` bridge, only with its own system-command
  approval or while developer mode is on, with USB debugging on, and at most 256 characters long. No
  other app can start one.
- `HomeSwitch` keeps the parts every unit shares: reading a property, Android's home app dialog, the
  dialogs around a failed attempt, and the Android home settings.

`SliderCard` keeps the slider view and its `Source`, and its two builders ask `Units.get` for the
value; no card knows which unit is running. `build.sh install` sets the NWD property after
installing, which is the computer-driven way of doing what the Settings button does.

`UnitInfo` and `UnitReport` build the unit report the Settings button copies: a fixed list of fields,
and nothing private. [ADDING_A_UNIT.md](ADDING_A_UNIT.md) is the guide for a second unit.

## What is tested

`test.sh` compiles and runs the pure rule classes only, because they hold the logic that is easiest to
break and needs no device:

- `NotifText` - picking the distance out of a navigation notification, when two texts are the same, and that
  a trip text too long for its box loses its other parts before its arrival time.
- `Nav` - when a reposted turn instruction counts as unchanged, and when the cards are told to redraw.
- `MediaProgress` - the playback position from the last reported position, speed and state, and which
  states show as playing.
- `GpsSpeed` - when a fix counts as a speed, and when it says the car is parked.
- `AppOrder` - the order of All Apps: the apps opened last first, then the rest A to Z.
- `TilesCache` - the request queue and dropping what waits in it while hidden, retry delay, the retry
  when a network comes up, age and disk trimming.
- `MapRules` - where a position falls on the map, that the map draws again only for a move of at
  least a pixel, when a fix is saved, and the muted tile colours from the theme.
- `TileSource` - what a `tiles.json` reads and refuses, and that the key reaches only the tile
  address.
- `VolumeSteps` - the order of the volume methods and what is learned from them.
- `LevelSteps` - that a tap anywhere on a level bar moves the level by at most one step, that a press
  is a tap until it moves past the touch slop, and that a drag starts from the current level.
- `ClockFormats` - the time in 12 and 24 hours, that the time formatter and the one date formatter for
  each pattern follow a change of the locale or the 24-hour setting, and that two date patterns shown
  together each keep their own formatter.
- `UnitChoice` - which unit a head unit is, from its properties and its MCU volume value.
- `UnitReport` - the unit report text, the addresses it masks and the build user it leaves out.
- `Weather` - WMO weather codes to icon shapes and to the keys of the translated texts.
- `Sun` - sunrise and sunset at given places and dates against the US Naval Observatory's times, the
  midnight sun and the polar night, and the Auto theme's rule with the night mode, with a fix and with
  the clock fallback.
- `FirstRun` - when the first-run card is up: after a fresh install until Done, and when a grant Broady
  had is taken back, but not one the driver gave up in Broady.
- `Json`, `ThemeFile`, `LayoutFile` - the look files: what they read, what they refuse, and that the
  `theme.css` shipped in `res/raw` reads cleanly.
- `Blueprint` - the format 2 layout checker: the grid, the shell, the panels, the card minimums, the
  variants and the checks on load; the curated layouts, Solid, Dock and Column, at 1280x720, 1280x672 and
  1024x600, with none of them overlapping at any size; and the built-in fallback on every screen from
  1024x600 to 2560x1600.
- `Advanced` - where the Advanced switch starts: off, but on after an update for a unit that already has a
  card folder or an approved card.
- `CarSizes` - the car-size rules the Home size check applies: a target of 76 units in both
  dimensions and text of 24 units, judged at the pixels Broady lays that many units out at, so a
  76-unit target passes on a scale where 76 units rounds down to fewer pixels.
- `SpeedPanelTextTest` - that every drive status text Home shows of its own - the speed card's
  destination and hint, the drive card's footer and the shell's weather conditions - in every shipped
  language, fits its box at 24 units at the normal text size, measured with the widths of Roboto Medium,
  that both cards show the arrival time of a trip text that does not fit whole, that the turn instruction
  has two lines on the lowest drive card a layout can ask for (`TurnBox`), and that at the large text size
  (`TextFit`) a text of two lines keeps the full size and a longer one is held back so all of it shows.
- `ShortcutSlots` - which of the saved shortcuts the card shows, that its cells fit it, and that common app names
  are whole at the card's width in Solid, and the shorter ones at its least width.
- `CardFile`, `CardCheck`, `CardFingerprint`, `CardStore`, `CardRequests`, `CardPermissions`, `BridgeRules`,
  `PageWatch`, `Recovery` - the custom-card rules: what a `card.json` reads and refuses, which line a broken
  script or page breaks on, how an approval is tied to the files, that a broken edit keeps the last working
  snapshot and its approval while a working one is asked about again, what a card's page may reach, what the
  approval prompt says, every permission decision, when a running page is taken off Home, and when recovery
  mode starts.

The screen itself is checked in CI by the emulator screenshots - in English, Indonesian, a
right-to-left test language, the dark theme, at the largest text size and in high contrast - and by the
checks that fail on a missing translation or a control without a spoken description, not by unit tests.
Home, in each of those passes and under each curated layout below, must log that it passed the size
check (`HomeSizeCheck`), which walks Home's view tree each time it is laid out and fails on a clickable
under 76 units or text under 24. It must pass too under Solid and Column while `ci/simapp` navigates and
plays music, with the turn instruction and the player's like button among what the check judged.
The same run puts look files in Broady's folder: a layout of its own, which Home must follow; a broken
theme and a broken layout, with which Home must still open with the built-in theme and the built-in
fallback layout; and a damaged
setting that makes the shortcuts card throw as it is attached, with which Home must still open
without it. It then puts custom cards there: a broken `card.json`, a script that throws and scripts that
loop forever must leave Home up and usable, and the run checks the approval prompts, that a card's web view
lives only while the card is on screen, that no card loads with Advanced off, that an update starts with it on
for a unit with a card in use, that three kills of Broady while a card loads turn recovery mode on and a kill
once the card has stayed up does not count, and that recovery mode uses the built-in look and can be turned off
in Settings with Advanced off. It then hides
Home behind Android's settings and shows it again: Broady must log that it let go of its app icons, and
Home below the shell must come back the same, to within a few levels a channel but for a few corner
pixels of shapes the icons' redraw clips (`ci/samepng.py`). It
then turns the emulator's location on with the Auto theme and sends geo fixes on the equator where it
is solar noon and then solar midnight, and Home must turn light, dark and light again. It puts
made-up tiles in Broady's folder with a `tiles.json` naming them (`ci/maptiles.py`, so no provider is
used), and takes Home with them by day and by night; then the map must draw no frame for 16 fixes
that move it by under a pixel, and must draw again for a move of about 11 m. It then opens each curated
layout, Solid, Dock and Column, on screens of 1280x720 and 1024x600 with the navigation bar hidden and of
1280x720 with it, a 1280x672 window: Home must log the layout it used, or why it fell back to Column,
and no two controls may partly overlap or leave the screen (`ci/check_overlap.py`). It opens the shortcuts
card at 1024x600 with five shortcuts saved: the card must show the first four and not the fifth, and those
saved must not change. Then it installs
the APK afresh and goes through the first-run card as a driver would: the card must come up, its three
one-tap grants, each with Android's own confirmation, and Done must bring up a working Home, and a
grant taken back must bring the card back. The run logs the taps it took in Broady and in Android's
own screens. Last, Broady, now the home screen, gets a fix, location goes off and the emulator boots
again: the Home it comes up on must start from the saved fix and draw the map at that position.
`ci/perf.sh`, with made-up tiles in Broady's folder, counts the map's frames over 60 s parked on Home,
which must be 0, and fails when Broady, hidden behind Settings, lets go of no map tiles.
A screen reader pass on a real head unit is still to be done.

## What comes next in the shape

The four sub-packages are built, and unit-specific code has one home. Custom cards have their own
place in `cards/custom`, and a second real head unit gets its own class in `units`; the vision, the
principles and the scope that later changes follow are in [VISION.md](VISION.md).
