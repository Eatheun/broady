package io.github.eatheun.broady.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

import org.junit.Test;

/**
 * WMO weather codes to icon shape and text key, how long a result counts as the weather now, what a request that ended
 * changes and whom it tells, and the time a reply gets. descKey() returns a stable key that the interface turns into a
 * translated string.
 */
public class WeatherTest {
    private static final long HOUR = 60 * 60_000L, AT = 1_800_000_000_000L;

    private static int kindOf(int code) {
        return Weather.kind(code);
    }

    private static String descOf(int code) {
        return Weather.descKey(code);
    }

    private static Weather.Result result(String city, int temp) {
        return new Weather.Result(city, temp, 0, true, AT, 1, 10);
    }

    @Test public void oldWeatherIsNotTheWeatherNow() {
        Weather.ended(result("Hereville", 21), true);
        assertEquals(21, Weather.at(AT).temp);
        assertEquals(21, Weather.at(AT + 3 * HOUR - 1).temp);
        assertNull(Weather.at(AT + 3 * HOUR));
        assertNull(Weather.at(AT + 30 * 24 * HOUR));
    }

    @Test public void aClockSetBackALittleKeepsTheWeatherAndOneSetBackFarDoesNot() {
        Weather.ended(result("Hereville", 21), true);
        assertEquals(21, Weather.at(AT - 60_000).temp);
        assertNull(Weather.at(AT - 24 * HOUR));
    }

    @Test public void aFailedRequestChangesNothingAndHasNothingToSave() {
        Weather.ended(result("Hereville", 21), true);
        assertFalse(Weather.ended(null, true));
        assertFalse(Weather.ended(null, false));
        assertEquals("Hereville", Weather.at(AT).city);
        assertEquals(21, Weather.at(AT).temp);
    }

    @Test public void theNameOfAPlaceComesAndGoesWithItsWeather() {
        assertTrue(Weather.ended(result("Hereville", 21), true));
        assertTrue(Weather.ended(result(null, 22), false));
        assertEquals("the same place, so the same name", "Hereville", Weather.at(AT).city);
        assertEquals(22, Weather.at(AT).temp);
        Weather.ended(result(null, 2), true);
        assertNull("another place, so not the old name", Weather.at(AT).city);
        Weather.ended(result("Farville", 3), true);
        assertEquals("Farville", Weather.at(AT).city);
    }

    @Test public void everyPlaceThatShowsTheWeatherIsTold() {
        int[] told = new int[2];
        Runnable bar = () -> told[0]++, card = () -> told[1]++;
        Weather.add(bar);
        Weather.add(card);
        Weather.ended(result("Hereville", 21), true);
        Weather.ended(null, true);
        Weather.remove(card);
        Weather.ended(null, true);
        Weather.remove(bar);
        Weather.ended(null, true);
        assertArrayEquals(new int[] {3, 2}, told);
    }

    /** A server on this machine that sends {@code head} and then {@code drips} more bytes, one every 50 ms. */
    private static String fetch(String head, int drips, int limit) throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread t = new Thread(() -> {
                try (Socket s = server.accept()) {
                    s.getOutputStream().write(head.getBytes("US-ASCII"));
                    for (int i = 0; i < drips; i++) {
                        s.getOutputStream().write('x');
                        Thread.sleep(50);
                    }
                } catch (Exception closed) { }
            });
            t.start();
            return Weather.get("http://127.0.0.1:" + server.getLocalPort() + "/", limit);
        }
    }

    private static void assertGivenUp(String head) throws Exception {
        long start = System.nanoTime();
        try {
            fetch(head, 100, 500);
            fail("a reply that takes 5 s got through a limit of 0.5 s");
        } catch (IOException expected) { }
        long ms = (System.nanoTime() - start) / 1_000_000;
        assertTrue("given up after " + ms + " ms", ms < 3000);
    }

    @Test(timeout = 20_000) public void aReplyInTimeIsReadWhole() throws Exception {
        assertEquals("xxxx", fetch("HTTP/1.1 200 OK\r\nContent-Length: 4\r\n\r\n", 4, 10_000));
    }

    @Test(timeout = 20_000) public void aReplyThatDripsIsGivenUp() throws Exception {
        assertGivenUp("HTTP/1.1 200 OK\r\nContent-Length: 100\r\n\r\n");
    }

    @Test(timeout = 20_000) public void aReplyWhoseHeadersDripIsGivenUp() throws Exception {
        assertGivenUp("HTTP/1.1 200 OK\r\nX-Slow: ");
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
