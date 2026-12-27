package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;
import android.view.accessibility.AccessibilityNodeInfo.RangeInfo;
import android.widget.SeekBar;

/**
 * A level you drag: a round groove that fills with colour, and a round thumb at the end of the fill. It goes up, with an
 * icon on its thumb that makes way for the percent while you drag, or to the side. {@link Steps} has the rules for taps
 * and drags.
 */
public final class Slider extends Part {
    /** What the slider shows and moves. Every level is from 0 to 1. */
    public interface Source {
        /** The level it is at, or the one asked for while it is still on its way there. */
        float get();

        void set(float v);

        /** How far one tap moves it: see {@link Steps#step}. */
        float stepSize();

        /** The finger let go, or a screen reader has moved it. */
        void release();
    }

    private static final int UP_WIDTH = 116, UP_GAP = 8, SIDE_WIDTH = 236, SIDE_GAP = 4;
    private final Source source;
    private final boolean upright;
    private final Drawable icon;
    private final Surface fill, thumb;
    private final int slop;
    private Runnable dragged = () -> { };
    private float level;
    /** Once a press has moved past the slop. Until then the slider still follows what changes the level elsewhere. */
    private boolean dragging;
    /** The finger that is followed, where it went down, and the level there. */
    private int finger;
    private float down, from, fromLevel;

    private Slider(Context c, Style style, boolean upright, Drawable icon, CharSequence spoken, Source source) {
        super(c, style);
        this.source = source;
        this.upright = upright;
        this.icon = icon == null ? null : icon.mutate();
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        int room = upright ? 0 : style.px((Style.TOUCH - Style.LOW) / 2f);
        setBackground(new Surface(style, style.groove, Surface.ROUND, 0, room));
        fill = new Surface(style, style.fill, Surface.ROUND);
        thumb = new Surface(style, style.thumb, Surface.ROUND);
        level = Steps.clamp(source.get());
        setContentDescription(spoken);
        setFocusable(true);
    }

    /** @param icon stands on the thumb */
    public static Slider up(Context c, Style style, Drawable icon, CharSequence spoken, Source source) {
        return new Slider(c, style, true, icon, spoken, source);
    }

    public static Slider toTheSide(Context c, Style style, CharSequence spoken, Source source) {
        return new Slider(c, style, false, null, spoken, source);
    }

    /** Told each time a finger starts to drag. */
    public void onDrag(Runnable r) {
        dragged = r;
    }

    /** The level may have changed elsewhere: show what it is now. What a finger drags goes before that. */
    public void pull() {
        if (!dragging) show(Steps.clamp(source.get()));
    }

    private int percent() {
        return Math.round(level * 100);
    }

    /** Draw a new level, and tell a screen reader when the percent it speaks has changed. */
    private void show(float v) {
        int before = percent();
        level = v;
        invalidate();
        if (percent() != before) sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED);
    }

    /** A level chosen on the slider itself. */
    private void choose(float v) {
        show(Steps.clamp(v));
        source.set(level);
    }

    /** What is moved may have whole levels, or none this low, so it may not be where the finger left it. */
    private void letGo() {
        dragging = false;
        setPressed(false);
        source.release();
        pull();
        invalidate();
    }

    // ---------- touch ----------

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!isEnabled()) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                dragging = false;
                follow(e, 0);
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                // The drag goes on with a finger that stays, from where that one is, so changing fingers moves nothing.
                int up = e.getActionIndex();
                if (e.getPointerId(up) == finger) follow(e, up == 0 ? 1 : 0);
                return true;
            case MotionEvent.ACTION_MOVE:
                int i = e.findPointerIndex(finger);
                if (i >= 0) move(e, i);
                return true;
            case MotionEvent.ACTION_UP:
                if (!dragging) choose(Steps.tap(level, from, source.stepSize()));
                letGo();
                return true;
            case MotionEvent.ACTION_CANCEL:
                letGo();
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }

    private void follow(MotionEvent e, int index) {
        finger = e.getPointerId(index);
        down = along(e, index);
        from = place(down);
        fromLevel = level;
    }

    private void move(MotionEvent e, int index) {
        float now = along(e, index);
        if (!dragging) {
            if (!Steps.isDrag(down, now, slop)) return;
            dragging = true;
            fromLevel = level;
            setPressed(true);
            dragged.run();
        }
        choose(Steps.drag(fromLevel, from, place(now)));
    }

    /** How far the finger is from the low end, in pixels. */
    private float along(MotionEvent e, int index) {
        return upright ? getHeight() - e.getY(index) : reversed() ? getWidth() - e.getX(index) : e.getX(index);
    }

    private float place(float along) {
        return Steps.place(along, length(), thick());
    }

    // ---------- screen reader ----------

    @Override Class<? extends View> role() {
        return SeekBar.class;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setText(percent() + "%");
        info.setRangeInfo(RangeInfo.obtain(RangeInfo.RANGE_TYPE_INT, 0, 100, percent()));
        info.addAction(AccessibilityAction.ACTION_SET_PROGRESS);
        if (level < 1) info.addAction(AccessibilityAction.ACTION_SCROLL_FORWARD);
        if (level > 0) info.addAction(AccessibilityAction.ACTION_SCROLL_BACKWARD);
    }

    @Override public void onInitializeAccessibilityEvent(AccessibilityEvent e) {
        super.onInitializeAccessibilityEvent(e);
        e.setItemCount(100);
        e.setCurrentItemIndex(percent());
    }

    @Override public boolean performAccessibilityAction(int action, Bundle args) {
        float to;
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) to = level + source.stepSize();
        else if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) to = level - source.stepSize();
        else if (action == android.R.id.accessibilityActionSetProgress && args != null) {
            to = args.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, percent()) / 100;
        } else return super.performAccessibilityAction(action, args);
        if (Steps.clamp(to) == level) return false;
        choose(to);
        letGo();
        return true;
    }

    // ---------- drawing ----------

    @Override protected int getSuggestedMinimumWidth() {
        return style.px(upright ? UP_WIDTH : SIDE_WIDTH);
    }

    @Override protected int getSuggestedMinimumHeight() {
        return Math.max(super.getSuggestedMinimumHeight(), style.px(upright ? 2 * UP_WIDTH : Style.TOUCH));
    }

    private int length() {
        return upright ? getHeight() : getWidth();
    }

    /** How thick the groove is: as wide as an upright slider, and lower than the touch of one to the side. */
    private int thick() {
        return upright ? getWidth() : style.px(Style.LOW);
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        fill.setState(getDrawableState());
        thumb.setState(isEnabled() ? new int[] {android.R.attr.state_enabled} : new int[0]);
    }

    @Override protected void onDraw(Canvas c) {
        int thick = thick(), gap = style.px(upright ? UP_GAP : SIDE_GAP), size = thick - 2 * gap;
        // A finger covers the thumb of a low slider, so that one grows along the groove while it is dragged.
        int wide = size + (dragging && !upright ? style.px(8) : 0);
        int filled = Steps.filled(level, length(), thick, wide + 2 * gap);
        int top = upright ? getHeight() - filled : (getHeight() - thick) / 2;
        int left = !upright && reversed() ? getWidth() - filled : 0;
        fill.setBounds(left, top, upright ? getWidth() : left + filled, upright ? getHeight() : top + thick);
        fill.draw(c);
        int x = upright || reversed() ? left + gap : left + filled - gap - wide, y = top + gap;
        thumb.setBounds(x, y, x + wide, y + size);
        thumb.draw(c);
        if (!upright) return;
        float middleX = x + size / 2f, middleY = y + size / 2f;
        if (dragging) {
            CharSequence percent = fit(percent() + "%", Style.LARGE, size - 2 * gap);
            write(c, percent, middleX - wideNow(percent) / 2, middleY, style.ink);
        } else {
            int half = style.px(22);
            icon.setTint(isEnabled() ? style.ink : style.off);
            icon.setBounds((int) middleX - half, (int) middleY - half, (int) middleX + half, (int) middleY + half);
            icon.draw(c);
        }
    }
}
