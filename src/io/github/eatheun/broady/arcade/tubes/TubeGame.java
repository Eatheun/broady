package io.github.eatheun.broady.arcade.tubes;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.arcade.ArcadeGame;
import io.github.eatheun.broady.arcade.Table;
import io.github.eatheun.broady.arcade.common.Pen;
import io.github.eatheun.broady.ui.Ui;

/** Liquid Tubes: pour until each tube is one colour. The record counts the puzzles that were solved. */
public final class TubeGame implements ArcadeGame {
    private TubeView view;

    @Override public void picture(Canvas c, float w, float h) {
        Pen pen = new Pen();
        TubeRules t = new TubeRules("000.1211122.302.........");
        float step = (w - 24) / 4, tw = Math.min(96, step - 24), unit = (h - 44) / TubeRules.LAYERS;
        for (int i = 0; i < 4; i++) tube(c, pen, t, i, 12 + step * i + (step - tw) / 2, 13, tw, unit);
    }

    /** One tube with what is in it, {@code w} wide, each layer {@code unit} high. */
    static void tube(Canvas c, Pen pen, TubeRules t, int tube, float x, float y, float w, float unit) {
        float in = 9, h = unit * TubeRules.LAYERS + 2 * in;
        int n = t.count(tube);
        for (int l = 0; l < n; l++) {
            int color = Ui.PIECE[t.colour(tube, l)];
            // A thin seam, only between two colours.
            float seam = l + 1 < n && t.colour(tube, l + 1) != t.colour(tube, l) ? 3 : 0;
            float top = y + h - in - (l + 1) * unit + seam;
            if (l == 0) pen.tube(c, x + in, top, w - 2 * in, unit - seam, color, 0);
            else pen.box(c, x + in, top, w - 2 * in, unit - seam + 1, 0, color);
        }
        pen.tube(c, x, y, w, h, Ui.TEXT3, 4);
    }

    @Override public boolean reads(float w, float h, String kept) {
        return TubeRules.read(kept) != null;
    }

    @Override public View view(Context c, float w, float h, String kept, Table table) {
        view = new TubeView(c, w, h, kept, table);
        return view;
    }

    /** Nothing in this game moves on its own. */
    @Override public void onExit() { }

    @Override public String save() {
        return view.save();
    }

    @Override public void newGame() {
        view.start(null);
    }

    @Override public int action() {
        return R.string.arcade_undo;
    }

    @Override public void onAction() {
        view.undo();
    }
}
