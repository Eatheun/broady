package io.github.eatheun.broady.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;
import android.text.Layout;
import android.text.SpannableString;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.TypefaceSpan;
import android.util.TypedValue;
import android.widget.TextView;

import java.util.Arrays;
import java.util.function.Predicate;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.core.Env;

/**
 * The words on the screens that are not made of the kit's parts yet: their fonts, their size, and how they fit their
 * room.
 */
public final class Words {
    /** The fonts of the theme, set by {@link #fonts} before a screen is built. */
    public static Typeface regular = Typeface.DEFAULT, medium = Typeface.DEFAULT, bold = Typeface.DEFAULT_BOLD;
    /** The family of {@link #regular}, for a part of a text. */
    private static String regularFamily = "sans-serif";
    /** Text size multiplier from Settings, applied to every text built through {@link #text}. */
    public static float scale = 1f;

    private Words() { }

    /** Take the fonts the theme names. */
    static void fonts(ThemeFile f) {
        regularFamily = f.regular;
        regular = Typeface.create(f.regular, Typeface.NORMAL);
        medium = Typeface.create(f.medium, Typeface.NORMAL);
        bold = Typeface.create(f.bold, Typeface.BOLD);
    }

    public static TextView text(Context c, float size, Typeface tf, int color) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Env.pxf(size) * scale);
        t.setTypeface(tf);
        t.setTextColor(color);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Stage.start());
        return t;
    }

    /** The width of a one-line text in design units. */
    public static float width(TextView t) {
        return t.getPaint().measureText(t.getText().toString()) / Env.s;
    }

    /**
     * Show a one-line text of the given size; a larger text size is held back as far as needed to fit in w. False when
     * t shows it already.
     */
    public static boolean textIn(TextView t, CharSequence text, float size, float w) {
        if (shows(t, text, size, w, 0)) return false;
        put(t, text, TextFit.size(Env.pxf(size), scale, line(t, text, w)));
        return true;
    }

    /**
     * A text whose first part is as strong as the view it goes in, and the rest regular and in {@code colour}.
     * {@code between} is what parts it.
     */
    public static CharSequence led(String text, String between, int colour) {
        SpannableString s = new SpannableString(text);
        int from = text.indexOf(between);
        if (from < 0) return s;
        s.setSpan(new TypefaceSpan(regularFamily), from, text.length(), 0);
        s.setSpan(new ForegroundColorSpan(colour), from, text.length(), 0);
        return s;
    }

    /** Show a title and the line under it, as {@link #textIn} does, but the line never larger than the title. */
    public static void titled(TextView t, String title, TextView u, String under, float size, float w) {
        float[] px = TextFit.titled(Env.pxf(size), scale, line(t, title, w), line(u, under, w));
        put(t, title, px[0]);
        put(u, under, px[1]);
    }

    /** Whether a text in the font of t fits a line w units wide, at a size in pixels. */
    private static Predicate<Float> line(TextView t, CharSequence text, float w) {
        TextPaint p = new TextPaint(t.getPaint());
        return px -> {
            p.setTextSize(px);
            return Layout.getDesiredWidth(text, p) / Env.s <= w;
        };
    }

    /**
     * Show a text of the given size wrapped onto as many lines as fit in a box w by h; a larger text size is held back
     * as far as needed for all of it to fit. A text that does not fit even at the normal size ends in an ellipsis, on
     * the last line that is whole: a script with taller letters gets fewer. For a text already placed, h is the room
     * in the box it really has: {@link Stage#boxH}.
     */
    public static void textIn(TextView t, CharSequence text, float size, float w, float h) {
        textIn(t, text, size, w, h, false);
    }

    /** The same; with {@code whole}, a larger text size is held back too where it would break a line that was whole. */
    public static void textIn(TextView t, CharSequence text, float size, float w, float h, boolean whole) {
        if (shows(t, text, size, w, h)) return;
        int room = Env.px(h);
        int own = whole ? wrap(t, text, Env.pxf(size), w).getLineCount() : Integer.MAX_VALUE;
        float px = TextFit.size(Env.pxf(size), scale, s -> {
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
    public static boolean fits(TextView t, CharSequence text, float size, float w, float h) {
        return wrap(t, text, Env.pxf(size), w).getHeight() <= Env.pxf(h);
    }

    /**
     * The height in design units of the one line a text of the given size, in the font of t, makes at a width of w, or
     * 0 when it takes more lines. A script with tall letters makes a higher line.
     */
    public static float lineH(TextView t, CharSequence text, float size, float w) {
        StaticLayout l = wrap(t, text, Env.pxf(size), w);
        return l.getLineCount() == 1 ? l.getHeight() / Env.s : 0;
    }

    /** The width and the height in design units that t takes for a text, with its size and its most lines, wrapped at w. */
    public static float[] box(TextView t, CharSequence text, float w) {
        StaticLayout l = wrap(t, text, t.getTextSize(), w);
        int lines = Math.min(l.getLineCount(), t.getMaxLines());
        // A text that is cut ends in an ellipsis, which may reach further than its words did.
        float widest = lines < l.getLineCount() ? Env.pxf(w) : 0;
        for (int i = 0; i < lines; i++) widest = Math.max(widest, l.getLineWidth(i));
        return new float[] {widest / Env.s, l.getLineBottom(lines - 1) / Env.s};
    }

    /**
     * Whether t already shows this text, asked for in this size and box; if not, that is what it is asked for now. The
     * text is measured and laid out only when one of them changes, not each time a card is told of news.
     */
    private static boolean shows(TextView t, CharSequence text, float size, float w, float h) {
        float[] ask = {size, w, h};
        // The key must be an id of the app's own; any will do.
        boolean same = Arrays.equals(ask, (float[]) t.getTag(R.string.app_name)) && TextUtils.equals(text, t.getText());
        if (!same) t.setTag(R.string.app_name, ask);
        return same;
    }

    private static void put(TextView t, CharSequence text, float px) {
        if (px != t.getTextSize()) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        // Setting it asks for a layout of the whole screen, even when it is the same.
        if (!TextUtils.equals(text, t.getText())) t.setText(text);
    }

    /** A text wrapped at a width of w design units, at a size in pixels, as t itself will wrap it. */
    private static StaticLayout wrap(TextView t, CharSequence s, float px, float w) {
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
}
