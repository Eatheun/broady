package io.github.eatheun.broady.core;

import static io.github.eatheun.broady.core.FirstRun.HOME;
import static io.github.eatheun.broady.core.FirstRun.LOCATION;
import static io.github.eatheun.broady.core.FirstRun.NOTIFICATIONS;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * When the first-run card is up: after a fresh install until Done, and again only when a grant Broady had is taken
 * back. A grant the driver chose not to give never brings it back.
 */
public class FirstRunTest {
    private static final int ALL = HOME | LOCATION | NOTIFICATIONS;

    @Test public void aFreshInstallShowsTheCardWhateverIsGranted() {
        assertTrue(FirstRun.show(false, 0, 0));
        assertTrue(FirstRun.show(false, 0, LOCATION | NOTIFICATIONS));
        assertTrue(FirstRun.show(false, 0, ALL));
    }

    @Test public void theLanguageIsAskedForOnceAndNotAfterAnUpdate() {
        assertTrue(FirstRun.asksLanguage(false, false));
        assertFalse("one is chosen", FirstRun.asksLanguage(false, true));
        assertFalse("Broady was in use before", FirstRun.asksLanguage(true, false));
    }

    @Test public void doneKeepsTheCardDownWhileNothingIsTakenBack() {
        assertFalse(FirstRun.show(true, ALL, ALL));
        assertFalse(FirstRun.show(true, 0, 0));
        assertFalse(FirstRun.show(true, LOCATION, LOCATION));
    }

    @Test public void aGrantNeverGivenDoesNotBringTheCardBack() {
        // Done with only location: no home screen and no notification access is the driver's choice.
        assertFalse(FirstRun.show(true, LOCATION, LOCATION));
        // A grant given later only adds to what Broady has.
        assertFalse(FirstRun.show(true, LOCATION, LOCATION | NOTIFICATIONS));
    }

    @Test public void eachGrantTakenBackBringsTheCardBack() {
        assertTrue(FirstRun.show(true, ALL, LOCATION | NOTIFICATIONS));
        assertTrue(FirstRun.show(true, ALL, HOME | NOTIFICATIONS));
        assertTrue(FirstRun.show(true, ALL, HOME | LOCATION));
        assertTrue(FirstRun.show(true, ALL, 0));
    }

    @Test public void theHomeScreenGivenUpInBroadyDoesNotBringTheCardBack() {
        // Done with all three, then the stock launcher chosen again from Broady's own Settings row.
        int had = FirstRun.givenUp(ALL, HOME);
        assertFalse(FirstRun.show(true, had, LOCATION | NOTIFICATIONS));
        // Location and notification access are still Broady's: losing one of them still brings the card back.
        assertTrue(FirstRun.show(true, had, NOTIFICATIONS));
        assertTrue(FirstRun.show(true, had, LOCATION));
    }

    @Test public void notificationAccessSwitchedOffFromBroadyDoesNotBringTheCardBack() {
        // Done with all three, then Broady switched off in Android's list opened from Broady's own Settings row.
        int had = FirstRun.givenUp(ALL, NOTIFICATIONS);
        assertFalse(FirstRun.show(true, had, HOME | LOCATION));
        assertTrue(FirstRun.show(true, had, HOME));
    }

    @Test public void aGrantGivenAfterDoneIsNoticedWhenItIsTakenBack() {
        // Done with location only; notification access was given later and remembered alongside it.
        assertTrue(FirstRun.show(true, LOCATION | NOTIFICATIONS, LOCATION));
    }
}
