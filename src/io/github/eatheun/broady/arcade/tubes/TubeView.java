package io.github.eatheun.broady.arcade.tubes;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.Random;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Ui;

/**
 * The Liquid Tubes puzzle: tap a tube to select it, tap another to pour into it. The view holds
 * the puzzle and the move count; the rules live in {@link TubeRules}. A New game button sits
 * under the tubes. No animation loop: the view redraws only on a tap.
 */
public final class TubeView extends FrameLayout {
    private static final int[] COLOURS = {
        0xFFD94F4F, 0xFF4FA8D9, 0xFF7BC47F, 0xFFE8C547, 0xFF9B6BD9, 0xFF4FD9C0,
    };

    private final Paint liquid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glass = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random rnd = new Random();
    private final Board board;

    private TubeRules puzzle;
    private int selected = -1, moves;
    private boolean paused;

    public TubeView(Context c) {
        super(c);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        glass.setStyle(Paint.Style.STROKE);
        glass.setStrokeWidth(Ui.pxf(3));
        glass.setColor(Ui.STROKE);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Ui.pxf(5));
        ring.setColor(Ui.ACCENT);
        text.setTypeface(Ui.bold);
        text.setTextSize(Ui.pxf(28) * Ui.fontScale);
        text.setColor(Ui.TEXT);
        text.setTextAlign(Paint.Align.LEFT);
        board = new Board(c);
        // FrameLayout ignores layout_weight; the board fills the frame and the button overlays it.
        addView(board, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView newGame = Ui.text(c, 22, Ui.medium, Ui.TEXT);
        newGame.setText(c.getString(R.string.tubes_new_game));
        newGame.setGravity(Gravity.CENTER);
        newGame.setContentDescription(c.getString(R.string.tubes_new_game));
        Ui.pressable(newGame, 22);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Env.px(220), Env.px(56));
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = Env.px(16);
        addView(newGame, lp);
        newGame.setOnClickListener(v -> reset());
        reset();
    }

    public void reset() {
        puzzle = TubeRules.random(rnd);
        selected = -1;
        moves = 0;
        paused = false;
        board.invalidate();
    }

    public void setPaused(boolean paused) {
        if (this.paused == paused) return;
        this.paused = paused;
        board.invalidate();
    }

    private void tap(int tube) {
        if (paused || tube < 0 || tube >= puzzle.tubes()) return;
        if (selected < 0 || selected == tube) {
            selected = tube == selected ? -1 : tube;
        } else {
            if (puzzle.pour(selected, tube) > 0) moves++;
            selected = -1;
        }
        board.invalidate();
    }

    /** The tubes themselves: drawn in the top part of the frame, above the New game button. */
    private final class Board extends View {
        Board(Context c) { super(c); }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() != MotionEvent.ACTION_DOWN) return true;
            tap(tubeAt(e.getX(), e.getY()));
            return true;
        }

        private int tubeAt(float x, float y) {
            float[] geo = geometry();
            int slot = (int) ((x - geo[0]) / geo[2]);
            return slot >= 0 && slot < puzzle.tubes() && y >= geo[1] && y <= geo[1] + geo[3] ? slot : -1;
        }

        /** {left, top, pitch, height} of the tubes in this view's pixels. */
        private float[] geometry() {
            float h = Math.min(getHeight() - Ui.pxf(24), Ui.pxf(360));
            float w = Math.min(Ui.pxf(120), (getWidth() - Ui.pxf(48)) / puzzle.tubes());
            float total = w * puzzle.tubes() + (puzzle.tubes() - 1) * Ui.pxf(24);
            return new float[] {(getWidth() - total) / 2f, Ui.pxf(12), w + Ui.pxf(24), h};
        }

        @Override protected void onDraw(Canvas c) {
            float[] geo = geometry();
            float w = geo[2] - Ui.pxf(24), top = geo[1], h = geo[3];
            c.drawText(getContext().getString(R.string.tubes_moves, moves), Ui.pxf(16), Ui.pxf(36), text);
            if (puzzle.isSolved()) {
                text.setTextAlign(Paint.Align.RIGHT);
                c.drawText(getContext().getString(R.string.tubes_solved),
                        getWidth() - Ui.pxf(16), Ui.pxf(36), text);
                text.setTextAlign(Paint.Align.LEFT);
            }
            for (int t = 0; t < puzzle.tubes(); t++) {
                float x = geo[0] + t * geo[2];
                float layerH = h / puzzle.capacity();
                for (int l = 0; l < puzzle.count(t); l++) {
                    int colour = puzzle.get(t, l);
                    if (colour < 0) continue;
                    liquid.setColor(COLOURS[colour % COLOURS.length]);
                    c.drawRoundRect(x + Ui.pxf(4), top + h - (l + 1) * layerH,
                            x + w - Ui.pxf(4), top + h - l * layerH, Ui.pxf(6), Ui.pxf(6), liquid);
                }
                c.drawRoundRect(x, top, x + w, top + h, Ui.pxf(16), Ui.pxf(16), glass);
                if (t == selected) c.drawRoundRect(x - Ui.pxf(4), top - Ui.pxf(4),
                        x + w + Ui.pxf(4), top + h + Ui.pxf(4), Ui.pxf(18), Ui.pxf(18), ring);
            }
        }
    }
}
