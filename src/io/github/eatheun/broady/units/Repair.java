package io.github.eatheun.broady.units;

import android.content.Context;

/**
 * One thing a unit can fix from Settings, such as a GPS fix that never arrives. Settings shows one row for each of
 * {@link Unit#repairs()}: a switch for the start-up run and a button to run it by hand.
 */
public interface Repair {
    /** The name of the repair, shown in Settings. */
    String title(Context c);

    /** What the repair does, shown under its name. */
    String desc(Context c);

    /** Whether the start-up run is on. Off by default. */
    boolean enabled(Context c);

    void setEnabled(Context c, boolean on);

    /** Run the repair by hand. {@code done} runs on the UI thread when it is finished, so Settings can refresh. */
    void run(Context c, Runnable done);
}
