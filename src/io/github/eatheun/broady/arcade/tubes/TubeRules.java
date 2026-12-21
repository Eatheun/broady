package io.github.eatheun.broady.arcade.tubes;

import java.util.Random;

/**
 * The rules of the liquid-tubes sorting game, with no Android in it. Each tube holds a stack of
 * liquid layers, bottom first, up to {@code capacity}. Tapping a tube selects it; tapping another
 * pours as much of the selected tube's top colour as fits into the target, when the target is
 * empty or its top colour matches. A tube holding one colour full to the top is solved.
 */
public final class TubeRules {
    public static final int CAPACITY = 4, TUBES = 6, COLOURS = 4;

    private final int tubes, capacity;
    private final int[][] stack; // [tube][layer from bottom], -1 empty

    public TubeRules(int tubes, int capacity, int[][] stacks) {
        this.tubes = tubes;
        this.capacity = capacity;
        stack = new int[tubes][capacity];
        for (int t = 0; t < tubes; t++)
            for (int l = 0; l < capacity; l++)
                stack[t][l] = stacks[t][l];
    }

    /** A fresh puzzle: each colour dealt once per capacity into the first tubes, the rest empty. */
    public static TubeRules random(Random rnd) {
        return random(rnd, TUBES, CAPACITY, COLOURS);
    }

    public static TubeRules random(Random rnd, int tubes, int capacity, int colours) {
        if (tubes < colours + 2) throw new IllegalArgumentException("need two spare tubes");
        int[] flat = new int[capacity * colours];
        for (int c = 0; c < colours; c++)
            for (int l = 0; l < capacity; l++)
                flat[c * capacity + l] = c;
        for (int a = flat.length - 1; a > 0; a--) {
            int b = rnd.nextInt(a + 1);
            int t = flat[a];
            flat[a] = flat[b];
            flat[b] = t;
        }
        int[][] stacks = new int[tubes][capacity];
        for (int t = 0; t < tubes; t++)
            for (int l = 0; l < capacity; l++)
                stacks[t][l] = -1;
        for (int i = 0; i < flat.length; i++)
            stacks[i / capacity][i % capacity] = flat[i];
        TubeRules puzzle = new TubeRules(tubes, capacity, stacks);
        // A deal that starts solved is not a puzzle; shuffle the first two filled tubes until not.
        for (int attempt = 0; attempt < 20 && puzzle.isSolved(); attempt++) {
            int t = rnd.nextInt(colours);
            puzzle.swapLayers(t, (t + 1) % colours);
        }
        return puzzle;
    }

    private void swapLayers(int a, int b) {
        int[] tmp = stack[a];
        stack[a] = stack[b];
        stack[b] = tmp;
    }

    public int tubes() { return tubes; }
    public int capacity() { return capacity; }
    public int get(int tube, int layer) { return stack[tube][layer]; }

    /** How many layers are in the tube. */
    public int count(int tube) {
        int n = 0;
        for (int l = 0; l < capacity && stack[tube][l] >= 0; l++) n++;
        return n;
    }

    public boolean isEmpty(int tube) { return count(tube) == 0; }
    public boolean isFull(int tube) { return count(tube) == capacity; }

    public int topColour(int tube) {
        int n = count(tube);
        return n == 0 ? -1 : stack[tube][n - 1];
    }

    public boolean isSolvedTube(int tube) {
        if (!isFull(tube)) return false;
        int c = topColour(tube);
        for (int l = 0; l < capacity; l++)
            if (stack[tube][l] != c) return false;
        return true;
    }

    public boolean isSolved() {
        for (int t = 0; t < tubes; t++)
            if (!isEmpty(t) && !isSolvedTube(t)) return false;
        return true;
    }

    /** True when pouring from one tube into another would move at least one layer. */
    public boolean canPour(int from, int to) {
        if (from == to || isEmpty(from) || isFull(to)) return false;
        int top = topColour(to);
        return top < 0 || top == topColour(from);
    }

    /**
     * Pour as much of the source's top colour as fits into the target. Returns how many layers
     * moved, or 0 when the pour is not allowed. The board is unchanged when 0 is returned.
     */
    public int pour(int from, int to) {
        if (!canPour(from, to)) return 0;
        int colour = topColour(from);
        int moved = 0;
        while (!isFull(to) && topColour(from) == colour) {
            int dest = count(to);
            stack[to][dest] = colour;
            int src = count(from) - 1;
            stack[from][src] = -1;
            moved++;
        }
        return moved;
    }

    /** True when at least one pour is possible. */
    public boolean hasMove() {
        for (int from = 0; from < tubes; from++)
            for (int to = 0; to < tubes; to++)
                if (canPour(from, to)) return true;
        return false;
    }
}
