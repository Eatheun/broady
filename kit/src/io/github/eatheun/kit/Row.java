package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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
    private final CharSequence name;
    private final Label title;
    /** What a screen reader says for the row once it is a control. */
    private String spoken;
    /** What the row turns on and off, or null. */
    private Toggle toggle;
    /** What gives way to the name where there is no room for both, or null. */
    private Choice choice;
    /** One of several to choose from, and whether it is the chosen one. */
    private boolean option, chosen;

    /** @param under the quiet line, or null. It breaks onto more lines where the row is too narrow for it. */
    public Row(Context c, Style style, CharSequence name, CharSequence under) {
        super(c);
        this.style = style;
        this.name = name;
        spoken = under == null ? name.toString() : name + ", " + under;
        setGravity(Gravity.CENTER_VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        setPadding(style.px(SIDE), 0, style.px(SIDE), 0);
        setMinimumHeight(style.px(HEIGHT));
        title = new Label(c, style, Label.Kind.STRONG, Style.TEXT, name);
        View words = title;
        if (under != null) {
            LinearLayout both = new LinearLayout(c);
            both.setOrientation(VERTICAL);
            both.setPadding(0, style.px(4), 0, style.px(4));
            both.addView(title);
            both.addView(new Label(c, style, Label.Kind.QUIET, Style.TEXT, under).breaks());
            words = both;
        }
        addView(words, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
    }

    /** Make the quiet line under the name as strong to read as other text: it says something to act on. */
    public Row warns() {
        ((Label) ((LinearLayout) getChildAt(0)).getChildAt(1)).setTextColor(style.ink);
        return this;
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

    /** What stands at the end, such as a button or a {@link Choice}, which then say the name of the row first. */
    public Row end(View v) {
        if (v instanceof io.github.eatheun.kit.Button) ((io.github.eatheun.kit.Button) v).of(name);
        if (v instanceof Choice) (choice = (Choice) v).of(name);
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
        return opens(null, now, does);
    }

    /** The same with a picture before what is there now, at the size it has, such as a {@link Swatch}. */
    public Row opens(Drawable picture, CharSequence now, Runnable does) {
        spoken += ", " + now;
        Label l = new Label(getContext(), style, Label.Kind.QUIET, Style.TEXT, now);
        if (picture != null) picture.setBounds(0, 0, picture.getIntrinsicWidth(), picture.getIntrinsicHeight());
        l.setCompoundDrawablesRelative(picture, null, new Mark(Mark.NEXT, style.quiet).sized(style.px(28)), null);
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

    /** Not available, the row and all in it can be read but not used. */
    @Override public void setEnabled(boolean on) {
        super.setEnabled(on);
        enable(this, on);
    }

    private static void enable(ViewGroup in, boolean on) {
        for (int i = 0; i < in.getChildCount(); i++) {
            View v = in.getChildAt(i);
            v.setEnabled(on);
            if (v instanceof ViewGroup) enable((ViewGroup) v, on);
        }
    }

    @Override protected void onMeasure(int w, int h) {
        if (choice != null) {
            LayoutParams p = (LayoutParams) choice.getLayoutParams();
            int room = MeasureSpec.getSize(w) - getPaddingLeft() - getPaddingRight() - p.getMarginStart() - title.least();
            choice.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
            p.width = choice.getMeasuredWidth() > room ? Math.max(1, room) : LayoutParams.WRAP_CONTENT;
        }
        super.onMeasure(w, h);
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
