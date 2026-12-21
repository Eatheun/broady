package io.github.eatheun.broady.arcade.tubes;

import static org.junit.Assert.*;

import java.util.Random;

import org.junit.Test;

public class TubeRulesTest {
    private static int[][] stacks(int... layers) {
        // Each tube is four layers, bottom first, -1 empty; groups of four.
        int[][] out = new int[layers.length / 4][4];
        for (int i = 0; i < layers.length; i++) out[i / 4][i % 4] = layers[i];
        return out;
    }

    @Test public void pourMovesTopColourUpToCapacity() {
        TubeRules p = new TubeRules(3, 4, stacks(
                1, 0, 0, 0,
                0, -1, -1, -1,
                -1, -1, -1, -1));
        // The run of three 0s on top of tube 0 pours into the single 0 in tube 1, filling it.
        assertEquals(3, p.pour(0, 1));
        assertEquals(1, p.topColour(0));
        assertEquals(4, p.count(1));
        assertEquals(0, p.topColour(1));
    }

    @Test public void pourStopsAtCapacityAndAtColourChange() {
        TubeRules p = new TubeRules(3, 4, stacks(
                0, 0, 0, 0,
                1, 1, 1, -1,
                -1, -1, -1, -1));
        // Different top colours: nothing moves.
        assertEquals(0, p.pour(0, 1));
        assertEquals(4, p.count(0));
        // Empty target takes the whole run of one colour.
        assertEquals(4, p.pour(0, 2));
        assertTrue(p.isEmpty(0));
    }

    @Test public void pourIntoFullOrSameTubeIsRefused() {
        TubeRules p = new TubeRules(2, 4, stacks(
                0, 0, 0, 0,
                0, 0, 0, 0));
        assertFalse(p.canPour(0, 1));
        assertFalse(p.canPour(0, 0));
        assertEquals(0, p.pour(0, 1));
    }

    @Test public void solvedNeedsEveryFilledTubeOneColour() {
        TubeRules done = new TubeRules(3, 4, stacks(
                0, 0, 0, 0,
                1, 1, 1, 1,
                -1, -1, -1, -1));
        assertTrue(done.isSolved());
        TubeRules mixed = new TubeRules(3, 4, stacks(
                0, 0, 0, 1,
                1, 1, 1, 1,
                -1, -1, -1, -1));
        assertFalse(mixed.isSolved());
    }

    @Test public void randomPuzzleIsUnfinishedAndPlayable() {
        for (int seed = 0; seed < 20; seed++) {
            TubeRules p = TubeRules.random(new Random(seed));
            assertFalse("seed " + seed, p.isSolved());
            int seen = 0;
            for (int t = 0; t < p.tubes(); t++) seen += p.count(t);
            assertEquals(TubeRules.CAPACITY * TubeRules.COLOURS, seen);
            // Every colour appears exactly capacity times.
            for (int colour = 0; colour < TubeRules.COLOURS; colour++) {
                int n = 0;
                for (int t = 0; t < p.tubes(); t++)
                    for (int l = 0; l < p.capacity(); l++)
                        if (p.get(t, l) == colour) n++;
                assertEquals(colour + " seed " + seed, TubeRules.CAPACITY, n);
            }
        }
    }
}
