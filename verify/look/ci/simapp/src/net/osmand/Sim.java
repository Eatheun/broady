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
    private Bitmap turn;
    private String dist = "300 m", road = "Turn right onto Example Street", trip = "12 min · 8.4 km · ETA 09:12";
    private String song = "Long Drive Home", by = "Test Artist";
    private boolean still;

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i != null && i.hasExtra("dist")) {
            still = true;
            dist = i.getStringExtra("dist").replace('_', ' ');
            road = i.getStringExtra("road").replace('_', ' ');
            trip = i.getStringExtra("trip").replace('_', ' ');
            song = i.getStringExtra("song").replace('_', ' ');
            by = i.getStringExtra("by").replace('_', ' ');
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("nav", "Nav", NotificationManager.IMPORTANCE_LOW));
        turn = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        Canvas tc = new Canvas(turn);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(Color.WHITE);
        tp.setStyle(Paint.Style.STROKE);
        tp.setStrokeWidth(14);
        android.graphics.Path path = new android.graphics.Path();
        path.moveTo(40, 112);
        path.lineTo(40, 52);
        path.lineTo(100, 52);
        path.moveTo(76, 26);
        path.lineTo(102, 52);
        path.lineTo(76, 78);
        tc.drawPath(path, tp);
        startForeground(1, note(500));
        startMedia();
        if (!still) h.post(tick);
        return START_STICKY;
    }

    private Notification note(int metres) {
        return new Notification.Builder(this, "nav").setSmallIcon(android.R.drawable.ic_menu_directions)
                .setContentTitle(still ? dist : metres + " m").setContentText(road)
                .setSubText(trip).setLargeIcon(turn).setOngoing(true)
                .setCategory(Notification.CATEGORY_NAVIGATION).build();
    }

    private void startMedia() {
        session = new MediaSession(this, "sim");
        Bitmap art = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(art);
        Paint p = new Paint();
        for (int y = 0; y < 1000; y += 10) { p.setColor(Color.HSVToColor(new float[] {y * 0.36f, 0.6f, 0.9f})); c.drawRect(0, y, 1000, y + 10, p); }
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, song)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, by).putLong(MediaMetadata.METADATA_KEY_DURATION, 240_000)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art).build());
        session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY_PAUSE
                | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .addCustomAction("like", "Like", android.R.drawable.btn_star)
                .setState(PlaybackState.STATE_PLAYING, 0, 1f, SystemClock.elapsedRealtime()).build());
        session.setActive(true);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            n++;
            getSystemService(NotificationManager.class).notify(1, note(Math.max(10, 500 - (n * 10) % 500)));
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
