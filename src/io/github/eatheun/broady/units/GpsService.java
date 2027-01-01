package io.github.eatheun.broady.units;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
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

    /** The channel the foreground notification posts to on Android 8+, where a notification without one is dropped. */
    private static final String CHANNEL_ID = "gpsfix";

    /** One run at a time: a start-up run and a manual run must not repair over each other. */
    private static boolean running;
    private Thread worker;
    /** Whether this service instance holds the one run; only its worker may release it. */
    private boolean claimed;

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
    }

    private void goForeground() {
        // The foreground notification is what keeps the run alive at start-up (see the class note).
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            nm.createNotificationChannel(new NotificationChannel(CHANNEL_ID,
                    getString(R.string.gpsfix_notification_title), NotificationManager.IMPORTANCE_LOW));
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }
        startForeground(1, builder
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle(getString(R.string.gpsfix_notification_title))
                .setContentText(getString(R.string.gpsfix_notification_text)).build());
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        boolean boot = intent != null && intent.getBooleanExtra(EXTRA_BOOT, false);
        if (!claim()) {
            if (!claimed) stopSelf(startId);
            return START_REDELIVER_INTENT;
        }
        claimed = true;
        goForeground();
        worker = new Thread(() -> {
            try {
                GpsRepair.check(new GpsShell(), GpsShell.SLEEP, s -> note(this, s), boot);
            } finally {
                if (claimed) {
                    claimed = false;
                    release();
                }
                stopSelf(startId);
            }
        }, "gps-fix");
        worker.start();
        // Redeliver, as the GPS Fix app's setIntentRedelivery did: a restart after being killed must get
        // this intent back, boot extra included, or the start-up run would check only once.
        return START_REDELIVER_INTENT;
    }

    @Override public void onDestroy() {
        // Interrupt the worker and let its finally release the claim: releasing here would free a claim
        // held by a manual run, or by a start this instance never claimed.
        if (worker != null) worker.interrupt();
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
