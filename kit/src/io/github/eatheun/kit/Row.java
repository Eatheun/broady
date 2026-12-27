package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;

/**
 * A line in a list: a name, a quiet line under it if it needs one, a picture before it, and at the end what goes with it.
 * The whole row can be the control.
 */
public final class Row extends LinearLayout {
    private static final int HEIGHT = 84, SIDE = 24, GAP = 16;
    private final Style style;
    /** What a screen reader says for the row once it is a control. */
    private String spoken;
    /** What the row turns on and off, or null. */
    private Toggle toggle;
    /** One of several to choose from, and whether it is the chosen one. */
    private boolean option, chosen;

    /** @param under the quiet line, or null */
    public Row(Context c, Style style, CharSequence name, CharSequence under) {
        super(c);
        this.style = style;
        spoken = under == null ? name.toString() : name + ", " + under;
        setGravity(Gravity.CENTER_VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        setPadding(style.px(SIDE), 0, style.px(SIDE), 0);
        setMinimumHeight(style.px(HEIGHT));
        View words = new Label(c, style, Label.Kind.STRONG, Style.TEXT, name);
        if (under != null) {
            LinearLayout both = new LinearLayout(c);
            both.setOrientation(VERTICAL);
            both.addView(words);
            both.addView(new Label(c, style, Label.Kind.QUIET, Style.TEXT, under));
            words = both;
        }
        addView(words, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
    }

    /** The first row of a popup, which says what it is about. */
    public static Row title(Context c, Style style, CharSequence name) {
        Row r = new Row(c, style, name, null);
        r.setMinimumHeight(style.px(Style.TOUCH));
        return r;
    }

    /** A picture before the name, such as the icon of an app, this many units wide and high. */
    public Row picture(Drawable d, int size) {
        ImageView v = new ImageView(getContext());
        v.setImageDrawable(d);
        LayoutParams p = new LayoutParams(style.px(size), style.px(size));
        p.setMarginEnd(style.px(GAP));
        addView(v, 0, p);
        return this;
    }

    /** What stands at the end, such as a button or a {@link Choice}. */
    public Row end(View v) {
        LayoutParams p = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        p.setMarginStart(style.px(GAP));
        addView(v, p);
        return this;
    }

    /** Make the whole row a button. */
    public Row onTap(Runnable does) {
        setContentDescription(spoken);
        setBackground(new Surface(style, style.bare, Style.BUTTON_CORNER, style.px(8), style.px(4)));
        setFocusable(true);
        setOnClickListener(v -> does.run());
        return this;
    }

    /** Make the whole row a button that opens something, with what is there now and an arrow at its end. */
    public Row opens(CharSequence now, Runnable does) {
        spoken += ", " + now;
        Label l = new Label(getContext(), style, Label.Kind.QUIET, Style.TEXT, now);
        l.setCompoundDrawablesRelative(null, null, new Mark(Mark.NEXT, style.quiet).sized(style.px(28)), null);
        l.setCompoundDrawablePadding(style.px(12));
        end(l);
        // The arrow has air of its own around it.
        setPaddingRelative(getPaddingStart(), 0, style.px(SIDE - 8), 0);
        return onTap(does);
    }

    /** Make the whole row turn this on and off, which stands at its end. */
    public Row toggles(Toggle t) {
        toggle = t;
        t.setClickable(false);
        t.setFocusable(false);
        t.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        end(t);
        return onTap(t::toggle);
    }

    /** Make the whole row one of several to choose from. The chosen one has a tick at its end. */
    public Row option(boolean isChosen, Runnable choose) {
        option = true;
        chosen = isChosen;
        if (isChosen) {
            ImageView tick = new ImageView(getContext());
            tick.setImageDrawable(new TickMark(style));
            end(tick);
        }
        return onTap(choose);
    }

    boolean isChosen() {
        return chosen;
    }

    @Override public CharSequence getAccessibilityClassName() {
        if (toggle != null) return toggle.getAccessibilityClassName();
        return option ? RadioButton.class.getName() : isClickable() ? Button.class.getName() : super.getAccessibilityClassName();
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (toggle == null && !option) return;
        info.setCheckable(true);
        info.setChecked(toggle != null ? toggle.isChecked() : chosen);
    }
}
