package io.github.eatheun.broady.arcade.breakout;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

import io.github.eatheun.broady.arcade.ArcadeGame;
import io.github.eatheun.broady.arcade.Table;
import io.github.eatheun.broady.ui.Pen;
import io.github.eatheun.broady.ui.Theme;

/** Brick Break: keep the ball up with the paddle and clear the wall. Three balls, and a new wall after each. */
public final class BreakoutGame implements ArcadeGame {
    /** The colour of each row of bricks, from the top. */
    private static final int[] ROW = {1, 3, 2, 0, 4};
    private BreakoutView view;

    @Override public void picture(Canvas c, float w, float h) {
        Pen pen = new Pen();
        float pad = 14, gap = 8, bw = (w - 2 * pad - 9 * gap) / 10, step = Math.min(32, h * 0.1f), bh = step * 0.75f;
        // The wall with a hole in the middle of it.
        for (int i = 0; i < 50; i++) {
            int col = i % 10, row = i / 10;
            if (row > 1 && Math.abs(col - 4) < row) continue;
            pen.box(c, pad + col * (bw + gap), pad + row * step, bw, bh, Math.min(6, bh / 3), Theme.PIECE[ROW[row]]);
        }
        pen.box(c, w * 0.42f, h - 26, 90, 12, 6, Theme.ACCENT);
        pen.box(c, w * 0.56f - 9, h * 0.68f - 9, 18, 18, 9, Theme.INK);
    }

    static int color(int brick) {
        return Theme.PIECE[ROW[brick / BreakoutRules.COLS]];
    }

    @Override public boolean reads(float w, float h, String kept) {
        return new BreakoutRules(w, h).read(kept);
    }

    @Override public View view(Context c, float w, float h, String kept, Table table) {
        view = new BreakoutView(c, w, h, kept, table);
        return view;
    }

    @Override public void onExit() {
        view.run(false);
    }

    @Override public String save() {
        return view.save();
    }

    @Override public void newGame() {
        view.start(null);
    }
}
