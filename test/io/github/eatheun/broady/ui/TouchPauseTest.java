package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Which touches the window ignores after something new came up, and while a dialog is open. */
public class TouchPauseTest {
    private final TouchPause pause = new TouchPause();

    private boolean down(long at) {
        return pause.ignores(true, at, false);
    }

    @Test public void theSecondTapOfADoubleTapIsIgnoredAndTheNextTapIsNot() {
        assertFalse("the first tap", down(1000));
        pause.start(1070);
        assertTrue("60 ms after the first tap", down(1130));
        assertTrue("200 ms after the first tap", down(1270));
        assertFalse("a tap of its own", down(1070 + TouchPause.MS));
    }

    @Test public void aTouchMadeWhileThePageWasBuiltIsIgnoredThoughItIsHandledLater() {
        // The touch waits for the main thread, so its time is from before the page was up.
        pause.start(1400);
        assertTrue(down(1120));
    }

    @Test public void anIgnoredTouchIsIgnoredToItsEnd() {
        pause.start(1000);
        assertTrue(down(1290));
        assertTrue("the finger lifts after the pause", pause.ignores(false, 1400, false));
        assertFalse(down(1500));
    }

    @Test public void aTouchTakenBeforeIsTakenToItsEnd() {
        // A long press opens the app menu while the finger is still down.
        assertFalse(down(1000));
        pause.start(1500);
        assertFalse(pause.ignores(false, 1600, true));
    }

    @Test public void nothingIsTakenUnderADialog() {
        assertTrue(pause.ignores(true, 9000, true));
        assertFalse(down(9500));
    }
}
