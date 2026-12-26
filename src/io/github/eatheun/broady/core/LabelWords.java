package io.github.eatheun.broady.core;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Finding an app by a word of its label, or by what is typed in search. Pure rules with no Android so they can be tested. */
final class LabelWords {
    private static final Pattern ACCENTS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    /** Letters that Unicode does not split into a letter and an accent, and the letter each is typed as. */
    private static final String WHOLE = "\u0111\u0142\u00f8\u0131\u0127\u0167", TYPED = "dloiht";

    private LabelWords() { }

    /** The label's words in lower case with a space around each: a sign or a space ends a word. */
    static String of(String label) {
        return " " + label.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ") + " ";
    }

    /** A label, or what is typed to find it, in lower case and without accents, so "cafe" finds "Café". */
    static String plain(String text) {
        String s = ACCENTS.matcher(Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)).replaceAll("");
        for (int i = 0; i < WHOLE.length(); i++) s = s.replace(WHOLE.charAt(i), TYPED.charAt(i));
        return s;
    }

    /** These words hold {@code word}: a short one, up to three letters, must stand alone. */
    static boolean has(String words, String word) {
        return words.contains(word.length() > 3 ? word : " " + word + " ");
    }
}
