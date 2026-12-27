# Custom cards and scripts

Built-in cards stay native. A custom card is HTML, CSS and JavaScript in one folder, loaded only when a
layout puts it on Home. This page is the format as it is built; the code that reads it is
`cards/custom/CardFile.java` (the `card.json` reader), `cards/custom/CardCheck.java` (the first check of the
files), `cards/custom/CardStore.java` (the checked snapshot a card is served from) and
`cards/custom/CardRequests.java` (what a card's page may reach), all covered by unit tests.

## Where cards live

```
Android/data/io.github.eatheun.broady/files/
  layouts/               your own Home layouts, to pick in Settings
    errands.json
  layout.json            (optional: one layout, used whatever is picked)
  cards/
    hello/               one folder per card, named by its id
      card.json
      index.html
      style.css
      app.js
```

Put a card there from a USB stick or a computer, name it in a layout of your own as `custom:<id>`, and switch on
Advanced in Settings, which is off by default and without which no card loads:

```json
{ "format": 1, "default": [
  { "id": "map", "x": 0, "y": 0, "w": 1280, "h": 720 },
  { "id": "custom:hello", "x": 20, "y": 106, "w": 330, "h": 220 }
] }
```

In a format 2 layout, the blueprint, the card takes a grid area like any other and fills it:
`{ "card": "custom:hello", "col": 1, "row": 1, "cols": 4, "rows": 3 }` in the `home` list. The layout formats
are in [LAYOUTS.md](LAYOUTS.md).

The folder name must match the `id` in `card.json`; a `card.json` whose `id` is another name is refused, and the
dash names its line. A card may keep files in subfolders. No layout that ships with Broady names a custom
card, so a fresh install never loads the web engine.

## Two cards to download

From the first release on, the [release page](https://github.com/Eatheun/broady/releases) has two cards beside the app,
each a zip file named with the version of Broady it came with:

| File | Card |
|---|---|
| `broady-card-clock-<version>.zip` | `clock`: a big clock in the accent colour of the theme. |
| `broady-card-hello-<version>.zip` | `hello`: the speed, and whether the look is day or night. It is small on purpose, as the start for a card of your own. |

To add one, with the car parked:

1. Unpack the zip and put the folder in it, `clock` or `hello`, into `cards/` ([above](#where-cards-live)). Make `cards/`
   if it is not there.
2. Name it in a layout of yours, as `custom:clock` or `custom:hello`.
3. Switch on Advanced in Settings.
4. On Home, tap the note in the card's place and approve what the card asks for.

The same folders are in [`examples/cards`](../examples/cards).

## card.json

Format 1. Read by a hand-written reader (no library); a file that is damaged is refused whole, and the last
working version stays on the dash.

```json
{
  "format": 1,
  "id": "hello",
  "title": "Hello speed",
  "permissions": ["speed", "theme"],
  "internet": ["example.com", "api.example.org"]
}
```

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | Must be `1`. |
| `id` | yes | Lower-case letters, digits, `-` and `_`, starting with a letter, up to 64 characters. Must match the folder name. |
| `title` | yes | The name shown in the approval prompt and on the card until it is approved. One line of up to 60 letters: a longer one is cut, and line breaks become spaces. |
| `permissions` | no | What the card needs (see below). Default empty. An unknown name, or one listed twice, refuses the file. |
| `internet` | no | Host names the card may reach over https (and wss), such as `example.com`. Each one is that exact host: `example.com` does not cover `api.example.com`, so list each one. No scheme, path, port or wildcard. Default empty. |

The card always starts from the `index.html` at the top of its folder.

A key the schema does not know is ignored and logged once, so a card written for a newer Broady still loads here.
The reader reports the line a damaged file breaks on, and the dash says which file and line that is.

## Permissions

A card lists what it needs and the user approves it once. The approval is tied to a fingerprint of every file in
the folder and its subfolders, so a new version of any file needs a new one. No prompt comes up by itself: a card that
is not approved shows a note with its title in its place on Home, and a tap on that note asks. After "Not now", or
closing the prompt, the note stays, and Broady does not ask again until it is tapped. The approval prompt names each
permission in plain language and the sites the card lists, and says that those sites can run code with the card's
permissions. For a card that reads the speed, music, weather or navigation it also says the card could still send them
off the unit (see [What a card can reach](#what-a-card-can-reach)):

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
is denied. Pressing HOME while it is up approves nothing.
Developer mode skips approvals while editing and turns itself off at restart (Settings, Advanced,
Developer mode). Recovery mode turns every custom file off - custom cards, and the user's own `theme.css`,
layouts and `tiles.json`, so the built-in look is used and the map has no tiles - until the switch in the Custom
cards row in Settings, Advanced, which can be used while recovery mode is on even with Advanced off, turns them back on. It
comes on at the start after Broady crashed three times within ten minutes, or with a long press on the Custom cards
row in Settings, Advanced. Two things count as a crash: an uncaught exception, and Broady ending while a custom card
is loading, which takes in what Broady cannot see itself, such as a page that takes Broady down with it on Android 7 or
Android closing Broady for not responding. A card counts as loading until it leaves the screen or 10 seconds after its
page has loaded, whichever is first; after that only an uncaught exception counts. A restart of the unit counts for
nothing, even while a card is loading, and so does any other end, however short the run, such as a short trip or
Android closing Broady for memory while it is hidden.

## The `broady` interface

One object, added to the page as `broady`, one method group per permission. Every method checks its permission
afresh on every call; a denied call returns an error object or `false`, never throws into the page. Getters
return JSON strings; actions are run on the app's main thread and return `true` when they were allowed and
queued. `setVolume` and `setBrightness` hold a number between 0 and 1; for anything that is not a number, such as
`undefined`, they return `false` and change nothing. The speed is in the unit `getSpeedUnit` reports, and `null` while
it is not known, as in a tunnel. The page also has a `broadyBase` object, which is Broady's own, for the colour under the
page: do not call it.

```js
JSON.parse(broady.getSpeed())        // {speed: 42}        (speed)
JSON.parse(broady.getSpeedUnit())    // "kmh" | "mph"      (speed)
JSON.parse(broady.getMusic())        // {playing, title, artist, package, position, duration}  (music)
JSON.parse(broady.getWeather())      // {temperature, code, description, city, day}  (weather); temperature null: none, or over 3 h old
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

## Limits

Home waits while its cards' files are read, so they have limits:

| What | At most |
|---|---|
| All the files in the card's folder and its subfolders | 5 MB |
| `card.json` | 64 KB, nested 32 deep |

A card over one is not loaded: the last working version stays, and a message names `card.json`, or the folder as
`cards/<id>`, and the size it is over. A `card.json` nested too deep is reported as broken instead, like any other that
does not read. Put a video or other large file on a site the card lists in `internet`.

## Files and hot loading

Saving a file reloads the card without a restart; files in subfolders are watched too. The cards folder is watched
while Advanced is on and the layout names a custom card, even one that is not on screen, so fixing a card whose
first version is broken, or one that was dropped, brings it back. Before a new version is shown it is copied into Broady's private
storage and the copy is checked: `card.json` must read and carry the folder's id, and `index.html`, the scripts
and styles written inside it, and every script and style sheet of the card it loads must exist and balance
(strings, regular expressions, comments, brackets and tags; end tags HTML lets a page leave out, such as `</li>` or
`</p>`, may be left out). The page loads a script with `<script src>`, and a style sheet or module with a `<link>`
whose `rel` is `stylesheet` or `modulepreload`; other links, such as an icon or a manifest, need not exist. A
missing file is reported at the line of `index.html` that names it. A reference is read as the page reads it, so
`app.js`, `./app.js` and `/app.js` are the same file; `.mjs` files are checked as JavaScript. Files a script loads
by itself, such as a module's imports or a `fetch`, are not checked. A copy that passes becomes the
card's snapshot, and the card is served from that snapshot, never from the folder you edit. If a check fails, the
copy is thrown away: the last working snapshot stays, with its own approval, and a message names the file and the
line. The snapshot is on disk, so it is still there after a restart and costs no memory. It is checked against its
fingerprint before each use: one that a power cut damaged is made again from your folder, and never shown. Remove a
card's folder and Broady deletes its snapshot the next time it reads Home's files.

This is a balance check, not a parser. In a few places it cannot tell a division from the start of a regular expression,
and may then refuse a sound script: a `/` after a `}` that ends a value, as in `function () { return 4 } / 2`, or after a
variable named `of`, `yield` or `await`, with another `/` later on the line. Put that value in brackets, `(of) / 2`, and
it is read right. The check does not catch a script that runs and throws, or one that loops
forever. Those are contained while the card runs. More than three uncaught script errors, or a dead renderer, drop
the card, and the rest of the dash keeps going; a request that fails or is refused, and a `console.error`, do not
count. On Android 7 the page renders inside Broady's own process, so there a dead renderer ends Broady too;
[Permissions](#permissions) says when that counts towards recovery mode. A watchdog asks the page for an answer
every 10 seconds the whole time the card is on screen, while it loads and after. A page that is only slow to load,
waiting on a listed site, still answers and stays. A page that does not answer, such as a script stuck in a loop,
has stopped responding:

- On Android 10 and later Broady stops the card's renderer and takes the card off Home. Android 10 also reports a
  renderer that stops taking touches, which is handled the same way.
- On Android 7 to 9 nothing can stop the renderer. The card is taken off Home, but its stuck script keeps a CPU
  core busy until Broady restarts, and every custom card shown after it, even a fixed version of the same card,
  waits behind it and is taken off too until then.

When it was the only custom card on screen, that version of the card is kept off Home, after restarts too, until its
files change, and a message says so. Custom cards on screen together share one renderer, so Broady cannot tell
which of them hung: stopping it takes them all off, and none is kept off, so they come back at the next rebuild.
The same goes for a card that stops behind a renderer Broady could not stop. To find the one that hangs, put one
custom card on Home at a time. Repeated crashes of Broady switch on recovery mode.

## What a card can reach

The page is served from `https://<id>.card.broady.invalid/`, a name that never resolves. Each card has a host of
its own, so no card shares another's origin or the storage that goes with it (IndexedDB, caches, cookies). Broady
answers every request the web engine asks it about: the card's own files come from its snapshot, a site listed in `internet` is
reached over https, and any other such request is refused. That covers what the page loads and fetches: pages,
scripts, styles, images, fonts and media, `fetch` and `XMLHttpRequest`. A script from a listed site runs in the card's
page like the card's own, with every permission the card has, as the approval prompt says. List only sites you trust.
The page never navigates away from its own
files, so no other page gets the `broady` object. Every file is served with a Content-Security-Policy that holds
WebSockets (wss), frames and forms to the same rules: only the card's own content may be framed, because every frame
would get `broady` too. Plain http is not reached at all.

The site list cannot cover every way a web page can connect. WebRTC (`RTCPeerConnection`) reaches its servers
without asking the app, and no Content-Security-Policy rule covers it, so a card can still send data to a host the
list does not name. A card allowed to read the speed, music, weather or navigation could send that off the unit
this way, so the approval prompt says so plainly for such a card. Approve those only for cards you trust.

## The web engine

The engine starts only while a custom card is on screen - Home shown and Broady in front - and the view is
destroyed when it is not: when another of Broady's screens hides Home, another app comes in front, or the card leaves.
Coming back starts the page again from the beginning. If the engine cannot be started, as on a unit whose WebView is missing or updating, the card is taken
off Home and the rest of the dash stays. The unit's WebView version is unknown, so only APIs present on Android
7, the oldest Android Broady runs on, are called unguarded, and the version is logged at first creation. DOM
storage, the database, and file and content access are off.

A custom card is by far the heaviest thing on Home. On CI's Android 10 emulator the clock example adds about 45 MB to
Broady's own process: 33 MB of it is the engine's code, which Android can drop when it needs the memory, and 11 MB is
memory of its own. Both stay until Broady's process ends, also while Broady is hidden, because an engine that has started
cannot be unloaded. The page runs in a process of its own from Android 8 on, which takes about 130 MB more, some of it
shared with other apps, and ends when the card leaves the screen. A layout without a custom card pays none of this.

Until the page's files have loaded, the theme's card colour is under the page, and it stays under one that sets no
background of its own; text that page gives no colour, or gives black on `html` without `!important`, has the theme's
text colour. That is an inline `color` on `html`, set only where the page's own colour there is black. Any other colour
you give wins, as does one you write inline on `html` yourself, but one that a script gives `html` later through your CSS
may not show. The page has no style sheets but your own. A page that is dark through `color-scheme`, on a web engine that
knows it, keeps the engine's own dark background and white text in both themes.
When `html` or `body` has a background of its own, a colour or an image, the page is as on any web page in both themes
once its files have loaded: text without a colour is black, and what shows through a see-through background is white.
The page is looked at again when the class or style of `html` or `body` changes, so a background a script sets later
counts too, but not one that fades in from none, which cannot be seen yet at that moment. A background on another
element does not count either. Give the text on both a colour as well. A card that sets only a text colour should set a
background too, or that text may not be readable in the other theme. A page's own dialogs, `alert`, `confirm` and
`prompt`, are not shown: they return at once, as if they were cancelled.

Start the page with `<!DOCTYPE html>`, or the text in a table may stay black at night. Do not use `!important` for black
on `html`, or the text stays black at night. Put the text colour on `body`, not `html`, if a script changes it later, as
through a CSS variable, or the text may keep the theme's colour. Give the page a text colour and a background in its CSS
if a script writes the page again with `document.open`, or changes the rules of a style sheet later: Broady does not look
at its colours again then.

## Examples

`examples/cards/hello` reads the speed and the theme and needs no special permission. `examples/cards/clock` is a
clock in the theme's accent, which [THEMING.md](THEMING.md#your-own-css-and-scripts) walks through. `examples/cards/crashy`
asks for a permission it did not list and then throws; it stays on Home, because one error does not drop a
card. `examples/cards/loop` loops forever once its page has loaded, so the watchdog finds it stopped responding
and takes it off Home. Both are test cards: Broady must stay up, and Home usable, with either on Home. The
emulator check also runs a card whose script loops from the start, while its page is still loading.
