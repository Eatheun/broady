package io.github.eatheun.kit;

import android.content.Context;
import android.view.Gravity;
import android.widget.Toast;

/**
 * A short line that says what just happened, and goes by itself. It is over every screen, so it stays up when the screen
 * under it is built again or another one opens.
 */
public final class Message {
    private static final int SIDE = 24, WIDTH = 760, EDGE = 40;
    private final Toast toast;

    public Message(Context c, Style style, CharSequence text) {
        toast = new Toast(c);
        toast.setView(words(c, style, text));
        toast.setDuration(Toast.LENGTH_SHORT);
    }

    /** Stay up about twice as long, for a text that takes longer to read. */
    public Message longer() {
        toast.setDuration(Toast.LENGTH_LONG);
        return this;
    }

    /** Stand this many pixels above the foot of the window, to keep clear of what is there. */
    public Message above(int pixels) {
        toast.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, pixels);
        return this;
    }

    public void show() {
        toast.show();
    }

    /** Words on the dark round plate of a message. A long text breaks onto more lines. */
    static Label words(Context c, Style style, CharSequence text) {
        Label l = new Label(c, style, Label.Kind.STRONG, Style.TEXT, text).whole();
        l.setTextColor(style.onInk);
        l.setBackground(new Surface(style, style.message, Style.LOW / 2));
        int side = style.px(SIDE), air = style.px(10);
        l.setPadding(side, air, side, air);
        l.setMinimumHeight(style.px(Style.LOW));
        l.setMaxWidth(Math.min(style.px(WIDTH), c.getResources().getDisplayMetrics().widthPixels - 2 * style.px(EDGE)));
        return l;
    }
}
