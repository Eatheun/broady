package io.github.eatheun.broady.core;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.github.eatheun.broady.NotifListener;

/**
 * The media session that is currently active (Spotify, YouTube Music, radio, ...) for the player card and the mini player.
 * The session list of other apps can only be read when NotifListener has notification access.
 */
public final class Media implements MediaSessionManager.OnActiveSessionsChangedListener {
    public interface Listener {
        public void onMediaChanged();
    }

    /** The setting that names the listeners with notification access; {@code Settings.Secure} hides its name. */
    private static final String ACCESS = "enabled_notification_listeners";

    private static Media instance;

    private final Context ctx;
    private final ComponentName listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Listener> listeners = new ArrayList<>();
    private MediaController cur;
    private boolean watching, following;
    /** Notification access given or taken away, whichever of it and NotifListener's connection changes first. */
    private final ContentObserver access = new ContentObserver(main) {
        @Override public void onChange(boolean self) {
            start();
            // The cards of the route ask for the access too, and without a route there is no other news for them.
            Nav.changed();
        }
    };
    private String last;
    // The last metadata and state the session reported, fetched each time a session is picked (on
    // start() and on a session list change) and kept up by its callbacks. Cards read these instead
    // of calling the session for every title, artist, art, duration and position, which was a
    // binder round trip into system_server for each one, several times per second while the
    // progress tick ran.
    private volatile MediaMetadata cachedMeta;
    private volatile PlaybackState cachedState;

    /**
     * The listed sessions, the current one among them. Android tells of a session that comes or goes, not of one that
     * starts to play, so each is listened to.
     */
    private final List<Session> sessions = new ArrayList<>();

    private final class Session extends MediaController.Callback {
        final MediaController controller;
        private boolean played;

        Session(MediaController c) {
            controller = c;
        }

        @Override public void onPlaybackStateChanged(PlaybackState state) {
            boolean plays = isPlaying(state), began = plays && !played;
            played = plays;
            if (controller != cur) {
                if (began) start();
                return;
            }
            cachedState = state;
            // This one stopped: perhaps another app is playing.
            if (plays) changed();
            else start();
        }

        @Override public void onMetadataChanged(MediaMetadata metadata) {
            if (controller != cur) return;
            cachedMeta = metadata;
            changed();
        }

        @Override public void onSessionDestroyed() {
            controller.unregisterCallback(this);
            sessions.remove(this);
            if (controller != cur) return;
            setCur(null);
            start();
        }
    }

    public static Media get(Context c) {
        if (instance == null) instance = new Media(c.getApplicationContext());
        return instance;
    }

    private Media(Context c) {
        ctx = c;
        listener = new ComponentName(c, NotifListener.class);
    }

    public static boolean allowed(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), ACCESS);
        if (s == null) return false;
        ComponentName cn = new ComponentName(c, NotifListener.class);
        return s.contains(cn.flattenToString()) || s.contains(cn.flattenToShortString());
    }

    /** Open Android's page for notification access when Broady has none: what a tap on a card that needs it does then. */
    public static boolean askAccess(Context c) {
        if (allowed(c)) return false;
        Env.start(c, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        return true;
    }

    public void add(Listener l) {
        listeners.add(l);
    }

    public void remove(Listener l) {
        listeners.remove(l);
    }

    /**
     * Start watching the sessions (safe to call repeatedly, for example on every onResume), or stop when notification
     * access is gone: Android then drops the listener by itself, and one must be added again once access is back.
     */
    public void start() {
        MediaSessionManager msm = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
        if (msm == null) return;
        if (!following) {
            following = true;
            ctx.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(ACCESS), false, access);
        }
        if (!allowed(ctx)) {
            stop();
            return;
        }
        try {
            if (!watching) {
                msm.addOnActiveSessionsChangedListener(this, listener, main);
                watching = true;
            }
            onActiveSessionsChanged(msm.getActiveSessions(listener));
        } catch (SecurityException e) {
            stop();
        }
    }

    /** Stop watching: {@link #start} adds the listener anew, as Android has dropped it when access was taken away. */
    public void stop() {
        MediaSessionManager msm = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
        if (msm != null) msm.removeOnActiveSessionsChangedListener(this);
        watching = false;
        onActiveSessionsChanged(null);
    }

    @Override public void onActiveSessionsChanged(List<MediaController> list) {
        List<MediaController> now = list != null ? list : new ArrayList<>();
        for (Session s : new ArrayList<>(sessions)) {
            if (find(now, s.controller) != null) continue;
            s.controller.unregisterCallback(s);
            sessions.remove(s);
        }
        MediaController pick = null;
        for (MediaController m : now) {
            boolean listed = false;
            for (Session s : sessions) listed |= same(s.controller, m);
            if (!listed) {
                Session s = new Session(m);
                sessions.add(s);
                m.registerCallback(s, main);
            }
            if (pick == null && isPlaying(m)) pick = m;
        }
        if (pick == null && cur != null) pick = find(now, cur);
        if (pick == null && !now.isEmpty()) pick = now.get(0);
        setCur(pick);
    }

    private static boolean same(MediaController a, MediaController b) {
        return a.getSessionToken().equals(b.getSessionToken());
    }

    /** The one of {@code list} for the same session as {@code m}, or null. */
    private static MediaController find(List<MediaController> list, MediaController m) {
        for (MediaController c : list) if (same(c, m)) return c;
        return null;
    }

    /** Show the session of {@code m}, which is one of {@link #sessions}, or none. */
    private void setCur(MediaController m) {
        MediaController next = null;
        if (m != null) for (Session s : sessions) if (same(s.controller, m)) next = s.controller;
        if (next != cur) {
            cur = next;
            cachedMeta = null;
            cachedState = null;
        }
        refreshCache();
        changed();
    }

    /** One fetch of each from the current session, so the callbacks own them from here on. */
    private void refreshCache() {
        if (cur == null) return;
        cachedMeta = cur.getMetadata();
        cachedState = cur.getPlaybackState();
    }

    private void changed() {
        if (playing() && cur != null) remember(cur.getPackageName());
        for (Listener l : new ArrayList<>(listeners)) l.onMediaChanged();
    }

    /** Remember the app that last played, as long as it can be opened from the launcher (not a Bluetooth service and so on). */
    private void remember(String pkg) {
        if (pkg == null || pkg.equals(lastPkg(ctx)) || !Apps.get(ctx).opens(pkg)) return;
        last = pkg;
        Prefs.get(ctx, "media").edit().putString("last", pkg).apply();
    }

    private static String lastPkg(Context c) {
        Media m = get(c);
        if (m.last == null) m.last = Prefs.get(c, "media").getString("last", "");
        return m.last;
    }

    /**
     * The player for the player's buttons, its card, and the Music button when there is no session: the app that last
     * played music, then a popular player, then an app labelled "music" (the head unit's built-in player).
     */
    public static Apps.App player(Context c) {
        Apps a = Apps.get(c);
        Apps.App p = a.find(lastPkg(c));
        if (p == null) p = a.find(Apps.MUSIC);
        if (p == null) p = a.findLabel("musik", "music");
        return p;
    }

    public static boolean openPlayer(Context c) {
        Apps.App p = player(c);
        return p != null && Apps.get(c).launch(c, p);
    }

    public boolean has() {
        return cur != null;
    }

    public String pkg() {
        return cur == null ? null : cur.getPackageName();
    }

    private MediaMetadata meta() {
        return cachedMeta;
    }

    public String title() {
        return first(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
    }

    public String artist() {
        return first(MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,
                MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_ALBUM);
    }

    private String first(String... keys) {
        MediaMetadata m = meta();
        if (m == null) return null;
        for (String k : keys) {
            CharSequence v = m.getText(k);
            if (NotifText.shown(v)) return v.toString();
        }
        return null;
    }

    public Bitmap art() {
        MediaMetadata m = cachedMeta;
        if (m == null) return null;
        String[] keys = {MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON};
        for (String k : keys) {
            Bitmap b = m.getBitmap(k);
            if (b != null) return b;
        }
        return null;
    }

    public long duration() {
        MediaMetadata m = cachedMeta;
        return m == null ? 0 : Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION));
    }

    /** The position now, computed from the cached state's last reported position and speed. */
    public long position() {
        PlaybackState s = cachedState;
        if (s == null) return 0;
        return MediaProgress.positionAt(s.getPosition(), s.getLastPositionUpdateTime(), s.getPlaybackSpeed(),
                SystemClock.elapsedRealtime(), s.getState(), duration());
    }

    public boolean playing() {
        return isPlaying(cachedState);
    }

    /** Whether the player says that it is paused; one that names no state is neither playing nor paused. */
    public boolean paused() {
        return MediaProgress.isPaused(state());
    }

    private int state() {
        return cachedState == null ? MediaProgress.STATE_NONE : cachedState.getState();
    }

    private static boolean isPlaying(PlaybackState s) {
        return s != null && MediaProgress.isPlaying(s.getState());
    }

    /** For picking among the listed sessions only; the current session is read from the cache. */
    private static boolean isPlaying(MediaController m) {
        return m != null && isPlaying(m.getPlaybackState());
    }

    /**
     * Press a media button for the current session when it handles nothing else, or return false. It goes to that
     * session, as a key for the whole device could reach another app.
     */
    private boolean key(int code) {
        if (!MediaKeys.only(cur.getFlags())) return false;
        long now = SystemClock.uptimeMillis();
        cur.dispatchMediaButtonEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0));
        cur.dispatchMediaButtonEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0));
        return true;
    }

    public void playPause() {
        if (cur == null || key(MediaKeys.playPause(state()))) return;
        if (playing()) cur.getTransportControls().pause();
        else cur.getTransportControls().play();
    }

    public void next() {
        if (cur != null && !key(MediaKeys.NEXT)) cur.getTransportControls().skipToNext();
    }

    public void prev() {
        if (cur != null && !key(MediaKeys.PREVIOUS)) cur.getTransportControls().skipToPrevious();
    }

    /** The playing app's own "like" action (for example Save to Liked Songs in Spotify), when it has one. */
    public PlaybackState.CustomAction likeAction() {
        PlaybackState s = cachedState;
        if (s == null) return null;
        for (PlaybackState.CustomAction a : s.getCustomActions()) {
            String n = (a.getAction() + " " + a.getName()).toLowerCase(Locale.ROOT);
            if (n.contains("dislike") || n.contains("thumbs_down") || n.contains("thumb_down")) continue;
            if (n.contains("like") || n.contains("favorite") || n.contains("favourite") || n.contains("heart")
                    || n.contains("love") || n.contains("suka") || n.contains("thumb")) return a;
        }
        return null;
    }

    public void like() {
        PlaybackState.CustomAction a = likeAction();
        if (a != null) cur.getTransportControls().sendCustomAction(a, null);
    }
}
