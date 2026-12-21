package io.github.eatheun.broady.cards;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Ui;

/**
 * The level dialog: one big vertical track for volume or brightness, opened from the two buttons in
 * the top strip.
 *
 * <p>A vertical track is what a driver's thumb expects from a wheel-side control, and it can be
 * dragged by feel without looking. The panel is drawn at design A's size and position.</p>
 */
public final class LevelDialog extends Dialog {

    private final Track track;
    private final TextView value;

    /** Show the dialog for volume, or for brightness when volume is false, moving the level {@code src}. */
    public static LevelDialog show(Activity a, boolean volume, SliderCard.Source src) {
        LevelDialog d = new LevelDialog(a, volume, src);
        d.show();
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(null);
            w.setLayout(Env.px(380), Env.px(520));
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.gravity = Gravity.CENTER;
            w.setAttributes(lp);
        }
        return d;
    }

    private LevelDialog(Context c, boolean volume, SliderCard.Source src) {
        super(c);
        FrameLayout panel = new FrameLayout(c);
        panel.setBackground(Ui.over(26));
        setContentView(panel);

        ImageView close = Ui.add(panel, Ui.icon(c, R.drawable.ic_close, Ui.TEXT2), 314, 12, 48, 48);
        close.setPadding(Env.px(9), Env.px(9), Env.px(9), Env.px(9));
        close.setContentDescription(getContext().getString(R.string.action_close));
        Ui.pressable(close, -1);
        close.setOnClickListener(v -> dismiss());

        Ui.add(panel, Ui.icon(c, volume ? R.drawable.ic_volume : R.drawable.ic_brightness, Ui.TEXT), 28, 22, 30, 30);
        TextView title = Ui.add(panel, Ui.text(c, 24, Ui.bold, Ui.TEXT), 70, 22, 200, 32);
        title.setText(getContext().getString(volume ? R.string.volume : R.string.brightness));

        track = new Track(c, src);
        Ui.add(panel, track, 120, 80, 140, 320);

        value = Ui.add(panel, Ui.text(c, 44, Ui.bold, Ui.TEXT), 120, 412, 140, 52);
        value.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView hint = Ui.add(panel, Ui.text(c, 14, Ui.regular, Ui.TEXT2), 28, 470, 324, 20);
        hint.setGravity(Gravity.CENTER_HORIZONTAL);
        hint.setText(getContext().getString(R.string.level_hint));

        track.onChange = this::showValue;
        showValue();
    }

    private void showValue() {
        value.setText(Math.round(track.value() * 100) + "%");
    }

    /** The level was changed somewhere else, by the knob, the steering wheel or the system. */
    void pull() {
        track.pull();
        showValue();
    }

    /** One vertical level track: drag anywhere on it, the fill comes up from the bottom. */
    private static final class Track extends View {
        private static final float RAIL = 20f, KNOB = 44f;
        private final SliderCard.Source src;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float level;
        private boolean dragging;
        Runnable onChange;

        Track(Context c, SliderCard.Source src) {
            super(c);
            this.src = src;
            level = Math.max(0f, Math.min(1f, src.get()));
        }

        float value() {
            return level;
        }

        void pull() {
            if (dragging) return;
            level = Math.max(0f, Math.min(1f, src.get()));
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float mid = w / 2f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.TRACK);
            canvas.drawRoundRect(mid - RAIL / 2, 0, mid + RAIL / 2, h, RAIL / 2, RAIL / 2, p);
            p.setColor(Ui.ACCENT);
            float top = h - level * h;
            canvas.drawRoundRect(mid - RAIL / 2, top, mid + RAIL / 2, h, RAIL / 2, RAIL / 2, p);
            p.setColor(Color.WHITE);
            float cy = Math.max(KNOB / 2, Math.min(h - KNOB / 2, top));
            canvas.drawCircle(mid, cy, KNOB / 2, p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dragging = true;
                    move(e.getY());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    move(e.getY());
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    src.release();
                    return true;
                default:
                    return super.onTouchEvent(e);
            }
        }

        private void move(float y) {
            float h = Math.max(1f, getHeight());
            level = Math.max(0f, Math.min(1f, 1f - y / h));
            src.set(level);
            invalidate();
            if (onChange != null) onChange.run();
        }
    }
}