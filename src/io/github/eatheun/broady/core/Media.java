package io.github.eatheun.broady.core;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;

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

    private static Media instance;

    private final Context ctx;
    private final ComponentName listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Listener> listeners = new ArrayList<>();
    private MediaController cur;
    private boolean watching;
    private String last;
    // The last metadata and state the session reported, fetched once when the session is picked and
    // refreshed only by its callbacks. Cards read these instead of calling the session for every
    // title, artist, art, duration and position, which was a binder round trip into system_server
    // for each one, several times per second while the progress tick ran.
    private volatile MediaMetadata cachedMeta;
    private volatile PlaybackState cachedState;

    private final MediaController.Callback cb = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState state) {
            cachedState = state;
            // This one stopped: perhaps another app is playing.
            if (!playing()) start();
            changed();
        }

        @Override public void onMetadataChanged(MediaMetadata metadata) {
            cachedMeta = metadata;
            changed();
        }

        @Override public void onSessionDestroyed() {
            setCur(null);
            start();
        }
    };

    public static Media get(Context c) {
        if (instance == null) instance = new Media(c.getApplicationContext());
        return instance;
    }

    private Media(Context c) {
        ctx = c;
        listener = new ComponentName(c, NotifListener.class);
    }

    public static boolean allowed(Context c) {
        String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        if (s == null) return false;
        ComponentName cn = new ComponentName(c, NotifListener.class);
        return s.contains(cn.flattenToString()) || s.contains(cn.flattenToShortString());
    }

    public void add(Listener l) {
        listeners.add(l);
    }

    public void remove(Listener l) {
        listeners.remove(l);
    }

    /** Start watching the sessions (safe to call repeatedly, for example on every onResume). */
    public void start() {
        if (!allowed(ctx)) {
            setCur(null);
            return;
        }
        MediaSessionManager msm = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
        if (msm == null) return;
        try {
            if (!watching) {
                msm.addOnActiveSessionsChangedListener(this, listener, main);
                watching = true;
            }
            onActiveSessionsChanged(msm.getActiveSessions(listener));
        } catch (SecurityException e) {
            watching = false;
            setCur(null);
        }
    }

    @Override public void onActiveSessionsChanged(List<MediaController> list) {
        MediaController pick = null;
        if (list != null) {
            for (MediaController m : list) {
                if (isPlaying(m)) {
                    pick = m;
                    break;
                }
            }
            if (pick == null && cur != null) {
                for (MediaController m : list) {
                    if (m.getSessionToken().equals(cur.getSessionToken())) {
                        pick = m;
                        break;
                    }
                }
            }
            if (pick == null && !list.isEmpty()) pick = list.get(0);
        }
        setCur(pick);
    }

    private void setCur(MediaController m) {
        if (cur != null && m != null && cur.getSessionToken().equals(m.getSessionToken())) {
            refreshCache();
            changed();
            return;
        }
        if (cur != null) cur.unregisterCallback(cb);
        cur = m;
        cachedMeta = null;
        cachedState = null;
        if (cur != null) {
            cur.registerCallback(cb, main);
            refreshCache();
        }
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
        if (pkg == null || pkg.equals(lastPkg(ctx)) || Apps.get(ctx).find(pkg) == null) return;
        last = pkg;
        Prefs.get(ctx, "media").edit().putString("last", pkg).apply();
    }

    private static String lastPkg(Context c) {
        Media m = get(c);
        if (m.last == null) m.last = Prefs.get(c, "media").getString("last", "");
        return m.last;
    }

    /**
     * The player for the play button, the player card, and the Music button when there is no session: the app that last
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
            if (!TextUtils.isEmpty(v)) return v.toString();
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
                SystemClock.elapsedRealtime(), s.getState() == PlaybackState.STATE_PLAYING, duration());
    }

    public boolean playing() {
        return isPlaying(cachedState);
    }

    private static boolean isPlaying(PlaybackState s) {
        return s != null && MediaProgress.isPlaying(s.getState());
    }

    /** For picking among the sessions on a list change only; the current session is read from the cache. */
    private static boolean isPlaying(MediaController m) {
        return m != null && isPlaying(m.getPlaybackState());
    }

    public void playPause() {
        if (cur == null) return;
        if (playing()) cur.getTransportControls().pause();
        else cur.getTransportControls().play();
    }

    public void next() {
        if (cur != null) cur.getTransportControls().skipToNext();
    }

    public void prev() {
        if (cur != null) cur.getTransportControls().skipToPrevious();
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
