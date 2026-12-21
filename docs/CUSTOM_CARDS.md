# Custom cards and scripts

Built-in cards stay native. A custom card is HTML, CSS and JavaScript in one folder, loaded only when a
`layout.json` puts it on Home. This page is the format as it is built; the code that reads it is
`cards/custom/CardFile.java` (the `card.json` reader), `cards/custom/CardCheck.java` (the first check of the
files), `cards/custom/CardStore.java` (the checked snapshot a card is served from) and
`cards/custom/CardRequests.java` (what a card's page may reach), all covered by unit tests.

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

The folder name must match the `id` in `card.json`; a `card.json` whose `id` is another name is refused, and the
dash names its line. A card may keep files in subfolders. The built-in layout in `res/raw/layout.json` names no custom
card, so a fresh install never loads the web engine.

## card.json

Format 1. Read by a hand-written reader (no library); a file that is damaged is refused whole, and the last
working version stays on the dash.

```json
{
  "format": 1,
  "id": "hello",
  "title": "Hello speed",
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
| `entry` | no | The file that starts the card, inside the folder or a subfolder, such as `pages/main.html`. Default `index.html`. A `..` part or a leading `/` is refused. |
| `permissions` | no | What the card needs (see below). Default empty. An unknown name, or one listed twice, refuses the file. |
| `internet` | no | Hosts the card may reach over https (and wss), such as `example.com` or `*.example.org`, which is every site under example.org but not example.org itself. No scheme, path or port. Default empty. |

A key the schema does not know is ignored and logged once, so a card written for a newer Broady still loads here.
The reader reports the line a damaged file breaks on, and the dash says which file and line that is.

## Permissions

A card lists what it needs and the user approves it once. The approval is tied to a fingerprint of every file in
the folder and its subfolders, so a new version of any file asks again. The approval prompt names each permission
in plain language:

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

`system-commands` is a second approval with its own plain warning, separate from the permission list. "Not now"
on that warning approves the card without system commands: its other permissions work, and every system command
is denied. Developer mode skips approvals while editing and turns itself off at restart (Settings, Developer
mode). Recovery mode (three starts within ten minutes, or a long press on the Custom cards row in Settings) turns
every custom file off - custom cards, and the user's own `theme.css` and `layout.json`, so the built-in look is
used - until it is switched back on.

## The `broady` interface

One object, added to the page as `broady`, one method group per permission. Every method checks its permission
afresh on every call; a denied call returns an error object or `false`, never throws into the page. Getters
return JSON strings; actions are run on the app's main thread and return `true` when they were allowed and
queued. The speed is in the unit `getSpeedUnit` reports.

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

Saving a file reloads the card without a restart; files in subfolders are watched too. Before a new version is
shown it is copied into Broady's private storage and the copy is checked: `card.json` must read and carry the
folder's id, and the entry file and every local script and style it references (relative to the entry file)
must exist and balance (strings, regular expressions, comments, brackets and tags; end tags HTML lets a page
leave out, such as `</li>` or `</p>`, may be left out). A copy that passes becomes the card's snapshot, and the
card is served from that snapshot, never from the folder you edit. If a check fails, the copy is thrown away:
the last working snapshot stays, with its own approval, and a message names the file and the line. The snapshot
is on disk, so it is still there after a restart and costs no memory.

This is a balance check, not a parser: it does not catch a script that runs and throws, or one that loops
forever. Those are contained instead: repeated script errors, a page that does not finish loading, or a dead
renderer drop the card and the rest of the dash keeps going, and repeated crashes soon after start switch on
recovery mode.

## What a card can reach

The page is served from `https://card.broady.invalid/`, a name that never resolves, and Broady answers every
request it makes: the card's own files come from its snapshot, a site listed in `internet` is reached over
https, and anything else is refused. The page never navigates away from its own files, so no other page gets
the `broady` object. Every file is served with a Content-Security-Policy that holds WebSockets (wss), frames and
forms to the same rules: only the card's own content may be framed, because every frame would get `broady` too.
Plain http is not reached at all.

## The web engine

The engine starts only when a custom card is on screen, and the view is destroyed when the card leaves. The
unit's WebView version is unknown, so only APIs present on Android 7, the oldest Android Broady runs on, are
called unguarded, and the version is logged at first creation. DOM storage, the database, and file and content
access are off.

## Examples

`examples/cards/hello` reads the speed and the theme and needs no special permission. `examples/cards/crashy`
asks for a permission it did not list and then throws; it stays on Home, because one error does not drop a
card. `examples/cards/loop` loops forever, so the load watchdog drops it. Both are test cards: Broady must stay
up with either on Home.
