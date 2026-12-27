package io.github.eatheun.broady.core;

import java.util.Arrays;
import java.util.Locale;

/** Which of several languages a unit gets that Broady follows. Pure, with no Android, so it is tested without a device. */
final class LanguageMatch {
    private LanguageMatch() { }

    /**
     * The tag in {@code tags} for a unit set to {@code unit}: the one of its country, else any of its language in the same
     * script, or null when there is none.
     */
    static String of(Locale unit, Iterable<String> tags) {
        String other = null;
        for (String tag : tags) {
            Locale l = Locale.forLanguageTag(tag);
            if (!l.getLanguage().equals(unit.getLanguage()) || !script(l).equals(script(unit))) continue;
            if (l.getCountry().equals(unit.getCountry())) return tag;
            if (other == null) other = tag;
        }
        return other;
    }

    /** Who reads traditional Chinese is not given the simplified one, and a unit may name only the country. */
    private static String script(Locale l) {
        if (!l.getScript().isEmpty() || !l.getLanguage().equals("zh")) return l.getScript();
        return Arrays.asList("TW", "HK", "MO").contains(l.getCountry()) ? "Hant" : "Hans";
    }
}
