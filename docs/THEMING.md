# Theming Broady

Broady comes with seven palettes: Stone, Clay, Honey, Fern, Lake, Dusk and Wattle. Pick one in Settings, under Colours.
Each is there by day, by night and in high contrast, and colours all of the app. For colours, fonts or a spacing of your
own there is one small file, `theme.css`. What it sets goes over the palette, whichever is picked, and wins.

Where things go is the other file, the layout, in [LAYOUTS.md](LAYOUTS.md). For real CSS and scripts, see
[Your own CSS and scripts](#your-own-css-and-scripts).

## Change the look

1. Make a text file `theme.css` with what you want to change, such as one of the [examples](#worked-examples).
2. Put it in `Android/data/io.github.eatheun.broady/files/theme.css` on the unit, from a USB stick, a computer or a file
   manager.
3. Restart Broady, or switch the theme in Settings. The file is read when Broady starts and each time day turns to
   night or back.

What the file does not set stays as the palette has it, so with a file that sets a few colours the other ones still
change with the palette. The samples on the page Colours show what you would get, your file included.

If nothing changes, the file was not read. The log says so: `adb logcat -s Broady` shows
`theme.css was not read; the built-in look is used instead`. To go back, delete the file.

## How the file is read

It looks like CSS, but it is not CSS: there are no selectors, no units and no `var()`. It is blocks of
`name: value;`, with `/* comments */` anywhere between them.

| Block | Holds |
|---|---|
| `both` | The fonts and the spacing, which go only here, and any colour that is the same by day and by night. |
| `day` | The colours of the day look. |
| `night` | The colours of the night look. |
| `day-contrast` | The colours that change while High contrast is on by day. |
| `night-contrast` | The same by night. |

- **The file** is at most 256 KB.
- **Colours** are `#RGB`, `#RRGGBB` or `#RRGGBBAA`, where `AA` is the opacity, from `00` to `FF`.
- **Spacing** is a plain number in units. A unit is a pixel on a 1280x720 screen at 160 dpi.
- **Fonts** are the name of a font family the unit has, such as `sans-serif`, `sans-serif-condensed` or `serif`.
- **Later rules win.** A block may appear more than once.
- **All or nothing.** A name Broady does not know, a value that does not read, or a font or a spacing outside `both`, and
  the whole file is left unread.

## Every colour

The values are those of Stone, the palette Broady starts with. All of them are in
[`res/raw/palettes.css`](../res/raw/palettes.css), which your file can copy from. What has a top and a foot is drawn from
one to the other; give both the same colour and it is flat.

### Surfaces

| Name | Day | Night | Colours |
|---|---|---|---|
| `ground` | `#E5E2DE` | `#11100D` | The screen behind everything: All Apps, Settings, a `plain` backdrop, a layout's `panels`, the system navigation bar. |
| `card` | `#FAF9F7` | `#2F2D2A` | Cards, the shell, the rows of Settings, a dialog, and boxes that lie on the map. Their top. |
| `card-2` | `#F5F3F1` | `#282724` | The foot of the same. |
| `raised` | `#FFFEFE` | `#4C4A46` | A button in a dialog, an empty shortcut, and the disc under the speed. Their top. |
| `raised-2` | `#EFEDEA` | `#3E3B38` | The foot of the same. |
| `press` | `#E2DFDB` | `#22201D` | Anything in a dialog, on a tile, in the bar or on a card of Home while it is pressed. |
| `well` | `#DEDBD6` | `#161512` | A groove: a slider, a search field, the part of a ring or a progress line that is not filled. Its top. |
| `well-2` | `#E6E3DF` | `#1C1A18` | The foot of the same; and what lies on a card and does not stand out: a choice that is not picked, the place of a missing cover. |
| `soft` | `#DFDCD7` | `#43413C` | The mark behind the chosen one of several: the current screen in the shell, the tile of the palette in use. |
| `shadow` | `#3F3320` | `#000000` | Every shadow, and the dimming behind a dialog by day. How strong they are does not change. A day with an `ink` and a `ground` of your own and no `shadow` gets the darker of the two. |

### Text and accent

| Name | Day | Night | Colours |
|---|---|---|---|
| `ink` | `#252017` | `#F2F0EC` | Text, the icons that matter now, and by night the ring round the car's dot. |
| `ink-2` | `#5A5346` | `#C4BEB5` | Quiet text and icons: the artist, the date, a hint, a choice that is not picked. |
| `off` | `#918B81` | `#8E887F` | Something switched off or not available: the WiFi and Bluetooth icons, the page dots. |
| `accent` | `#413C36` | `#E2DED5` | The accent where it is a line, a dot or an icon: the speed ring, the progress line, the current screen's icon. |
| `accent-1` | `#4B4540` | `#EDE9E1` | The accent where it is a fill: the active button or tab, Done, play, the plate of the turn arrow. Its top. |
| `accent-2` | `#36312B` | `#D1CDC5` | The foot of the same. |
| `on-accent` | `#FEFDFC` | `#1A150B` | Text and icons on that fill, the arrow in the car's dot, and by day the ring round it. |

A day or a night with an `accent-1` or `accent-2` of your own and no `on-accent` gets the palette's near white one of the
day.

### The map

| Name | Day | Night | Colours |
|---|---|---|---|
| `map` | `#E3DFD9` | `#0D0B08` | The map with no tiles, and what the light parts of tiles are drawn in. |
| `map-ink` | `#473B29E6` | `#C6BCADFC` | What the dark parts of tiles are drawn in. Its alpha is how much of the tiles' own colour goes: `FF` leaves only these two colours, `00` leaves the tiles as they are. |

### The arcade

What the games of the [arcade](ARCADE.md) draw their pieces in, on a card. They are the same in every palette. Keep them
apart in brightness, not only in hue: Liquid Tubes tells its liquids apart by colour alone.

| Name | Day | Night | Colours |
|---|---|---|---|
| `piece-1` | `#1A5FD6` | `#4A8BFF` | The circle in Gem Swap, a row of bricks, a liquid. |
| `piece-2` | `#A81C2A` | `#EE5A5A` | The square, a row of bricks, a liquid. |
| `piece-3` | `#2D9C6E` | `#7FE8B0` | The triangle, a row of bricks, a liquid. |
| `piece-4` | `#CE7500` | `#F0B030` | The diamond, a row of bricks, a liquid. |
| `piece-5` | `#A06CF5` | `#D3A6FF` | The hexagon, and a row of bricks. |

## Fonts and spacing

These go in `both`.

| Name | Value | Sets |
|---|---|---|
| `font-regular` | `sans-serif` | Second lines and descriptions. |
| `font-medium` | `sans-serif-medium` | Labels, buttons and most values. |
| `font-bold` | `sans-serif` | Titles and large numbers, drawn in bold. |
| `content-edge` | `0` | Where All Apps and Settings start beside a shell on the start edge, from 0 to 160. They never start before Home's cards do, so `0` lines them up with those. |

A `content-edge` out of that range is not used; the rest of the file still counts, and the log says so. Dialogs and
messages use `font-regular` and `font-medium` too.

Text sizes, corners and touch targets are not in the theme: text stays at 24 units or more and targets at 76 or more in
every look. Settings has a larger text size.

## High contrast

High contrast in Settings puts colours of its own on top of the day or the night ones, whatever your theme sets: every
text and every surface under it, so they can be read over any theme. It also draws a line around every part, in `line`. To
change them, set them in your own `day-contrast` and `night-contrast` blocks, which may hold any colour. Set a text and
the surface under it together. These are the ones of Stone:

| Name | `day-contrast` | `night-contrast` |
|---|---|---|
| `ground` | `#FFFFFF` | `#000000` |
| `card` | `#FFFFFF` | `#000000` |
| `card-2` | `#FFFFFF` | `#000000` |
| `raised` | `#FFFFFF` | `#000000` |
| `raised-2` | `#FFFFFF` | `#000000` |
| `press` | `#E0DEDA` | `#373533` |
| `well` | `#F0EEEC` | `#1C1A18` |
| `well-2` | `#F0EEEC` | `#1C1A18` |
| `ink` | `#000000` | `#FFFFFF` |
| `ink-2` | `#2A2620` | `#E0DEDA` |
| `off` | `#67635C` | `#9C9890` |
| `accent` | `#413C36` | `#E2DED5` |
| `accent-1` | `#413C36` | `#E2DED5` |
| `accent-2` | `#413C36` | `#E2DED5` |
| `on-accent` | `#FFFFFF` | `#000000` |
| `soft` | `#EAE3DC` | `#38352E` |
| `line` | `#000000` | `#FFFFFF` |

## A file from before the palettes

Up to version 0.3.0 `theme.css` had names of its own, and a file had to set all of them. Such a file still works and still
wins over the palette, and now it colours the dialogs and the messages too. Each of its colours is read as the one that
has its job now:

| Before | Now |
|---|---|
| `text` | `ink` |
| `text-2` | `ink-2` |
| `fill-top` | `accent-1` |
| `fill-bottom` | `accent-2` |
| `stroke` | `line` |
| `card-top` | `card` |
| `card-bottom` | `card-2` |
| `inner-top` | `well` |
| `inner-bottom` | `well-2` |
| `field-top` | `raised` |
| `field-bottom` | `raised-2` |
| `chip` | `press` |
| `button-top` | `soft` |
| `window` | `ground` |

`accent`, `on-accent`, `off`, `map`, `map-ink` and the pieces kept their names. `line` was a thin line inside a card, and is
now the line around every part in high contrast.

These have no place any more. They do not stop the file, they change nothing, and the log names the ones it found:

| Gone | Instead |
|---|---|
| `text-3` | Faint text is `ink-2` |
| `accent-light` | A slider is filled in `accent` alone |
| `track` | What is not filled is `well` |
| `ripple` | The press effect is made from `ink` |
| `over-top`, `over-bottom` | Boxes on the map are `card` and `card-2` |
| `button-bottom` | The play button is `accent-1` to `accent-2` |
| `side-top`, `side-bottom` | The shell is `card` |
| `select-top`, `select-bottom`, `select-fg` | The mark in the shell is `soft`, its icon `accent` |
| `corner-card`, `corner-inner` | Every part has the corners that go with it |
| `sidebar-width` | The shell has the width its layout gives it |

## Worked examples

Each of these is a whole file, or goes at the end of the one you have.

**A green accent.** The accent is used as a line, as a fill and as the mark behind what is chosen, so change them together,
and check that what is written on the fill can still be read:

```css theme
day {
  accent: #1E7D4F; accent-1: #1E7D4F; accent-2: #1E7D4F; on-accent: #FFFFFF;
  soft: #DFF2E8;
}
night {
  accent: #5FD39A; accent-1: #5FD39A; accent-2: #5FD39A; on-accent: #0D0F13;
  soft: #1C3A2B;
}
```

**A black night** for an OLED screen or a dark road:

```css theme
night {
  ground: #000000; map: #000000;
  card: #0C0C0C; card-2: #000000;
}
```

**A narrow font:**

```css theme
both {
  font-regular: sans-serif-condensed;
  font-medium: sans-serif-condensed-medium;
  font-bold: sans-serif-condensed;
}
```

A few things to keep in mind:

- Aim for a contrast of 4.5 to 1 between `ink`, `ink-2` and the surfaces under them, and look at the night colours in the
  dark, not on a desk.
- Opaque colours cost nothing extra. A translucent card makes the unit draw the map under it as well.
- Icons have no colour of their own. Most are line icons and a few are filled, all drawn in the colour of the text they
  go with.
- The icons of other apps, album covers and the turn arrow a map app sends are theirs. The turn arrow is tinted,
  with `on-accent` on its plate on Home and with `accent` in the arcade, unless it is a full picture, such as an arrow on a
  solid background, which keeps its own colours.

## Your own CSS and scripts

Android's own views cannot read CSS, so `theme.css` is as far as the native screens go. A **custom card** is a real web
page on Home: its own HTML, CSS and JavaScript, in one folder, placed by your layout like any other card. This one is a
clock in the theme's accent; it is in [`examples/cards/clock`](../examples/cards/clock).

`files/cards/clock/card.json` names the card and what it may read:

```json
{
  "format": 1,
  "id": "clock",
  "title": "Big clock",
  "permissions": ["theme"]
}
```

`files/cards/clock/index.html`:

```html
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<link rel="stylesheet" href="style.css">
</head>
<body>
<div id="time"></div>
<script src="app.js"></script>
</body>
</html>
```

`files/cards/clock/style.css`, which is real CSS:

```css
html, body {
  margin: 0;
  height: 100%;
}
body {
  display: flex;
  align-items: center;
  justify-content: center;
  background: #ffffff;
  font-family: sans-serif;
}
body.night {
  background: #171a20;
}
#time {
  font-size: 72px;
  font-weight: bold;
  text-align: center;
  color: var(--accent);
}
```

`files/cards/clock/app.js`, which asks Broady for the theme:

```js
// The time, in the accent of Broady's theme. The page changes only when the minute does.
var shown = "";

function refresh() {
  var time = new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
  if (time === shown) return;
  shown = time;
  document.getElementById("time").textContent = time;
}

var theme = JSON.parse(broady.getTheme());
if (!theme.error) {
  document.body.className = theme.dark ? "night" : "";
  document.body.style.setProperty("--accent", theme.accent);
}
refresh();
setInterval(refresh, 1000);
```

Then:

1. Put the folder in `Android/data/io.github.eatheun.broady/files/cards/clock/`.
2. Give the card a place in a layout of your own: `{ "card": "custom:clock", "col": 1, "row": 1, "cols": 4, "rows": 3 }`.
   [LAYOUTS.md](LAYOUTS.md#a-layout-with-a-custom-card) has the whole file.
3. Switch on Advanced in Settings. It is off by default, and no custom card loads without it.
4. Go to Home, tap the card's note and allow it. A change to any of its files needs that again; Developer mode, under Advanced, skips that
   until the next restart.

From here on, saving a file reloads the card. A page runs in the unit's web engine, which starts only while a custom
card is on screen and is by far the heaviest thing on Home, so use one where the native cards do not do, and change the
page only when what it shows changes. `broady.getTheme()` gives `dark`, `setting` and `accent`; the speed, the music, the
weather, the navigation and the controls have methods of their own. [CUSTOM_CARDS.md](CUSTOM_CARDS.md) has them all,
with what a card may reach and what happens when one breaks.
