package io.github.eatheun.broady.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Calendar;
import java.util.Locale;
import java.util.Map;

import io.github.eatheun.broady.core.Env;

/**
 * Shared units, colours and view builders. Every position is written in 1280x720 design units (the NWD K2401 screen)
 * and then scaled to the real screen, so the layout follows the mockup on any screen.
 *
 * Colours are theme tokens (Light/Dark, see {@link #theme}). Views read the tokens when they are created, so changing
 * the theme means rebuilding the interface (HomeActivity.applyTheme).
 */
public final class Ui {
    public static final float W = 1280f, H = 720f;
    public static final int WHITE = 0xFFFFFFFF;

    public static final String LIGHT = "light", DARK = "dark", AUTO = "auto";

    public static boolean dark;
    public static int TEXT, TEXT2, TEXT3, ACCENT, ACCENT_LIGHT, TRACK, OFF, LINE, STROKE, RIPPLE;
    /** Top/bottom gradients: cards, inner panels, fields (search, tabs, chips), boxes over the map, the play button, the sidebar, active items. */
    public static int CARD_T, CARD_B, INNER_T, INNER_B, FIELD_T, FIELD_B, OVER_T, OVER_B, BUTTON_T, BUTTON_B;
    public static int SIDE_A, SIDE_B, SELECT_T, SELECT_B, SELECT_FG, CHIP, WINDOW;
    /** The accent as a fill behind white text and icons; ACCENT and ACCENT_LIGHT are for lines, icons and dots. */
    public static int FILL_T, FILL_B;
    public static int DIALOG;

    /**
     * The corners, spacing and fonts the theme file sets. They start at the values the app was drawn with, so a
     * theme that cannot be read leaves the screen exactly as it was. {@link #theme} puts the file's values here.
     */
    public static float cornerCard = 26, cornerInner = 20, sidebarWidth = 108, contentEdge = 128;
    /** The font families the theme file names, used by {@link #init}. */
    public static String familyRegular = "sans-serif", familyMedium = "sans-serif-medium",
            familyBold = "sans-serif";

    public static Typeface regular = Typeface.DEFAULT, medium = Typeface.DEFAULT, bold = Typeface.DEFAULT_BOLD;
    /** High-contrast theme on: stronger text, cards and edges. Set from Settings before the theme is applied. */
    public static boolean contrast;
    /** Reduced motion on: no ripple or page animation. Set from Settings before views are built. */
    public static boolean reduceMotion;
    /** Text size multiplier from Settings, applied to every text built through {@link #text}. */
    public static float fontScale = 1f;
    /** True when the chosen language reads right-to-left, so {@link #at} mirrors the layout. Set before building. */
    public static boolean layoutRtl;

    static {
        theme(false);
    }

    private Ui() { }

    public static void theme(boolean d) {
        dark = d;
        if (d) {
            // Dark: dark blue-violet glass over the wallpaper, with a periwinkle accent taken from the wallpaper line.
            TEXT = 0xFFF1F0F8;
            TEXT2 = 0xFFB3B2CA;
            TEXT3 = 0xFF7F7E99;
            ACCENT = 0xFF7076F0;
            ACCENT_LIGHT = 0xFF9EA3FF;
            FILL_T = 0xFF9EA3FF;
            FILL_B = 0xFF7076F0;
            TRACK = 0x33FFFFFF;
            OFF = 0x4DFFFFFF;
            LINE = 0x26FFFFFF;
            STROKE = 0x2EFFFFFF;
            RIPPLE = 0x33FFFFFF;
            CARD_T = 0x9E23243A;
            CARD_B = 0x8A15162A;
            INNER_T = 0x1FFFFFFF;
            INNER_B = 0x0FFFFFFF;
            FIELD_T = 0x29FFFFFF;
            FIELD_B = 0x14FFFFFF;
            OVER_T = 0xEB23253C;
            OVER_B = 0xE01A1C30;
            BUTTON_T = 0x40FFFFFF;
            BUTTON_B = 0x1FFFFFFF;
            SIDE_A = 0xB3121320;
            SIDE_B = 0x8C121320;
            SELECT_T = 0x597076F0;
            SELECT_B = 0x387076F0;
            SELECT_FG = 0xFFD2D4FF;
            CHIP = 0x1FFFFFFF;
            WINDOW = 0xFF15151F;
            DIALOG = android.R.style.Theme_DeviceDefault_Dialog_Alert;
        } else {
            TEXT = 0xFF16161A;
            TEXT2 = 0xFF5E5850;
            TEXT3 = 0xFF948C82;
            ACCENT = 0xFF1A6DEB;
            ACCENT_LIGHT = 0xFF4C93F7;
            FILL_T = 0xFF4C93F7;
            FILL_B = 0xFF1A6DEB;
            TRACK = 0x29000000;
            OFF = 0x4D000000;
            LINE = 0x26000000;
            STROKE = 0xB3FFFFFF;
            RIPPLE = 0x26000000;
            CARD_T = 0x8FFFFFFF;
            CARD_B = 0x5CFFFFFF;
            INNER_T = 0xA6FFFFFF;
            INNER_B = 0x80FFFFFF;
            FIELD_T = 0xA6FFFFFF;
            FIELD_B = 0x80FFFFFF;
            OVER_T = 0xF5FFFFFF;
            OVER_B = 0xEBFFFFFF;
            BUTTON_T = 0xF2FFFFFF;
            BUTTON_B = 0xCCF4F1EC;
            SIDE_A = 0x8CFFFFFF;
            SIDE_B = 0x66FFFFFF;
            SELECT_T = 0xF2EEF5FE;
            SELECT_B = 0xE6DCE9FC;
            SELECT_FG = 0xFF1A6DEB;
            CHIP = 0x73FFFFFF;
            WINDOW = 0xFFE9DCCB;
            DIALOG = android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        }
        applyLook(d);
        if (contrast) boostContrast();
    }

    /**
     * Put the colours, corners, spacing and fonts of a theme file over the values above. A file that has not
     * been read, or that could not be read, leaves them alone: the screen is then exactly the built-in one.
     */
    private static void applyLook(boolean d) {
        ThemeFile f = Look.loaded();
        if (f == null) return;
        Map<String, Integer> c = d ? f.night : f.day;
        TEXT = c.get("text");
        TEXT2 = c.get("text-2");
        TEXT3 = c.get("text-3");
        ACCENT = c.get("accent");
        ACCENT_LIGHT = c.get("accent-light");
        FILL_T = c.get("fill-top");
        FILL_B = c.get("fill-bottom");
        TRACK = c.get("track");
        OFF = c.get("off");
        LINE = c.get("line");
        STROKE = c.get("stroke");
        RIPPLE = c.get("ripple");
        CARD_T = c.get("card-top");
        CARD_B = c.get("card-bottom");
        INNER_T = c.get("inner-top");
        INNER_B = c.get("inner-bottom");
        FIELD_T = c.get("field-top");
        FIELD_B = c.get("field-bottom");
        OVER_T = c.get("over-top");
        OVER_B = c.get("over-bottom");
        BUTTON_T = c.get("button-top");
        BUTTON_B = c.get("button-bottom");
        SIDE_A = c.get("side-top");
        SIDE_B = c.get("side-bottom");
        SELECT_T = c.get("select-top");
        SELECT_B = c.get("select-bottom");
        SELECT_FG = c.get("select-fg");
        CHIP = c.get("chip");
        WINDOW = c.get("window");
        cornerCard = f.numbers.get("corner-card");
        cornerInner = f.numbers.get("corner-inner");
        sidebarWidth = f.numbers.get("sidebar-width");
        contentEdge = f.numbers.get("content-edge");
        familyRegular = f.fonts.get("font-regular");
        familyMedium = f.fonts.get("font-medium");
        familyBold = f.fonts.get("font-bold");
    }

    /** Make the current theme read with higher contrast, on top of the Light/Dark tokens. */
    private static void boostContrast() {
        if (dark) {
            TEXT = 0xFFFFFFFF;
            TEXT2 = 0xFFE9E9F2;
            TEXT3 = 0xFFC9C9DA;
            ACCENT = 0xFFE4E6FF;
            ACCENT_LIGHT = 0xFFF1F2FF;
            FILL_T = 0xFF5F65DE;
            FILL_B = 0xFF545AD2;
            TRACK = 0x61FFFFFF;
            STROKE = 0xA6FFFFFF;
            CARD_T = 0xF214152A;
            CARD_B = 0xF20C0D20;
            WINDOW = 0xFF000000;
        } else {
            TEXT = 0xFF000000;
            TEXT2 = 0xFF2B2721;
            TEXT3 = 0xFF4C463E;
            ACCENT = 0xFF0A3480;
            ACCENT_LIGHT = 0xFF0B3A8C;
            FILL_T = 0xFF2E6FE0;
            FILL_B = 0xFF0B4FC0;
            SELECT_FG = 0xFF0B4FC0;
            TRACK = 0x70000000;
            STROKE = 0xB3000000;
            CARD_T = 0xF5FFFFFF;
            CARD_B = 0xF0FFFFFF;
            WINDOW = 0xFFFFFFFF;
        }
    }

    public static String themePref(Context c) {
        return c.getSharedPreferences("ui", Context.MODE_PRIVATE).getString("theme", LIGHT);
    }

    /** The launcher's own settings, so the file name is not repeated around the code. */
    public static android.content.SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("ui", Context.MODE_PRIVATE);
    }

    public static void setThemePref(Context c, String t) {
        c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("theme", t).apply();
    }

    /** The sidebar on the right of the screen (for cars whose head unit is closer to the driver's right hand). */
    public static boolean sidebarRight(Context c) {
        return c.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("sidebarRight", false);
    }

    public static void setSidebarRight(Context c, boolean right) {
        c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("sidebarRight", right).apply();
    }

    /** The speedometer in the top-right card; when hidden, the map widens to fill the card. */
    public static boolean showSpeed(Context c) {
        return c.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("showSpeed", true);
    }

    public static void setShowSpeed(Context c, boolean show) {
        c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("showSpeed", show).apply();
    }

    /** The speed unit choice: "" follows the unit's region, "kmh" or "mph" is the explicit choice. */
    public static final String SPEED_FOLLOW = "", SPEED_KMH = "kmh", SPEED_MPH = "mph";

    /** True when the speedometer should read in km/h. Before a choice it follows the region of the unit's own system
     *  locale, never the interface language. */
    public static boolean speedKmh(Context c) {
        String u = Env.saved(c, "speedUnit", SPEED_FOLLOW);
        if (SPEED_MPH.equals(u)) return false;
        if (SPEED_KMH.equals(u)) return true;
        return !usesMph(unitLocale());
    }

    public static void setSpeedUnitKmh(Context c, boolean kmh) {
        c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("speedUnit", kmh ? SPEED_KMH : SPEED_MPH).apply();
    }

    /** The few regions that read road speed in miles per hour. */
    private static boolean usesMph(Locale unit) {
        String region = unit.getCountry();
        return "US".equals(region) || "GB".equals(region) || "LR".equals(region) || "MM".equals(region);
    }

    /** High-contrast theme: stronger text, accent, card fill and edges, so it reads in bright sunlight. */
    public static boolean highContrast(Context c) {
        return Env.saved(c, "highContrast", false);
    }

    public static void setHighContrast(Context c, boolean on) {
        c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("highContrast", on).apply();
    }

    /** Reduced motion: no ripple or page animation. */
    public static boolean reducedMotion(Context c) {
        return Env.saved(c, "reducedMotion", false);
    }

    public static void setReducedMotion(Context c, boolean on) {
        c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("reducedMotion", on).apply();
    }

    /** The multiplier for the chosen text size. */
    public static float textScale(Context c) {
        String v = textSizePref(c);
        if ("small".equals(v)) return 0.9f;
        if ("large".equals(v)) return 1.2f;
        return 1f;
    }

    public static void setTextScale(Context c, String size) {
        c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("textSize", size).apply();
    }

    /** The text size choice: "small", "normal" (the default) or "large". An unknown one is normal. */
    public static String textSizePref(Context c) {
        String v = Env.saved(c, "textSize", "normal");
        return "small".equals(v) || "large".equals(v) ? v : "normal";
    }

    /** Read the display settings into the statics the view builders use. Call before building or theming. */
    public static void loadDisplay(Context c) {
        contrast = highContrast(c);
        reduceMotion = reducedMotion(c);
        fontScale = textScale(c);
    }

    /** The unit's own system locale, which the interface language never changes. */
    public static Locale unitLocale() {
        return Resources.getSystem().getConfiguration().getLocales().get(0);
    }

    /** True when the chosen language reads right-to-left, so the layout mirrors. */
    public static boolean rtl(Context c) {
        return TextUtils.getLayoutDirectionFromLocale(Env.locale(c)) == View.LAYOUT_DIRECTION_RTL;
    }

    /** The theme that should be active now; Auto means dark from 18:00 to 06:00. */
    public static boolean wantDark(Context c) {
        String t = themePref(c);
        if (AUTO.equals(t)) {
            int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            return h >= 18 || h < 6;
        }
        return DARK.equals(t);
    }

    public static void init(int w, int h) {
        Env.s = Math.min(w / W, h / H);
        regular = Typeface.create(familyRegular, Typeface.NORMAL);
        medium = Typeface.create(familyMedium, Typeface.NORMAL);
        bold = Typeface.create(familyBold, Typeface.BOLD);
    }

    public static float pxf(float u) {
        return u * Env.s;
    }

    public static FrameLayout.LayoutParams at(float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.max(1, Env.px(w)), Math.max(1, Env.px(h)));
        lp.topMargin = Env.px(y);
        // Right-to-left: x is measured from the right edge, so the whole layout mirrors.
        if (layoutRtl) lp.rightMargin = Env.px(x);
        else lp.leftMargin = Env.px(x);
        return lp;
    }

    /**
     * Place a view. At a larger text size, a text box too low for its lines grows upwards, so the last baseline stays
     * where the layout put it. Set the number of lines before calling this.
     */
    public static <T extends View> T add(ViewGroup parent, T v, float x, float y, float w, float h) {
        if (fontScale > 1f && v instanceof TextView) {
            TextView t = (TextView) v;
            Paint.FontMetrics m = t.getPaint().getFontMetrics();
            float need = (m.descent - m.ascent) * t.getMaxLines() / Env.s + 1;
            if (need > h) {
                float lift = (need - m.descent / Env.s) * (1 - 1 / fontScale);
                y -= lift;
                h = Math.max(h + lift, need);
            }
        }
        parent.addView(v, at(x, y, w, h));
        return v;
    }

    /** The width of a one-line text in design units. */
    public static float width(TextView t) {
        return t.getPaint().measureText(t.getText().toString()) / Env.s;
    }

    /** Show a one-line text of the given size; a larger text size is held back as far as needed to fit in w. */
    public static void textIn(TextView t, String text, float size, float w) {
        t.setText(text);
        float normal = pxf(size), px = normal * fontScale;
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        // The width does not shrink exactly with the size, so measure again after every step.
        while (px > normal && width(t) > w) {
            px = Math.max(normal, px - 0.25f);
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        }
    }

    /** The spoken description of a control made of several texts; empty ones are skipped. */
    public static String spoken(CharSequence... parts) {
        StringBuilder b = new StringBuilder();
        for (CharSequence p : parts) {
            if (TextUtils.isEmpty(p)) continue;
            if (b.length() > 0) b.append(", ");
            b.append(p);
        }
        return b.toString();
    }

    /** The gravity for text at the start edge of the layout; plain START follows the direction of the text instead. */
    public static int textStart() {
        return layoutRtl ? Gravity.RIGHT : Gravity.START;
    }

    public static TextView text(Context c, float size, Typeface tf, int color) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, pxf(size) * fontScale);
        t.setTypeface(tf);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(textStart());
        return t;
    }

    public static ImageView icon(Context c, int res, int tint) {
        ImageView iv = new ImageView(c);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageResource(res);
        if (tint != 0) iv.setImageTintList(ColorStateList.valueOf(tint));
        return iv;
    }

    /** A glass panel: translucent, brighter at the top, with a thin edge. radius < 0 means a circle. */
    public static GradientDrawable glass(float radius, int top, int bottom) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {top, bottom});
        shape(g, radius);
        g.setStroke(Math.max(1, Env.px(1.5f)), STROKE);
        return g;
    }

    public static GradientDrawable card() {
        return glass(cornerCard, CARD_T, CARD_B);
    }

    public static GradientDrawable inner() {
        return glass(cornerInner, INNER_T, INNER_B);
    }

    /** Search fields, tab bars, secondary buttons. */
    public static GradientDrawable field(float radius) {
        return glass(radius, FIELD_T, FIELD_B);
    }

    /** A box sitting on top of the map. */
    public static GradientDrawable over(float radius) {
        return glass(radius, OVER_T, OVER_B);
    }

    public static GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        shape(g, radius);
        return g;
    }

    /** The blue fill of an active button or tab. */
    public static GradientDrawable accent(float radius) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {FILL_T, FILL_B});
        shape(g, radius);
        return g;
    }

    private static void shape(GradientDrawable g, float radius) {
        if (radius < 0) g.setShape(GradientDrawable.OVAL);
        else g.setCornerRadius(pxf(radius));
    }

    /** The press effect (ripple) over the view's content. Skipped when reduced motion is on. */
    public static void pressable(View v, float radius) {
        if (!reduceMotion) v.setForeground(new RippleDrawable(ColorStateList.valueOf(RIPPLE), null, round(WHITE, radius)));
        v.setClickable(true);
    }

    /** Clip the view's content into a rounded square. */
    public static void clip(View v, final float radius) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), pxf(radius));
            }
        });
        v.setClipToOutline(true);
    }

    public static String mmss(long ms) {
        long s = Math.max(0, ms / 1000);
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }
}
