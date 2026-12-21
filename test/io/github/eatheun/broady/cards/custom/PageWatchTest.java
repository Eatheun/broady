package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * When a running card's page is taken off Home. The page is asked at every tick and answers unless its script is
 * stuck, so a stuck script is caught at the next tick whenever it starts, and a page that is only slow, or whose
 * requests fail, is never taken off. Error texts are the ones Chromium writes to the console.
 */
public class PageWatchTest {
    /**
     * A page that answers every question stays, however long it is on screen - also one that never finishes loading
     * because it waits on a slow site, which answers all the same.
     */
    @Test public void aPageThatAnswersStays() {
        PageWatch w = new PageWatch();
        for (int i = 0; i < 100; i++) {
            assertFalse("tick " + i, w.tick());
            w.answered();
        }
    }

    /** A script that loops from the start never answers: it is caught at the second tick. */
    @Test public void aLoopWhileLoadingIsCaught() {
        PageWatch w = new PageWatch();
        assertFalse(w.tick());
        assertTrue(w.tick());
    }

    /** A script that starts looping long after the page loaded is caught at the tick after it stops answering. */
    @Test public void aLoopAfterLoadingIsCaught() {
        PageWatch w = new PageWatch();
        for (int i = 0; i < 5; i++) {
            assertFalse(w.tick());
            w.answered();
        }
        assertFalse(w.tick());
        assertTrue(w.tick());
    }

    /** Only uncaught errors count, and only more than three of them drop the card. */
    @Test public void moreThanThreeUncaughtErrorsDropTheCard() {
        PageWatch w = new PageWatch();
        assertFalse(w.error("Uncaught Error: crashy: script failure on purpose"));
        assertFalse(w.error("Uncaught TypeError: Cannot read property 'x' of undefined"));
        assertFalse(w.error("Uncaught (in promise) Error: no data"));
        assertTrue(w.error("Uncaught ReferenceError: foo is not defined"));
    }

    /** A weather card in a tunnel: failed and refused requests and console.error are not script errors. */
    @Test public void failedRequestsAndConsoleErrorsDoNotCount() {
        PageWatch w = new PageWatch();
        for (int i = 0; i < 20; i++) {
            assertFalse(w.error("Failed to load resource: net::ERR_INTERNET_DISCONNECTED"));
            assertFalse(w.error("Failed to load resource: the server responded with a status of 403 (Forbidden)"));
            assertFalse(w.error("Refused to connect to 'https://evil.example/' because it violates the following"
                    + " Content Security Policy directive: \"default-src 'self'\"."));
            assertFalse(w.error("weather fetch failed, trying again in a minute"));
            assertFalse(w.error(null));
        }
    }
}
