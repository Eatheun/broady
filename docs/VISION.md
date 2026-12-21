# Broady vision

Broady is a launcher for Android car head units. It started as a fork of
[GoldenDash](https://github.com/agungpmbd/goldendash) by agungpmbd, and the fork and its history are
kept. The direction below is where the project is going.

Everything in the "Plans" section is a plan, not something the app does now, unless its heading says
it is built. What the app does now is described in [README.md](../README.md) and
[ARCHITECTURE.md](ARCHITECTURE.md).

## Principles

These seven principles decide the order of the work. When a change conflicts with one of them, the
principle wins.

1. **Safe at a glance.** Readable at arm's length, large controls, nothing distracting while moving.
   The driver should not have to read a paragraph or aim at a small target.
2. **Light.** It has to work on weak units. Optional parts cost nothing when they are unused: no
   background work, no memory, and no download for a feature that is switched off.
3. **Yours.** Anything visible can be changed without rebuilding the app. A theme, a layout or a
   card should be a file the user can edit on the unit, not a line of Java.
4. **Any unit.** Generic first, with unit-specific code in one place. Nothing that only works on one
   head unit should be spread through the rest of the code.
5. **Everyone.** Every language and every ability from the first version of each feature. A feature
   shipped in one language, or without spoken descriptions, is not finished.
6. **Private.** No tracking, and nothing leaves the unit unless the user connects it. Today the map
   and the weather are the exception: once location is allowed, they send the area around the car or
   its coordinates to the services named in the README, without a separate choice. Every network use
   is listed there.
7. **Always starts.** A bad theme, card or script can never lock the user out. Whatever the user
   edits, Broady must still come up and still be able to go back to the stock launcher.

## Languages and accessibility - built, screen reader pass still to be done

The first plan is built: all on-screen text lives in string resources in English, with Indonesian as
the first translation; Settings has the language choice, locale-aware dates and sorting, the km/h or
mph choice and right-to-left layouts; every control has a spoken description, the custom slider is a
proper adjustable control, and there is a text size option, a high-contrast theme, reduced motion
and large touch targets. The checks fail on a missing translation or an undescribed control. What
the app does now is described in [README.md](../README.md).

A screen reader pass on a real head unit is still to be done. Until then accessibility is not fully
checked: the automated checks only see whether a description exists, not whether it is useful.

## Plans

The plan below is the order the work happens in. Each item is a separate change, and none of it is
built yet unless its heading says so.

### Unit support - built, except the first repair

The split is built: the code is in `core` (media, location, weather, apps), `ui`, `cards` and
`units`; one `Unit` interface covers detect, volume, brightness, make default home, system command
and repairs; `GenericUnit` works on any Android unit and `NwdUnit` holds everything specific to the
NWD K2401 firmware. [docs/ADDING_A_UNIT.md](ADDING_A_UNIT.md) is the guide for a second unit, and
Settings has a "copy unit report" button that leaves out location, accounts and network details.

What is not built yet is the first unit repair: the GPS fix repair, off by default and offered only
where the matching hardware is found. `Repair` is the interface it will come through.

### Theme and layout files - built

A documented `theme.css` of CSS-style rules (not full CSS) holds the day and night colours and the
shared corners, spacing and fonts, and a `layout.json` says which cards appear, where, and for which
screen size. The built-in look, design A, ships as these same files, so there is only one system.
[ARCHITECTURE.md](ARCHITECTURE.md#the-theme-and-layout-files) describes what they may hold.

### Custom cards and scripts

- One folder per card: `card.json`, `index.html`, and its own CSS and JavaScript.
- A small script interface: read speed, music, weather, navigation and theme; open apps; control
  music, volume and brightness; run system commands.
- The web engine starts only when a custom card is on screen, and is released afterwards.
- Files live in Broady's own folder on the unit, filled from a USB stick or a computer. Saving a
  file updates the dash without a restart. A new file is checked first: if it is broken, the last
  working version stays and a message says which line is wrong.
- Recovery, following principle 7: repeated crashes soon after start, or a long press in Settings,
  start Broady with all custom files off.

### Full system access, with guard rails

- Each card lists what it needs, and the user approves it once. System commands are a separate
  approval with a plain warning.
- If an approved card's files change, it asks again. A developer mode skips this while editing and
  turns itself off at restart.
- Cards load only local files. Internet access is limited to the sites listed in the card's own file.
- System commands go through the unit's own USB debugging connection, so they work only while that is
  on. Leaving it on also leaves the unit open to others on the same network, and Settings will say
  so. Normal cards do not need it.

### AI connections

Optional, off by default, and no AI account supplied by Broady. A user who wants one connects their
own: a subscription sign-in where the provider allows it, an API key billed to them, a router for
many models, or their own server through an OpenAI-compatible address.

- One provider interface, so the rest of the app does not care which service is behind it.
- First use: describe a theme or a card, see a preview, approve it. It uses the same theme, layout
  and card files as everything else, so nothing special is needed.
- Second use: a push-to-talk assistant with the approved actions only. AI never gets system commands
  by default.
- Keys are encrypted on the unit. Location and music are not shared unless the user turns that on.
  Typing is blocked while moving.
- Sign-in has to work from a phone or the unit's own browser, because the browser is switched off on
  the unit this was written for. That is proven before anything else is built on it.
- Each provider's terms are rechecked when the work starts, because they change.

### Not included yet

Support for a second real unit, a theme or card store, a Google Play release, and steering wheel or
CAN features. These need the foundation above first.
