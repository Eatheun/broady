package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Finding an app by a word of its label. */
public class LabelWordsTest {
    @Test public void wordsAreLowerCaseWithASpaceAroundEach() {
        assertEquals(" fm radio 2 ", LabelWords.of("FM-Radio  (2"));
        assertEquals(" \u043c\u0443\u0437\u044b\u043a\u0430 ", LabelWords.of("\u041c\u0423\u0417\u042b\u041a\u0410"));
    }

    @Test public void aLongWordCountsInsideAnother() {
        assertTrue(LabelWords.has(LabelWords.of("MyPhone"), "phone"));
        assertFalse(LabelWords.has(LabelWords.of("Photos"), "phone"));
    }

    @Test public void aShortWordMustStandAlone() {
        assertTrue(LabelWords.has(LabelWords.of("BT-Music"), "bt"));
        assertTrue(LabelWords.has(LabelWords.of("Car FM"), "fm"));
        assertFalse(LabelWords.has(LabelWords.of("Subtitles"), "bt"));
    }

    @Test public void searchLeavesOutAccentsAndCase() {
        assertEquals("cafe ebene", LabelWords.plain("Caf\u00e9 \u00c9b\u00e8ne"));
        assertEquals("istanbul kart", LabelWords.plain("\u0130stanbul Kart"));
        assertEquals("viet", LabelWords.plain("Vi\u1ec7t"));
    }

    /** A vowel sign is no accent: without it another word would match. */
    @Test public void searchKeepsVowelSigns() {
        assertEquals("\u0915\u093f", LabelWords.plain("\u0915\u093f"));
    }
}
