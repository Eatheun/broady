package io.github.eatheun.kit;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.StateListAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

import java.util.Locale;

/**
 * A part that is one view: it draws its own surface, words and icon, so a screen made of parts has few views. The view is
 * what takes the touch; what is drawn in it can be lower.
 */
abstract class Part extends View {
    final Style style;
    private final TextPaint words = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);

    Part(Context c, Style style) {
        super(c);
        this.style = style;
        words.setTypeface(style.medium);
    }

    /** The control of Android's own that a screen reader names this part after. */
    abstract Class<? extends View> role();

    @Override public final CharSequence getAccessibilityClassName() {
        return role().getName();
    }

    @Override protected final void onMeasure(int w, int h) {
        setMeasuredDimension(resolveSize(getSuggestedMinimumWidth(), w), resolveSize(getSuggestedMinimumHeight(), h));
    }

    @Override protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }

    final boolean reversed() {
        return getLayoutDirection() == LAYOUT_DIRECTION_RTL;
    }

    /** Write its words with the letters of this language, as a Han letter is not the same in each that has it. */
    final void lettersOf(Locale language) {
        words.setTextLocale(language);
    }

    /** How wide words of this size are when nothing holds them back, in pixels. */
    final float wide(CharSequence text, float units) {
        words.setTextSize(style.text(units));
        return words.measureText(text, 0, text.length());
    }

    /**
     * Words of this size in one line as they fit in {@code room} pixels: a larger text size is held back first, then the
     * end is cut. {@link #wideNow} and {@link #write} are about the last words fitted.
     */
    final CharSequence fit(CharSequence text, float units, float room) {
        words.setTextSize(style.fit(words, text, units, room));
        return TextUtils.ellipsize(text, words, room, TextUtils.TruncateAt.END);
    }

    final float wideNow(CharSequence fitted) {
        return words.measureText(fitted, 0, fitted.length());
    }

    /** Write fitted words from {@code left}, with their middle at the height {@code y}. */
    final void write(Canvas c, CharSequence fitted, float left, float y, int colour) {
        words.setColor(colour);
        c.drawText(fitted, 0, fitted.length(), left, y - (words.ascent() + words.descent()) / 2, words);
    }

    /** Pressed, the part is 2% smaller, over 90 ms. Without motion only its tone changes. */
    final void shrinkWhenPressed() {
        if (!style.motion) return;
        StateListAnimator a = new StateListAnimator();
        a.addState(new int[] {android.R.attr.state_pressed, android.R.attr.state_enabled}, scaleTo(.98f));
        a.addState(new int[0], scaleTo(1f));
        setStateListAnimator(a);
    }

    private ObjectAnimator scaleTo(float size) {
        return ObjectAnimator.ofPropertyValuesHolder(this, PropertyValuesHolder.ofFloat(SCALE_X, size),
                PropertyValuesHolder.ofFloat(SCALE_Y, size)).setDuration(90);
    }
}
