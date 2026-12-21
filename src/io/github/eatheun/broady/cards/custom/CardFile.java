package io.github.eatheun.broady.cards.custom;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import io.github.eatheun.broady.ui.Json;

/**
 * The {@code card.json} of a custom card: the versioned schema that says what the card is called, which entry file
 * starts it, what it needs and which sites it may reach. Read by the same hand-written {@link Json} as
 * {@code layout.json}; no library, and nothing here throws.
 *
 * <p>The format number is 1. {@code id} and {@code title} are required; {@code entry} defaults to
 * {@code index.html}, {@code permissions} and {@code internet} default to empty, and {@code author} and
 * {@code description} are optional text. A permission that is not one of {@link CardPermissions#ALL}, an entry
 * that points outside the card's own folder, or a site written with a scheme or a path, rejects the whole file:
 * {@link #parse} returns null and the caller keeps the last working version. A key the schema does not know is not
 * an error - it is collected in {@link Attempt#unknownKeys} so the caller can log it once and ignore it, which
 * keeps files written for a newer Broady readable here.
 */
public final class CardFile {
    /** The format number this reader understands. */
    public static final int FORMAT = 1;
    /** The file that starts a card when {@code card.json} does not name one. */
    public static final String DEFAULT_ENTRY = "index.html";

    private static final Set<String> KNOWN_KEYS;
    static {
        Set<String> k = new LinkedHashSet<String>();
        Collections.addAll(k, "format", "id", "title", "author", "description", "entry", "permissions", "internet");
        KNOWN_KEYS = Collections.unmodifiableSet(k);
    }

    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_-]{0,63}");
    /** A host name, or {@code *.example.com} for a whole set of sub-sites. No scheme, no path, no port. */
    private static final Pattern HOST = Pattern.compile("(\\*\\.)?[a-z0-9]([a-z0-9.-]*[a-z0-9])?");

    public final String id, title, author, description, entry;
    public final List<String> permissions, internet;

    private CardFile(String id, String title, String author, String description, String entry,
                     List<String> permissions, List<String> internet) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.description = description;
        this.entry = entry;
        this.permissions = Collections.unmodifiableList(new ArrayList<String>(permissions));
        this.internet = Collections.unmodifiableList(new ArrayList<String>(internet));
    }

    /** The result of {@link #parse(String)}: the card when it reads, and what was wrong when it does not. */
    public static final class Attempt {
        /** The card, or null when the file is refused. */
        public final CardFile card;
        /** Why the file was refused, one of {@code json}, {@code root}, {@code format}, {@code id}, {@code title},
         *  {@code entry}, {@code permissions}, {@code internet} or {@code author}; null when it read. */
        public final String error;
        /** The 1-based line the problem is on, when it can be found, else 1. */
        public final int errorLine;
        /** Keys the schema does not know, in file order. Ignored, but logged once by the caller. */
        public final List<String> unknownKeys;

        Attempt(CardFile card, String error, int errorLine, List<String> unknownKeys) {
            this.card = card;
            this.error = error;
            this.errorLine = errorLine;
            this.unknownKeys = Collections.unmodifiableList(new ArrayList<String>(unknownKeys));
        }
    }

    /** The card in {@code text}, or null when it is refused. See {@link #parseDetailed(String)} for what was wrong. */
    public static CardFile parse(String text) {
        return parseDetailed(text).card;
    }

    /** Read {@code text} as a {@code card.json}, collecting unknown keys and the line a refusal is on. */
    public static Attempt parseDetailed(String text) {
        Object root = Json.parse(text);
        if (root == null) return new Attempt(null, "json", badJsonLine(text), Collections.<String>emptyList());
        if (!(root instanceof Map)) return new Attempt(null, "root", 1, Collections.<String>emptyList());
        @SuppressWarnings("unchecked") Map<String, Object> file = (Map<String, Object>) root;
        List<String> unknown = new ArrayList<String>();
        for (String key : file.keySet()) if (!KNOWN_KEYS.contains(key)) unknown.add(key);
        Object format = file.get("format");
        if (!(format instanceof Double) || ((Double) format) != FORMAT)
            return bad("format", lineOf(text, "format"), unknown);
        String id = string(file.get("id"));
        if (id == null || !ID.matcher(id).matches())
            return bad("id", lineOf(text, "id"), unknown);
        String title = string(file.get("title"));
        if (title == null || title.trim().isEmpty())
            return bad("title", lineOf(text, "title"), unknown);
        String entry = DEFAULT_ENTRY;
        if (file.containsKey("entry")) {
            String e = string(file.get("entry"));
            if (e == null || !safeEntry(e)) return bad("entry", lineOf(text, "entry"), unknown);
            entry = e;
        }
        List<String> permissions = new ArrayList<String>();
        if (file.containsKey("permissions")) {
            Object p = file.get("permissions");
            if (!(p instanceof List)) return bad("permissions", lineOf(text, "permissions"), unknown);
            for (Object item : (List<?>) p) {
                String name = string(item);
                if (name == null || !CardPermissions.isKnown(name) || permissions.contains(name))
                    return bad("permissions", lineOf(text, "permissions"), unknown);
                permissions.add(name);
            }
        }
        List<String> internet = new ArrayList<String>();
        if (file.containsKey("internet")) {
            Object p = file.get("internet");
            if (!(p instanceof List)) return bad("internet", lineOf(text, "internet"), unknown);
            for (Object item : (List<?>) p) {
                String host = string(item);
                if (host == null || !HOST.matcher(host.toLowerCase()).matches())
                    return bad("internet", lineOf(text, "internet"), unknown);
                internet.add(host.toLowerCase());
            }
        }
        String author = optional(file, "author");
        if (author == null) return bad("author", lineOf(text, "author"), unknown);
        String description = optional(file, "description");
        if (description == null) return bad("description", lineOf(text, "description"), unknown);
        return new Attempt(new CardFile(id, title, author, description, entry, permissions, internet),
                null, 0, unknown);
    }

    private static Attempt bad(String error, int line, List<String> unknown) {
        return new Attempt(null, error, Math.max(1, line), unknown);
    }

    /** A string value from the file, or null when it is missing or not a string. */
    private static String string(Object value) {
        return value instanceof String ? (String) value : null;
    }

    /** An optional string: "" when absent, null when present but not a string. */
    private static String optional(Map<String, Object> file, String key) {
        return file.containsKey(key) ? string(file.get(key)) : "";
    }

    /** Inside the card's own folder: no leading slash, no {@code ..} part, and an HTML file. */
    private static boolean safeEntry(String entry) {
        if (entry.startsWith("/") || entry.contains("\\") || entry.contains("\0")) return false;
        for (String part : entry.split("/")) if (part.isEmpty() || part.equals("..") || part.equals(".")) return false;
        return entry.endsWith(".html") || entry.endsWith(".htm");
    }

    /** The line of the first {@code "key"} in {@code text}, or 1 when it is not there. */
    static int lineOf(String text, String key) {
        if (text == null) return 1;
        int at = text.indexOf("\"" + key + "\"");
        if (at < 0) return 1;
        int line = 1;
        for (int i = 0; i < at; i++) if (text.charAt(i) == '\n') line++;
        return line;
    }

    /**
     * The line a damaged JSON text breaks on: the line of an unterminated string, or the line where a bracket
     * closes more than it opened, or 1 when nothing that plain shows. The JSON reader reports no position, so this
     * is the best a message can do; it is only shown when the file is refused.
     */
    static int badJsonLine(String text) {
        if (text == null) return 1;
        int line = 1, depth = 0;
        boolean inString = false, escaped = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inString) {
                if (c == '\n') return line;
                if (escaped) escaped = false;
                else if (c == '\\') escaped = true;
                else if (c == '"') inString = false;
                continue;
            }
            if (c == '\n') line++;
            if (c == '"') inString = true;
            else if (c == '{' || c == '[') depth++;
            else if (c == '}' || c == ']') {
                if (depth == 0) return line;
                depth--;
            }
        }
        return inString ? line : 1;
    }
}
