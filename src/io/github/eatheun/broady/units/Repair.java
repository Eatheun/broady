package io.github.eatheun.broady.units;

import android.content.Context;

/**
 * One thing a unit can fix from Settings, such as a GPS fix that never arrives. Units offer none today; the
 * interface is here so a unit can add one without changing anything else.
 */
public interface Repair {
    /** The name of the repair, shown in Settings. */
    String title(Context c);

    /** Run the repair. {@code done} runs when it is finished, so Settings can refresh. */
    void run(Context c, Runnable done);
}