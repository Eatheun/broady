package io.github.eatheun.broady.arcade.match3;

import java.util.Arrays;
import java.util.Random;

/**
 * The rules of Gem Swap, with no Android in it. A move swaps two neighbours, and counts only when that lines up three
 * or more of a kind in a row or a column. Those go, the pieces above fall and new ones drop in, which can line up again;
 * the view takes that one step at a time ({@link #mark}, {@link #drop}) to show it. A board with no move left is
 * shuffled.
 */
final class Match3Board {
    /** How many kinds of piece there are, and the points for each piece that goes. */
    static final int KINDS = 5, POINTS = 10;
    /** The smallest cell, in units: the car-size target. */
    static final float LEAST = 76;
    private static final int MOST_COLS = 10, MOST_ROWS = 8;
    private static final int NONE = -1;

    final int cols, rows;
    /** The kind of piece in each cell, row by row from the top. */
    final int[] cell;
    /** From {@link #mark}: the pieces that are lined up. */
    final boolean[] gone;
    /** From {@link #drop}: how many rows the piece now in each cell came down. */
    final int[] fell;
    int score;

    Match3Board(int cols, int rows) {
        this.cols = cols;
        this.rows = rows;
        cell = new int[cols * rows];
        gone = new boolean[cell.length];
        fell = new int[cell.length];
    }

    /** The margin around the board on a field {@code h} units high: a wide one where it costs no row. */
    static float pad(float h) {
        return (int) ((h - 24) / LEAST) == (int) ((h - 8) / LEAST) ? 12 : 4;
    }

    /** How many columns the board has on a field {@code w} by {@code h} units. */
    static int cols(float w, float h) {
        return Math.min(MOST_COLS, (int) ((w - 2 * pad(h)) / LEAST));
    }

    /** How many rows it has there. */
    static int rows(float h) {
        return Math.min(MOST_ROWS, (int) ((h - 2 * pad(h)) / LEAST));
    }

    /** A new board with nothing lined up and at least one move. */
    static Match3Board random(Random rnd, int cols, int rows) {
        Match3Board b = new Match3Board(cols, rows);
        b.deal(rnd);
        return b;
    }

    private void deal(Random rnd) {
        do {
            Arrays.fill(cell, NONE);
            for (int i = 0; i < cell.length; i++) {
                do {
                    cell[i] = rnd.nextInt(KINDS);
                } while (lined(i));
            }
        } while (!hasMove());
    }

    /** How many pieces of one kind stand in a row through cell {@code i}, going {@code dc} columns and {@code dr} rows. */
    private int run(int i, int dc, int dr) {
        int n = 1;
        for (int way = -1; way <= 1; way += 2) {
            int c = i % cols + way * dc, r = i / cols + way * dr;
            while (c >= 0 && c < cols && r >= 0 && r < rows && cell[r * cols + c] == cell[i]) {
                n++;
                c += way * dc;
                r += way * dr;
            }
        }
        return n;
    }

    private boolean lined(int i) {
        return run(i, 1, 0) >= 3 || run(i, 0, 1) >= 3;
    }

    /** Mark every piece that is lined up in {@link #gone}, and count them. */
    int mark() {
        int n = 0;
        for (int i = 0; i < cell.length; i++) {
            gone[i] = lined(i);
            if (gone[i]) n++;
        }
        return n;
    }

    /** Take the marked pieces away: those above come down, and new ones come in at the top. */
    void drop(Random rnd) {
        for (int c = 0; c < cols; c++) {
            int to = rows - 1;
            for (int r = rows - 1; r >= 0; r--) {
                if (gone[r * cols + c]) continue;
                cell[to * cols + c] = cell[r * cols + c];
                fell[to * cols + c] = to - r;
                to--;
            }
            for (int r = to; r >= 0; r--) {
                cell[r * cols + c] = rnd.nextInt(KINDS);
                fell[r * cols + c] = to + 1;
            }
        }
        Arrays.fill(gone, false);
    }

    /** Take away all that is lined up until nothing is, adding up the score; each round of one move is worth more. */
    void settle(Random rnd, int round) {
        for (int n = mark(); n > 0; n = mark()) {
            score += n * POINTS * round++;
            drop(rnd);
        }
    }

    boolean neighbours(int a, int b) {
        return Math.abs(a % cols - b % cols) + Math.abs(a / cols - b / cols) == 1;
    }

    void swap(int a, int b) {
        int kind = cell[a];
        cell[a] = cell[b];
        cell[b] = kind;
    }

    /** Whether swapping these two lines something up. */
    boolean canSwap(int a, int b) {
        if (!neighbours(a, b) || cell[a] == cell[b]) return false;
        swap(a, b);
        boolean ok = lined(a) || lined(b);
        swap(a, b);
        return ok;
    }

    boolean hasMove() {
        for (int i = 0; i < cell.length; i++) {
            if (i % cols + 1 < cols && canSwap(i, i + 1) || i + cols < cell.length && canSwap(i, i + cols)) return true;
        }
        return false;
    }

    /** Shuffle the pieces until nothing is lined up and there is a move; when they allow none, deal new ones. */
    void shuffle(Random rnd) {
        for (int tries = 0; tries < 100; tries++) {
            for (int i = cell.length - 1; i > 0; i--) swap(i, rnd.nextInt(i + 1));
            if (mark() == 0 && hasMove()) return;
        }
        Arrays.fill(gone, false);
        deal(rnd);
    }

    /** The board as one short text, for {@link #read}. */
    String text() {
        StringBuilder b = new StringBuilder().append(cols).append('x').append(rows).append(',').append(score).append(',');
        for (int kind : cell) b.append(kind);
        return b.toString();
    }

    /** The board a {@link #text} describes, or null when it is damaged or was made for another size. */
    static Match3Board read(String text, int cols, int rows) {
        if (text == null || !text.matches(cols + "x" + rows + ",\\d{1,9},[0-4]{" + cols * rows + "}")) return null;
        String[] part = text.split(",");
        Match3Board b = new Match3Board(cols, rows);
        b.score = Integer.parseInt(part[1]);
        for (int i = 0; i < b.cell.length; i++) b.cell[i] = part[2].charAt(i) - '0';
        return b.mark() == 0 && b.hasMove() ? b : null;
    }

    /** Whether the board a {@link #text} describes can be played on a field {@code w} by {@code h} units. */
    static boolean fits(String text, float w, float h) {
        return read(text, cols(w, h), rows(h)) != null;
    }
}
