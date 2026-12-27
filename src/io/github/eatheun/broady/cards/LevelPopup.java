package io.github.eatheun.broady.cards;

import android.content.Context;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.kit.Slider;
import io.github.eatheun.kit.SliderPopup;

/**
 * The volume or the brightness on one tall slider, opened from the two buttons in the shell. A tall slider is what a
 * driver's thumb expects from a wheel-side control, and it can be dragged by feel without looking.
 */
final class LevelPopup {
    /** Saved once a driver has dragged one of the two, who then needs no line that says how. */
    private static final String DRAGGED = "levelDragged";

    private LevelPopup() { }

    /** The popup for volume, or for brightness when volume is false, moving the level {@code src}. */
    static SliderPopup of(Context c, boolean volume, SliderCard.Source src) {
        Slider slider = Slider.up(c, Theme.style, c.getDrawable(volume ? R.drawable.ic_volume : R.drawable.ic_brightness),
                c.getString(volume ? R.string.volume : R.string.brightness), src);
        SliderPopup p = new SliderPopup(c, Theme.style, slider);
        if (Env.saved(c, DRAGGED, false)) return p;
        p.hint(c.getString(R.string.level_hint));
        slider.onDrag(() -> {
            p.hideHint();
            Choices.prefs(c).edit().putBoolean(DRAGGED, true).apply();
        });
        return p;
    }
}
