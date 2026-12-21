package io.github.eatheun.broady.arcade.match3;

import static org.junit.Assert.*;

import java.util.Random;

import org.junit.Test;

public class Match3BoardTest {
    private static Match3Board board(int[][] cells) {
        return new Match3Board(cells.length, cells[0].length, 5, cells);
    }

    @Test public void swapMakesMatchAndClears() {
        // Row 0 is 0,0,1 and row 1 has a 0 under the 1: swapping makes 0,0,0.
        int[][] cells = {
            {0, 0, 1, 2, 3, 4, 0, 1},
            {2, 3, 0, 4, 1, 2, 3, 4},
            {3, 4, 2, 0, 3, 4, 1, 2},
            {4, 1, 3, 2, 4, 0, 2, 3},
            {1, 2, 4, 3, 0, 1, 4, 0},
            {2, 0, 1, 4, 2, 3, 0, 1},
            {3, 1, 2, 0, 1, 4, 2, 3},
            {4, 2, 3, 1, 3, 0, 4, 2},
        };
        Match3Board b = board(cells);
        assertFalse(b.hasMatch());
        assertTrue(b.canSwap(0, 2, 1, 2));
        int[] cleared = new int[1];
        assertTrue(b.tryMove(0, 2, 1, 2, new Random(1), cleared));
        assertEquals(3, cleared[0]);
        assertFalse(b.hasMatch());
    }

    @Test public void swapWithoutMatchSwapsBack() {
        Match3Board b = Match3Board.random(new Random(42));
        // Find a neighbouring pair whose swap makes no match.
        outer:
        for (int r = 0; r < b.rows(); r++)
            for (int c = 0; c < b.cols(); c++) {
                if (c + 1 < b.cols() && !b.canSwap(r, c, r, c + 1)) {
                    int a = b.get(r, c), d = b.get(r, c + 1);
                    int[] cleared = new int[1];
                    assertFalse(b.tryMove(r, c, r, c + 1, new Random(1), cleared));
                    assertEquals(a, b.get(r, c));
                    assertEquals(d, b.get(r, c + 1));
                    assertEquals(0, cleared[0]);
                    break outer;
                }
            }
    }

    @Test public void cascadeClearsAndRefills() {
        int[][] cells = {
            {0, 0, 0, 2, 3, 4, 0, 1},
            {2, 3, 4, 0, 1, 2, 3, 4},
            {3, 4, 2, 3, 4, 0, 1, 2},
            {4, 1, 3, 2, 4, 0, 2, 3},
            {1, 2, 4, 3, 0, 1, 4, 0},
            {2, 0, 1, 4, 2, 3, 0, 1},
            {3, 1, 2, 0, 1, 4, 2, 3},
            {4, 2, 3, 1, 3, 0, 4, 2},
        };
        Match3Board b = board(cells);
        assertTrue(b.hasMatch());
        int cleared = b.cascade(new Random(7));
        assertTrue(cleared >= 3);
        assertFalse(b.hasMatch());
    }

    @Test public void randomBoardHasNoMatchAndAMove() {
        for (int seed = 0; seed < 20; seed++) {
            Match3Board b = Match3Board.random(new Random(seed));
            assertFalse("seed " + seed, b.hasMatch());
            assertTrue("seed " + seed, b.hasAnyMove());
        }
    }

    @Test public void noMoveBoardReshuffles() {
        // (2r + c) % 5 has no run of three, and no single swap makes one: swapping neighbours
        // only ever moves values by 1 or 2 in the pattern, never by 0.
        int[][] cells = new int[8][8];
        for (int r = 0; r < 8; r++)
            for (int c = 0; c < 8; c++)
                cells[r][c] = (2 * r + c) % 5;
        Match3Board b = board(cells);
        assertFalse(b.hasMatch());
        assertFalse(b.hasAnyMove());
        assertTrue(b.reshuffleIfNeeded(new Random(3)));
        assertFalse(b.hasMatch());
        assertTrue(b.hasAnyMove());
    }

    @Test public void reshuffleKeepsBoardThatIsFine() {
        Match3Board b = Match3Board.random(new Random(9));
        assertFalse(b.reshuffleIfNeeded(new Random(9)));
    }

    @Test public void nonAdjacentSwapIsRefused() {
        Match3Board b = Match3Board.random(new Random(5));
        assertFalse(b.canSwap(0, 0, 0, 2));
        assertFalse(b.canSwap(0, 0, 1, 1));
    }
}
