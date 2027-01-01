# Architecture

How the code is put together today. Everything in this file describes what is in the repository now;
the vision, the principles and the scope are in [VISION.md](VISION.md).

## Shape

One Android package root, `io.github.eatheun.broady`, with five sub-packages and no libraries: `core`
(media, location, weather, apps), `ui` (the design units, the theme and the view builders), `cards`
(the built-in cards), `units` (one `Unit` per real head unit) and `arcade` (small games, each in a folder
of its own; see [ARCADE.md](ARCADE.md)). Beside it is the kit, `io.github.eatheun.kit`: the parts screens are made of, which
know nothing of Broady (see [The kit](#the-kit)). The activity and the notification
listener stay in the root package, because the manifest names them and a firmware's default launcher
setting follows the activity's name; the screens stay next to them. There is no
Gradle: `build.sh` calls `aapt2`, `javac`, R8 from the build-tools, `zip`, `zipalign` and `apksigner` directly, and
`test.sh` calls `javac` and the JUnit runner. Everything the app needs is in the APK; nothing is
downloaded at run time except weather, the language someone chooses, and map tiles from a tile source the owner sets.

```
AndroidManifest.xml        the HOME activity and the notification listener service
build.sh                   build, and optionally install over ADB
version                    the version name and code, which build.sh reads
release.sh, release-certificate
                           make and publish a release (RELEASING.md), and the certificate it must be signed with
shrink.pro                 what R8 must keep when it leaves out what nothing uses
debug/                     the Home size check, compiled into a debug build only
test.sh, test/             unit tests, outside src/ so they never reach the APK
ci/, .github/workflows/    build, unit tests, source and release script checks, emulator screenshots, performance and boot checks on
                           GitHub Actions
res/                       vector icons, the strings, the start theme, the palettes, the layouts, the network security config, ISRG roots
languages/                 the texts of a language to download, a file for each; not in the APK
languages.list             the signed list of those files, which the app has a copy of
kit/src/                   the kit: buttons, rows, sliders, dialogs, messages and the style they take
kit/sample/, kit/test/     a screen made of the kit that is not Broady's, and the kit's unit tests; neither is in the APK
src/io/github/eatheun/broady/
                           HomeActivity, Home, All Apps, Settings, NotifListener
src/io/github/eatheun/broady/core/    media, location, weather, apps, tiles, Env: no views
src/io/github/eatheun/broady/ui/      design units, colours, shapes, words, the look files
src/io/github/eatheun/broady/cards/   the built-in cards, and custom/ for HTML cards
src/io/github/eatheun/broady/units/   the Unit interface and one implementation per head unit
src/io/github/eatheun/broady/arcade/  the arcade, with a folder for each game
```

Views and view builders never go in `core`, and `core` imports nothing from `ui`, `cards`, `units` or `arcade`.
Apart from the generated `R` and `Languages`, the one class it names in the root package is
`NotifListener`, in `Media`: the listener must keep its class name there, because the user's
notification access is tied to it. [ADDING_A_UNIT.md](ADDING_A_UNIT.md) says how to add a head unit.

## The kit

`kit/src` holds the parts that screens are made of, each made once: `Button`, `Switch`, `TickBox`, `Choice` (a joined
bar), `Slider`, `Level` (a line or a ring that is only read), `Reading` (an icon over its percent), `Label`, `Row`,
`Card`, `Fold` (a card that folds), `Scroll` (what is higher than its room), `Field` (a search), `Tile` (a picture with
a name), `NameTile` (a name alone, with its letters and a sign at its end), `Cell` (an app or the like in a grid),
`Pages` (which page is in sight), `Picture` (a cover, or an icon where it is missing), `Swatch` (the colours of a style
at a glance), `Popup` with its kinds `Question`, `Picker` and `SliderPopup`, and `Message`. All of them take a `Style`,
which has every colour, size and font. The kit imports nothing of Broady's, reads no file and saves nothing. `build.sh`
compiles it first, with only Android beside it, so a use of the app in it stops the build, and then compiles
`kit/sample`, a screen of another app. R8 leaves a part that Broady does not use yet out of the APK.

- `Style` is made with a builder from a function that gives the colour of a name, the pixels of one unit, day or night,
  high contrast, the text scale, motion and the fonts. It never changes: `Theme.fit` makes a new one each time the screen
  is built again, from the colours the screens have.
- `Surface` is the one drawing behind every part, and a `Skin` says how a kind of it looks: its colours, the light along its
  top edge or the shade under it, its line and its `Shadow`. A shadow is drawn once for a corner, as a small picture whose
  edges stretch; in high contrast there is none, and a line around the part instead.
- `Plate` gives the same surfaces to a view that holds other things: a card, a small sheet, a raised one, a disc, a groove
  and one that shows only while it is pressed. Home's cards and those of the arcade are made of it. `Plate.pane` cuts a view
  that shows something of its own, such as the map, to the same round corners.
- `Popup` is everything that opens over a screen: a dialog as large as the window, with one card in it. No button floats
  outside the card. A tap beside it and the back key cancel it, which for a question is the safe answer, and a screen
  reader finds that space as a control named Cancel. `dismiss` closes it without an answer.
- `Steps`, `TextFit` and `GridFit` are its rules without Android: how a tap and a drag move a level, how a larger text size
  is held back to fit a line, and the rows of a picker.

Every dialog of Broady's is a `Popup` that goes up through `Dialogs`, and every short message goes through `Messages`. Every
screen is made of these parts, and `ci/check_kit.py` fails on one in `src` that is made by hand, such as another button, a
rounded surface or a press effect. What is missing goes into the kit, with its states in the sample. Only `Pen` draws
rounded shapes itself, for the pieces of the games and the small pictures of the layouts.

## The one activity

`HomeActivity` is the app's only activity and it is the HOME activity. It holds four screens - Home,
All Apps, Settings and the arcade - and one navigation: the shell the layout places, on every screen. A format 2
Home fills the whole window, and All Apps, Settings and the arcade fill what the shell leaves of it. Only a format 1
Home lives on a 1280x720 "stage" that is scaled about its centre to fit the window. All Apps and Settings start and end
where Home's cards do, also beside a shell on the start edge, unless the theme's `content-edge` starts them further in.
The other screens carry the same shell as Home, where Home has it: a format 2 shell over the window in window units, the
same depth, items and text, and a format 1 Home's shell across the top of the stage.
Switching screens only changes visibility, so there is no activity transition and no second activity to
bring back.

Only what is shown is built. `onCreate` loads, on a background thread, what Home is built from: the
preference files, the crash marks and recovery mode, the user's `theme.css`, `layout.json`, picked layout and
`tiles.json`, and, with Advanced on, the custom cards that layout names, checked. Until they are in,
the window shows a plain backdrop in the ground of Stone by day, which the manifest theme sets; then Home, with its shell, is built once, in the theme and layout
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
switched on in Settings. Storage that goes later is waited for the same way when a theme switch, the custom files
switch or a custom card's check finds it gone; through a theme switch the theme, layout and tile source read before are
kept, while a custom card is off Home until the storage is back. An update that would set where the Advanced switch
starts by the card folders leaves it unset until they can be seen.

Nothing is updated in place but the choices and statuses Settings shows: a change builds again only what it touches. When the screen size, the
theme, the palette, the picked layout, the language, the text size, high contrast, reduced motion, the custom files switch or the
unit's own locale changes, the stage is rebuilt from scratch with only the screen that is up, and the
others are built on their next visit. So it is for a change of Android's display size, also one that leaves the window's
pixels as they were. Settings keeps its scroll position through that, and All Apps its tab, page and search text; an open
dialog closes. Showing or hiding the speedometer,
changing the speed unit and saving a custom card's file rebuild only Home, now if it is up or else on its
next visit; changing the menu position rebuilds All Apps, Settings and their shell, and Home, whose shell follows it when
it is on the start edge. The Advanced and Arcade switches rebuild the same; opening or closing a page of Settings rebuilds
only Settings, whose first page comes back scrolled as it was left. That is cheap because building a screen is only adding
views, and it keeps the code free of incremental-update bugs.

`SettingsScreen` is the frame of Settings: the title row, and one page under it, which scrolls when it is higher than its
room. Each page is a small class of its own (`EverydayPage`, `PermissionsPage`, `LayoutPage`, `ColoursPage`,
`AdvancedPage`, `LanguagePage`) that only says which cards, rows and controls it has. `SettingsPage` makes them for all of
them from the kit, and builds a page again when what it says in `state()` is another one. `SettingsRoom` has the rules for
the room as plain numbers: where the title and the cards stand, how high the rows are, when two cards stand side by
side, and that the air under a page gives way where the page would scroll only for that air.

The arcade is the one screen that is never kept. It is built each time it is opened, in window units over what the
shell leaves of the window (`HomeActivity.ensureArcade`), and taken off when another screen is shown and when Broady is
hidden; a screen that is rebuilt while Broady is hidden goes without it. Taking it off is what ends the game in it:
`ArcadeHost` saves the game and lets go of it as it leaves the window. When Broady comes back, or the screen is rebuilt
for a setting or for shared storage that comes late or back, the game that was open is opened again from what it saved.
With the arcade switched off, or never opened, none of its classes is loaded.

`onStart` starts the GPS and `onStop` stops it, as a small window over Home, such as one of Android's own
boxes, only pauses Broady and the speed is still seen. `onResume` starts the media watch, and pressing HOME while
Broady is already in front closes any open dialog (`Dialogs`) and goes back to the Home screen.

`onResume` also reads, off the UI thread, the three grants Home needs: being the home screen,
location, and notification access. `FirstRunCard` covers the whole window, in window units, and
takes every touch in it, after a fresh install, with
one tap each for the three, the Home layouts to pick from with a preview of each (`LayoutPicker`), and Done; it is built
only while it is up, and a rebuilt stage gets a new one. `FirstRun` holds the rule for when it is up,
as pure code: until Done is first tapped, and again when a grant Broady had is taken back. While it or `LanguageStep`
is up, a screen reader reaches only that and not Home behind it (`HomeActivity.setupStep`). Broady has
a grant once it has seen it while the card is down, or when Done is tapped, so a grant the driver
never gave does not bring the card back; nor does the home screen, location or notification access given up
through Broady's own Settings rows, which drop it from the grants Broady had. Making Broady the home
screen goes through the unit's own way: on Android 10 or newer, unless the NWD property decides, that
is Android's home app dialog, and once that dialog has come back without Broady as the home screen,
the next tap goes the way the unit has without it.
Location is asked for from the card or the Settings row only, never at start; once Android stops
asking, the next ask opens Broady's app info instead.

Nothing that only showing needs is kept while Broady is hidden. `onStop` lets go of the map tiles in
memory, the map's tile requests and open downloads, and the pixels of the app icons (`HomeActivity.letGo`, which
logs `hidden: let go of ...`); a tile that finishes loading while hidden keeps no pixels either, and an app
that changes meanwhile is read when Broady is shown again. An activity that another one replaced stops only after that
one has started, so it leaves these alone. `onTrimMemory` at `TRIM_MEMORY_UI_HIDDEN` or
above does the same, but Android sends it only once the process has dropped to the background, and the
notification listener, once it has access, keeps the process above that. When Home is shown again, the map
asks for its tiles again from the disk cache or Broady's folder, and each icon is decoded again from its PNG
copy as it is drawn.
Android drops the drawn frames of a hidden window itself, and the timers of the cards and All Apps - the
player's progress, and the speedometer's and search's checks for a fix that stopped - stop whenever
their card or screen is not seen.

## Layout and theme

Every position in the code is written in units and turned into pixels by `Env.px()`. A unit is one
density-independent pixel, unless the window would then be less than 1024x600 units, the smallest screen
Broady supports, or more than 1600x900 in both directions; then the window is that many units in its tighter
direction (`LayoutFile.scale`). So text and targets keep their size, and on a large screen Home and the shell grow
with it, and a format 1 Home is never drawn over 1.25 times as large as it is. Home's format 2 layout and the first start
fill the window in units, `Stage.screenW` by `Stage.screenH`, and All Apps, Settings and the arcade what the shell leaves
of it. Only a format 1 Home is still written for the 1280x720-unit stage, which `HomeActivity` scales about its centre to
fit the window (`Stage.scale`). `Env` is the small class in `core` for what every package shares and no view is built for:
the scale, the language choice, and opening another screen or app.

All colours are in one file, `res/raw/palettes.css`: seven palettes, each by day, by night and in high contrast, in one
set of names. `ci/check_colours.py` fails on a colour written in the code, and on a text or an icon in any palette that
cannot be read on what it stands on. `Look.palette` gives the one picked in Settings with the user's `theme.css` over it,
and `Theme.take` reads from that, once for each time the screens are built, the colours for day or night and for the
contrast that is set. The kit's parts have them as one `Style` (`Theme.style`); what Broady draws itself, such as the map
and the games, has the same colours by name (`Theme.INK`, `Theme.ACCENT`, `Theme.CARD`, and so on). Views read them when they
are built, which is why changing the theme means rebuilding the interface rather than repainting it.

What the screens are built with is in classes with one job each:

- `Stage` - the size of the screen in units, where a view goes, and the scale of the 1280x720 stage of a format 1 Home.
- `Theme` - the colours, and whether it is dark, in high contrast and without motion.
- `Words` - the fonts and the texts, and how they fit their room.
- `Pen` - flat shapes on a canvas, for the games and for `Sample`.
- `core/Choices` - what the driver chose in Settings, and `core/DayNight` - whether the Auto theme is dark now.

A surface whose top and bottom colours are the same is filled plainly, with no gradient. The interface's icons are vectors
in `res/drawable`, on a 24x24 grid and tinted with the theme's colours. They are lines 2 wide, with these exceptions:
pause is a line 3.2 wide, play, next and previous are filled as well as outlined, and the Bluetooth mark is a filled shape
with no outline. `WeatherIcon` draws its shapes as lines 2 wide on the same grid.

The pages Colours and Layout in Settings have a tile of the kit for each choice, with a `Sample` in it: Home drawn small,
from the layout file and in the colours of a palette. On Colours all have the layout Home uses, on Layout all have the
palette in use, and both the day or night and the contrast that are set. A `Sample` is drawn when its tile is and keeps no
picture, so the pages hold no memory once they are closed.

The whole-screen background is the palette's `ground` colour, set as the window background by
`HomeActivity.windowColors()`: no bitmap is drawn behind the screens. Where a map has no tiles
to draw, the palette's `map` colour takes that place instead; with no tile source, that colour and the
car marker are all the map is.

## Languages

The interface language is a choice in shared preferences, not a system setting: `Env.locale` reads
it, `HomeActivity.applyLocale` points the resources at it, and `Stage.rtl` decides the layout direction
from it. The system overwrites the resources on every configuration change, so `HomeActivity` points
them at the language again each time. A right-to-left language mirrors the layout because `Stage.at`
measures x from the right edge and the stage and Home are set to right-to-left. A shell on the start edge keeps
the physical side the menu position names, and the map, the speedometer and the player controls keep their
direction. The labels live in
`res/values/strings.xml`, in English. `build.sh` writes the languages in the app into `build/gen` as `Languages.java`:
English, and the `res/values-*` folders that hold a `strings.xml`, which is only the right-to-left test language in CI.

Every other language is downloaded when it is chosen. `languages/<language>.properties` has a language's texts by name.
`Texts` puts a loaded file in front of the app's own texts, in `HomeActivity.getResources` and in the messages of `CustomCards`, which go through the app's
context; a text the file lacks, or has with other placeholders, stays the app's own. The APK keeps no names of texts,
so `build.sh` writes them into `Languages.java`, in the order of their numbers. `LanguageStore` downloads a file, keeps
only the one with the SHA-256 the list names, and gives no file when the kept one is damaged.

Which files there are is in `languages.list`: its number, one commit of main, and for each language its tag, its own
name and the SHA-256 of its file. The first line is a signature (ECDSA P-256 with SHA-256) of every byte after it. The
app has the public key (`LanguageDownloads.KEY`); the private one is kept by the owner of the project, is not the key
that signs the APK, and is never in the repository. `LanguageList` checks the signature before it reads anything, and
refuses the whole list for one thing it does not expect. `LanguageDownloads` decides what is downloaded:

- The newest list says which languages there are: the one `build.sh` put into this version (`Languages.LIST`),
  or the one fetched from main and kept since, whichever has the higher number. A list with a lower number is refused.
- A language that is not kept yet takes the file the newest list names, so a new one needs no update of Broady.
- A kept language stays as it is until a version of Broady comes with a list that is newer than the file and names
  another. It then takes the file that version's own list names, at that list's commit, also when a newer list was
  fetched since. A corrected text thus arrives with the version that has it in its own list, not before.
- Nothing is downloaded for a kept language when the newest list names the very file that is kept, as a correction was
  taken back.
- A language that is gone from the list stays where it is kept, and is no longer downloaded.

A list signed with a key the app no longer has counts for nothing, so a new version with a new public key is the way out
when the private key is lost or known to someone else. After a change of the key, removing a language and downloading it
again is enough to replace a text signed with the old one. `ci/language_list.py` makes the list and checks it in CI; see
[CONTRIBUTING.md](../CONTRIBUTING.md#languages-to-download).

`LanguageShelf` holds what the Language page shows: which languages there are, which are kept, which one is being
downloaded or failed, which one Broady is in and which one it waits for. The last two are saved apart, as `lang` and
`langNext`, so a restart in the middle of a download loses neither. It is plain Java; `AppLanguages` gives it Android's
side, one for the process:

- `load` runs on the start thread before Home is built, and shows the texts of the language in use. One that came since
  the last start is the one in use from then on. One whose file is damaged is downloaded again.
- `begin` runs once Home is up. It gets what is still waited for, or a newer file of the one in use, and reads which
  languages there are for that. It runs again when Broady changes over to a downloaded language before they were read. A
  failed download is tried again when Android reports a network that reaches the internet, and when the unit's time is
  set, as a wrong date fails every one of them.
- In a language of the app, with none waited for, which languages there are is read only when Settings opens or the first
  start asks for the language (`prepare`): checking the signature of the list loads Android's cryptography, which then
  stays in memory. In a downloaded language every start reads it, as a newer file may be due.
- `LanguageRow` is what one row of the page says and offers. When it changes only that row is made again.
- `LanguageSwitch` says when Broady changes over to a language that came: at once while a screen to choose one on is up,
  else once the car stands still (`Loc.parked`), else at the next start.
- `LanguageMatch` finds the language for a unit that Broady follows. A unit in traditional Chinese is not given the
  simplified one. `LanguageLetters` leaves out a language the unit cannot draw: it asks the font for each letter of the
  language's name and for a few rare ones of its texts. That opens Android's largest fonts, so it is asked only once a
  screen with the languages is up.

The list on GitHub is asked for when the Language page opens, at most once an hour, and never before: until then the one in
the APK counts. Nobody is asked anything at an update. Indonesian was in the app until 0.3.0, so 0.4.0 brings its file along
(`res/raw/carried_in.properties`) for whoever had chosen it or had a unit in it. At the first start `LanguageShelf` puts it
where a download goes, with the same check, and the version after leaves it out.

`LanguageStep` is the first thing after a fresh install: the same languages as tiles, the one of the unit in front, and an
arrow that goes on once one is picked. When the picked language does not come, the arrow goes on without it, and it is still
the one waited for.

## Text and touch targets

Text is 24 units or more and touch targets 76 units or more on every screen Broady draws, and the next turn, the trip
and the speed are 32 or more in every curated layout. The dialogs and the short messages have these sizes on
every screen, as they are drawn in window units, but for a `Question` too long for the window, whose text goes down to
16 units at the least. The one other smaller text Broady draws is the map's attribution, the tile provider's credit
line: it stays small fine print, a legal line rather than text to read while driving. The sizes hold on every screen but a
format 1 Home. That is laid out on the 1280x720 stage and scales with it, so on a screen of fewer units it comes out
smaller: at 1024x600 units the stage is scaled by 0.8, a 76-unit target is about 61 and 24-unit text about 19. The text size
choice is Normal or Large, with nothing smaller. At the large text size, `Stage.add` lets a text box that is too low grow upwards,
and `Words.textIn` holds a long line, or a text wrapped over a few lines, back to what fits its box;
`Words.titled` does so for a title and the line under it, which is never larger than the title. `Words.textIn` returns
at once when the text already shows as it was asked for, and measures without touching the view, so news that changes one
text lays out nothing else. Once built, a card, and the shell, fills in its texts only while it can be seen, and once
when it comes up; only the Shortcuts card and the shell's favourites take a change of their apps at once, seen or not.

### The theme and layout files

The built-in look ships as files rather than as numbers scattered through the code, so the look
can be changed without rebuilding, and so a head unit can be given its own without a new build:

- `res/raw/palettes.css` - the seven palettes. The driver picks one on the Colours page in Settings, which is saved as
  `palette` in the `ui` preferences; Stone, the first, is the default.
- `res/raw/solid.json`, `res/raw/dock.json` and `res/raw/column.json` - the three curated Home layouts: each
  one's shell, backdrop, panels and cards. Solid is the default, and Column is the built-in fallback, which
  Home uses when the active layout cannot be used on the screen.

A user's own colours and fonts are in a `theme.css`, which has no copy in the app. [THEMING.md](THEMING.md) has every name
it can set, and [LAYOUTS.md](LAYOUTS.md) every rule and field of a layout, with worked examples; `ThemingDocTest` and
`DocsTest` hold them to the code.

The driver picks a layout on the first-run card or on the Layout page in Settings: a curated one, or a file in the
`layouts` folder of Broady's own files directory, `Android/data/io.github.eatheun.broady/files` on the unit's shared
storage. Both show `LayoutPicker`, which offers those that fit the window and scrolls sideways when there are more than
it has room for. It reads the three from the APK as it is built, and the folder then too, on a background thread
(`Look.folder`); the rest of the time only the picked file is read. The pick is saved as `layout` in the `ui`
preferences, `solid`, `dock` or `column`, or `layouts/` and the file name, which `LayoutFile.inFolder` holds to a plain
name in that folder, and `Look.pick` drops the old one. A picked file that is gone or cannot be used gives Column. A
unit can have its own colours over every palette, or use one layout whatever is picked, by putting a `theme.css` or a
`layout.json` in the files directory itself. Such a file wins over the pick. In recovery mode none of these
files is read (see [Custom cards](#custom-cards)).

All are read by `ui/Look.java`: the user's files in use once when the activity starts, on its background
thread, and again, also off the main thread, when the day or night theme changes or shared storage comes
late or back; the theme is made from them once, and only the active layout, once for each window size, so nothing is
read while the interface is idle.

Every file of the user's has a size limit, and `ui/TextFile.java` reads no more of one than that: 16 KB for a layout and
256 KB for `theme.css` and `tiles.json`. `Json` refuses text nested more than 32 deep.

A user's file that is unreadable, too big or damaged is not an error: `Look` goes on without the `theme.css`, or for a
layout falls back to the built-in Column, which is also used when the active layout does not fit the screen,
and writes a line to the log each time it does. Broady still starts. `palettes.css` is the only definition of the
colours, so it has to read; `PaletteTest` checks that it does. `ui/RuleFile.java` reads the shape it shares with
`theme.css`.

`ui/ThemeFile.java` reads `theme.css`, which is not CSS but a small grammar of its own: blocks named `both`, `day`,
`night`, `day-contrast` and `night-contrast`, with `name: value;` rules in them. It sets what it likes, and what it leaves
out stays as the palette has it. Unknown names, a rule in the wrong block or a broken value all mean that the file is not
used, and not a half-applied one. A file from before the palettes has other names: `ThemeFile.NOW` reads each as the one
that has its job now, those in `ThemeFile.GONE` change nothing and are logged, and an accent of its own without an
`on-accent` has the near white on it that was always there. A `content-edge` out of its range is not used, and logged.

`LayoutFile` reads a layout and checks it for the size of the window. Anything wrong, in any variant, refuses the whole
file, and so does, for the variant the window uses, a card given less room than it needs (`LayoutFile.min`) or shell
items longer than the shell. A refused layout is logged with the reason (tag `Broady`, `adb logcat -s Broady`), and
every layout used is logged with its name, its variant (0 for none) and the window size in units. Column loads on
every screen of 1024x600 units or more, which `BlueprintTest` checks; below 1200 units wide it switches to its
variant. Dock switches to its own only where the layout itself no longer fits, at 1083 units wide. Solid has none.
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
which are read from there and never downloaded. `attribution` is drawn small on the map, as most
providers require: in a bottom corner, or else at the first place that no card, box or car marker covers,
along the edges and then beside a card (`MapRules.credit`). Each map draws its own, the drive card's too. A
file with no `url`, a `url` without the three places or with any other `{name}` in it, such as the `{s}` and `{r}`
of some providers' examples, an address that is not https or a path that leaves the folder, or a
`{key}` with no `key` is not read: the log says so, and the map stays plain. `tiles.json` is read when the
[other files](#the-theme-and-layout-files) are, and not at all in recovery mode. The map asks for tiles at
zoom 16 and draws them 256 units wide. Most providers serve them at 256 px; larger ones work too.

The tiles are drawn muted in the theme's colours: `MapRules.muted` makes a colour matrix that draws
a tile's light parts in `map` and its dark parts in `map-ink`, by their brightness, so in the night
look light tiles turn dark. The alpha of `map-ink` says how strongly: opaque leaves only the two
theme colours, and lower keeps that share of the tiles' own colours.

## Cards

A card is a `FrameLayout` subclass that builds its own children. `HomeScreen` places the backdrop,
panels, cards and shell the layout names; the built-in layout is Solid: a shell across the top, the map,
and in the corners the turn, the speed, the player and the shortcuts. `Shell` is not one of those cards: it is
Home's one bar, on the edge the layout names, and the other screens carry the same shell. Where panels leave the
map one part of the screen, the map is a card there (`LayoutFile.mapCard`).

Where things are on a card is worked out from its size by a rule without Android, so it can be tested: `Dial`,
`TurnBox`, `MediaBox`, `ShortcutSlots`. The card then only puts its parts there. A new number, distance or level
changes one text or one part and lays out nothing.

- `Shell`, `Clock`, `ClockFormats`, `WeatherIcon`, `Weather` - the shell and its items: the menu, the clock
  and date, the weather, the level buttons, the volume's minus and plus, the link status and the favourites.
- `Menu` - what the shell's items do and show: the Maps and Music buttons, and the WiFi and
  Bluetooth icons with the broadcasts that change them.
- `LevelPopup` - the volume or brightness the shell opens, on one tall slider. Once let go, it shows the level
  the unit took. A line says how it works, until a driver has dragged it once.
- The kit's `Steps` - how a tap or a drag moves a level, on that slider and on the one of `SliderCard`, and the step of the
  shell's minus and plus. A step is whole levels of the unit, at least one, taken from the level last asked for
  while the unit is still on its way there (`SliderCard.Source`), so quick taps add up.
- `MapBackdrop`, `LiveMap`, `MapRules`, `TileSource`, `Tiles`, `TilesCache`, `TileImage`, `Fetch`, `Pause` - the map that fills
  Home. `Fetch` and `Pause`, the wait for a server that refuses, serve the weather too.
- `TurnCard`, `TurnPanel`, `TurnBox`, `Nav` - the turn instruction: the card, what it shares with the drive card, where
  the arrow and the texts sit, and the instruction held.
- `SpeedCard`, `SpeedGauge`, `Dial` - the speedometer, whose number, unit and ring never touch (`Dial`), and what the
  navigation app says about the trip.
- `ShortcutsCard`, `Shortcuts`, `ShortcutSlots`, `AppPicker` - the six saved shortcuts and the four of them
  the card shows, which fold away.
- `MediaCard`, `MediaBox`, `MiniPlayer`, `Controls`, `Media`, `MediaProgress`, `MediaKeys` - the player: the card and where
  things are on it, the small one, and the three buttons both have.
- `ClockCard`, `DriveCard`, `SliderCard` - the clock card, the drive card (the gauge, the map and the
  navigation, laid out for whatever area it is given) and a level with a slider. A layout names them as `clock`,
  `drive`, `volume` and `brightness`; `SliderCard.Source` is also what `LevelPopup` moves.

### Custom cards

A layout file may name `custom:<id>` for a card in Broady's own folder, `files/cards/<id>/`, with a
`card.json` and an `index.html`; the format is [CUSTOM_CARDS.md](CUSTOM_CARDS.md). The pure rules live in
`cards/custom` with no Android imports: `CardFile` reads `card.json` (format 1, unknown keys logged once and
ignored), `CardCheck` balances `index.html`, the scripts and styles inside it and the card's own ones it
references, `CardFingerprint` ties an approval to the exact files, `CardStore` copies a new version into
private storage, checks the copy and keeps it as the snapshot the card is served from (so a broken edit never
runs, and the last working version survives a restart), refuses a folder over its limit unread and a `card.json`
over its own once it is copied, makes a snapshot again that no longer matches its fingerprint, deletes that of a
removed card, and marks a version that stopped responding so it stays off until its files change, `CardRequests`
gives each card a host of its own and decides what its page may reach, `PageWatch` decides when a running page is
taken off Home, `BridgeRules` decides every `broady` call and every load, and `Recovery` decides when repeated crashes
mean recovery mode. `CustomCards` is the only
place that reads those folders: it asks `CardStore` for the version to show, keeps approvals and the recovery
flag, and, while Home's layout names a custom card, watches the folder and its subfolders so saving a file
reloads Home, even for a card that is not on screen. The cards Home's layout names are checked off the main
thread before every Home that is built (`HomeActivity.showHome`): what was on screen stays up until then, only the
newest check counts (`HomeCards`), and a layout that names no custom card waits for nothing. The folders to watch are
listed off it too. `CustomCard` shows a note with the card's title until the card is approved, asks when that is
tapped, and creates the web view only while the card is on screen - Home shown and Broady in front - and destroys it
when Home is hidden, another app comes in front, or the card leaves, so a layout without a `custom:` card never loads the engine;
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
only the palette picked and the built-in layout - until the user turns them back on with the switch in that row.

All of this is behind the Advanced switch in Settings (`Choices.advanced`), off by default. While it is off,
`CustomCards.load` reads no card and Home watches no folder, so no web view, bridge or system command can
start, and the rows for them in Settings, Advanced can be read but not used; the user's theme and layout files still
apply. Recovery mode turns those files off too, so while it is on, the Custom cards row, which ends it, can be used with
Advanced off as well. So can the USB debugging row while USB debugging is on: its warning must be read, and whoever reads
it must be able to turn it off. At the first start with the switch, `CustomCards.startup` settles it by the rule in
`Advanced`: on only when Broady ran on the unit before and it has a card folder or an approved card.

The local ADB shell is behind Advanced with one explicit exception: making Broady the home screen, and
restoring the previous one, from the first-run card or Settings, Permissions. The first run depends on it, so
its `LocalAdb` commands (see [Units](#units)) run with Advanced off too, and only when the user taps that button; giving
the home screen back asks first.

An app cannot hand back what Android granted it, so the buttons on the Permissions page open Android's own page for that
grant, to give it or to take it back; only location is first asked for with Android's question, and the home screen goes
the unit's own way. `GrantPages` has the pages for each grant and Android version, the best one first,
and `Env.start` opens the first one the unit has; the last is always Android's page about Broady.

## Where the data comes from

- `Loc` reads GPS fixes and is only running while Broady is on screen. `GpsSpeed` turns a fix into a
  speed and treats a fix older than four seconds, or one that is not from GPS, as an unknown speed,
  which the speedometer shows as a dash in an empty ring, never as 0.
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
  position, a turn of the marker, tiles that arrive, a turn instruction that comes or goes on the
  drive card, which moves the car clear of it (`TurnBox.car`), a card or box that comes or goes and moves
  the provider's credit, or, with tiles, a move of at least a whole pixel (`MapRules.moved`), and once when
  it can be seen again. It asks for the tiles it misses at each draw, the car's own last, which is fetched
  first (`MapRules.nearestLast`). Without tiles a move changes nothing on screen, so it draws nothing. A
  parked car draws no map frames. With the `log.tag.BroadyMap` property set to `DEBUG` before Broady
  starts, it logs each frame it draws, which is how CI counts them.
- On Home a new number, a new second of a song or a new speed draws only itself again, and so do a new score in a game and
  the caret in the search of All Apps. Android limits what it draws to a
  view only when the view's parent clips its children, and a shadow needs a parent that does not. So the parts with a
  shadow stand in a layer of their own (`Stage.raised`), and what changes often stays out of it. All Apps
  has no such layer, as a screen reader would then read the filter and Manage before the title: there the search field
  stands in a frame that clips it. The debug build's size check (`HomeSizeCheck`) fails on a level whose parent does not
  clip it.
- The Auto theme follows the sun at the last fix: `Sun` works out sunrise and sunset there, offline,
  and `DayNight.dark` makes the theme dark from sunset to sunrise. Until the first fix it falls back to
  dark from 18:00 to 06:00 by the unit's clock. Before either, Auto is dark whenever Android's night
  mode (`Configuration.uiMode`) says night, which some head-unit firmwares set from the headlight or
  illumination wire; no head unit has been checked to drive it from the headlights yet.
  `HomeActivity` checks every minute, once more as soon as the first fix comes, and whenever the
  night mode changes.
- `Tiles` fetches map tiles from the owner's `TileSource`, and starts only once there is one. While Broady
  can be seen it keeps in memory as many as the maps on screen can draw and one row more
  (`MapRules.tilesHeld`), so a drawn tile is never pushed out by another. A tile larger than 256 px is made
  256 px as it is unpacked, and one over 2048 px or 1 MB (8 MB in Broady's folder) is refused. Tiles it
  downloads are also in a disk cache that is trimmed to about 40 MB, at the first tile a run saves and every
  50th after it; one that was cut off, by the connection or by a power cut as it was written, is not saved
  or not used (`TileImage`). A tile older than 7 days, or dated over a day ahead, is shown at once and asked
  for again behind it, with its date, so the server need not send one that did not change; it stays until a
  newer one is there. One thread reads the disk and two ask the server, so a slow server holds back no tile
  that is on the disk. They work through a queue of as many tiles as memory holds, and at least 24, so every
  tile of one draw fits; newest first, because the car keeps moving. While no map can be seen, behind All
  Apps for one, the queue is emptied and open downloads are stopped. The maps draw once for the tiles that
  arrive within 150 ms. When Android says memory is short while Home is in front, only the tiles being drawn
  are kept. `Fetch` limits each download, for the weather too: its size, 3 redirects, and the time in all
  with the redirects: 15 s for a tile, 20 s for the weather. A tile that failed may be asked for again once
  30 s have passed, the next time the map draws; with a source on the internet, also at once when a network
  comes up or first gains internet: a network callback clears these marks, not the longer waits below, and the
  map draws once to ask for them. A one-off failure on a network that already has internet waits for the
  map's next draw. Nothing times a retry, so a parked car draws no other map frames. A tile the server does
  not have (404, 410) is left alone for a day. A server that refuses (401, 429, or 503 with a `Retry-After`) is asked for
  nothing for as long as its `Retry-After` says, a day at most, or for 1 minute, then twice as long each
  time up to 30. Some servers answer 403 for a single tile they do not have, so one 403 holds back only its
  tile, for an hour, or twice its `Retry-After` when that is longer. 403s in a row with no tile in between
  count as a refusal: from the second one while the server has sent no tile yet, and after a tile from the
  seventh. All these waits hold back only the server: a tile with an old copy on the disk is read from there
  again whenever it is no longer in memory, and one known not to be there is not looked for again until its
  wait is over. They run on the time since the unit started, so
  setting its clock does not change them, and end with the process. The first failure of each kind in a run
  is logged, without the address or the key. `TilesCache` holds the queue, the ages and the waits as pure
  rules. The disk cache of the builds before tile sources, `cacheDir/tiles`, is deleted at start.
- `Weather` asks Open-Meteo for the current weather at most every 30 minutes, or when the position has
  moved more than 10 km, and keeps the last result so it shows immediately after a restart. The shell
  and the clock card ask for it (`ClockCard.askWeather`) only while on screen: as they come up, with
  each new fix and every minute, the shell also when the network changes, so a parked car with no new
  fix still gets new weather, for its last position in this run. After a failed request the next one
  waits at least 5 minutes, or 1 minute while there is no weather to show or after a move of more than
  10 km (`Weather.due`). A server that answers with an error is left alone for 1 minute, then twice as long
  each time up to 30, or for its `Retry-After` when that is longer. Unlike for the map, this wait also grows
  when the server names a time (`Pause.backOff`); having no internet does not count. A result 3 hours old is
  no longer shown (`Weather.now`). The city name comes
  from Android's own Geocoder and changes only together with the weather. A request gets 20 s in all:
  the name gets what the weather left of it, and when none came by then the weather shows without a
  name, never with the old one. No other lookup starts while one still hangs. A failed request saves
  nothing, and every place that shows the weather is told when a request ends. With no weather to show,
  the text says why: location is off, there is no fix in this run, or only the weather is missing.
- `Media` follows the active media session for the player card and the mini player, and remembers the
  app that played music last so the player's buttons have somewhere to go when no player is open. It
  listens to every open session, so one that starts to play takes over from a paused one, and starts
  again when notification access is given back. The cards read the metadata and state it holds from the
  session's callbacks, not the session itself, and `MediaProgress` works out the position from the last reported position and speed as a pure rule.
  The buttons use the session's transport controls; a session that says it handles media buttons and not those gets the
  press of a media button instead.
- `NotifListener` is a notification listener service used for exactly two things: media sessions and
  the navigation notifications of Google Maps, Waze, Sygic and OsmAnd. A repost of the notification
  whose instruction `Nav` holds is read on its own, and redraws the cards only when its text or its icon changed.
  A notice of work going on, such as a map download, is not taken for a turn, and one from OsmAnd is taken for
  one only when it gives a distance or OsmAnd calls it navigation, which its trip recording does not
  (`NotifText.isTurn`).
  The active notifications are gone through, in the system's order, only when the listener connects,
  when a navigation app's notification is removed, when another notification with an instruction posts while
  one is held, or when the held one no longer carries an instruction. `NotifText` picks the distance
  out of that notification text, and shortens its trip text to what fits a card, never leaving out the
  arrival time, as pure rules.
- `Apps` reads the installed app list on a background thread, sorts it and categorises it. When apps are installed,
  updated or removed it reads those again, once for all changes within a second, and it logs each read as
  `app list: read ...`. Each icon is an `AppIcon`: a PNG copy made on that background thread, and pixels that
  are decoded from it, on another one, as a view is given the icon or the page before it in All Apps shows; a draw
  that comes sooner decodes them itself, so no icon blinks. They are freed when Broady is hidden, and
  when All Apps or an app picker is left, but for the icons on the screen that is up then.

## Preferences

User settings live in shared preferences, one file per area: `ui` (theme, palette, picked layout, menu position,
speedometer, the language in use and the one waited for, speed unit, text size, high contrast, reduced motion, Advanced, the arcade, and the previous NWD
launcher property so it can be restored), `shortcuts`, `apps` (hidden apps, sort order, how often each
app was opened and the last 18 apps opened), `media` (the app that played last), `volume` (whether the
NWD volume request has worked), `weather` (the last result), `fix` (the last position, which `Loc`
saves for the next start), `cards` (custom-card approvals, recent crashes and recovery mode;
developer mode is never saved), `firstrun` (whether the first-run card was closed with Done, and the
grants Broady had then and since), `gps` (whether the GPS chip repair runs at start-up), and `arcade` (the record in each game, and the game left half way). Each is opened through the application context (`Prefs.get`), and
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
`ci/screenshots.sh` fails on it at start and resume. The Home size check (`HomeSizeCheck`, in `debug/`) is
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
  The next step comes as soon as the stored level arrives, for a built-in slider and a custom card alike:
  `NwdUnit` observes that level while a slider watches the source or a target runs. The class comment of
  `VolumeSteps` has the pace. It also offers the GPS chip repair (`GpsRepair`, run by hand from Settings,
  Advanced or at start-up by `GpsBoot`/`GpsService` in the foreground) only where the
  `persist.sys.nwd.gps-hw.version` property and the `gps.zkwAT6558R.so` driver exist, off by default.
- `UnitChoice` holds the detection rules as pure code with no Android imports, so unit selection is
  tested without a device.
- `LocalAdb` runs a shell command through the unit's own ADB on 127.0.0.1:5555, so it needs no
  computer; it speaks the ADB wire protocol and its authentication is adapted from KlikDash's
  `Tweaks.java`. It keeps the key it shows adbd, and makes a new one when that is damaged.
  Broady runs a system command to switch the home screen, and, with Advanced on, an approved
  custom card can run one through its `broady` bridge, only with its own system-command
  approval or while developer mode is on, with USB debugging on, and at most 256 characters long. No
  other app can start one.
- `HomeSwitch` keeps the parts every unit shares: reading a property, Android's home app dialog, the
  dialogs around a failed attempt, and the Android home settings.

`SliderCard` puts a `Reading` and a `Slider` of the kit side by side and has their `Source`, and its two builders ask `Units.get` for the
value; no card knows which unit is running. `build.sh install` sets the NWD property after
installing, which is the computer-driven way of doing what the Settings button does.

`UnitInfo` and `UnitReport` build the unit report the Settings button copies: a fixed list of fields,
and nothing private. [ADDING_A_UNIT.md](ADDING_A_UNIT.md) is the guide for a second unit.

## What is tested

`test.sh` compiles and runs the pure rule classes only, because they hold the logic that is easiest to
break and needs no device:

- `NotifText` - picking the distance out of a navigation notification, when two texts are the same, which
  notices are a turn, when a text has something to read, and that
  a trip text too long for its box loses its other parts before its arrival time.
- `Nav` - when a reposted turn instruction counts as unchanged, when the cards are told to redraw, and which icons
  are a full picture, which is not tinted.
- `MediaProgress` - the playback position from the last reported position, speed and state, which
  states show as playing and which one as paused, and that a time of an hour or more is written with its hours.
- `MediaKeys` - which sessions get a media button instead of the transport controls, and which key the play button is.
- `GpsSpeed` - when a fix counts as a speed, and when it says the car is parked.
- `AppOrder` - the order of All Apps: the apps opened last first, then the rest A to Z.
- `GridRules` - when a drag or a fling turns the page of All Apps, and where a key goes at the end of a row, with two
  rows to a page or one; and how large the picture of an app is in a row of some height.
- `ScreenRoom` - where the title, the content and the mini player are on a screen beside the shell, and which screens
  are small; `AppsRoom` and `SetupRoom` - the same for the rest of All Apps, also over the keyboard, and of the first start.
- `LabelWords` - finding an app by a word of its label, where a short word must stand alone, and by what is typed in
  search, whatever its case and accents.
- `TilesCache` - the request queue, that the disk never waits for the server, dropping what is in it while
  hidden, the waits after a failure or a refusal and that they never hold back the disk, the retry when a
  network comes up, age and disk trimming.
- `Fetch`, `TileImage` - the limits on a download, against a server that never answers, never ends, drips or
  redirects in a loop; stopping one, an unchanged copy, and the wait an error asks for; which tile files are
  cut off, and how far a large tile is made smaller.
- `LanguageStore` - which texts of a language file are shown and which stay English, that every file in
  `languages` is shown whole, and, against a server on this machine, that only the very file named by its SHA-256 is
  kept, only over https, and that a missing, damaged or half file is none.
- `LanguageList` - that only a list signed with the right key and exactly as it must be is read, and that the app reads
  the one in the repository. The tests make their own key while they run.
- `LanguageDownloads` - which list counts, that a new language comes at once and a corrected one only with the next
  version, a language that is gone, an older list, and a new key.
- `LanguageShelf` - choosing, changing over, updating and removing a language, against a server on this machine: a
  restart in the middle, no internet, another file, a full disk, an old list, and Indonesian with no network.
- `LanguageRow`, `LanguageMatch`, `LanguageLetters`, `LanguageStepRoom` - what a row offers in each state, which language
  a unit gets, which it has no letters for, and where the tiles of the first start's language step are.
- `NetworkTries` - that a network is tried once each time it reaches the internet, and not again for the same report.
- `MapRules` - where a position falls on the map, that the map draws again only for a move of at
  least a pixel, that memory holds every tile a map can draw, that the car's own is fetched first, that no
  card covers the provider's credit, when a fix is saved, and the muted tile
  colours from the theme.
- `TileSource` - what a `tiles.json` reads and refuses, and that the key reaches only the tile
  address.
- `VolumeSteps` - that each volume request is one level from the stored one and inside the range, that a turn
  of the knob or a request without an answer ends the target and the next one tries again, which Bluetooth
  states are a call, that the level keeps up with a drag and gets louder no faster than its pace, and that
  quick taps on the shell's minus and plus add up while the level the unit reports lags behind them.
- `Steps` - that a tap anywhere on a level bar moves the level by at most one step, that a step
  is whole levels of the unit and at least one, that a press is a tap until it moves past the touch slop, and
  that a drag starts from the current level.
- `ClockFormats` - the time in 12 and 24 hours, that the time formatter and the one date formatter for
  each pattern follow a change of the locale or the 24-hour setting, and that two date patterns shown
  together each keep their own formatter.
- `UnitChoice` - which unit a head unit is, from its properties and its MCU volume value.
- `GpsRepair` - whether the GPS chip repair is offered (the chip property and the driver library), the repair
  command, and the start-up checks (6, 30 s apart, at most 3 repairs) against a stand-in shell.
- `GpsShell` - what a shell command answers: its trimmed output on success, `error <code> <output>` otherwise.
- `UnitReport` - the unit report text, the addresses it masks and the build user it leaves out.
- `Weather` - WMO weather codes to icon shapes and to the keys of the translated texts, the age a result
  may have, when the next request may start, how long a server that refuses is left alone, what a request changes when it ends, and the time a reply
  and a city name get.
- `Sun` - sunrise and sunset at given places and dates against the US Naval Observatory's times, the
  midnight sun and the polar night, and the Auto theme's rule with the night mode, with a fix and with
  the clock fallback.
- `FirstRun` - when the first-run card is up: after a fresh install until Done, and when a grant Broady
  had is taken back, but not one the driver gave up in Broady.
- `GrantPages` - which of Android's pages is opened for each grant, on every Android from 7 on, and that the page about
  Broady is always the last one to try.
- `SettingsRoom` - that the first page of Settings, and a page of five rows, are whole on the screens Broady is made for,
  the second with less air under it over the Dock at 1024x600, that a row is never lower than a finger needs, and where
  two cards stand side by side.
- `TextFile` - that no more of a user's file is read than its limit, and that a byte-order mark is left out.
- `Json`, `ThemeFile`, `LayoutFile` - the look files: what they read and what they refuse; that a `theme.css` goes over the
  palette, and one from before the palettes (`test/old-theme.css`) colours everything as it did; and that a format 1
  layout keeps the size it gives a card, but for the turn, speed and drive cards, which are drawn at their least size in a
  smaller place.
- `Palette` - that every palette has every colour the kit and the screens ask for, by day, by night and in high contrast,
  and how the blocks go over each other.
- `TextFit` and `GridFit` of the kit - that a line gets the larger text size only as far as it fits and never one under the
  normal size, and that a picker shows a part of its next row.
- `ThemingDocTest` and `DocsTest` - that THEMING.md has every colour with its value and every old name, that LAYOUTS.md has
  every shell item and card with its size, that their worked examples read, and that the window's first colour is the
  ground of the first palette by day.
- `Blueprint` - the format 2 layout checker: the grid, the shell, where its items stand and when it has the arcade's
  button, how many units a screen has, the panels, the card minimums, the variants and the checks on load; the curated layouts, Solid, Dock and Column,
  at 1280x720, 1280x672 and 1024x600, with none of them overlapping at any size; that Solid's cards are in
  the four corners at every size, and that Dock uses its variant only where the layout itself no longer fits; that the car
  on the map is in sight in all three from 1024 to 2560 wide, with the menu on either side, and in the middle of what is
  free in Solid and Column; where the map is a card; the
  built-in fallback on every screen from 1024x600 to 2560x1600; which saved picks are a file in the
  `layouts` folder; and that only a tap on the curated layout picked and in use changes nothing.
- `Advanced` - where the Advanced switch starts: off, but on after an update for a unit that already has a
  card folder or an approved card.
- `CarSizes` - the car-size rules the Home size check applies: a target of 76 units in both
  dimensions and text of 24 units, judged at the pixels Broady lays that many units out at, so a
  76-unit target passes on a scale where 76 units rounds down to fewer pixels.
- `TextRoomTest` - that every text of the app's own with a room of a fixed size fits it whole, in every language of
  `res` and of `languages`, on five screens, in the three curated layouts and at both text sizes. The rooms, sizes and
  fonts are read from the layout code: `LayoutCode` finds the expressions in `src` and `kit/src` and works them out, so more words, a
  smaller room or a larger text fails this test. It reads the source and draws nothing, so a layout that is only
  written in another way can fail it too: look at the test beside the layout then, and correct the words it searches
  for. The widths are those of Android's own fonts (`Letters`): Roboto for Latin, Cyrillic and Vietnamese, in
  `roboto.txt`, one em for a Chinese or Japanese letter, and Noto Sans Tamil UI for whole syllables of Tamil, in
  `tamil.txt`. A letter or syllable without a width fails the test. A new text must be checked there too, or named with
  the reason it cannot be: it is only read aloud, or is in a question or a message, which breaks onto more lines. The
  rows, the answers and the joined bar of the dialogs are rooms like any other, read from the code of the kit.
- `SpeedPanelTextTest` - that the next turn and the trip are 32 units and whole in every curated layout, and the
  trip always has the arrival time; that the least cards a layout can ask for show the whole instruction
  (`TurnBox`); that a distance, an instruction and a trip in a script with tall letters have the height for their
  line; that the car on the drive card's map is clear of the turn and the trip; that the large text size
  (`TextFit`) is held back only as far as needed, and found in a few measurements, and an artist is never larger
  than the title over it.
- `Dial` - that the number, the unit and the ring of the speedometer do not touch, at every size and text size and
  with the unit of every language, and that only the number changes as the speed gains a digit: the ring and the
  unit stay as they are, and the filled part never steps back while the speed rises.
- `MediaBox` - that nothing on the player card is over another and every button has room for a finger, at every size and
  both text sizes, with a like button and without.
- `ShortcutSlots` - which of the saved shortcuts the card shows, that the favourites are the same, that its cells
  fit it, and that common app names are whole at the card's width in Solid on a screen 1280 units wide, and the
  shorter ones at its least width.
- `Match3Board`, `BreakoutRules`, `TubeRules` - the rules of the arcade's games: what a swap, a cascade, a shuffle, a
  bounce, a lost ball, a pour and an undo do, that a new puzzle can be solved, and that a saved game reads back and a
  damaged one, or a board for a field of another size, does not.
- `Session` - that a game that is left saves and exits once and is let go, also when it throws; that a game waits only
  where the field can read it, and is kept until the first move in another; and that a record is written when a game is
  kept, let go or started again, and a kept game goes on.
- `LocalAdb` - that Broady's ADB key is read back as it was made, and that an empty, cut or blank one is replaced.
- `TurnRow` - that the distance to the next turn shows whole, with its unit, beside a game on a narrow screen and on a
  wide one, measured with the widths of Roboto Bold.
- `HomeCards` - which check of custom cards counts: only the newest asked for, and none once the wait has ended; that
  Home waits from the first one asked for until then; and that a layout needs only the custom cards it names checked.
- `UnlockWait` - that a start with the user unlocked goes on at once and listens for nothing, that one before the unlock
  goes on once and only after it, also when the unlock comes as it starts to listen, and never once its activity is gone.
- `TouchPause` - that the second tap of a double tap is ignored after something else came under the finger, in every
  window, and any touch under an open dialog, while a touch that began before is taken to its end.
- `StorageWait` - that with shared storage mounted the user's files are read at once, after one look; that Home waits for
  a late mount and is built once; that after the limit it is built without them and they are read once more when the mount
  comes, or when storage that went later is back; and that with no mount, or once the activity is gone, nothing more is
  read and the looking ends with it.
- `CardFile`, `CardCheck`, `CardFingerprint`, `CardStore`, `CardRequests`, `CardPermissions`, `BridgeRules`,
  `PageWatch`, `Recovery` - the custom-card rules: what a `card.json` reads and refuses, which line a broken
  script or page breaks on, how an approval is tied to the files, that a broken edit keeps the last working
  snapshot and its approval while a working one is asked about again, that a folder over its limit is not copied,
  that a damaged snapshot is made again and a removed card's goes, what a card's page may reach, what the
  approval prompt says, every permission decision, when a running page is taken off Home, and when recovery
  mode starts.

The screen itself is checked in CI on an emulator, not by unit tests. The header of
[`ci/screenshots.sh`](../ci/screenshots.sh) is the one list of the screenshots those jobs take and of what they
check.
`ci/perf.sh`, with made-up tiles in Broady's folder, counts the map's frames over 60 s parked on Home,
which must be 0, and fails when Broady, hidden behind Settings, lets go of no map tiles.
`ci/boot.sh` boots with Broady as the home screen: Android must start it before the unlock and ask nothing, Home
must come up after it as it was saved. With only home apps that can run before the unlock, Broady must still be the
default home app after the unlock, after one more HOME press and after a second boot. Then come two boots with one that
cannot: they print whether Android kept the default, choose Broady and Always when it asks, as a driver would, and fail
when it asks before the unlock or more than once in a boot, which is more than the limit the [Install section](../README.md#install) tells. One
question more is let through only when Android's own chooser crashed on the first answer.
`ci/arcade.sh` and `ci/drawer.sh` check the arcade and All Apps, each on an emulator of its own; their headers list what.
A screen reader pass on a real head unit is still to be done.

## What comes next in the shape

The five sub-packages are built, and unit-specific code has one home. Custom cards have their own
place in `cards/custom`, and a second real head unit gets its own class in `units`; the vision, the
principles and the scope that later changes follow are in [VISION.md](VISION.md).
