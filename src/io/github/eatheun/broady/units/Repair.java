package io.github.eatheun.broady.units;

import android.content.Context;

/**
 * One thing a unit can fix from Settings, such as a GPS fix that never arrives. Units offer none today and Settings
 * does not read {@link Unit#repairs} yet, so the first repair must also add its row there.
 */
public interface Repair {
    /** The name of the repair, shown in Settings. */
    String title(Context c);

    /** Run the repair. {@code done} runs when it is finished, so Settings can refresh. */
    void run(Context c, Runnable done);
}