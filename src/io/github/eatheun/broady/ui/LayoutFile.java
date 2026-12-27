package io.github.eatheun.broady.ui;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import io.github.eatheun.broady.cards.custom.CardFile;
import io.github.eatheun.broady.core.MapRules;

/**
 * Reads a Broady layout file and checks it for the screen it is read for: which cards appear on the Home screen, and
 * where.
 *
 * <p>The file is JSON, read by {@link Json}, under 16 KB ({@link #MAX_BYTES}), in one of two formats.
 *
 * <p><b>Format 2, the blueprint.</b> {@code "format": 2}. One {@code shell} on one edge, {@code top}, {@code bottom} or
 * {@code start}, holding the {@code items} it lists ({@link #ITEMS}). The rest of the screen is a grid of 12 columns by
 * 6 rows ({@link #COLS}, {@link #ROWS}) with a 16-unit margin and gutter ({@link #GAP}), stretched to fill it: nothing
 * is scaled to fit, so nothing is letterboxed. A {@code backdrop} of {@code map} or {@code plain} (the default) lies
 * under the grid, solid {@code panels} lie over grid areas, and each {@code home} card takes a grid area of
 * {@code col}, {@code row}, {@code cols} and {@code rows}, counted from 1 at the start edge and the top. A card guards
 * its own minimum ({@link #min}): a layout that gives a card less room is not used on that screen. A {@code variants}
 * list may replace the shell, backdrop, panels and cards on narrower screens: the first variant whose {@code maxWidth}
 * the screen is no wider than is used instead. Other keys, such as {@code name} and {@code description}, are notes for
 * people; {@code name} goes to the log, and is what the layout is called where the driver picks one ({@link #title}).
 *
 * <p><b>Format 1, absolute positions.</b> {@code "format": 1}, a {@code default} list of cards and, if it likes, a
 * {@code screens} list. Each screen is an object with a {@code width}, a {@code height} and its own {@code cards} list;
 * the first screen whose size matches the real one in pixels wins, and the {@code default} list is used when no
 * screen matches. Every card is an object with an {@code id} and the four numbers {@code x}, {@code y}, {@code w} and
 * {@code h}, in design units on the 1280x720 stage, which is scaled to fit the screen; {@code w} and {@code h} must be
 * more than zero, the whole card must be on the stage, and no card may be there twice.
 *
 * <p>A file that is damaged, too big, of a format this reader does not know, or that names a card or shell item this
 * app does not know, is rejected whole, whichever screen size or variant the mistake is in, so it shows on every unit.
 * So is a format 2 file whose cards overlap, that puts more than {@link #MAX_CARDS} cards on Home, or that has no shell
 * or a shell without {@code home}, {@code apps} and {@code settings}.
 * The card minimums and the room the shell items need are checked for the variant the screen uses. {@link #read}
 * says why a file is not used ({@link #error}); {@link #parse} returns null instead. The caller then uses the built-in
 * fallback, so a broken or unfitting file shows a whole Home screen instead of a half-built one. Nothing here throws.
 */
public final class LayoutFile {
    /** The formats this reader understands: absolute positions, and the blueprint grid. */
    public static final int FORMAT = 1, GRID = 2;
    /** Format 1: the stage its cards are placed on. */
    private static final float STAGE_W = 1280, STAGE_H = 720;
    /** A layout file is refused from this size up, in bytes. */
    public static final int MAX_BYTES = 16 * 1024;

    /** Where a user's own layouts are in Broady's folder: the one that wins over any pick, and the folder to pick from. */
    public static final String OWN = "layout.json", FOLDER = "layouts/";

    /** The cards a format 1 layout can name. An unknown name rejects the file. */
    public static final String[] CARDS = {"map", "clock", "drive", "turn", "speed", "shortcuts", "media", "volume", "brightness"};

    /** The prefix a layout file uses for a custom card: {@code custom:hello} is the card with id {@code hello}. */
    public static final String CUSTOM_PREFIX = "custom:";

    /** Format 2: the grid's columns and rows, its margin and gutter in units, and the most cards Home holds. */
    public static final int COLS = 12, ROWS = 6, MAX_CARDS = 6;
    public static final float GAP = 16;
    /**
     * The shell's edges, and how deep a strip of the screen it takes on each, in units. In that strip it is a card with a
     * {@link #GAP} to the edges of the screen and none to the grid, whose own margin is there.
     */
    public static final String TOP = "top", BOTTOM = "bottom", START = "start";
    public static final float TOP_DEPTH = 96;
    private static final float DEPTH = 104;

    /** How far over an edge, in units, is a rounded number and not another place. */
    private static final float ROUNDED = 0.5f;

    /**
     * The cards a format 2 layout can place, and the room each needs in units. Each is the size of what the card draws
     * today; the card keeps that size, centred in its area, except turn, speed, drive, media, shortcuts and custom
     * cards, which fill theirs.
     */
    private static final String[] GRID_CARDS = {"turn", "speed", "drive", "media", "shortcuts", "clock", "volume", "brightness"};
    private static final float[] MIN = {264, 100, 264, 140, 518, 200, 320, 220, 264, 228, 410, 280, 340, 90, 340, 90};

    /** The item that opens the arcade. */
    public static final String ARCADE = "arcade";

    /** The items every shell holds, since the shell is the only way to Home, All Apps and Settings. */
    private static final String[] NEEDED = {"home", "apps", "settings"};
    /**
     * The items a shell can hold. {@code favourites} is the 4 apps of the Shortcuts card, and {@code favourites:<n>}
     * the first n of all six shortcuts' apps, 1 to 6, the card's before the rest. {@link #ARCADE} is there
     * only when it can be ({@link #shown}).
     */
    public static final String[] ITEMS = {"home", "maps", "music", "apps", "arcade", "settings", "clock", "weather", "volume",
        "brightness", "links", "favourites", "volume-down", "volume-up"};
    /**
     * One item's length along the shell; the clock's along a top or bottom shell, at the least, and down a start one; and
     * the weather's along a top or bottom shell.
     */
    public static final float SLOT = 76, CLOCK_WIDE = 180, CLOCK_TALL = 64, WEATHER_WIDE = 184;
    /** What stays free at the start of a shell, and at the end of one along the top or bottom, when there is room for it. */
    private static final float LEAD = 4, TAIL = 16;

    /** The smallest screen Broady supports, in units. The built-in fallback must load on it and on every larger one. */
    public static final float SMALLEST_W = 1024, SMALLEST_H = 600;

    /**
     * The size in units from which a screen shows everything larger and not more of it, so Home and the shell grow with
     * the other screens, which fill the screen from their 1280x720 stage: that is at most 1.25 times as large as they.
     */
    public static final float LARGEST_W = 1600, LARGEST_H = 900;

    /**
     * Pixels per unit on a screen of {@code width} by {@code height} pixels: the display's {@code density}, so text and
     * targets keep their size, unless that leaves less than {@link #SMALLEST_W} by {@link #SMALLEST_H} units, or more
     * than {@link #LARGEST_W} by {@link #LARGEST_H} in both directions; then the screen is that many units in its tighter
     * direction. Either way the screen is filled in both directions.
     */
    public static float scale(int width, int height, float density) {
        return Math.max(Math.min(width / LARGEST_W, height / LARGEST_H),
                Math.min(density, Math.min(width / SMALLEST_W, height / SMALLEST_H)));
    }

    /** Whether {@code id} names a custom card, {@code custom:} followed by a card id. The card itself may still be
     *  missing or broken; that is decided when Home builds it, so a bad custom card leaves the rest of the layout
     *  standing. */
    public static boolean isCustom(String id) {
        return customCardId(id) != null;
    }

    /** The card id behind a {@code custom:} layout id, or null when what follows is not one ({@link CardFile#isId}). */
    public static String customCardId(String id) {
        if (id == null || !id.startsWith(CUSTOM_PREFIX)) return null;
        String rest = id.substring(CUSTOM_PREFIX.length());
        return CardFile.isId(rest) ? rest : null;
    }

    /**
     * Whether a saved pick is a file in {@link #FOLDER}: the folder and a plain file name ending in .json, so never a
     * path that leaves the folder, and never the bare name a curated layout is saved as.
     */
    public static boolean inFolder(String pick) {
        return pick.matches(FOLDER + "[^/]+\\.json");
    }

    /**
     * Whether a tap on {@code pick} changes nothing: it is a curated layout, the one {@code saved} as the pick and the
     * one {@code used}. A file in {@link #FOLDER} may have been edited, so a tap on it always counts, and so does one on
     * the fallback while that only stands in for the pick.
     */
    static boolean settled(String pick, String saved, String used) {
        return !inFolder(pick) && pick.equals(saved) && pick.equals(used);
    }

    /**
     * What this layout, read from {@code from}, is called where the driver picks one: its own name, or its file's when
     * it gives none. A {@link #OWN} always goes by its file name.
     */
    public String title(String from) {
        return name == null || name.trim().isEmpty() || OWN.equals(from) ? from.substring(from.indexOf('/') + 1) : name;
    }

    /** The room a format 2 card needs, {width, height} in units, or null for a custom card, which needs none. */
    public static float[] min(String id) {
        int i = Arrays.asList(GRID_CARDS).indexOf(id);
        return i < 0 ? null : new float[] {MIN[2 * i], MIN[2 * i + 1]};
    }

    /** Whether a format 2 card fills its area; any other keeps the size {@link #min} gives, centred in it. */
    public static boolean fills(String id) {
        return Arrays.asList("turn", "speed", "drive", "media", "shortcuts").contains(id) || isCustom(id);
    }

    /**
     * The size in units a format 1 card is drawn at in a place of {@code w} by {@code h}: turn, speed and drive at no
     * less than {@link #min}, and cut where the place is smaller; every other card at the size of its place.
     */
    public static float[] drawn(String id, float w, float h) {
        if (!Arrays.asList("turn", "speed", "drive").contains(id)) return new float[] {w, h};
        float[] least = min(id);
        return new float[] {Math.max(w, least[0]), Math.max(h, least[1])};
    }

    /** How many favourites a shell item shows, or 0 when it is not a favourites item this reader knows. */
    public static int favourites(String item) {
        if ("favourites".equals(item)) return 4;
        if (item == null || !item.matches("favourites:[1-6]")) return 0;
        return item.charAt(item.length() - 1) - '0';
    }

    /** The length of a shell item along the shell, in units: along a top or bottom shell when {@code wide}. */
    public static float length(String item, boolean wide) {
        if ("clock".equals(item)) return wide ? CLOCK_WIDE : CLOCK_TALL;
        if (wide && "weather".equals(item)) return WEATHER_WIDE;
        return Math.max(1, favourites(item)) * SLOT;
    }

    /**
     * What of {@code items} a shell {@code room} units long holds, along a top or bottom edge when {@code wide}: all
     * of them, but {@link #ARCADE} only while the arcade is switched on and there is room for it, and for half a
     * {@link #GAP} between a level and the clock after it, which keeps their texts 12 units apart. So a layout can name it
     * and still load on a screen that is too small for one more button, where All Apps has the arcade instead.
     */
    public static List<String> shown(List<String> items, boolean arcade, boolean wide, float room) {
        float need = need(items, wide) + (wide ? GAP / 2 * clocksAfterLevel(items) : 0);
        if (!items.contains(ARCADE) || arcade && Math.round(need) <= Math.round(room)) return items;
        List<String> rest = new ArrayList<String>(items);
        rest.removeAll(Collections.singleton(ARCADE));
        return rest;
    }

    /** The items this layout's shell holds; see the other {@code shown}. */
    public List<String> shown(boolean arcade) {
        boolean wide = !START.equals(shell.id);
        return shown(items, arcade, wide, wide ? shell.w : shell.h);
    }

    /** Whether a shell item shows how things are, and is no button to somewhere. */
    private static boolean shows(String item) {
        return item.startsWith("volume") || Arrays.asList("clock", "weather", "brightness", "links").contains(item);
    }

    /** Whether the item at {@code i} is the clock right after a level: along a top or bottom shell, text beside text. */
    private static boolean clockAfterLevel(List<String> items, int i) {
        return i > 0 && "clock".equals(items.get(i)) && Arrays.asList("volume", "brightness").contains(items.get(i - 1));
    }

    private static int clocksAfterLevel(List<String> items) {
        int n = 0;
        for (int i = 0; i < items.size(); i++) if (clockAfterLevel(items, i)) n++;
        return n;
    }

    /**
     * Where each of {@code items} starts along a shell {@code room} units long. What stands last and only shows how
     * things are, from the clock to the levels, goes to the end of the shell, and the rest is packed from the start. Along a
     * top or bottom shell a clock that comes first of those has all the room up to the next one ({@link #clockW}), and one
     * right after a level gets a gap of {@link #GAP} first, so the level does not run into it: half of that before anything
     * else gets room ({@link #shown}).
     */
    public static float[] places(List<String> items, boolean wide, float room) {
        int n = items.size(), first = n, clocks = wide ? clocksAfterLevel(items) : 0;
        while (first > 0 && shows(items.get(first - 1))) first--;
        float spare = Math.max(0, room - need(items, wide)), gap = clocks == 0 ? 0 : Math.min(GAP / 2, spare / clocks);
        spare -= gap * clocks;
        float lead = Math.min(LEAD, spare);
        spare -= lead + Math.min(wide ? TAIL : LEAD, spare - lead);
        float more = clocks == 0 ? 0 : Math.min(GAP - gap, spare / clocks);
        gap += more;
        spare -= more * clocks;
        float[] at = new float[n];
        float next = lead;
        // The room between the two ends goes before what is at the end, or to the clock that is first there.
        int after = wide && first < n - 1 && "clock".equals(items.get(first)) ? first + 1 : first;
        for (int i = 0; i < n; i++) {
            if (i == after) next += spare;
            if (wide && clockAfterLevel(items, i)) next += gap;
            at[i] = next;
            next += length(items.get(i), wide);
        }
        return at;
    }

    /** The room of the clock at {@code i} along a top or bottom shell with its items at {@code places}: up to the next one. */
    public static float clockW(float[] places, int i) {
        return i == places.length - 1 ? CLOCK_WIDE : places[i + 1] - places[i];
    }

    /** The length of a shell with these items, in units. */
    private static float need(List<String> items, boolean wide) {
        float need = 0;
        for (String item : items) need += length(item, wide);
        return need;
    }

    /** One card, a panel or the shell: what it is, and its place in units. */
    public static final class Card {
        /** The card's name, as {@code HomeScreen} knows it; a panel's is "panel" and the shell's is its edge. */
        public final String id;
        public final float x, y, w, h;

        Card(String id, float x, float y, float w, float h) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }
    }

    /** {@link #FORMAT} or {@link #GRID}. */
    public final int format;
    /** The name the file gives itself, or null. */
    public final String name;
    /** Why this layout is not used on this screen, or null when it is: words that follow "it", for the log. */
    public final String error;
    /** Format 2: the variant in use, counted from 1 in the file, or 0 for the layout itself. */
    public final int variant;
    /** Format 2: the card the shell is, with its edge as the id, and its items; the backdrop is the map; the grid's area. */
    public final Card shell, area;
    public final List<String> items;
    public final boolean map;
    /** Format 2: the solid panels, in the order they are drawn. Empty in format 1. */
    public final List<Card> panels;
    private final List<Card> cards;

    private LayoutFile(int format, String name, String error, int variant, Card shell, Card area, List<String> items,
            boolean map, List<Card> panels, List<Card> cards) {
        this.format = format;
        this.name = name;
        this.error = error;
        this.variant = variant;
        this.shell = shell;
        this.area = area;
        this.items = Collections.unmodifiableList(items);
        this.map = map;
        this.panels = Collections.unmodifiableList(panels);
        this.cards = Collections.unmodifiableList(cards);
    }

    private static LayoutFile refused(String name, String why) {
        List<Card> none = Collections.emptyList();
        return new LayoutFile(0, name, why, 0, null, null, Collections.<String>emptyList(), false, none, none);
    }

    /** The cards of this layout, in the order they are built, so later ones draw over earlier ones. */
    public List<Card> cards() {
        return cards;
    }

    /**
     * Whether Home mirrors this layout, x measured from the other edge: a format 2 start shell that the menu position
     * ({@code menuAtEnd}) puts at the end edge, so the shell stays beside its cards.
     */
    public boolean mirrored(boolean menuAtEnd) {
        return menuAtEnd && format == GRID && START.equals(shell.id);
    }

    /** The shell of a format 1 layout: the same card, across the top of a stage or a screen {@code wide} units wide. */
    public static Card topShell(float wide) {
        return new Card(TOP, GAP, GAP, wide - 2 * GAP, TOP_DEPTH - GAP);
    }

    /** Format 2: how deep a strip of the screen the shell takes, with its gap to the edge. */
    public float shellDepth() {
        return GAP + (START.equals(shell.id) ? shell.w : shell.h);
    }

    /**
     * Format 2: the card the backdrop's map is, where the panels cover all but one part of the screen beside the shell from
     * its top to its foot. It lies on the ground like the other cards then, and no panel is to be seen. Null where the map
     * lies under everything.
     */
    public Card mapCard() {
        if (!map || panels.isEmpty()) return null;
        float from = area.x, end = area.x + area.w;
        // A panel at the start or at the end of what is left makes it narrower, and any other cuts it in two. The file
        // lists them in any order, and each round finds one more at least.
        for (int round = 0; round < panels.size(); round++) {
            for (Card p : panels) {
                if (p.x <= from + ROUNDED) from = Math.max(from, p.x + p.w);
                else if (p.x + p.w >= end - ROUNDED) end = Math.min(end, p.x);
            }
        }
        for (Card p : panels) {
            if (p.y > area.y + ROUNDED || p.y + p.h < area.y + area.h - ROUNDED
                    || p.x < end - ROUNDED && p.x + p.w > from + ROUNDED) return null;
        }
        if (from == area.x) from += GAP;
        if (end == area.x + area.w) end -= GAP;
        return end - from < SLOT ? null : new Card("map", from, area.y + GAP, end - from, area.h - 2 * GAP);
    }

    /** Format 2: where the backdrop's map is: {@link #mapCard}, or under everything on the whole screen. */
    public Card mapPlace() {
        Card own = mapCard();
        return own != null ? own : new Card("map", 0, 0, area.x + area.w,
                BOTTOM.equals(shell.id) ? area.h + DEPTH : area.y + area.h);
    }

    /**
     * Where the car is drawn on the backdrop's map, in units from the map's start edge and top, on a Home that is
     * {@code mirror}ed or not: in the middle of the widest part from top to foot that has nothing on it, or, when there is
     * none, of the widest part that is free at the car's height. Null, for its usual place, when that has no room either.
     */
    public float[] car(boolean mirror) {
        Card on = mapPlace();
        float y = area.y + area.h * MapRules.CAR_Y;
        float at = middle(on, -Float.MAX_VALUE, Float.MAX_VALUE);
        if (at == 0) at = middle(on, y - MapRules.CAR_RADIUS, y + MapRules.CAR_RADIUS);
        return at == 0 ? null : new float[] {mirror ? on.w - at : at, y - on.y};
    }

    /** The middle of the widest part of {@code on} with nothing on it between two heights, or 0 when none fits the car. */
    private float middle(Card on, float top, float foot) {
        List<Card> over = new ArrayList<Card>(cards);
        if (START.equals(shell.id)) over.add(shell);
        if (mapCard() == null) over.addAll(panels);
        // A free part starts at the edge of the map or where something on it ends.
        List<float[]> spans = new ArrayList<float[]>();
        spans.add(new float[2]);
        for (Card c : over) {
            if (foot > c.y && top < c.y + c.h) spans.add(new float[] {c.x - on.x, c.x + c.w - on.x});
        }
        float widest = 2 * MapRules.CAR_RADIUS, at = 0;
        for (float[] from : spans) {
            float free = on.w - from[1];
            for (float[] s : spans) if (s[1] > from[1]) free = Math.min(free, s[0] - from[1]);
            if (from[1] < 0 || free <= widest) continue;
            widest = free;
            at = from[1] + free / 2;
        }
        return at;
    }

    /**
     * The layout for a screen of {@code width} by {@code height} pixels, or null when it cannot be used there; see
     * {@link #read}. {@code known} lists the format 1 cards the app can build.
     */
    public static LayoutFile parse(String text, int width, int height, String[] known) {
        LayoutFile f = read(text, width, height, 1, known);
        return f.error == null ? f : null;
    }

    /**
     * The layout for a screen of {@code width} by {@code height} pixels at {@code scale} pixels to the unit. Never
     * null: when the file cannot be used on this screen, {@link #error} says why, for the log, and there are no cards.
     */
    public static LayoutFile read(String text, int width, int height, float scale, String[] known) {
        if (text == null) return refused(null, "is missing");
        if (text.getBytes(StandardCharsets.UTF_8).length >= MAX_BYTES) return refused(null, "is 16 KB or more");
        Object root = Json.parse(text);
        if (!(root instanceof Map)) return refused(null, "is not a JSON object");
        @SuppressWarnings("unchecked") Map<String, Object> file = (Map<String, Object>) root;
        Object format = file.get("format");
        if (Double.valueOf(GRID).equals(format)) return grid(file, width / scale, height / scale);
        if (!Double.valueOf(FORMAT).equals(format)) return refused(null, "has no format this app knows");
        try {
            return fixed(file, width, height, known);
        } catch (IllegalArgumentException e) {
            return refused(null, e.getMessage());
        }
    }

    /** A format 1 file for a screen of {@code width} by {@code height} pixels. */
    private static LayoutFile fixed(Map<String, Object> file, int width, int height, String[] known) {
        List<Card> def = cards(file.get("default"), known);
        if (def == null) return refused(null, "is damaged");
        List<Card> hit = null;
        Object screens = file.get("screens");
        if (screens != null) {
            if (!(screens instanceof List)) return refused(null, "is damaged");
            for (Object screen : (List<?>) screens) {
                if (!(screen instanceof Map)) return refused(null, "is damaged");
                @SuppressWarnings("unchecked") Map<String, Object> s = (Map<String, Object>) screen;
                Float w = number(s.get("width")), h = number(s.get("height"));
                // A screen must name its size; one that leaves it out is a damaged file, not a match for anything.
                if (w == null || h == null) return refused(null, "is damaged");
                List<Card> list = cards(s.get("cards"), known);
                if (list == null) return refused(null, "is damaged");
                if (hit == null && w == width && h == height) hit = list;
            }
        }
        return new LayoutFile(FORMAT, null, null, 0, null, null, Collections.<String>emptyList(), false,
                Collections.<Card>emptyList(), hit != null ? hit : def);
    }

    /**
     * A list of format 1 cards, or null when it is not a list or any card in it is malformed. One that is not wholly on
     * the stage or is there twice stops the file with the reason.
     */
    private static List<Card> cards(Object list, String[] known) {
        if (!(list instanceof List)) return null;
        List<Card> out = new ArrayList<Card>();
        List<Object> ids = new ArrayList<Object>();
        for (Object item : (List<?>) list) {
            if (!(item instanceof Map)) return null;
            @SuppressWarnings("unchecked") Map<String, Object> o = (Map<String, Object>) item;
            Object id = o.get("id");
            if (!(id instanceof String) || (!Arrays.asList(known).contains(id) && !isCustom((String) id))) return null;
            Float x = number(o.get("x")), y = number(o.get("y"));
            Float w = number(o.get("w")), h = number(o.get("h"));
            if (x == null || y == null || w == null || h == null) return null;
            if (w <= 0 || h <= 0) return null;
            if (!(x >= -ROUNDED && y >= -ROUNDED && x + w <= STAGE_W + ROUNDED && y + h <= STAGE_H + ROUNDED)) {
                throw no("puts " + id + " outside the 1280x720 stage");
            }
            if (ids.contains(id)) throw no("has " + id + " twice");
            ids.add(id);
            out.add(new Card((String) id, x, y, w, h));
        }
        return out;
    }

    /** Stop reading a file that cannot be used: {@link #read} turns this into {@link #error}. */
    private static IllegalArgumentException no(String why) {
        return new IllegalArgumentException(why);
    }

    /** A format 2 file for a screen of {@code w} by {@code h} units. */
    private static LayoutFile grid(Map<String, Object> file, float w, float h) {
        String name = file.get("name") instanceof String ? (String) file.get("name") : null;
        try {
            // Every version is read and checked first, whichever one this screen uses, so a mistake shows on every unit.
            LayoutFile base = part(file, null), use = base;
            int variant = 0, n = 0;
            for (Object o : list(file.get("variants"), "variants")) {
                n++;
                Map<String, Object> v = map(o, "variants");
                Float max = number(v.get("maxWidth"));
                if (max == null) throw no("is damaged at variants");
                LayoutFile p = part(v, base);
                if (use == base && w <= max) {
                    use = p;
                    variant = n;
                }
            }
            return place(name, use, variant, w, h);
        } catch (IllegalArgumentException e) {
            return refused(name, e.getMessage());
        }
    }

    /**
     * Read one version of a format 2 layout, the layout itself or a variant, and check what does not depend on the
     * screen. It comes back in grid places: the shell with its edge as its id, and each panel and card at its column,
     * row, columns and rows. A variant takes what it leaves out from {@code base}; the layout itself must have a shell.
     */
    private static LayoutFile part(Map<String, Object> o, LayoutFile base) {
        Object shell = o.get("shell");
        if (shell == null && base == null) throw no("has no shell");
        Card edge = base == null ? null : base.shell;
        List<String> items = base == null ? null : base.items;
        if (shell != null) {
            Map<String, Object> s = map(shell, "shell");
            Object e = s.get("edge");
            if (!TOP.equals(e) && !BOTTOM.equals(e) && !START.equals(e)) throw no("names an unknown edge: " + e);
            edge = new Card((String) e, 0, 0, 0, 0);
            items = new ArrayList<String>();
            for (Object item : list(s.get("items"), "items")) {
                if (!(item instanceof String) || (!Arrays.asList(ITEMS).contains(item) && favourites((String) item) == 0)) {
                    throw no("names an unknown shell item: " + item);
                }
                items.add((String) item);
            }
            for (String need : NEEDED) if (!items.contains(need)) throw no("has no " + need + " in its shell");
        }
        Object backdrop = o.get("backdrop");
        if (backdrop != null && !"map".equals(backdrop) && !"plain".equals(backdrop)) {
            throw no("names an unknown backdrop: " + backdrop);
        }
        List<Card> panels = areas(o.get("panels"), base == null ? null : base.panels, false);
        List<Card> cards = areas(o.get("home"), base == null ? null : base.cards, true);
        if (cards.size() > MAX_CARDS) throw no("has " + cards.size() + " cards on Home, " + MAX_CARDS + " at most");
        for (int i = 0; i < cards.size(); i++) {
            for (int j = i + 1; j < cards.size(); j++) {
                Card a = cards.get(i), b = cards.get(j);
                if (a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h) {
                    throw no("has " + a.id + " and " + b.id + " overlapping");
                }
            }
        }
        return new LayoutFile(GRID, null, null, 0, edge, null, items,
                backdrop == null ? base != null && base.map : "map".equals(backdrop), panels, cards);
    }

    /** A list of panels, or of Home's cards, in grid places; a list that is left out is {@code base}'s. */
    private static List<Card> areas(Object value, List<Card> base, boolean home) {
        if (value == null && base != null) return base;
        List<Card> out = new ArrayList<Card>();
        String what = home ? "home" : "panels";
        for (Object item : list(value, what)) {
            Map<String, Object> o = map(item, what);
            String id = "panel";
            if (home) {
                Object card = o.get("card");
                if (!(card instanceof String) || (min((String) card) == null && !isCustom((String) card))) {
                    throw no("names an unknown card: " + card);
                }
                id = (String) card;
            }
            float[] a = new float[4];
            String[] keys = {"col", "row", "cols", "rows"};
            for (int k = 0; k < 4; k++) {
                Float n = number(o.get(keys[k]));
                if (n == null || n != Math.floor(n) || n < 1 || n > COLS) throw no("is damaged at " + id + " " + keys[k]);
                a[k] = n;
            }
            if (a[0] + a[2] - 1 > COLS || a[1] + a[3] - 1 > ROWS) throw no("puts " + id + " outside the grid");
            out.add(new Card(id, a[0], a[1], a[2], a[3]));
        }
        return out;
    }

    /** A list from the file: empty when it is left out, refused when it is something else. */
    private static List<?> list(Object value, String where) {
        if (value == null) return Collections.emptyList();
        if (!(value instanceof List)) throw no("is damaged at " + where);
        return (List<?>) value;
    }

    /** An object from the file, refused when it is something else. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value, String where) {
        if (!(value instanceof Map)) throw no("is damaged at " + where);
        return (Map<String, Object>) value;
    }

    /** Lay a checked version out on a screen of {@code w} by {@code h} units, and check that everything fits there. */
    private static LayoutFile place(String name, LayoutFile p, int variant, float w, float h) {
        String edge = p.shell.id;
        boolean top = TOP.equals(edge), wide = top || BOTTOM.equals(edge);
        float d = top ? TOP_DEPTH : DEPTH;
        Card shell = top ? topShell(w) : wide ? new Card(edge, GAP, h - d, w - 2 * GAP, d - GAP)
                : new Card(edge, GAP, GAP, d - GAP, h - 2 * GAP);
        Card area = top ? new Card("area", 0, d, w, h - d)
                : wide ? new Card("area", 0, 0, w, h - d) : new Card("area", d, 0, w - d, h);
        List<Card> panels = new ArrayList<Card>(), cards = new ArrayList<Card>();
        for (Card g : p.panels) {
            // A panel reaches into the margin and gutters around its area, so the cards on it sit inside it.
            Card c = cell(area, g);
            float x = Math.max(area.x, c.x - GAP), y = Math.max(area.y, c.y - GAP);
            panels.add(new Card(g.id, x, y, Math.min(area.x + area.w, c.x + c.w + GAP) - x,
                    Math.min(area.y + area.h, c.y + c.h + GAP) - y));
        }
        for (Card g : p.cards) {
            Card c = cell(area, g);
            float[] m = min(g.id);
            if (m != null && (Math.round(c.w) < m[0] || Math.round(c.h) < m[1])) {
                throw no("gives " + g.id + " " + Math.round(c.w) + "x" + Math.round(c.h) + ", under its " + Math.round(m[0])
                        + "x" + Math.round(m[1]));
            }
            cards.add(c);
        }
        float need = need(shown(p.items, false, wide, 0), wide), room = wide ? shell.w : shell.h;
        if (Math.round(need) > Math.round(room)) {
            throw no("needs " + Math.round(need) + " units for its shell items, more than " + Math.round(room));
        }
        return new LayoutFile(GRID, name, null, variant, shell, area, p.items, p.map, panels, cards);
    }

    /** The place in the grid's area of a card or panel at its grid place: column, row, columns and rows. */
    private static Card cell(Card area, Card g) {
        float cw = (area.w - (COLS + 1) * GAP) / COLS, rh = (area.h - (ROWS + 1) * GAP) / ROWS;
        return new Card(g.id, area.x + GAP + (g.x - 1) * (cw + GAP), area.y + GAP + (g.y - 1) * (rh + GAP),
                g.w * cw + (g.w - 1) * GAP, g.h * rh + (g.h - 1) * GAP);
    }

    /** A number from the file, or null when it is missing or not a number. */
    private static Float number(Object value) {
        return value instanceof Double ? Float.valueOf(((Double) value).floatValue()) : null;
    }
}
