package io.github.eatheun.broady.arcade.match3;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class Match3BoardTest {
    /** A board from its rows, a digit for each piece. */
    private static Match3Board board(String... rows) {
        Match3Board b = new Match3Board(rows[0].length(), rows.length);
        for (int i = 0; i < b.cell.length; i++) b.cell[i] = rows[i / b.cols].charAt(i % b.cols) - '0';
        return b;
    }

    /** New pieces that come in this order, over and over. */
    private static Random next(int... kinds) {
        return new Random() {
            private int n;

            @Override public int nextInt(int bound) {
                return kinds[n++ % kinds.length];
            }
        };
    }

    @Test public void swapNeedsNeighboursThatLineUpThree() {
        Match3Board b = board("0100", "2033", "1412");
        assertTrue("0 comes up into the top row", b.canSwap(1, 5));
        assertFalse("nothing lines up", b.canSwap(8, 9));
        assertFalse("not neighbours", b.canSwap(0, 2));
        assertFalse("the end of one row and the start of the next", b.canSwap(3, 4));
        assertArrayEquals("asking changes nothing", board("0100", "2033", "1412").cell, b.cell);
    }

    @Test public void marksRowsColumnsAndBothAtOnce() {
        Match3Board b = board("0001", "0232", "0414");
        assertEquals("a row and a column that share a corner", 5, b.mark());
        assertTrue(b.gone[0] && b.gone[1] && b.gone[2] && b.gone[4] && b.gone[8]);
        assertEquals("two are not enough", 0, board("001", "122", "010").mark());
    }

    @Test public void piecesFallAndNewOnesComeIn() {
        Match3Board b = board("12", "34", "00", "00", "00");
        // Three of a kind down each column go.
        assertEquals(6, b.mark());
        b.drop(next(2, 1, 0));
        assertArrayEquals(board("00", "11", "22", "12", "34").cell, b.cell);
        assertArrayEquals("how far each came down", new int[] {3, 3, 3, 3, 3, 3, 3, 3, 3, 3}, b.fell);
        assertFalse("the marks are gone", b.gone[4]);
    }

    @Test public void eachRoundOfACascadeIsWorthMore() {
        // The row of 0 goes, the row of 1 stands under it, and what falls lines up again.
        Match3Board b = board("112", "000", "221");
        b.settle(next(1, 1, 1, 3, 4, 3, 2, 3, 4), 1);
        assertEquals("nothing is lined up at rest", 0, b.mark());
        assertTrue("more than the first three pieces alone: " + b.score, b.score > 3 * Match3Board.POINTS);
        Match3Board one = board("312", "000", "421");
        one.settle(next(3, 4, 0), 1);
        assertEquals(3 * Match3Board.POINTS, one.score);
        Match3Board third = board("312", "000", "421");
        third.settle(next(3, 4, 0), 3);
        assertEquals("a third round is worth three times as much", 9 * Match3Board.POINTS, third.score);
    }

    @Test public void aNewBoardHasNothingLinedUpAndAMove() {
        for (int seed = 0; seed < 200; seed++) {
            Match3Board b = Match3Board.random(new Random(seed), 3 + seed % 8, 3 + seed % 5);
            assertEquals("seed " + seed, 0, b.mark());
            assertTrue("seed " + seed, b.hasMove());
        }
    }

    @Test public void aBoardWithNoMoveIsShuffled() {
        Match3Board b = board("01234", "12340", "23401", "34012", "40123");
        assertFalse(b.hasMove());
        b.score = 70;
        int[] kinds = new int[Match3Board.KINDS];
        b.shuffle(new Random(1));
        assertTrue(b.hasMove());
        assertEquals(0, b.mark());
        for (int kind : b.cell) kinds[kind]++;
        assertArrayEquals("the same pieces, elsewhere", new int[] {5, 5, 5, 5, 5}, kinds);
        assertEquals("the score stays", 70, b.score);
    }

    @Test public void piecesThatAllowNoMoveAreDealtAgain() {
        // No order of these nine lines up three, or could.
        Match3Board b = board("001", "122", "334");
        b.shuffle(new Random(1));
        assertTrue(b.hasMove());
        assertEquals(0, b.mark());
    }

    @Test public void aLongGameNeverStops() {
        Random rnd = new Random(7);
        Match3Board b = Match3Board.random(rnd, 10, 7);
        for (int move = 0; move < 500; move++) {
            int a = rnd.nextInt(b.cell.length), c = a % b.cols + 1 < b.cols ? a + 1 : a - 1;
            if (!b.canSwap(a, c)) continue;
            int before = b.score;
            b.swap(a, c);
            b.settle(rnd, 1);
            if (!b.hasMove()) b.shuffle(rnd);
            assertTrue(b.score >= before + 3 * Match3Board.POINTS);
            assertTrue(b.hasMove());
        }
    }

    /** The fields that Solid and Column leave at 1280x720 and at 1024x600. */
    @Test public void theBoardFillsTheFieldWithCellsOfTheCarSize() {
        float[][] fields = {{872, 592}, {764, 688}, {744, 472}, {640, 568}};
        int[][] sizes = {{10, 7}, {9, 8}, {9, 6}, {8, 7}};
        for (int i = 0; i < fields.length; i++) {
            float w = fields[i][0], h = fields[i][1];
            assertEquals("columns on " + w + "x" + h, sizes[i][0], Match3Board.cols(w, h));
            assertEquals("rows on " + w + "x" + h, sizes[i][1], Match3Board.rows(h));
        }
    }

    @Test public void aGameFitsOnlyAFieldWithItsNumberOfCells() {
        String kept = Match3Board.random(new Random(3), 10, 7).text();
        assertTrue(Match3Board.fits(kept, 872, 592));
        assertTrue("a little more room", Match3Board.fits(kept, 880, 600));
        assertFalse("Column instead of Solid", Match3Board.fits(kept, 764, 688));
        assertFalse("a smaller screen", Match3Board.fits(kept, 744, 472));
        assertFalse("damaged", Match3Board.fits(kept + "0", 872, 592));
    }

    @Test public void aGameIsReadBackOnTheSameSizeOnly() {
        Match3Board b = Match3Board.random(new Random(3), 8, 6);
        b.score = 1240;
        Match3Board back = Match3Board.read(b.text(), 8, 6);
        assertArrayEquals(b.cell, back.cell);
        assertEquals(1240, back.score);
        assertNull("another screen", Match3Board.read(b.text(), 10, 7));
        assertNull(Match3Board.read(null, 8, 6));
        assertNull(Match3Board.read("", 8, 6));
        assertNull("a kind that does not exist", Match3Board.read("3x3,0,012340129", 3, 3));
        assertNull("a score past any number", Match3Board.read("3x3,99999999999,012340123", 3, 3));
        assertNull("something lined up", Match3Board.read("3x3,0,000123412", 3, 3));
    }
}
