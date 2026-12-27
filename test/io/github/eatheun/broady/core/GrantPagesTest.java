package io.github.eatheun.broady.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Each grant opens the best page of Android's for it, and a unit without that page still has one to open. */
public class GrantPagesTest {
    private static final String ABOUT = "android.settings.APPLICATION_DETAILS_SETTINGS",
            LISTENERS = "android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS";
    /** Android 7 and 14, the oldest and the newest Broady is made for. */
    private static final int OLDEST = 24, NEWEST = 34;

    @Test public void everyGrantEndsAtThePageAboutBroady() {
        for (int grant : new int[] {FirstRun.LOCATION, FirstRun.NOTIFICATIONS, FirstRun.BRIGHTNESS}) {
            for (int sdk = OLDEST; sdk <= NEWEST; sdk++) {
                String[] pages = GrantPages.of(grant, sdk);
                assertEquals(grant + " on " + sdk, ABOUT, pages[pages.length - 1]);
            }
        }
    }

    @Test public void notificationAccessHasAPageOfItsOwnFromAndroid11() {
        assertArrayEquals(new String[] {LISTENERS, ABOUT}, GrantPages.of(FirstRun.NOTIFICATIONS, 29));
        assertArrayEquals(new String[] {"android.settings.NOTIFICATION_LISTENER_DETAIL_SETTINGS", LISTENERS, ABOUT},
                GrantPages.of(FirstRun.NOTIFICATIONS, 30));
    }

    @Test public void theBrightnessHasItsOwnPageOnEveryAndroid() {
        for (int sdk : new int[] {OLDEST, NEWEST}) {
            assertEquals("android.settings.action.MANAGE_WRITE_SETTINGS", GrantPages.of(FirstRun.BRIGHTNESS, sdk)[0]);
        }
    }
}
