package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.RadioButton;

/** Every button: words, an icon, or both. It takes touches on {@link Style#TOUCH}, however low it is drawn. */
public final class Button extends Part {
    public enum Kind {
        /** The one strong button of a screen. */
        MAIN,
        PLAIN,
        /** For something that is already so, and can be taken back: it has a tick before its words. */
        FAINT,
        /** An icon with nothing around it until it is pressed or chosen. */
        BARE,
        /** A round key, as strong as MAIN. */
        ROUND,
        /** One of the options of a {@link Choice}, which makes them. */
        OPTION
    }

    private final Kind kind;
    private final CharSequence text;
    private Drawable icon;
    private Surface surface;
    private boolean quiet;
    private int drawn = Style.TOUCH;
    private boolean tight, goesOn;

    private Button(Context c, Style style, Kind kind, CharSequence text) {
        super(c, style);
        this.kind = kind;
        this.text = text;
        setClickable(true);
        setFocusable(true);
        if (kind == Kind.FAINT) icon = new Mark(Mark.TICK, style.accent);
        if (kind != Kind.OPTION) shrinkWhenPressed();
        surround();
    }

    public static Button words(Context c, Style style, Kind kind, CharSequence text) {
        return new Button(c, style, kind, text);
    }

    /** @param spoken what a screen reader says for the icon */
    public static Button icon(Context c, Style style, Kind kind, Drawable icon, CharSequence spoken) {
        Button b = new Button(c, style, kind, "").icon(icon);
        b.setContentDescription(spoken);
        return b;
    }

    /** The strong button that goes on to what comes next: an arrow that points the way the text reads. */
    public static Button next(Context c, Style style, CharSequence spoken) {
        Button b = icon(c, style, Kind.MAIN, new Mark(Mark.NEXT, style.onAccent), spoken);
        b.goesOn = true;
        return b;
    }

    /** The icon, which stands before the words if there are any, or another one than before, such as pause for play. */
    public Button icon(Drawable d) {
        // Beside words an icon takes room of its own; alone it changes nothing but the picture.
        if (icon == null && text.length() > 0) requestLayout();
        icon = d.mutate();
        invalidate();
        return this;
    }

    /** Its icon is in the quiet colour until it is chosen, for one of many that stand side by side. */
    public Button quiet() {
        quiet = true;
        invalidate();
        return this;
    }

    /** Draw it {@link Style#MID} high, as in a title row, or {@link Style#LOW}, as in a list row. */
    public Button drawn(int units) {
        drawn = units;
        surround();
        return this;
    }

    /** Give a faint button less air, for a list too narrow for its lines otherwise. */
    public Button tight() {
        tight = true;
        requestLayout();
        return this;
    }

    /** Say first what it belongs to, such as the name of its row. */
    void of(CharSequence name) {
        setContentDescription(TextUtils.concat(name, ", ", text.length() > 0 ? text : getContentDescription()));
    }

    private void surround() {
        int room = style.px((Style.TOUCH - drawn) / 2f);
        boolean round = kind == Kind.ROUND || kind == Kind.OPTION;
        surface = new Surface(style, skin(), round ? Surface.ROUND : Style.BUTTON_CORNER,
                text.length() == 0 ? room : 0, room);
        setBackground(surface);
    }

    private Skin skin() {
        if (kind == Kind.MAIN || kind == Kind.ROUND) return style.main;
        if (kind == Kind.FAINT) return style.faint;
        if (!isSelected()) return kind == Kind.PLAIN ? style.raised : style.bare;
        return kind == Kind.OPTION ? style.main : style.chosen;
    }

    @Override public void setSelected(boolean on) {
        super.setSelected(on);
        surface.skin(skin());
    }

    @Override Class<? extends View> role() {
        return kind == Kind.OPTION ? RadioButton.class : android.widget.Button.class;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (text.length() > 0) info.setText(text);
        if (kind != Kind.OPTION) return;
        info.setCheckable(true);
        info.setChecked(isSelected());
    }

    /** The colour of the words, and of an icon with a colour of its own to go before them. */
    private int ink() {
        if (!isEnabled()) return style.off;
        if (skin() == style.main) return style.onAccent;
        if (kind == Kind.BARE && isSelected()) return style.accent;
        return quiet || kind == Kind.FAINT || kind == Kind.OPTION ? style.quiet : style.ink;
    }

    private int iconSize() {
        return style.px(kind == Kind.ROUND ? 40 : kind != Kind.FAINT ? goesOn ? 44 : 32 : tight ? 22 : 26);
    }

    /** What the icon takes of the width before the words. */
    private int lead() {
        return icon == null || text.length() == 0 ? 0 : iconSize() + style.px(kind != Kind.FAINT ? 12 : tight ? 4 : 8);
    }

    /** The air before what is in it, and after it. */
    private int before() {
        return style.px(kind == Kind.OPTION ? 20 : kind != Kind.FAINT ? 24 : tight ? 8 : 14);
    }

    private int after() {
        return kind == Kind.FAINT ? style.px(tight ? 12 : 20) : before();
    }

    @Override protected int getSuggestedMinimumWidth() {
        if (text.length() == 0) return style.px(Style.TOUCH);
        return Math.max(style.px(Style.TOUCH), (int) Math.ceil(before() + lead() + wide(text, Style.TEXT) + after()));
    }

    @Override protected int getSuggestedMinimumHeight() {
        return style.px(Style.TOUCH);
    }

    @Override protected void onDraw(Canvas c) {
        float middle = getHeight() / 2f, centre = getWidth() / 2f;
        if (text.length() == 0) {
            drawIcon(c, centre, middle);
            return;
        }
        // Words that need it may come nearer to the ends than a button with room for them has it.
        int least = Math.min(before() + after(), 2 * style.px(kind == Kind.OPTION ? 8 : 12));
        CharSequence shown = fit(text, Style.TEXT, getWidth() - lead() - least);
        float wide = lead() + wideNow(shown), aside = (before() - after()) / 2f;
        float left = centre - wide / 2 + (reversed() ? -aside : aside);
        write(c, shown, reversed() ? left : left + lead(), middle, ink());
        float half = iconSize() / 2f;
        if (icon != null) drawIcon(c, reversed() ? left + wide - half : left + half, middle);
    }

    private void drawIcon(Canvas c, float x, float y) {
        float half = iconSize() / 2f;
        icon.setTint(kind == Kind.FAINT && isEnabled() ? style.accent : ink());
        icon.setLayoutDirection(getLayoutDirection());
        icon.setBounds(Math.round(x - half), Math.round(y - half), Math.round(x + half), Math.round(y + half));
        icon.draw(c);
    }
}
