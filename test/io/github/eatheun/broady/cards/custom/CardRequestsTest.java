package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * What a card's page may reach: its own files under the card origin, the https sites card.json lists, and nothing
 * else. A mistake here is a card that sends what it reads to a site the user never saw in the approval prompt.
 */
public class CardRequestsTest {
    private static final List<String> SITES = Arrays.asList("example.com", "api.example.org");

    @Test public void onlyListedSitesOverHttpsAreLetThrough() {
        assertTrue(CardRequests.allowsSite(SITES, "https", "example.com"));
        assertTrue(CardRequests.allowsSite(SITES, "HTTPS", "Example.COM"));
        assertTrue(CardRequests.allowsSite(SITES, "https", "example.com."));
        assertTrue(CardRequests.allowsSite(SITES, "https", "api.example.org"));
        // Each listed name is that exact host: not the sites under it, and not the one above it.
        assertFalse(CardRequests.allowsSite(SITES, "https", "www.example.com"));
        assertFalse(CardRequests.allowsSite(SITES, "https", "a.api.example.org"));
        assertFalse(CardRequests.allowsSite(SITES, "https", "example.org"));
        assertFalse(CardRequests.allowsSite(Arrays.asList("*.example.org"), "https", "api.example.org"));
        assertFalse(CardRequests.allowsSite(SITES, "https", "evil.com"));
        assertFalse(CardRequests.allowsSite(SITES, "https", "example.com.evil.com"));
        assertFalse(CardRequests.allowsSite(SITES, "https", "evilexample.org"));
        assertFalse(CardRequests.allowsSite(SITES, "https", "notexample.com"));
        assertFalse(CardRequests.allowsSite(SITES, "http", "example.com"));
        assertFalse(CardRequests.allowsSite(SITES, "file", ""));
        assertFalse(CardRequests.allowsSite(SITES, "https", null));
        assertFalse(CardRequests.allowsSite(Collections.<String>emptyList(), "https", "example.com"));
    }

    @Test public void theCardsOwnFilesAreOnlyItsOrigin() {
        assertTrue(CardRequests.isOwn("hello", "https", "hello.card.broady.invalid"));
        assertTrue(CardRequests.isOwn("hello", "HTTPS", "Hello.Card.Broady.Invalid"));
        assertFalse(CardRequests.isOwn("hello", "http", "hello.card.broady.invalid"));
        assertFalse(CardRequests.isOwn("hello", "https", "card.broady.invalid"));
        assertFalse(CardRequests.isOwn("hello", "https", "example.com"));
        assertFalse(CardRequests.isOwn("hello", "file", null));
        assertEquals("https://hello.card.broady.invalid/index.html", CardRequests.entryUrl("hello"));
    }

    /**
     * Storage belongs to an origin (scheme, host and port), so two cards must never share one: a card must not read
     * what another keeps in IndexedDB, and must not be served another card's files.
     */
    @Test public void everyCardHasAnOriginOfItsOwn() {
        URI a = URI.create(CardRequests.entryUrl("a")), b = URI.create(CardRequests.entryUrl("b"));
        assertNotEquals(a.getScheme() + "://" + a.getHost() + ":" + a.getPort(),
                b.getScheme() + "://" + b.getHost() + ":" + b.getPort());
        assertFalse(CardRequests.isOwn("a", b.getScheme(), b.getHost()));
        assertFalse(CardRequests.isOwn("b", a.getScheme(), a.getHost()));
        assertTrue(CardRequests.isOwn("a", a.getScheme(), a.getHost()));
    }

    @Test public void aPathStaysInsideTheCardsFolder() {
        assertEquals("index.html", CardRequests.localPath("/index.html"));
        assertEquals("js/app.js", CardRequests.localPath("/js/app.js"));
        assertNull(CardRequests.localPath("/"));
        assertNull(CardRequests.localPath(""));
        assertNull(CardRequests.localPath(null));
        assertNull(CardRequests.localPath("/../cards.xml"));
        assertNull(CardRequests.localPath("/js/../../x"));
        assertNull(CardRequests.localPath("/./index.html"));
        assertNull(CardRequests.localPath("/js//app.js"));
        assertNull(CardRequests.localPath("/js/"));
        assertNull(CardRequests.localPath("/a\\b"));
    }

    /** The policy as the engine reads it: directives split on ';', sources on spaces (CSP Level 2, section 4.1). */
    private static Map<String, List<String>> directives(String policy) {
        Map<String, List<String>> out = new HashMap<String, List<String>>();
        for (String part : policy.split(";")) {
            List<String> tokens = Arrays.asList(part.trim().split("\\s+"));
            out.put(tokens.get(0), tokens.subList(1, tokens.size()));
        }
        return out;
    }

    @Test public void thePolicyLetsTheEngineReachOnlyTheCardAndItsSites() {
        Map<String, List<String>> p = directives(CardRequests.contentPolicy(SITES));
        List<String> fallback = p.get("default-src");
        assertTrue(fallback.contains("'self'"));
        assertTrue(fallback.contains("https://example.com"));
        assertTrue(fallback.contains("wss://example.com"));
        assertTrue(fallback.contains("https://api.example.org"));
        assertTrue(fallback.contains("wss://api.example.org"));
        for (String source : fallback) {
            assertFalse(source, source.contains("*") || source.equals("https:") || source.equals("wss:")
                    || source.equals("http:") || source.equals("ws:"));
        }
        // Frames would get the broady object, so only the card's own content may be framed.
        assertEquals(Arrays.asList("'self'", "data:", "blob:"), p.get("frame-src"));
        assertEquals(Collections.singletonList("'self'"), p.get("form-action"));

        Map<String, List<String>> none = directives(CardRequests.contentPolicy(Collections.<String>emptyList()));
        for (String source : none.get("default-src")) assertFalse(source, source.contains("://"));
    }

    @Test public void filesAreServedAsWhatTheyAre() {
        assertEquals("text/html", CardRequests.mimeType("index.html"));
        assertEquals("text/javascript", CardRequests.mimeType("js/App.JS"));
        assertEquals("text/css", CardRequests.mimeType("style.css"));
        assertEquals("image/svg+xml", CardRequests.mimeType("icon.svg"));
        assertEquals("font/woff2", CardRequests.mimeType("fonts/a.woff2"));
        assertEquals("application/octet-stream", CardRequests.mimeType("README"));
        assertEquals("utf-8", CardRequests.encoding("text/javascript"));
        assertNull(CardRequests.encoding("image/png"));
    }
}
