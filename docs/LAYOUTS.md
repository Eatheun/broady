# Home layouts: the blueprint

A layout is one small JSON file that says where Home's bar is, what is in it, and which cards go where. It fills any
screen, needs no code, and never sets a colour: the look is the [palette or your `theme.css`](THEMING.md). This page is layout format 2, the
blueprint. Format 1, with fixed positions, still works and is [at the end](#format-1-fixed-positions).

## The three that ship

| Layout | File | Bar | Home |
|---|---|---|---|
| Solid | [`res/raw/solid.json`](../res/raw/solid.json) | Across the top, with everything in it | A card in each corner: turn, speed, media and shortcuts. The map has the middle. The default. |
| Dock | [`res/raw/dock.json`](../res/raw/dock.json) | Along the bottom, with four favourite apps, and a minus and a plus for the volume | Drive and media, large, beside the map |
| Column | [`res/raw/column.json`](../res/raw/column.json) | Down the driver's side | Drive and media, and the map as a card beside them. The fallback. |

Pick one on the first-run card, or later in Settings, Layout. Each is offered with a small drawing of it, and only when
it fits the screen. Layouts of [your own](#use-your-own) come after them. The bar is the same on Home, All Apps,
Settings and the arcade.

All three fit 1024x600 units. Solid's cards stand in the same corners on every screen; Dock and Column have a
[variant](#variants) for small ones, and Dock's bar shows three favourite apps there, not four. In Solid and Dock the
player is under 260 units high there, so it leaves out the times and whether it plays. None of the three bars has room for
the arcade's button at 1024x600, so there a tile in All Apps opens the [arcade](ARCADE.md).

## Use your own

1. Write a file, or copy one of the three.
2. Put it in the folder `Android/data/io.github.eatheun.broady/files/layouts/` on the unit, under any name that ends in
   `.json`. Make the folder if it is not there.
3. Open Settings, Layout, and tap it. It comes after the three that ship; with more than fit, swipe the drawings
   sideways.

The folder holds as many layouts as you like, and is read each time the page opens. After a change to the file Home
uses, tap it there again, or restart Broady. If that file is gone or cannot be used, Home uses the built-in fallback,
Column, until it is back or you pick another.

To set up a unit without a tap, put the file in `Android/data/io.github.eatheun.broady/files/layout.json` instead, and
restart Broady. It is used whatever is picked for as long as it is there, and the page shows it alone. Delete it to pick
again.

Look at the log while you work, with `adb logcat -s Broady`. It names the layout Home uses:

```
Home layout Errands, variant 0, at 1280x720 units, from layouts/errands.json
```

or says why it does not:

```
layouts/errands.json is not used at 1024x600 units: it gives turn 236x147, under its 264x100
```

The page leaves out a file that cannot be used on the screen, and the log says why in the same words:

```
layouts/errands.json is not offered: it is not a JSON object
```

The smallest file that loads is a shell and nothing else. This one adds a single card:

```json layout
{
  "format": 2,
  "shell": { "edge": "top", "items": ["home", "apps", "settings", "clock"] },
  "home": [
    { "card": "media", "col": 1, "row": 1, "cols": 6, "rows": 4 }
  ]
}
```

## The rules

1. **A grid that fills the screen.** Outside the shell, the screen is 12 columns by 6 rows, with a 16-unit margin around
   it and 16 units between cells. The cells stretch to fill the screen; text and touch targets keep their size. A unit
   is a pixel on a 1280x720 screen at 160 dpi. No screen counts as less than 1024x600 units, and none as more than
   1600x900 in both directions: a larger one shows everything larger, so 1920x1080 at 160 dpi is 1600x900 units.
2. **One shell, on one edge.** Every layout has it, and it holds at least `home`, `apps` and `settings`, because it is
   the only way between the screens.
3. **A backdrop.** `map` or `plain` under everything, with solid `panels` over parts of the grid if you like.
4. **Cards by grid area.** Each card takes whole cells. No two overlap, none leaves the grid, and Home holds 6 at most.
5. **Cards guard their minimums.** A layout that gives a card less room than it needs is not used on that screen.
6. **Checked on load.** A mistake anywhere in the file, in a variant too, refuses the whole file, and the fallback is
   used. A file must be smaller than 16 KB.
7. **The look comes from the palette and `theme.css` only.** There is no field for a colour, a font or a size.
8. **Small-screen variants.** `variants` replace parts of the layout on narrower screens. The fallback, Column, loads on
   every screen from 1024x600 units up.

## Every field

### The file

| Field | Required | Value |
|---|---|---|
| `format` | yes | `2`. |
| `name` | no | A name for the log, for Settings and for the first-run card. Without one, a layout goes by its file name; a `layout.json` always does. |
| `shell` | yes | The bar: [The shell](#the-shell). |
| `backdrop` | no | `map`, or `plain`, the default: the palette's `ground` colour. |
| `panels` | no | A list of solid areas under the cards: [Panels](#panels). |
| `home` | no | A list of cards, drawn in this order: [Cards](#cards). |
| `variants` | no | A list of changes for narrower screens: [Variants](#variants). |

Any other field, such as `description`, is a note for people and is ignored.

### The shell

| Field | Required | Value |
|---|---|---|
| `edge` | yes | `top`, `bottom` or `start`, the driver's side. The bar is a card 16 units from the edges of the screen. With that gap it takes 96 units of the height at the `top`, 104 at the `bottom`, and 104 of the width at the `start`. |
| `items` | yes | What is in it, in order. The buttons go from the start or the top. The clock, the weather, the levels with the volume's minus and plus, and the status that come after the last button go to the other end. Along the top or bottom, a clock that is the first of those has all the room up to the next one, and with 330 units or more it shows the time and the date in one line; a clock right after a level stands up to 16 units from it. A `volume-down`, a `volume` and a `volume-up` in a row are drawn as one control. |

With `start`, Menu position on the Layout page in Settings puts the shell on the left or the right, and the whole grid is
mirrored with it, so the shell stays beside the same cards.

| Item | Shows | Along `top` or `bottom` | Down `start` |
|---|---|---|---|
| `home` | The way to Home. Required. | 76 | 76 |
| `apps` | The way to All Apps. Required. | 76 | 76 |
| `settings` | The way to Settings. Required. | 76 | 76 |
| `maps` | Opens the map app. | 76 | 76 |
| `music` | Opens the music app. | 76 | 76 |
| `arcade` | The way to the [arcade](ARCADE.md). It is there only while the arcade is switched on in Settings, Advanced, and only where the shell has 76 units left for it, 84 when a level stands right before the clock along the top or bottom, so it never makes a layout unusable. Without it, a tile in All Apps opens the arcade. | 76 | 76 |
| `clock` | The time, and the date along the top or bottom. | 180 | 64 |
| `weather` | The weather now. | 184 | 76 |
| `volume` | The volume. A tap opens its bar. | 76 | 76 |
| `volume-down` | A minus. Each tap moves the volume one step down: about a twentieth of its range, and at least one of the unit's own levels. | 76 | 76 |
| `volume-up` | A plus. Each tap moves it one step up. | 76 | 76 |
| `brightness` | The screen brightness. A tap opens its bar. | 76 | 76 |
| `links` | Whether WiFi and Bluetooth are on. | 76 | 76 |
| `favourites` | The 4 apps of the Shortcuts card, in its order. `favourites:1` to `favourites:6` for another number: the card's apps come first, then those of the other shortcuts. | 76 each | 76 each |

The numbers are the units each item takes. Add 16 at each end: the sum must fit the edge, 1280 along the top of a
1280x720 screen and 600 down the side of a 1024x600 one. The log counts without that gap, so it says 1248 and 568. Leave 8 more along the top or bottom where a level stands right
before the clock, so that "100%" stays 12 units clear of it.

`volume-down` and `volume-up` show no level of their own, so put `volume` between them, as Dock does:
`"volume-down", "volume", "volume-up"`.

### Panels

A panel is a plain area in the palette's `ground` colour, between the backdrop and the cards. It has the fields `col`,
`row`, `cols` and `rows`, as a card has, and reaches 16 units further on each side, so the cards on it sit inside it.

Panels from the top to the foot that leave the `map` backdrop only one part of the screen make that part a card of its own,
with the same gaps and corners as the others, as in Column. Otherwise the map lies under everything, the bar too.

The car on the `map` backdrop is drawn in the middle of the widest part that is free from the top to the foot, or, when
there is none, of the widest one that is free at its height.

### Cards

| Field | Required | Value |
|---|---|---|
| `card` | yes | The card's name, from the table below. |
| `col` | yes | Its first column, 1 to 12, from the start edge. |
| `row` | yes | Its first row, 1 to 6, from the top. |
| `cols` | yes | How many columns it takes. |
| `rows` | yes | How many rows it takes. |

| Card | Shows | Least room, in units | In a larger area |
|---|---|---|---|
| `turn` | The next turn. Under 113 high the instruction is smaller. | 264x100 | Fills it |
| `speed` | The speed and the destination. Under 297 wide a speed of three digits is under 32 units. | 264x140 | Fills it |
| `drive` | Speed, map, next turn and trip in one. Under 219 high the instruction is smaller. | 518x200 | Fills it |
| `media` | What is playing, with its buttons. Under 260 high it leaves out the times and whether it plays. | 320x220 | Fills it |
| `shortcuts` | Four apps of your choice | 264x228 | Fills it |
| `clock` | The time, the date and the weather | 410x280 | Centred |
| `volume` | A volume bar | 340x90 | Centred |
| `brightness` | A brightness bar | 340x90 | Centred |
| `custom:<id>` | [Your own card](CUSTOM_CARDS.md), in `files/cards/<id>/` | None | Fills it |

How much room is an area? One column is (width - 208) / 12 units and one row is (height - 112) / 6, where width and height
are the screen less the shell; add 16 for each gap the card spans. On a 1280x720 screen:

| Shell | 1 column | 3 columns | 4 columns | 6 columns | 1 row | 2 rows | 3 rows |
|---|---|---|---|---|---|---|---|
| `top` | 89 | 300 | 405 | 616 | 85 | 187 | 288 |
| `bottom` | 89 | 300 | 405 | 616 | 84 | 184 | 284 |
| `start` | 81 | 274 | 371 | 564 | 101 | 219 | 336 |

### Variants

| Field | Required | Value |
|---|---|---|
| `maxWidth` | yes | The widest screen, in units, the variant is for. |
| `shell`, `backdrop`, `panels`, `home` | no | Used instead of the layout's own. What is left out stays as it is. |

The first variant whose `maxWidth` is no less than the screen's width is used, so list the narrowest first. The width is
the whole screen's, with the shell.

## Worked examples

### Music first

The player takes more than half of the screen, with no map to draw. `clock` needs 410x280, so it gets 5 columns and 3
rows; `speed` fits 3 columns and 2 rows.

```json layout
{
  "format": 2,
  "name": "Music first",
  "shell": { "edge": "bottom", "items": ["home", "music", "apps", "settings", "favourites:3", "volume", "brightness"] },
  "backdrop": "plain",
  "home": [
    { "card": "media", "col": 1, "row": 1, "cols": 7, "rows": 6 },
    { "card": "clock", "col": 8, "row": 1, "cols": 5, "rows": 3 },
    { "card": "speed", "col": 8, "row": 4, "cols": 3, "rows": 2 }
  ]
}
```

### One layout for two screens

On a 1280x720 screen, 4 columns give `media` 371 units. On a 1024x600 one they give it 285, less than its 320, so there a
variant gives both cards 5 columns, which is 361.

```json layout
{
  "format": 2,
  "name": "Errands",
  "shell": { "edge": "start", "items": ["home", "maps", "music", "apps", "settings", "clock", "volume"] },
  "backdrop": "map",
  "home": [
    { "card": "media", "col": 1, "row": 1, "cols": 4, "rows": 3 },
    { "card": "shortcuts", "col": 1, "row": 4, "cols": 4, "rows": 3 }
  ],
  "variants": [
    {
      "maxWidth": 1199,
      "home": [
        { "card": "media", "col": 1, "row": 1, "cols": 5, "rows": 3 },
        { "card": "shortcuts", "col": 1, "row": 4, "cols": 5, "rows": 3 }
      ]
    }
  ]
}
```

### A layout with a custom card

The clock card from [THEMING.md](THEMING.md#your-own-css-and-scripts), with real CSS and a script of its own, above the
player. With Advanced off in Settings its place is empty. With it on, a note there says that the card is not allowed yet,
and a tap on the note asks; the card shows once you allow it.

```json layout
{
  "format": 2,
  "name": "Big clock",
  "shell": { "edge": "top", "items": ["home", "maps", "apps", "settings", "weather", "volume"] },
  "backdrop": "map",
  "panels": [{ "col": 1, "row": 1, "cols": 4, "rows": 6 }],
  "home": [
    { "card": "custom:clock", "col": 1, "row": 1, "cols": 4, "rows": 3 },
    { "card": "media", "col": 1, "row": 4, "cols": 4, "rows": 3 }
  ]
}
```

## When a file is refused

The log gives the reason after `it`:

| Reason | What to do |
|---|---|
| `is missing` | The picked file is gone or cannot be read, or recovery mode is on. |
| `is not a JSON object` | Look for a missing or extra comma, quote or bracket. JSON has no comments. Brackets more than 32 deep are refused too. |
| `has no format this app knows` | Set `"format": 2`. |
| `is 16 KB or more` | Shorten it. |
| `has no shell`, `has no apps in its shell` | Add the shell, or the required item. |
| `names an unknown card`, `edge`, `shell item` or `backdrop` | Check the name against the tables above. |
| `is damaged at media cols` | That field is missing, or is not a whole number of 1 to 12. |
| `puts media outside the grid` | `col` + `cols` - 1 is at most 12, and `row` + `rows` - 1 at most 6. |
| `has media and clock overlapping` | Move one of them. |
| `has 7 cards on Home, 6 at most` | Take one out. |
| `gives drive 488x224, under its 518x200` | Give it more cells, or add a variant for this width. |
| `needs 1300 units for its shell items, more than 1248` | Take an item out of the shell. |

After three crashes within ten minutes, recovery mode leaves every file of yours unread until you turn on
Custom cards in Settings, Advanced; the log says that too.

## Add a layout to Broady

A layout for your own unit goes in [the folder](#use-your-own). One that should ship for everyone is a pull request, and
still needs no drawing code:

1. Add the file to `res/raw/`, with a `name`. A `description` needs a line of its own, with another field after it:
   `build.sh` leaves that line out of the APK.
2. Add it to `CURATED` and `CURATED_RAW` in `ui/Look.java`, which is the list the picker offers. The first is the default.
   The picker shows three on the first-run card, and is swiped sideways for more.
3. Add it to the sizes `BlueprintTest` checks, and to the curated layouts in `ci/screenshots/layouts.sh`, so every pull request
   has pictures of it by day and by night, and to the `nav_shot` lines in `ci/screenshots/full.sh`, for one with a turn and
   music on. Add its name to `offers_all` in `ci/screenshots.sh` too, which checks that it is
   offered at 1024x600, and to the first-run picks in `ci/screenshots/device.sh`, which check that a tap puts it on Home.
4. Run `./test.sh`. The budgets in `ci/perf-budgets` hold for every layout.

## Format 1: fixed positions

Files from before the blueprint still work. A format 1 layout places cards by position on a 1280x720 stage that is scaled
to fit the screen, under a shell across the top, which takes 96 units of its height:

```json layout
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

`default` is the list of cards, in design units, the first furthest back. The names are those of format 2, and `map` is a
card too. `screens` may be left out; each entry gives a `width` and a `height`, in pixels of the area Broady is drawn in,
and its own `cards`, and the first whose size matches is used instead of `default`. An unknown name, a missing number,
a `w` or `h` of zero or less, or a card that is not wholly on the stage or is there twice refuses the file. The log then
says, for example, `puts media outside the 1280x720 stage` or `has media twice`. A card smaller than its least room does
not refuse the file; `turn`, `speed` and `drive` are then drawn at that room and cut. For a new layout, use format 2.
