package io.github.eatheun.broady.arcade.breakout;

import android.content.Context;
import android.graphics.Canvas;
import android.view.Gravity;
import android.view.View;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.arcade.Table;
import io.github.eatheun.broady.arcade.common.GameView;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Pen;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;

/**
 * The field of Brick Break. The ball and the paddle are two small views that are only moved, so a frame draws nothing
 * again: the wall and the strip are drawn when a brick goes. Frames run only while the ball flies.
 */
final class BreakoutView extends GameView {
    /** The longest a brick that went waits to be written down while the ball flies, in seconds. */
    private static final float KEEP = 2;

    private final Table table;
    private final BreakoutRules rules;
    private final View ball, paddle;
    /** For how long there has been something to write down, in seconds, or -1 when there is nothing. */
    private float unkept = -1;

    BreakoutView(Context c, float w, float h, String kept, Table table) {
        super(c, w, h);
        this.table = table;
        rules = new BreakoutRules(w, h);
        paddle = part(BreakoutRules.PADDLE_W, BreakoutRules.PADDLE_H, Theme.ACCENT);
        ball = part(2 * BreakoutRules.R, 2 * BreakoutRules.R, Theme.INK);
        start(kept);
    }

    private View part(float w, float h, int color) {
        Pen pen = new Pen();
        View v = new View(getContext()) {
            @Override protected void onDraw(Canvas c) {
                pen.box(c, 0, 0, getWidth(), getHeight(), getHeight() / 2f, color);
            }
        };
        addView(v, new LayoutParams(Env.px(w), Env.px(h), Gravity.LEFT | Gravity.TOP));
        return v;
    }

    /** Begin with the game that was kept, or a new one; the ball waits for a touch. */
    void start(String kept) {
        unkept = -1;
        rules.start();
        rules.read(kept);
        rules.move(w / 2);
        show();
    }

    String save() {
        boolean fresh = rules.score == 0 && rules.balls == BreakoutRules.BALLS;
        return rules.over() || fresh ? null : rules.text();
    }

    /** The bricks or the balls changed. */
    private void show() {
        table.value(rules.score);
        table.record(rules.score);
        table.left(rules.balls, BreakoutRules.BALLS);
        run(!rules.held);
        ball.setVisibility(rules.over() ? INVISIBLE : VISIBLE);
        place();
        invalidate();
    }

    private void place() {
        paddle.setTranslationX(Env.pxf(rules.paddle));
        paddle.setTranslationY(Env.pxf(rules.paddleY));
        ball.setTranslationX(Env.pxf(rules.x - BreakoutRules.R));
        ball.setTranslationY(Env.pxf(rules.y - BreakoutRules.R));
    }

    @Override protected void frame(float dt) {
        if (rules.step(dt) == BreakoutRules.NOTHING) {
            place();
        } else {
            show();
            if (unkept < 0) unkept = 0;
        }
        if (unkept < 0) return;
        unkept += dt;
        // Bricks can go several times a second, so they are written down together.
        if (rules.held || unkept >= KEEP) {
            unkept = -1;
            table.keep();
        }
    }

    @Override protected void touch(float x, float y, boolean down) {
        if (rules.over()) {
            if (down) table.newGame();
            return;
        }
        rules.move(x);
        if (down && rules.held) {
            rules.launch();
            run(true);
        }
        place();
    }

    @Override protected void draw(Canvas c, Pen pen) {
        for (int i = 0; i < rules.brick.length; i++) {
            if (!rules.brick[i]) continue;
            pen.box(c, rules.brickX(i), rules.brickY(i), rules.brickW, rules.brickH, 8, BreakoutGame.color(i));
        }
        float strip = h - BreakoutRules.STRIP - 10, middle = strip + BreakoutRules.STRIP / 2;
        pen.framed(c, 12, strip, w - 24, BreakoutRules.STRIP, 20, Theme.WELL_2, Theme.EDGE, 2);
        pen.text(c, getContext().getString(R.string.breakout_slide), w / 2, middle, 24, Words.medium, Theme.INK_2, w - 200);
        pen.arrow(c, 52, middle, 22, 90, Theme.INK_2);
        pen.arrow(c, w - 52, middle, 22, -90, Theme.INK_2);
        if (rules.over()) ended(c, R.string.breakout_over, R.string.arcade_again);
    }
}
