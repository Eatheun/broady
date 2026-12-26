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
 * full-width forms are all one em wide, so {@link #oneEm} is all their widths. Tamil has no widths yet. Its letters join
 * and change places, so a sum over the letters of a text is wrong: it needs widths of whole syllables as Noto Sans Tamil
 * UI (SIL Open Font License 1.1) shapes them, and {@link #width} is the place to ask for them.
 */
public final class Letters {
    /** The weights of {@code Ui.regular}, {@code Ui.medium} and {@code Ui.bold}, in the order of roboto.txt. */
    public static final int REGULAR = 0, MEDIUM = 1, BOLD = 2;
    private static final float UPEM = 2048;
    /** The height of a line of size 1: Roboto's ascender 1900 and descender -500, 2048 units to the em. */
    public static final float LINE = (1900 + 500) / UPEM;
    /** The same in Noto Sans CJK, by the font's own metrics: ascender 1160 and descender -288, 1000 to the em. */
    public static final float TALL = 1.448f;
    /** What may not begin a line in Chinese and Japanese text, and what may not end one. */
    private static final String NOT_LAST = "（「『【〈《〔(“‘";
    private static final String NOT_FIRST = "、。，．・：；？！ー）」』】〉》〕…％%ぁぃぅぇぉっゃゅょァィゥェォッャュョ,.:;?!)”’";
    private static final Map<Integer, int[]> ROBOTO = roboto();

    private Letters() { }

    private static Map<Integer, int[]> roboto() {
        Map<Integer, int[]> out = new HashMap<Integer, int[]>();
        try {
            for (String line : Files.readAllLines(Paths.get("test/io/github/eatheun/broady/texts/roboto.txt"),
                    StandardCharsets.UTF_8)) {
                if (line.startsWith("#")) continue;
                String[] parts = line.split(" ");
                for (int i = 1; i < parts.length; i++) {
                    if (parts[i].equals("-")) continue;
                    String[] w = parts[i].split(",");
                    out.put(Integer.parseInt(parts[0], 16) + i - 1,
                            new int[] {Integer.parseInt(w[0]), Integer.parseInt(w[1]), Integer.parseInt(w[2])});
                }
            }
        } catch (java.io.IOException e) {
            throw new AssertionError("run from the project folder: " + e);
        }
        return out;
    }

    /** The width of one line of text at this size, in the same units. */
    public static float width(String text, int weight, float size) {
        float em = 0;
        for (int letter : text.codePoints().toArray()) {
            int[] w = ROBOTO.get(letter);
            if (w == null && !oneEm(letter)) {
                fail(String.format("no width for '%c' (U+%04X %s) in \"%s\"; see Letters and roboto.txt", letter, letter,
                        Character.getName(letter), text));
            }
            em += w == null ? 1 : w[weight] / UPEM;
        }
        return em * size;
    }

    /** The letters Noto Sans CJK has one em wide. */
    static boolean oneEm(int c) {
        return c >= 0x3000 && c <= 0x30FF && !(c >= 0x302A && c <= 0x302F) && c != 0x3040 && c != 0x3097 && c != 0x3098
                && c != 0x3099 && c != 0x309A || c >= 0x3400 && c <= 0x4DB5 || c >= 0x4E00 && c <= 0x9FEF
                || c >= 0xFF01 && c <= 0xFF5E;
    }

    /** The height of a line of this text at size 1: that of the tallest font in it. */
    public static float line(String text) {
        return text.codePoints().anyMatch(Letters::oneEm) ? TALL : LINE;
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
