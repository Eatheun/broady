package io.github.eatheun.broady.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Where the Advanced switch starts: off, but on for an updated unit that already has a custom card. */
public class AdvancedTest {
    @Test public void aFreshInstallStartsOffWhateverCardsThereAre() {
        assertFalse(Advanced.startsOn(false, false, false));
        assertFalse(Advanced.startsOn(false, true, true));
    }

    @Test public void anUpdateStartsOffWithNoCard() {
        assertFalse(Advanced.startsOn(true, false, false));
    }

    @Test public void anUpdateStartsOnForACardFolderOrAnApprovedCard() {
        assertTrue("a card folder", Advanced.startsOn(true, true, false));
        assertTrue("an approved card", Advanced.startsOn(true, false, true));
    }
}
