package io.github.eatheun.broady.arcade.match3;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

import java.util.Random;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.ui.Ui;

/**
 * The Gem Swap board: tap a piece, then tap a neighbour to swap them. A swap that makes a run of
 * three or more clears, the pieces above fall and new ones drop in, and the cascade repeats until
 * nothing matches. When no move is left the board is reshuffled. Drawn with a few preallocated
 * paints and no per-frame allocation; there is no animation loop, so nothing runs off screen.
 */
public final class Match3View extends View {
    /** Piece colours, in type order. */
    private static final int[] COLOURS = {
        0xFFD94F4F, 0xFF4FA8D9, 0xFF7BC47F, 0xFFE8C547, 0xFF9B6BD9,
    };

    private final Paint piece = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cellPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();
    private final int[] cleared = new int[1];

    private Match3Board board;
    private int score;
    private int selRow = -1, selCol = -1;
    private boolean paused;

    public Match3View(Context c) {
        super(c);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Ui.pxf(4));
        ring.setColor(Ui.TEXT);
        text.setTypeface(Ui.bold);
        text.setTextSize(Ui.pxf(28) * Ui.fontScale);
        text.setColor(Ui.TEXT);
        text.setTextAlign(Paint.Align.LEFT);
        reset();
    }

    public void reset() {
        board = Match3Board.random(rnd);
        score = 0;
        selRow = selCol = -1;
        invalidate();
    }

    public void setPaused(boolean paused) {
        if (this.paused == paused) return;
        this.paused = paused;
        invalidate();
    }

    private float cellSize() {
        float w = (getWidth() - Ui.pxf(32)) / board.cols();
        float h = (getHeight() - Ui.pxf(64)) / board.rows();
        return Math.min(w, h);
    }

    private float boardLeft() {
        return (getWidth() - cellSize() * board.cols()) / 2f;
    }

    private float boardTop() {
        return Ui.pxf(48) + (getHeight() - Ui.pxf(48) - cellSize() * board.rows()) / 2f;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() != MotionEvent.ACTION_DOWN || paused) return true;
        float cs = cellSize();
        int col = (int) ((e.getX() - boardLeft()) / cs);
        int row = (int) ((e.getY() - boardTop()) / cs);
        if (!board.inside(row, col)) {
            selRow = selCol = -1;
            invalidate();
            return true;
        }
        if (selRow < 0) {
            selRow = row;
            selCol = col;
            invalidate();
            return true;
        }
        if (row == selRow && col == selCol) {
            selRow = selCol = -1;
            invalidate();
            return true;
        }
        if (board.tryMove(selRow, selCol, row, col, rnd, cleared)) {
            score += cleared[0] * 10;
            if (!board.hasAnyMove()) board.reshuffleIfNeeded(rnd);
        }
        selRow = selCol = -1;
        invalidate();
        return true;
    }

    @Override protected void onDraw(Canvas c) {
        float cs = cellSize(), left = boardLeft(), top = boardTop();
        c.drawText(getContext().getString(R.string.match3_score, score), Ui.pxf(16), Ui.pxf(36), text);
        for (int r = 0; r < board.rows(); r++) {
            for (int col = 0; col < board.cols(); col++) {
                float x = left + col * cs, y = top + r * cs;
                cellPaint.setColor(Ui.CHIP);
                c.drawRoundRect(x + 2, y + 2, x + cs - 2, y + cs - 2, Ui.pxf(10), Ui.pxf(10), cellPaint);
                int v = board.get(r, col);
                if (v >= 0) drawPiece(c, x + cs / 2f, y + cs / 2f, cs * 0.36f, v);
                if (r == selRow && col == selCol) {
                    c.drawRoundRect(x + 2, y + 2, x + cs - 2, y + cs - 2, Ui.pxf(10), Ui.pxf(10), ring);
                }
            }
        }
    }

    private void drawPiece(Canvas c, float cx, float cy, float rad, int type) {
        piece.setColor(COLOURS[type % COLOURS.length]);
        piece.setStyle(Paint.Style.FILL);
        switch (type % COLOURS.length) {
            case 0: // circle
                c.drawCircle(cx, cy, rad, piece);
                break;
            case 1: // square
                c.drawRoundRect(cx - rad, cy - rad, cx + rad, cy + rad, Ui.pxf(8), Ui.pxf(8), piece);
                break;
            case 2: // triangle
                path(cx, cy - rad, cx + rad, cy + rad * 0.8f, cx - rad, cy + rad * 0.8f);
                c.drawPath(path, piece);
                break;
            case 3: // diamond
                path(cx, cy - rad, cx + rad, cy, cx, cy + rad, cx - rad, cy);
                c.drawPath(path, piece);
                break;
            default: // star: five points
                path(cx, cy - rad, cx + rad * 0.35f, cy - rad * 0.1f, cx + rad, cy + rad * 0.3f,
                        cx + rad * 0.45f, cy + rad * 0.55f, cx + rad * 0.6f, cy + rad,
                        cx, cy + rad * 0.45f, cx - rad * 0.6f, cy + rad,
                        cx - rad * 0.45f, cy + rad * 0.55f, cx - rad, cy + rad * 0.3f,
                        cx - rad * 0.35f, cy - rad * 0.1f);
                c.drawPath(path, piece);
                break;
        }
    }

    private final Path path = new Path();

    private void path(float... points) {
        path.reset();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i + 1 < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        path.close();
    }
}
