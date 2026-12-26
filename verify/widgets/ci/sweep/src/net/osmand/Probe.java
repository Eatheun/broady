package net.osmand;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.location.Location;
import android.location.LocationManager;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.util.HashMap;
import java.util.Map;

/** Puts up any music, navigation or position state asked for by a broadcast, for the widgets sweep. */
public final class Probe extends BroadcastReceiver {
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static final Map<String, S> SESSIONS = new HashMap<>();
    private static Runnable fixes;

    private static final class S {
        MediaSession s;
        int state = PlaybackState.STATE_PLAYING, track = 1;
        long pos, lag;
        float speed = 1;
        boolean like;
        Bitmap art;
        Intent last;

        void state(int st) {
            PlaybackState.Builder b = new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY_PAUSE
                    | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                    .setState(st, pos, st == PlaybackState.STATE_PLAYING ? speed : 0, SystemClock.elapsedRealtime());
            if (like) b.addCustomAction("like", "Like", android.R.drawable.btn_star);
            state = st;
            s.setPlaybackState(b.build());
            Log.i("Probe", "state " + st);
        }

        void meta(String title, String artist, long dur) {
            MediaMetadata.Builder b = new MediaMetadata.Builder();
            if (title != null) b.putString(MediaMetadata.METADATA_KEY_TITLE, title);
            if (artist != null) b.putString(MediaMetadata.METADATA_KEY_ARTIST, artist);
            if (dur != Long.MIN_VALUE) b.putLong(MediaMetadata.METADATA_KEY_DURATION, dur);
            if (art != null) b.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, art);
            s.setMetadata(b.build());
        }

        /** As a player does: skipping, then buffering, then the new track plays. */
        void skip() {
            track++;
            state(PlaybackState.STATE_SKIPPING_TO_NEXT);
            H.postDelayed(() -> { pos = 0; state(PlaybackState.STATE_BUFFERING); meta("Track " + track, "Test Artist", 200_000); }, 250);
            H.postDelayed(() -> state(PlaybackState.STATE_PLAYING), 500);
        }
    }

    @Override public void onReceive(Context c, Intent i) {
        String op = i.getStringExtra("op");
        try {
            if ("nav".equals(op)) nav(c, i);
            else if ("navcancel".equals(op)) nm(c).cancel(i.getIntExtra("id", 1));
            else if ("media".equals(op)) media(c, i);
            else if ("release".equals(op)) release(i.getStringExtra("s"));
            else if ("skip".equals(op)) SESSIONS.get(name(i)).skip();
            else if ("fix".equals(op)) fix(c, i);
            else if ("fixoff".equals(op)) { if (fixes != null) H.removeCallbacks(fixes); fixes = null; }
            Log.i("Probe", "did " + op);
        } catch (RuntimeException e) {
            Log.e("Probe", "failed " + op, e);
        }
    }

    private static String name(Intent i) {
        String s = i.getStringExtra("s");
        return s == null ? "a" : s;
    }

    private static NotificationManager nm(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("nav", "Nav", NotificationManager.IMPORTANCE_LOW));
        return nm;
    }

    private static Notification note(Context c, Intent i, String title) {
        Notification.Builder b = new Notification.Builder(c, "nav").setSmallIcon(android.R.drawable.ic_menu_directions)
                .setOngoing(i.getBooleanExtra("ongoing", true));
        if (title != null) b.setContentTitle(title);
        if (i.hasExtra("text")) b.setContentText(i.getStringExtra("text"));
        if (i.hasExtra("sub")) b.setSubText(i.getStringExtra("sub"));
        String cat = i.hasExtra("cat") ? i.getStringExtra("cat") : Notification.CATEGORY_NAVIGATION;
        if (!"none".equals(cat)) b.setCategory(cat);
        Bitmap icon = arrow(i.hasExtra("icon") ? i.getStringExtra("icon") : "right");
        if (icon != null) b.setLargeIcon(icon);
        return b.build();
    }

    private static void nav(Context c, Intent i) {
        NotificationManager nm = nm(c);
        int id = i.getIntExtra("id", 1), n = i.getIntExtra("count", 1), every = i.getIntExtra("every", 1000);
        boolean count = i.getBooleanExtra("countdown", false);
        Context app = c.getApplicationContext();
        for (int k = 0; k < n; k++) {
            final int m = 900 - 10 * k;
            H.postDelayed(() -> nm.notify(id, note(app, i, count ? m + " m" : i.getStringExtra("title"))), (long) k * every);
        }
    }

    /** A turn arrow with a clear background, one on a solid square, or a photo-like picture. */
    private static Bitmap arrow(String kind) {
        if ("none".equals(kind)) return null;
        Bitmap b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (kind.startsWith("solid")) c.drawColor(0xFF0F9D58);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        if (kind.endsWith("left")) c.scale(-1, 1, 64, 64);
        Path a = new Path();
        a.moveTo(24, 116); a.lineTo(24, 48); a.lineTo(72, 48); a.lineTo(72, 20); a.lineTo(116, 60); a.lineTo(72, 100);
        a.lineTo(72, 72); a.lineTo(48, 72); a.lineTo(48, 116); a.close();
        c.drawPath(a, p);
        return b;
    }

    private static Bitmap art(String kind) {
        if (kind == null || "none".equals(kind)) return null;
        int w = 500, h = 500;
        if ("huge".equals(kind)) { w = 3000; h = 3000; }
        if ("wide".equals(kind)) { w = 1600; h = 200; }
        if ("tiny".equals(kind)) { w = 1; h = 1; }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        if ("clear".equals(kind)) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFFEE5A5A);
            new Canvas(b).drawCircle(w / 2f, h / 2f, w / 5f, p);
            return b;
        }
        Canvas c = new Canvas(b);
        Paint p = new Paint();
        int step = Math.max(1, h / 100);
        for (int y = 0; y < h; y += step) {
            p.setColor(Color.HSVToColor(new float[] {y * 360f / h, 0.6f, 0.9f}));
            c.drawRect(0, y, w, y + step, p);
        }
        return b;
    }

    private static void media(Context c, Intent i) {
        String name = name(i);
        S x = SESSIONS.get(name);
        if (x == null) {
            x = new S();
            x.s = new MediaSession(c.getApplicationContext(), "probe-" + name);
            final S me = x;
            x.s.setCallback(new MediaSession.Callback() {
                @Override public void onPlay() { Log.i("Probe", "asked play"); H.postDelayed(() -> me.state(PlaybackState.STATE_PLAYING), me.lag); }

                @Override public void onPause() { Log.i("Probe", "asked pause"); H.postDelayed(() -> me.state(PlaybackState.STATE_PAUSED), me.lag); }

                @Override public void onSkipToNext() { Log.i("Probe", "asked next"); me.skip(); }

                @Override public void onSkipToPrevious() { Log.i("Probe", "asked prev"); me.skip(); }

                @Override public void onCustomAction(String a, android.os.Bundle b) { Log.i("Probe", "asked " + a); }
            }, H);
            SESSIONS.put(name, x);
        }
        x.pos = i.getLongExtra("pos", 60_000);
        x.lag = i.getLongExtra("lag", 0);
        x.speed = i.getFloatExtra("speed", 1);
        x.like = i.getBooleanExtra("like", false);
        x.art = art(i.getStringExtra("art"));
        if (i.getBooleanExtra("nometa", false)) x.s.setMetadata(null);
        else if (!i.getBooleanExtra("keepmeta", false)) x.meta(i.getStringExtra("title"), i.getStringExtra("artist"), i.getLongExtra("dur", 240_000));
        x.state(i.getIntExtra("state", PlaybackState.STATE_PLAYING));
        if (i.getBooleanExtra("nostate", false)) x.s.setPlaybackState(null);
        x.s.setActive(i.getBooleanExtra("active", true));
    }

    private static void release(String only) {
        for (String n : new java.util.ArrayList<>(SESSIONS.keySet())) {
            if (only != null && !only.equals(n)) continue;
            SESSIONS.remove(n).s.release();
        }
    }

    private static void fix(Context c, Intent i) {
        final LocationManager lm = c.getSystemService(LocationManager.class);
        final String p = i.hasExtra("provider") ? i.getStringExtra("provider") : LocationManager.GPS_PROVIDER;
        try {
            lm.addTestProvider(p, false, false, false, false, true, true, true, 1, 1);
        } catch (IllegalArgumentException already) { }
        lm.setTestProviderEnabled(p, true);
        if (fixes != null) H.removeCallbacks(fixes);
        final float kmh = i.getFloatExtra("kmh", 0);
        final long end = SystemClock.elapsedRealtime() + i.getLongExtra("ms", 0);
        fixes = new Runnable() {
            int n;
            @Override public void run() {
                Location l = new Location(p);
                l.setLatitude(1.0 + n * 0.0002);
                l.setLongitude(20.0);
                l.setAccuracy(5);
                l.setTime(System.currentTimeMillis());
                l.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
                if (kmh >= 0) l.setSpeed(kmh / 3.6f);
                if (kmh > 0) { l.setBearing(0); n++; }
                lm.setTestProviderLocation(p, l);
                if (SystemClock.elapsedRealtime() < end) H.postDelayed(this, 1000);
                else Log.i("Probe", "last fix");
            }
        };
        fixes.run();
    }
}
