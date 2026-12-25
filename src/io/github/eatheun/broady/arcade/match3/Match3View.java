package io.github.eatheun.broady.arcade.match3;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.Random;

import io.github.eatheun.broady.arcade.Table;
import io.github.eatheun.broady.arcade.common.GameView;
import io.github.eatheun.broady.arcade.common.Pen;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Ui;

/**
 * The board of Gem Swap: as many columns, up to ten, and rows, up to eight, as fit with cells of
 * {@link Match3Board#LEAST} units or more. Tap a piece and then the one next to it, or slide a piece that way. Frames run
 * only while pieces move; with reduced motion they do not move at all. Each kind of piece is drawn once, into a small
 * bitmap.
 */
final class Match3View extends GameView {
    /** What moves: nothing, two pieces that swap, two that do not and go back, pieces that go, and pieces that fall. */
    private static final int REST = 0, SWAP = 1, BACK = 2, GO = 3, FALL = 4;
    /** How long each takes, in seconds. */
    private static final float[] LASTS = {0, 0.14f, 0.24f, 0.16f, 0.22f};

    private final Table table;
    private final Random rnd = new Random();
    private final int cols, rows;
    private final float cell, left, top;
    private final Bitmap[] piece = new Bitmap[Match3Board.KINDS];
    private final Paint smooth = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF at = new RectF();
    private Match3Board board;
    /** The cell picked, or -1; the two cells of the move under way; which round of lined-up pieces it is on. */
    private int picked, from, to, round;
    /** The finger was put on the piece that was picked already: it slides that piece, or lets go of it when it lifts. */
    private boolean again;
    private int moving;
    /** How far that has come, from 0 to 1. */
    private float t;

    Match3View(Context c, float w, float h, String kept, Table table) {
        super(c, w, h);
        this.table = table;
        float pad = Match3Board.pad(h);
        cols = Match3Board.cols(w, h);
        rows = Match3Board.rows(h);
        cell = Math.min((w - 2 * pad) / cols, (h - 2 * pad) / rows);
        left = (w - cell * cols) / 2;
        top = (h - cell * rows) / 2;
        int px = Math.max(1, Env.px(cell));
        for (int kind = 0; kind < piece.length; kind++) {
            piece[kind] = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            Match3Game.piece(new Canvas(piece[kind]), pen, kind, px / 2f, px / 2f, px * 0.35f);
        }
        start(kept);
    }

    /** Begin with the board that was kept, or a new one. */
    void start(String kept) {
        run(false);
        moving = REST;
        picked = -1;
        board = Match3Board.read(kept, cols, rows);
        if (board == null) board = Match3Board.random(rnd, cols, rows);
        table.value(board.score);
        invalidate();
    }

    /** The board as it is once everything has come to rest, or null when nothing was scored yet. */
    String save() {
        // Pieces that are on their way out have been counted.
        if (moving == GO) board.drop(rnd);
        board.settle(rnd, round);
        if (!board.hasMove()) board.shuffle(rnd);
        scored();
        return board.score == 0 ? null : board.text();
    }

    private void scored() {
        table.value(board.score);
        table.record(board.score);
    }

    private void begin(int what) {
        moving = what;
        t = 0;
        run(what != REST);
        invalidate();
    }

    @Override protected void frame(float dt) {
        t += dt / LASTS[moving];
        if (t >= 1) next();
        invalidate();
    }

    /** What moved has arrived: go on with what follows from it. */
    private void next() {
        if (moving == BACK) {
            begin(REST);
        } else if (moving == GO) {
            board.drop(rnd);
            begin(FALL);
        } else {
            int n = board.mark();
            if (n > 0) {
                board.score += n * Match3Board.POINTS * round++;
                scored();
                begin(GO);
            } else {
                if (!board.hasMove()) board.shuffle(rnd);
                begin(REST);
                table.keep();
            }
        }
    }

    private void move(int a, int b) {
        picked = -1;
        from = a;
        to = b;
        round = 1;
        boolean ok = board.canSwap(a, b);
        if (ok) board.swap(a, b);
        begin(ok ? SWAP : BACK);
        if (Ui.reduceMotion) while (moving != REST) next();
    }

    @Override protected void touch(float x, float y, boolean down) {
        if (moving != REST) return;
        int col = (int) Math.floor((x - left) / cell), row = (int) Math.floor((y - top) / cell);
        int i = col < 0 || col >= cols || row < 0 || row >= rows ? -1 : row * cols + col;
        if (down) again = i == picked;
        if (i < 0) {
            picked = -1;
        } else if (picked >= 0 && board.neighbours(picked, i)) {
            move(picked, i);
        } else if (down) {
            picked = i;
        }
        invalidate();
    }

    @Override protected void lift(boolean cancelled) {
        if (picked >= 0 && (again || cancelled)) {
            picked = -1;
            invalidate();
        }
        again = false;
    }

    @Override protected void draw(Canvas c, Pen pen) {
        c.clipRect(left, top, left + cell * cols, top + cell * rows);
        if (picked >= 0) {
            pen.framed(c, left + picked % cols * cell + 1, top + picked / cols * cell + 1, cell - 2, cell - 2, 20,
                    Ui.SELECT_T, Ui.TEXT, 4);
        }
        for (int i = 0; i < board.cell.length; i++) {
            float x = left + i % cols * cell, y = top + i / cols * cell, less = 0;
            if ((moving == SWAP || moving == BACK) && (i == from || i == to)) {
                int other = i == from ? to : from;
                // Swapped pieces come from each other's place; the others go half way there and back.
                float off = moving == SWAP ? 1 - t : 0.5f - Math.abs(t - 0.5f);
                x += (other % cols - i % cols) * cell * off;
                y += (other / cols - i / cols) * cell * off;
            } else if (moving == GO && board.gone[i]) {
                less = cell / 2 * t;
            } else if (moving == FALL) {
                y -= board.fell[i] * cell * (1 - t * t);
            }
            at.set(x + less, y + less, x + cell - less, y + cell - less);
            c.drawBitmap(piece[board.cell[i]], null, at, smooth);
        }
    }
}
