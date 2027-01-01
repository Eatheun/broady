# What is on the home screen

Names below are the English on-screen labels; the interface language is a choice in Settings, as
described under [Languages and accessibility](LANGUAGES.md).

## Cards

| Card | What it does |
|---|---|
| Shell | Home's one bar, on the edge its layout names, across the top in the built-in layout: Home, Maps, music, All Apps and Settings as icons, the clock and date, the current weather, a Volume and a Brightness button, and the WiFi and Bluetooth status. A layout may also give it favourites, the same apps in the same order as the Shortcuts card, and a minus and a plus for the volume, as Dock does. Weather comes from [Open-Meteo](https://open-meteo.com) (free, no API key), refreshed at most every 30 minutes or when you move more than 10 km, and no longer shown once it is 3 hours old. |
| Volume and brightness | The shell's Volume and Brightness buttons each show their level and open a tall slider to drag. A tap beside it closes it. A tap on the slider moves the level one step toward the tap, and a drag starts from the current level, so the level never jumps. Both follow changes made elsewhere, from a knob, the steering wheel or the system. A minus and a plus in the shell move the volume by the same step for each tap. On an NWD head unit Broady asks the firmware for its real volume, as the unit's own slider does, one level at a time, and leaves it alone during a call. That request was tried on a K2401 and works; how the volume follows a drag is not tested on the unit yet. |
| Map | The map fills the screen and the cards float over it; in Column it is a card of its own beside them. It is centred on your position, with a car marker, and the last position is kept, so the map shows it as soon as the unit starts, even with GPS off. Broady ships no map tiles: with no tile source set, the map is a plain backdrop in the theme's map colour with the car marker. With a source you set in `tiles.json` (below), it shows those tiles, muted in the theme's colours. It draws again only when the picture changes, so a parked car costs no map frames. |
| Turn | The turn instruction from Google Maps, Waze, Sygic or OsmAnd notifications, shown while navigation runs. Tap it to open the navigation app. A Google Maps route line cannot be drawn: Android does not let a launcher show another app's screen. |
| Speed | Speed from GPS on a 0-140 km/h ring, with the number in km/h or mph as chosen in Settings. It shows a dash in an empty ring when the GPS signal is lost (a tunnel, a basement) instead of 0 or a stale number. Beside it is what the navigation app says about the trip. Tap it to open the navigation app, or, without notification access, Android's page to allow that. |
| Shortcuts | Four app icons in a 2x2 grid as wide as the card, with room for their names. Tap the title bar to fold them away or bring them back. Tap the pencil, or long-press an icon, to change them. An unset slot falls back to a matching app on the unit. Six can be saved: the apps you picked are shown before the unset ones, in the order they are saved, and one that does not fit stays saved. Clear a shown one to bring it up, or see all six with Add to Shortcuts in All Apps, which marks the ones not on the Shortcuts card. |
| Player | Album cover, title, artist, progress and previous/play/next controls for any app that publishes a media session (Spotify, YouTube Music, radio, and so on). The like button appears when the playing app offers one. With no player open, previous, play, next and the Music button each open the app that played music last, or a fallback player when none is recorded. |

## All Apps

All Apps, Settings and the arcade carry the same shell, on the same edge with the same items, so there is one way
around. Settings puts a shell on the start edge on the left or on the right.

All Apps lists up to six apps you opened last, then the rest A-Z, in a paged 6x2 grid. It has All,
Navigation, Media and System tabs, a mini player, and a Manage menu that can sort by most opened
instead and brings hidden apps back. Long-press an icon to add it to a shortcut, open its app info,
or hide it. Search works only while GPS says the car stands still: it is off while the car moves and
while the speed is unknown, as in a tunnel or with location off. It finds a name with or without its accents.

## Settings

Settings holds the theme: Light, Dark, or Auto, which is dark from sunset to sunrise at the last GPS
position, worked out on the unit with no network, and from 18:00 to 06:00 until there is a position.
Auto is also dark whenever Android's night mode is on, which some head units switch on with the
headlights; no unit has been checked to do so yet. It also holds the Home layout, on a
page with a preview of each and, while one with the bar down the side is in use, the side it is on (left or right),
the speedometer (km/h, mph or off), the text size, high contrast, reduced motion and language choices
described under [Languages and accessibility](LANGUAGES.md), and Permissions, which
opens a page with a row for each permission you grant yourself, its current status and a button to
grant it or take it back. On a 1280x720 screen each page fits without scrolling.

## Advanced

The Advanced switch, on the last page of them, is off by default. The page has a Custom cards row, whose long press
turns every custom file off, an Arcade row, a Developer mode row that skips card approvals until the next restart, a
USB debugging row that warns while USB debugging is on, and the unit report. On a unit that offers a repair
(such as the GPS chip repair on the NWD K2401, where its driver and chip property exist), the page also has a
row for each repair: a switch for the run at start-up, off by default, and a Run button to run it by hand. While the switch is off the rows can be read
but not used, except for USB debugging while it is on, so that you can always turn that off. While it is off, too, no
[custom card](CUSTOM_CARDS.md) is loaded, and its files and approval are kept. A unit that
already had an approved card or a card folder before the switch existed starts with it on.

## Arcade

The Arcade row puts a button for the arcade in the bar, right after All Apps, or a tile in All Apps where the bar
has no room. The arcade has three small games for passengers: Gem Swap (line up three), Brick Break and
Liquid Tubes. A game waits when it is left and is carried on later. The games run at any speed, with the next
turn beside them while a route is on. The driver can see this screen too, so check the rules on games in the
car where you drive. Nothing of the arcade is loaded until it is opened; [docs/ARCADE.md](ARCADE.md)
says how it works and how to add a game.

## Recovery mode

The Custom cards row can also be used with Advanced off while recovery mode is on: after three crashes
within ten minutes Broady turns every custom file off, your theme, layout and map tiles too, and the
switch in that row turns them back on.

## First start

After a fresh install, Broady first shows its languages by their own names, the one of the unit in front. Pick one and go
on with the arrow: English is there at once, and any other is downloaded. When it does not come, Broady says so, goes on in
English and tries again later. Then a first-run card over the whole screen asks for the three things Home needs: to be the
home screen, location, and notification access. Each is one tap on the card, then Android's own
confirmation, and Done closes the card, so with the two for the language Home works after six taps in Broady. The card also offers
three Home layouts, each with a preview: Solid, with one bar across the top; Dock, with a bar along the
bottom and your favourite apps in it; and Column, with everything on the driver's side beside an open map. A
tap puts one on Home, and Layout in Settings changes it later. If
Android later takes back one of the three, the card comes back once, and Done lets it be.

![The Dock layout: speedometer and player at the left, an open map at the right, the bar along the bottom with favourite apps.](screenshots/layout-dock.png)

![The Column layout: a narrow bar down the left side, speedometer and player beside it, an open map at the right.](screenshots/layout-column.png)

## Colours

Broady comes in seven palettes, Stone, Clay, Honey, Fern, Lake, Dusk and Wattle, each by day, by night and in high
contrast. Colours in Settings shows a small Home in each, and a tap puts one on every screen.

## Files of your own

The look itself ships as small files rather than as numbers in the code: `res/raw/palettes.css` for
the colours, and a layout file for Home's bar, backdrop and cards, placed on a
grid that fills the screen. A head unit can be given colours and fonts of its own with a `theme.css` in
`Android/data/io.github.eatheun.broady/files`, and layouts of its own in the `layouts` folder there, which
Layout in Settings then offers beside the three. Without that file, or with a damaged one, the
palette is all there is, and a layout that is damaged or does not fit the screen falls back to Column, instead of
stopping the launcher. [docs/THEMING.md](THEMING.md) and [docs/LAYOUTS.md](LAYOUTS.md) have every rule
and field, with examples to copy, and show how to add your own CSS and scripts.

## Map tiles

The map's tiles come from a third file in that folder, `tiles.json`, which names a tile provider you
choose, with your own key if it needs one, or tiles you keep on the unit. Broady ships no tile source
and no key. See [docs/ARCHITECTURE.md](ARCHITECTURE.md#map-tiles) for the file.
