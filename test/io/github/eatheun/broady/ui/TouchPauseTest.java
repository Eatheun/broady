package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Which touches a window ignores after something else came under the finger, and while a dialog is open over it. */
public class TouchPauseTest {
    private final TouchPause pause = new TouchPause();
    private final TouchPause.Touches window = pause.new Touches(), dialog = pause.new Touches();

    private boolean down(long at) {
        return window.ignores(true, at, false);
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
        assertTrue("the finger lifts after the pause", window.ignores(false, 1400, false));
        assertFalse(down(1500));
    }

    @Test public void aTouchTakenBeforeIsTakenToItsEnd() {
        // A long press opens the app menu while the finger is still down.
        assertFalse(down(1000));
        pause.start(1500);
        assertFalse(window.ignores(false, 1600, true));
    }

    @Test public void nothingIsTakenUnderADialog() {
        assertTrue(window.ignores(true, 9000, true));
        assertFalse(down(9500));
    }

    @Test public void whatWasUnderAClosedDialogIgnoresTheSecondTapAndTakesTheNext() {
        // The first tap, on one approval prompt, closes it, with another prompt under it.
        pause.start(1070);
        assertTrue("the prompt under it", dialog.ignores(true, 1130, false));
        assertTrue("the window under both", down(1130));
        assertFalse("the prompt under it, in a tap of its own", dialog.ignores(true, 1070 + TouchPause.MS, false));
    }

    @Test public void aSecondDialogInsideThePauseHoldsTouchesOnlyForItsOwnPause() {
        pause.start(1000);
        pause.start(1200);
        assertTrue(dialog.ignores(true, 1000 + TouchPause.MS, false));
        assertFalse(dialog.ignores(true, 1200 + TouchPause.MS, false));
    }

    @Test public void anIgnoredTouchOnOneWindowDoesNotEndTheTouchOnAnother() {
        // A finger on the volume's track while a prompt comes up, and another finger taps the prompt.
        assertFalse(window.ignores(true, 1000, false));
        pause.start(1500);
        assertTrue(dialog.ignores(true, 1600, false));
        assertFalse("the first finger moves on", window.ignores(false, 1650, true));
        assertTrue("the second one lifts", dialog.ignores(false, 1700, false));
    }
}
