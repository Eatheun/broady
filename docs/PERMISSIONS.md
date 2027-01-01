# Permissions, and why each is needed

| Permission | Why |
|---|---|
| Fine and coarse location | The speedometer, the map, the weather and the Auto theme all need your position, and search in All Apps needs the GPS speed. It is read only while Broady is on screen, also when a small window covers part of it. The speedometer, the Auto theme, the map and search use it on the unit only; the weather, and a map tile source on the internet if you set one, send it out as described in [Privacy](PRIVACY.md). |
| Internet | To download current weather from Open-Meteo, and map tiles from the tile source you set, if it is on the internet; to download a language you choose; and for a custom card you add, to reach the sites its `card.json` lists. |
| Network state | To draw the WiFi status icon in the shell, to download map tiles only when the unit is online, and to try a language again once it is. |
| Bluetooth | To draw the Bluetooth status icon in the shell. |
| Modify system settings | So the brightness control changes the system brightness, not just Broady's own window. Without it the control still works, but only for Broady's window. |
| Notification access | To read media sessions (title, artist, cover) and the navigation notifications of Google Maps, Waze, Sygic and OsmAnd. Other apps' notifications are not read. |
| Receive boot completed | So Broady can run the GPS chip repair at start-up, on a unit that offers it and only when you turn it on in Settings, Advanced. It is off by default. |

You grant three of them yourself: location, modify system settings and notification access. Each is
optional: the screen still works without it, and only the feature that needs it is limited or
unavailable. Settings, Permissions has a row for each: Location (GPS), Change screen brightness and Notification
access. Its button says Allow while the grant is missing and Allowed once it is there. Only Android can give a grant or
take one back, so both lead to Android's own question or page for it. Android grants Internet, network state, Bluetooth and receive boot completed when Broady is installed, so they have no row there.
