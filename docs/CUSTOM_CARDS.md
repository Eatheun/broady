# Custom cards and scripts

Built-in cards stay native. A custom card is HTML, CSS and JavaScript in one folder, loaded only when a
`layout.json` puts it on Home. This page is the format as it is built; the code that reads it is
`cards/custom/CardFile.java` (the `card.json` reader) and `cards/custom/CardCheck.java` (the first check of the
files), both covered by unit tests.

## Where cards live

```
Android/data/io.github.eatheun.broady/files/
  layout.json            (optional: your own Home layout)
  cards/
    hello/               one folder per card, named by its id
      card.json
      index.html
      style.css
      app.js
```

Put a card there from a USB stick or a computer, then name it in a `layout.json` as `custom:<id>`:

```json
{ "format": 1, "default": [
  { "id": "map", "x": 0, "y": 0, "w": 1280, "h": 720 },
  { "id": "custom:hello", "x": 20, "y": 106, "w": 330, "h": 220 }
] }
```

The folder name must match the `id` in `card.json`. The built-in layout in `res/raw/layout.json` names no custom
card, so a fresh install never loads the web engine.

## card.json

Format 1. Read by a hand-written reader (no library); a file that is damaged is refused whole, and the last
working version stays on the dash.

```json
{
  "format": 1,
  "id": "hello",
  "title": "Hello speed",
  "author": "Broady examples",
  "description": "What the card does, in one line.",
  "entry": "index.html",
  "permissions": ["speed", "theme"],
  "internet": ["example.com", "*.example.org"]
}
```

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | Must be `1`. |
| `id` | yes | Lower-case letters, digits, `-` and `_`, starting with a letter, up to 64 characters. Must match the folder name. |
| `title` | yes | The name shown in the approval prompt. |
| `entry` | no | The file that starts the card, inside the folder. Default `index.html`. A `..` part or a leading `/` is refused. |
| `author`, `description` | no | Free text, shown nowhere on screen yet. |
| `permissions` | no | What the card needs (see below). Default empty. An unknown name, or one listed twice, refuses the file. |
| `internet` | no | Hosts the card may reach over http or https, such as `example.com` or `*.example.org`. No scheme, path or port. Default empty. |

A key the schema does not know is ignored and logged once, so a card written for a newer Broady still loads here.
The reader reports the line a damaged file breaks on, and the dash says which file and line that is.

## Permissions

A card lists what it needs and the user approves it once. The approval is tied to a fingerprint of every file in
the folder, so changing any file asks again. The approval prompt names each permission in plain language:

| Permission | Opens |
|---|---|
| `speed` | Read the speed and its unit. |
| `music` | Read what is playing. |
| `weather` | Read the weather. |
| `navigation` | Read the last turn instruction. |
| `theme` | Read whether the theme is dark, and the accent colour. |
| `open-apps` | Open an installed app by package name. |
| `music-control` | Play, pause, next and previous. |
| `volume` | Read and set the volume, 0 to 1. |
| `brightness` | Read and set the screen brightness, 0 to 1. |
| `system-commands` | Run shell commands. See below. |

`system-commands` is a second approval with its own plain warning, separate from the permission list. Developer
mode skips approvals while editing and turns itself off at restart (Settings, Developer mode). Recovery mode
(three starts within ten minutes, or a long press on the Custom cards row in Settings) turns every custom file
off until it is switched back on.

## The `broady` interface

One object, added to the page as `broady`, one method group per permission. Every method checks its permission
afresh on every call; a denied call returns an error object or `false`, never throws into the page. Getters
return JSON strings; actions return `true` when they ran.

```js
JSON.parse(broady.getSpeed())        // {speed: 42}        (speed)
JSON.parse(broady.getSpeedUnit())    // "kmh" | "mph"      (speed)
JSON.parse(broady.getMusic())        // {playing, title, artist, package, position, duration}  (music)
JSON.parse(broady.getWeather())      // {temperature, code, description, city, day}  (weather)
JSON.parse(broady.getNavigation())   // {active, primary, secondary, footer}  (navigation)
JSON.parse(broady.getTheme())        // {dark, setting, accent}  (theme)
broady.openApp("com.example.maps")   // true / false       (open-apps)
broady.playPause()                   // true / false       (music-control)
broady.next() / broady.prev()        // true / false       (music-control)
JSON.parse(broady.getVolume())       // {volume: 0.5}      (volume)
broady.setVolume(0.5)                // true / false       (volume)
JSON.parse(broady.getBrightness())   // {brightness: 0.8}  (brightness)
broady.setBrightness(0.8)            // true / false       (brightness)
JSON.parse(broady.getCardInfo())     // {id, title}        (no permission)
```

### System commands

```js
var r = JSON.parse(broady.systemCommand("getprop ro.product.model"));
window.broadyResult = function (id, ok, output) { /* the result, when the command finishes */ };
```

The command runs through the unit's own ADB connection, so it works only while USB debugging is on and the unit
has opened ADB to apps (port 5555); otherwise the call is denied with `{"error":"denied","reason":"usb-off"}` and
nothing runs. Leaving USB debugging on also leaves the unit open to anyone on the same network, which Settings
says plainly. Normal cards do not need it. Commands are capped at 256 characters and run on a background thread;
the page is told the result through `broadyResult`.

## Files and hot loading

The entry file may use only local files inside its own folder, plus the hosts listed in `internet`. Saving a
file reloads the card without a restart. Before a new version is shown it is checked: `card.json` must read,
the entry file and every local script and style it references must exist and balance (strings, comments,
brackets and tags). If a check fails, the last working version stays and a message names the file and the line.
This is a balance check, not a parser: it does not catch a script that runs and throws, or one that loops
forever. Those are contained instead: a script error, a page that does not finish loading, or a dead renderer
drops the card and the rest of the dash keeps going, and repeated crashes soon after start switch on recovery
mode.

## The web engine

The engine starts only when a custom card is on screen, and the view is destroyed when the card leaves. The
target is Android 10's WebView, whose version is unknown on the unit, so only APIs present since Android 5 are
used and the version is logged at first creation. Domain storage, the database and universal file access are
off; file access is limited to the card's own folder.

## Examples

`examples/cards/hello` reads the speed and the theme and needs no special permission. `examples/cards/crashy`
asks for a permission it did not list and then throws; `examples/cards/loop` loops forever. Both are test cards:
Broady must stay up with either on Home.
