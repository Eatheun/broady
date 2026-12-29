package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Progress computed from a cached PlaybackState: position plus elapsed time at the playback speed. */
public class MediaProgressTest {
    // The values Android publishes for PlaybackState: STATE_NONE, STATE_PAUSED, STATE_PLAYING, STATE_FAST_FORWARDING,
    // STATE_REWINDING and STATE_BUFFERING.
    private static final int NONE = 0, PAUSED = 2, PLAYING = 3, FAST_FORWARDING = 4, REWINDING = 5, BUFFERING = 6;

    @Test public void advancesAtOneTimesWhilePlaying() {
        assertEquals(70_000, MediaProgress.positionAt(60_000, 1_000, 1f, 11_000, PLAYING, 240_000));
    }

    @Test public void advancesAtThePlaybackSpeed() {
        assertEquals(80_000, MediaProgress.positionAt(60_000, 1_000, 2f, 11_000, PLAYING, 240_000));
        assertEquals(65_000, MediaProgress.positionAt(60_000, 1_000, 0.5f, 11_000, PLAYING, 240_000));
    }

    @Test public void movesWithTheSpeedWhileFastForwardingAndRewinding() {
        // Android 10 reports a phone's fast-forward over Bluetooth at speed 3 and its rewind at speed -3.
        assertEquals(90_000, MediaProgress.positionAt(60_000, 1_000, 3f, 11_000, FAST_FORWARDING, 240_000));
        assertEquals(30_000, MediaProgress.positionAt(60_000, 1_000, -3f, 11_000, REWINDING, 240_000));
    }

    @Test public void holdsTheReportedPositionWhenPaused() {
        // Pause and resume: the state reports the paused position, and no speed moves it.
        assertEquals(60_000, MediaProgress.positionAt(60_000, 1_000, 1f, 11_000, PAUSED, 240_000));
    }

    @Test public void holdsTheReportedPositionWhenBuffering() {
        assertEquals(60_000, MediaProgress.positionAt(60_000, 1_000, 1f, 11_000, BUFFERING, 240_000));
    }

    @Test public void playingAndBufferingAreShownAsPlaying() {
        assertTrue(MediaProgress.isPlaying(PLAYING));
        assertTrue(MediaProgress.isPlaying(BUFFERING));
        // Next passes through a skipping state before the new track plays: the card must not flash "Paused".
        for (int skipping = 9; skipping <= 11; skipping++) assertTrue(MediaProgress.isPlaying(skipping));
        assertTrue(MediaProgress.isPlaying(FAST_FORWARDING));
        assertTrue(MediaProgress.isPlaying(REWINDING));
        assertFalse(MediaProgress.isPlaying(1));
        assertFalse(MediaProgress.isPlaying(7));
        assertFalse(MediaProgress.isPlaying(8));
        assertFalse(MediaProgress.isPlaying(PAUSED));
        assertFalse(MediaProgress.isPlaying(NONE));
    }

    @Test public void onlyThePausedStateIsShownAsPaused() {
        // None, stopped, error and connecting are not playing, but none of them says that it is paused.
        for (int state = NONE; state <= 11; state++) assertEquals("state " + state, state == PAUSED, MediaProgress.isPaused(state));
    }

    @Test public void aLongTrackIsToldInHours() {
        assertEquals("0:00", MediaProgress.time(0));
        assertEquals("0:00", MediaProgress.time(-5_000));
        assertEquals("4:05", MediaProgress.time(245_999));
        assertEquals("59:59", MediaProgress.time(3_599_999));
        assertEquals("1:00:00", MediaProgress.time(3_600_000));
        assertEquals("1:04:05", MediaProgress.time(3_845_000));
        assertEquals("10:00:00", MediaProgress.time(36_000_000));
    }

    @Test public void seekStartsFromTheNewReportedPosition() {
        assertEquals(150_000, MediaProgress.positionAt(140_000, 5_000, 1f, 15_000, PLAYING, 240_000));
    }

    @Test public void aReportFromTheFutureDoesNotRewind() {
        assertEquals(60_000, MediaProgress.positionAt(60_000, 11_000, 1f, 1_000, PLAYING, 240_000));
    }

    @Test public void noReportTimeOrNoSpeedMeansNoExtrapolation() {
        assertEquals(60_000, MediaProgress.positionAt(60_000, 0, 1f, 11_000, PLAYING, 240_000));
        assertEquals(60_000, MediaProgress.positionAt(60_000, 1_000, 0f, 11_000, PLAYING, 240_000));
        assertEquals(60_000, MediaProgress.positionAt(60_000, 1_000, Float.NaN, 11_000, PLAYING, 240_000));
    }

    @Test public void clampsToTheDurationAndToZero() {
        assertEquals(240_000, MediaProgress.positionAt(230_000, 1_000, 1f, 11_000, PLAYING, 240_000));
        assertEquals(240_000, MediaProgress.positionAt(230_000, 1_000, 3f, 11_000, FAST_FORWARDING, 240_000));
        assertEquals(0, MediaProgress.positionAt(20_000, 1_000, -3f, 11_000, REWINDING, 240_000));
        assertEquals(0, MediaProgress.positionAt(-5_000, 11_000, 1f, 1_000, PLAYING, 240_000));
        // No duration known: no upper clamp.
        assertEquals(250_000, MediaProgress.positionAt(230_000, 1_000, 1f, 21_000, PLAYING, 0));
    }
}
