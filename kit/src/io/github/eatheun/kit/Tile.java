package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.RadioButton;

/** A picture with a name, to choose one of several by its looks. The chosen one is tinted and has a tick. */
public final class Tile extends Part {
    private static final int INSIDE = 8, NAME_ROW = 68, SIDE = 16;
    private final Surface surface;
    private final Drawable picture, tick;
    private final CharSequence name;

    /** @param picture fills the tile above the name; a corner of {@link Style#BUTTON_CORNER} goes with the tile's own */
    public Tile(Context c, Style style, Drawable picture, CharSequence name) {
        super(c, style);
        this.picture = picture;
        this.name = name;
        tick = new TickMark(style);
        surface = new Surface(style, style.card, Style.CARD_CORNER);
        setBackground(surface);
        setClickable(true);
        setFocusable(true);
        shrinkWhenPressed();
    }

    @Override public void setSelected(boolean on) {
        super.setSelected(on);
        surface.skin(on ? style.chosen : style.card);
    }

    @Override Class<? extends View> role() {
        return RadioButton.class;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setText(name);
        info.setCheckable(true);
        info.setChecked(isSelected());
    }

    @Override protected int getSuggestedMinimumWidth() {
        return style.px(200);
    }

    @Override protected int getSuggestedMinimumHeight() {
        return style.px(168);
    }

    @Override protected void onDraw(Canvas c) {
        int inside = style.px(INSIDE), side = style.px(SIDE), w = getWidth(), foot = getHeight() - style.px(NAME_ROW);
        picture.setBounds(inside, inside, w - inside, foot);
        picture.draw(c);
        int middle = (foot + getHeight()) / 2, mark = style.px(TickMark.SIZE);
        CharSequence shown = fit(name, Style.TEXT, w - 2 * side - (isSelected() ? mark + side : 0));
        write(c, shown, reversed() ? w - side - wideNow(shown) : side, middle, style.ink);
        if (!isSelected()) return;
        int left = reversed() ? side : w - side - mark;
        tick.setBounds(left, middle - mark / 2, left + mark, middle - mark / 2 + mark);
        tick.draw(c);
    }
}
