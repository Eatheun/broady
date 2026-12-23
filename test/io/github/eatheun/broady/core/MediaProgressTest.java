package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Progress computed from a cached PlaybackState: position plus elapsed time at the playback speed. */
public class MediaProgressTest {

    @Test public void advancesAtOneTimesWhilePlaying() {
        assertEquals(70_000, MediaProgress.positionAt(60_000, 1_000, 1f, 11_000, true, 240_000));
    }

    @Test public void advancesAtThePlaybackSpeed() {
        assertEquals(80_000, MediaProgress.positionAt(60_000, 1_000, 2f, 11_000, true, 240_000));
        assertEquals(65_000, MediaProgress.positionAt(60_000, 1_000, 0.5f, 11_000, true, 240_000));
    }

    @Test public void holdsTheReportedPositionWhenPaused() {
        // Pause and resume: the state reports the paused position, and no speed moves it.
        assertEquals(60_000, MediaProgress.positionAt(60_000, 1_000, 1f, 11_000, false, 240_000));
    }

    @Test public void holdsTheReportedPositionWhenBuffering() {
        assertFalse(MediaProgress.isPlaying(0));
        assertTrue(MediaProgress.isPlaying(MediaProgress.STATE_PLAYING));
        assertTrue(MediaProgress.isPlaying(MediaProgress.STATE_BUFFERING));
        // Buffering is shown as playing, but the position is not extrapolated: it has no speed.
        assertEquals(60_000, MediaProgress.positionAt(60_000, 1_000, 1f, 11_000, false, 240_000));
    }

    @Test public void seekStartsFromTheNewReportedPosition() {
        assertEquals(150_000, MediaProgress.positionAt(140_000, 5_000, 1f, 15_000, true, 240_000));
    }

    @Test public void aReportFromTheFutureDoesNotRewind() {
        assertEquals(60_000, MediaProgress.positionAt(60_000, 11_000, 1f, 1_000, true, 240_000));
    }

    @Test public void noReportTimeOrNoSpeedMeansNoExtrapolation() {
        assertEquals(60_000, MediaProgress.positionAt(60_000, 0, 1f, 11_000, true, 240_000));
        assertEquals(60_000, MediaProgress.positionAt(60_000, 1_000, 0f, 11_000, true, 240_000));
        assertEquals(60_000, MediaProgress.positionAt(60_000, 1_000, -1f, 11_000, true, 240_000));
        assertEquals(60_000, MediaProgress.positionAt(60_000, 1_000, Float.NaN, 11_000, true, 240_000));
    }

    @Test public void clampsToTheDurationAndToZero() {
        assertEquals(240_000, MediaProgress.positionAt(230_000, 1_000, 1f, 11_000, true, 240_000));
        assertEquals(0, MediaProgress.positionAt(-5_000, 11_000, 1f, 1_000, true, 240_000));
        // No duration known: no upper clamp.
        assertEquals(250_000, MediaProgress.positionAt(230_000, 1_000, 1f, 21_000, true, 0));
    }
}
