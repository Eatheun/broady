package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;

/**
 * A button that shows the level it opens, as an icon over the percent. A new level draws this one view again and lays
 * nothing out.
 */
public final class Reading extends Part {
    /** The icon and the gap under it, and the smaller ones in a groove. */
    private static final int ICON = 28, GAP = 5, LOW_ICON = 22, LOW_GAP = 3;
    /** What stays free at each side of the percent, so that two of them side by side keep apart. */
    private static final int SIDE = 6;
    /** How high a digit is, as a part of the size of the text. */
    private static final float DIGIT = .71f;
    private final Drawable icon;
    private final boolean low;
    private int percent;

    /**
     * @param spoken what a screen reader says before the percent
     * @param low whether it stands in a groove, which is {@link Style#MID} high
     */
    public Reading(Context c, Style style, Drawable icon, CharSequence spoken, boolean low) {
        super(c, style);
        this.icon = icon.mutate();
        this.low = low;
        int room = style.px((Style.TOUCH - Style.MID) / 2f);
        setBackground(new Surface(style, style.bare, low ? Surface.ROUND : Style.BUTTON_CORNER, room / 2, room));
        setContentDescription(spoken);
        setClickable(true);
        setFocusable(true);
        shrinkWhenPressed();
    }

    /** @param level from 0 to 1 */
    public void show(float level) {
        int now = Math.round(Steps.clamp(level) * 100);
        if (now == percent) return;
        percent = now;
        invalidate();
    }

    @Override Class<? extends View> role() {
        return Button.class;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setText(percent + "%");
    }

    @Override protected int getSuggestedMinimumWidth() {
        return style.px(Style.TOUCH);
    }

    @Override protected int getSuggestedMinimumHeight() {
        return style.px(Style.TOUCH);
    }

    @Override protected void onDraw(Canvas c) {
        int size = style.px(low ? LOW_ICON : ICON), w = getWidth();
        CharSequence shown = fit(percent + "%", Style.TEXT, w - 2 * style.px(SIDE));
        float digit = style.text(Style.TEXT) * DIGIT, gap = style.px(low ? LOW_GAP : GAP);
        int left = (w - size) / 2, top = Math.round((getHeight() - size - gap - digit) / 2);
        icon.setTint(style.ink);
        icon.setBounds(left, top, left + size, top + size);
        icon.draw(c);
        write(c, shown, (w - wideNow(shown)) / 2, top + size + gap + digit / 2, style.ink);
    }
}
