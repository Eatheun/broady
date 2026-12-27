package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.Locale;

/** Which language Broady is in when it follows the unit. */
public class LanguageMatchTest {
    private static final String[] ALL = {"de", "es", "in", "pt-BR", "zh-CN"};

    @Test public void theLanguageOfTheUnit() {
        assertEquals("de", of("de-DE", ALL));
        assertEquals("de", of("de", ALL));
        assertEquals("in", of("id-ID", ALL));
        assertNull(of("nl-NL", ALL));
        assertNull(of("en-US", ALL));
        assertNull(of("de-DE"));
    }

    @Test public void anotherCountryIsBetterThanEnglish() {
        assertEquals("pt-BR", of("pt-PT", ALL));
        assertEquals("the own country first, wherever it stands", "pt-PT", of("pt-PT", "pt-BR", "pt-PT"));
        assertEquals("pt-BR", of("pt-BR", "pt-PT", "pt-BR"));
    }

    @Test public void traditionalChineseIsNotSimplified() {
        for (String unit : new String[] {"zh-TW", "zh-HK", "zh-MO", "zh-Hant", "zh-Hant-TW", "zh-Hant-CN"}) {
            assertNull(unit, of(unit, ALL));
        }
        for (String unit : new String[] {"zh-CN", "zh-SG", "zh", "zh-Hans", "zh-Hans-CN", "zh-Hans-HK"}) {
            assertEquals(unit, "zh-CN", of(unit, ALL));
        }
        assertEquals("zh-TW", of("zh-Hant-HK", "zh-CN", "zh-TW"));
    }

    private static String of(String unit, String... tags) {
        return LanguageMatch.of(Locale.forLanguageTag(unit), Arrays.asList(tags));
    }
}
