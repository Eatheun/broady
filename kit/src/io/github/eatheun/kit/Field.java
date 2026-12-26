package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.EditText;

/** A groove to type in, such as a search. */
public final class Field extends EditText {
    /**
     * @param icon stands before the text and says what the field is for
     * @param hint stands in the field while it is empty, and is what a screen reader says for it
     */
    public Field(Context c, Style style, Drawable icon, CharSequence hint) {
        super(c, null, 0);
        setBackground(new Surface(style, style.groove, Surface.ROUND, 0, style.px((Style.TOUCH - Style.MID) / 2f)));
        setTypeface(style.regular);
        setTextSize(TypedValue.COMPLEX_UNIT_PX, style.text(Style.TEXT));
        setTextColor(style.ink);
        setHintTextColor(style.quiet);
        setHint(hint);
        setSingleLine(true);
        setIncludeFontPadding(false);
        setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        setMinimumHeight(style.px(Style.TOUCH));
        setPaddingRelative(style.px(20), 0, style.px(24), 0);
        setFocusableInTouchMode(true);
        int size = style.px(28);
        icon.mutate().setTint(style.quiet);
        icon.setBounds(0, 0, size, size);
        setCompoundDrawablesRelative(icon, null, null, null);
        setCompoundDrawablePadding(style.px(12));
    }
}
