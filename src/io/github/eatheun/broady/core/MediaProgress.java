package io.github.eatheun.broady.core;

/**
 * Playback progress from a cached {@link android.media.session.PlaybackState}. Pure rules with no
 * Android so they can be tested; {@link Media} keeps the last state and metadata from the session
 * callbacks and calls these instead of fetching them again for every card.
 *
 * <p>While playing, fast-forwarding or rewinding, the position is the position the state last
 * reported plus the time since that report at the state's playback speed, which is negative when
 * rewinding, so a 1 s progress tick needs no session call. Android applies the same rule when a
 * session is asked for its state, but not to the state it hands the callbacks. Paused, buffering
 * and every other state keep the reported position.</p>
 */
public final class MediaProgress {
    /** {@code PlaybackState.STATE_PLAYING}. */
    public static final int STATE_PLAYING = 3;
    /** {@code PlaybackState.STATE_FAST_FORWARDING}. */
    public static final int STATE_FAST_FORWARDING = 4;
    /** {@code PlaybackState.STATE_REWINDING}. */
    public static final int STATE_REWINDING = 5;
    /** {@code PlaybackState.STATE_BUFFERING}. */
    public static final int STATE_BUFFERING = 6;

    /** {@code PlaybackState.STATE_SKIPPING_TO_PREVIOUS}, {@code _NEXT} and {@code _QUEUE_ITEM}: 9, 10 and 11. */
    public static final int STATE_SKIPPING_FIRST = 9, STATE_SKIPPING_LAST = 11;

    private MediaProgress() { }

    /**
     * True for the states a card shows as playing: playing, winding forward or back, buffering while it catches up, and
     * skipping to another track, which lasts a moment and must not flash the play button.
     */
    public static boolean isPlaying(int state) {
        return state >= STATE_PLAYING && state <= STATE_BUFFERING
                || state >= STATE_SKIPPING_FIRST && state <= STATE_SKIPPING_LAST;
    }

    /**
     * The position at {@code nowMs}, from the position {@code basePosition} the state reported at
     * {@code lastUpdateTime}. Only a playing, fast-forwarding or rewinding state with a usable
     * report time moves, at its speed and in its direction; the result never goes below 0 and never
     * past {@code durationMs} when a duration is known.
     */
    public static long positionAt(long basePosition, long lastUpdateTime, float speed, long nowMs,
            int state, long durationMs) {
        long pos = basePosition;
        boolean moving = state == STATE_PLAYING || state == STATE_FAST_FORWARDING || state == STATE_REWINDING;
        if (moving && lastUpdateTime > 0) {
            long elapsed = nowMs - lastUpdateTime;
            if (elapsed > 0) pos += (long) (elapsed * speed);
        }
        if (pos < 0) pos = 0;
        if (durationMs > 0 && pos > durationMs) pos = durationMs;
        return pos;
    }
}
