package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The car-size defaults (F13): 76-unit touch targets and 24-unit text, whatever the density. */
public class CarSizesTest {

    /** A target reaches 76 units in both dimensions, and not one unit short in either. */
    @Test public void aTargetNeeds76UnitsInBothDimensions() {
        assertTrue(CarSizes.targetOk(76, 76, 1f));
        assertTrue(CarSizes.targetOk(96, 104, 1f));
        assertFalse(CarSizes.targetOk(75, 76, 1f));
        assertFalse(CarSizes.targetOk(76, 75, 1f));
        assertFalse(CarSizes.targetOk(48, 48, 1f));
    }

    /** The same physical size passes or fails by the density: pixels are divided by the scale. */
    @Test public void aTargetIsJudgedInUnitsNotPixels() {
        // At 1.2 pixels to the unit, 92 pixels is 76.7 units and 91 pixels is 75.8.
        assertTrue(CarSizes.targetOk(92, 92, 1.2f));
        assertFalse(CarSizes.targetOk(91, 91, 1.2f));
        // At 2 pixels to the unit a 76-unit target is 152 pixels.
        assertTrue(CarSizes.targetOk(152, 152, 2f));
        assertFalse(CarSizes.targetOk(151, 152, 2f));
    }

    /** Text reaches 24 units, and a larger text size never drops below it. */
    @Test public void textNeeds24Units() {
        assertTrue(CarSizes.textOk(24f, 1f));
        assertFalse(CarSizes.textOk(23f, 1f));
        assertFalse(CarSizes.textOk(18f, 1f));
        // The larger setting draws text at 1.2 times its base size, so a 24-unit base text is 28.8 units.
        assertTrue(CarSizes.textOk(24f * 1.2f, 1f));
        // At 1.5 pixels to the unit a 24-unit text is 36 pixels.
        assertTrue(CarSizes.textOk(36f, 1.5f));
        assertFalse(CarSizes.textOk(35f, 1.5f));
    }

    /** A zero or negative scale leaves the length as it is, rather than dividing by it. */
    @Test public void aBadScaleLeavesTheLengthAlone() {
        assertTrue(CarSizes.textOk(24f, 0f));
        assertTrue(CarSizes.targetOk(76, 76, -1f));
    }
}
