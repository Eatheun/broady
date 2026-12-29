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
        assertEquals("playing", 127, MediaKeys.playPause(3));
        assertEquals("buffering", 127, MediaKeys.playPause(6));
        assertEquals("paused", 126, MediaKeys.playPause(2));
        assertEquals("stopped", 126, MediaKeys.playPause(1));
        assertEquals("no state", 85, MediaKeys.playPause(0));
    }

    @Test public void theSkipKeysAreAndroidsOwn() {
        assertEquals("next", 87, MediaKeys.NEXT);
        assertEquals("previous", 88, MediaKeys.PREVIOUS);
    }
}
