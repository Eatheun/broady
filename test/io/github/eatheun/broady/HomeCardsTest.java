package io.github.eatheun.broady;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Test;

import io.github.eatheun.broady.cards.custom.CardStore;
import io.github.eatheun.broady.ui.LayoutFile;

/** Which check of custom cards counts, whether Home waits for one, and which cards a layout needs checked. */
public class HomeCardsTest {
    private final HomeCards cards = new HomeCards();

    @Test public void homeWaitsFromTheFirstCheckAskedForUntilTheWaitEnds() {
        assertFalse(cards.waiting);
        cards.ask();
        assertTrue(cards.waiting);
        cards.ask();
        assertTrue(cards.waiting);
        cards.end();
        assertFalse(cards.waiting);
    }

    @Test public void onlyTheNewestCheckAskedForCounts() {
        int older = cards.ask();
        assertEquals(older, cards.mark);
        int newer = cards.ask();
        assertNotEquals(older, cards.mark);
        assertEquals(newer, cards.mark);
    }

    @Test public void aCheckNoLongerCountsOnceTheWaitEnded() {
        int ended = cards.ask();
        cards.end();
        assertNotEquals(ended, cards.mark);
        int next = cards.ask();
        assertNotEquals(ended, cards.mark);
        assertEquals(next, cards.mark);
    }

    @Test public void aCheckHomeDoesNotWaitForCountsUntilOneIsAskedForOrTheWaitEnds() {
        int unasked = cards.mark;
        cards.end();
        assertNotEquals(unasked, cards.mark);
        unasked = cards.mark;
        cards.ask();
        assertNotEquals(unasked, cards.mark);
    }

    private static LayoutFile layout(String... ids) {
        String all = Stream.of(ids).map(id -> "{\"id\": \"" + id + "\", \"x\": 0, \"y\": 0, \"w\": 300, \"h\": 200}")
                .collect(Collectors.joining(", "));
        LayoutFile f = LayoutFile.parse("{\"format\": 1, \"default\": [" + all + "]}", 1280, 720, LayoutFile.CARDS);
        assertEquals(ids.length, f.cards().size());
        return f;
    }

    @Test public void aLayoutWithoutCustomCardsWaitsForNoCheck() {
        assertTrue(HomeCards.covers(null, null));
        assertTrue(HomeCards.covers(layout("map", "shortcuts"), null));
        assertEquals(Collections.<String>emptyList(), HomeCards.named(layout("map", "shortcuts")));
    }

    @Test public void homeWaitsUntilEveryCustomCardItNamesWasChecked() {
        // Only format 2 may name a card twice.
        String home = Stream.of("hello", "clock", "hello").map(id -> "{\"card\": \"custom:" + id + "\", \"col\": COL, "
                + "\"row\": 1, \"cols\": 1, \"rows\": 1}").collect(Collectors.joining(", "));
        for (int col = 1; col <= 3; col++) home = home.replaceFirst("COL", "" + col);
        LayoutFile f = LayoutFile.parse("{\"format\": 2, \"shell\": {\"edge\": \"top\", \"items\": [\"home\", \"apps\", "
                + "\"settings\"]}, \"home\": [" + home + "]}", 1280, 720, LayoutFile.CARDS);
        assertEquals(Arrays.asList("hello", "clock"), HomeCards.named(f));
        assertFalse(HomeCards.covers(f, null));
        Map<String, CardStore.Loaded> found = new HashMap<>();
        found.put("hello", null);
        assertFalse(HomeCards.covers(f, found));
        // A card that is missing or broken was checked all the same: Home leaves it out and does not wait for it.
        found.put("clock", null);
        assertTrue(HomeCards.covers(f, found));
    }
}
