package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Locale;

import org.junit.Test;

/**
 * The {@code card.json} reader: a good file, the defaults, unknown keys ignored, and every refusal the app depends
 * on. A refused file returns null so Home keeps the last working version instead of showing a broken card.
 */
public class CardFileTest {
    private static final String GOOD =
            "{\"format\": 1, \"id\": \"hello\", \"title\": \"Hello\", "
                    + "\"permissions\": [\"speed\", \"theme\"], \"internet\": [\"example.com\", \"api.example.org\"]}";

    @Test public void readsACompleteCard() {
        CardFile.Attempt a = CardFile.parseDetailed(GOOD);
        assertNull(a.error);
        assertNotNull(a.card);
        assertEquals("hello", a.card.id);
        assertEquals("Hello", a.card.title);
        assertEquals(Arrays.asList("speed", "theme"), a.card.permissions);
        assertEquals(Arrays.asList("example.com", "api.example.org"), a.card.internet);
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

    /** A card always starts from its index.html: an {@code entry} key is not part of the schema, so it is ignored. */
    @Test public void entryIsAnUnknownKey() {
        CardFile.Attempt a = CardFile.parseDetailed(
                "{\"format\": 1, \"id\": \"hello\", \"title\": \"H\", \"entry\": \"../escape.html\"}");
        assertNotNull(a.card);
        assertEquals(Arrays.asList("entry"), a.unknownKeys);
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

    @Test public void rejectsSitesWrittenWithASchemeOrPathOrWildcard() {
        for (String site : new String[] {"https://example.com", "example.com/x", "example.com:8080", "user@example.com",
                "*.example.org", "*"}) {
            assertEquals("site " + site, "internet", CardFile.parseDetailed(
                    "{\"format\": 1, \"id\": \"hello\", \"title\": \"H\", \"internet\": [\"" + site + "\"]}").error);
        }
    }

    private static String title(String json) {
        CardFile c = CardFile.parse("{\"format\": 1, \"id\": \"hello\", \"title\": \"" + json + "\"}");
        return c == null ? null : c.title;
    }

    /** The title is one line of at most 60 letters, so what the approval prompt says after it stays in view. */
    @Test public void aTitleIsOneShortLine() {
        String sixty = new String(new char[60]).replace("\0", "a");
        assertEquals(sixty, title(sixty));
        assertEquals(sixty.substring(1) + "\u2026", title(sixty + "a"));
        assertEquals("One two three", title("  One\\n\\n\\r\\ttwo \\u2028\\u0085\\u00a0 three\\n"));
        assertEquals("abc", title("a\\u202Eb\\u2066c"));
        // A letter outside the basic plane is one letter, and is not cut in half.
        String faces = new String(new char[61]).replace("\0", "\uD83D\uDE97");
        assertEquals(faces.substring(0, 118) + "\u2026", title(faces));
        assertNull(title("\\n \\u0000\\u202E"));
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

    /** A host name is read without regard to case (RFC 4343) in every language, never as "ap\u0131" in Turkish. */
    @Test public void hostNamesReadTheSameInEveryLanguage() {
        Locale before = Locale.getDefault();
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        try {
            CardFile.Attempt a = CardFile.parseDetailed(
                    "{\"format\": 1, \"id\": \"hello\", \"title\": \"H\", \"internet\": [\"API.Example.org\"]}");
            assertNull(a.error);
            assertEquals(Arrays.asList("api.example.org"), a.card.internet);
        } finally {
            Locale.setDefault(before);
        }
    }
}
