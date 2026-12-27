package io.github.eatheun.broady.core;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A language whose letters a unit does not have is not offered there. */
public class LanguageLettersTest {
    @Test public void eachLetterOfTheNameCounts() {
        String name = "Português (Brasil)";
        assertTrue(LanguageLetters.all("xx", name, c -> true));
        for (String missing : new String[] {"P", "ê", "(", "l"}) {
            assertFalse(missing, LanguageLetters.all("xx", name, c -> !c.equals(missing)));
        }
        assertTrue("the space is no letter", LanguageLetters.all("xx", name, c -> !c.equals(" ")));
    }

    @Test public void aFontWithOnlyTheNameIsNotEnough() {
        assertFalse(LanguageLetters.all("ja", "日本語", "日本語"::contains));
        assertTrue("another language is not asked for them", LanguageLetters.all("xx", "日本語", "日本語"::contains));
    }

    @Test public void aLetterCanBeAsLongAsTwo() {
        List<String> asked = new ArrayList<>();
        LanguageLetters.all("xx", "a\uD83D\uDE00", c -> asked.add(c));
        assertTrue(asked.toString(), asked.size() == 2 && asked.get(1).equals("\uD83D\uDE00"));
    }

    /** Asking for a letter that no text has could only leave a language out for nothing. */
    @Test public void eachRareLetterIsInTheTexts() throws Exception {
        for (Map.Entry<String, String> e : LanguageLetters.RARE.entrySet()) {
            File file = new File("languages/" + e.getKey() + ".properties");
            String texts = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            e.getValue().codePoints().forEach(c -> assertTrue(e.getKey() + " has no " + new String(Character.toChars(c)),
                    texts.indexOf(c) >= 0));
        }
    }
}
