package io.github.eatheun.broady.core;

import java.util.Locale;

/** Finding an app by a word of its label. Pure rules with no Android so they can be tested. */
final class LabelWords {
    private LabelWords() { }

    /** The label's words in lower case with a space around each: a sign or a space ends a word. */
    static String of(String label) {
        return " " + label.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ") + " ";
    }

    /** These words hold {@code word}: a short one, up to three letters, must stand alone. */
    static boolean has(String words, String word) {
        return words.contains(word.length() > 3 ? word : " " + word + " ");
    }
}
