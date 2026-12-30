# Privacy

- No account, no ads, no analytics, and no Broady server. Nothing is collected.
- The speedometer, the Auto theme, the map and search in All Apps use your location on the unit only.
  The weather, and a map tile source on the internet if you set one, send it to the services below.
  They start once you allow location, and there is no separate switch for them; if you do not allow
  location, none of it is sent.
- The last position is kept in Broady's private data on the unit, so the map and the Auto theme have
  it at the next start, even with GPS off. It is used only while location is allowed, and only on the
  unit by the map and the Auto theme: the weather waits for a live fix. If you set a tile source on
  the internet, the map may ask it for the tiles around that saved position.
- Broady ships no map tile source. If you set one on the internet in `tiles.json`, the map downloads
  tiles for the area around the car from it, with your key if the file gives one, so that
  provider can tell roughly where the car is. The tiles around the screen are kept in memory, and all
  of them in a disk cache that is trimmed to about 40 MB; one older than 7 days is asked for again.
  Tiles kept on the unit send nothing.
- For the weather, your coordinates rounded to 4 decimals (about 11 m) go to
  [Open-Meteo](https://open-meteo.com), at most every 30 minutes, or sooner when you move more than
  10 km.
- The city name comes from Android's own Geocoder, which gets the same position and may look it up
  through a network service on the unit.
- A custom card you add can reach the sites its `card.json` lists, and through WebRTC other hosts too;
  the approval prompt names the sites, says that they can run code with the card's permissions and, for
  a card that reads the speed, music, weather or navigation, warns about this. Broady installs no custom card. See
  [What a card can reach](CUSTOM_CARDS.md#what-a-card-can-reach).
- A language you choose is downloaded from this project's files on GitHub, and so is the list of the languages there are,
  when you open the Language page. GitHub then sees the internet address of the unit and which language was asked for,
  and nothing else about you or the car. The app checks that each file is the very one the project signed. With English,
  and as long as that page stays closed, nothing is asked for.
- The only other connection is the optional USB debugging one to the unit's own ADB, which the button
  on the "Make home screen" row and a custom card's system commands use, and which stays on 127.0.0.1.
- The map draws the attribution that your tile source's file gives; most providers require one.
