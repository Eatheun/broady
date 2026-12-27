package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.EditText;

/** A groove to type in, such as a search. */
public final class Field extends EditText {
    private static final int BEFORE = 20, ICON = 28, GAP = 12, AFTER = 24;
    private final Style style;

    /**
     * @param icon stands before the text and says what the field is for
     * @param hint stands in the field while it is empty, and is what a screen reader says for it
     */
    public Field(Context c, Style style, Drawable icon, CharSequence hint) {
        super(c, null, 0);
        this.style = style;
        setBackground(new Surface(style, style.field, Surface.ROUND, 0, style.px((Style.TOUCH - Style.MID) / 2f)));
        setTypeface(style.regular);
        setTextSize(TypedValue.COMPLEX_UNIT_PX, style.text(Style.TEXT));
        setTextColor(style.ink);
        setHintTextColor(style.quiet);
        setHint(hint);
        setSingleLine(true);
        setIncludeFontPadding(false);
        setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        setMinimumHeight(style.px(Style.TOUCH));
        setPaddingRelative(style.px(BEFORE), 0, style.px(AFTER), 0);
        setFocusableInTouchMode(true);
        int size = style.px(ICON);
        icon.mutate().setTint(style.quiet);
        icon.setBounds(0, 0, size, size);
        setCompoundDrawablesRelative(icon, null, null, null);
        setCompoundDrawablePadding(style.px(GAP));
    }

    /** Be wide enough for each of these hints, so that the field stays as it is when the hint changes. */
    public Field roomFor(CharSequence... hints) {
        float most = 0;
        for (CharSequence h : hints) most = Math.max(most, getPaint().measureText(h, 0, h.length()));
        // Android counts the icon only once it knows which way the field reads.
        setMinWidth((int) Math.ceil(most) + style.px(BEFORE + ICON + GAP + AFTER));
        return this;
    }
}
