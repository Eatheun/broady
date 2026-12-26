package io.github.eatheun.kit;

import android.content.Context;
import android.view.View;

/** A question or a warning with its whole text, and two answers to it. */
public final class Question extends Popup {
    private static final int WIDTH = 760, SIDE = 28;

    /** @param title says what it is about where the text alone does not, or null */
    public Question(Context c, Style style, CharSequence title, CharSequence text) {
        super(c, style, title == null ? text : title);
        wide(WIDTH);
        if (title != null) add(new Label(c, style, Label.Kind.STRONG, Style.LARGE, title).whole(), SIDE, SIDE, 0);
        View words = new Label(c, style, Label.Kind.PLAIN, Style.TEXT, text).whole();
        int side = style.px(SIDE);
        words.setPadding(side, title == null ? side : style.px(12), side, style.px(24));
        scrolls(words, null);
    }
}
