package io.github.eatheun.kit;

import android.content.Context;
import android.widget.LinearLayout;

import java.util.function.IntConsumer;

/** One of a few, at once in sight: a joined bar whose chosen words are filled. */
public final class Choice extends LinearLayout {
    private static final int INSIDE = 4;

    /**
     * @param drawn  how high the bar is drawn: {@link Style#MID}, or {@link Style#LOW} in a list row
     * @param chosen the index of the option it shows as chosen
     * @param picked told the index of an option each time one is tapped
     */
    public Choice(Context c, Style style, int drawn, int chosen, IntConsumer picked, CharSequence... options) {
        super(c);
        setBackground(new Surface(style, style.groove, Surface.ROUND, 0, style.px((Style.TOUCH - drawn) / 2f)));
        setPadding(style.px(INSIDE), 0, style.px(INSIDE), 0);
        setClipChildren(false);
        setClipToPadding(false);
        for (int i = 0; i < options.length; i++) {
            int index = i;
            Button b = Button.words(c, style, Button.Kind.OPTION, options[i]).drawn(drawn - 2 * INSIDE);
            b.setOnClickListener(v -> {
                choose(index);
                picked.accept(index);
            });
            addView(b, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, 1));
        }
        choose(chosen);
    }

    /** Each option says first what they are options of, such as the name of their row. */
    void of(CharSequence name) {
        for (int i = 0; i < getChildCount(); i++) ((Button) getChildAt(i)).of(name);
    }

    /** Show this option as the chosen one. */
    public void choose(int index) {
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).setSelected(i == index);
    }
}
