package io.github.eatheun.kit;

import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** What a part draws itself. It has its colours from the style, so nothing fades or filters it. */
abstract class Drawn extends Drawable {
    @Override public final void setAlpha(int alpha) { }

    @Override public final void setColorFilter(ColorFilter f) { }

    @Override public final int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
