package io.github.eatheun.broady;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.FirstRun;
import io.github.eatheun.broady.core.GrantPages;

/** What Android lets Broady do, as {@link FirstRun} bits, and Android's own pages to change that ({@link GrantPages}). */
final class Grants {
    static final int ALL = FirstRun.HOME | FirstRun.LOCATION | FirstRun.NOTIFICATIONS | FirstRun.BRIGHTNESS;

    private Grants() { }

    static int now(Context c) {
        return FirstRunCard.grants(c) | (Settings.System.canWrite(c) ? FirstRun.BRIGHTNESS : 0);
    }

    /** Open Android's page to give or take back this grant, the best one this unit has. */
    static void open(Context c, int grant) {
        String[] pages = GrantPages.of(grant, Build.VERSION.SDK_INT);
        Intent[] ways = new Intent[pages.length];
        for (int i = 0; i < ways.length; i++) ways[i] = page(c, pages[i]);
        Env.start(c, ways);
    }

    /** The page of Broady alone where Android has one. The list of all apps takes no data, and would not open with it. */
    private static Intent page(Context c, String action) {
        Intent i = new Intent(action);
        if (action.equals(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)) {
            return i.putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    new ComponentName(c, NotifListener.class).flattenToString());
        }
        return action.equals(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS) ? i
                : i.setData(Uri.parse("package:" + c.getPackageName()));
    }
}
