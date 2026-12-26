package io.github.eatheun.broady.core;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a language file, {@code languages/<language>.properties} in the repository: a line for each text, its name, an
 * equals sign and the text. Pure, with no Android, so it is tested without a device; {@link Texts} shows what it reads.
 */
final class LanguageFile {
    /** A % and what follows it. ci/check_strings.py has the same rule, so a file that passes there is shown whole. */
    private static final Pattern PLACE = Pattern.compile("(?s)%[0-9$]*.?");

    private LanguageFile() { }

    /**
     * The file's text for each of {@code names}, or null where the one in {@code english} is to be shown: the file has
     * none, or one with other placeholders, which could not be filled in. Null for a file that cannot be read.
     */
    static String[] read(byte[] file, String[] names, String[] english) {
        Properties lines = new Properties();
        try {
            lines.load(new StringReader(new String(file, StandardCharsets.UTF_8)));
        } catch (IOException | IllegalArgumentException e) {
            return null;
        }
        String[] texts = new String[names.length];
        for (int i = 0; i < names.length; i++) {
            String s = lines.getProperty(names[i], "");
            if (!s.isEmpty() && places(s).equals(places(english[i]))) texts[i] = s;
        }
        return texts;
    }

    private static List<String> places(String s) {
        List<String> all = new ArrayList<>();
        for (Matcher m = PLACE.matcher(s); m.find(); ) all.add(m.group());
        Collections.sort(all);
        return all;
    }
}
