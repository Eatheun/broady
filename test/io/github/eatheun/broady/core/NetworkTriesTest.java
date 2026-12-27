package io.github.eatheun.broady.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** When a network that reports itself is worth a new try. */
public class NetworkTriesTest {
    private final NetworkTries tries = new NetworkTries();

    @Test public void aNetworkIsTriedOnceItReachesTheInternet() {
        assertFalse(tries.reports("wifi", false));
        assertTrue(tries.reports("wifi", true));
    }

    @Test public void reportingTheSameAgainIsNoNewTry() {
        tries.reports("wifi", true);
        assertFalse(tries.reports("wifi", true));
        assertFalse(tries.reports("wifi", true));
    }

    @Test public void theSameNetworkIsTriedEachTimeItsInternetIsBack() {
        tries.reports("wifi", true);
        for (int i = 0; i < 2; i++) {
            assertFalse(tries.reports("wifi", false));
            assertTrue(tries.reports("wifi", true));
            assertFalse(tries.reports("wifi", true));
        }
    }

    @Test public void anotherNetworkIsTriedToo() {
        tries.reports("wifi", true);
        assertTrue(tries.reports("mobile", true));
        assertFalse("the end of the one before changes nothing", tries.reports("wifi", false));
        assertFalse(tries.reports("mobile", true));
    }
}
