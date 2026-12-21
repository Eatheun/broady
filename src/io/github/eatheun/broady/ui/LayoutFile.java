package io.github.eatheun.broady.ui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Reads a Broady layout file: which cards appear on the Home screen, where each one sits, and for which screen size.
 *
 * <p>The file is JSON, read by {@link Json}. It holds {@code "format": 1}, a {@code default} list of cards and, if
 * it likes, a {@code screens} list. Each screen is an object with a {@code width}, a {@code height} and its own
 * {@code cards} list; the first screen whose size matches the real one wins, and the {@code default} list is used
 * when no screen matches. The size is the pixels of the area Broady is drawn in, the screen less any system bar
 * that stays on it. Every card is an object with an {@code id} and the four numbers {@code x}, {@code y}, {@code w}
 * and {@code h}, in design units on the 1280x720 stage; {@code w} and {@code h} must be more than zero.
 *
 * <p>A file that is damaged, that names a card this app does not know, or that leaves out a number is rejected whole,
 * whichever screen size the mistake is in: {@link #parse} returns null and the caller keeps the built-in layout, so a
 * broken file shows the normal Home screen instead of a half-built one. Nothing here throws.
 */
public final class LayoutFile {
    /** The format number this reader understands. */
    public static final int FORMAT = 1;

    /** The cards Home can build, by the name a layout file uses. An unknown name rejects the file. */
    public static final String[] CARDS = {"map", "clock", "drive", "turn", "speed", "shortcuts", "media", "volume", "brightness"};

    /** The prefix a layout file uses for a custom card: {@code custom:hello} is the card with id {@code hello}. */
    public static final String CUSTOM_PREFIX = "custom:";

    /** Whether {@code id} names a custom card, {@code custom:} followed by a card id. The card itself may still be
     *  missing or broken; that is decided when Home builds it, so a bad custom card leaves the rest of the layout
     *  standing. */
    public static boolean isCustom(String id) {
        return customCardId(id) != null;
    }

    /** The card id behind a {@code custom:} layout id, or null when the id is not a well-formed one. */
    public static String customCardId(String id) {
        if (id == null || !id.startsWith(CUSTOM_PREFIX)) return null;
        String rest = id.substring(CUSTOM_PREFIX.length());
        if (rest.isEmpty() || rest.length() > 64) return null;
        if (!Character.isLowerCase(rest.charAt(0))) return null;
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '-' || c == '_')) return null;
        }
        return rest;
    }

    /** One card on the Home screen: which one, and where. */
    public static final class Card {
        /** The card's name, as {@code HomeScreen} knows it. */
        public final String id;
        public final float x, y, w, h;

        Card(String id, float x, float y, float w, float h) {
            this.id = id;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        @Override public String toString() {
            return id + " " + x + "," + y + " " + w + "x" + h;
        }
    }

    private final List<Card> cards;

    private LayoutFile(List<Card> cards) {
        this.cards = Collections.unmodifiableList(cards);
    }

    /** The cards of this layout, in the order they are built, so later ones draw over earlier ones. */
    public List<Card> cards() {
        return cards;
    }

    /**
     * The layout for a screen of {@code width} by {@code height} pixels, or null when the text is damaged, names a
     * card this app does not know, or leaves out a number. {@code known} lists the cards the app can build.
     */
    public static LayoutFile parse(String text, int width, int height, String[] known) {
        Object root = Json.parse(text);
        if (!(root instanceof Map)) return null;
        @SuppressWarnings("unchecked") Map<String, Object> file = (Map<String, Object>) root;
        Object format = file.get("format");
        if (!(format instanceof Double) || ((Double) format) != FORMAT) return null;
        List<Card> def = cards(file.get("default"), known);
        if (def == null) return null;
        List<Card> hit = null;
        Object screens = file.get("screens");
        if (screens != null) {
            if (!(screens instanceof List)) return null;
            for (Object screen : (List<?>) screens) {
                if (!(screen instanceof Map)) return null;
                @SuppressWarnings("unchecked") Map<String, Object> s = (Map<String, Object>) screen;
                Float w = number(s.get("width")), h = number(s.get("height"));
                // A screen must name its size; one that leaves it out is a damaged file, not a match for anything.
                if (w == null || h == null) return null;
                List<Card> list = cards(s.get("cards"), known);
                if (list == null) return null;
                if (hit == null && w == width && h == height) hit = list;
            }
        }
        return new LayoutFile(hit != null ? hit : def);
    }

    /** A list of cards, or null when it is not a list or any card in it is malformed. */
    private static List<Card> cards(Object list, String[] known) {
        if (!(list instanceof List)) return null;
        List<Card> out = new ArrayList<Card>();
        for (Object item : (List<?>) list) {
            if (!(item instanceof Map)) return null;
            @SuppressWarnings("unchecked") Map<String, Object> o = (Map<String, Object>) item;
            Object id = o.get("id");
            if (!(id instanceof String) || (!isKnown((String) id, known) && !isCustom((String) id))) return null;
            Float x = number(o.get("x")), y = number(o.get("y"));
            Float w = number(o.get("w")), h = number(o.get("h"));
            if (x == null || y == null || w == null || h == null) return null;
            if (w <= 0 || h <= 0) return null;
            out.add(new Card((String) id, x, y, w, h));
        }
        return out;
    }

    private static boolean isKnown(String id, String[] known) {
        for (String k : known) if (k.equals(id)) return true;
        return false;
    }

    /** A number from the file, or null when it is missing or not a number. */
    private static Float number(Object value) {
        return value instanceof Double ? Float.valueOf(((Double) value).floatValue()) : null;
    }
}