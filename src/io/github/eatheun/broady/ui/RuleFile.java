package io.github.eatheun.broady.ui;

/**
 * Reads the shape {@code theme.css} and the kit's colours share: blocks with a name, and in each of them lines of
 * {@code name: value;}. Comments are {@code /* ... * /}. Which blocks and rules there are the {@link Rules} say.
 * Pure rules with no Android, so they can be tested, and nothing here throws.
 */
final class RuleFile {
    /** What takes the rules, in the order of the file. */
    interface Rules {
        /** Whether there is a block with this name. */
        boolean block(String name);

        /** Take one rule of a block; false when it is unknown or its value does not read. */
        boolean set(String block, String rule, String value);
    }

    private RuleFile() { }

    /** False when the text is null, damaged, has no block, or has anything {@code rules} does not take. */
    static boolean read(String text, Rules rules) {
        String body = text == null ? null : stripComments(text);
        if (body == null) return false;
        int i = skipSpace(body, 0);
        if (i >= body.length()) return false;
        while (i < body.length()) {
            int open = body.indexOf('{', i), close = body.indexOf('}', i);
            if (open < 0 || close < open) return false;
            String name = body.substring(i, open).trim();
            if (!rules.block(name) || !block(body.substring(open + 1, close), name, rules)) return false;
            i = skipSpace(body, close + 1);
        }
        return true;
    }

    /** Read the lines of one block; the last one may leave out its semicolon. */
    private static boolean block(String body, String name, Rules rules) {
        int i = skipSpace(body, 0);
        while (i < body.length()) {
            int colon = body.indexOf(':', i);
            if (colon < 0) return false;
            int semi = body.indexOf(';', colon);
            if (semi < 0) semi = body.length();
            if (!rules.set(name, body.substring(i, colon).trim(), body.substring(colon + 1, semi).trim())) return false;
            i = skipSpace(body, semi + 1);
        }
        return true;
    }

    /** Removes {@code /* ... * /} comments. An unterminated one leaves the file damaged, so it is not removed. */
    private static String stripComments(String text) {
        StringBuilder b = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            int start = text.indexOf("/*", i);
            if (start < 0) {
                b.append(text, i, text.length());
                break;
            }
            int end = text.indexOf("*/", start + 2);
            if (end < 0) return null;
            b.append(text, i, start);
            i = end + 2;
        }
        return b.toString();
    }

    private static int skipSpace(String s, int i) {
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c != ' ' && c != '\t' && c != '\r' && c != '\n') return i;
            i++;
        }
        return i;
    }

    /** A colour as CSS writes it: {@code #RGB}, {@code #RRGGBB} or {@code #RRGGBBAA}, as an Android integer. */
    static Integer colour(String value) {
        if (value == null) return null;
        String v = value.trim();
        if (v.length() != 4 && v.length() != 7 && v.length() != 9) return null;
        if (v.charAt(0) != '#') return null;
        String h = v.substring(1);
        for (int k = 0; k < h.length(); k++) {
            char c = h.charAt(k);
            if ((c < '0' || c > '9') && (c < 'a' || c > 'f') && (c < 'A' || c > 'F')) return null;
        }
        try {
            if (h.length() == 3) {
                int r = digit(h.charAt(0)) * 17, g = digit(h.charAt(1)) * 17, b = digit(h.charAt(2)) * 17;
                return 0xFF000000 | (r << 16) | (g << 8) | b;
            }
            int rgb = Integer.parseInt(h.substring(0, 6), 16);
            int alpha = h.length() == 8 ? Integer.parseInt(h.substring(6, 8), 16) : 0xFF;
            return (alpha << 24) | (rgb & 0x00FFFFFF);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int digit(char c) {
        return c <= '9' ? c - '0' : (c | 32) - 'a' + 10;
    }
}
