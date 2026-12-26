package io.github.eatheun.broady.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.location.Location;
import android.os.Build;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.Loc;
import io.github.eatheun.broady.core.Messages;
import io.github.eatheun.broady.core.Prefs;
import io.github.eatheun.broady.core.Sun;
import io.github.eatheun.kit.Style;

/**
 * Shared units, colours and view builders. Every position is written in units: one unit is one density-independent
 * pixel, unless the screen would then be less than 1024x600 units, or more than 1600x900 in both directions; then the
 * screen is that many units in its tighter direction ({@link LayoutFile#scale}). Home's format 2 layout, and the shell
 * the other screens carry with it, fill the whole screen in units ({@link #screenW} by {@link #screenH}), and the arcade
 * fills what the shell leaves of it; All Apps, Settings, the first-run card and a format 1 Home, with its shell, are
 * written for a 1280x720 stage ({@link #W} by {@link #H}) that is scaled to fit the screen ({@link #stageScale}). All
 * Apps and Settings take the whole width of a screen that is wider than that.
 *
 * Colours are theme tokens (Light/Dark, see {@link #theme}). Views read the tokens when they are created, so changing
 * the theme means rebuilding the interface (HomeActivity.applyTheme).
 */
public final class Ui {
    /** The stage All Apps, Settings, the first-run card and a format 1 Home are written for, in units. */
    public static final float W = 1280f, H = 720f;
    /** The whole screen in units, set by {@link #init}. */
    public static float screenW = W, screenH = H;

    public static final String LIGHT = "light", DARK = "dark", AUTO = "auto";

    public static boolean dark;
    /** The last Auto answer and what decided it, so the log has a line only when either changes. */
    private static String autoWhy;
    public static int TEXT, TEXT2, TEXT3, ACCENT, ACCENT_LIGHT, TRACK, OFF, LINE, STROKE, RIPPLE;
    /** Top/bottom gradients: cards, inner panels, fields (search, tabs, chips), boxes over the map, the play button, the shell, active items. */
    public static int CARD_T, CARD_B, INNER_T, INNER_B, FIELD_T, FIELD_B, OVER_T, OVER_B, BUTTON_T, BUTTON_B;
    public static int SIDE_A, SIDE_B, SELECT_T, SELECT_B, SELECT_FG, CHIP, WINDOW, MAP;
    /** What the dark parts of map tiles are drawn in; its alpha is how strongly tiles are muted (MapRules.muted). */
    public static int MAP_INK;
    /** The accent as a fill, and the text and icons on it; ACCENT and ACCENT_LIGHT are for lines, icons and dots. */
    public static int FILL_T, FILL_B, ON_ACCENT;
    /** What the arcade's games draw their five kinds of piece in. */
    public static final int[] PIECE = new int[5];
    /** The look of the kit's parts, which dialogs and short messages are made of; set by {@link #kit}. */
    public static Style style;

    /** The corners, spacing and fonts of the theme file, set by {@link #theme}. */
    public static float cornerCard, cornerInner, contentEdge;
    /** The font families the theme file names, used by {@link #init}. */
    public static String familyRegular, familyMedium, familyBold;

    public static Typeface regular = Typeface.DEFAULT, medium = Typeface.DEFAULT, bold = Typeface.DEFAULT_BOLD;
    /** High-contrast theme on: stronger text, cards and edges. Set from Settings before the theme is applied. */
    public static boolean contrast;
    /** Reduced motion on: no ripple or page animation. Set from Settings before views are built. */
    public static boolean reduceMotion;
    /** Text size multiplier from Settings, applied to every text built through {@link #text}. */
    public static float fontScale = 1f;
    /** True when the chosen language reads right-to-left, so {@link #at} mirrors the layout. Set before building. */
    public static boolean layoutRtl;

    private Ui() { }

    /**
     * Take the colours of the day or the night look, and the corners, spacing and fonts, from a theme file; the
     * built-in look is the theme.css that ships in the app ({@link Look#theme(Context)}). With high contrast on, the
     * file's contrast colours go on top.
     */
    public static void theme(ThemeFile f, boolean d) {
        dark = d;
        Map<String, Integer> c = new HashMap<String, Integer>(d ? f.night : f.day);
        if (contrast) c.putAll(d ? f.nightContrast : f.dayContrast);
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
        MAP = c.get("map");
        MAP_INK = c.get("map-ink");
        ON_ACCENT = c.get("on-accent");
        for (int i = 0; i < PIECE.length; i++) PIECE[i] = c.get("piece-" + (i + 1));
        cornerCard = f.numbers.get("corner-card");
        cornerInner = f.numbers.get("corner-inner");
        contentEdge = f.numbers.get("content-edge");
        familyRegular = f.fonts.get("font-regular");
        familyMedium = f.fonts.get("font-medium");
        familyBold = f.fonts.get("font-bold");
    }

    public static String themePref(Context c) {
        return prefs(c).getString("theme", LIGHT);
    }

    /** The launcher's own settings, so the file name is not repeated around the code. */
    public static android.content.SharedPreferences prefs(Context c) {
        return Prefs.get(c, "ui");
    }

    public static void setThemePref(Context c, String t) {
        prefs(c).edit().putString("theme", t).apply();
    }

    /** A start shell on the right of the screen (for cars whose head unit is closer to the driver's right hand). */
    public static boolean sidebarRight(Context c) {
        return prefs(c).getBoolean("sidebarRight", false);
    }

    public static void setSidebarRight(Context c, boolean right) {
        prefs(c).edit().putBoolean("sidebarRight", right).apply();
    }

    /** The speedometer in the speed panel; when hidden, the destination takes its place. */
    public static boolean showSpeed(Context c) {
        return prefs(c).getBoolean("showSpeed", true);
    }

    public static void setShowSpeed(Context c, boolean show) {
        prefs(c).edit().putBoolean("showSpeed", show).apply();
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
        prefs(c).edit().putString("speedUnit", kmh ? SPEED_KMH : SPEED_MPH).apply();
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
        prefs(c).edit().putBoolean("highContrast", on).apply();
    }

    /**
     * The Advanced switch in Settings: custom cards, and the rows for them, developer mode and USB debugging. Off until
     * it is switched on; {@code CustomCards.startup} settles where it starts.
     */
    public static boolean advanced(Context c) {
        return Env.saved(c, "advanced", false);
    }

    public static void setAdvanced(Context c, boolean on) {
        prefs(c).edit().putBoolean("advanced", on).apply();
    }

    /** The arcade, which is off until it is switched on in Settings, and only there while Advanced is on. */
    public static boolean arcade(Context c) {
        return advanced(c) && Env.saved(c, "arcade", false);
    }

    public static void setArcade(Context c, boolean on) {
        prefs(c).edit().putBoolean("arcade", on).apply();
    }

    /** Reduced motion: no ripple or page animation. */
    public static boolean reducedMotion(Context c) {
        return Env.saved(c, "reducedMotion", false);
    }

    public static void setReducedMotion(Context c, boolean on) {
        prefs(c).edit().putBoolean("reducedMotion", on).apply();
    }

    /** The multiplier for the chosen text size: the car-size base, or larger. There is no smaller size. */
    public static float textScale(Context c) {
        return "large".equals(textSizePref(c)) ? 1.2f : 1f;
    }

    public static void setTextScale(Context c, String size) {
        prefs(c).edit().putString("textSize", size).apply();
    }

    /** The text size choice: "normal" (the default) or "large" only. An unknown one, including the old "small",
     *  is normal. */
    public static String textSizePref(Context c) {
        return "large".equals(Env.saved(c, "textSize", "normal")) ? "large" : "normal";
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

    /**
     * The theme that should be active now. Auto is dark whenever Android's night mode is on (Configuration.uiMode),
     * which some head units set from the headlights. Otherwise it is dark while the sun is down at the last fix
     * ({@link Sun}), and from 18:00 to 06:00 by the unit's clock until there is a fix. Each time the Auto answer or
     * what decided it changes, it goes to the log, without the position.
     */
    public static boolean wantDark(Context c) {
        String t = themePref(c);
        if (!AUTO.equals(t)) {
            autoWhy = null;
            return DARK.equals(t);
        }
        boolean night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        Location l = Loc.get(c).last();
        boolean fix = l != null;
        boolean d = Sun.autoDark(night, fix, fix ? l.getLatitude() : 0, fix ? l.getLongitude() : 0,
                System.currentTimeMillis(), Calendar.getInstance().get(Calendar.HOUR_OF_DAY));
        String why = (d ? "dark" : "light") + (night ? ", from the unit's night mode"
                : fix ? ", from the sun at the last fix" : ", from the clock: no fix yet");
        if (!why.equals(autoWhy)) {
            autoWhy = why;
            Log.i("Broady", "auto theme: " + why);
        }
        return d;
    }

    /** Set the units for a screen of {@code w} by {@code h} pixels at this display density, and load the fonts. */
    public static void init(int w, int h, float density) {
        Env.s = LayoutFile.scale(w, h, density);
        screenW = w / Env.s;
        screenH = h / Env.s;
        regular = Typeface.create(familyRegular, Typeface.NORMAL);
        medium = Typeface.create(familyMedium, Typeface.NORMAL);
        bold = Typeface.create(familyBold, Typeface.BOLD);
    }

    /** Make the look of the kit's parts, from the display settings, the theme and the units as they are now. */
    public static void kit(Palette colours) {
        style = new Style.Builder(colours.colours(dark)).unit(Env.s).textScale(fontScale).night(dark).contrast(contrast)
                .motion(!reduceMotion).fonts(regular, medium).build();
        Messages.style(style);
    }

    /** How much the 1280x720 stage is scaled to fit the screen: 1 when the screen is exactly that many units. */
    public static float stageScale() {
        return Math.min(screenW / W, screenH / H);
    }

    /**
     * Add a stage {@code w} units wide, {@link #W} or more, and {@link #H} high to {@code parent}: right-to-left
     * languages mirror it, and it is scaled about its centre by {@link #stageScale}, before which it may overhang the
     * window.
     */
    public static FrameLayout stage(FrameLayout parent, float w) {
        FrameLayout s = new FrameLayout(parent.getContext());
        s.setLayoutDirection(layoutRtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        parent.addView(s, new FrameLayout.LayoutParams(Env.px(w), Env.px(H), Gravity.CENTER));
        s.setScaleX(stageScale());
        s.setScaleY(stageScale());
        return s;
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
            float[] box = TextFit.grow(h, m.ascent / Env.s, m.descent / Env.s, t.getMaxLines(), fontScale);
            y -= box[0];
            h = box[1];
        }
        parent.addView(v, at(x, y, w, h));
        return v;
    }

    /** The height in design units of the box {@link #add} gave a view, with what it grew for a larger text size. */
    public static float boxH(View v) {
        return v.getLayoutParams().height / Env.s;
    }

    /** The width of a one-line text in design units. */
    public static float width(TextView t) {
        return t.getPaint().measureText(t.getText().toString()) / Env.s;
    }

    /**
     * Show a one-line text of the given size; a larger text size is held back as far as needed to fit in w. False when
     * t shows it already.
     */
    public static boolean textIn(TextView t, String text, float size, float w) {
        if (shows(t, text, size, w, 0)) return false;
        put(t, text, TextFit.size(pxf(size), fontScale, line(t, text, w)));
        return true;
    }

    /** Show a title and the line under it, as {@link #textIn} does, but the line never larger than the title. */
    public static void titled(TextView t, String title, TextView u, String under, float size, float w) {
        float[] px = TextFit.titled(pxf(size), fontScale, line(t, title, w), line(u, under, w));
        put(t, title, px[0]);
        put(u, under, px[1]);
    }

    /** Whether a text in the font of t fits a line w units wide, at a size in pixels. */
    private static Predicate<Float> line(TextView t, String text, float w) {
        TextPaint p = new TextPaint(t.getPaint());
        return px -> {
            p.setTextSize(px);
            return p.measureText(text) / Env.s <= w;
        };
    }

    /**
     * Show a text of the given size wrapped onto as many lines as fit in a box w by h; a larger text size is held back
     * as far as needed for all of it to fit. A text that does not fit even at the normal size ends in an ellipsis, on the
     * last line that is whole: a script with taller letters gets fewer.
     * For a text already placed, h is the room in the box it really has: {@link #boxH}.
     */
    public static void textIn(TextView t, String text, float size, float w, float h) {
        textIn(t, text, size, w, h, false);
    }

    /** The same; with {@code whole}, a larger text size is held back too where it would break a line that was whole. */
    public static void textIn(TextView t, String text, float size, float w, float h, boolean whole) {
        if (shows(t, text, size, w, h)) return;
        int room = Env.px(h);
        int own = whole ? wrap(t, text, pxf(size), w).getLineCount() : Integer.MAX_VALUE;
        float px = TextFit.size(pxf(size), fontScale, s -> {
            StaticLayout l = wrap(t, text, s, w);
            return l.getHeight() <= room && l.getLineCount() <= own;
        });
        StaticLayout l = wrap(t, text, px, w);
        put(t, text, px);
        int lines = 1;
        while (lines < l.getLineCount() && l.getLineBottom(lines) <= room) lines++;
        if (lines == l.getLineCount()) lines = Math.max(lines, room / t.getLineHeight());
        // Setting it asks for a layout of the whole screen, even when it is the same.
        if (lines != t.getMaxLines()) t.setMaxLines(lines);
    }

    /** Whether a text of the given size, in the font of t, wraps into a box w by h at the normal text size. */
    public static boolean fits(TextView t, String text, float size, float w, float h) {
        return wrap(t, text, pxf(size), w).getHeight() <= pxf(h);
    }

    /**
     * The height in design units of the one line a text of the given size, in the font of t, makes at a width of w, or 0
     * when it takes more lines. A script with tall letters makes a higher line.
     */
    public static float lineH(TextView t, String text, float size, float w) {
        StaticLayout l = wrap(t, text, pxf(size), w);
        return l.getLineCount() == 1 ? l.getHeight() / Env.s : 0;
    }

    /**
     * Whether t already shows this text, asked for in this size and box; if not, that is what it is asked for now. The
     * text is measured and laid out only when one of them changes, not each time a card is told of news.
     */
    private static boolean shows(TextView t, String text, float size, float w, float h) {
        float[] ask = {size, w, h};
        // The key must be an id of the app's own; any will do.
        boolean same = Arrays.equals(ask, (float[]) t.getTag(R.string.app_name)) && TextUtils.equals(text, t.getText());
        if (!same) t.setTag(R.string.app_name, ask);
        return same;
    }

    private static void put(TextView t, String text, float px) {
        if (px != t.getTextSize()) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        // Setting it asks for a layout of the whole screen, even when it is the same.
        if (!TextUtils.equals(text, t.getText())) t.setText(text);
    }

    /** A text wrapped at a width of w design units, at a size in pixels, as t itself will wrap it. */
    private static StaticLayout wrap(TextView t, String s, float px, float w) {
        TextPaint p = new TextPaint(t.getPaint());
        p.setTextSize(px);
        StaticLayout.Builder b = StaticLayout.Builder.obtain(s, 0, s.length(), p, Env.px(w)).setIncludePad(false)
                .setBreakStrategy(t.getBreakStrategy()).setHyphenationFrequency(t.getHyphenationFrequency());
        // From Android 9 a line is as high as the tallest font in it.
        if (Build.VERSION.SDK_INT >= 28) b.setUseLineSpacingFromFallbacks(t.isFallbackLineSpacing());
        return b.build();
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

    /** A colour with another alpha, 0 to 255. */
    public static int alpha(int color, int alpha) {
        return color & 0xFFFFFF | alpha << 24;
    }

    /** A surface from one colour at the top to another at the bottom, flat when they are the same, with a thin edge. */
    public static GradientDrawable surface(float radius, int top, int bottom) {
        GradientDrawable g = fill(radius, top, bottom);
        g.setStroke(Math.max(1, Env.px(1.5f)), STROKE);
        return g;
    }

    public static GradientDrawable card() {
        return surface(cornerCard, CARD_T, CARD_B);
    }

    public static GradientDrawable inner() {
        return surface(cornerInner, INNER_T, INNER_B);
    }

    /** Search fields, tab bars, secondary buttons. */
    public static GradientDrawable field(float radius) {
        return surface(radius, FIELD_T, FIELD_B);
    }

    /** A box sitting on top of the map. */
    public static GradientDrawable over(float radius) {
        return surface(radius, OVER_T, OVER_B);
    }

    public static GradientDrawable round(int color, float radius) {
        return fill(radius, color, color);
    }

    /** The accent fill of an active button or tab; what is on it is drawn in {@link #ON_ACCENT}. */
    public static GradientDrawable accent(float radius) {
        return fill(radius, FILL_T, FILL_B);
    }

    /** A shape without an edge; radius < 0 means a circle. One colour is filled plainly, with no gradient to draw. */
    private static GradientDrawable fill(float radius, int top, int bottom) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {top, bottom});
        if (top == bottom) g.setColor(top);
        if (radius < 0) g.setShape(GradientDrawable.OVAL);
        else g.setCornerRadius(pxf(radius));
        return g;
    }

    /** The press effect (ripple) over the view's content. Skipped when reduced motion is on. */
    public static void pressable(View v, float radius) {
        if (!reduceMotion) v.setForeground(new RippleDrawable(ColorStateList.valueOf(RIPPLE), null,
                round(alpha(RIPPLE, 255), radius)));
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
}
