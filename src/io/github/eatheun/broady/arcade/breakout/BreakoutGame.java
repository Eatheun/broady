package io.github.eatheun.broady.arcade.breakout;

import android.content.Context;
import android.view.View;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.arcade.ArcadeGame;

/** Brick Break: keep the ball bouncing and clear the bricks. The view owns the rules and the loop. */
public final class BreakoutGame implements ArcadeGame {
    private BreakoutView view;

    @Override public String id() { return "breakout"; }

    @Override public int titleRes() { return R.string.arcade_breakout; }

    @Override public View view(Context c) {
        view = new BreakoutView(c);
        return view;
    }

    @Override public void onEnter() {
        if (view != null) view.startGame();
    }

    @Override public void onExit() {
        if (view != null) view.stopGame();
    }

    @Override public void setDrivingPause(boolean paused) {
        if (view != null) view.setPaused(paused);
    }
}
