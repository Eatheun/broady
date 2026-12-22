package io.github.eatheun.broady.units;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;

import io.github.eatheun.broady.HomeActivity;
import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Ui;

/**
 * The parts of making Broady the home screen that every unit shares: reading a system property, Android's home app
 * dialog, the dialogs around a failed attempt, and the Android home settings. How the choice itself is made is in
 * {@link Unit}.
 */
public final class HomeSwitch {
    /** The request code of the home role dialog; HomeActivity's location request is 1. */
    public static final int REQ_ROLE = 2;
    /**
     * The home role dialog came back without Broady as the home screen, which HomeActivity records. It is not asked
     * again in this process: after "Don't ask again" Android closes it unseen, so the next tap goes the way without it.
     */
    public static boolean roleRefused;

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
                        Env.start(a, new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)))
                .show();
    }

    /**
     * From Android 10: ask for the home role with Android's own dialog, one tap to confirm. False when the unit has
     * no such dialog, or when it already came back without Broady ({@link #roleRefused}). Broady is resumed when the
     * dialog closes, and reads the choice then.
     */
    static boolean askRole(Activity a) {
        if (roleRefused || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false;
        try {
            RoleManager rm = a.getSystemService(RoleManager.class);
            if (rm == null || !rm.isRoleAvailable(RoleManager.ROLE_HOME)) return false;
            a.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), REQ_ROLE);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** The Android "Home app" settings, or the main settings when that screen does not exist. */
    static void openHomeSettings(Context c) {
        if (!Env.start(c, new Intent(Settings.ACTION_HOME_SETTINGS))) Env.start(c, new Intent(Settings.ACTION_SETTINGS));
    }
}