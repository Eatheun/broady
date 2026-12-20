package io.github.eatheun.broady.units;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Which unit a head unit is: from the firmware properties, or from the MCU volume value on its own. */
public class UnitChoiceTest {

    @Test public void propertyStartingALauncherMarksTheUnit() {
        assertTrue(UnitChoice.byProperty("true", () -> ""));
    }

    @Test public void theLauncherPropertyIsNotReadWhenTheFirstOneSettlesIt() {
        // Each read starts a process on a slow unit, before the home screen appears.
        assertTrue(UnitChoice.byProperty("true", () -> {
            throw new AssertionError("the launcher property was read");
        }));
    }

    @Test public void aLauncherNamedInPropertyMarksTheUnit() {
        assertTrue(UnitChoice.byProperty("false", () -> "io.github.eatheun.broady"));
        assertTrue(UnitChoice.byProperty("", () -> "com.android.launcher"));
    }

    @Test public void otherPropertyValuesDoNotMarkTheUnit() {
        assertFalse(UnitChoice.byProperty("false", () -> ""));
        assertFalse(UnitChoice.byProperty("TRUE", () -> ""));
        assertFalse(UnitChoice.byProperty("", () -> null));
        assertFalse(UnitChoice.byProperty(null, () -> "   "));
    }

    @Test public void mcuVolumeAloneMarksTheUnit() {
        // A unit can have the MCU volume value without the property, and its volume behaves the same way.
        assertTrue(UnitChoice.isNwd(false, 0));
        assertTrue(UnitChoice.isNwd(false, 40));
    }

    @Test public void neitherPropertyNorMcVolumeIsAGenericUnit() {
        assertFalse(UnitChoice.isNwd(false, -1));
    }

    @Test public void thePropertyAloneMarksTheUnitWithoutAnMcValue() {
        assertTrue(UnitChoice.isNwd(true, -1));
    }
}