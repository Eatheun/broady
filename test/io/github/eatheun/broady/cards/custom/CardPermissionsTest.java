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
    private static CardFile card(String permissions, String internet) {
        return CardFile.parse("{\"format\": 1, \"id\": \"c\", \"title\": \"My card\", \"permissions\": ["
                + permissions + "], \"internet\": [" + internet + "]}");
    }

    private static String prompt(String permissions, String internet) {
        return CardPermissions.approvalText(card(permissions, internet), perm -> "<" + perm + ">", "Needs:", "Internet:");
    }

    @Test public void aCardThatReadsDrivingDataCarriesTheWarning() {
        for (String perm : new String[] {"speed", "music", "weather", "navigation"}) {
            assertTrue(perm, CardPermissions.readsDrivingData(card("\"theme\", \"" + perm + "\"", "").permissions));
        }
    }

    @Test public void aCardThatReadsNoDrivingDataHasNoWarning() {
        assertFalse(CardPermissions.readsDrivingData(
                card("\"theme\", \"volume\", \"brightness\", \"music-control\", \"open-apps\"", "\"example.com\"").permissions));
        assertFalse(CardPermissions.readsDrivingData(card("", "").permissions));
    }

    @Test public void thePromptNamesTheCardWhatItNeedsAndWhereItGoes() {
        assertEquals("My card\n\nNeeds:\n- <speed>\n- <theme>\n\nInternet:\n- example.com\n",
                prompt("\"speed\", \"theme\"", "\"example.com\""));
        assertEquals("My card\n\n", prompt("", ""));
    }
}
