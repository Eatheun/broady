package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/** The All Apps order: the apps opened last first, on a row of their own, then the rest A to Z. */
public class AppOrderTest {
    private static List<String> apps(String... keys) {
        return new ArrayList<>(Arrays.asList(keys));
    }

    private static int order(List<String> apps, String recent, int max) {
        return AppOrder.recentFirst(apps, Function.identity(), recent, max);
    }

    @Test public void theAppOpenedLastComesFirstAndOnlyOnce() {
        String r = AppOrder.opened("", "maps");
        assertEquals("maps", r);
        r = AppOrder.opened(r, "radio");
        assertEquals("radio\nmaps", r);
        assertEquals("maps\nradio", AppOrder.opened(r, "maps"));
    }

    @Test public void onlySoManyOpenedAppsAreRemembered() {
        String r = "";
        for (int i = 0; i < 50; i++) r = AppOrder.opened(r, "app" + i);
        String[] kept = r.split("\n");
        assertEquals(AppOrder.KEEP, kept.length);
        assertEquals("app49", kept[0]);
    }

    @Test public void recentAppsLeadAndTheRestStaysAToZ() {
        List<String> a = apps("calendar", "camera", "maps", "radio", "waze");
        assertEquals(2, order(a, "radio\ncamera", 6));
        assertEquals(apps("radio", "camera", "calendar", "maps", "waze"), a);
    }

    @Test public void withNothingOpenedTheListIsAToZ() {
        List<String> a = apps("calendar", "camera", "maps");
        assertEquals(0, order(a, "", 6));
        assertEquals(apps("calendar", "camera", "maps"), a);
    }

    @Test public void aRemovedOrFilteredAppTakesNoPlace() {
        List<String> a = apps("calendar", "maps", "waze");
        assertEquals(1, order(a, "gone\nwaze", 6));
        assertEquals(apps("waze", "calendar", "maps"), a);
    }

    @Test public void noMoreThanARowOfRecentApps() {
        List<String> a = apps("a", "b", "c", "d");
        assertEquals(2, order(a, "d\nc\nb", 2));
        assertEquals(apps("d", "c", "a", "b"), a);
    }

    @Test public void theAToZPartStartsOnItsOwnRow() {
        // Two recent apps: cells 0 and 1, then the rest from the second row.
        assertEquals(1, AppOrder.cell(1, 2, 6));
        assertEquals(6, AppOrder.cell(2, 2, 6));
        assertEquals(7, AppOrder.cell(3, 2, 6));
        // A full row leaves no gap, and with no recent app the list starts in the first cell.
        assertEquals(6, AppOrder.cell(6, 6, 6));
        assertEquals(0, AppOrder.cell(0, 0, 6));
        assertEquals(13, AppOrder.cell(13, 0, 6));
    }
}
