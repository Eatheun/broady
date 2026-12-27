package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.RadioButton;

/** One of several to choose from, with a name. The chosen one is tinted and has a tick. */
abstract class OneOf extends Part {
    final Surface surface;
    final Drawable tick;
    final CharSequence name;
    private final Skin usual;

    /** @param usual what it looks like while it is not the chosen one */
    OneOf(Context c, Style style, CharSequence name, Skin usual, int corner) {
        super(c, style);
        this.name = name;
        this.usual = usual;
        tick = new TickMark(style);
        surface = new Surface(style, usual, corner);
        setBackground(surface);
        setClickable(true);
        setFocusable(true);
        shrinkWhenPressed();
    }

    @Override public void setSelected(boolean on) {
        super.setSelected(on);
        surface.skin(on ? style.chosen : usual);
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
}
