package io.github.eatheun.broady.core;

import android.provider.Settings;

/**
 * Where in Android the driver gives Broady a grant or takes it back, as pure rules. An app can do neither itself: no
 * Android lets it hand back notification access or the right to change the brightness, and a plain permission it can only
 * hand back from Android 13 on, which closes the app. So Broady opens Android's own page. The home screen is not among
 * them, as each unit has its own way to change it.
 */
public final class GrantPages {
    private static final int ANDROID_11 = 30;

    private GrantPages() { }

    /**
     * Android's pages for a {@link FirstRun} grant, the best one first: a unit may lack any of them, though the last has
     * been in Android from the start.
     */
    public static String[] of(int grant, int sdk) {
        String about = Settings.ACTION_APPLICATION_DETAILS_SETTINGS;
        if (grant == FirstRun.BRIGHTNESS) return new String[] {Settings.ACTION_MANAGE_WRITE_SETTINGS, about};
        // Android has a page for one permission, but opens it only for its own apps.
        if (grant == FirstRun.LOCATION) return new String[] {about};
        String list = Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS;
        // From Android 11 there is a page for Broady alone, not only the list of all apps.
        return sdk < ANDROID_11 ? new String[] {list, about}
                : new String[] {Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS, list, about};
    }
}
