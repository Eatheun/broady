package io.github.eatheun.kit;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

/** One tall slider and nothing else, as round as it is wide. */
public final class SliderPopup extends Popup {
    private static final int WIDTH = 136, HEIGHT = 460, INSIDE = 10, ROOM = 90, HINT_GAP = 16;
    private final Slider slider;
    private Label hint;

    public SliderPopup(Context c, Style style, Slider slider) {
        super(c, style, slider.getContentDescription(), Surface.ROUND);
        this.slider = slider;
        wide(WIDTH);
        room(0, ROOM);
        int in = style.px(INSIDE);
        card.setPadding(in, in, in, in);
        slider.setMinimumHeight(style.px(HEIGHT - 2 * INSIDE));
        fills(slider);
    }

    /** The level may have changed elsewhere: show what it is now. */
    public void pull() {
        slider.pull();
    }

    /** Say above the card how the slider works, until {@link #hideHint}. */
    public SliderPopup hint(CharSequence text) {
        hint = Message.words(getContext(), style, text);
        beside(hint, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL | Gravity.TOP));
        card.addOnLayoutChangeListener((v, l, top, r, b, ol, ot, or, ob) ->
                hint.setTranslationY(top - style.px(HINT_GAP) - hint.getMeasuredHeight()));
        return this;
    }

    public void hideHint() {
        if (hint != null) hint.setVisibility(View.GONE);
    }
}
