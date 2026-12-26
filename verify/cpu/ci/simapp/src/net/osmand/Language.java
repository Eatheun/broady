package net.osmand;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.util.Locale;

/**
 * Changes the emulator's language, as Android's own settings do, to the {@code tag} extra. ci/screenshots.sh grants
 * what it needs: CHANGE_CONFIGURATION, WRITE_SETTINGS and the use of Android's internal classes.
 */
public final class Language extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        try {
            Class.forName("com.android.internal.app.LocalePicker").getMethod("updateLocale", Locale.class)
                    .invoke(null, Locale.forLanguageTag(i.getStringExtra("tag")));
        } catch (ReflectiveOperationException e) {
            Log.e("Sim", "the language was not changed", e);
        }
    }
}
