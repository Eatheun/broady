package io.github.eatheun.broady.cards.custom;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A first check of a card's files before they are shown, so a broken edit leaves the last working version on the
 * dash and a message can say which line is wrong. This is a balance check, not a parser: it tracks strings,
 * comments and brackets in JavaScript and CSS, and open and close tags in HTML, and reports the first line where
 * they do not meet. It does not catch a script that runs and throws, or one that loops forever - those are
 * contained while the card runs, see {@code CustomCard}.
 *
 * <p>Every method returns 0 when the text is sound, or the 1-based line of the first problem.
 */
public final class CardCheck {
    private CardCheck() { }

    /**
     * The check that fits a file name: {@code .html}/{@code .htm}, {@code .js}/{@code .mjs} or {@code .css}; 0 for
     * other files.
     */
    public static int checkFile(String name, String text) {
        String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".html") || lower.endsWith(".htm")) return checkHtml(text);
        if (lower.endsWith(".js") || lower.endsWith(".mjs")) return checkJs(text);
        if (lower.endsWith(".css")) return checkCss(text);
        return 0;
    }

    /** Words after which a {@code /} starts a regular expression rather than a division. */
    private static final Set<String> BEFORE_REGEX = new HashSet<String>(Arrays.asList("return", "typeof", "case",
            "do", "else", "in", "of", "new", "delete", "void", "throw", "instanceof", "yield", "await",
            "default"));

    /** Words whose brackets are followed by a statement, so a {@code /} after them starts a regular expression. So are
     *  those of {@code for await}. */
    private static final Set<String> BEFORE_STATEMENT = new HashSet<String>(Arrays.asList("if", "while", "for", "with"));

    /** What an open bracket is: one like any other, that of an {@code if} or a loop, or a template's <code>${</code>. */
    private static final int PLAIN = 0, STATEMENT = 1, TEMPLATE = 2, KINDS = 3;

    /**
     * JavaScript: strings, template literals and the code inside them, regular expressions, line and block comments, and
     * {@code () [] {}} balance. A {@code /} where a value is expected starts a regular expression, unless none ends on
     * its line: then it was a division after all.
     */
    public static int checkJs(String text) {
        if (text == null) return 1;
        // Each open bracket as its line times KINDS, plus its kind.
        Deque<Integer> open = new ArrayDeque<Integer>();
        BitSet dead = new BitSet();
        // 0 normal, 1 single quote, 2 double quote, 3 template, 4 line comment, 5 block comment
        int line = 1, started = 1, state = 0, n = text.length();
        // Where the last character of the code before this one is, and whether it ended a regular expression, which is a
        // value, or closed the brackets of a statement. The code before the last word ends at beforeWord.
        int last = -1, beforeWord = -1;
        boolean value = false, statement = false;
        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);
            if (c == '\n') {
                line++;
                if (state == 4) state = 0;
                continue;
            }
            switch (state) {
                case 1: case 2: case 3:
                    if (c == '\\') { // the next character belongs to the string, a line break included
                        if (i + 1 < n && text.charAt(i + 1) == '\n') line++;
                        i++;
                    } else if (c == (state == 1 ? '\'' : state == 2 ? '"' : '`')) {
                        state = 0;
                        last = i;
                        value = statement = false;
                    } else if (state == 3 && c == '$' && i + 1 < n && text.charAt(i + 1) == '{') {
                        open.push(started * KINDS + TEMPLATE);
                        state = 0;
                        last = ++i;
                        value = statement = false;
                    }
                    break;
                case 4:
                    break;
                case 5:
                    if (c == '*' && i + 1 < n && text.charAt(i + 1) == '/') { state = 0; i++; }
                    break;
                default:
                    if (Character.isWhitespace(c)) break;
                    if (c == '\'') { state = 1; started = line; break; }
                    if (c == '"') { state = 2; started = line; break; }
                    if (c == '`') { state = 3; started = line; break; }
                    if (c == '/' && i + 1 < n && text.charAt(i + 1) == '/') { state = 4; i++; break; }
                    if (c == '/' && i + 1 < n && text.charAt(i + 1) == '*') { state = 5; started = line; i++; break; }
                    if (c == '/' && !value && (statement || regexAllowed(text, last))) {
                        int end = regexEnd(text, i, dead);
                        if (end > 0) {
                            i = last = end;
                            value = true;
                            statement = false;
                            break;
                        }
                    }
                    value = statement = false;
                    if (last >= 0 && Character.isJavaIdentifierPart(c)
                            && (last < i - 1 || !Character.isJavaIdentifierPart(text.charAt(last)))) beforeWord = last;
                    if (c == '(') {
                        String word = wordAt(text, last);
                        boolean head = BEFORE_STATEMENT.contains(word)
                                || word.equals("await") && wordAt(text, beforeWord).equals("for");
                        open.push(line * KINDS + (head ? STATEMENT : PLAIN));
                    } else if (c == '[' || c == '{') open.push(line * KINDS + PLAIN);
                    else if (c == ')' || c == ']' || c == '}') {
                        if (open.isEmpty()) return line;
                        int was = open.pop();
                        if (c == ')') statement = was % KINDS == STATEMENT;
                        else if (c == '}' && was % KINDS == TEMPLATE) { state = 3; started = was / KINDS; }
                    }
                    last = i;
                    break;
            }
        }
        if (state != 0 && state != 4) return started;
        if (!open.isEmpty()) return open.peek() / KINDS;
        return 0;
    }

    /**
     * Where the regular expression that starts at {@code at} ends, or -1 when none does on that line. {@code dead} keeps
     * every place, in and out of a {@code []} class, that an earlier search passed without finding an end; from there
     * this one finds none either, so no text is searched twice however many {@code /} its line has.
     */
    private static int regexEnd(String text, int at, BitSet dead) {
        int inClass = 0;
        for (int i = at + 1; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n' || dead.get(2 * i + inClass)) return -1;
            dead.set(2 * i + inClass);
            if (c == '\\' && i + 1 < text.length() && text.charAt(i + 1) != '\n') i++;
            else if (c == '[') inClass = 1;
            else if (c == ']') inClass = 0;
            else if (c == '/' && inClass == 0) return i;
        }
        return -1;
    }

    /** Whether a {@code /} after the code that ends at {@code last} is where a value is expected: it starts a regular
     *  expression. After {@code ++} and {@code --} it is a division. */
    private static boolean regexAllowed(String text, int last) {
        if (last < 0) return true;
        char p = text.charAt(last);
        if ((p == '+' || p == '-') && last > 0 && text.charAt(last - 1) == p) return false;
        return "(,=:[!&|?{};+-*%<>~^/".indexOf(p) >= 0 || BEFORE_REGEX.contains(wordAt(text, last));
    }

    /** The word that ends at {@code last}, or "" when none does or it is the name of a property, as in {@code a.in}
     *  or {@code this.#in}. */
    private static String wordAt(String text, int last) {
        int j = last;
        // No word looked for is longer than 10 letters, so a long name is not read to its start.
        while (j >= 0 && last - j <= 10 && Character.isJavaIdentifierPart(text.charAt(j))) j--;
        return j >= 0 && (text.charAt(j) == '.' || text.charAt(j) == '#') ? "" : text.substring(j + 1, last + 1);
    }

    /** CSS: strings, comments and {@code {} } balance. */
    public static int checkCss(String text) {
        if (text == null) return 1;
        int line = 1, depth = 0, started = 1, state = 0; // 0 normal, 1 single quote, 2 double quote, 3 block comment
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\n') { line++; continue; }
            switch (state) {
                case 1: if (c == '\\') i++; else if (c == '\'') state = 0; break;
                case 2: if (c == '\\') i++; else if (c == '"') state = 0; break;
                case 3: if (c == '*' && i + 1 < text.length() && text.charAt(i + 1) == '/') { state = 0; i++; } break;
                default:
                    if (c == '\'') { state = 1; started = line; }
                    else if (c == '"') { state = 2; started = line; }
                    else if (c == '/' && i + 1 < text.length() && text.charAt(i + 1) == '*') { state = 3; started = line; i++; }
                    else if (c == '{') depth++;
                    else if (c == '}') { if (depth == 0) return line; depth--; }
                    break;
            }
        }
        if (state != 0) return started;
        if (depth != 0) return line;
        return 0;
    }

    private static final Set<String> VOID = new HashSet<String>();
    static {
        String[] v = {"area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param",
                "source", "track", "wbr"};
        for (String s : v) VOID.add(s);
    }

    /** Elements whose end tag HTML lets a page leave out: one left open is closed by the end of its parent. */
    private static final Set<String> OPTIONAL_END = new HashSet<String>(Arrays.asList("html", "head", "body", "li",
            "dt", "dd", "p", "rt", "rp", "optgroup", "option", "colgroup", "caption", "thead", "tbody", "tfoot", "tr",
            "td", "th"));

    /**
     * HTML: open and close tags balance. A {@code <} starts a tag only before a letter, {@code /}, {@code !} or
     * {@code ?}, as in HTML itself, so {@code speed < 50} is text. {@code script} and {@code style} hold raw text until
     * their close tag, and that text is checked as the JavaScript or CSS it is, with lines counted in the whole file.
     * An element whose end tag may be left out, such as {@code li} or {@code p}, is closed by the end of its parent.
     */
    public static int checkHtml(String text) {
        if (text == null) return 1;
        Deque<String> stack = new ArrayDeque<String>();
        Deque<Integer> lines = new ArrayDeque<Integer>();
        int line = 1, i = 0, n = text.length();
        while (i < n) {
            char c = text.charAt(i);
            if (c == '\n') { line++; i++; continue; }
            if (!tagStart(text, i)) { i++; continue; }
            int tagLine = line, start = i;
            if (text.startsWith("<!--", i)) {
                int end = text.indexOf("-->", i + 4);
                if (end < 0) return tagLine;
                for (int j = i; j < end; j++) if (text.charAt(j) == '\n') line++;
                i = end + 3;
                continue;
            }
            if (i + 1 < n && (text.charAt(i + 1) == '!' || text.charAt(i + 1) == '?')) {
                int end = text.indexOf('>', i + 2);
                if (end < 0) return tagLine;
                for (int j = i; j < end; j++) if (text.charAt(j) == '\n') line++;
                i = end + 1;
                continue;
            }
            int end = tagEnd(text, i + 1);
            if (end < 0) return tagLine;
            for (int j = i; j < end; j++) if (text.charAt(j) == '\n') line++;
            String tag = text.substring(i + 1, end).trim().toLowerCase(Locale.ROOT);
            boolean selfClosing = tag.endsWith("/");
            if (selfClosing) tag = tag.substring(0, tag.length() - 1).trim();
            boolean close = tag.startsWith("/");
            if (close) tag = tag.substring(1).trim();
            int space = -1;
            for (int j = 0; j < tag.length(); j++) {
                if (Character.isWhitespace(tag.charAt(j))) { space = j; break; }
            }
            if (space >= 0) tag = tag.substring(0, space);
            i = end + 1;
            if (tag.isEmpty()) return tagLine;
            if (close) {
                while (!stack.isEmpty() && !stack.peek().equals(tag) && OPTIONAL_END.contains(stack.peek())) {
                    stack.pop();
                    lines.pop();
                }
                if (stack.isEmpty() || !stack.peek().equals(tag)) return tagLine;
                stack.pop();
                lines.pop();
                continue;
            }
            if (selfClosing || VOID.contains(tag)) continue;
            if (tag.equals("script") || tag.equals("style")) {
                String needle = "</" + tag;
                int at = indexOfIgnoreCase(text, needle, i);
                if (at < 0) return tagLine;
                int bad = checkInline(tag, text.substring(start, end + 1), text.substring(i, at));
                if (bad != 0) return line + bad - 1;
                for (int j = i; j < at; j++) if (text.charAt(j) == '\n') line++;
                int gt = text.indexOf('>', at);
                if (gt < 0) return tagLine;
                i = gt + 1;
                continue;
            }
            stack.push(tag);
            lines.push(tagLine);
        }
        while (!stack.isEmpty() && OPTIONAL_END.contains(stack.peek())) {
            stack.pop();
            lines.pop();
        }
        if (!stack.isEmpty()) return lines.peek();
        return 0;
    }

    /**
     * The check for what an inline {@code script} or {@code style} holds: JavaScript for a script of no type, a
     * JavaScript type or {@code module}; CSS for a style of no type or {@code text/css}; 0 for a script with a
     * {@code src}, whose text is not run, and for any other type, which is data rather than code.
     */
    private static int checkInline(String name, String tag, String body) {
        String type = attribute(tag, "type");
        type = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        if (name.equals("style")) return type.isEmpty() || type.equals("text/css") ? checkCss(body) : 0;
        if (attribute(tag, "src") != null) return 0;
        boolean js = type.isEmpty() || type.equals("module") || type.contains("javascript")
                || type.contains("ecmascript");
        return js ? checkJs(body) : 0;
    }

    /** Whether a tag starts at {@code at}: {@code <} and then an ASCII letter, {@code /}, {@code !} or {@code ?}. */
    private static boolean tagStart(String text, int at) {
        if (text.charAt(at) != '<' || at + 1 >= text.length()) return false;
        char next = text.charAt(at + 1);
        return next >= 'a' && next <= 'z' || next >= 'A' && next <= 'Z' || next == '/' || next == '!' || next == '?';
    }

    /** The index just past the {@code >} that ends a tag starting after {@code from}, ignoring {@code >} in quotes. */
    private static int tagEnd(String text, int from) {
        char quote = 0;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) { if (c == quote) quote = 0; }
            else if (c == '"' || c == '\'') quote = c;
            else if (c == '>') return i;
        }
        return -1;
    }

    private static int indexOfIgnoreCase(String text, String needle, int from) {
        for (int i = from; i + needle.length() <= text.length(); i++)
            if (text.regionMatches(true, i, needle, 0, needle.length())) return i;
        return -1;
    }

    /**
     * The card's own files that its {@code index.html} loads, each with the line of its first reference: scripts by
     * {@code <script src>}, and style sheets and modules by a {@code <link href>} whose {@code rel} is
     * {@code stylesheet} or {@code modulepreload}. Other links, such as an icon or a manifest, are not needed for the
     * page to work and are left out. Each is a path inside the card's folder, resolved the way the page resolves it
     * ({@link #resolve}), so {@code app.js}, {@code ./app.js} and {@code /app.js} are all {@code app.js}. References
     * to another site or scheme ({@code https:}, {@code data:}) are not the card's files and are left to the host.
     * Tags are read as {@link #checkHtml} reads them, so a tag inside a comment or inside a script is not one. Order
     * is as written.
     */
    public static Map<String, Integer> localRefs(String html) {
        Map<String, Integer> out = new LinkedHashMap<String, Integer>();
        if (html == null) return out;
        int line = 1, counted = 0;
        for (int at = 0; at < html.length(); ) {
            if (!tagStart(html, at)) { at++; continue; }
            if (html.startsWith("<!--", at)) {
                int close = html.indexOf("-->", at + 4);
                if (close < 0) break;
                at = close + 3;
                continue;
            }
            int end = tagEnd(html, at + 1);
            if (end < 0) break;
            String tag = html.substring(at, end + 1);
            String name = tagName(html, at + 1);
            String value = name.equals("script") ? attribute(tag, "src")
                    : name.equals("link") && loads(attribute(tag, "rel")) ? attribute(tag, "href") : null;
            String path = value == null ? null : resolve(value);
            if (path != null && !out.containsKey(path)) {
                for (; counted < at; counted++) if (html.charAt(counted) == '\n') line++;
                out.put(path, line);
            }
            at = end + 1;
            if (name.equals("script") || name.equals("style")) {
                int close = indexOfIgnoreCase(html, "</" + name, at);
                if (close < 0) break;
                at = close;
            }
        }
        return out;
    }

    /** Whether a {@code <link>} with this {@code rel} loads its file into the page: a style sheet or a module. */
    private static boolean loads(String rel) {
        if (rel == null) return false;
        for (String token : rel.toLowerCase(Locale.ROOT).trim().split("\\s+"))
            if (token.equals("stylesheet") || token.equals("modulepreload")) return true;
        return false;
    }

    /** The lower-case name of the tag whose name starts at {@code from}. */
    private static String tagName(String html, int from) {
        int end = from;
        while (end < html.length() && !Character.isWhitespace(html.charAt(end)) && html.charAt(end) != '>'
                && html.charAt(end) != '/') end++;
        return html.substring(from, end).toLowerCase(Locale.ROOT);
    }

    /**
     * The value of {@code name} in a tag, quoted or not, or null when it has none. The name must stand alone, after a
     * space, so {@code hreflang} or {@code data-src} is not taken for {@code href} or {@code src}.
     */
    private static String attribute(String tag, String name) {
        for (int at = indexOfIgnoreCase(tag, name, 0); at >= 0; at = indexOfIgnoreCase(tag, name, at + 1)) {
            if (at == 0 || !Character.isWhitespace(tag.charAt(at - 1))) continue;
            int i = at + name.length();
            while (i < tag.length() && Character.isWhitespace(tag.charAt(i))) i++;
            if (i >= tag.length() || tag.charAt(i) != '=') continue;
            i++;
            while (i < tag.length() && Character.isWhitespace(tag.charAt(i))) i++;
            if (i >= tag.length()) return null;
            char q = tag.charAt(i);
            if (q == '"' || q == '\'') {
                int end = tag.indexOf(q, i + 1);
                return end < 0 ? null : tag.substring(i + 1, end);
            }
            int end = i;
            while (end < tag.length() && !Character.isWhitespace(tag.charAt(end)) && tag.charAt(end) != '>') end++;
            return tag.substring(i, end);
        }
        return null;
    }

    /**
     * The file of the card's folder that a reference in {@code index.html} loads, resolved as the page resolves it:
     * without its {@code ?query} or {@code #fragment}, from the top of the folder, with {@code .} and {@code ..}
     * parts taken out ({@code ..} stops at the top, as in a browser). Null for another site or scheme, and for a path
     * the card's host would not serve ({@link CardRequests#localPath}).
     */
    static String resolve(String value) {
        int cut = value.length(), q = value.indexOf('?'), h = value.indexOf('#');
        if (q >= 0) cut = q;
        if (h >= 0 && h < cut) cut = h;
        String path = value.substring(0, cut).trim();
        int colon = path.indexOf(':'), slash = path.indexOf('/');
        if (path.startsWith("//") || colon >= 0 && (slash < 0 || colon < slash)) return null;
        List<String> parts = new ArrayList<String>();
        String[] split = path.split("/", -1);
        for (int k = path.startsWith("/") ? 1 : 0; k < split.length; k++) {
            String part = split[k];
            if (part.equals("..")) {
                if (!parts.isEmpty()) parts.remove(parts.size() - 1);
            } else if (!part.equals(".")) {
                parts.add(part);
            }
            if (k == split.length - 1 && (part.equals(".") || part.equals(".."))) parts.add("");
        }
        StringBuilder resolved = new StringBuilder();
        for (String part : parts) resolved.append('/').append(part);
        return CardRequests.localPath(resolved.toString());
    }
}
