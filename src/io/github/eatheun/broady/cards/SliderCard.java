package io.github.eatheun.broady.cards;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.ui.Ui;
import io.github.eatheun.broady.units.Units;

/** The Volume and Brightness slider card. Its value follows changes made elsewhere (physical buttons, the system). */
public final class SliderCard extends FrameLayout {
    /** The 0..1 value source the slider controls. */
    public interface Source {
        /** The level the unit is at, or the one asked for while it is still on its way there. */
        public float get();

        public void set(float v);

        /** One step of this unit ({@link LevelSteps#step}). */
        public float stepSize();

        public void release();

        public void watch(Runnable changed);

        public void unwatch();
    }

    /** Wide enough for "100%" at 24 units. */
    private static final float PCT_W = 64;
    private final Source src;
    private final Slider slider;
    private final TextView pct;
    private final Runnable changed = this::follow;
    private boolean visible;

    public SliderCard(Context c, int icon, String label, Source source) {
        super(c);
        src = source;
        setBackground(Ui.card());
        Ui.add(this, Ui.icon(c, icon, Ui.TEXT), 20, 25, 36, 36);
        TextView l = Ui.add(this, Ui.text(c, 24, Ui.medium, Ui.TEXT), 72, 4, 200, 32);
        l.setText(label);
        // A 76-unit tall touch target under the label, with the track and knob through its middle.
        slider = Ui.add(this, new Slider(c), 64, 14, 205, 76);
        // Spoken name and a proper adjustable role, so a screen reader can hear and move it.
        slider.setContentDescription(label);
        slider.setFocusable(true);
        pct = Ui.add(this, Ui.text(c, 24, Ui.medium, Ui.TEXT), 272, 34, PCT_W, 36);
        pct.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        slider.listener = new Slider.Listener() {
            @Override public void onChange(float v) {
                src.set(v);
                showPct(v);
            }

            @Override public void onRelease() {
                src.release();
                // The unit keeps whole levels, and no black screen, so it may not be at the level the finger left.
                pull();
            }

            @Override public float stepSize() {
                return src.stepSize();
            }
        };
        pull();
    }

    /** The level changed elsewhere: it is shown only while the card can be seen, and once when it comes up. */
    private void follow() {
        if (visible) pull();
    }

    private void pull() {
        if (slider.dragging) return;
        float v = LevelSteps.clamp(src.get());
        slider.set(v);
        showPct(v);
    }

    private void showPct(float v) {
        Ui.textIn(pct, Math.round(v * 100) + "%", 24, PCT_W);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        src.watch(changed);
    }

    /** The shell of another screen may have moved the level while Home was hidden. */
    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        visible = v;
        follow();
    }

    @Override protected void onDetachedFromWindow() {
        src.unwatch();
        super.onDetachedFromWindow();
    }

    /**
     * Volume. The value source comes from the unit of this head unit ({@link Units}): the media volume on an ordinary
     * unit, and the knob value on a firmware that keeps the real volume out of Android.
     */
    public static SliderCard volume(Context c) {
        return new SliderCard(c, R.drawable.ic_volume, c.getString(R.string.volume), Units.get(c).volume(c));
    }

    /** A level control's adjustable role for a screen reader: its 0..100 range and the actions that move it. */
    static void levelInfo(AccessibilityNodeInfo info, float value) {
        info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(
                AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, 0f, 100f, Math.round(value * 100)));
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
        if (value < 1f) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
        if (value > 0f) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
    }

    /** The level as a position out of 100, like the visible percent. */
    static void levelEvent(AccessibilityEvent e, float value) {
        e.setItemCount(100);
        e.setCurrentItemIndex(Math.round(value * 100));
    }

    /** The level a screen reader action asks for, or NaN when the action does not move the level. */
    static float levelFor(int action, Bundle args, float value, float step) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) return value + step;
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return value - step;
        if (action == android.R.id.accessibilityActionSetProgress && args != null) {
            return args.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, value * 100) / 100f;
        }
        return Float.NaN;
    }

    /** Screen brightness, from the unit of this head unit ({@link Units}). */
    public static SliderCard brightness(Activity a) {
        return new SliderCard(a, R.drawable.ic_brightness, a.getString(R.string.brightness),
                Units.get(a).brightness(a));
    }

    /** The slider: a track, a fill in the accent, and a knob with a gap around it. */
    public static final class Slider extends View {
        public interface Listener {
            public void onChange(float v);

            public void onRelease();

            public float stepSize();
        }

        public Listener listener;
        /** True once a press has moved past the touch slop; until then the slider still follows outside changes. */
        public boolean dragging;
        private float value;
        // Where the tracked finger went down. A press released without moving past the touch slop is a tap and
        // moves the current level by at most one step; past the slop it is a drag, which starts from the level at
        // that moment and follows the finger from where it went down, so pressing the bar never jumps the level.
        // When the tracked finger lifts while another stays down, the drag carries on from the other finger's
        // position, so changing fingers never moves the level either.
        private float dragStartValue, dragStartFraction, downX;
        private int pointer;
        private final int slop;
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);

        public Slider(Context c) {
            super(c);
            slop = ViewConfiguration.get(c).getScaledTouchSlop();
            track.setColor(Ui.TRACK);
            knob.setColor(Ui.ACCENT);
            ring.setColor(Ui.CARD_B);
        }

        public void set(float v) {
            if (dragging || v == value) return;
            show(v);
        }

        private int percent() {
            return Math.round(value * 100);
        }

        /** Draw a new value, and tell a screen reader when the percent it speaks has changed. */
        private void show(float v) {
            int before = percent();
            value = v;
            invalidate();
            if (percent() != before) sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);
        }

        /** A value chosen on the slider itself, by touch or through a screen reader. */
        private boolean choose(float v) {
            v = LevelSteps.clamp(v);
            if (v == value) return false;
            show(v);
            if (listener != null) listener.onChange(v);
            return true;
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            fill.setShader(new LinearGradient(0, 0, w, 0, Ui.ACCENT_LIGHT, Ui.ACCENT, Shader.TileMode.CLAMP));
        }

        private float radius() {
            return Ui.pxf(13);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), cy = getHeight() / 2f, r = radius(), th = Ui.pxf(8);
            float x0 = r, x1 = w - r, x = x0 + (x1 - x0) * value;
            if (Ui.layoutRtl) c.scale(-1, 1, w / 2f, 0);
            c.drawRoundRect(x0, cy - th / 2, x1, cy + th / 2, th / 2, th / 2, track);
            c.drawRoundRect(x0, cy - th / 2, Math.max(x0 + th, x), cy + th / 2, th / 2, th / 2, fill);
            c.drawCircle(x, cy, r + Ui.pxf(3), ring);
            c.drawCircle(x, cy, r, knob);
        }

        /** A screen reader announces this class as a slider. */
        @Override public CharSequence getAccessibilityClassName() {
            return SeekBar.class.getName();
        }

        /** The value is 0..100, like the visible percent. */
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            levelInfo(info, value);
        }

        @Override public void onInitializeAccessibilityEvent(AccessibilityEvent e) {
            super.onInitializeAccessibilityEvent(e);
            levelEvent(e, value);
        }

        @Override public boolean performAccessibilityAction(int action, Bundle args) {
            float v = levelFor(action, args, value, listener.stepSize());
            if (Float.isNaN(v)) return super.performAccessibilityAction(action, args);
            if (!choose(v)) return false;
            if (listener != null) listener.onRelease();
            return true;
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);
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
                    float x = e.getX(i);
                    if (!dragging) {
                        if (!LevelSteps.isDrag(downX, x, slop)) return true;
                        dragging = true;
                        dragStartValue = value;
                    }
                    choose(LevelSteps.drag(dragStartValue, dragStartFraction, fraction(x)));
                    return true;
                }
                case MotionEvent.ACTION_UP:
                    if (!dragging) choose(LevelSteps.tap(value, dragStartFraction, listener.stepSize()));
                    dragging = false;
                    if (listener != null) listener.onRelease();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    if (listener != null) listener.onRelease();
                    return true;
                default:
                    return super.onTouchEvent(e);
            }
        }

        /** Track the finger at {@code index}: the drag carries on from the level now and that finger's position. */
        private void anchor(MotionEvent e, int index) {
            pointer = e.getPointerId(index);
            downX = e.getX(index);
            dragStartValue = value;
            dragStartFraction = fraction(downX);
        }

        /** The tap or finger position as a fraction of the track, 0 at the low end and 1 at the high end. */
        private float fraction(float x) {
            if (Ui.layoutRtl) x = getWidth() - x;
            float r = radius();
            return (x - r) / Math.max(1f, getWidth() - 2 * r);
        }
    }
}
