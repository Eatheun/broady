package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;
import java.util.Map;

/**
 * The hand-written JSON reader used for layout.json. The point of these tests is the second half: a damaged file
 * must come back as null rather than a half-read document, because a broken layout.json has to fall back to the
 * built-in layout instead of showing something odd.
 */
public class JsonTest {
    @SuppressWarnings("unchecked")
    private static Map<String, Object> object(String text) {
        Object root = Json.parse(text);
        assertTrue("expected an object from: " + text, root instanceof Map);
        return (Map<String, Object>) root;
    }

    @Test public void readsAnObjectOfEveryKind() {
        Map<String, Object> o = object("{\"n\":1,\"s\":\"x\",\"b\":true,\"z\":null,\"a\":[],\"o\":{}}");
        assertEquals(Double.valueOf(1), o.get("n"));
        assertEquals("x", o.get("s"));
        assertEquals(Boolean.TRUE, o.get("b"));
        assertTrue(o.containsKey("z"));
        assertNull(o.get("z"));
        assertEquals(0, ((List<?>) o.get("a")).size());
        assertEquals(0, ((Map<String, ?>) o.get("o")).size());
    }

    @Test public void keepsTheOrderOfTheKeys() {
        assertEquals("[b, a, c]", object("{\"b\":1,\"a\":2,\"c\":3}").keySet().toString());
    }

    @Test public void readsNumbersAsDoubles() {
        assertEquals(Double.valueOf(-1.5), object("{\"n\":-1.5}").get("n"));
        assertEquals(Double.valueOf(250), object("{\"n\":2.5e2}").get("n"));
        assertEquals(Double.valueOf(0.5), object("{\"n\":0.5e0}").get("n"));
    }

    @Test public void readsArraysAndEscapes() {
        List<?> a = (List<?>) Json.parse("[1, \"two\", null]");
        assertEquals(3, a.size());
        // Space around every token, including inside the brackets, is allowed.
        assertEquals(2, ((List<?>) Json.parse("[ 1 ,\n 2 ]")).size());
        assertEquals(Double.valueOf(1), object("{ \"a\" : 1 }").get("a"));
        assertEquals("h\ti", Json.parse("\"h\\ti\""));
        assertEquals("A", Json.parse("\"\\u0041\""));
        assertEquals("q\"", Json.parse("\"q\\\"\""));
    }

    @Test public void readsAnEmptyDocumentAndIgnoresSurroundingSpace() {
        assertTrue(Json.parse("  []  ") instanceof List);
        assertEquals(0, ((List<?>) Json.parse("[ ]")).size());
    }

    /** Every one of these is a file a user could leave behind; none may be read as a layout. */
    @Test public void rejectsDamagedText() {
        String[] broken = {
            "", "   ", "{", "}", "[", "]", "{\"a\"", "{\"a\":}", "{\"a\":1,}", "{,}", "[1,]",
            "[1..2}", "[.5]", "[-]", "[+1]", "[0x10]", "tru", "nul", "nan", "'a'",
            "{\"a\"'b':1}", "[1 2]", "{}{}", "\"unterminated", "\"bad\\escape\"", "\"\\u00\"",
            "{\"a\":1}{\"b\":2}", "[\"a\" \"b\"]", "{a:1}", "[1,2", "{\"a\":1", "1 2",
        };
        for (String text : broken) assertNull("must be rejected: " + text, Json.parse(text));
    }

    @Test public void rejectsANullText() {
        assertNull(Json.parse(null));
    }

    /** Brackets in brackets are read by calls in calls, so a file of nothing else must be refused, not end Broady. */
    @Test public void rejectsTextNestedTooDeep() {
        assertTrue(Json.parse(nested("[", 32) + nested("]", 32)) instanceof List);
        assertNull(Json.parse(nested("[", 33) + nested("]", 33)));
        assertNull(Json.parse(nested("[", 100_000)));
        assertNull(Json.parse(nested("{\"a\":", 100_000)));
        assertNull(Json.parse(nested("[{\"a\":", 100_000)));
        // Depth is what counts, not how many there are.
        assertEquals(1000, ((List<?>) Json.parse("[" + nested("[],", 999) + "[]]")).size());
    }

    private static String nested(String part, int times) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < times; i++) b.append(part);
        return b.toString();
    }
}
