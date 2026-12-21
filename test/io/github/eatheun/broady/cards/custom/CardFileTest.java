package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

/**
 * The {@code card.json} reader: a good file, the defaults, unknown keys ignored, and every refusal the app depends
 * on. A refused file returns null so Home keeps the last working version instead of showing a broken card.
 */
public class CardFileTest {
    private static final String GOOD =
            "{\"format\": 1, \"id\": \"hello\", \"title\": \"Hello\", "
                    + "\"permissions\": [\"speed\", \"theme\"], \"internet\": [\"example.com\", \"*.example.org\"]}";

    @Test public void readsACompleteCard() {
        CardFile.Attempt a = CardFile.parseDetailed(GOOD);
        assertNull(a.error);
        assertNotNull(a.card);
        assertEquals("hello", a.card.id);
        assertEquals("Hello", a.card.title);
        assertEquals("index.html", a.card.entry);
        assertEquals(Arrays.asList("speed", "theme"), a.card.permissions);
        assertEquals(Arrays.asList("example.com", "*.example.org"), a.card.internet);
        assertTrue(a.unknownKeys.isEmpty());
    }

    @Test public void defaultsPermissionsAndInternetToEmpty() {
        CardFile c = CardFile.parse("{\"format\": 1, \"id\": \"bare\", \"title\": \"Bare\"}");
        assertNotNull(c);
        assertTrue(c.permissions.isEmpty());
        assertTrue(c.internet.isEmpty());
    }

    /** Keys the schema does not know are logged and ignored, not a refusal: files from a newer Broady still load. */
    @Test public void ignoresUnknownKeysButReportsThem() {
        CardFile.Attempt a = CardFile.parseDetailed(
                "{\"format\": 1, \"id\": \"hello\", \"title\": \"Hello\", \"futureThing\": 3, \"zz\": true}");
        assertNotNull(a.card);
        assertEquals(Arrays.asList("futureThing", "zz"), a.unknownKeys);
    }

    @Test public void rejectsDamagedJsonWithALine() {
        CardFile.Attempt a = CardFile.parseDetailed("{\n  \"format\": 1,\n  \"id\": \"hello\n}");
        assertNull(a.card);
        assertEquals("json", a.error);
        assertEquals(3, a.errorLine);
    }

    @Test public void rejectsWrongFormatAndBadIds() {
        assertEquals("format", CardFile.parseDetailed("{\"format\": 2, \"id\": \"hello\", \"title\": \"H\"}").error);
        assertEquals("format", CardFile.parseDetailed("{\"id\": \"hello\", \"title\": \"H\"}").error);
        for (String id : new String[] {"Hello", "1hello", "hello world", "hello/x", "", "a/b"}) {
            assertEquals("bad id " + id, "id",
                    CardFile.parseDetailed("{\"format\": 1, \"id\": \"" + id + "\", \"title\": \"H\"}").error);
        }
        assertEquals("title", CardFile.parseDetailed("{\"format\": 1, \"id\": \"hello\"}").error);
    }

    @Test public void rejectsAnEntryOutsideTheCardFolder() {
        for (String entry : new String[] {"../escape.html", "/abs.html", "sub/../../x.html", "script.js", ""}) {
            assertEquals("entry " + entry, "entry", CardFile.parseDetailed(
                    "{\"format\": 1, \"id\": \"hello\", \"title\": \"H\", \"entry\": \"" + entry + "\"}").error);
        }
        assertNotNull(CardFile.parse(
                "{\"format\": 1, \"id\": \"hello\", \"title\": \"H\", \"entry\": \"pages/main.html\"}"));
    }

    /** A permission the schema does not know, or one asked twice, refuses the file: the approval must be exact. */
    @Test public void rejectsUnknownOrDuplicatedPermissions() {
        assertEquals("permissions", CardFile.parseDetailed(
                "{\"format\": 1, \"id\": \"hello\", \"title\": \"H\", \"permissions\": [\"speed\", \"teleport\"]}").error);
        assertEquals("permissions", CardFile.parseDetailed(
                "{\"format\": 1, \"id\": \"hello\", \"title\": \"H\", \"permissions\": [\"speed\", \"speed\"]}").error);
        assertEquals("permissions", CardFile.parseDetailed(
                "{\"format\": 1, \"id\": \"hello\", \"title\": \"H\", \"permissions\": \"speed\"}").error);
    }

    @Test public void rejectsSitesWrittenWithASchemeOrPath() {
        for (String site : new String[] {"https://example.com", "example.com/x", "example.com:8080", "user@example.com"}) {
            assertEquals("site " + site, "internet", CardFile.parseDetailed(
                    "{\"format\": 1, \"id\": \"hello\", \"title\": \"H\", \"internet\": [\"" + site + "\"]}").error);
        }
    }

    @Test public void rejectsNonObjects() {
        assertNull(CardFile.parse("[]"));
        assertNull(CardFile.parse(null));
        assertEquals("root", CardFile.parseDetailed("[]").error);
    }

    /** Author and description are not part of the schema: like any unknown key they are ignored, whatever they hold. */
    @Test public void authorAndDescriptionAreUnknownKeys() {
        CardFile.Attempt a = CardFile.parseDetailed(
                "{\"format\": 1, \"id\": \"hello\", \"title\": \"H\", \"author\": 42, \"description\": [\"x\"]}");
        assertNotNull(a.card);
        assertEquals(Arrays.asList("author", "description"), a.unknownKeys);
    }
}
