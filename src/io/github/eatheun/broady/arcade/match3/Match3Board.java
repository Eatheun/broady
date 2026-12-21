package io.github.eatheun.broady.arcade.match3;

import java.util.Random;

/**
 * The rules of the match-3 game, with no Android in it. The board is a grid of piece types, 0 to
 * {@code types - 1}; 0 is also the empty cell a match leaves behind, only while a cascade is
 * resolving. A move is swapping two neighbouring pieces; it only counts when the swap makes a run
 * of three or more in a row or a column, and then matches clear, pieces fall and new ones drop in,
 * which can match again.
 */
public final class Match3Board {
    public static final int COLS = 8, ROWS = 8, TYPES = 5;

    private final int cols, rows, types;
    private final int[][] cell; // [row][col]

    public Match3Board(int cols, int rows, int types, int[][] cells) {
        this.cols = cols;
        this.rows = rows;
        this.types = types;
        cell = new int[rows][cols];
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++)
                cell[r][c] = cells[r][c];
    }

    /** A fresh board with no matches and at least one move. */
    public static Match3Board random(Random rnd) {
        return random(rnd, COLS, ROWS, TYPES);
    }

    public static Match3Board random(Random rnd, int cols, int rows, int types) {
        for (int attempt = 0; attempt < 200; attempt++) {
            int[][] cells = new int[rows][cols];
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    // Avoid a match on the fly, so a new board never clears by itself.
                    int v;
                    do {
                        v = rnd.nextInt(types);
                    } while ((c >= 2 && cells[r][c - 1] == v && cells[r][c - 2] == v)
                            || (r >= 2 && cells[r - 1][c] == v && cells[r - 2][c] == v));
                    cells[r][c] = v;
                }
            }
            Match3Board b = new Match3Board(cols, rows, types, cells);
            if (b.hasAnyMove()) return b;
        }
        // Extremely unlikely; a board with no matches still plays (reshuffle fixes a dead one).
        int[][] cells = new int[rows][cols];
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++)
                cells[r][c] = rnd.nextInt(types);
        return new Match3Board(cols, rows, types, cells);
    }

    public int cols() { return cols; }
    public int rows() { return rows; }
    public int types() { return types; }

    public int get(int row, int col) { return cell[row][col]; }

    public void set(int row, int col, int value) { cell[row][col] = value; }

    public boolean inside(int row, int col) {
        return row >= 0 && row < rows && col >= 0 && col < cols;
    }

    public static boolean adjacent(int r1, int c1, int r2, int c2) {
        return Math.abs(r1 - r2) + Math.abs(c1 - c2) == 1;
    }

    public void swap(int r1, int c1, int r2, int c2) {
        int t = cell[r1][c1];
        cell[r1][c1] = cell[r2][c2];
        cell[r2][c2] = t;
    }

    /** True when the cell is part of a run of three or more of its type, horizontally or vertically. */
    public boolean isMatch(int row, int col) {
        int v = cell[row][col];
        if (v < 0) return false;
        int run = 1;
        for (int c = col - 1; inside(row, c) && cell[row][c] == v; c--) run++;
        for (int c = col + 1; inside(row, c) && cell[row][c] == v; c++) run++;
        if (run >= 3) return true;
        run = 1;
        for (int r = row - 1; inside(r, col) && cell[r][col] == v; r--) run++;
        for (int r = row + 1; inside(r, col) && cell[r][col] == v; r++) run++;
        return run >= 3;
    }

    public boolean hasMatch() {
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++)
                if (isMatch(r, c)) return true;
        return false;
    }

    /** Mark every cell in a match and return how many there are. The board is not changed. */
    public int findMatches(boolean[][] out) {
        int count = 0;
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++) {
                boolean m = isMatch(r, c);
                out[r][c] = m;
                if (m) count++;
            }
        return count;
    }

    /**
     * Clear all matches, drop the pieces above and refill from the top. Repeats while the refill
     * makes new matches. Returns the number of pieces cleared in total. The board is left with no
     * matches.
     */
    public int cascade(Random rnd) {
        boolean[][] mark = new boolean[rows][cols];
        int total = 0;
        while (true) {
            int n = findMatches(mark);
            if (n == 0) return total;
            total += n;
            for (int r = 0; r < rows; r++)
                for (int c = 0; c < cols; c++)
                    if (mark[r][c]) cell[r][c] = -1;
            for (int c = 0; c < cols; c++) {
                int write = rows - 1;
                for (int r = rows - 1; r >= 0; r--) {
                    if (cell[r][c] >= 0) {
                        if (write != r) {
                            cell[write][c] = cell[r][c];
                            cell[r][c] = -1;
                        }
                        write--;
                    }
                }
                for (int r = write; r >= 0; r--) cell[r][c] = rnd.nextInt(types);
            }
        }
    }

    /** True when swapping these two neighbours makes a match. The board is left unchanged. */
    public boolean canSwap(int r1, int c1, int r2, int c2) {
        if (!inside(r1, c1) || !inside(r2, c2) || !adjacent(r1, c1, r2, c2)) return false;
        if (cell[r1][c1] == cell[r2][c2]) return false;
        swap(r1, c1, r2, c2);
        boolean ok = isMatch(r1, c1) || isMatch(r2, c2);
        swap(r1, c1, r2, c2);
        return ok;
    }

    /** True when any neighbouring swap makes a match. */
    public boolean hasAnyMove() {
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++) {
                if (c + 1 < cols && canSwap(r, c, r, c + 1)) return true;
                if (r + 1 < rows && canSwap(r, c, r + 1, c)) return true;
            }
        return false;
    }

    /**
     * Try a move: swap, and when it makes no match swap back and return false. When it matches,
     * resolve the cascade and return true. The caller adds the returned cleared count to the score.
     */
    public boolean tryMove(int r1, int c1, int r2, int c2, Random rnd, int[] clearedOut) {
        if (!canSwap(r1, c1, r2, c2)) {
            clearedOut[0] = 0;
            return false;
        }
        swap(r1, c1, r2, c2);
        clearedOut[0] = cascade(rnd);
        return true;
    }

    /**
     * Permute the pieces until the board has no matches and at least one move. Returns true when a
     * reshuffle was needed (no move or a match on the board), false when the board was already fine.
     */
    public boolean reshuffleIfNeeded(Random rnd) {
        if (!hasMatch() && hasAnyMove()) return false;
        int[] flat = new int[rows * cols];
        int i = 0;
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++)
                flat[i++] = cell[r][c];
        for (int attempt = 0; attempt < 200; attempt++) {
            for (int a = flat.length - 1; a > 0; a--) {
                int b = rnd.nextInt(a + 1);
                int t = flat[a];
                flat[a] = flat[b];
                flat[b] = t;
            }
            i = 0;
            for (int r = 0; r < rows; r++)
                for (int c = 0; c < cols; c++)
                    cell[r][c] = flat[i++];
            if (!hasMatch() && hasAnyMove()) return true;
        }
        return true;
    }
}
