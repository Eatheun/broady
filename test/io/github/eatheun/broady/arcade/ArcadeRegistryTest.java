package io.github.eatheun.broady.arcade;

import static org.junit.Assert.*;

import java.util.HashSet;

import org.junit.Test;

public class ArcadeRegistryTest {
    @Test public void entriesAreDistinctAndNamed() {
        ArcadeRegistry.Entry[] entries = ArcadeRegistry.entries();
        assertEquals(3, entries.length);
        HashSet<String> ids = new HashSet<>();
        for (ArcadeRegistry.Entry e : entries) {
            assertTrue("duplicate id " + e.id, ids.add(e.id));
            assertNotNull(e.className);
            assertTrue(e.titleRes > 0);
        }
    }

    @Test public void createBuildsEachGameAndRefusesUnknown() {
        for (ArcadeRegistry.Entry e : ArcadeRegistry.entries()) {
            ArcadeGame game = ArcadeRegistry.create(e.id);
            assertNotNull(e.id, game);
            assertEquals(e.id, game.id());
            assertEquals(e.titleRes, game.titleRes());
        }
        assertNull(ArcadeRegistry.create("no-such-game"));
        assertNull(ArcadeRegistry.create(null));
    }

    @Test public void metadataLookupDoesNotNeedAGameClass() {
        // find() reads the registry table only; a game class is loaded by create().
        assertNotNull(ArcadeRegistry.find("match3"));
        assertNull(ArcadeRegistry.find("peggle"));
    }
}
