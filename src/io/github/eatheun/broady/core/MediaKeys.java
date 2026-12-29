package io.github.eatheun.broady.core;

/**
 * How a session is told to play, pause or skip. Pure rules with no Android so they can be tested; {@link Media} sends
 * what they choose.
 */
public final class MediaKeys {
    /** {@code MediaSession.FLAG_HANDLES_MEDIA_BUTTONS} and {@code FLAG_HANDLES_TRANSPORT_CONTROLS}. */
    private static final long BUTTONS = 1, CONTROLS = 2;
    /** {@code KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE}, {@code _NEXT}, {@code _PREVIOUS}, {@code _PLAY} and {@code _PAUSE}. */
    public static final int PLAY_PAUSE = 85, NEXT = 87, PREVIOUS = 88, PLAY = 126, PAUSE = 127;

    private MediaKeys() { }

    /**
     * Whether a session with these flags gets the press of a media button. Only one that says it handles those and not
     * the transport controls does: a newer app may set no flag at all, and handles both.
     */
    public static boolean only(long flags) {
        return (flags & BUTTONS) != 0 && (flags & CONTROLS) == 0;
    }

    /** The key for the play button in a playback state; with none known, the player has to tell which of both it is. */
    public static int playPause(int state) {
        return MediaProgress.isPlaying(state) ? PAUSE : state == MediaProgress.STATE_NONE ? PLAY_PAUSE : PLAY;
    }
}
