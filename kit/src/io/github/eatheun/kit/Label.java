package io.github.eatheun.kit;

import android.content.Context;
import android.text.Layout;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.TextView;

/** Words on their own. In one line, a larger text size is held back as far as the line needs, never under normal. */
public final class Label extends TextView {
    public enum Kind {
        /** A name or a title. */
        STRONG,
        /** What there is to read: a question, or a warning. */
        PLAIN,
        /** What stands under a name or at the end of a row. */
        QUIET
    }

    private final Style style;
    private final float units;
    private boolean whole, breaks;
    /** What it is written in while it is available. */
    private int colour;

    /** @param units {@link Style#TEXT}, {@link Style#LARGE} or {@link Style#TITLE} */
    public Label(Context c, Style style, Kind kind, float units, CharSequence text) {
        super(c);
        this.style = style;
        this.units = units;
        setTypeface(kind == Kind.STRONG ? style.medium : style.regular);
        colour = kind == Kind.QUIET ? style.quiet : style.ink;
        setTextColor(colour);
        size(style.text(units));
        setIncludeFontPadding(false);
        setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        setTextAlignment(TEXT_ALIGNMENT_VIEW_START);
        // Not setSingleLine, which lays the text out in a line without an end and scrolls to it: a cell a grid has used
        // before can then stay blank.
        setMaxLines(1);
        setEllipsize(TextUtils.TruncateAt.END);
        setText(text);
    }

    /** Break onto as many lines as it needs, and never cut. */
    public Label whole() {
        whole = true;
        setMaxLines(Integer.MAX_VALUE);
        setEllipsize(null);
        return this;
    }

    /** Break onto lines about as long as each other, but only when it does not fit in one at the normal size. Never cut. */
    Label breaks() {
        breaks = true;
        setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED);
        setMaxLines(Integer.MAX_VALUE);
        setEllipsize(null);
        return this;
    }

    /** Write it as strongly as a name, whatever kind it is. */
    Label strong() {
        colour = style.ink;
        setEnabled(isEnabled());
        return this;
    }

    /** Put a tick before it: this is the one in use. */
    public Label ticked() {
        setCompoundDrawablesRelative(new Mark(Mark.TICK, style.accent).sized(style.px(26)), null, null, null);
        setCompoundDrawablePadding(style.px(8));
        return this;
    }

    /** Whether its words fit in one line this many units wide, at the normal text size. */
    public boolean fits(float room) {
        return least() <= style.px(room);
    }

    /** How wide it is in one line at the normal text size, in pixels. */
    int least() {
        float now = getTextSize();
        int wide = wide(style.exact(units));
        getPaint().setTextSize(now);
        return wide;
    }

    /** How wide it is in one line at this size in pixels, which its paint then has. */
    private int wide(float size) {
        getPaint().setTextSize(size);
        return (int) Math.ceil(getPaint().measureText(getText(), 0, length()));
    }

    /** What is not available is written in the one colour for that. */
    @Override public void setEnabled(boolean on) {
        super.setEnabled(on);
        setTextColor(on ? colour : style.off);
    }

    private void size(float pixels) {
        setTextSize(TypedValue.COMPLEX_UNIT_PX, pixels);
    }

    @Override protected void onTextChanged(CharSequence text, int start, int before, int after) {
        super.onTextChanged(text, start, before, after);
        if (!whole) requestLayout();
    }

    @Override protected void onMeasure(int w, int h) {
        if (!whole && MeasureSpec.getMode(w) != MeasureSpec.UNSPECIFIED) {
            float now = getTextSize(), room = MeasureSpec.getSize(w) - getCompoundPaddingLeft() - getCompoundPaddingRight();
            float held = style.fit(getPaint(), getText(), units, room);
            // What has to break anyway need not be held back.
            if (breaks && wide(held) > room) held = style.text(units);
            getPaint().setTextSize(now);
            size(held);
        }
        super.onMeasure(w, h);
    }
}
