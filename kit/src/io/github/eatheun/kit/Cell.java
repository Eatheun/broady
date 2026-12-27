package io.github.eatheun.kit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;

/**
 * One of many in a grid, such as an app: a square picture over its name, both in the middle. Every picture lies on a plate
 * of the same shape.
 */
public class Cell extends Part {
    /** The corner of the plate, as a part of how wide it is. */
    private static final float CORNER = .245f;
    private static final int SIDE = 6;
    /** What a sign has around it on its plate, as a part of how wide that is. */
    private static final float ROUND_SIGN = .2f;
    private final Surface plate;
    private final int size, gap;
    private CharSequence name = "";
    private Drawable picture;
    private boolean sign;

    /** @param size how wide the picture is, and {@code gap} how far the name is under it, in units */
    public Cell(Context c, Style style, int size, int gap) {
        super(c, style);
        this.size = style.px(size);
        this.gap = style.px(gap);
        plate = new Surface(style, style.raised, Math.round(size * CORNER));
        plate.linesLast = true;
        setBackground(new Surface(style, style.bare, Style.BUTTON_CORNER));
        shrinkWhenPressed();
    }

    /**
     * Make a canvas ready for a picture this many pixels wide and high: it is cut to the shape of the plate, and white
     * shows wherever the picture has nothing.
     */
    public static void cut(Canvas c, int size) {
        Path p = new Path();
        p.addRoundRect(0, 0, size, size, size * CORNER, size * CORNER, Path.Direction.CW);
        c.clipPath(p);
        c.drawColor(Style.WHITE);
    }

    /** Show this picture, which covers the plate as one that was {@link #cut} does, or an empty plate for null. */
    public Cell show(CharSequence name, Drawable picture) {
        return show(name, picture, false);
    }

    /** Show a sign of the app's own on a strong plate, in place of a picture. */
    public Cell sign(CharSequence name, Drawable icon) {
        icon.mutate().setTint(style.onAccent);
        return show(name, icon, true);
    }

    private Cell show(CharSequence called, Drawable looks, boolean isSign) {
        if (picture != null) picture.setCallback(null);
        if (looks != null) looks.setCallback(this);
        name = called;
        picture = looks;
        sign = isSign;
        plate.skin(sign ? style.main : style.raised);
        invalidate();
        return this;
    }

    @Override protected boolean verifyDrawable(Drawable d) {
        return d == picture || super.verifyDrawable(d);
    }

    @Override Class<? extends View> role() {
        return Button.class;
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setText(name);
    }

    @Override protected int getSuggestedMinimumWidth() {
        return Math.max(super.getSuggestedMinimumWidth(), size + 2 * style.px(SIDE));
    }

    @Override protected int getSuggestedMinimumHeight() {
        return Math.max(super.getSuggestedMinimumHeight(), size + gap + style.px(style.line(Style.TEXT)));
    }

    @Override protected void onDraw(Canvas c) {
        CharSequence shown = fit(name, Style.TEXT, getWidth() - 2 * style.px(SIDE));
        float line = style.exact(style.line(Style.TEXT));
        int left = (getWidth() - size) / 2, top = Math.round((getHeight() - size - gap - line) / 2);
        plate.setBounds(left, top, left + size, top + size);
        // A picture covers the plate, so only its shadow is seen; a page that slides draws up to 24 of these in each frame.
        if (picture == null || sign) plate.draw(c);
        else plate.shadow(c);
        if (picture != null) {
            int in = sign ? Math.round(size * ROUND_SIGN) : 0;
            picture.setBounds(left + in, top + in, left + size - in, top + size - in);
            picture.draw(c);
        }
        plate.lines(c);
        write(c, shown, (getWidth() - wideNow(shown)) / 2, top + size + gap + line / 2, style.ink);
    }
}
