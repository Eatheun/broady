package io.github.eatheun.broady.arcade.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Choreographer;
import android.view.View;

/**
 * A game view that animates through {@link Choreographer} instead of a thread or a Handler, so
 * frames only run while the view is on screen. The paints, rect and path are fields: drawing a
 * frame allocates nothing. {@link #stopLoop} cancels the pending frame, so a game that leaves
 * the screen animates no more; the owning game calls it from {@code onExit}.
 */
public abstract class GameView extends View {
    protected final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    protected final Paint paint2 = new Paint(Paint.ANTI_ALIAS_FLAG);
    protected final Paint paintText = new Paint(Paint.ANTI_ALIAS_FLAG);
    protected final RectF rect = new RectF();
    protected final Path path = new Path();

    private final Choreographer.FrameCallback frame = new Choreographer.FrameCallback() {
        @Override public void doFrame(long frameTimeNanos) {
            if (!running) return;
            onFrame(lastFrameNanos == 0 ? 16_666_667L : frameTimeNanos - lastFrameNanos);
            lastFrameNanos = frameTimeNanos;
            invalidate();
            if (running) Choreographer.getInstance().postFrameCallback(this);
        }
    };

    private boolean running;
    private long lastFrameNanos;

    protected GameView(Context c) {
        super(c);
        // Game boards keep their own left-to-right shape in a right-to-left layout.
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
    }

    /** Start the frame loop; a no-op when it is already running. */
    protected final void startLoop() {
        if (running) return;
        running = true;
        lastFrameNanos = 0;
        Choreographer.getInstance().postFrameCallback(frame);
    }

    /** Stop the frame loop and cancel the pending frame. */
    protected final void stopLoop() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(frame);
    }

    protected final boolean isRunning() { return running; }

    /** One frame; {@code elapsedNanos} is the time since the previous frame. */
    protected abstract void onFrame(long elapsedNanos);

    @Override protected abstract void onDraw(Canvas canvas);
}
