package io.github.eatheun.kit;

import android.content.Context;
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
    private final Kind kind;
    private final float units;
    private boolean whole;

    /** @param units {@link Style#TEXT}, {@link Style#LARGE} or {@link Style#TITLE} */
    public Label(Context c, Style style, Kind kind, float units, CharSequence text) {
        super(c);
        this.style = style;
        this.kind = kind;
        this.units = units;
        setTypeface(kind == Kind.STRONG ? style.medium : style.regular);
        setTextColor(kind == Kind.QUIET ? style.quiet : style.ink);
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

    /** Break onto more lines too, but only when it does not fit in one at the normal text size. Never cut. */
    Label breaks() {
        setMaxLines(Integer.MAX_VALUE);
        setEllipsize(null);
        return this;
    }

    /** Put a tick before it: this is the one in use. */
    public Label ticked() {
        setCompoundDrawablesRelative(new Mark(Mark.TICK, style.accent).sized(style.px(26)), null, null, null);
        setCompoundDrawablePadding(style.px(8));
        return this;
    }

    /** How wide it is in one line at the normal text size, in pixels. */
    int least() {
        float now = getTextSize();
        getPaint().setTextSize(style.exact(units));
        float wide = getPaint().measureText(getText().toString());
        getPaint().setTextSize(now);
        return (int) Math.ceil(wide);
    }

    /** What is not available is written in the one colour for that. */
    @Override public void setEnabled(boolean on) {
        super.setEnabled(on);
        setTextColor(!on ? style.off : kind == Kind.QUIET ? style.quiet : style.ink);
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
            float large = style.text(units), room = MeasureSpec.getSize(w) - getCompoundPaddingLeft() - getCompoundPaddingRight();
            float now = getTextSize();
            getPaint().setTextSize(large);
            float held = TextFit.size(style.exact(units), large, getPaint().measureText(getText().toString()), room);
            getPaint().setTextSize(now);
            size(held);
        }
        super.onMeasure(w, h);
    }
}
