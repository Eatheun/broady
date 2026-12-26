package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.widget.CheckBox;

/** On or off, for one thing in a list that is saved as a whole. */
public final class TickBox extends Toggle {
    private final Mark tick;
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** @param spoken the name of the thing */
    public TickBox(Context c, Style style, CharSequence spoken) {
        super(c, style, spoken, Style.SMALL_CORNER);
        tick = new Mark(Mark.TICK, style.onAccent);
        ring.setStyle(Paint.Style.STROKE);
    }

    @Override Skin skin(boolean on) {
        return on ? style.main : style.faint;
    }

    @Override Class<? extends View> role() {
        return CheckBox.class;
    }

    @Override protected int getSuggestedMinimumWidth() {
        return style.px(Style.LOW);
    }

    @Override protected void onDraw(Canvas c) {
        int middle = getHeight() / 2, side = style.px(30), left = (getWidth() - side) / 2, top = middle - side / 2;
        if (isChecked()) {
            tick.setBounds(left, top, left + side, top + side);
            tick.draw(c);
        } else if (!style.contrast) {
            float line = style.px(3), in = line / 2, half = style.px(Style.LOW) / 2f, r = style.px(Style.SMALL_CORNER) - in;
            ring.setStrokeWidth(line);
            ring.setColor(isEnabled() ? style.off : style.well);
            c.drawRoundRect(in, middle - half + in, getWidth() - in, middle + half - in, r, r, ring);
        }
    }
}
