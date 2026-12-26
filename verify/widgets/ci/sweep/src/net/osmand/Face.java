package net.osmand;

import android.app.Activity;
import android.os.Bundle;
import android.util.Log;

/** The window of the stand-in app: empty, and it logs each time it is opened. */
public final class Face extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Log.i("Probe", "opened " + getPackageName());
    }
}
