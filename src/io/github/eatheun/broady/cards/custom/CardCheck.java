package io.github.eatheun.broady.cards.custom;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A first check of a card's files before they are shown, so a broken edit leaves the last working version on the
 * dash and a message can say which line is wrong. This is a balance check, not a parser: it tracks strings,
 * comments and brackets in JavaScript and CSS, and open and close tags in HTML, and reports the first line where
 * they do not meet. It does not catch a script that runs and throws, or one that loops forever - the web view
 * contains those, and the host drops a card whose page does not finish or whose renderer dies.
 *
 * <p>Every method returns 0 when the text is sound, or the 1-based line of the first problem.
 */
public final class CardCheck {
    private CardCheck() { }

    /** The check that fits a file name: {@code .html}/{@code .htm}, {@code .js} or {@code .css}; 0 for other files. */
    public static int checkFile(String name, String text) {
        String lower = name == null ? "" : name.toLowerCase();
        if (lower.endsWith(".html") || lower.endsWith(".htm")) return checkHtml(text);
        if (lower.endsWith(".js")) return checkJs(text);
        if (lower.endsWith(".css")) return checkCss(text);
        return 0;
    }

    /** Words after which a {@code /} starts a regular expression rather than a division. */
    private static final Set<String> BEFORE_REGEX = new HashSet<String>(Arrays.asList("return", "typeof", "case",
            "do", "else", "in", "of", "new", "delete", "void", "throw", "instanceof", "yield", "await"));

    /**
     * JavaScript: strings, template literals, regular expressions, line and block comments, and {@code () [] {}}
     * balance. A {@code /} where a value is expected starts a regular expression; one that reaches the end of its
     * line was a division after all, so the check goes back and reads it as one.
     */
    public static int checkJs(String text) {
        if (text == null) return 1;
        Deque<Integer> open = new ArrayDeque<Integer>();
        // 0 normal, 1 single quote, 2 double quote, 3 template, 4 line comment, 5 block comment, 6 regular expression
        int line = 1, started = 1, state = 0, regexAt = 0, regexLine = 1, n = text.length();
        boolean inClass = false;
        for (int i = 0; ; i++) {
            if (i >= n || (state == 6 && text.charAt(i) == '\n')) {
                if (state != 6) break;
                state = 0;
                i = regexAt;
                line = regexLine;
                continue;
            }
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
                    }
                    else if ((state == 1 && c == '\'') || (state == 2 && c == '"') || (state == 3 && c == '`')) state = 0;
                    break;
                case 4:
                    break;
                case 5:
                    if (c == '*' && i + 1 < n && text.charAt(i + 1) == '/') { state = 0; i++; }
                    break;
                case 6:
                    if (c == '\\' && i + 1 < n && text.charAt(i + 1) != '\n') i++;
                    else if (c == '[') inClass = true;
                    else if (c == ']') inClass = false;
                    else if (c == '/' && !inClass) state = 0;
                    break;
                default:
                    if (c == '\'') { state = 1; started = line; }
                    else if (c == '"') { state = 2; started = line; }
                    else if (c == '`') { state = 3; started = line; }
                    else if (c == '/' && i + 1 < n && text.charAt(i + 1) == '/') { state = 4; i++; }
                    else if (c == '/' && i + 1 < n && text.charAt(i + 1) == '*') { state = 5; started = line; i++; }
                    else if (c == '/' && regexAllowed(text, i)) { state = 6; regexAt = i; regexLine = line; inClass = false; }
                    else if (c == '(' || c == '[' || c == '{') open.push(line);
                    else if (c == ')' || c == ']' || c == '}') {
                        if (open.isEmpty()) return line;
                        open.pop();
                    }
                    break;
            }
        }
        if (state == 1 || state == 2 || state == 3 || state == 5) return started;
        if (!open.isEmpty()) return open.peek();
        return 0;
    }

    /** Whether a {@code /} at {@code at} comes where a value is expected, so it starts a regular expression. */
    private static boolean regexAllowed(String text, int at) {
        int j = at - 1;
        while (j >= 0 && Character.isWhitespace(text.charAt(j))) j--;
        if (j < 0) return true;
        char p = text.charAt(j);
        if ("(,=:[!&|?{};+-*%<>~^".indexOf(p) >= 0) return true;
        if (!Character.isJavaIdentifierPart(p)) return false;
        int end = j + 1;
        while (j >= 0 && Character.isJavaIdentifierPart(text.charAt(j))) j--;
        return BEFORE_REGEX.contains(text.substring(j + 1, end));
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
     * HTML: open and close tags balance. {@code script} and {@code style} hold raw text until their close tag, and an
     * element whose end tag may be left out, such as {@code li} or {@code p}, is closed by the end of its parent.
     */
    public static int checkHtml(String text) {
        if (text == null) return 1;
        Deque<String> stack = new ArrayDeque<String>();
        Deque<Integer> lines = new ArrayDeque<Integer>();
        int line = 1, i = 0, n = text.length();
        while (i < n) {
            char c = text.charAt(i);
            if (c == '\n') { line++; i++; continue; }
            if (c != '<') { i++; continue; }
            int tagLine = line;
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
            String tag = text.substring(i + 1, end).trim().toLowerCase();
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
     * The local files an HTML file asks for: {@code <script src="...">} and {@code <link href="...">} that are
     * relative names inside the card's folder, without any {@code ?query} or {@code #fragment}. Absolute,
     * {@code file:}, {@code http:} and {@code data:} references are not local files and are left to the host. Order
     * is as written; duplicates are kept out.
     */
    public static List<String> localRefs(String html) {
        List<String> out = new ArrayList<String>();
        if (html == null) return out;
        String lower = html.toLowerCase();
        for (int at = 0;;) {
            int script = lower.indexOf("<script", at), link = lower.indexOf("<link", at);
            int next = -1, kind = 0;
            if (script >= 0 && (link < 0 || script < link)) { next = script; kind = 1; }
            else if (link >= 0) { next = link; kind = 2; }
            if (next < 0) break;
            int end = tagEnd(html, next + 1);
            if (end < 0) break;
            String attr = html.substring(next, end + 1);
            String value = attribute(attr, kind == 1 ? "src" : "href");
            if (value != null) value = withoutQuery(value);
            if (value != null && isLocal(value) && !out.contains(value)) out.add(value);
            at = end + 1;
        }
        return out;
    }

    /** A reference without its {@code ?query} or {@code #fragment}, which name no part of the file. */
    private static String withoutQuery(String value) {
        int cut = value.length();
        int q = value.indexOf('?'), h = value.indexOf('#');
        if (q >= 0) cut = q;
        if (h >= 0 && h < cut) cut = h;
        return value.substring(0, cut);
    }

    /** The value of {@code name="..."} or {@code name='...'} in a tag, or null. */
    private static String attribute(String tag, String name) {
        String lower = tag.toLowerCase();
        int at = lower.indexOf(name);
        if (at < 0) return null;
        int eq = lower.indexOf('=', at + name.length());
        if (eq < 0) return null;
        int i = eq + 1;
        while (i < tag.length() && Character.isWhitespace(tag.charAt(i))) i++;
        if (i >= tag.length()) return null;
        char q = tag.charAt(i);
        if (q != '"' && q != '\'') return null;
        int end = tag.indexOf(q, i + 1);
        return end < 0 ? null : tag.substring(i + 1, end);
    }

    /** A relative name inside the card's folder: no scheme, no leading slash, no {@code ..} part. */
    private static boolean isLocal(String value) {
        if (value.isEmpty() || value.startsWith("/") || value.startsWith("\\")) return false;
        if (value.contains("://") || value.startsWith("//") || value.indexOf(':') >= 0) return false;
        for (String part : value.split("/")) if (part.equals("..") || part.equals(".")) return false;
        return true;
    }
}
