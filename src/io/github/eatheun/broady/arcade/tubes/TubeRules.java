package io.github.eatheun.broady.arcade.tubes;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * The rules of Liquid Tubes, with no Android in it. A pour moves what lies on top of one tube, all of the same colour,
 * onto the same colour or into an empty tube, as far as it fits. It is done when every tube is empty or full of one
 * colour. The tubes are kept as one text, a digit for each layer from the bottom and a dot for each empty one, which is
 * also how a game is saved.
 */
final class TubeRules {
    static final int LAYERS = 4, TUBES = 6, COLOURS = 4;
    private static final char EMPTY = '.';

    private final char[] layer;
    /** What the tubes were before each pour since the game was opened, the last one first. */
    private final Deque<String> before = new ArrayDeque<String>();
    int pours;

    TubeRules(String tubes) {
        layer = tubes.toCharArray();
    }

    /** A new puzzle: four full tubes of mixed colours and two empty ones, and always one that can be solved. */
    static TubeRules random(Random rnd) {
        while (true) {
            char[] mix = new char[TUBES * LAYERS];
            for (int i = 0; i < mix.length; i++) mix[i] = i < COLOURS * LAYERS ? (char) ('0' + i / LAYERS) : EMPTY;
            for (int i = COLOURS * LAYERS - 1; i > 0; i--) {
                int j = rnd.nextInt(i + 1);
                char c = mix[i];
                mix[i] = mix[j];
                mix[j] = c;
            }
            TubeRules t = new TubeRules(new String(mix));
            if (!t.solved() && t.solvable()) return t;
        }
    }

    int count(int tube) {
        int n = 0;
        while (n < LAYERS && layer[tube * LAYERS + n] != EMPTY) n++;
        return n;
    }

    /** The colour of a layer that is there, counted from the bottom. */
    int colour(int tube, int at) {
        return layer[tube * LAYERS + at] - '0';
    }

    /** How many layers of one colour lie on top. */
    private int run(int tube) {
        int n = count(tube), run = 0;
        while (run < n && colour(tube, n - 1 - run) == colour(tube, n - 1)) run++;
        return run;
    }

    boolean canPour(int from, int to) {
        int a = count(from), b = count(to);
        return from != to && a > 0 && b < LAYERS && (b == 0 || colour(from, a - 1) == colour(to, b - 1));
    }

    /** Pour from one tube into another; false when that is not allowed. */
    boolean pour(int from, int to) {
        if (!canPour(from, to)) return false;
        before.push(tubes());
        for (int left = Math.min(run(from), LAYERS - count(to)); left > 0; left--) {
            int a = from * LAYERS + count(from) - 1, b = to * LAYERS + count(to);
            layer[b] = layer[a];
            layer[a] = EMPTY;
        }
        pours++;
        return true;
    }

    boolean canUndo() {
        return !before.isEmpty();
    }

    /** Take the last pour back. */
    void undo() {
        if (!canUndo()) return;
        before.pop().getChars(0, layer.length, layer, 0);
        pours--;
    }

    boolean solved() {
        for (int t = 0; t < TUBES; t++) if (count(t) > 0 && run(t) < LAYERS) return false;
        return true;
    }

    /** Whether some row of pours solves it: tries them all, each arrangement of the tubes once. */
    boolean solvable() {
        Set<String> seen = new HashSet<String>();
        Deque<String> next = new ArrayDeque<String>();
        next.push(tubes());
        while (!next.isEmpty()) {
            String now = next.pop();
            if (!seen.add(now)) continue;
            TubeRules t = new TubeRules(now);
            if (t.solved()) return true;
            for (int from = 0; from < TUBES; from++) {
                for (int to = 0; to < TUBES; to++) {
                    // Pouring a tube of one colour into an empty one changes nothing.
                    if (!t.canPour(from, to) || t.count(to) == 0 && t.run(from) == t.count(from)) continue;
                    t.pour(from, to);
                    next.push(t.tubes());
                    t.undo();
                }
            }
        }
        return false;
    }

    private String tubes() {
        return new String(layer);
    }

    /** The game as one short text, for {@link #read}. */
    String text() {
        return pours + "," + tubes();
    }

    /** The game a {@link #text} describes, or null when it is damaged. */
    static TubeRules read(String text) {
        if (text == null || !text.matches("\\d{1,9},[0-3.]{" + TUBES * LAYERS + "}")) return null;
        String[] part = text.split(",");
        TubeRules t = new TubeRules(part[1]);
        t.pours = Integer.parseInt(part[0]);
        // Each colour fills one tube, or it could never be solved.
        int[] layers = new int[COLOURS];
        for (char c : t.layer) if (c != EMPTY) layers[c - '0']++;
        for (int n : layers) if (n != LAYERS) return null;
        // count() stops at the first empty layer, so one that hangs over it is missing here.
        int stand = 0;
        for (int i = 0; i < TUBES; i++) stand += t.count(i);
        return stand == COLOURS * LAYERS && !t.solved() ? t : null;
    }
}
