package io.github.eatheun.kit;

import android.content.Context;
import android.util.TypedValue;
import android.view.View.MeasureSpec;

/**
 * A question or a warning with its whole text, and two answers to it.
 *
 * <p>Nobody should agree to what is still below the edge. So where the text is too long for the window the card gets
 * wider, and then the text smaller. Only a text that is too long even so has to be scrolled.
 */
public final class Question extends Popup {
    private static final int WIDTH = 760, SIDE = 28, ROOM_X = 40, ROOM_Y = 24;
    /** The text is never smaller than in Android's own dialogs. */
    private static final int LEAST = 16;

    private final Label words;

    /** @param title says what it is about where the text alone does not, or null */
    public Question(Context c, Style style, CharSequence title, CharSequence text) {
        super(c, style, title == null ? text : title);
        wide(WIDTH);
        room(ROOM_X, ROOM_Y);
        if (title != null) add(new Label(c, style, Label.Kind.STRONG, Style.LARGE, title).whole(), SIDE, SIDE, 0);
        words = new Label(c, style, Label.Kind.PLAIN, Style.TEXT, text).whole();
        int side = style.px(SIDE);
        words.setPadding(side, title == null ? side : style.px(12), side, style.px(24));
        scrolls(words, null);
    }

    @Override int widthIn(int room, int high) {
        int own = super.widthIn(room, high);
        float size = style.text(Style.TEXT);
        if (fits(own, high, size)) return own;
        size(TextFit.size(style.exact(LEAST), size, s -> fits(room, high, (float) s)));
        return room;
    }

    private void size(float pixels) {
        words.setTextSize(TypedValue.COMPLEX_UNIT_PX, pixels);
    }

    /** Whether the card shows all of the text at this size, which it then has. */
    private boolean fits(int width, int high, float size) {
        size(size);
        card.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED);
        return card.getMeasuredHeight() <= high;
    }
}
