package io.github.eatheun.broady.cards.custom;

/**
 * When a running card's page is taken off Home, as pure rules. Two things do it: more than {@link #MAX_ERRORS}
 * uncaught script errors, and a page that does not answer the watchdog between two of its ticks, such as a script
 * stuck in a loop, while loading or after. A request that fails or is refused, or a {@code console.error}, is not a
 * script error, and a page still waiting on the network goes on answering, so neither takes a card off. Nothing
 * here touches Android.
 */
public final class PageWatch {
    /** Uncaught script errors a page may make before its card is dropped. */
    public static final int MAX_ERRORS = 3;

    private boolean asked;
    private int errors;

    /**
     * An error-level console message: true when it is an uncaught script error - the engine words those
     * {@code Uncaught ...}, rejected promises included - and one too many.
     */
    public boolean error(String message) {
        return message != null && message.startsWith("Uncaught") && ++errors > MAX_ERRORS;
    }

    /**
     * A tick of the watchdog: true when the page has not answered since the last tick, so it stopped responding;
     * otherwise false, and the caller asks the page again.
     */
    public boolean tick() {
        if (asked) return true;
        asked = true;
        return false;
    }

    /** The page answered the watchdog. */
    public void answered() {
        asked = false;
    }
}
