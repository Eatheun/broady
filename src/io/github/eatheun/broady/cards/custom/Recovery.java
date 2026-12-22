package io.github.eatheun.broady.cards.custom;

import java.util.ArrayList;
import java.util.List;

/**
 * The recovery rule, as pure code: Broady crashing again and again, most likely on a custom file, means the next
 * start keeps every custom file off until the user turns them back on from Settings. Only real crashes count - an
 * uncaught exception marks one - so a short run that ends cleanly, such as a short trip or Android closing Broady for
 * memory, counts for nothing. A long press in Settings turns the same mode on by hand. Nothing here touches Android;
 * {@link CustomCards} marks the crashes, saves them and persists the flag.
 */
public final class Recovery {
    /** Crashes within {@link #WINDOW_MS} that mean something keeps crashing Broady. */
    public static final int MAX_CRASHES = 3;
    /** How long after a crash it still counts as part of the same trouble. */
    public static final long WINDOW_MS = 10 * 60_000L;

    private Recovery() { }

    /** The crashes still inside the window, oldest first. */
    public static List<Long> prune(List<Long> crashes, long now) {
        List<Long> out = new ArrayList<Long>();
        if (crashes == null) return out;
        for (Long t : crashes) if (t != null && now - t < WINDOW_MS && t <= now) out.add(t);
        return out;
    }

    /** The crashes after marking a crash at {@code now}. */
    public static List<Long> record(List<Long> crashes, long now) {
        List<Long> out = prune(crashes, now);
        out.add(now);
        return out;
    }

    /** Whether a start at {@code now} comes up in recovery mode, after these crashes. */
    public static boolean shouldEnter(List<Long> crashes, long now) {
        return prune(crashes, now).size() >= MAX_CRASHES;
    }

    /** The crash times as saved: whole milliseconds joined by commas. Anything else in it is skipped. */
    public static List<Long> read(String saved) {
        List<Long> out = new ArrayList<Long>();
        if (saved == null || saved.isEmpty()) return out;
        for (String part : saved.split(",")) {
            try {
                out.add(Long.parseLong(part));
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    /** The saved form of these crash times, read back by {@link #read}. */
    public static String write(List<Long> crashes) {
        StringBuilder b = new StringBuilder();
        for (Long t : crashes) {
            if (b.length() > 0) b.append(',');
            b.append(t);
        }
        return b.toString();
    }
}
