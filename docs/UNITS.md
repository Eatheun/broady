# What works on which unit

Broady needs Android 7.0 or newer (`minSdkVersion 24`) and targets Android 10. Positions are written
in units, one density-independent pixel each unless the screen would then be smaller than 1024x600
units, or larger than 1600x900 in both directions. Home's layout fills the screen on a grid, and every other
screen fills it too.

| Unit | Status |
|---|---|
| Android 10 emulator, 1280x720 | Checked automatically: CI builds the app, runs the unit tests and the string checks, fails on a control without a spoken description, and takes screenshots of Home, All Apps, Settings and the arcade in English, Indonesian, a right-to-left test language, the dark theme, at the largest text size and in high contrast on every pull request. It also opens each curated Home layout at 1280x720, 1280x672 and 1024x600 and fails when two controls overlap. |
| Units running NWD K2401 firmware | The firmware the head-unit-specific code was written for. It is the only one with special handling today. |
| Any other Android head unit | Nothing unit-specific applies, so it gets the generic Android paths: the standard Home app choice and the standard Android volume. Not tested yet. |

Broady itself has been tried on one head unit so far, the first row below. The other reports were
made for GoldenDash, before the fork:

| Unit | Tried with | Report |
|---|---|---|
| NWD K2401, 1280x720 | Broady 0.3.0, 2026-12-25 | Home, All Apps and Settings open, brightness changes the screen, and Home brings Broady back from another app. The volume request was tried later and works; how the volume follows a drag is not tested on the unit yet. |
| Audioteq AQ-A9 (NWD K2401) | GoldenDash | Home, player, turn hints and brightness tested. Volume not tested. |
| Peerless AI Box (Cello Audio) | GoldenDash | Reported working by a user. |

The NWD handling covers two things: choosing the launcher at boot and setting the unit's real
volume through the firmware's own volume request. Unit-specific code lives in one package, `units`,
and [docs/ARCHITECTURE.md](ARCHITECTURE.md#units) says where each part is;
[docs/ADDING_A_UNIT.md](ADDING_A_UNIT.md) is the guide for another unit.

Reports from other head units are welcome. Settings, Advanced has a Unit report row whose Copy button puts a plain
summary of the head unit on the clipboard, with no location, accounts or network details in it.
[Open an issue](https://github.com/Eatheun/broady/issues) with that report, the unit model, the
screen size and the Android version, and leave out anything private - see
[CONTRIBUTING.md](../CONTRIBUTING.md).
