package io.github.eatheun.broady.arcade.breakout;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.arcade.common.GameView;
import io.github.eatheun.broady.ui.Ui;

/**
 * The Brick Break field. The static background is drawn once into a bitmap when the size
 * changes; each frame only draws the bricks, paddle and ball. The frame loop runs through
 * {@link GameView} and is stopped in {@link #stopGame}, so nothing animates off screen.
 */
public final class BreakoutView extends GameView {
    /** Brick colours, one per row. */
    private static final int[] ROW_COLOURS = {
        0xFFD94F4F, 0xFFE8C547, 0xFF7BC47F, 0xFF4FA8D9, 0xFF9B6BD9,
    };

    private BreakoutRules rules = new BreakoutRules();
    private Bitmap background;
    private boolean paused;

    public BreakoutView(Context c) {
        super(c);
        paintText.setTypeface(Ui.bold);
        paintText.setTextSize(Ui.pxf(28) * Ui.fontScale);
        paintText.setColor(Ui.TEXT);
    }

    /** Start a fresh game and the frame loop. */
    public void startGame() {
        rules.reset();
        paused = false;
        startLoop();
        invalidate();
    }

    /** Stop the frame loop; called when the game is left. */
    public void stopGame() {
        stopLoop();
        invalidate();
    }

    public void setPaused(boolean paused) {
        if (this.paused == paused) return;
        this.paused = paused;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (background != null && !background.isRecycled()) background.recycle();
        background = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(background);
        c.drawColor(Ui.CARD_B);
        // Sparse static dots, drawn once here and not per frame.
        paint.setColor(Ui.CHIP);
        for (int i = 0; i < 24; i++) {
            float x = (i * 173f + 40) % Math.max(1, w);
            float y = (i * 97f + 60) % Math.max(1, h);
            c.drawCircle(x, y, Ui.pxf(3), paint);
        }
        invalidate();
    }

    @Override protected void onFrame(long elapsedNanos) {
        if (paused || rules.isOver()) return;
        rules.step(Math.min(0.033f, elapsedNanos / 1_000_000_000f));
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float centre = e.getX() / getWidth() * BreakoutRules.W;
        if (e.getAction() == MotionEvent.ACTION_DOWN && rules.isOver()) {
            startGame();
            return true;
        }
        if (e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE) {
            rules.movePaddle(centre);
            invalidate();
        }
        return true;
    }

    @Override protected void onDraw(Canvas c) {
        if (background != null) c.drawBitmap(background, 0, 0, null);
        float sx = getWidth() / BreakoutRules.W, sy = getHeight() / BreakoutRules.H;
        c.save();
        c.scale(sx, sy);
        for (int r = 0; r < BreakoutRules.ROWS; r++) {
            for (int col = 0; col < BreakoutRules.COLS; col++) {
                if (!rules.brickAt(r, col)) continue;
                rect.set(BreakoutRules.brickX(col), BreakoutRules.brickY(r),
                        BreakoutRules.brickX(col) + BreakoutRules.brickW(),
                        BreakoutRules.brickY(r) + BreakoutRules.BRICK_H);
                paint.setColor(ROW_COLOURS[r % ROW_COLOURS.length]);
                c.drawRoundRect(rect, Ui.pxf(8), Ui.pxf(8), paint);
            }
        }
        paint.setColor(Ui.ACCENT);
        rect.set(rules.paddleX(), BreakoutRules.PADDLE_Y,
                rules.paddleX() + BreakoutRules.PADDLE_W, BreakoutRules.PADDLE_Y + BreakoutRules.PADDLE_H);
        c.drawRoundRect(rect, Ui.pxf(9), Ui.pxf(9), paint);
        paint.setColor(Ui.TEXT);
        c.drawCircle(rules.ballX(), rules.ballY(), BreakoutRules.BALL_R, paint);
        c.restore();
        paintText.setColor(Ui.TEXT);
        c.drawText(getContext().getString(R.string.breakout_score, rules.score()), Ui.pxf(16), Ui.pxf(36), paintText);
        paintText.setTextAlign(Paint.Align.RIGHT);
        c.drawText(getContext().getString(R.string.breakout_lives, rules.lives()),
                getWidth() - Ui.pxf(16), Ui.pxf(36), paintText);
        paintText.setTextAlign(Paint.Align.LEFT);
        if (rules.isOver()) {
            paintText.setTextAlign(Paint.Align.CENTER);
            paintText.setTextSize(Ui.pxf(44) * Ui.fontScale);
            c.drawText(rules.bricksLeft() ? getContext().getString(R.string.breakout_game_over)
                    : getContext().getString(R.string.breakout_score, rules.score()),
                    getWidth() / 2f, getHeight() / 2f, paintText);
            paintText.setTextSize(Ui.pxf(28) * Ui.fontScale);
            c.drawText(getContext().getString(R.string.breakout_new_game),
                    getWidth() / 2f, getHeight() / 2f + Ui.pxf(52), paintText);
            paintText.setTextAlign(Paint.Align.LEFT);
        }
    }
}
