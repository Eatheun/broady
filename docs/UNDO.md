# What Broady changes on the unit, and how to undo it

Broady does not remove, disable or change other apps. A custom card you allow to set the volume or
brightness, or to run system commands, can change more (see
[docs/CUSTOM_CARDS.md](CUSTOM_CARDS.md#permissions)). This is everything Broady itself changes:

| Change | When | How to undo it |
|---|---|---|
| NWD default launcher, `persist.nwd.launcher.default=io.github.eatheun.broady` | The "Make default" button on the "Make home screen" row, or `./build.sh install` | Tap the same button, now shown as active, and confirm with Go back, or run the `setprop` command below |
| Android's Home app choice | The same button, `./build.sh install`, or your own choice in Android Settings | Android Settings, Apps, Default apps, Home app |
| Broady's ADB key | When you tick "Always allow" under "Allow USB debugging?" | Developer options, Revoke USB debugging authorizations. This also removes the computers you allowed. Turn USB debugging off too if you do not need it |
| Location permission | When you allow it, or `./build.sh install` | Android Settings, Apps, Broady, Permissions |
| Modify system settings permission | When you allow it, or `./build.sh install` | Android Settings, Apps, Broady, Modify system settings |
| Notification access | When you allow it, or `./build.sh install` | Android Settings, Notification access, Broady |
| System screen brightness | When you change the brightness level | Change it again, or set it in Android Settings |
| Volume | When you change the volume level | Change it again, in Broady or with the knob or the steering wheel buttons |

**Switch back to the stock launcher before you uninstall Broady**, and before you revoke the ADB key.
On NWD firmware the property otherwise keeps naming an app that is no longer there.

From a computer, switching back and uninstalling looks like this. The `setprop` line is for NWD
firmware only:

```bash
adb shell setprop persist.nwd.launcher.default com.android.launcher
adb shell cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME   # find the stock launcher
adb shell cmd package set-home-activity <package>/<activity>
adb uninstall io.github.eatheun.broady
```
