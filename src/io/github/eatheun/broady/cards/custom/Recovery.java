package io.github.eatheun.broady.cards.custom;

import java.util.ArrayList;
import java.util.List;

/**
 * The recovery rule, as pure code: Broady crashing again and again, most likely on a custom file, means the next
 * start keeps every custom file off until the user turns them back on from Settings. Two things count as a crash: an
 * uncaught exception ({@link #atCrash}), and a run that ended while a custom card was loading, which takes in what Java
 * never sees, such as a renderer that dies inside Broady's own process or Broady killed for not responding. The second
 * is known by the mark such a run leaves behind ({@link Loads}, {@link #atLeftover}). A run that ends any other way,
 * such as a short trip or Android closing Broady for memory while it is hidden, counts for nothing. A long press in
 * Settings turns the same mode on by hand. Nothing here touches Android: {@link CustomCards} reads the saved crash
 * record and mark, takes a step here, and saves what it returns.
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

    /**
     * The crash record for a start at {@code now} that found {@code mark} left behind by the run before: that run ended
     * while a custom card was loading, so it counts as a crash at the time of the mark. Not when the unit has started
     * again since - {@code boot} is another one - as then the ignition or a power cut ended the run, and not when a crash
     * at or after the mark is already in the record: that is the uncaught exception that ended the same run. Anything
     * that is not a mark, such as none, counts for nothing.
     */
    public static String atLeftover(String saved, String mark, int boot, long now) {
        int comma = mark.indexOf(',');
        if (comma < 0) return saved;
        int markBoot;
        long at;
        try {
            markBoot = Integer.parseInt(mark.substring(0, comma));
            at = Long.parseLong(mark.substring(comma + 1));
        } catch (NumberFormatException e) {
            return saved;
        }
        if (markBoot != boot) return saved;
        for (Long t : prune(read(saved), now)) if (t >= at) return saved;
        return atCrash(saved, at);
    }

    /**
     * The custom cards loading now, and the one mark they share: made again as each starts loading, and gone once every
     * one of them has closed or has loaded and stayed up. So however many cards were loading, a run that dies leaves one
     * mark, which counts as one crash. Each step returns the mark to save, empty for none.
     */
    public static final class Loads {
        private int loading;
        private String mark = "";

        /** A card is about to load its page at {@code now}, in the unit's boot number {@code boot}. */
        public String starts(int boot, long now) {
            loading++;
            mark = boot + "," + now;
            return mark;
        }

        /** A card that {@link #starts started} closed, or loaded and stayed up. Once for each start. */
        public String ends() {
            if (--loading == 0) mark = "";
            return mark;
        }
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
