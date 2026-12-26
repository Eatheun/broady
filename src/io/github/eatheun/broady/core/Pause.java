package io.github.eatheun.broady.core;

/**
 * How long a server that refuses is left alone. Broady's own wait is a minute, then twice as long each time up to half
 * an hour. For the map a time the server asks for replaces it ({@link #refused}); for the weather the longer of the two
 * counts ({@link #backOff}). The clock is one that only goes forward, not the unit's date.
 */
final class Pause {
    static final long FIRST = 60_000L, MAX = 30 * 60_000L;
    /** The least a server that asks for time gets. */
    private static final long LEAST = 30_000L;
    /** Until when the server is asked for nothing, and the own wait for the next time it refuses. */
    private long until = Long.MIN_VALUE, next = FIRST;

    /** When the server may be asked again. */
    long until() {
        return until;
    }

    /**
     * The server refused, and asked to be left alone for {@code after}, or 0. It gets that time, and only without one
     * the own wait, which then grows. One more refusal while it is already left alone changes nothing.
     */
    void refused(long after, long now) {
        if (after <= 0) backOff(0, now);
        else if (now >= until) until = now + Math.max(after, LEAST);
    }

    /** As {@link #refused}, but it gets the longer of {@code after} and the own wait, which grows every time. */
    void backOff(long after, long now) {
        if (now < until) return;
        until = now + Math.max(after, next);
        next = Math.min(next * 2, MAX);
    }

    /** The server answered, so the next refusal counts as the first. */
    void answered() {
        next = FIRST;
    }
}
