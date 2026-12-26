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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;

/**
 * WMO weather codes to icon shape and text key, how long a result counts as the weather now, when the next request may
 * start, what a request that ended changes and whom it tells, and the time a reply and a city name get. descKey() returns
 * a stable key that the interface turns into a translated string.
 */
public class WeatherTest {
    private static final long MINUTE = 60_000L, HOUR = 60 * MINUTE, AT = 1_800_000_000_000L;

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
        Weather.ended(result("Hereville", 21));
        assertEquals(21, Weather.at(AT).temp);
        assertEquals(21, Weather.at(AT + 3 * HOUR - 1).temp);
        assertNull(Weather.at(AT + 3 * HOUR));
        assertNull(Weather.at(AT + 30 * 24 * HOUR));
    }

    @Test public void aClockSetBackALittleKeepsTheWeatherAndOneSetBackFarDoesNot() {
        Weather.ended(result("Hereville", 21));
        assertEquals(21, Weather.at(AT - 60_000).temp);
        assertNull(Weather.at(AT - 24 * HOUR));
    }

    @Test public void withNoWeatherToShowTheNextTryIsAMinuteLater() {
        Weather.ended(result("Hereville", 21));
        long tried = AT + 8 * HOUR;
        assertTrue(Weather.due(tried, false, 0));
        assertFalse(Weather.due(tried + MINUTE - 1, false, tried));
        assertTrue(Weather.due(tried + MINUTE, false, tried));
    }

    @Test public void weatherThatGetsTooOldAfterATryEndsTheLongerWait() {
        Weather.ended(result("Hereville", 21));
        long tried = AT + 3 * HOUR - 2 * MINUTE;
        assertFalse(Weather.due(AT + 3 * HOUR - 1, false, tried));
        assertTrue(Weather.due(AT + 3 * HOUR, false, tried));
    }

    @Test public void whileWeatherShowsTheNextTryIsFiveMinutesLater() {
        Weather.ended(result("Hereville", 21));
        long tried = AT + HOUR;
        assertFalse(Weather.due(tried + 5 * MINUTE - 1, false, tried));
        assertTrue(Weather.due(tried + 5 * MINUTE, false, tried));
    }

    @Test public void newWeatherIsAskedForAfterHalfAnHourOrInAnotherCity() {
        Weather.ended(result("Hereville", 21));
        assertFalse(Weather.due(AT + 30 * MINUTE - 1, false, AT));
        assertTrue(Weather.due(AT + 30 * MINUTE, false, AT));
        assertFalse(Weather.due(AT + MINUTE - 1, true, AT));
        assertTrue(Weather.due(AT + MINUTE, true, AT));
    }

    /** The clock of a unit that has been on for a while; the server's pause is counted on it, not by the date. */
    private static final long UP = 5 * HOUR;

    private static void refuse(long after, long clock) {
        assertFalse("asked while it is left alone", Weather.held(clock));
        Weather.answered(new Fetch.Failed("HTTP 503", 503, after), clock);
    }

    @Test public void aServerThatRefusesIsAskedLessAndLessOftenUntilItAnswers() {
        Weather.answered(null, UP);
        assertFalse("the first request after a start", Weather.held(UP));
        long clock = UP;
        for (long wait : new long[] {1, 2, 4, 8, 16, 30, 30}) {
            refuse(0, clock);
            assertTrue("asked again before " + wait + " minutes", Weather.held(clock + wait * MINUTE - 1));
            clock += wait * MINUTE;
        }
        Weather.answered(null, clock);
        refuse(0, clock);
        assertTrue(Weather.held(clock + MINUTE - 1));
        assertFalse("it answered, so this refusal counts as the first", Weather.held(clock + MINUTE));
    }

    @Test public void aServerThatSaysHowLongIsLeftAloneForThat() {
        long clock = UP;
        Weather.answered(null, clock);
        refuse(HOUR, clock);
        assertTrue(Weather.held(clock + HOUR - 1));
        assertFalse(Weather.held(clock + HOUR));
    }

    @Test public void aServerThatKeepsAskingForAShortTimeIsAskedLessAndLessOftenToo() {
        for (long after : new long[] {1000, 30_000, MINUTE}) {
            long clock = UP;
            Weather.answered(null, clock);
            for (long wait : new long[] {1, 2, 4, 8, 16, 30, 30}) {
                refuse(after, clock);
                assertTrue(after + " ms: asked again before " + wait + " minutes",
                        Weather.held(clock + wait * MINUTE - 1));
                clock += wait * MINUTE;
                assertFalse(after + " ms: still left alone after " + wait + " minutes", Weather.held(clock));
            }
        }
    }

    @Test public void aLongTimeTheServerAsksForCountsAsOneMoreRefusal() {
        long clock = UP;
        Weather.answered(null, clock);
        refuse(HOUR, clock);
        clock += HOUR;
        refuse(0, clock);
        assertTrue(Weather.held(clock + 2 * MINUTE - 1));
        assertFalse(Weather.held(clock + 2 * MINUTE));
    }

    @Test public void noInternetHoldsNothingBackOnceItReturns() {
        long clock = UP;
        Weather.answered(null, clock);
        for (int i = 0; i < 10; i++) {
            Weather.answered(new IOException("no network"), clock);
            Weather.answered(new Fetch.Failed("no whole reply in time", 0, 0), clock);
        }
        assertFalse(Weather.held(clock));
    }

    @Test public void aFailedRequestChangesNothingAndHasNothingToSave() {
        Weather.ended(result("Hereville", 21));
        assertFalse(Weather.ended(null));
        assertEquals("Hereville", Weather.at(AT).city);
        assertEquals(21, Weather.at(AT).temp);
    }

    @Test public void theNameOfAPlaceComesAndGoesWithItsWeather() {
        assertTrue(Weather.ended(result("Hereville", 21)));
        assertTrue(Weather.ended(result(null, 22)));
        assertNull("no name came with this weather, so not the old one", Weather.at(AT).city);
        assertEquals(22, Weather.at(AT).temp);
        Weather.ended(result("Farville", 3));
        assertEquals("Farville", Weather.at(AT).city);
    }

    @Test(timeout = 20_000) public void aCityNameInTimeIsUsedAndAFailedLookupGivesNone() {
        assertEquals("Hereville", Weather.name(() -> "Hereville", 10_000));
        assertNull(Weather.name(() -> {
            throw new IOException("no geocoder");
        }, 10_000));
        assertEquals("Farville", Weather.name(() -> "Farville", 10_000));
    }

    @Test(timeout = 20_000) public void aLookupThatHangsDoesNotHoldTheWeatherBack() throws Exception {
        CountDownLatch answer = new CountDownLatch(1);
        AtomicInteger others = new AtomicInteger();
        Weather.ended(result("Hereville", 21));
        try {
            String late = Weather.name(() -> {
                answer.await();
                return "Lateville";
            }, 200);
            Weather.ended(result(late, 22));
            assertEquals(22, Weather.at(AT).temp);
            assertNull("the weather shows without a name, not with the old one", Weather.at(AT).city);
            for (int i = 0; i < 3; i++) {
                assertNull(Weather.name(() -> {
                    others.incrementAndGet();
                    return "Otherville";
                }, 200));
            }
            assertEquals("lookups piled up behind one that hangs", 0, others.get());
        } finally {
            answer.countDown();
        }
        String next = null;
        while (next == null) next = Weather.name(() -> "Farville", 10_000);
        assertEquals("Farville", next);
    }

    @Test public void everyPlaceThatShowsTheWeatherIsTold() {
        int[] told = new int[2];
        Runnable bar = () -> told[0]++, card = () -> told[1]++;
        Weather.add(bar);
        Weather.add(card);
        Weather.ended(result("Hereville", 21));
        Weather.ended(null);
        Weather.remove(card);
        Weather.ended(null);
        Weather.remove(bar);
        Weather.ended(null);
        assertArrayEquals(new int[] {3, 2}, told);
    }

    /**
     * A server on this machine that sends {@code head} and then {@code drips} more bytes, one every 50 ms. It says that it
     * closes the connection: to use one again, the Java these tests run on may wait for the rest of a reply given up.
     */
    private static String fetch(String head, int drips, int limit) throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread t = new Thread(() -> {
                try (Socket s = server.accept()) {
                    s.getOutputStream().write(("HTTP/1.1 200 OK\r\nConnection: close\r\n" + head).getBytes("US-ASCII"));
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
        assertEquals("xxxx", fetch("Content-Length: 4\r\n\r\n", 4, 10_000));
    }

    @Test(timeout = 20_000) public void aReplyThatDripsIsGivenUp() throws Exception {
        assertGivenUp("Content-Length: 100\r\n\r\n");
    }

    @Test(timeout = 20_000) public void aReplyWhoseHeadersDripIsGivenUp() throws Exception {
        assertGivenUp("X-Slow: ");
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
