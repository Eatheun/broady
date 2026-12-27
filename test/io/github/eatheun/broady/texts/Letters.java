package io.github.eatheun.broady.texts;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How wide a text is, by the advance widths of the fonts Android draws it with. Roboto has the letters of every language
 * in Latin or Cyrillic script, Vietnamese too: roboto.txt, beside this class. Kerning is left out; in Roboto it only
 * narrows text. A letter without a width here fails the test that asks for it: it never counts as nothing.
 *
 * <p>Chinese and Japanese are in Noto Sans CJK (SIL Open Font License 1.1), whose Han letters, kana, punctuation and
 * full-width forms are all one em wide, so {@link #oneEm} is all their widths.
 *
 * <p>Tamil is in Noto Sans Tamil UI. Its letters join and change places, so a sum over the letters of a text is wrong:
 * tamil.txt, beside this class, has the widths of whole syllables, as Android draws them.
 */
public final class Letters {
    /**
     * The weights of {@code Words.regular}, {@code Words.medium} and {@code Words.bold}, in the order of roboto.txt.
     */
    public static final int REGULAR = 0, MEDIUM = 1, BOLD = 2;
    private static final float UPEM = 2048;
    /** The height of a line of size 1: Roboto's ascender 1900 and descender -500, 2048 units to the em. */
    public static final float LINE = (1900 + 500) / UPEM;
    /** The same in Noto Sans CJK, by the font's own metrics: ascender 1160 and descender -288, 1000 to the em. */
    public static final float TALL = 1.448f;
    /** The same in Noto Sans Tamil UI: ascender 1069 and descender -293, 1000 to the em. */
    private static final float TAMIL_LINE = 1.362f;
    /** What may not begin a line in Chinese and Japanese text, and what may not end one. */
    private static final String NOT_LAST = "（「『【〈《〔(“‘";
    private static final String NOT_FIRST = "、。，．・：；？！ー）」』】〉》〕…％%ぁぃぅぇぉっゃゅょァィゥェォッャュョ,.:;?!)”’";
    private static final Map<Integer, int[]> ROBOTO = roboto();
    /** The syllables of Tamil, and the signs that are in its font when they stand after one. */
    private static final Map<String, int[]> TAMIL = tamil();
    /** The most chars a syllable has: two letters that are drawn as one, and a vowel sign. */
    private static final int SYLLABLE = 4;

    private Letters() { }

    private static Map<Integer, int[]> roboto() {
        Map<Integer, int[]> out = new HashMap<Integer, int[]>();
        for (String[] parts : lines("roboto.txt")) {
            for (int i = 1; i < parts.length; i++) {
                if (!parts[i].equals("-")) out.put(Integer.parseInt(parts[0], 16) + i - 1, widths(parts[i]));
            }
        }
        return out;
    }

    private static Map<String, int[]> tamil() {
        Map<String, int[]> out = new HashMap<String, int[]>();
        for (String[] parts : lines("tamil.txt")) {
            for (int i = 0; i < parts.length; i += 2) out.put(parts[i], widths(parts[i + 1]));
        }
        return out;
    }

    /** The lines of a file of widths beside this class, without its comments, each split at its spaces. */
    private static List<String[]> lines(String file) {
        List<String[]> out = new ArrayList<String[]>();
        try {
            for (String line : Files.readAllLines(Paths.get("test/io/github/eatheun/broady/texts/" + file),
                    StandardCharsets.UTF_8)) {
                if (!line.startsWith("#")) out.add(line.split(" "));
            }
        } catch (java.io.IOException e) {
            throw new AssertionError("run from the project folder: " + e);
        }
        return out;
    }

    /** The three widths of one letter or syllable. */
    private static int[] widths(String three) {
        String[] w = three.split(",");
        return new int[] {Integer.parseInt(w[0]), Integer.parseInt(w[1]), Integer.parseInt(w[2])};
    }

    /** The width of one line of text at this size, in the same units. */
    public static float width(String text, int weight, float size) {
        float em = 0;
        boolean tamil = false;
        for (int i = 0; i < text.length(); ) {
            String syllable = syllable(text, i, tamil);
            tamil = syllable != null;
            if (tamil) {
                em += TAMIL.get(syllable)[weight] / UPEM;
                i += syllable.length();
                continue;
            }
            int letter = text.codePointAt(i);
            int[] w = ROBOTO.get(letter);
            if (w == null && !oneEm(letter)) {
                fail(String.format("no width for '%c' (U+%04X %s) in \"%s\"; see Letters, roboto.txt and tamil.txt", letter,
                        letter, Character.getName(letter), text));
            }
            em += w == null ? 1 : w[weight] / UPEM;
            i += Character.charCount(letter);
        }
        return em * size;
    }

    /**
     * The longest syllable of {@link #TAMIL} at a place in a text, or null. A sign, such as a full stop, is one only
     * {@code after} another. A vowel sign without its consonant is none, so a syllable without a width is never left out.
     */
    private static String syllable(String text, int at, boolean after) {
        if (!after && !tamil(text.charAt(at))) return null;
        for (int end = Math.min(text.length(), at + SYLLABLE); end > at; end--) {
            String s = text.substring(at, end);
            if (TAMIL.containsKey(s)) return s;
        }
        return null;
    }

    private static boolean tamil(int c) {
        return c >= 0x0B80 && c <= 0x0BFF;
    }

    /** The letters Noto Sans CJK has one em wide. */
    static boolean oneEm(int c) {
        return c >= 0x3000 && c <= 0x30FF && !(c >= 0x302A && c <= 0x302F) && c != 0x3040 && c != 0x3097 && c != 0x3098
                && c != 0x3099 && c != 0x309A || c >= 0x3400 && c <= 0x4DB5 || c >= 0x4E00 && c <= 0x9FEF
                || c >= 0xFF01 && c <= 0xFF5E;
    }

    /** The height of a line of this text at size 1: that of the tallest font in it. */
    public static float line(String text) {
        return text.codePoints().anyMatch(Letters::oneEm) ? TALL
                : text.codePoints().anyMatch(Letters::tamil) ? TAMIL_LINE : LINE;
    }

    /**
     * The lines a text breaks into at spaces, between Chinese or Japanese letters and at its own line breaks, with as
     * much on each as fits; null when a word is wider than the room.
     */
    public static List<String> wrap(String text, int weight, float size, float room) {
        List<String> lines = new ArrayList<String>();
        for (String part : text.split("\n")) {
            String line = "";
            for (String word : words(part)) {
                if (width(word.trim(), weight, size) > room) return null;
                if (!line.isEmpty() && width((line + word).trim(), weight, size) > room) {
                    lines.add(line.trim());
                    line = "";
                }
                line += word;
            }
            lines.add(line.trim());
        }
        return lines;
    }

    /** The pieces a line may be broken between, each with the space after it. */
    private static List<String> words(String text) {
        List<String> out = new ArrayList<String>();
        int from = 0;
        for (int i = 1; i < text.length(); i++) {
            char before = text.charAt(i - 1), after = text.charAt(i);
            boolean cjk = (oneEm(before) || oneEm(after)) && after != ' ' && NOT_FIRST.indexOf(after) < 0
                    && NOT_LAST.indexOf(before) < 0;
            if (before != ' ' && !cjk) continue;
            out.add(text.substring(from, i));
            from = i;
        }
        out.add(text.substring(from));
        assertTrue("nothing is lost", String.join("", out).equals(text));
        return out;
    }
}
