package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * WMO weather codes to icon shape and text key. Weather.code is shared state, so every test sets its own value
 * and puts it back afterwards. descKey() returns a stable key that the interface turns into a translated string.
 */
public class WeatherTest {

    private int saved;

    @Before public void save() {
        saved = Weather.code;
    }

    @After public void restore() {
        Weather.code = saved;
    }

    private static int kindOf(int code) {
        Weather.code = code;
        return Weather.kind();
    }

    private static String descOf(int code) {
        Weather.code = code;
        return Weather.descKey();
    }

    @Test public void noCodeMeansNone() {
        assertEquals(Weather.NONE, kindOf(-1));
        assertNull(descOf(-1));
    }

    @Test public void clearAndPartlyCloudy() {
        assertEquals(Weather.SUN, kindOf(0));
        assertEquals("clear", descOf(0));
        assertEquals(Weather.SUN, kindOf(1));
        assertEquals("clear", descOf(1));
        assertEquals(Weather.PARTLY, kindOf(2));
        assertEquals("partly", descOf(2));
    }

    @Test public void overcast() {
        assertEquals(Weather.CLOUD, kindOf(3));
        assertEquals("cloudy", descOf(3));
    }

    @Test public void fog() {
        assertEquals(Weather.FOG, kindOf(45));
        assertEquals("fog", descOf(45));
        assertEquals(Weather.FOG, kindOf(48));
        assertEquals("fog", descOf(48));
    }

    @Test public void drizzle() {
        for (int c = 51; c <= 57; c++) {
            assertEquals(Weather.RAIN, kindOf(c));
            assertEquals("drizzle", descOf(c));
        }
    }

    @Test public void drizzleStopsAtTheTopOfItsRange() {
        // 58-60 are outside the drizzle range, so they fall through to the overcast text.
        assertEquals("cloudy", descOf(58));
        assertEquals("cloudy", descOf(60));
    }

    @Test public void rainStrengths() {
        assertEquals("rain_light", descOf(61));
        assertEquals("rain_light", descOf(80));
        assertEquals("rain_moderate", descOf(63));
        assertEquals("rain_moderate", descOf(81));
        assertEquals("rain_heavy", descOf(65));
        assertEquals("rain_heavy", descOf(82));
        assertEquals("rain", descOf(66));
        assertEquals("rain", descOf(67));
        for (int c : new int[] {61, 63, 65, 66, 67, 80, 81, 82}) {
            assertEquals(Weather.RAIN, kindOf(c));
        }
    }

    @Test public void snow() {
        for (int c = 71; c <= 77; c++) {
            assertEquals(Weather.SNOW, kindOf(c));
            assertEquals("snow", descOf(c));
        }
        assertEquals(Weather.SNOW, kindOf(85));
        assertEquals("snow", descOf(85));
        assertEquals(Weather.SNOW, kindOf(86));
        assertEquals("snow", descOf(86));
    }

    @Test public void storm() {
        for (int c = 95; c <= 99; c++) {
            assertEquals(Weather.STORM, kindOf(c));
            assertEquals("thunder", descOf(c));
        }
    }

    @Test public void unlistedCodesFallBackToCloudy() {
        // A code outside the list must not leave the icon or the text empty.
        assertEquals(Weather.CLOUD, kindOf(4));
        assertEquals("cloudy", descOf(4));
        assertEquals(Weather.CLOUD, kindOf(44));
        assertEquals("cloudy", descOf(44));
    }

    @Test public void snowBoundaryIsExclusiveAbove() {
        // 78 is not snow: the upper bound is 77.
        assertEquals(Weather.RAIN, kindOf(78));
        assertEquals(Weather.SNOW, kindOf(77));
    }
}