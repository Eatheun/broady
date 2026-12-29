package net.osmand;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Icon;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.view.KeyEvent;

/**
 * One step at a time of what players and navigation apps do, for ci/screenshots.sh: the {@code do} extra names the
 * step. Two players share this one app, and neither moves its position, so nothing on Home changes between two steps.
 */
public final class Signals extends BroadcastReceiver {
    private static final String TURN = "Turn at Example Street";
    private static final String TRIP = "Arrive 10:42 PM - 1 hr 12 min - 128.4 km - via Example Highway";
    private static final String STREET = "Turn right onto Example Street";
    private static final String SCRIPTS = "\u0627\u0646\u0639\u0637\u0641 \u064a\u0645\u064a\u0646\u0627 \u4e2d\u6587 Example Street";
    private static final String CHINESE = "\u53f3\u8f6c\u8fdb\u5165\u4eba\u6c11\u8def";
    private static MediaSession first, second;

    @Override public void onReceive(Context context, Intent i) {
        Context c = context.getApplicationContext();
        if (first == null) {
            first = player(c, "First Song", "First Artist");
            second = player(c, "Second Song", "Second Artist");
        }
        switch (i.getStringExtra("do")) {
            case "first-plays": state(first, PlaybackState.STATE_PLAYING); break;
            case "first-pauses": state(first, PlaybackState.STATE_PAUSED); break;
            case "second-plays": state(second, PlaybackState.STATE_PLAYING); break;
            case "second-pauses": state(second, PlaybackState.STATE_PAUSED); break;
            case "first-skips": state(first, PlaybackState.STATE_SKIPPING_TO_NEXT); break;
            case "first-blank": track(first, " ", " "); break;
            // As an app that mirrors a phone: an open session that names neither a state nor a track, and handles media
            // buttons only.
            case "first-stateless": stateless(first); break;
            case "turn-right": post(c, turn(c).setLargeIcon(arrow(true))); break;
            case "turn-left": post(c, turn(c).setLargeIcon(arrow(false))); break;
            // Two icons Android draws rather than keeps as a picture.
            case "turn-drawn": post(c, turn(c).setLargeIcon(Icon.createWithResource(c, android.R.drawable.btn_star))); break;
            case "turn-drawn-other": post(c, turn(c).setLargeIcon(Icon.createWithResource(c, android.R.drawable.btn_radio))); break;
            // An arrow on a solid background, in two colours.
            case "turn-solid": post(c, turn(c).setLargeIcon(solid(0xFFC62828))); break;
            case "turn-solid-other": post(c, turn(c).setLargeIcon(solid(0xFF2E7D32))); break;
            // No distance, a distance that is a text of its own, and scripts with tall letters.
            case "turn-street": post(c, turn(c).setContentTitle(STREET).setContentText(null).setLargeIcon(arrow(true))); break;
            case "turn-in": post(c, turn(c).setContentTitle(STREET).setContentText("in 300 m").setLargeIcon(arrow(true))); break;
            case "turn-scripts": post(c, turn(c).setContentText(SCRIPTS).setLargeIcon(arrow(true))); break;
            // The distance below the instruction and no navigation label: only the unit tells that it is a turn.
            case "turn-chinese": post(c, turn(c).setContentTitle(CHINESE).setContentText("300 \u7c73")
                    .setCategory(Notification.CATEGORY_SERVICE).setLargeIcon(arrow(true))); break;
            case "download": post(c, note(c).setContentTitle("Downloading Example Region").setContentText("12 of 80 MB")
                    .setProgress(80, 12, false)); break;
            case "running": post(c, note(c).setContentTitle("Example Maps is running")
                    .setCategory(Notification.CATEGORY_SERVICE)); break;
            // As OsmAnd records a trip: no category, no bar and no text.
            case "recording": post(c, note(c).setContentTitle("Trip \u2022 0:12:30 \u2022 8.4 km")); break;
            default: throw new IllegalArgumentException("no such step");
        }
    }

    private static MediaSession player(Context c, String title, String artist) {
        MediaSession s = new MediaSession(c, title);
        track(s, title, artist);
        state(s, PlaybackState.STATE_PAUSED);
        s.setActive(true);
        return s;
    }

    /** It names a state only once the play-pause key went down and up: then it plays. */
    private static void stateless(MediaSession s) {
        s.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS);
        s.setCallback(new MediaSession.Callback() {
            private boolean down;

            @Override public boolean onMediaButtonEvent(Intent i) {
                KeyEvent e = i.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
                if (e == null || e.getKeyCode() != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) return false;
                if (e.getAction() == KeyEvent.ACTION_DOWN) down = true;
                else if (down) state(s, PlaybackState.STATE_PLAYING);
                return true;
            }
        });
        s.setMetadata(null);
        s.setPlaybackState(null);
    }

    private static void track(MediaSession s, String title, String artist) {
        s.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, 240_000).build());
    }

    private static void state(MediaSession s, int state) {
        s.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY_PAUSE
                | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .setState(state, 60_000, 0f, SystemClock.elapsedRealtime()).build());
    }

    private static Notification.Builder note(Context c) {
        return new Notification.Builder(c, "signals").setSmallIcon(android.R.drawable.ic_menu_directions).setOngoing(true);
    }

    private static Notification.Builder turn(Context c) {
        return note(c).setContentTitle("300 m").setContentText(TURN).setSubText(TRIP)
                .setCategory(Notification.CATEGORY_NAVIGATION);
    }

    private static void post(Context c, Notification.Builder b) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("signals", "Signals", NotificationManager.IMPORTANCE_LOW));
        nm.notify(2, b.build());
    }

    private static Bitmap solid(int color) {
        Bitmap b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(color);
        c.drawBitmap(arrow(true), 0, 0, null);
        return b;
    }

    /** A plain arrow to the right or to the left on a clear background, as navigation apps send. */
    private static Bitmap arrow(boolean right) {
        Bitmap b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (!right) c.scale(-1, 1, 64, 64);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeWidth(16);
        c.drawLine(24, 112, 24, 48, p);
        c.drawLine(16, 48, 104, 48, p);
        c.drawLine(104, 48, 72, 16, p);
        c.drawLine(104, 48, 72, 80, p);
        return b;
    }
}
