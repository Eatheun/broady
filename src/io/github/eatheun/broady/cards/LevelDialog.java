package io.github.eatheun.broady.cards;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Dialogs;
import io.github.eatheun.broady.ui.Ui;

/**
 * The level dialog: one big vertical track for volume or brightness, opened from the two buttons in
 * Home's shell.
 *
 * <p>A vertical track is what a driver's thumb expects from a wheel-side control, and it can be
 * dragged by feel without looking. The panel is drawn at design A's size and position.</p>
 */
public final class LevelDialog extends Dialog {

    /** How long, in milliseconds, a touch outside the dialog does not close it. */
    private static final int OUTSIDE_MS = 500;
    private final Track track;
    private final TextView value;

    /** Show the dialog for volume, or for brightness when volume is false, moving the level {@code src}. */
    public static LevelDialog show(Activity a, boolean volume, SliderCard.Source src) {
        LevelDialog d = Dialogs.show(a, new LevelDialog(a, volume, src));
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

        ImageView close = Ui.add(panel, Ui.icon(c, R.drawable.ic_close, Ui.TEXT2), 296, 12, 76, 76);
        close.setPadding(Env.px(20), Env.px(20), Env.px(20), Env.px(20));
        close.setContentDescription(getContext().getString(R.string.action_close));
        Ui.pressable(close, -1);
        close.setOnClickListener(v -> dismiss());

        Ui.add(panel, Ui.icon(c, volume ? R.drawable.ic_volume : R.drawable.ic_brightness, Ui.TEXT), 28, 22, 30, 30);
        String label = getContext().getString(volume ? R.string.volume : R.string.brightness);
        TextView title = Ui.add(panel, Ui.text(c, 24, Ui.bold, Ui.TEXT), 70, 22, 200, 32);
        title.setText(label);

        track = new Track(c, src, label);
        Ui.add(panel, track, 120, 80, 140, 320);

        value = Ui.add(panel, Ui.text(c, 44, Ui.bold, Ui.TEXT), 120, 412, 140, 52);
        value.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView hint = Ui.add(panel, Ui.text(c, 24, Ui.regular, Ui.TEXT2), 28, 470, 324, 32);
        hint.setGravity(Gravity.CENTER_HORIZONTAL);
        Ui.textIn(hint, getContext().getString(R.string.level_hint), 24, 324);

        track.onChange = this::showValue;
        // The second tap of a slow double tap on the bar's button lands outside: it must not close what the first opened.
        setCanceledOnTouchOutside(false);
        track.postDelayed(() -> setCanceledOnTouchOutside(true), OUTSIDE_MS);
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

    /**
     * One vertical level track: drag anywhere on it, the fill comes up from the bottom. A screen reader hears it as a
     * slider with its percent and can move it, like the Volume and Brightness sliders.
     */
    private static final class Track extends View {
        private static final float RAIL = 20f, KNOB = 44f;
        private final SliderCard.Source src;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float level;
        // True once a press has moved past the touch slop; until then the track still follows outside changes.
        private boolean dragging;
        // Where the tracked finger went down. A press released without moving past the touch slop is a tap and
        // moves the current level by at most one step; past the slop it is a drag, which starts from the level at
        // that moment and follows the finger from where it went down, so pressing the track never jumps the level.
        // When the tracked finger lifts while another stays down, the drag carries on from the other finger's
        // position, so changing fingers never moves the level either.
        private float dragStartLevel, dragStartYFraction, downY;
        private int pointer;
        private final int slop;
        Runnable onChange;

        Track(Context c, SliderCard.Source src, String label) {
            super(c);
            this.src = src;
            slop = ViewConfiguration.get(c).getScaledTouchSlop();
            level = LevelSteps.clamp(src.get());
            setContentDescription(label);
            setFocusable(true);
        }

        float value() {
            return level;
        }

        void pull() {
            if (dragging) return;
            show(LevelSteps.clamp(src.get()));
        }

        /** The choice is made: show the level the unit took, which has whole levels and never a black screen. */
        private void letGo() {
            src.release();
            pull();
            if (onChange != null) onChange.run();
        }

        /** Draw a new level, and tell a screen reader when the percent it speaks has changed. */
        private void show(float v) {
            int before = Math.round(level * 100);
            level = v;
            invalidate();
            if (Math.round(level * 100) != before) sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);
        }

        /** A level chosen on the track itself, by touch or through a screen reader. */
        private void choose(float v) {
            show(LevelSteps.clamp(v));
            src.set(level);
            if (onChange != null) onChange.run();
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float mid = w / 2f, rail = Ui.pxf(RAIL), knob = Ui.pxf(KNOB);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Ui.TRACK);
            canvas.drawRoundRect(mid - rail / 2, 0, mid + rail / 2, h, rail / 2, rail / 2, p);
            p.setColor(Ui.ACCENT);
            float top = h - level * h;
            canvas.drawRoundRect(mid - rail / 2, top, mid + rail / 2, h, rail / 2, rail / 2, p);
            float cy = Math.max(knob / 2, Math.min(h - knob / 2, top));
            canvas.drawCircle(mid, cy, knob / 2, p);
        }

        @Override public CharSequence getAccessibilityClassName() {
            return SeekBar.class.getName();
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            SliderCard.levelInfo(info, level);
        }

        @Override public void onInitializeAccessibilityEvent(AccessibilityEvent e) {
            super.onInitializeAccessibilityEvent(e);
            SliderCard.levelEvent(e, level);
        }

        @Override public boolean performAccessibilityAction(int action, Bundle args) {
            float v = SliderCard.levelFor(action, args, level, src.stepSize());
            if (Float.isNaN(v)) return super.performAccessibilityAction(action, args);
            if (LevelSteps.clamp(v) == level) return false;
            choose(v);
            letGo();
            return true;
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    dragging = false;
                    anchor(e, 0);
                    return true;
                case MotionEvent.ACTION_POINTER_UP: {
                    int up = e.getActionIndex();
                    if (e.getPointerId(up) == pointer) anchor(e, up == 0 ? 1 : 0);
                    return true;
                }
                case MotionEvent.ACTION_MOVE: {
                    int i = e.findPointerIndex(pointer);
                    if (i < 0) return true;
                    float y = e.getY(i);
                    if (!dragging) {
                        if (!LevelSteps.isDrag(downY, y, slop)) return true;
                        dragging = true;
                        dragStartLevel = level;
                    }
                    choose(LevelSteps.dragVertical(dragStartLevel, dragStartYFraction, yFraction(y)));
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (!dragging) choose(LevelSteps.tapVertical(level, dragStartYFraction, src.stepSize()));
                    dragging = false;
                    letGo();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    letGo();
                    return true;
                default:
                    return super.onTouchEvent(e);
            }
        }

        /** Track the finger at {@code index}: the drag carries on from the level now and that finger's position. */
        private void anchor(MotionEvent e, int index) {
            pointer = e.getPointerId(index);
            downY = e.getY(index);
            dragStartLevel = level;
            dragStartYFraction = yFraction(downY);
        }

        /** The finger position as a fraction of the track, measured down from the top: 0 at the top, 1 at the bottom. */
        private float yFraction(float y) {
            return y / Math.max(1f, getHeight());
        }
    }
}