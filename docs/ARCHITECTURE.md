# Architecture

How the code is put together today. Everything in this file describes what is in the repository now;
the vision, the principles and the scope are in [VISION.md](VISION.md).

## Shape

One Android package root, `io.github.eatheun.broady`, with five sub-packages and no libraries: `core`
(media, location, weather, apps), `ui` (the design units, the theme and the view builders), `cards`
(the built-in cards), `units` (one `Unit` per real head unit) and `arcade` (small games, each in a folder
of its own; see [ARCADE.md](ARCADE.md)). The activity and the notification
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
ci/, .github/workflows/    build, unit tests, string and colour checks, emulator screenshots, performance and boot checks on GitHub Actions
res/                       vector icons, the strings, the theme, the network security config, ISRG roots
src/io/github/eatheun/broady/
                           HomeActivity, Home, All Apps, Settings, NotifListener
src/io/github/eatheun/broady/core/    media, location, weather, apps, tiles, Env: no views
src/io/github/eatheun/broady/ui/      design units, theme tokens, view builders
src/io/github/eatheun/broady/cards/   the built-in cards, and custom/ for HTML cards
src/io/github/eatheun/broady/units/   the Unit interface and one implementation per head unit
src/io/github/eatheun/broady/arcade/  the arcade, with a folder for each game
```

Views and view builders never go in `core`, and `core` imports nothing from `ui`, `cards`, `units` or `arcade`.
Apart from the generated `R` and `Languages`, the one class it names in the root package is
`NotifListener`, in `Media`: the listener must keep its class name there, because the user's
notification access is tied to it. [ADDING_A_UNIT.md](ADDING_A_UNIT.md) says how to add a head unit.

## The one activity

`HomeActivity` is the app's only activity and it is the HOME activity. It holds four screens - Home,
All Apps, Settings and the arcade - and one navigation: the shell the layout places, on every screen. A format 2
Home fills the whole window. All Apps, Settings and a format 1 Home live in a single 1280x720 "stage"
that is scaled about its centre to fit the window; the first-run card has a stage of its own, over the
whole window. The other screens carry the same shell as Home, where Home has it: a format 2 shell
over the window in window units, the same depth, items and text, and a format 1 Home's shell across
the top of the stage. The content of All Apps and Settings is laid out on the stage to clear it.
Switching screens only changes visibility, so there is no activity transition and no second activity to
bring back.

Only what is shown is built. `onCreate` loads, on a background thread, what Home is built from: the
preference files, the crash marks and recovery mode, the user's `theme.css`, `layout.json`, picked layout and
`tiles.json`, and, with Advanced on, the custom cards that layout names, checked. Until they are in,
the window shows a plain backdrop in the built-in light theme's window colour, which the manifest theme sets; then Home, with its shell, is built once, in the theme and layout
those files give, at the window's size. The log line `Home drawn` (tag `Broady`) marks the first frame
that draws Home, and Broady reports that frame to Android with `reportFullyDrawn`, which logs it as
`Fully drawn`; `ci/perf.sh` times cold starts to it. All Apps, Settings and their shell are built on
their first visit.

At boot Android asks for the home screen before it unlocks the user, on a unit with no screen lock too, and offers
only activities that are `directBootAware`; without that it leaves Broady out, default or not, and asks which home app
to use. So `HomeActivity` is, and nothing else in Broady is. Until the unlock the preferences and Broady's folders
cannot be opened, so `onCreate` puts up the plain backdrop and has the system properties read (see [Units](#units)), and
`UnlockWait` holds back everything above until `ACTION_USER_UNLOCKED`. No file is read, nothing is saved or counted as a
crash before that, and no setting is kept outside the storage the unlock opens. Started when the user is unlocked
already, as at every start but the one at boot, it goes on at once and listens for nothing.

One limit is left. Beside a home app that is not `directBootAware`, Android offers more home apps after the unlock than
before it, and may drop Broady as the default for that. It may then ask for the home app once after each restart, and the
first-run card can come up too, as being the home screen is one of its grants. Broady does not set the default again;
removing that app avoids it.

The user's own files are on shared storage, which Android mounts on its own, some time after the unlock, and not every
unit tells when. So `StorageWait` looks, off the main thread, whether it is mounted before the start files are read. When
it is, as at every start but the one at boot, they are read at once. When it is not, it looks again every 100 ms, and Home
waits for at most 3 s; then Home is built without those files, and it looks on once a second, until the activity goes.
When the storage comes, the files are read once more and what is shown is built again from them, as when custom files are
switched on in Settings. An update that would set where the Advanced switch starts by the card folders leaves it unset
until they can be seen.

Nothing is updated in place but the choices and statuses Settings shows: a change builds again only what it touches. When the screen size, the
theme, the picked layout, the language, the text size, high contrast, reduced motion, the custom files switch or the
unit's own locale changes, the stage is rebuilt from scratch with only the screen that is up, and the
others are built on their next visit. A change of Android's display size that leaves the window's pixels as they
were does the same the next time a screen is opened or Home is built. Showing or hiding the speedometer,
changing the speed unit and saving a custom card's file rebuild only Home, now if it is up or else on its
next visit, and a speedometer choice also refreshes the buttons in Settings; changing the menu position rebuilds All Apps, Settings and their shell, and Home, whose shell follows it when it
is on the start edge. The Advanced and Arcade switches rebuild the same; opening or
closing a page of Settings, Permissions or Layout, rebuilds only Settings. That is cheap because building a
screen is only adding views, and it keeps the code free of incremental-update bugs.

The arcade is the one screen that is never kept. It is built each time it is opened, in window units over what the
shell leaves of the window (`HomeActivity.ensureArcade`), and taken off when another screen is shown and when Broady is
hidden; a screen that is rebuilt while Broady is hidden goes without it. Taking it off is what ends the game in it:
`ArcadeHost` saves the game and lets go of it as it leaves the window. When Broady comes back, or the screen is rebuilt
for a setting or for shared storage that comes late, the game that was open is opened again from what it saved. With the
arcade switched off, or never opened, none of its classes is loaded.

`onResume` starts the GPS and the media watch, `onPause` stops the GPS, and pressing HOME while
Broady is already in front goes back to the Home screen.

`onResume` also reads, off the UI thread, the three grants Home needs: being the home screen,
location, and notification access. `FirstRunCard` comes up over the whole window, which it dims once and
takes every touch in, after a fresh install, with
one tap each for the three, the Home layouts to pick from with a preview of each (`LayoutPicker`), and Done; it is built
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
`Ui.screenW` by `Ui.screenH`, and the arcade what the shell leaves of it. All Apps, Settings and a format 1
Home are still written for the 1280x720-unit stage, which `HomeActivity` scales about its centre to fit the
window (`Ui.stageScale`), so their numbers match the mockup. `Env` is the small class in `core` for what
every package shares and no view is built for: the scale, the language choice, and opening another
screen or app.

`Ui` holds the theme. Colours are tokens (`TEXT`, `ACCENT`, `CARD_T`, and so on) that `Ui.theme()`
takes from the day or night block of the theme file, with the file's contrast blocks on top when high contrast
is on; the theme file is the only place the look is defined, and `ci/check_colours.py` fails on a colour written in the code. Views read the tokens
when they are built, which is why changing the theme means rebuilding the interface rather than
repainting it. The surfaces and ripples are all built in `Ui`, so a card is a
layout plus a few `Ui` calls. A surface whose top and bottom colours are the same, as all are in the built-in
look, is filled plainly, with no gradient. The interface's icons are vectors in `res/drawable`, on a 24x24 grid and
tinted with the theme's colours. They are lines 2 wide, with these exceptions: pause is a line 3.2 wide, play, next
and previous are filled as well as outlined, and the Bluetooth mark is a filled shape with no outline. `WeatherIcon`
draws its shapes as lines 2 wide on the same grid.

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
Home, in its shell and in the arcade, which are drawn unscaled. All Apps, Settings and a format 1 Home are laid out on
the 1280x720 stage and scale with it, so on a screen of fewer units they come out smaller: at 1024x600
units the stage is scaled by 0.8, a 76-unit target is about 61 and 24-unit text about 19. The text size
choice is Normal or Large, with nothing smaller. At the large text size, `Ui.add` lets a text box that is too low grow upwards,
and `Ui.textIn` holds a long line, or a text wrapped over a few lines, back to what fits its box.

### The theme and layout files

The built-in look ships as files rather than as numbers scattered through the code, so the look
can be changed without rebuilding, and so a head unit can be given its own without a new build:

- `res/raw/theme.css` - colours for the day and night themes, and the few shared numbers and fonts.
- `res/raw/solid.json`, `res/raw/dock.json` and `res/raw/column.json` - the three curated Home layouts: each
  one's shell, backdrop, panels and cards. Solid is the default, and Column is the built-in fallback, which
  Home uses when the active layout cannot be used on the screen.

[THEMING.md](THEMING.md) has every rule of `theme.css`, and [LAYOUTS.md](LAYOUTS.md) every rule and field of a
layout, with worked examples; `DocsTest` holds both to the code.

The driver picks a layout on the first-run card or on the Layout page in Settings: a curated one, or a file in the
`layouts` folder of Broady's own files directory, `Android/data/io.github.eatheun.broady/files` on the unit's shared
storage. Both show `LayoutPicker`, which offers those that fit the window and scrolls sideways when there are more than
it has room for. It reads the three from the APK as it is built, and the folder then too, on a background thread
(`Look.folder`); the rest of the time only the picked file is read. The pick is saved as `layout` in the `ui`
preferences, `solid`, `dock` or `column`, or `layouts/` and the file name, which `LayoutFile.inFolder` holds to a plain
name in that folder, and `Look.pick` drops the old one. A picked file that is gone or cannot be used gives Column. A
unit can override `theme.css`, or use one layout whatever is picked, by putting a `theme.css` or a `layout.json` in
the files directory itself. Such a file wins over the one in the APK, and over the pick. In recovery mode none of these
files is read (see [Custom cards](#custom-cards)).

All are read by `ui/Look.java`: the user's files in use once when the activity starts, on its background
thread, and again, also off the main thread, when the day or night theme changes or shared storage comes
late; the theme is made from them once, and only the active layout, once for each window size, so nothing is
read while the interface is idle.

A user's file that is unreadable or damaged is not an error: `Look` falls back to the built-in theme, or for a
layout to the built-in fallback, Column, which is also used when the active layout does not fit the screen,
and writes a line to the log each time it does. Broady still starts. The built-in `theme.css` is
the only definition of the look, so it has to read; `ThemeFileTest` checks that it does.

`ui/ThemeFile.java` reads `theme.css`, which is not CSS but a small grammar of its own: blocks named `both`, `day`,
`night`, `day-contrast` and `night-contrast`, with `name: value;` rules in them. Unknown rule names, a rule in the
wrong block, a missing rule or a broken value all mean the built-in look, not a half-applied file. The exceptions are
a colour added after files were first written, listed in `ThemeFile.ADDED` (today `map`, `map-ink`, `on-accent` and
`piece-1` to `piece-5`), and the contrast blocks: a user's file may leave them out and takes the built-in values, so
it still reads; outside the contrast blocks, an `on-accent` left out beside a fill of the file's own is white, as it
was before the rule came. The set of numbers is deliberately small, so a later change can widen it without breaking
files written now.

`LayoutFile` reads a layout and checks it for the size of the window. Anything wrong, in any variant, refuses the whole
file, and so does, for the variant the window uses, a card given less room than it needs (`LayoutFile.min`) or shell
items longer than the shell. A refused layout is logged with the reason (tag `Broady`, `adb logcat -s Broady`), and
every layout used is logged with its name, its variant (0 for none) and the window size in units. Column loads on
every screen of 1024x600 units or more, which `BlueprintTest` checks; below 1200 units wide it switches to its
variant. Solid and Dock switch to theirs only where the layout itself no longer fits, at 1134 and 1083 units wide.
Format 1, absolute positions on the 1280x720 stage under a shell across the top that holds design A's menu, is still
read.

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
when the day or night theme changes or shared storage comes late, and not at all in recovery mode. The map
asks for 256 px tiles at zoom 16, as most providers serve them.

The tiles are drawn muted in the theme's colours: `MapRules.muted` makes a colour matrix that draws
a tile's light parts in `map` and its dark parts in `map-ink`, by their brightness, so in the night
look light tiles turn dark. The alpha of `map-ink` says how strongly: opaque leaves only the two
theme colours, and lower keeps that share of the tiles' own colours.

## Cards

A card is a `FrameLayout` subclass that builds its own children. `HomeScreen` places the backdrop,
panels, cards and shell the layout names; the built-in layout is Solid: a shell across the top, the map,
the turn panel, the speed panel, the player and the shortcuts. `Shell` is not a card: it is Home's one
bar, on the edge the layout names, and the other screens carry the same shell.

- `Shell`, `Clock`, `ClockFormats`, `WeatherIcon`, `Weather` - the shell and its items: the menu, the clock
  and date, the weather, the level buttons, the volume's minus and plus, the link status and the favourites.
- `Menu` - what the shell's items do and show: the Maps and Music buttons, and the WiFi and
  Bluetooth icons with the broadcasts that change them.
- `LevelDialog` - the volume or brightness dialog the shell opens, with a vertical track.
- `LevelSteps` - how a tap or a drag moves a level bar, in the level dialog and on `SliderCard`, and the step of the
  shell's minus and plus. A step is whole levels of the unit, at least one, taken from the level last asked for
  while the unit is still on its way there (`SliderCard.Source`), so quick taps add up.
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
thread before every Home that is built (`HomeActivity.showHome`): what was on screen stays up until then, only the
newest check counts (`HomeCards`), and a layout that names no custom card waits for nothing. The folders to watch are
listed off it too. `CustomCard` creates the web view, and asks for approval,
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

User settings live in shared preferences, one file per area: `ui` (theme, picked layout, menu position,
speedometer, language, speed unit, text size, high contrast, reduced motion, Advanced, the arcade, and the previous NWD
launcher property so it can be restored), `shortcuts`, `apps` (hidden apps, sort order, how often each
app was opened and the last 18 apps opened), `media` (the app that played last), `volume` (whether the
NWD volume request has worked), `weather` (the last result), `fix` (the last position, which `Loc`
saves for the next start), `cards` (custom-card approvals, recent crashes and recovery mode;
developer mode is never saved), `firstrun` (whether the first-run card was closed with Done, and the
grants Broady had then and since), and `arcade` (the record in each game, and the game left half way). Each is opened through the application context (`Prefs.get`), and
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
  `persist.nwd.launcher.default` property the firmware reads at boot, the stored volume the
  knob also moves, the broadcast that asks the firmware for another level, and the volume stepping.
  `VolumeSteps` holds the stepping rules as pure code: one level at a time, up to the maximum the
  firmware names or 40, and a change made elsewhere or a request that gets no answer ends the target.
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
- `VolumeSteps` - that each volume request is one level from the stored one and inside the range, that a turn
  of the knob or a request without an answer ends the target and the next one tries again, which Bluetooth
  states are a call, and that quick taps on the shell's minus and plus add up while the level the unit
  reports lags behind them.
- `LevelSteps` - that a tap anywhere on a level bar moves the level by at most one step, that a step
  is whole levels of the unit and at least one, that a press is a tap until it moves past the touch slop, and
  that a drag starts from the current level.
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
  `theme.css` shipped in `res/raw` reads cleanly, is flat and solid, and can be read, by day, by night and in
  high contrast.
- `DocsTest` - that THEMING.md has every rule of `theme.css` with its value, that LAYOUTS.md has every shell item and
  card with its size, that their worked examples read, and that the window's first colour is the day `window`.
- `Blueprint` - the format 2 layout checker: the grid, the shell and when it has the arcade's button, the
  panels, the card minimums, the variants and the checks on load; the curated layouts, Solid, Dock and Column,
  at 1280x720, 1280x672 and 1024x600, with none of them overlapping at any size; that Solid and Dock use their
  variant only where the layout itself no longer fits, and leave the car on the map in sight at 1024x600; the
  built-in fallback on every screen from 1024x600 to 2560x1600; and which saved picks are a file in the
  `layouts` folder.
- `Advanced` - where the Advanced switch starts: off, but on after an update for a unit that already has a
  card folder or an approved card.
- `CarSizes` - the car-size rules the Home size check applies: a target of 76 units in both
  dimensions and text of 24 units, judged at the pixels Broady lays that many units out at, so a
  76-unit target passes on a scale where 76 units rounds down to fewer pixels.
- `SpeedPanelTextTest` - that every drive status text Home shows of its own - the speed card's
  destination and hint, the drive card's footer and the shell's weather conditions - in every shipped
  language, fits its box at 24 units at the normal text size, measured with the widths of Roboto Medium,
  that both cards show the arrival time of a trip text that does not fit whole, that the turn instruction
  has two lines on the lowest drive card a layout can ask for (`TurnBox`), that at the large text size
  (`TextFit`) a text of two lines keeps the full size and a longer one is held back so all of it shows, and
  that what the Location row in Settings says it is for fits one line at that size on a 1024-unit wide screen.
- `ShortcutSlots` - which of the saved shortcuts the card shows, that the favourites are the same, that its cells
  fit it, and that common app names are whole at the card's width in Solid on a screen 1280 units wide, and the
  shorter ones at its least width.
- `Match3Board`, `BreakoutRules`, `TubeRules` - the rules of the arcade's games: what a swap, a cascade, a shuffle, a
  bounce, a lost ball, a pour and an undo do, that a new puzzle can be solved, and that a saved game reads back and a
  damaged one, or a board for a field of another size, does not.
- `Session` - that a game that is left saves and exits once and is let go, also when it throws; that a game waits only
  where the field can read it, and is kept until the first move in another; and that a record is written when a game is
  let go or started again.
- `TurnRow` - that the distance to the next turn shows whole, with its unit, beside a game on a narrow screen and on a
  wide one, measured with the widths of Roboto Bold.
- `HomeCards` - which check of custom cards counts: only the newest asked for, and none once the wait has ended; that
  Home waits from the first one asked for until then; and that a layout needs only the custom cards it names checked.
- `UnlockWait` - that a start with the user unlocked goes on at once and listens for nothing, that one before the unlock
  goes on once and only after it, also when the unlock comes as it starts to listen, and never once its activity is gone.
- `StorageWait` - that with shared storage mounted the user's files are read at once, after one look; that Home waits for
  a late mount and is built once; that after the limit it is built without them and they are read once more when the mount
  comes; and that with no mount, or once the activity is gone, nothing more is read and the looking ends with it.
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
under 76 units or text under 24. It must pass too under each curated layout, and under Solid and Dock at
1024x600, while `ci/simapp` navigates and plays music, with the turn instruction and the player's like
button among what the check judged.
The same run puts look files in Broady's folder: a layout of its own, which Home must follow; a broken
theme and a broken layout, with which Home must still open with the built-in theme and the built-in
fallback layout; a layout in the `layouts` folder, which a tap in Settings must put on Home and save, and Column must
take over from once the file is gone; and a damaged
setting that makes the shortcuts card throw as it is attached, with which Home must still open
without it. It then puts custom cards there: a broken `card.json`, a script that throws and scripts that
loop forever must leave Home up and usable, and the run checks the approval prompts, that a card's web view
lives only while the card is on screen, that Home comes back with its card, and reads no card file on the main
thread, when the unit's language changes while Broady is hidden, a card's file is saved or Home was dropped behind
Settings, that no card loads with Advanced off, that an update starts with it on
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
1280x720 with it, a 1280x672 window: Home must log the layout it used and its variant,
and no two controls may partly overlap or leave the screen (`ci/check_overlap.py`). At 1280x720 it takes each by
night too, and All Apps with its shell by day and by night. At 1024x600 it takes Solid and Dock by night too, and the
Layout page, which must offer all three, by day and by night. It opens Solid there with five shortcuts saved, and a
layout of its own with the shortcuts card and favourites, at both text sizes: the card must show the first four and not
the fifth, the favourites the same four in the same order, and those saved must not change. Then it installs
the APK afresh and goes through the first-run card as a driver would: the card must come up, a tap on
each curated layout must put it on Home, the card must offer all three at 1024x600 too, its three one-tap grants,
each with Android's own confirmation, and Done must bring up a working Home, and a
grant taken back must bring the card back. The run logs the taps it took in Broady and in Android's
own screens. Last, Broady, now the home screen, gets a fix, location goes off and the emulator boots
again: the Home it comes up on must start from the saved fix and draw the map at that position.
`ci/perf.sh`, with made-up tiles in Broady's folder, counts the map's frames over 60 s parked on Home,
which must be 0, and fails when Broady, hidden behind Settings, lets go of no map tiles.
`ci/boot.sh` boots with Broady as the home screen: Android must start it before the unlock and ask nothing, Home
must come up after it as it was saved. With only home apps that can run before the unlock, Broady must still be the
default home app after the unlock, after one more HOME press and after a second boot. Then come two boots with one that
cannot: they print whether Android kept the default, choose Broady and Always when it asks, as a driver would, and fail
when it asks before the unlock or more than once in a boot, which is more than the limit README.md tells.
`ci/arcade.sh`, on an emulator of its own, switches the arcade on in Settings and takes its list and every game in the
middle of play, in the same languages and looks as the other screens and at 1024x600 in Column, and then the list,
Brick Break and Liquid Tubes at 1024x600 in Solid, whose bar along the top leaves a lower field. It fails when the arcade is
there before it is switched on, when a move in Gem Swap that lines up three does not score, when a game that is left
for its list, Home, All Apps, Settings or another app is not let go or leaves a view in the window, when anything draws
while nothing moves, or when StrictMode reports disk work.
A screen reader pass on a real head unit is still to be done.

## What comes next in the shape

The five sub-packages are built, and unit-specific code has one home. Custom cards have their own
place in `cards/custom`, and a second real head unit gets its own class in `units`; the vision, the
principles and the scope that later changes follow are in [VISION.md](VISION.md).
