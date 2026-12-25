package io.github.eatheun.broady.ui;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A very small hand-written JSON reader: objects, arrays, strings, numbers, {@code true}, {@code false} and
 * {@code null}, and nothing else. It exists so a layout can be read without a library, and this project
 * uses no libraries.
 *
 * <p>{@link #parse} returns the root value, or {@code null} when the text is not well-formed JSON. A damaged file is
 * therefore simply not used and the caller uses the built-in fallback; nothing here can throw at a caller that has
 * not asked for a value. Text nested deeper than {@link #MAX_DEPTH} is refused too, since each level is a call inside the
 * last one and enough of them would end Broady. Numbers are read as {@link Double}, and trailing text after the root value is a failure, so
 * a file with two documents in it is rejected rather than half-read.
 */
public final class Json {
    /** The most objects and lists inside each other. No file Broady reads needs more than 5. */
    private static final int MAX_DEPTH = 32;

    private final String s;
    private int i, depth;
    private boolean bad;

    private Json(String s) {
        this.s = s;
    }

    /** The root value of {@code text}, or null when it is not well-formed JSON. */
    public static Object parse(String text) {
        if (text == null) return null;
        Json j = new Json(text);
        j.ws();
        Object root = j.value();
        j.ws();
        return j.bad || j.i < text.length() ? null : root;
    }

    /** Whitespace between tokens: space, tab, carriage return and line feed, as JSON allows. */
    private void ws() {
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c != ' ' && c != '\t' && c != '\r' && c != '\n') return;
            i++;
        }
    }

    private Object value() {
        if (bad) return null;
        ws();
        if (i >= s.length()) return fail();
        char c = s.charAt(i);
        switch (c) {
            case '{':
            case '[':
                if (++depth > MAX_DEPTH) return fail();
                Object v = c == '{' ? object() : array();
                depth--;
                return v;
            case '"': return string();
            case 't': return word("true", Boolean.TRUE);
            case 'f': return word("false", Boolean.FALSE);
            case 'n': return word("null", null);
            default: return c == '-' || (c >= '0' && c <= '9') ? number() : fail();
        }
    }

    private Object fail() {
        bad = true;
        return null;
    }

    private Object word(String want, Object value) {
        if (!s.startsWith(want, i)) return fail();
        i += want.length();
        return value;
    }

    private Object object() {
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        i++;
        ws();
        if (i < s.length() && s.charAt(i) == '}') {
            i++;
            return out;
        }
        for (;;) {
            ws();
            if (i >= s.length() || s.charAt(i) != '"') return fail();
            String key = string();
            if (bad) return out;
            ws();
            if (i >= s.length() || s.charAt(i) != ':') return fail();
            i++;
            ws();
            Object v = value();
            if (bad) return out;
            out.put(key, v);
            ws();
            if (i >= s.length()) return fail();
            char c = s.charAt(i++);
            if (c == '}') return out;
            if (c != ',') return fail();
        }
    }

    private Object array() {
        List<Object> out = new ArrayList<Object>();
        i++;
        ws();
        if (i < s.length() && s.charAt(i) == ']') {
            i++;
            return out;
        }
        for (;;) {
            Object v = value();
            if (bad) return out;
            out.add(v);
            ws();
            if (i >= s.length()) return fail();
            char c = s.charAt(i++);
            if (c == ']') return out;
            if (c != ',') return fail();
        }
    }

    /** A JSON string. On a damaged string the flag is set and an empty string is returned, which the caller never
     *  reads: it checks the flag first. */
    private String string() {
        StringBuilder b = new StringBuilder();
        i++;
        for (;;) {
            if (i >= s.length()) return broken();
            char c = s.charAt(i++);
            if (c == '"') return b.toString();
            if (c != '\\') {
                b.append(c);
                continue;
            }
            if (i >= s.length()) return broken();
            char e = s.charAt(i++);
            switch (e) {
                case '"': b.append('"'); break;
                case '\\': b.append('\\'); break;
                case '/': b.append('/'); break;
                case 'b': b.append('\b'); break;
                case 'f': b.append('\f'); break;
                case 'n': b.append('\n'); break;
                case 'r': b.append('\r'); break;
                case 't': b.append('\t'); break;
                case 'u':
                    if (i + 4 > s.length()) return broken();
                    String hex = s.substring(i, i + 4);
                    i += 4;
                    int code;
                    try {
                        code = Integer.parseInt(hex, 16);
                    } catch (NumberFormatException e2) {
                        return broken();
                    }
                    b.append((char) code);
                    break;
                default:
                    return broken();
            }
        }
    }

    /** Marks the text as damaged and returns an empty string. */
    private String broken() {
        bad = true;
        return "";
    }

    /** Marks the text as damaged and returns no number. */
    private Double badNumber() {
        bad = true;
        return null;
    }

    /** A JSON number: an optional minus, digits, an optional fraction and an optional exponent. */
    private Double number() {
        int start = i;
        if (i < s.length() && s.charAt(i) == '-') i++;
        int digits = 0;
        while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') {
            i++;
            digits++;
        }
        if (digits == 0) {
            i = start;
            return badNumber();
        }
        if (i < s.length() && s.charAt(i) == '.') {
            i++;
            int fraction = 0;
            while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') {
                i++;
                fraction++;
            }
            if (fraction == 0) {
                i = start;
                return badNumber();
            }
        }
        if (i < s.length() && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) {
            i++;
            if (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) i++;
            int exponent = 0;
            while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') {
                i++;
                exponent++;
            }
            if (exponent == 0) {
                i = start;
                return badNumber();
            }
        }
        try {
            return Double.valueOf(s.substring(start, i));
        } catch (NumberFormatException e) {
            i = start;
            return badNumber();
        }
    }
}