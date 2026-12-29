package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Which way a session is told what to do, and with which key. */
public class MediaKeysTest {
    @Test public void onlyASessionWithNothingButMediaButtonsGetsAKey() {
        assertTrue(MediaKeys.only(1));
        assertTrue("another flag beside it", MediaKeys.only(1 | 1 << 16));
        assertFalse("no flag", MediaKeys.only(0));
        assertFalse("transport controls", MediaKeys.only(2));
        assertFalse("both", MediaKeys.only(3));
    }

    @Test public void theKeyFollowsTheState() {
        assertEquals("playing", MediaKeys.PAUSE, MediaKeys.playPause(3));
        assertEquals("buffering", MediaKeys.PAUSE, MediaKeys.playPause(6));
        assertEquals("paused", MediaKeys.PLAY, MediaKeys.playPause(2));
        assertEquals("stopped", MediaKeys.PLAY, MediaKeys.playPause(1));
        assertEquals("no state", MediaKeys.PLAY_PAUSE, MediaKeys.playPause(0));
    }
}
