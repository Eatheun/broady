package io.github.eatheun.broady.core;

import java.util.List;
import java.util.function.Function;

/**
 * The order of the All Apps grid: the apps opened last first, then the rest A to Z. Pure rules with no Android so they
 * can be tested; {@link Apps} keeps the list of apps opened last.
 */
public final class AppOrder {
    /** How many opened apps are remembered: more than a row, so a tab or a hidden app still leaves a row to show. */
    static final int KEEP = 18;

    private AppOrder() { }

    /** The apps opened last, newest first and one key to a line, now that {@code key} was opened. */
    public static String opened(String recent, String key) {
        StringBuilder out = new StringBuilder(key);
        int n = 1;
        for (String k : recent.split("\n")) {
            if (n == KEEP) break;
            if (k.isEmpty() || k.equals(key)) continue;
            out.append('\n').append(k);
            n++;
        }
        return out.toString();
    }

    /**
     * Move the apps opened last to the front of {@code apps}, newest first and at most {@code max} of them; the others
     * keep their order. Returns how many were moved.
     */
    public static <T> int recentFirst(List<T> apps, Function<T, String> key, String recent, int max) {
        int head = 0;
        for (String k : recent.split("\n")) {
            if (head == max) break;
            for (int i = head; i < apps.size(); i++) {
                if (!key.apply(apps.get(i)).equals(k)) continue;
                apps.add(head++, apps.remove(i));
                break;
            }
        }
        return head;
    }

    /** The cell of app {@code i}: the {@code head} recent apps have their row or rows to themselves. */
    public static int cell(int i, int head, int cols) {
        return i < head ? i : i - head + (head + cols - 1) / cols * cols;
    }
}
