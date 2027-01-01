# Adding a unit

A unit is one head unit's difference from an ordinary Android head unit.
Broady picks one unit at start and asks it for everything that differs, so unit-specific code stays
in one package instead of spread through the cards and screens.

This is the guide for adding a second real head unit.
[docs/ARCHITECTURE.md](ARCHITECTURE.md) describes how the code is put together, and
the "Any unit" principle in [VISION.md](VISION.md) is why generic comes first.

## Where a unit lives

Everything about one unit goes in `src/io/github/eatheun/broady/units/`, in its own class.
`NwdUnit` is the worked example; [ARCHITECTURE.md](ARCHITECTURE.md#units) says what it holds.

`GenericUnit` is what every Android head unit does, and a new unit extends it and overrides only what
its firmware does differently.
Do not put a unit check in a card, a screen or `core`: if a card needs unit behaviour, it asks the
unit through the `Unit` interface.

## The interface

`Unit` is the whole contract, and it is deliberately small:

| Method | What it answers |
|---|---|
| `name()` | The unit's name, for the unit report. |
| `detect(Context)` | Is this the unit for this head unit? |
| `volume(Context)` | The 0..1 volume value the slider shows and sets, as a `SliderCard.Source`. |
| `brightness(Activity)` | The same for screen brightness. |
| `isDefaultHome(Context)` | Is Broady the home screen of this unit now? |
| `makeDefaultHome(HomeActivity, Runnable)` | Make Broady the home screen; `done` runs when the attempt finishes. When Android's own dialog asks instead, Broady reads the answer when it is resumed and `done` is not called; once that dialog has come back without Broady as the home screen, later calls in the process do not ask it again. |
| `restoreHome(HomeActivity, Runnable)` | Go back to the unit's built-in launcher. The driver was asked before. |
| `systemCommand(Context, String, Runnable, LocalAdb.Result)` | A shell command through the unit's own ADB. |
| `repairs()` | What this unit can repair, or an empty list. |

`name()` is a value the unit report prints, not an interface label, so it is not one of the labels that
[CONTRIBUTING.md](../CONTRIBUTING.md#rules-the-reviews-hold-to) keeps in the string resources.
It stays in English on every unit, as the product name "NWD K2401" does, so a translated report shows
translated labels with an untranslated unit name.

`SliderCard.Source` is reused for volume and brightness so a unit changes the value a slider works
with without touching the slider view.
Its `get()` gives the level asked for while the unit is still on its way there, and its `stepSize()` is one step in
whole levels of the unit (the kit's `Steps.step`), so quick taps on a slider or on the shell's minus and plus add up.
A unit that keeps a preference file of its own, as `NwdUnit` keeps `volume`, opens it with
`Prefs.get`, and adds its name to `HomeActivity.START_PREFS` when Home reads it while it is built, so
it is loaded off the main thread at start.
`LocalAdb` runs a command over the unit's own ADB on 127.0.0.1:5555, which needs no computer. Broady
runs one to switch the home screen, and a custom card can run one under the conditions in
[ARCHITECTURE.md](ARCHITECTURE.md#units). No other app can start one.

`Repair` is the interface for a fix offered in Settings, such as a GPS repair.
Settings (Advanced) shows one row for each of `repairs()`: a switch for the start-up run and a button to run it
by hand. `GenericUnit` returns an empty list, so nothing shows; `NwdUnit` returns the GPS repair only where its
detection finds the driver and property, off by default.

## Detection

`Units.get(Context)` picks the unit once per process and keeps it: `NwdUnit` when its detection
matches, `GenericUnit` otherwise.
Detection reads system properties with `getprop`, and each of those starts a process, so the
properties are read once, on a background thread, and cached (`HomeSwitch.preload`); detection must
not fork a process on the main thread and must do nothing while the app is idle.
`HomeActivity`'s start thread calls `Units.get` before Home is built, so the unit is picked there; on the
main thread `Units.get` never waits for the properties, and a unit picked without them is not kept.
`HomeSwitch.preload` reads only the properties listed in `HomeSwitch.KEYS`, and `HomeSwitch.prop`
returns "" for any other, so a unit that needs a new property must add it to `HomeSwitch.KEYS`.

The rules themselves live in `UnitChoice`, a class with no Android imports.
Put the decision there rather than in `detect`, so it can be tested without a device.
`NwdUnit.detect` gives `UnitChoice` the two properties and the MCU volume value.
`HomeSwitch.preload` has already read both properties, whether or not the first settles it.
A unit that has the MCU value without the property is still that unit, because its volume behaves the
same way.

Add your unit to `Units.get` next to the existing one, and keep the order of the checks cheapest
first: a settings value such as the MCU volume beats a package query.
Detection reads a property from the cache, but each one in `HomeSwitch.KEYS` costs a `getprop`
process at every start, whatever the order of the checks, so add one only when nothing cheaper tells
the unit apart.
`NwdUnit` reads its properties even when the MCU value is there, because its home screen choice
depends on them.

## What to test

- `UnitChoice` (or whatever pure rule your detection needs) in `test/`, with no device.
  A test that the wrong unit is not picked is worth as much as one that the right unit is.
- The volume and brightness values on the unit itself: does the slider move the real volume, and
  does it come back after a physical button changes it?
- "Make default" and going back, with USB debugging on and with it off.
- The unit report: press the button and read what landed on the clipboard.

Run `./test.sh` and `./build.sh` before opening a pull request, as
[CONTRIBUTING.md](../CONTRIBUTING.md) says.
An emulator stands in for a head unit only for the generic path: a real firmware's property and MCU
value cannot be imitated there, so say so in the pull request rather than claiming a unit was
checked.

## The unit report

Settings, Advanced has a Unit report row with a Copy button.
It puts plain text on the clipboard and says so; it sends nothing anywhere.
Ask a reporter to press it and paste the result into an issue.

The text is a fixed list of fields, built in `UnitInfo` and laid out by `UnitReport`, which has no
Android imports and is unit tested.
It leaves out serial numbers, the Android ID, accounts, location, Wi-Fi and Bluetooth names, network
addresses, installed apps, the build host and user, and the build fingerprint.
The build display is copied without the user name in Android's default `eng.<user>.<date>` build number,
and the launcher property is reported as Broady, the stock launcher or another launcher, never as a
package name.
The maker, model and build names are free text from the firmware vendor, so an IPv4, MAC or e-mail
address inside any value is replaced with `[removed]` and the rest of the value is kept.
Add a field to that list only when it helps to fix a unit and carries nothing private.

The report is for a person reading an issue, so it names the Broady version, the unit and why it was
picked, the build and screen facts, memory, the volume, the launcher property, and whether Broady may
write system settings and USB debugging is on.
It is not a log: for anything deeper, ask for `adb logcat` separately.

`./build.sh install` sets the launcher property on any unit that allows it.
So a report that names the NWD K2401 only because a firmware property is set, with "Launcher
property: Broady" and no MCU volume, may come from an ordinary unit: ask the reporter how Broady was
installed.

## Keeping the home screen name

The manifest names `.HomeActivity` and the notification listener, and a firmware's default launcher
setting and the user's notification access are tied to those exact names.
Never rename them, in any package: an installed copy would silently stop being the home screen.
