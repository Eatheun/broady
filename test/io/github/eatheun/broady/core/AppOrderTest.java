package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The All Apps order: the apps opened last first, then the rest A to Z. */
public class AppOrderTest {
    private static List<String> apps(String... keys) {
        return new ArrayList<>(Arrays.asList(keys));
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
        AppOrder.recentFirst(a, "radio\ncamera", 6);
        assertEquals(apps("radio", "camera", "calendar", "maps", "waze"), a);
    }

    @Test public void withNothingOpenedTheListIsAToZ() {
        List<String> a = apps("calendar", "camera", "maps");
        AppOrder.recentFirst(a, "", 6);
        assertEquals(apps("calendar", "camera", "maps"), a);
    }

    @Test public void aRemovedOrFilteredAppTakesNoPlace() {
        List<String> a = apps("calendar", "maps", "waze");
        AppOrder.recentFirst(a, "gone\nwaze", 6);
        assertEquals(apps("waze", "calendar", "maps"), a);
    }

    @Test public void noMoreThanTheMostAllowedLead() {
        List<String> a = apps("a", "b", "c", "d");
        AppOrder.recentFirst(a, "d\nc\nb", 2);
        assertEquals(apps("d", "c", "a", "b"), a);
    }
}
