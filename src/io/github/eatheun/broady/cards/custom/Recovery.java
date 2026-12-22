package io.github.eatheun.broady.cards.custom;

import java.util.ArrayList;
import java.util.List;

/**
 * The recovery rule, as pure code: Broady crashing again and again, most likely on a custom file, means the next
 * start keeps every custom file off until the user turns them back on from Settings. Only real crashes count - an
 * uncaught exception marks one - so a short run that ends cleanly, such as a short trip or Android closing Broady for
 * memory, counts for nothing. A long press in Settings turns the same mode on by hand. Nothing here touches Android:
 * {@link CustomCards} reads the saved crash record, takes {@link #atStart} or {@link #atCrash}, and saves what it
 * returns.
 */
public final class Recovery {
    /** Crashes within {@link #WINDOW_MS} that mean something keeps crashing Broady. */
    public static final int MAX_CRASHES = 3;
    /** How long after a crash it still counts as part of the same trouble. */
    public static final long WINDOW_MS = 10 * 60_000L;

    private Recovery() { }

    /** What a start does: whether it comes up in recovery mode, and the crash record to save after it. */
    public static final class Start {
        public final boolean recovery;
        public final String saved;

        Start(boolean recovery, String saved) {
            this.recovery = recovery;
            this.saved = saved;
        }
    }

    /**
     * A start at {@code now}, after the crashes in {@code saved}. It comes up in recovery mode after
     * {@link #MAX_CRASHES} of them inside the window, and forgets them, so the start after it does not enter it again.
     * Otherwise it leaves the record as it is: a start is not a crash, and a run that ends without one marks nothing.
     */
    public static Start atStart(String saved, long now) {
        if (prune(read(saved), now).size() >= MAX_CRASHES) return new Start(true, "");
        return new Start(false, saved);
    }

    /** The crash record to save after a crash at {@code now}: the earlier ones still inside the window, then this. */
    public static String atCrash(String saved, long now) {
        List<Long> crashes = prune(read(saved), now);
        crashes.add(now);
        return write(crashes);
    }

    /** The crashes still inside the window, oldest first. */
    private static List<Long> prune(List<Long> crashes, long now) {
        List<Long> out = new ArrayList<Long>();
        for (Long t : crashes) if (now - t < WINDOW_MS && t <= now) out.add(t);
        return out;
    }

    /** The crash times as saved: whole milliseconds joined by commas. Anything else in it is skipped. */
    private static List<Long> read(String saved) {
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
    private static String write(List<Long> crashes) {
        StringBuilder b = new StringBuilder();
        for (Long t : crashes) {
            if (b.length() > 0) b.append(',');
            b.append(t);
        }
        return b.toString();
    }
}
