package io.github.eatheun.broady.ui;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import io.github.eatheun.broady.R;
import io.github.eatheun.broady.cards.custom.CustomCards;
import io.github.eatheun.broady.core.Choices;
import io.github.eatheun.broady.core.Env;
import io.github.eatheun.broady.core.TileSource;

/**
 * The look of the app: the colours and the Home layout, read from files.
 *
 * <p>All colours come from {@code res/raw/palettes.css}, which has the palettes to pick from in Settings ({@link
 * #palettes}). A user may put a {@code theme.css} of their own in Broady's folder on the unit; the colours it sets go
 * over the palette, whichever is picked ({@link #palette(Context)}). One that is damaged, too big, or that has a name
 * this app does not know, is dropped, and a line saying so is written to the log each time it is read. The palettes
 * must read: PaletteTest checks that they do.
 *
 * <p>Three layouts ship in the app, {@link #CURATED}, others go in the {@code layouts} folder in Broady's folder, and
 * the driver picks one ({@link #pick}). Only the active layout is read: the user's {@code layout.json} when there is one,
 * otherwise the one picked; the rest of the folder is read only for a picker on screen ({@link #folder}).
 * {@link LayoutFile} checks a layout on load for the size of the screen; one that is gone, damaged, too big, or that does
 * not fit there is logged with the reason, and the built-in fallback, Column ({@code res/raw/column.json}), is used
 * instead. The fallback loads on every screen Broady supports, which BlueprintTest checks; if it ever does not, Home is left empty.
 * Each layout used is logged with its name, its variant (0 for none) and the size it was laid out for.
 *
 * <p>The map's tile source is a third file, {@code tiles.json}, with no copy in the app: Broady ships no tile
 * source, and without the file the map is a plain backdrop with the position ({@link TileSource}).
 *
 * <p>In recovery mode every custom file is off, so no user file is read and the built-in look is used.
 *
 * <p>The files are read once and kept. HomeActivity reads the user's files with {@link #preload} off the main thread
 * before it builds Home, and again the same way when the day or night theme changes, or once when shared storage was
 * mounted too late for that Home or is back after it went, so the theme, the layout for each screen size and the tile
 * source are then made from what was read. Nothing is read again while the app is idle and nothing is read while a
 * screen is drawn; besides {@link #preload}, only {@link #reload} has them read again.
 */
public final class Look {
    private static final String TAG = "Broady";
    /** The names a user's own files have in Broady's folder. */
    public static final String THEME_NAME = "theme.css", TILES_NAME = "tiles.json";
    /** The layouts that ship in the app, as the pick is saved, in the order they are offered. The first is the default. */
    public static final String[] CURATED = {"solid", "dock", "column"};
    private static final int[] CURATED_RAW = {R.raw.solid, R.raw.dock, R.raw.column};
    private static final String FALLBACK = "column";
    /** The most bytes of the user's theme.css and tiles.json. */
    private static final int MAX_BYTES = 256 * 1024;

    /** The palettes in the app by name, in their order; read once. */
    private static Map<String, Palette> palettes;
    private static ThemeFile theme;
    private static LayoutFile layout;
    private static int layoutW = -1, layoutH = -1;
    private static float layoutS;
    private static String used = FALLBACK;
    private static boolean tilesRead;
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

    /** The user's theme file when there is one that reads, otherwise one that changes nothing. Never null. */
    public static synchronized ThemeFile theme(Context c) {
        if (theme == null) theme = readTheme(c);
        return theme;
    }

    /** The names of the palettes, in the order they are offered. The first is the one Broady starts with. */
    public static synchronized Set<String> palettes(Context c) {
        if (palettes == null) palettes = Palette.all(builtIn(c, R.raw.palettes));
        return palettes.keySet();
    }

    /** The name of the palette picked; the first one when nothing that is there was. */
    public static String palettePicked(Context c) {
        String pick = Choices.palette(c);
        return palettes(c).contains(pick) ? pick : palettes(c).iterator().next();
    }

    /** The colours in use: those of the palette picked, and over them those of the user's theme file. */
    public static Palette palette(Context c) {
        return palette(c, palettePicked(c));
    }

    /** The colours that would be in use with the palette of this name. */
    public static synchronized Palette palette(Context c, String name) {
        palettes(c);
        return theme(c).colours.over(palettes.get(name));
    }

    /**
     * The Home layout for a screen of this size in pixels, at the units {@link Stage#init} set, read once for that
     * size.
     */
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
     * One layout for a window of this size, made now: one of the {@link #CURATED}, or a user's file by its name in
     * Broady's folder. Its {@link LayoutFile#error} is not null when it cannot be used there.
     */
    public static synchronized LayoutFile read(Context c, String pick, int width, int height, float scale) {
        int k = curated(pick);
        return LayoutFile.read(k < 0 ? user(c, pick) : builtIn(c, CURATED_RAW[k]), width, height, scale, LayoutFile.CARDS);
    }

    /**
     * The layouts in the {@code layouts} folder that can be used in a window of this size, by what {@link #pick} takes,
     * read now on the calling thread, off the main one, for a picker on screen. One that cannot is logged with the
     * reason. The texts are kept, so a pick of one reads no file.
     */
    public static Map<String, LayoutFile> folder(Context c, int width, int height, float scale) {
        int from;
        synchronized (Look.class) { from = generation; }
        Map<String, LayoutFile> fit = new TreeMap<>();
        File d = dir(c);
        String[] names = d == null ? null : new File(d, LayoutFile.FOLDER).list();
        if (names == null) return fit;
        for (String name : names) {
            String pick = LayoutFile.FOLDER + name;
            if (!LayoutFile.inFolder(pick)) continue;
            UserFile file = readUser(c, pick);
            LayoutFile f = LayoutFile.read(file.text, width, height, scale, LayoutFile.CARDS);
            if (f.error != null) {
                Log.w(TAG, pick + " is not offered: it " + f.error);
                continue;
            }
            fit.put(pick, f);
            synchronized (Look.class) {
                if (from == generation) files.put(pick, file);
            }
        }
        return fit;
    }

    /**
     * Use this layout from now on: one of the {@link #CURATED}, or a file in the {@code layouts} folder as
     * {@link LayoutFile#inFolder} has it. The user's own layout.json still wins over it. False when that changes nothing
     * ({@link LayoutFile#settled}).
     */
    public static synchronized boolean pick(Context c, String pick) {
        if (LayoutFile.settled(pick, picked(c), used)) return false;
        Choices.prefs(c).edit().putString("layout", pick).apply();
        layout = null;
        return true;
    }

    /** The layout picked, as {@link #pick} saved it; the default when nothing it could have saved is there. */
    private static String picked(Context c) {
        String pick = Env.saved(c, "layout", CURATED[0]);
        return curated(pick) >= 0 || LayoutFile.inFolder(pick) ? pick : CURATED[0];
    }

    /** Which of the {@link #CURATED} layouts this is, or -1 for a user's file. */
    private static int curated(String pick) {
        return Arrays.asList(CURATED).indexOf(pick);
    }

    /** Whether there is a layout.json in Broady's folder, which Home uses, when it can, whatever is picked. */
    public static synchronized boolean hasOwnLayout(Context c) {
        return userExists(c, LayoutFile.OWN);
    }

    /** Which layout Home uses, the one last read: layout.json, or as {@link #pick} takes it; Column as the fallback. */
    public static synchronized String used() {
        return used;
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
     * Read the user's files now, on the calling thread, in place of those read before, and the palettes: the next
     * theme, layout and tile source are made from these and read none. Nothing waits on the look while the files are
     * read. When the files are forgotten while they are read, by recovery mode switching for one, what was read is
     * dropped, so the look is read again for the state that came with it.
     */
    public static void preload(Context c) {
        int from;
        synchronized (Look.class) { from = generation; }
        palettes(c);
        Map<String, UserFile> read = new HashMap<>();
        for (String name : new String[] {THEME_NAME, LayoutFile.OWN, TILES_NAME, picked(c)}) {
            if (curated(name) < 0) read.put(name, readUser(c, name));
        }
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
        if (!userExists(c, THEME_NAME)) return new ThemeFile();
        palettes(c);
        ThemeFile t = ThemeFile.parse(user(c, THEME_NAME), palettes.get(palettePicked(c)));
        if (t == null) {
            Log.w(TAG, THEME_NAME + " was not read; the built-in look is used instead");
            return new ThemeFile();
        }
        if (t.edgeOutOfRange) Log.w(TAG, THEME_NAME + ": content-edge is out of its range and is not used");
        if (!t.gone.isEmpty()) {
            Log.w(TAG, THEME_NAME + ": these names have no place any more and change nothing: " + t.gone);
        }
        return t;
    }

    private static LayoutFile readLayout(Context c, int width, int height, float scale) {
        if (CustomCards.recoveryOn(c)) {
            Log.w(TAG, "recovery mode is on: " + LayoutFile.OWN + " is not read, nor is " + LayoutFile.FOLDER);
        }
        String active = userExists(c, LayoutFile.OWN) ? LayoutFile.OWN : picked(c);
        String size = Math.round(width / scale) + "x" + Math.round(height / scale) + " units";
        // The active layout, then the built-in fallback when the active one cannot be used on this screen.
        for (int i = 0; i < 2; i++) {
            used = i > 0 ? FALLBACK : active;
            String from = i > 0 ? "the built-in fallback" : curated(used) < 0 ? used : "the built-in " + used + ".json";
            LayoutFile f = read(c, used, width, height, scale);
            if (f.error == null) {
                Log.i(TAG, "Home layout " + (f.name != null ? f.name : "of format " + f.format) + ", variant "
                        + f.variant + ", at " + size + ", from " + from);
                return f;
            }
            Log.w(TAG, from + " is not used at " + size + ": it " + f.error);
        }
        return null;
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
            if (LayoutFile.OWN.equals(name) || LayoutFile.inFolder(name)) {
                return new UserFile(true, TextFile.start(in, LayoutFile.MAX_BYTES + 1));
            }
            String text = TextFile.read(in, MAX_BYTES);
            if (text == null) Log.w(TAG, name + " is over 256 KB");
            return new UserFile(true, text);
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
            return TextFile.start(in, Integer.MAX_VALUE);
        } catch (IOException | RuntimeException e) {
            return null;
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