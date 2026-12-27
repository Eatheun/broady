# Broady vision

Broady exists so that a driver can glance at a cheap Android head unit
and get what they need, then touch it without looking twice.

It does that by building the minimum blocks of a car dash, not by
deciding the UI: the blueprint, a small set of cards, the data they
show (music, navigation, position, weather), the theme tokens, and
the rules that keep any arrangement safe and fast. How the blocks are
arranged, and how they look, belongs to the owner and to whoever
shares a layout.

It aims to create an experience: a screen that is ready when the car
is, calm enough to ignore until it's needed, and readable in one
glance in full sun or at night.

It serves one driver in one car: someone whose head unit is slow,
short on memory and switched off with the engine.

It owns exactly one thing: the building blocks of the car's home
screen, the place the driver comes back to between apps. Navigation
and music belong to the apps that do them best. Broady hands off to
them and shows their state.

## Principles, in order: an earlier one wins

1. **Safe at a glance.** Read it in under a second and touch it
   without aiming. Targets are at least 76, driving text at least 32,
   everything else at least 24, and contrast at least 4.5:1. That is
   the base design, not a setting. Nothing needs typing while the car
   moves, and no control ever jumps. The blocks carry these rules
   themselves, so any arrangement stays safe that gives driving text
   its room: `turn` at least 118 high, `drive` at least 214 high and
   `speed` at least 282 wide. A smaller card still loads, down to its
   [least room](LAYOUTS.md#cards), but shows the instruction or a
   three-digit speed under 32.
2. **Instant and light.** Start time, memory and frames are measured
   in CI against budgets. Nothing is built until it is shown, nothing
   is kept when it is hidden, and nothing runs that the driver can't
   see. A change that costs any of them has to show a number that
   justifies it.
3. **A launcher first.** The Home key, the app list, default-launcher
   handling, the media and navigation hand-off, and day and night
   work every day before anything new is added.
4. **Always starts.** A bad file, a broken custom card, no GPS or no
   network never stop Home from appearing. Recovery acts only on
   real crashes.
5. **Looks good and feels cohesive.** Every screen, dialog and
   message is made of the same few parts, so it looks and answers
   the same wherever it is touched: clean, simple, and with depth
   only where it shows what can be pressed. A part is made once, in
   the kit, and used everywhere.
6. **Building blocks, not a fixed UI.** Broady provides the minimum
   blocks for a whole dash: the blueprint, the shell, a small set of
   cards, the theme tokens and the data sources. Each one is small,
   documented with examples and loaded only when used, and colours
   never live in code. The curated layouts and the basic theme
   (solid surfaces, one icon style, colour only where it means
   something) are examples built from the blocks, not a rule: owners
   and developers arrange their own. The blocks promise only that
   they cost no frames.
7. **Any unit.** Any Android head unit from Android 7 (API 24), at
   any screen size, filling the screen. Android 7 is already the
   minimum the build declares. Today Broady is tested on Android 10
   only; testing on 7 comes later, and nothing new may rule it out.
   Each unit's quirks live in one place.
8. **Everyone.** Every language the unit speaks, left-hand or
   right-hand drive, readable for older eyes.
9. **Private.** No accounts and no tracking. The network is used
   only for map tiles, weather and the language you choose, and all
   three are optional.
10. **Yours, all the way.** Beyond the theme files, developers can
    add their own CSS and scripts through custom cards and reshape
    Broady as far as they like, but never at the cost of the
    principles above. Extensions are opt-in, they load only when
    switched on, and a broken one never stops Home.

## Scope

**Owns:** the building blocks: the blueprint with its loader and
checks, the shell, the cards (next turn, speed, music, shortcuts,
clock, weather, volume, brightness) and the data behind them, the
theme tokens, the hand-off to navigation and music, day and night,
the app list and the first run. The curated layouts and the docs
show how to use them.

**Refuses:** deciding one UI for everyone, being a navigation app or
a music player, working while hidden, decoration that costs speed,
power-user machinery in the everyday path, and new features before
the foundation budgets hold.

**Later and opt-in:** import and export of a whole config (one file,
from Advanced, run only when pressed); a catalogue of configs other
owners share; the arcade, small games for passengers, which run
at any speed and keep the next turn in view; AI.

A change aligns when it makes the glance faster, the touch surer,
the start quicker or the memory smaller and proves it with a number,
or when it adds a building block others can arrange without slowing
Broady down.

A change should be resisted when it adds a setting instead of fixing
the default, adds a screen the driver has to manage, costs start
time, memory or frames without a measured reason, or hard-codes a
UI choice that a layout or the theme could make.
