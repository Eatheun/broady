package io.github.eatheun.broady.texts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Numbers out of the layout code. The rooms the screens give their texts, and the sizes of the texts, are worked out here
 * by the very expressions in the source of the app, so that the test of the texts needs no copy of them that can fall
 * behind. An expression is found by the words in front of it, with every run of spaces and line breaks as one space and
 * without comments.
 *
 * <p>This reads the source and does not run it, so it says what a layout asks for, not what is drawn. Words that are
 * gone from the source, or in it twice, fail the test that asks, so a change that only writes the layout in another way
 * can fail it too: look at the test beside the layout then, and correct the words.
 */
public final class LayoutCode {
    private static final Map<String, String> SOURCES = new HashMap<String, String>();
    /** Where words and names were found, by class: every language asks for the same ones. */
    private static final Map<String, Integer> FOUND = new HashMap<String, Integer>();

    private final String name, source;
    /** What a test says of the names in the source it cannot look up, such as the arguments of a constructor. */
    private final Map<String, Float> given;

    private LayoutCode(String name, String source, Map<String, Float> given) {
        this.name = name;
        this.source = source;
        this.given = given;
    }

    /** The source of the class with this name. */
    public static LayoutCode of(String name) {
        if (SOURCES.isEmpty()) {
            read(new File("src"));
            read(new File("kit/src"));
        }
        assertTrue("there is no " + name + ".java under src or kit/src", SOURCES.containsKey(name));
        return in(name, SOURCES.get(name));
    }

    /** A class with this name and this source, which is in one line and has no comments. */
    static LayoutCode in(String name, String source) {
        return new LayoutCode(name, source, new HashMap<String, Float>());
    }

    /** The same source where {@code what}, a name or a piece of code that ends like one or with ), is {@code value}. */
    public LayoutCode with(String what, float value) {
        Map<String, Float> more = new HashMap<String, Float>(given);
        more.put(what, value);
        return new LayoutCode(name, source, more);
    }

    LayoutCode with(String what, boolean value) {
        return with(what, value ? 1 : 0);
    }

    private static void read(File dir) {
        File[] files = dir.listFiles();
        assertTrue("run from the project folder", files != null);
        for (File f : files) {
            if (f.isDirectory()) {
                read(f);
            } else if (f.getName().endsWith(".java")) {
                try {
                    String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
                    // A string keeps what looks like a comment in it.
                    Matcher m = Pattern.compile("(\"(?:\\\\.|[^\"\\\\\n])*\"|'(?:\\\\.|[^'\\\\])')|//[^\n]*|/\\*(?s:.*?)\\*/")
                            .matcher(text);
                    StringBuffer b = new StringBuffer();
                    while (m.find()) m.appendReplacement(b, m.group(1) != null ? Matcher.quoteReplacement(m.group(1)) : " ");
                    SOURCES.put(f.getName().replace(".java", ""), m.appendTail(b).toString().replaceAll("\\s+", " "));
                } catch (java.io.IOException e) {
                    throw new AssertionError(e);
                }
            }
        }
    }

    /** Where the source goes on after these words, which are in it once. */
    private int after(String words) {
        Integer found = FOUND.get(name + " " + words);
        if (found != null) return found;
        int at = source.indexOf(words);
        assertTrue(name + ".java no longer has: " + words, at >= 0);
        assertTrue(name + ".java has this more than once: " + words, source.indexOf(words, at + 1) < 0);
        FOUND.put(name + " " + words, at + words.length());
        return at + words.length();
    }

    /** Fails when these words are not in the source once. */
    void has(String words) {
        after(words);
    }

    /** The value of the expression after these words. */
    float value(String words) {
        return eval(until(source, after(words)));
    }

    /** The value of a name of the source: one given, or else what the source sets it to in its only assignment. */
    float name(String variable) {
        return eval(variable);
    }

    /** The arguments that follow these words, up to the end of the call they are in. */
    public List<String> args(String words) {
        return split(source, after(words));
    }

    /** The arguments of the call that has the one {@code words} ends in as an argument, after that one. */
    List<String> argsAfter(String words) {
        int at = after(words);
        for (String arg : split(source, at)) at += arg.length() + 2;
        // Past the ) of the inner call, which the last argument has instead of a comma and a space.
        at--;
        assertTrue(name + ".java: nothing follows the call at " + words, source.startsWith(", ", at));
        return split(source, at + 2);
    }

    /** The arguments from here to the ) or ; that ends them, without the spaces around them. */
    private static List<String> split(String s, int from) {
        List<String> out = new ArrayList<String>();
        while (true) {
            String arg = until(s, from);
            out.add(arg);
            from += arg.length();
            if (from >= s.length() || s.charAt(from) != ',') return out;
            from += 2;
        }
    }

    /** The code from here to the comma, semicolon or bracket that ends it. */
    private static String until(String s, int from) {
        int depth = 0;
        for (int i = from; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') {
                for (i++; s.charAt(i) != '"'; i++) if (s.charAt(i) == '\\') i++;
            } else if ("([{".indexOf(c) >= 0) {
                depth++;
            } else if (depth == 0 && ",;)]}".indexOf(c) >= 0) {
                return s.substring(from, i);
            } else if (")]}".indexOf(c) >= 0) {
                depth--;
            }
        }
        return s.substring(from);
    }

    /** The value of an expression with the names of this source; true is 1 and false is 0. */
    public float eval(String code) {
        Reader r = new Reader(code);
        float v = r.choice();
        assertEquals(name + ".java: this cannot be worked out here: " + code, code.length(), r.at);
        return v;
    }

    private float lookUp(String variable) {
        int dot = variable.lastIndexOf('.');
        if (dot >= 0) {
            String in = variable.substring(variable.lastIndexOf('.', dot - 1) + 1, dot);
            return of(in).name(variable.substring(dot + 1));
        }
        Integer at = FOUND.get(name + "." + variable);
        if (at == null) {
            Matcher m = Pattern.compile("(?<![\\w.])" + variable + " = ").matcher(source);
            assertTrue(name + ".java does not say what " + variable + " is; say it with with()", m.find());
            at = m.end();
            assertTrue(name + ".java sets " + variable + " more than once; say it with with()", !m.find());
            FOUND.put(name + "." + variable, at);
        }
        return eval(until(source, at));
    }

    /** The value a method of one line returns, or one of Math. */
    private float call(String method, List<Float> args) {
        if (method.equals("Math.max")) return Math.max(args.get(0), args.get(1));
        if (method.equals("Math.min")) return Math.min(args.get(0), args.get(1));
        int dot = method.lastIndexOf('.');
        LayoutCode in = dot < 0 ? in(name, source) : of(method.substring(0, dot));
        Matcher m = Pattern.compile("static float " + method.substring(dot + 1) + "\\(([^)]*)\\) \\{ return ([^;]+); \\}")
                .matcher(in.source);
        assertTrue(in.name + ".java has no method of one line " + method, m.find());
        String[] names = m.group(1).isEmpty() ? new String[0] : m.group(1).split(", ");
        assertEquals(method, names.length, args.size());
        // What is said of this class holds in its own methods, and what is said of another, such as Stage.screenW, in all.
        for (String known : given.keySet()) {
            if (dot < 0 || known.indexOf('.') > 0) in = in.with(known, given.get(known));
        }
        for (int i = 0; i < names.length; i++) in = in.with(names[i].substring(names[i].indexOf(' ') + 1), args.get(i));
        return in.eval(m.group(2));
    }

    private static final Pattern PART = Pattern.compile("(\\d+(?:\\.\\d+)?)f?|[A-Za-z_][\\w.]*");

    /** Works out an expression of numbers, names, calls, + - * /, comparisons, &amp;&amp;, ||, ! and ?:. */
    private final class Reader {
        private final String code;
        private int at;

        Reader(String code) {
            this.code = code;
        }

        private boolean take(String s) {
            if (!code.startsWith(s, at)) return false;
            at += s.length();
            return true;
        }

        float choice() {
            float v = or();
            if (!take(" ? ")) return v;
            // Both sides are read, but only the one that counts has to have a value.
            int from = at;
            String yes = side(" : "), no = side(null);
            assertTrue(name + ".java: this cannot be worked out here: " + code.substring(from), no != null);
            return eval(v != 0 ? yes : no);
        }

        /** The code up to these words at this depth, past inner choices; to the end of what is open without them. */
        private String side(String end) {
            int from = at, depth = 0, open = 0;
            for (; at < code.length(); at++) {
                char c = code.charAt(at);
                if (c == '(') depth++;
                if (c == ')' && depth-- == 0) break;
                if (depth > 0 || c != ' ') continue;
                if (code.startsWith(" ? ", at)) open++;
                if (code.startsWith(" : ", at) && open-- == 0 && end != null) {
                    at += end.length();
                    return code.substring(from, at - end.length());
                }
            }
            return end == null ? code.substring(from, at) : null;
        }

        private float or() {
            float v = and();
            while (take(" || ")) v = and() != 0 | v != 0 ? 1 : 0;
            return v;
        }

        private float and() {
            float v = compared();
            while (take(" && ")) v = compared() != 0 & v != 0 ? 1 : 0;
            return v;
        }

        private float compared() {
            float v = sum();
            if (take(" >= ")) return v >= sum() ? 1 : 0;
            if (take(" <= ")) return v <= sum() ? 1 : 0;
            if (take(" > ")) return v > sum() ? 1 : 0;
            if (take(" < ")) return v < sum() ? 1 : 0;
            if (take(" == ")) return v == sum() ? 1 : 0;
            if (take(" != ")) return v != sum() ? 1 : 0;
            return v;
        }

        private float sum() {
            float v = product();
            while (true) {
                if (take(" + ")) v += product();
                else if (take(" - ")) v -= product();
                else return v;
            }
        }

        private float product() {
            float v = one();
            while (true) {
                if (take(" * ")) v *= one();
                else if (take(" / ")) v /= one();
                else return v;
            }
        }

        private float one() {
            if (take("!")) return one() == 0 ? 1 : 0;
            if (take("-")) return -one();
            // What the test says comes first: the longest piece of code it gives a value.
            String known = null;
            for (String s : given.keySet()) {
                int end = at + s.length();
                boolean whole = code.startsWith(s, at) && (s.endsWith(")") || end == code.length()
                        || !Character.isJavaIdentifierPart(code.charAt(end)) && "(.".indexOf(code.charAt(end)) < 0);
                if (whole && (known == null || s.length() > known.length())) known = s;
            }
            if (known != null) {
                take(known);
                return given.get(known);
            }
            if (take("(")) {
                float v = choice();
                assertTrue(name + ".java: this cannot be worked out here: " + code, take(")"));
                return v;
            }
            Matcher m = PART.matcher(code);
            assertTrue(name + ".java: this cannot be worked out here: " + code, m.find(at) && m.start() == at);
            at = m.end();
            if (m.group(1) != null) return Float.parseFloat(m.group(1));
            if (!take("(")) return m.group().equals("true") ? 1 : m.group().equals("false") ? 0 : lookUp(m.group());
            List<Float> args = new ArrayList<Float>();
            while (!take(")")) {
                args.add(choice());
                take(", ");
            }
            return call(m.group(), args);
        }
    }
}
