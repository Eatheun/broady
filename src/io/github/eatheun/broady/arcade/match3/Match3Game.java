package io.github.eatheun.broady.arcade.match3;

import android.content.Context;
import android.view.View;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.arcade.ArcadeGame;

/** Gem Swap: swap neighbouring pieces to make runs of three. The view holds the board. */
public final class Match3Game implements ArcadeGame {
    private Match3View view;

    @Override public String id() { return "match3"; }

    @Override public int titleRes() { return R.string.arcade_match3; }

    @Override public View view(Context c) {
        view = new Match3View(c);
        return view;
    }

    @Override public void onEnter() {
        if (view != null) view.reset();
    }

    @Override public void onExit() {
        // No timers or animations: nothing to release.
    }

    @Override public void setDrivingPause(boolean paused) {
        if (view != null) view.setPaused(paused);
    }
}
