package io.github.eatheun.broady.core;

/**
 * How long a server that refuses is left alone: as long as it asks for, or for a minute, then twice as long each time up
 * to half an hour. The clock is one that only goes forward, not the unit's date.
 */
final class Pause {
    static final long FIRST = 60_000L, MAX = 30 * 60_000L;
    /** The least a server that asks for time gets. */
    private static final long LEAST = 30_000L;
    /** Until when the server is asked for nothing, and for how long the next time it refuses without saying. */
    private long until = Long.MIN_VALUE, next = FIRST;

    /** When the server may be asked again. */
    long until() {
        return until;
    }

    /** The server refused, and asked to be left alone for {@code after}, or 0. One more while it already is changes nothing. */
    void refused(long after, long now) {
        if (now < until) return;
        until = now + (after > 0 ? Math.max(after, LEAST) : next);
        if (after <= 0) next = Math.min(next * 2, MAX);
    }

    /** The server answered, so the next refusal counts as the first. */
    void answered() {
        next = FIRST;
    }
}
