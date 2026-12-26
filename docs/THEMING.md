# Theming Broady

The look of Broady is one small file, `theme.css`: every colour by day and by night, the corners, the fonts and
one spacing. No colour is written in the code. The dialogs and the short messages are the exception for now: they are
made of new parts with colours of their own, by day, by night and in high contrast, which `theme.css` does not change yet.
Where things go is the other file, the layout, in
[LAYOUTS.md](LAYOUTS.md). For real CSS and scripts, see [Your own CSS and scripts](#your-own-css-and-scripts).

## Change the look

1. Copy [`res/raw/theme.css`](../res/raw/theme.css) to `Android/data/io.github.eatheun.broady/files/theme.css` on the
   unit, from a USB stick, a computer or a file manager.
2. Change values in it.
3. Restart Broady, or switch the theme in Settings. The file is read when Broady starts and each time day turns to
   night or back.

If nothing changes, the file was not read. The log says so: `adb logcat -s Broady` shows
`theme.css was not read; the built-in look is used instead`. To go back, delete the file.

## How the file is read

It looks like CSS, but it is not CSS: there are no selectors, no units and no `var()`. It is blocks of
`name: value;`, with `/* comments */` anywhere between them.

| Block | Holds |
|---|---|
| `both` | Corners, spacing and fonts, which go only here, and any colour that is the same by day and by night. |
| `day` | The colours of the day look. |
| `night` | The colours of the night look. |
| `day-contrast` | The colours that change while High contrast is on by day. |
| `night-contrast` | The same by night. |

- **The file** is at most 256 KB.
- **Colours** are `#RGB`, `#RRGGBB` or `#RRGGBBAA`, where `AA` is the opacity, from `00` to `FF`.
- **Corners and spacing** are plain numbers in units. A unit is a pixel on a 1280x720 screen at 160 dpi.
- **Fonts** are the name of a font family the unit has, such as `sans-serif`, `sans-serif-condensed` or `serif`.
- **Later rules win.** A block may appear more than once, so you can leave the copy as it is and add your changes at the end.
- **All or nothing.** A name Broady does not know, a value that does not read, a corner or font outside `both`, or a
  missing rule, and the whole file is left unread. The rules marked *may be left out* came later, so an older file
  without them still reads and takes the built-in value; the same goes for anything in the two contrast blocks. The
  exception is `on-accent` outside the contrast blocks: beside a `fill-top` or `fill-bottom` of your own it is white, as
  it was before the rule came. A number out of [its range](#corners-spacing-and-fonts) does not stop the file either.

## Every rule

The values are the built-in look. A surface has a top and a bottom colour. Give both the same and it is flat, which
is also the cheapest to draw; make them differ and it is a gradient.

### Text

| Rule | Day | Night | Colours |
|---|---|---|---|
| `text` | `#14161A` | `#F2F3F6` | Titles, values and icons that matter now: the speed, the time, the turn, the player buttons. |
| `text-2` | `#4A5160` | `#B5BAC5` | Second lines and quiet icons: the artist, the date, the shell's icons, the weather icon. |
| `text-3` | `#5F6673` | `#9197A3` | The faintest text and icons: the version in Settings, hints, a track without a cover. By night, and in high contrast, also the bar and the cards in the layout previews. |

### Accent

| Rule | Day | Night | Colours |
|---|---|---|---|
| `accent` | `#1A6DEB` | `#7C82FF` | The accent where it is a line, a dot or an icon: the speed ring, the turn icon, the progress line, the level bars and their knobs, the halo around the car. |
| `accent-light` | `#1A6DEB` | `#7C82FF` | The start of a volume or brightness bar's fill, which runs to `accent`. The same as `accent` is flat. |
| `fill-top` | `#1A6DEB` | `#7C82FF` | The top of the accent where it is a fill: the active button or tab, Done. |
| `fill-bottom` | `#1A6DEB` | `#7C82FF` | The bottom of that fill, and the dot at the car's position. |
| `on-accent` | `#FFFFFF` | `#0D0F13` | Text and icons on that fill, and the ring and the arrow of the car's dot. *May be left out*, and is then white on a fill of your own in `both`, `day` or `night`. |

### Lines and effects

| Rule | Day | Night | Colours |
|---|---|---|---|
| `track` | `#CDD2DA` | `#3A404C` | The empty part of a ring, a bar or a progress line. |
| `off` | `#838996` | `#626977` | Something switched off: the WiFi and Bluetooth icons, the page dots. |
| `line` | `#E1E4E9` | `#2A2F38` | Thin lines between things inside a card. |
| `stroke` | `#D3D6DB` | `#2A2F38` | The thin edge around every surface, and the shell's edge line. |
| `ripple` | `#14161A26` | `#F2F3F633` | The press effect. Keep it translucent: it is drawn over what is pressed. |

### Surfaces

| Rule | Day | Night | Colours |
|---|---|---|---|
| `card-top` | `#FFFFFF` | `#171A20` | Cards: media, drive, shortcuts, clock, the rows of Settings. Top of the card. |
| `card-bottom` | `#FFFFFF` | `#171A20` | The same, bottom. |
| `inner-top` | `#F1F3F6` | `#20242C` | A panel inside a card: the well of the speed ring, a row of the first-run card. Top. |
| `inner-bottom` | `#F1F3F6` | `#20242C` | The same, bottom. |
| `field-top` | `#E8EBF0` | `#262B34` | Fields and quiet buttons: search, the tab bar, a choice that is not picked. Top. |
| `field-bottom` | `#E8EBF0` | `#262B34` | The same, bottom. |
| `over-top` | `#FFFFFF` | `#171A20` | Boxes that lie on the map: the turn card, the speed card, the drive card's turn and trip boxes. Top. |
| `over-bottom` | `#FFFFFF` | `#171A20` | The same, bottom, and the plate behind the map's credit line. |
| `button-top` | `#E4EEFD` | `#262A45` | The round play button. Top. Its icon is drawn in `text`. |
| `button-bottom` | `#E4EEFD` | `#262A45` | The same, bottom. |
| `side-top` | `#FFFFFF` | `#171A20` | The shell, which is one flat colour. |
| `side-bottom` | `#FFFFFF` | `#171A20` | Read but not used: the shell is `side-top` alone. |
| `select-top` | `#E4EEFD` | `#262A45` | The mark behind the current screen's icon in the shell. Top. |
| `select-bottom` | `#E4EEFD` | `#262A45` | The same, bottom. |
| `select-fg` | `#1A6DEB` | `#A5A9FF` | That icon, and the line in the arcade's list that says a game can be carried on. |
| `chip` | `#E8EBF0` | `#262B34` | The shortcut cells while they are edited, an empty shortcut, the plate of a track without a cover. |

### Backgrounds and the map

| Rule | Day | Night | Colours |
|---|---|---|---|
| `window` | `#EEF0F3` | `#0D0F13` | Behind everything: All Apps, Settings, a `plain` backdrop, a layout's `panels`, the system navigation bar. |
| `map` | `#E6E8EB` | `#14161B` | The map with no tiles, and what the light parts of tiles are drawn in. *May be left out.* |
| `map-ink` | `#4A5160D9` | `#B5BAC5E6` | What the dark parts of tiles are drawn in. Its alpha is how much of the tiles' own colour goes: `FF` leaves only these two colours, `00` leaves the tiles as they are. *May be left out.* |

### The arcade

What the games of the [arcade](ARCADE.md) draw their pieces in, on a card. All five may be left out. Keep them apart in
brightness, not only in hue: Liquid Tubes tells its liquids apart by colour alone.

| Rule | Day | Night | Colours |
|---|---|---|---|
| `piece-1` | `#1A5FD6` | `#4A8BFF` | The circle in Gem Swap, a row of bricks, a liquid. |
| `piece-2` | `#A81C2A` | `#EE5A5A` | The square, a row of bricks, a liquid. |
| `piece-3` | `#2FA373` | `#7FE8B0` | The triangle, a row of bricks, a liquid. |
| `piece-4` | `#D97B00` | `#F0B030` | The diamond, a row of bricks, a liquid. |
| `piece-5` | `#A06CF5` | `#D3A6FF` | The hexagon, and a row of bricks. |

### Corners, spacing and fonts

These go in `both`, and none may be left out. A number out of its range is not used: the built-in value takes its place,
the rest of the file still counts, and the log names it.

| Rule | Range |
|---|---|
| `corner-card`, `corner-inner` | 0 to 360, or -1 for a circle; more than 360 counts as 360 |
| `content-edge` | 0 to 160: further in, the rows of Settings have no room for their titles |
| `sidebar-width` | Any |

| Rule | Value | Sets |
|---|---|---|
| `corner-card` | `26` | The corner radius of a card. |
| `corner-inner` | `20` | The corner radius of a panel inside a card. |
| `sidebar-width` | `108` | Nothing any more: the old menu bar's width, still read so that older files load. |
| `content-edge` | `0` | Where All Apps and Settings start beside a shell on the start edge. They never start before Home's cards do, so `0` lines them up with those. |
| `font-regular` | `sans-serif` | Second lines and descriptions. |
| `font-medium` | `sans-serif-medium` | Labels, buttons and most values. |
| `font-bold` | `sans-serif` | Titles and large numbers, drawn in bold. |

Text sizes and touch targets are not in the theme: text stays at 24 units or more and targets at 76 or more in every
look. Settings has a larger text size.

## High contrast

High contrast in Settings puts these on top of the day or the night colours, whatever your theme sets: the texts and
every surface under them, so they can be read over any theme. To change them, set them in your own `day-contrast` and
`night-contrast` blocks, which may hold any colour rule. Set a text and the surface under it together.

| Rule | `day-contrast` | `night-contrast` |
|---|---|---|
| `text` | `#000000` | `#FFFFFF` |
| `text-2` | `#22262E` | `#E6E8EE` |
| `text-3` | `#3D4350` | `#C9CDD6` |
| `accent` | `#0A3480` | `#C3C6FF` |
| `accent-light` | `#0A3480` | `#C3C6FF` |
| `fill-top` | `#0B4FC0` | `#C3C6FF` |
| `fill-bottom` | `#0B4FC0` | `#C3C6FF` |
| `on-accent` | `#FFFFFF` | `#000000` |
| `track` | `#8F96A3` | `#6B7280` |
| `off` | `#7A8190` | `#8C929E` |
| `stroke` | `#4A5160` | `#A3A9B5` |
| `card-top` | `#FFFFFF` | `#0D0F13` |
| `card-bottom` | `#FFFFFF` | `#0D0F13` |
| `inner-top` | `#F1F3F6` | `#20242C` |
| `inner-bottom` | `#F1F3F6` | `#20242C` |
| `field-top` | `#E8EBF0` | `#262B34` |
| `field-bottom` | `#E8EBF0` | `#262B34` |
| `over-top` | `#FFFFFF` | `#171A20` |
| `over-bottom` | `#FFFFFF` | `#171A20` |
| `button-top` | `#E4EEFD` | `#262A45` |
| `button-bottom` | `#E4EEFD` | `#262A45` |
| `side-top` | `#FFFFFF` | `#171A20` |
| `side-bottom` | `#FFFFFF` | `#171A20` |
| `select-top` | `#E4EEFD` | `#262A45` |
| `select-bottom` | `#E4EEFD` | `#262A45` |
| `select-fg` | `#0A3480` | `#E4E6FF` |
| `chip` | `#E8EBF0` | `#262B34` |
| `window` | `#FFFFFF` | `#000000` |

## Worked examples

Each of these goes at the end of a copy of `theme.css`. Later rules win, so nothing above has to change.

**A green accent.** The accent is used as a line, as a fill and as the mark in the shell, so change them together, and
check that what is written on the fill can still be read:

```css theme
day {
  accent: #1E7D4F; accent-light: #1E7D4F;
  fill-top: #1E7D4F; fill-bottom: #1E7D4F; on-accent: #FFFFFF;
  select-top: #DFF2E8; select-bottom: #DFF2E8; select-fg: #1E7D4F;
  button-top: #DFF2E8; button-bottom: #DFF2E8;
}
night {
  accent: #5FD39A; accent-light: #5FD39A;
  fill-top: #5FD39A; fill-bottom: #5FD39A; on-accent: #0D0F13;
  select-top: #1C3A2B; select-bottom: #1C3A2B; select-fg: #8BE3B7;
  button-top: #1C3A2B; button-bottom: #1C3A2B;
}
```

**A black night** for an OLED screen or a dark road, with the cards told apart by their edge alone:

```css theme
night {
  window: #000000; map: #000000;
  card-top: #000000; card-bottom: #000000;
  over-top: #000000; over-bottom: #000000;
  side-top: #000000; stroke: #3A404C;
}
```

**Square corners and a narrow font:**

```css theme
both {
  corner-card: 6; corner-inner: 4;
  font-regular: sans-serif-condensed;
  font-medium: sans-serif-condensed-medium;
  font-bold: sans-serif-condensed;
}
```

A few things to keep in mind:

- Aim for a contrast of 4.5 to 1 between `text`, `text-2`, `text-3` and the surfaces under them, and look at the night
  colours in the dark, not on a desk.
- Opaque colours cost nothing extra. A translucent card makes the unit draw the map under it as well.
- Icons have no colour of their own. Most are line icons and a few are filled, all drawn in the colour of the text they
  go with.
- The icons of other apps, album covers and the turn arrow a map app sends are theirs; the turn arrow is tinted with
  `accent`, unless it is a full picture, such as an arrow on a solid background, which keeps its own colours.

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
