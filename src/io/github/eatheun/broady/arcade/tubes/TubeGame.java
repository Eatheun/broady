package io.github.eatheun.broady.arcade.tubes;

import android.content.Context;
import android.view.View;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.arcade.ArcadeGame;

/** Liquid Tubes: pour the liquid between tubes until each tube holds one colour. */
public final class TubeGame implements ArcadeGame {
    private TubeView view;

    @Override public String id() { return "tubes"; }

    @Override public int titleRes() { return R.string.arcade_tubes; }

    @Override public View view(Context c) {
        view = new TubeView(c);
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
