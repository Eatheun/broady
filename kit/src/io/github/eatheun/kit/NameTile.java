package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.text.Spanned;
import android.text.style.LocaleSpan;

/** A name to choose one of several by. What is not chosen can have a sign at its end for what it takes, like a download. */
public final class NameTile extends OneOf {
    private static final int SIDE = 20, GAP = 12, SIGN = 28;
    private Drawable sign;

    /** @param name with a {@link LocaleSpan} it is written with the letters of that language, and read aloud in it */
    public NameTile(Context c, Style style, CharSequence name) {
        super(c, style, name, style.raised, Style.BUTTON_CORNER);
        if (!(name instanceof Spanned)) return;
        for (LocaleSpan s : ((Spanned) name).getSpans(0, name.length(), LocaleSpan.class)) lettersOf(s.getLocale());
    }

    /** The sign, or null for none. */
    public NameTile sign(Drawable d) {
        sign = d == null ? null : d.mutate();
        invalidate();
        return this;
    }

    @Override protected int getSuggestedMinimumWidth() {
        return style.px(200);
    }

    @Override protected int getSuggestedMinimumHeight() {
        return style.px(Style.TOUCH);
    }

    @Override protected void onDraw(Canvas c) {
        int side = style.px(SIDE), middle = getHeight() / 2;
        Drawable end = isSelected() ? tick : sign;
        int size = end == null ? 0 : style.px(isSelected() ? TickMark.SIZE : SIGN);
        CharSequence shown = fit(name, Style.TEXT, getWidth() - 2 * side - (end == null ? 0 : size + style.px(GAP)));
        write(c, shown, reversed() ? getWidth() - side - wideNow(shown) : side, middle, style.ink);
        if (end == null) return;
        int left = reversed() ? side : getWidth() - side - size;
        if (end == sign) end.setTint(style.quiet);
        end.setBounds(left, middle - size / 2, left + size, middle - size / 2 + size);
        end.draw(c);
    }
}
