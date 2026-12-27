package io.github.eatheun.broady.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import io.github.eatheun.broady.core.Env;

/**
 * Where things go. Every position is written in units: one unit is one density-independent pixel, unless the screen
 * would then be less than 1024x600 units, or more than 1600x900 in both directions; then the screen is that many units
 * in its tighter direction ({@link LayoutFile#scale}). Home's format 2 layout, with its shell, and the first start fill
 * the whole screen in units ({@link #screenW} by {@link #screenH}), and All Apps, Settings and the arcade what the shell
 * leaves of it. Only a format 1 Home, with its shell, is written for a 1280x720 stage ({@link #W} by {@link #H}) that is
 * scaled to fit the screen ({@link #scale}).
 */
public final class Stage {
    /** The stage a format 1 Home is written for, in units. */
    public static final float W = 1280f, H = 720f;
    /** The whole screen in units, set by {@link #init}. */
    public static float screenW = W, screenH = H;
    /** True when the chosen language reads right-to-left, so {@link #at} mirrors the layout. Set before building. */
    public static boolean rtl;

    private Stage() { }

    /** Set the units for a screen of {@code w} by {@code h} pixels at this display density. */
    public static void init(int w, int h, float density) {
        Env.s = LayoutFile.scale(w, h, density);
        screenW = w / Env.s;
        screenH = h / Env.s;
    }

    /** How much the 1280x720 stage is scaled to fit the screen: 1 when the screen is exactly that many units. */
    public static float scale() {
        return Math.min(screenW / W, screenH / H);
    }

    /**
     * Add a stage to {@code parent}: right-to-left languages mirror it, and it is scaled about its centre by
     * {@link #scale}, before which it may overhang the window.
     */
    public static FrameLayout on(FrameLayout parent) {
        FrameLayout s = new FrameLayout(parent.getContext());
        s.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        parent.addView(s, new FrameLayout.LayoutParams(Env.px(W), Env.px(H), Gravity.CENTER));
        s.setScaleX(scale());
        s.setScaleY(scale());
        return s;
    }

    /**
     * A layer over all of {@code parent}, for what has a shadow. It does not clip what is in it, and its parent does, so a
     * change in the layer draws no more than that parent again, and a change beside it only itself.
     */
    public static FrameLayout raised(FrameLayout parent) {
        FrameLayout layer = new FrameLayout(parent.getContext());
        layer.setClipChildren(false);
        parent.addView(layer, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        return layer;
    }

    /** An icon in one colour, as large as the place it gets. */
    public static ImageView icon(Context c, int res, int colour) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setImageTintList(ColorStateList.valueOf(colour));
        return v;
    }

    public static FrameLayout.LayoutParams at(float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.max(1, Env.px(w)), Math.max(1, Env.px(h)));
        lp.topMargin = Env.px(y);
        // Right-to-left: x is measured from the right edge, so the whole layout mirrors.
        if (rtl) lp.rightMargin = Env.px(x);
        else lp.leftMargin = Env.px(x);
        return lp;
    }

    /**
     * Place a view. At a larger text size, a text box too low for its lines grows upwards, so the last baseline stays
     * where the layout put it. Set the number of lines before calling this.
     */
    public static <T extends View> T add(ViewGroup parent, T v, float x, float y, float w, float h) {
        if (Words.scale > 1f && v instanceof TextView) {
            TextView t = (TextView) v;
            Paint.FontMetrics m = t.getPaint().getFontMetrics();
            float[] box = TextFit.grow(h, m.ascent / Env.s, m.descent / Env.s, t.getMaxLines(), Words.scale);
            y -= box[0];
            h = box[1];
        }
        parent.addView(v, at(x, y, w, h));
        return v;
    }

    /** The gravity for text at the start edge of the layout; plain START follows the direction of the text instead. */
    public static int start() {
        return rtl ? Gravity.RIGHT : Gravity.START;
    }
}
