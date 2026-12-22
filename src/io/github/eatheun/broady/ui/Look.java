package io.github.eatheun.broady.ui;

import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.cards.custom.CustomCards;
import io.github.eatheun.broady.core.TileSource;

/**
 * The look of the app: the theme and the Home layout, read from files.
 *
 * <p>Each file comes in a pair. A copy ships inside the app in {@code res/raw}, and that copy is the built-in look, so
 * there is only one system: the same format and the same reader whichever copy is used. A user may put their own
 * {@code theme.css} or {@code layout.json} in Broady's own folder on the unit, and that file is used instead.
 *
 * <p>A user's file that is damaged, or that names a rule or a card this app does not know, is dropped and the built-in
 * copy is used, and a line saying so is written to the log each time. A broken user file leaves the normal look in
 * place. The built-in theme is the only definition of the look, so it must read; ThemeFileTest checks that it does, and
 * {@link #theme(Context)} throws if it ever does not.
 *
 * <p>The map's tile source is a third file, {@code tiles.json}, with no copy in the app: Broady ships no tile
 * source, and without the file the map is a plain backdrop with the position ({@link TileSource}).
 *
 * <p>In recovery mode every custom file is off, so no user file is read and the built-in look is used.
 *
 * <p>The files are read once and kept. Nothing is read again while the app is idle and nothing is read while a screen
 * is drawn; {@link #reload} is the only way to read them again.
 */
public final class Look {
    private static final String TAG = "Broady";
    /** The names a user's own files have in Broady's folder. */
    public static final String THEME_NAME = "theme.css", LAYOUT_NAME = "layout.json", TILES_NAME = "tiles.json";

    private static ThemeFile theme;
    private static LayoutFile layout;
    private static int layoutW = -1, layoutH = -1;
    private static boolean layoutOwn, tilesRead;
    private static TileSource tiles;

    private Look() { }

    /** The theme in use: the user's file when it reads, otherwise the built-in one. Never null. */
    public static synchronized ThemeFile theme(Context c) {
        if (theme == null) theme = readTheme(c);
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

    /** Whether the Home layout last read is the user's own layout.json; when false it is the built-in one. */
    public static synchronized boolean ownLayout() {
        return layoutOwn;
    }

    /** The owner's map tile source from tiles.json in Broady's folder, or null when there is none or it does not read. */
    public static synchronized TileSource tiles(Context c) {
        if (!tilesRead) {
            tilesRead = true;
            tiles = TileSource.parse(user(c, TILES_NAME));
            if (tiles == null && userExists(c, TILES_NAME)) Log.w(TAG, TILES_NAME + " was not read; the map has no tiles");
        }
        return tiles;
    }

    /** Forget the files, so the next {@link #theme(Context)}, {@link #layout} and {@link #tiles} read them again. */
    public static synchronized void reload() {
        theme = null;
        layout = null;
        layoutW = layoutH = -1;
        tilesRead = false;
    }

    private static ThemeFile readTheme(Context c) {
        if (CustomCards.recoveryOn(c)) Log.w(TAG, "recovery mode is on: " + THEME_NAME + " is not read");
        ThemeFile shipped = ThemeFile.parse(builtIn(c, R.raw.theme));
        if (shipped == null) throw new IllegalStateException("the built-in " + THEME_NAME + " does not read");
        ThemeFile t = ThemeFile.parse(user(c, THEME_NAME), shipped);
        if (t != null) return t;
        if (userExists(c, THEME_NAME)) dropped(THEME_NAME);
        return shipped;
    }

    private static LayoutFile readLayout(Context c, int width, int height) {
        if (CustomCards.recoveryOn(c)) Log.w(TAG, "recovery mode is on: " + LAYOUT_NAME + " is not read");
        boolean own = userExists(c, LAYOUT_NAME);
        if (own) Log.i(TAG, LAYOUT_NAME + " is read for a Home of " + width + "x" + height + " pixels");
        LayoutFile f = LayoutFile.parse(user(c, LAYOUT_NAME), width, height, LayoutFile.CARDS);
        layoutOwn = f != null;
        if (layoutOwn) return f;
        if (own) dropped(LAYOUT_NAME);
        f = LayoutFile.parse(builtIn(c, R.raw.layout), width, height, LayoutFile.CARDS);
        if (f == null) Log.w(TAG, "the built-in " + LAYOUT_NAME + " was not read; Home is left empty");
        return f;
    }

    private static void dropped(String file) {
        Log.w(TAG, file + " was not read; the built-in look is used instead");
    }

    /** Broady's own folder on the unit, where a user puts their own files; null when there is none or in recovery. */
    private static File dir(Context c) {
        if (CustomCards.recoveryOn(c)) return null;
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
            String s = new String(b.toByteArray(), "UTF-8");
            return s.startsWith("\uFEFF") ? s.substring(1) : s;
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