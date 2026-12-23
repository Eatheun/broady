package io.github.eatheun.broady.core;

import android.content.Context;
import android.content.SharedPreferences;

/** Broady's preference files. Needs nothing build.sh generates, so test.sh compiles the classes that use it. */
public final class Prefs {
    private Prefs() { }

    /**
     * One of Broady's preference files, always through the application context. A context resolves a file's path, which
     * looks at the disk, the first time it is asked for that file; with one context for all of them, the files
     * HomeActivity loads off the main thread at start are never looked up on disk again.
     */
    public static SharedPreferences get(Context c, String name) {
        return c.getApplicationContext().getSharedPreferences(name, Context.MODE_PRIVATE);
    }
}
