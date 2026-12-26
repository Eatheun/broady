package net.osmand;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

/**
 * The CI simulator for ci/perf.sh and ci/screenshots.sh: a playing media session with large album art and a like
 * button, and a navigation notification updated every second.
 */
public final class Sim extends Service {
    private MediaSession session;
    private final Handler h = new Handler(Looper.getMainLooper());
    private int n;
    private boolean nav, media, state;
    private Bitmap turn;

    @Override public int onStartCommand(Intent i, int flags, int id) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("nav", "Nav", NotificationManager.IMPORTANCE_LOW));
        turn = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        new Canvas(turn).drawColor(0xFF1A73E8);
        nav = i == null || i.getBooleanExtra("nav", false);
        media = i == null || i.getBooleanExtra("media", false);
        state = i != null && i.getBooleanExtra("state", false);
        if (nav) startForeground(1, note(500));
        else startForeground(1, new Notification.Builder(this, "nav").setSmallIcon(android.R.drawable.ic_menu_directions).build());
        if (media) startMedia();
        h.post(tick);
        return START_STICKY;
    }

    private Notification note(int metres) {
        return new Notification.Builder(this, "nav").setSmallIcon(android.R.drawable.ic_menu_directions)
                .setContentTitle(metres + " m").setContentText("Turn right onto Example Street")
                .setSubText("12 min · 8.4 km · ETA 09:12").setLargeIcon(turn).setOngoing(true)
                .setCategory(Notification.CATEGORY_NAVIGATION).build();
    }

    private void startMedia() {
        session = new MediaSession(this, "sim");
        Bitmap art = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(art);
        Paint p = new Paint();
        for (int y = 0; y < 1000; y += 10) { p.setColor(Color.HSVToColor(new float[] {y * 0.36f, 0.6f, 0.9f})); c.drawRect(0, y, 1000, y + 10, p); }
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, "Long Drive Home")
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "Test Artist").putLong(MediaMetadata.METADATA_KEY_DURATION, 240_000)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art).build());
        session.setPlaybackState(playing(0));
        session.setActive(true);
    }

    private PlaybackState playing(long at) {
        return new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY_PAUSE
                | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .addCustomAction("like", "Like", android.R.drawable.btn_star)
                .setState(PlaybackState.STATE_PLAYING, at, 1f, SystemClock.elapsedRealtime()).build();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            n++;
            if (nav) getSystemService(NotificationManager.class).notify(1, note(Math.max(10, 500 - (n * 10) % 500)));
            // As a Bluetooth phone or a player does that reports its position every second.
            if (media && state) session.setPlaybackState(playing(n * 1000L % 240_000));
            h.postDelayed(this, 1000);
        }
    };

    @Override public void onDestroy() {
        h.removeCallbacks(tick);
        if (session != null) session.release();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
