package io.github.eatheun.broady.units;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;

import io.github.eatheun.broady.HomeActivity;
import io.github.eatheun.broady.R;
import io.github.eatheun.broady.ui.Ui;

/**
 * The parts of making Broady the home screen that every unit shares: reading a system property, the dialogs around a
 * failed attempt, and the Android home settings. How the choice itself is made is in {@link Unit}.
 */
public final class HomeSwitch {
    private HomeSwitch() { }

    /** The value of a system property, or "" when it cannot be read. getprop starts a process. */
    static String getprop(String key) {
        try {
            Process p = Runtime.getRuntime().exec(new String[] {"getprop", key});
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String s = r.readLine();
                return s == null ? "" : s.trim();
            }
        } catch (Exception e) {
            return "";
        }
    }

    /** {@code done} is called on the UI thread after the attempt finishes (to refresh the status in Settings). */
    static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_LONG).show();
    }

    /** The reason a home screen attempt failed, in the unit's own words. */
    static String failure(Context c, int r) {
        if (r == LocalAdb.NOT_ALLOWED) {
            return c.getString(R.string.homeswitch_fail_not_allowed);
        }
        if (r == LocalAdb.NO_ADB) {
            if (!LocalAdb.debuggingOn(c)) {
                return c.getString(R.string.homeswitch_fail_usb_off);
            }
            return c.getString(R.string.homeswitch_fail_no_adb);
        }
        return c.getString(R.string.homeswitch_fail_refused);
    }

    static void fail(HomeActivity a, String msg) {
        new AlertDialog.Builder(a, Ui.DIALOG)
                .setTitle(a.getString(R.string.homeswitch_fail_title))
                .setMessage(msg)
                .setNegativeButton(a.getString(R.string.action_close), null)
                .setPositiveButton(a.getString(R.string.action_dev_options), (d, w) ->
                        Ui.start(a, new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)))
                .show();
    }

    /** The Android "Home app" settings, or the main settings when that screen does not exist. */
    static void openHomeSettings(Context c) {
        if (!Ui.start(c, new Intent(Settings.ACTION_HOME_SETTINGS))) Ui.start(c, new Intent(Settings.ACTION_SETTINGS));
    }
}