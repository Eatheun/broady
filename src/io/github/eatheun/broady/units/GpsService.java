package io.github.eatheun.broady.units;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Prefs;

/**
 * The start-up run of the GPS chip repair, in the foreground, as the GPS Fix app's {@code Fix} service did: the
 * notification keeps the process alive while start-up is short of memory and background apps are closed within
 * seconds. A run by hand is the {@link Repair} in {@link NwdUnit}, which does not need the foreground.
 */
public final class GpsService extends Service {
    /** The intent extra that says this run is the start-up one. */
    public static final String EXTRA_BOOT = "boot";
    /** The preference file for whether the start-up run is on. */
    static final String PREFS = "gps";
    static final String KEY_ENABLED = "enabled";

    /** Whether the start-up run is on. Off by default. */
    static boolean enabled(Context c) {
        return Prefs.get(c, PREFS).getBoolean(KEY_ENABLED, false);
    }

    static void setEnabled(Context c, boolean on) {
        Prefs.get(c, PREFS).edit().putBoolean(KEY_ENABLED, on).apply();
    }

    /** One run at a time: a start-up run and a manual run must not repair over each other. */
    private static boolean running;
    private Thread worker;

    /** Claim the one run, or false when one is already going. */
    static synchronized boolean claim() {
        if (running) return false;
        running = true;
        return true;
    }

    static synchronized void release() {
        running = false;
    }

    @Override public void onCreate() {
        super.onCreate();
        // The foreground notification is what keeps the run alive at start-up (see the class note).
        startForeground(1, new Notification.Builder(this)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle(getString(R.string.gpsfix_notification_title))
                .setContentText(getString(R.string.gpsfix_notification_text)).build());
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        boolean boot = intent != null && intent.getBooleanExtra(EXTRA_BOOT, false);
        if (!claim()) return START_STICKY;
        worker = new Thread(() -> {
            try {
                GpsRepair.check(new GpsShell(), GpsShell.SLEEP, s -> note(this, s), boot);
            } finally {
                release();
                stopSelf();
            }
        }, "gps-fix");
        worker.start();
        return START_STICKY;
    }

    @Override public void onDestroy() {
        if (worker != null) worker.interrupt();
        release();
        super.onDestroy();
    }

    /** A result note, as the GPS Fix app wrote it: the log, and the last one in preferences. */
    static void note(Context c, String s) {
        Log.i("GpsFix", s);
        Prefs.get(c, "log").edit().putString("last",
                new SimpleDateFormat("d MMM HH:mm:ss", Locale.ENGLISH).format(new Date()) + "\n" + s).commit();
    }

    @Override public IBinder onBind(Intent intent) {
        return null;
    }
}
