package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.view.View;

/**
 * One arcade game. The host ({@link ArcadeHost}) never names a game: it asks
 * {@link ArcadeRegistry} for a game by id, builds its view when the game is opened and drops it
 * when the game is left. A game class is not loaded and no view is created until the arcade is
 * opened and the game is chosen, and {@link #onExit} must release every timer and animation so
 * nothing runs while the game is not on screen.
 */
public interface ArcadeGame {
    /** The registry id of this game, stable and unique. */
    String id();

    /** The string resource with the game's title, for the arcade list and the host's title bar. */
    int titleRes();

    /** Build this game's view. Called once, when the game is opened. */
    View view(Context c);

    /** The view is on screen now; start timers and animations here. */
    void onEnter();

    /** The view is being dropped; stop every timer and animation here. Called once per {@link #onEnter}. */
    void onExit();

    /**
     * The car is moving faster than walking pace (see {@code common.DrivingPause}). A game that
     * animates or takes input should pause while this is true. The default does nothing, which is
     * right for a game that never runs on its own.
     */
    default void setDrivingPause(boolean paused) { }
}
