package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The car-size defaults (F13): 76-unit touch targets and 24-unit text, whatever the density. The expected pixels come
 * from how Broady sizes views: a length of u units is laid out as Math.round(u * scale) pixels (Env.px) and a text
 * size of u units is set as u * scale pixels (Env.pxf), with the scale for a screen from LayoutFile.scale.
 */
public class CarSizesTest {

    /** A target reaches 76 units in both dimensions, and not one unit short in either. */
    @Test public void aTargetNeeds76UnitsInBothDimensions() {
        assertTrue(CarSizes.targetOk(76, 76, 1f));
        assertTrue(CarSizes.targetOk(96, 104, 1f));
        assertFalse(CarSizes.targetOk(75, 76, 1f));
        assertFalse(CarSizes.targetOk(76, 75, 1f));
        assertFalse(CarSizes.targetOk(48, 48, 1f));
    }

    /**
     * A target is judged at the pixels a 76-unit length is laid out at, so a 76-unit target passes even where 76 times
     * the scale rounds down, and one pixel less fails in either dimension.
     */
    @Test public void aTargetIsJudgedAtThePixelsA76UnitLengthIsLaidOutAt() {
        // A 1280x720 screen at 240 dpi is 1.2 pixels to the unit, as 1.5 would leave it under 600 units high:
        // 76 units is 91.2 pixels, laid out as 91.
        float s = LayoutFile.scale(1280, 720, 1.5f);
        assertTrue(CarSizes.targetOk(91, 91, s));
        assertFalse(CarSizes.targetOk(90, 91, s));
        assertFalse(CarSizes.targetOk(91, 90, s));
        // 1920x1080 at 213 dpi is 1.33125 pixels to the unit: 76 units is 101.175 pixels, laid out as 101.
        s = LayoutFile.scale(1920, 1080, 1.33125f);
        assertTrue(CarSizes.targetOk(101, 101, s));
        assertFalse(CarSizes.targetOk(100, 101, s));
        // 2000x1200 at 320 dpi is 1.953125 pixels to the unit: 76 units is 148.4375 pixels, laid out as 148.
        s = LayoutFile.scale(2000, 1200, 2f);
        assertTrue(CarSizes.targetOk(148, 148, s));
        assertFalse(CarSizes.targetOk(147, 148, s));
        // At 2 pixels to the unit a 76-unit target is 152 pixels.
        assertTrue(CarSizes.targetOk(152, 152, 2f));
        assertFalse(CarSizes.targetOk(151, 152, 2f));
    }

    /** Text reaches 24 units at the size Broady sets it, and a larger text size never drops below it. */
    @Test public void textNeeds24Units() {
        assertTrue(CarSizes.textOk(24f, 1f));
        assertFalse(CarSizes.textOk(23f, 1f));
        assertFalse(CarSizes.textOk(18f, 1f));
        // The larger setting draws text at 1.2 times its base size, so a 24-unit base text is 28.8 units.
        assertTrue(CarSizes.textOk(24f * 1.2f, 1f));
        // At 1.5 pixels to the unit a 24-unit text is 36 pixels.
        assertTrue(CarSizes.textOk(36f, 1.5f));
        assertFalse(CarSizes.textOk(35f, 1.5f));
        // 1920x1080 at 320 dpi is 1.8 pixels to the unit: a 24-unit text is set at 24 times 1.8 pixels and passes,
        // and a quarter of a pixel less does not.
        float s = LayoutFile.scale(1920, 1080, 2f);
        assertTrue(CarSizes.textOk(24f * s, s));
        assertFalse(CarSizes.textOk(24f * s - 0.25f, s));
    }
}
