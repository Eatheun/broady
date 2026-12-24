package io.github.eatheun.broady.arcade.tubes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class TubeRulesTest {
    /** The tubes from the bottom layer up, and empty ones for the rest. */
    private static TubeRules tubes(String... tubes) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < TubeRules.TUBES; i++) {
            b.append(((i < tubes.length ? tubes[i] : "") + "....").substring(0, TubeRules.LAYERS));
        }
        return new TubeRules(b.toString());
    }

    @Test public void allOfOneColourOnTopPoursAtOnce() {
        TubeRules t = tubes("0111", "2");
        assertTrue(t.pour(0, 2));
        assertEquals(1, t.count(0));
        assertEquals(0, t.colour(0, 0));
        assertEquals(3, t.count(2));
        assertEquals(1, t.pours);
    }

    @Test public void onlyAsMuchAsFits() {
        TubeRules t = tubes("0111", "331", "221");
        assertTrue(t.pour(0, 1));
        assertEquals(3, t.count(0));
        assertEquals(4, t.count(1));
        assertFalse("full", t.pour(0, 1));
    }

    @Test public void onlyOntoTheSameColourOrIntoAnEmptyTube() {
        TubeRules t = tubes("01", "2", "31");
        assertFalse("another colour", t.pour(0, 1));
        assertFalse("itself", t.pour(0, 0));
        assertFalse("nothing to pour", t.pour(4, 0));
        assertTrue(t.pour(0, 2));
        assertTrue(t.pour(1, 5));
        assertEquals("a pour that is not allowed does not count", 2, t.pours);
    }

    @Test public void undoTakesPoursBackOneByOne() {
        TubeRules t = tubes("0111", "2", "331");
        String start = t.text();
        assertFalse(t.canUndo());
        t.pour(0, 2);
        String one = t.text();
        t.pour(1, 5);
        t.undo();
        assertEquals(one, t.text());
        t.undo();
        assertEquals(start, t.text());
        t.undo();
        assertEquals("nothing left to take back", start, t.text());
    }

    @Test public void solvedWhenEachTubeIsFullOfOneColour() {
        assertTrue(tubes("0000", "", "1111", "2222", "3333").solved());
        assertFalse("one colour in two tubes", tubes("000", "0", "1111").solved());
        assertFalse(tubes("0001", "1110").solved());
    }

    @Test public void knowsAPuzzleThatCannotBeSolved() {
        assertTrue(tubes("0101", "1010").solvable());
        assertFalse("no tube has room", tubes("0123", "1230", "2301", "3012", "0123", "1230").solvable());
    }

    @Test public void everyNewPuzzleIsMixedAndCanBeSolved() {
        for (int seed = 0; seed < 60; seed++) {
            TubeRules t = TubeRules.random(new Random(seed));
            assertFalse(t.solved());
            assertTrue(t.solvable());
            int[] layers = new int[TubeRules.COLOURS];
            for (int tube = 0; tube < TubeRules.TUBES; tube++) {
                for (int i = 0; i < t.count(tube); i++) layers[t.colour(tube, i)]++;
            }
            for (int n : layers) assertEquals(TubeRules.LAYERS, n);
        }
    }

    @Test public void aGameIsReadBack() {
        TubeRules t = TubeRules.random(new Random(1));
        t.pour(0, 5);
        TubeRules back = TubeRules.read(t.text());
        assertEquals(t.text(), back.text());
        assertEquals(1, back.pours);
        assertFalse("pours from before it was left stay", back.canUndo());
        assertNull(TubeRules.read(null));
        assertNull(TubeRules.read("3"));
        assertNull("a layer is missing", TubeRules.read("3,00001111222233.........."));
        assertNull("a layer hangs over an empty one", TubeRules.read("3,0.001111222233330......."));
        assertNull("a solved one is over", TubeRules.read("3,0000111122223333........"));
    }
}
