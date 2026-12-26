package io.github.eatheun.kit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The rows and columns of a grid to pick from. */
public class GridFitTest {
    /** The last row in sight is cut, so that it is seen that there is more. */
    @Test public void aPartOfTheNextRowIsInSight() {
        for (float room : new float[] {300, 420, 480}) {
            float rows = room / GridFit.row(room);
            assertTrue(room + " has " + rows + " rows", rows >= GridFit.ROWS - 1e-3f && rows % 1 > .2f);
        }
    }

    @Test public void aRowGrowsNoHigherThanItNeeds() {
        assertEquals(150, GridFit.row(600), 0);
        assertEquals(150, GridFit.row(5000), 0);
    }

    @Test public void thereAreAsManyColumnsAsFitAndNeverNone() {
        assertEquals(5, GridFit.columns(936));
        assertEquals(4, GridFit.columns(840));
        assertEquals(1, GridFit.columns(100));
    }
}
