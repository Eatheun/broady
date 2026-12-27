package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/** On or off, for a setting that works at once. */
public final class Switch extends Toggle {
    private static final int WIDTH = 92, GAP = 4;
    private final Surface thumb;

    /** @param spoken the name of the setting */
    public Switch(Context c, Style style, CharSequence spoken) {
        super(c, style, spoken, Surface.ROUND);
        thumb = new Surface(style, style.thumb, Surface.ROUND);
    }

    @Override Skin skin(boolean on) {
        return on ? style.on : style.offTrack;
    }

    @Override Class<? extends View> role() {
        return android.widget.Switch.class;
    }

    @Override protected int getSuggestedMinimumWidth() {
        return style.px(WIDTH);
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        thumb.setState(getDrawableState());
    }

    @Override protected void onDraw(Canvas c) {
        int gap = style.px(GAP), high = style.px(Style.LOW - 2 * GAP), wide = high + (isPressed() ? style.px(8) : 0);
        int left = isChecked() != reversed() ? getWidth() - gap - wide : gap, top = (getHeight() - high) / 2;
        thumb.skin(isChecked() ? style.thumb : style.offThumb);
        thumb.setBounds(left, top, left + wide, top + high);
        thumb.draw(c);
    }
}
