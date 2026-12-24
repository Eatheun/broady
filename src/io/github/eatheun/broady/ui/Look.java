package io.github.eatheun.broady.ui;

import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.cards.custom.CustomCards;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.TileSource;

/**
 * The look of the app: the theme and the Home layout, read from files.
 *
 * <p>Each file comes in a pair. A copy ships inside the app in {@code res/raw}, and that copy is the built-in look, so
 * there is only one system: the same format and the same reader whichever copy is used. A user may put their own
 * {@code theme.css} or {@code layout.json} in Broady's own folder on the unit, and that file is used instead.
 *
 * <p>A user's theme that is damaged, or that names a rule this app does not know, is dropped and the built-in copy is
 * used, and a line saying so is written to the log each time. The built-in theme is the only definition of the look, so
 * it must read; ThemeFileTest checks that it does, and {@link #theme(Context)} throws if it ever does not.
 *
 * <p>Three layouts ship in the app, {@link #CURATED}, and the driver picks one ({@link #pick}). Only the active layout is
 * read: the user's {@code layout.json} when there is one, otherwise the one picked. {@link LayoutFile} checks it on load
 * for the size of the screen; one that is damaged, too big, or that does not fit there is logged with the reason, and
 * the built-in fallback, Column ({@code res/raw/column.json}), is used instead. The fallback loads on every screen Broady supports, which BlueprintTest checks; if it ever does not, Home is left empty.
 * Each layout used is logged with its name, its variant (0 for none) and the size it was laid out for.
 *
 * <p>The map's tile source is a third file, {@code tiles.json}, with no copy in the app: Broady ships no tile
 * source, and without the file the map is a plain backdrop with the position ({@link TileSource}).
 *
 * <p>In recovery mode every custom file is off, so no user file is read and the built-in look is used.
 *
 * <p>The files are read once and kept. HomeActivity reads the user's files with {@link #preload} off the main thread
 * before it builds Home, and again the same way when the day or night theme changes, so the theme, the layout for each
 * screen size and the tile source are then made from what was read. Nothing is read again while the app is idle and
 * nothing is read while a screen is drawn; besides {@link #preload}, only {@link #reload} has them read again.
 */
public final class Look {
    private static final String TAG = "Broady";
    /** The names a user's own files have in Broady's folder. */
    public static final String THEME_NAME = "theme.css", LAYOUT_NAME = "layout.json", TILES_NAME = "tiles.json";
    /** The layouts that ship in the app, as the pick is saved, in the order they are offered. The first is the default. */
    public static final String[] CURATED = {"solid", "dock", "column"};
    private static final int[] CURATED_RAW = {R.raw.solid, R.raw.dock, R.raw.column};

    private static ThemeFile theme;
    private static LayoutFile layout;
    private static int layoutW = -1, layoutH = -1;
    private static float layoutS;
    private static boolean layoutOwn, tilesRead;
    private static TileSource tiles;
    /** The user's files as read from Broady's folder, by name; a name with no entry is read when it is next needed. */
    private static final Map<String, UserFile> files = new HashMap<>();
    /** How many times the files were forgotten ({@link #reload}), so a {@link #preload} sees one made while it read. */
    private static int generation;

    /** A user's file: whether it is in Broady's folder, and its text, null when there is none or it does not read. */
    private static final class UserFile {
        final boolean exists;
        final String text;

        UserFile(boolean exists, String text) {
            this.exists = exists;
            this.text = text;
        }
    }

    private Look() { }

    /** The theme in use: the user's file when it reads, otherwise the built-in one. Never null. */
    public static synchronized ThemeFile theme(Context c) {
        if (theme == null) theme = readTheme(c);
        return theme;
    }

    /** The Home layout for a screen of this size in pixels, at the units {@link Ui#init} set, read once for that size. */
    public static LayoutFile layout(Context c, int width, int height) {
        return layout(c, width, height, Env.s);
    }

    /** The Home layout for a screen of this size in pixels at {@code scale} pixels to the unit, read once per size. */
    public static synchronized LayoutFile layout(Context c, int width, int height, float scale) {
        if (layout == null || layoutW != width || layoutH != height || layoutS != scale) {
            layout = readLayout(c, width, height, scale);
            layoutW = width;
            layoutH = height;
            layoutS = scale;
        }
        return layout;
    }

    /**
     * The {@code i}-th of the {@link #CURATED} layouts for a window of this size, read now, for the picker to draw. Its
     * {@link LayoutFile#error} is not null when it does not fit there.
     */
    public static LayoutFile curated(Context c, int i, int width, int height) {
        return LayoutFile.read(builtIn(c, CURATED_RAW[i]), width, height, Env.s, LayoutFile.CARDS);
    }

    /** Use the {@code i}-th of the {@link #CURATED} layouts from now on. The user's own layout.json still wins over it. */
    public static synchronized void pick(Context c, int i) {
        Ui.prefs(c).edit().putString("layout", CURATED[i]).apply();
        layout = null;
    }

    /** Whether there is a layout.json in Broady's folder, which Home uses, when it can, whatever is picked. */
    public static synchronized boolean hasOwnLayout(Context c) {
        return userExists(c, LAYOUT_NAME);
    }

    /** Whether the Home layout last read is the user's own layout.json; when false it is a built-in one. */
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

    /**
     * Read the user's files now, on the calling thread, in place of those read before: the next theme, layout and tile
     * source are made from these and read none. Nothing waits on the look while the files are read. When the files are
     * forgotten while they are read, by recovery mode switching for one, what was read is dropped, so the look is read
     * again for the state that came with it.
     */
    public static void preload(Context c) {
        int from;
        synchronized (Look.class) { from = generation; }
        Map<String, UserFile> read = new HashMap<>();
        for (String name : new String[] {THEME_NAME, LAYOUT_NAME, TILES_NAME}) read.put(name, readUser(c, name));
        synchronized (Look.class) {
            if (from != generation) return;
            reload();
            files.putAll(read);
        }
    }

    /** Forget the files, so the next {@link #theme(Context)}, {@link #layout} and {@link #tiles} read them again. */
    public static synchronized void reload() {
        generation++;
        theme = null;
        layout = null;
        layoutW = layoutH = -1;
        tilesRead = false;
        files.clear();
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

    private static LayoutFile readLayout(Context c, int width, int height, float scale) {
        if (CustomCards.recoveryOn(c)) Log.w(TAG, "recovery mode is on: " + LAYOUT_NAME + " is not read");
        boolean own = userExists(c, LAYOUT_NAME);
        int picked = Math.max(0, Arrays.asList(CURATED).indexOf(Env.saved(c, "layout", CURATED[0])));
        String size = Math.round(width / scale) + "x" + Math.round(height / scale) + " units";
        layoutOwn = false;
        // The active layout, then the built-in fallback when the active one cannot be used on this screen.
        for (int i = 0; i < 2; i++) {
            String from = i > 0 ? "the built-in fallback" : own ? LAYOUT_NAME
                    : "the built-in " + CURATED[picked] + ".json";
            LayoutFile f = LayoutFile.read(i > 0 ? builtIn(c, R.raw.column) : own ? user(c, LAYOUT_NAME)
                    : builtIn(c, CURATED_RAW[picked]), width, height, scale, LayoutFile.CARDS);
            if (f.error == null) {
                layoutOwn = own && i == 0;
                Log.i(TAG, "Home layout " + (f.name != null ? f.name : "of format " + f.format) + ", variant "
                        + f.variant + ", at " + size + ", from " + from);
                return f;
            }
            Log.w(TAG, from + " is not used at " + size + ": it " + f.error);
        }
        return null;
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
        return file(c, name).exists;
    }

    /** A user's file from Broady's folder, or null when there is none or it cannot be read. */
    private static String user(Context c, String name) {
        return file(c, name).text;
    }

    /** A user's file as read since the last {@link #reload}, read from Broady's folder the first time it is asked for. */
    private static UserFile file(Context c, String name) {
        UserFile f = files.get(name);
        if (f == null) {
            f = readUser(c, name);
            files.put(name, f);
        }
        return f;
    }

    private static UserFile readUser(Context c, String name) {
        File d = dir(c);
        File f = d == null ? null : new File(d, name);
        if (f == null || !f.isFile()) return new UserFile(false, null);
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            // A layout of 16 KB or more is refused unread: one byte past the limit is enough for LayoutFile to say so.
            return new UserFile(true, read(in, LAYOUT_NAME.equals(name) ? LayoutFile.MAX_BYTES + 1 : Integer.MAX_VALUE));
        } catch (IOException | RuntimeException e) {
            return new UserFile(true, null);
        } finally {
            close(in);
        }
    }

    /** The copy that ships inside the app, or null when it cannot be read. */
    private static String builtIn(Context c, int res) {
        InputStream in = null;
        try {
            in = c.getResources().openRawResource(res);
            return read(in, Integer.MAX_VALUE);
        } catch (IOException | RuntimeException e) {
            return null;
        } finally {
            close(in);
        }
    }

    /** Up to {@code max} bytes of a file, as UTF-8 without a byte-order mark. */
    private static String read(InputStream in, int max) throws IOException {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while (b.size() < max && (n = in.read(buf, 0, Math.min(buf.length, max - b.size()))) > 0) b.write(buf, 0, n);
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