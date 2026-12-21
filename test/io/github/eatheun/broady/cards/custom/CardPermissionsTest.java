package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The approval prompt's text. The site list cannot hold every way a page connects, so a card that can read what the
 * driver is doing must say, before it is allowed, that it could still send that off the unit.
 */
public class CardPermissionsTest {
    private static final String WARNING = "could still send it off the unit";

    private static String prompt(String permissions, String internet) {
        CardFile card = CardFile.parse("{\"format\": 1, \"id\": \"c\", \"title\": \"My card\", \"permissions\": ["
                + permissions + "], \"internet\": [" + internet + "]}");
        return CardPermissions.approvalText(card, perm -> "<" + perm + ">", "Needs:", "Internet:", WARNING);
    }

    @Test public void aCardThatReadsDrivingDataCarriesTheWarning() {
        for (String perm : new String[] {"speed", "music", "weather", "navigation"}) {
            assertTrue(perm, prompt("\"theme\", \"" + perm + "\"", "").contains(WARNING));
        }
    }

    @Test public void aCardThatReadsNoDrivingDataHasNoWarning() {
        assertFalse(prompt("\"theme\", \"volume\", \"brightness\", \"music-control\", \"open-apps\"", "\"example.com\"")
                .contains(WARNING));
        assertFalse(prompt("", "").contains(WARNING));
    }

    @Test public void thePromptNamesTheCardWhatItNeedsAndWhereItGoes() {
        assertEquals("My card\n\nNeeds:\n- <speed>\n- <theme>\n\nInternet:\n- example.com\n\n" + WARNING + "\n",
                prompt("\"speed\", \"theme\"", "\"example.com\""));
        assertEquals("My card\n\n", prompt("", ""));
    }
}
