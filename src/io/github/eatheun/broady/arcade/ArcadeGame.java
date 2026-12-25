package io.github.eatheun.broady.arcade;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/**
 * One game. It lives in a folder of its own and is named in one place, {@link ArcadeRegistry}. The arcade makes a game
 * when it needs it and asks it for one of two things: a still picture for the list, or its field, which goes once. After
 * {@link #onExit} nothing of the game may run, and the arcade drops the game and its view.
 *
 * <p>The arcade draws all that is around the field: the name, the score, the buttons and the next turn. All lengths are
 * in units, and the field is as large as the screen allows, so a game lays itself out for the size it is given.
 * docs/ARCADE.md says how to add a game.
 */
public interface ArcadeGame {
    /** Draw a still picture of the game, {@code w} by {@code h} units, for its card in the list. No view is up for it. */
    void picture(Canvas c, float w, float h);

    /** Whether the game that was {@code kept} can be carried on with on a field {@code w} by {@code h} units. */
    boolean reads(float w, float h, String kept);

    /**
     * Build the field, {@code w} by {@code h} units, for the game that was {@code kept} when it was last left, or a new
     * one when that is null or does not read. It tells {@code table} what to show beside the field.
     */
    View view(Context c, float w, float h, String kept, Table table);

    /** The field goes: stop every timer and animation, and let go of what was registered. */
    void onExit();

    /**
     * The game as a short text to carry on from later, or null when there is nothing to carry on. Called by
     * {@link Table#keep}, after which the game goes on, and before exit.
     */
    String save();

    /** Start again: the New game button, or {@link Table#newGame}. */
    void newGame();

    /** The label of a button of the game's own beside New game, or 0 for none. */
    default int action() {
        return 0;
    }

    /** That button was tapped. */
    default void onAction() { }
}
