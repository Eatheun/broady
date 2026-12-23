package io.github.eatheun.broady.core;

/**
 * Playback progress from a cached {@link android.media.session.PlaybackState}. Pure rules with no
 * Android so they can be tested; {@link Media} keeps the last state and metadata from the session
 * callbacks and calls these instead of fetching them again for every card.
 *
 * <p>While playing, the position is the position the state last reported plus the time since that
 * report at the state's playback speed, so a 1 s progress tick needs no session call. Paused,
 * buffering and every other state keep the reported position: the player has not moved it, and
 * buffering has no speed to extrapolate at.</p>
 */
public final class MediaProgress {
    /** {@code PlaybackState.STATE_PLAYING}. */
    public static final int STATE_PLAYING = 3;
    /** {@code PlaybackState.STATE_BUFFERING}. */
    public static final int STATE_BUFFERING = 6;

    private MediaProgress() { }

    /** True for the states a card shows as playing: playing, and buffering while it catches up. */
    public static boolean isPlaying(int state) {
        return state == STATE_PLAYING || state == STATE_BUFFERING;
    }

    /**
     * The position at {@code nowMs}, from the position {@code basePosition} the state reported at
     * {@code lastUpdateTime}. Only a playing state with a usable report time and a positive speed
     * moves forward; the result never goes below 0 and never past {@code durationMs} when a
     * duration is known.
     */
    public static long positionAt(long basePosition, long lastUpdateTime, float speed, long nowMs,
            int state, long durationMs) {
        long pos = basePosition;
        if (state == STATE_PLAYING && lastUpdateTime > 0 && speed > 0 && !Float.isNaN(speed)) {
            long elapsed = nowMs - lastUpdateTime;
            if (elapsed > 0) pos += (long) (elapsed * speed);
        }
        if (pos < 0) pos = 0;
        if (durationMs > 0 && pos > durationMs) pos = durationMs;
        return pos;
    }
}
