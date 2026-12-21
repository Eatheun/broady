# Proof: memory with and without a custom card

The plan asks for memory to be measured with no custom card and with one. Measured on 2026-12-21 on an
Android 10 (API 29) emulator with WebView 74.0.3729.185, from `dumpsys meminfo`, in KB of PSS.

## Method

1. Force-stop Broady, start it, wait 75 seconds, then read `dumpsys meminfo io.github.eatheun.broady` three
   times, 5 seconds apart, and the PSS of WebView's renderer process (`sandboxed_process0`) from
   `dumpsys meminfo`.
2. Do this with a `layout.json` holding the map and `custom:hello` (the example card, approved), then with the
   same layout minus `custom:hello`, then with the first layout again.

## Results

| Home | Broady's process | WebView renderer process | WebViews |
|---|---|---|---|
| Map only, no custom card | 41,635 (steady; the first sample was a passing 109,098) | none | 0 |
| Map and `custom:hello` | 80,408 - 80,686 | 55,498 - 55,502 | 1 |
| Map and `custom:hello`, again | 77,301 - 77,529 | 56,355 - 56,359 | 1 |

With no custom card named at start, the web engine is never started: there is no WebView and no renderer
process. One custom card costs about 36 to 39 MB in Broady's own process and about 55 to 56 MB in the renderer
process, about 92 to 95 MB in all. Each row is a fresh start; what comes back when a card leaves Home while Broady
keeps running was not measured.

## Which build

The APK measured is the one installed on the emulator at 22:32: a build of this branch from before the review
fixes (its code has `CustomCard` and `BroadyBridge`, but not `CardStore` or `CardRequests`). The fixes change
where a card's files are served from (a checked snapshot, answered by the host) and add a policy header, not what
the web engine holds, so these numbers should carry over. The fixed build was not measured: the machine the
fixes were made on has no Android SDK to build the APK.
