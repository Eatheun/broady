package io.github.eatheun.broady.arcade.match3;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

import java.util.Random;

import io.github.eatheun.broady.arcade.ArcadeGame;
import io.github.eatheun.broady.arcade.Table;
import io.github.eatheun.broady.arcade.common.Pen;
import io.github.eatheun.broady.ui.Ui;

/** Gem Swap: swap two neighbours to line up three or more of a kind. There is no clock and no end. */
public final class Match3Game implements ArcadeGame {
    private Match3View view;

    @Override public void picture(Canvas c, float w, float h) {
        Pen pen = new Pen();
        int cols = 5, rows = 3;
        float cell = Math.min((w - 28) / cols, (h - 28) / rows);
        // The same picture each time.
        Match3Board b = Match3Board.random(new Random(5), cols, rows);
        for (int i = 0; i < b.cell.length; i++) {
            piece(c, pen, b.cell[i], (w - cell * cols + cell) / 2 + i % cols * cell,
                    (h - cell * rows + cell) / 2 + i / cols * cell, cell * 0.35f);
        }
    }

    /** One piece around a point: a circle, a square, a triangle, a diamond or a hexagon, each in a colour of its own. */
    static void piece(Canvas c, Pen pen, int kind, float cx, float cy, float r) {
        int color = Ui.PIECE[kind];
        if (kind == 0) pen.box(c, cx - r, cy - r, 2 * r, 2 * r, r, color);
        else if (kind == 1) pen.box(c, cx - 0.88f * r, cy - 0.88f * r, 1.76f * r, 1.76f * r, 0.24f * r, color);
        else if (kind == 2) pen.shape(c, 3, cx, cy + 0.17f * r, 0.87f * r, 0.48f * r, -90, color);
        else if (kind == 3) pen.shape(c, 4, cx, cy, 0.82f * r, 0.48f * r, 0, color);
        else pen.shape(c, 6, cx, cy, 0.78f * r, 0.48f * r, 0, color);
    }

    @Override public boolean reads(float w, float h, String kept) {
        return Match3Board.fits(kept, w, h);
    }

    @Override public View view(Context c, float w, float h, String kept, Table table) {
        view = new Match3View(c, w, h, kept, table);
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
