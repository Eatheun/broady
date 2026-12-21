package io.github.eatheun.broady.ui;

import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

import io.github.eatheun.broady.R;

/**
 * The look of the app: the theme and the Home layout, read from files.
 *
 * <p>Each file comes in a pair. A copy ships inside the app in {@code res/raw}, and that copy is the built-in look, so
 * there is only one system: the same format and the same reader whichever copy is used. A user may put their own
 * {@code theme.css} or {@code layout.json} in Broady's own folder on the unit, and that file is used instead.
 *
 * <p>A file that is damaged, or that names a rule or a card this app does not know, is dropped and the built-in copy
 * is used. The reason is written to the log once per kind of problem, so a broken file does not fill the log on every
 * start. Nothing here throws: a broken file leaves the normal look in place.
 *
 * <p>Both files are read once and kept. Nothing is read again while the app is idle and nothing is read while a screen
 * is drawn; {@link #reload} is the only way to read them again.
 */
public final class Look {
    private static final String TAG = "Broady";
    /** The names a user's own files have in Broady's folder. */
    public static final String THEME_NAME = "theme.css", LAYOUT_NAME = "layout.json";

    /** The cards Home can build, by the name layout.json uses. An unknown name rejects the file. */
    public static final String[] CARDS = {"map", "clock", "drive", "turn", "speed", "shortcuts", "media", "volume", "brightness"};

    private static ThemeFile theme;
    private static LayoutFile layout;
    private static int layoutW = -1, layoutH = -1;
    /** Written once per kind of problem, so a broken file is reported once and not on every start. */
    private static boolean toldTheme, toldLayout;

    private Look() { }

    /** The theme in use: the user's file when it reads, otherwise the built-in one. */
    public static synchronized ThemeFile theme(Context c) {
        if (theme == null) theme = readTheme(c);
        return theme;
    }

    /**
     * The theme already read, or null when nothing has asked for one yet. {@link Ui} uses this rather than reading a
     * file itself: it sets the colours in a static initialiser, where there is no context to read with.
     */
    public static synchronized ThemeFile loaded() {
        return theme;
    }

    /** The Home layout for a screen of this size, read once for that size. */
    public static synchronized LayoutFile layout(Context c, int width, int height) {
        if (layout == null || layoutW != width || layoutH != height) {
            layout = readLayout(c, width, height);
            layoutW = width;
            layoutH = height;
        }
        return layout;
    }

    /** Read both files again, for when a user has changed one. */
    public static synchronized void reload(Context c) {
        theme = null;
        layout = null;
        layoutW = layoutH = -1;
    }

    private static ThemeFile readTheme(Context c) {
        ThemeFile t = ThemeFile.parse(user(c, THEME_NAME));
        if (t != null) return t;
        if (userExists(c, THEME_NAME)) warn(true, THEME_NAME);
        t = ThemeFile.parse(builtIn(c, R.raw.theme));
        if (t == null) warn(true, "the built-in " + THEME_NAME);
        return t;
    }

    private static LayoutFile readLayout(Context c, int width, int height) {
        LayoutFile f = LayoutFile.parse(user(c, LAYOUT_NAME), width, height, CARDS);
        if (f != null) return f;
        if (userExists(c, LAYOUT_NAME)) warn(false, LAYOUT_NAME);
        f = LayoutFile.parse(builtIn(c, R.raw.layout), width, height, CARDS);
        if (f == null) warn(false, "the built-in " + LAYOUT_NAME);
        return f;
    }

    /** Say why a file was dropped, once per kind of problem. */
    private static void warn(boolean theme, String file) {
        if (theme) {
            if (toldTheme) return;
            toldTheme = true;
        } else {
            if (toldLayout) return;
            toldLayout = true;
        }
        Log.w(TAG, file + " was not read; the built-in look is used instead");
    }

    /** Broady's own folder on the unit, where a user puts their own files; null when there is none. */
    private static File dir(Context c) {
        try {
            return c.getExternalFilesDir(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** True when a user has put a file of this name in Broady's folder, whether or not it reads. */
    private static boolean userExists(Context c, String name) {
        File d = dir(c);
        return d != null && new File(d, name).isFile();
    }

    /** A user's file from Broady's folder, or null when there is none or it cannot be read. */
    private static String user(Context c, String name) {
        File d = dir(c);
        if (d == null) return null;
        File f = new File(d, name);
        if (!f.isFile()) return null;
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            return read(in);
        } catch (IOException | RuntimeException e) {
            return null;
        } finally {
            close(in);
        }
    }

    /** The copy that ships inside the app, or null when it cannot be read. */
    private static String builtIn(Context c, int res) {
        InputStream in = null;
        try {
            in = c.getResources().openRawResource(res);
            return read(in);
        } catch (IOException | RuntimeException e) {
            return null;
        } finally {
            close(in);
        }
    }

    private static String read(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return new String(b.toByteArray(), "UTF-8");
        } finally {
            close(in);
        }
    }

    private static void close(InputStream in) {
        if (in == null) return;
        try {
            in.close();
        } catch (IOException ignored) { }
    }
}