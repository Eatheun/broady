package io.github.eatheun.broady.cards;

import android.app.Activity;
import android.content.Context;
import android.widget.FrameLayout;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.ui.LayoutFile;
import io.github.eatheun.broady.ui.Stage;
import io.github.eatheun.broady.ui.Theme;
import io.github.eatheun.broady.units.Units;
import io.github.eatheun.kit.Plate;
import io.github.eatheun.kit.Reading;
import io.github.eatheun.kit.Slider;
import io.github.eatheun.kit.Style;

/**
 * The Volume and Brightness slider card: the level as the shell shows it, and a slider beside it. It follows changes made
 * elsewhere (physical buttons, the system).
 */
public final class SliderCard extends FrameLayout {
    /** The 0..1 value source the slider controls, which also tells of changes made elsewhere. */
    public interface Source extends Slider.Source {
        public void watch(Runnable changed);

        public void unwatch();
    }

    /** The free edge at the start, and between the level and its slider. */
    private static final float EDGE = 8;
    private final Source src;
    private final Reading reading;
    private final Slider slider;
    private final Runnable changed = this::follow;
    private boolean visible;

    public SliderCard(Context c, int icon, String label, Source source) {
        super(c);
        src = source;
        setBackground(Plate.card(Theme.style));
        setClipChildren(false);
        float[] size = LayoutFile.min("volume");
        float y = (size[1] - Style.TOUCH) / 2, x = 2 * EDGE + Style.TOUCH;
        reading = Stage.add(this, new Reading(c, Theme.style, c.getDrawable(icon), label, false), EDGE, y, Style.TOUCH,
                Style.TOUCH);
        // The slider beside it says the same to a screen reader, and only that can be moved.
        reading.setClickable(false);
        reading.setFocusable(false);
        reading.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        slider = Stage.add(this, Slider.toTheSide(c, Theme.style, label, new Moved()), x, y, size[0] - x - 2 * EDGE,
                Style.TOUCH);
        reading.show(src.get());
    }

    /** The source, whose level is shown as the slider moves it. */
    private final class Moved implements Slider.Source {
        @Override public float get() {
            return src.get();
        }

        @Override public void set(float v) {
            src.set(v);
            reading.show(v);
        }

        @Override public float stepSize() {
            return src.stepSize();
        }

        @Override public void release() {
            src.release();
            reading.show(src.get());
        }
    }

    /** The level changed elsewhere: it is shown only while the card can be seen, and once when it comes up. */
    private void follow() {
        if (!visible) return;
        slider.pull();
        reading.show(src.get());
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        src.watch(changed);
    }

    /** The shell of another screen may have moved the level while Home was hidden. */
    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        visible = v;
        follow();
    }

    @Override protected void onDetachedFromWindow() {
        src.unwatch();
        super.onDetachedFromWindow();
    }

    /**
     * Volume. The value source comes from the unit of this head unit ({@link Units}): the media volume on an ordinary
     * unit, and the knob value on a firmware that keeps the real volume out of Android.
     */
    public static SliderCard volume(Context c) {
        return new SliderCard(c, R.drawable.ic_volume, c.getString(R.string.volume), Units.get(c).volume(c));
    }

    /** Screen brightness, from the unit of this head unit ({@link Units}). */
    public static SliderCard brightness(Activity a) {
        return new SliderCard(a, R.drawable.ic_brightness, a.getString(R.string.brightness),
                Units.get(a).brightness(a));
    }
}
