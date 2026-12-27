package io.github.eatheun.broady.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;

import io.github.eatheun.broady.core.Env;
import io.github.eatheun.kit.Style;

/**
 * The boxes, the icons and the press effect of the screens that are not made of the kit's parts yet, in the colours of
 * {@link Theme}. In high contrast every box has a line around it, as the kit's parts have.
 */
public final class Shapes {
    /** How strong the press effect is by day and by night, of 255. */
    private static final int PRESS_DAY = 0x26, PRESS_NIGHT = 0x33;

    private Shapes() { }

    /** A card, or anything else that lies on the ground or on the map. */
    public static GradientDrawable card(float radius) {
        return box(radius, Theme.CARD, Theme.CARD_2);
    }

    public static GradientDrawable card() {
        return card(Style.CARD_CORNER);
    }

    /** What lies on a card and is not to stand out: a panel, a button that is not the main one, a choice not picked. */
    public static GradientDrawable quiet(float radius) {
        return box(radius, Theme.WELL_2, Theme.WELL_2);
    }

    public static GradientDrawable quiet() {
        return quiet(Style.BUTTON_CORNER);
    }

    /** The mark behind the chosen one of several. */
    public static GradientDrawable chosen(float radius) {
        return box(radius, Theme.SOFT, Theme.SOFT);
    }

    /** The fill of an active button or tab; what is on it is drawn in {@link Theme#ON_ACCENT}. */
    public static GradientDrawable accent(float radius) {
        return box(radius, Theme.ACCENT_1, Theme.ACCENT_2);
    }

    /** A shape in one colour, without a line. */
    public static GradientDrawable round(int colour, float radius) {
        return fill(radius, colour, colour);
    }

    private static GradientDrawable box(float radius, int head, int foot) {
        GradientDrawable g = fill(radius, head, foot);
        if (Theme.contrast) g.setStroke(Math.max(1, Env.px(1.5f)), Theme.EDGE);
        return g;
    }

    /** A shape without an edge; radius < 0 means a circle. One colour is filled plainly, with no gradient to draw. */
    private static GradientDrawable fill(float radius, int head, int foot) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {head, foot});
        if (head == foot) g.setColor(head);
        if (radius < 0) g.setShape(GradientDrawable.OVAL);
        else g.setCornerRadius(Env.pxf(radius));
        return g;
    }

    public static ImageView icon(Context c, int res, int tint) {
        ImageView iv = new ImageView(c);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageResource(res);
        if (tint != 0) iv.setImageTintList(ColorStateList.valueOf(tint));
        return iv;
    }

    /** The press effect (ripple) over the view's content. Skipped when reduced motion is on. */
    public static void pressable(View v, float radius) {
        if (!Theme.still) {
            int wave = Theme.alpha(Theme.INK, Theme.dark ? PRESS_NIGHT : PRESS_DAY);
            v.setForeground(new RippleDrawable(ColorStateList.valueOf(wave), null, round(Theme.INK, radius)));
        }
        v.setClickable(true);
    }

    /** Clip the view's content into a rounded square. */
    public static void clip(View v, final float radius) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Env.pxf(radius));
            }
        });
        v.setClipToOutline(true);
    }
}
