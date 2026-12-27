package io.github.eatheun.broady.arcade.common;

import android.content.Context;
import android.graphics.Canvas;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.widget.FrameLayout;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Pen;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.ui.Words;
import io.github.eatheun.kit.Style;

/**
 * The field of a game: drawn and touched in units, and moved by the screen's own frames. Frames run only between
 * {@link #run run(true)} and {@link #run run(false)}, so a game asks for them just while something moves, and its
 * {@code onExit} stops them. It keeps its left and right in every language, as the player controls do.
 */
public abstract class GameView extends FrameLayout implements Choreographer.FrameCallback {
    /** The longest step a frame may take, in seconds: after a hitch the game goes on slower, not further. */
    private static final float LONGEST = 0.05f;

    protected final Pen pen = new Pen();
    /** The size of the field in units. */
    protected final float w, h;
    /** The game wants frames, and they run. */
    private boolean wanted, running;
    private long last;

    protected GameView(Context c, float w, float h) {
        super(c);
        this.w = w;
        this.h = h;
        setWillNotDraw(false);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
    }

    /** Start or stop the frames. While a dialog or another app has the front they wait, and go on after it. */
    public final void run(boolean on) {
        wanted = on;
        frames();
    }

    private void frames() {
        boolean on = wanted && hasWindowFocus();
        if (on == running) return;
        running = on;
        last = 0;
        if (on) Choreographer.getInstance().postFrameCallback(this);
        else Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override public final void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        frames();
    }

    @Override public final void doFrame(long now) {
        if (!running) return;
        Choreographer.getInstance().postFrameCallback(this);
        float dt = last == 0 ? 0 : Math.min(LONGEST, (now - last) / 1e9f);
        last = now;
        frame(dt);
    }

    /** Move on by {@code dt} seconds. */
    protected void frame(float dt) { }

    /** Draw the field, in units. */
    protected abstract void draw(Canvas c, Pen pen);

    /** A finger is on the field, in units; {@code down} when it was just put there. */
    protected abstract void touch(float x, float y, boolean down);

    /** The finger left the field, or the system took the touch away, which is {@code cancelled}. */
    protected void lift(boolean cancelled) { }

    @Override protected final void onDraw(Canvas c) {
        c.save();
        c.scale(Env.s, Env.s);
        draw(c, pen);
        c.restore();
    }

    @Override public final boolean onTouchEvent(MotionEvent e) {
        int what = e.getActionMasked();
        if (what == MotionEvent.ACTION_DOWN || what == MotionEvent.ACTION_MOVE) {
            touch(e.getX() / Env.s, e.getY() / Env.s, what == MotionEvent.ACTION_DOWN);
        } else if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) {
            lift(what == MotionEvent.ACTION_CANCEL);
        }
        return true;
    }

    /** What is said over a game that ended: a tap starts the next one. */
    protected final void ended(Canvas c, int title, int next) {
        pen.framed(c, w / 2 - 230, h / 2 - 80, 460, 160, Style.BUTTON_CORNER, Theme.WELL_2, Theme.EDGE, 2);
        pen.text(c, getContext().getString(title), w / 2, h / 2 - 26, 44, Words.bold, Theme.INK, 420);
        pen.text(c, getContext().getString(next), w / 2, h / 2 + 34, 24, Words.regular, Theme.INK_2, 420);
    }
}
