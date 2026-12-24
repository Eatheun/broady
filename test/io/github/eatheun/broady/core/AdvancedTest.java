package io.github.eatheun.broady.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Where the Advanced switch starts: off, but on for a unit that already uses something now behind it. */
public class AdvancedTest {
    @Test public void aFreshInstallStartsOffWhateverTheUnitHasOn() {
        assertFalse(Advanced.startsOn(false, false, false, false, false));
        assertFalse(Advanced.startsOn(false, true, true, true, true));
    }

    @Test public void anUpdateStartsOffWhenNothingBehindTheSwitchIsUsed() {
        assertFalse(Advanced.startsOn(true, false, false, false, false));
    }

    @Test public void anUpdateStartsOnForEachThingAlreadyUsed() {
        assertTrue("card folders", Advanced.startsOn(true, true, false, false, false));
        assertTrue("approvals", Advanced.startsOn(true, false, true, false, false));
        assertTrue("recovery mode", Advanced.startsOn(true, false, false, true, false));
        assertTrue("USB debugging", Advanced.startsOn(true, false, false, false, true));
    }
}
