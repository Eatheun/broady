package io.github.eatheun.broady.cards.custom;

import java.util.ArrayList;
import java.util.List;

/**
 * The recovery rule, as pure code: repeated starts soon after one another mean Broady is crashing as it comes up,
 * most likely on a custom file, so the next start keeps every custom file off until the user turns them back on
 * from Settings. A long press in Settings turns the same mode on by hand. Nothing here touches Android; the
 * activity records the start times and persists the flag.
 */
public final class Recovery {
    /** Starts within {@link #WINDOW_MS} that mean something is crashing as Broady comes up. */
    public static final int MAX_STARTS = 3;
    /** How long after a start the next start still counts as part of the same trouble. */
    public static final long WINDOW_MS = 10 * 60_000L;

    private Recovery() { }

    /** The starts still inside the window, oldest first. */
    public static List<Long> prune(List<Long> starts, long now) {
        List<Long> out = new ArrayList<Long>();
        if (starts == null) return out;
        for (Long t : starts) if (t != null && now - t < WINDOW_MS && t <= now) out.add(t);
        return out;
    }

    /** The starts after recording a start at {@code now}. */
    public static List<Long> record(List<Long> starts, long now) {
        List<Long> out = prune(starts, now);
        out.add(now);
        return out;
    }

    /** Whether recording a start at {@code now} crosses the line into recovery mode. */
    public static boolean shouldEnter(List<Long> starts, long now) {
        return prune(starts, now).size() + 1 >= MAX_STARTS;
    }
}
