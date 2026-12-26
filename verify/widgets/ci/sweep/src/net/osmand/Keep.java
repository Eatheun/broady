package net.osmand;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

/** Keeps the stand-in's process up, so its media sessions and its made-up position stay. */
public final class Keep extends Service {
    @Override public int onStartCommand(Intent i, int flags, int id) {
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("keep", "Keep", NotificationManager.IMPORTANCE_LOW));
        startForeground(99, new Notification.Builder(this, "keep").setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Running").build());
        return START_STICKY;
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
