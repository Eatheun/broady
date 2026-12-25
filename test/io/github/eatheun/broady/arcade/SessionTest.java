package io.github.eatheun.broady.arcade;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

/** Leaving a game lets go of it, whatever the game does, and loses nothing the player wants to keep. */
public class SessionTest {
    private final StringBuilder did = new StringBuilder();
    private final Shelf shelf = new Shelf();
    private final Session session = new Session(shelf);

    /** What is kept, and how often a record was written. */
    private static final class Shelf implements Session.Store {
        final Map<String, String> kept = new HashMap<>();
        final Map<String, Integer> value = new HashMap<>(), record = new HashMap<>();
        int written;

        @Override public int record(String id) {
            return record.getOrDefault(id, 0);
        }

        @Override public void record(String id, int n) {
            record.put(id, n);
            written++;
        }

        @Override public String kept(String id) {
            return kept.get(id);
        }

        @Override public void keep(String id, String text, int shown) {
            kept.put(id, text);
            value.put(id, shown);
        }
    }

    /**
     * A game that writes down what is asked of it, and breaks where {@code breaks} says. It saves {@code text}, and
     * reads only what starts with the size of the field.
     */
    private final class Fake implements ArcadeGame {
        private final String name, breaks;
        private String text;

        Fake(String name, String breaks, String text) {
            this.name = name;
            this.breaks = breaks;
            this.text = text;
        }

        private void did(String what) {
            did.append(name).append(' ').append(what).append(", ");
            if (what.equals(breaks)) throw new IllegalStateException(what);
        }

        @Override public void picture(Canvas c, float w, float h) { }

        @Override public boolean reads(float w, float h, String kept) {
            return kept.startsWith((int) w + "x" + (int) h + " ");
        }

        @Override public View view(Context c, float w, float h, String kept, Table table) {
            return null;
        }

        @Override public void onExit() {
            did("exits");
        }

        @Override public String save() {
            did("saves");
            return text;
        }

        @Override public void newGame() {
            did("starts again");
            text = null;
            session.value(0);
        }
    }

    private boolean waits(float w, float h) {
        return Session.waits(shelf, "a", new Fake("a", null, null), w, h);
    }

    @Test public void aGameThatIsLeftSavesAndExitsOnce() {
        Fake a = new Fake("a", null, "800x600 half way");
        session.open("a", a, 800, 600);
        assertSame(a, session.game());
        session.value(120);
        session.close();
        assertEquals("800x600 half way", shelf.kept("a"));
        assertEquals("the number it showed", 120, (int) shelf.value.get("a"));
        assertNull("it is let go", session.game());
        session.close();
        assertEquals("a saves, a exits, ", did.toString());
    }

    @Test public void theNextGameOpensOnlyWhenTheLastOneIsGone() {
        session.open("a", new Fake("a", null, "a's game"), 800, 600);
        session.open("b", new Fake("b", null, "b's game"), 800, 600);
        assertEquals("a saves, a exits, ", did.toString());
        session.close();
        assertEquals("a's game", shelf.kept("a"));
        assertEquals("b's game", shelf.kept("b"));
    }

    @Test public void aGameThatBreaksIsLetGoToo() {
        session.open("a", new Fake("a", "saves", "a's game"), 800, 600);
        session.record(50);
        session.close();
        assertNull("nothing to carry on", shelf.kept("a"));
        assertEquals("its record counts", 50, shelf.record("a"));
        assertNull(session.game());
        session.open("b", new Fake("b", "exits", "b's game"), 800, 600);
        session.close();
        assertEquals("what it saved first is kept", "b's game", shelf.kept("b"));
        assertNull(session.game());
        assertEquals("a saves, a exits, b saves, b exits, ", did.toString());
    }

    @Test public void aGameWaitsOnlyWhereTheFieldCanReadIt() {
        assertFalse("nothing is kept", waits(800, 600));
        shelf.keep("a", "800x600 half way", 1240);
        assertTrue(waits(800, 600));
        assertFalse("another layout or screen", waits(700, 650));
    }

    @Test public void aGameForAnotherFieldStaysUntilAFirstMove() {
        shelf.keep("a", "800x600 half way", 1240);
        session.open("a", new Fake("a", null, null), 700, 650);
        session.value(0);
        session.newGame();
        assertTrue("started again without a move", waits(800, 600));
        session.close();
        assertTrue("looked at and left", waits(800, 600));
        assertEquals(1240, (int) shelf.value.get("a"));

        session.open("a", new Fake("a", null, "700x650 begun"), 700, 650);
        session.value(30);
        session.close();
        assertFalse("the new game took its place", waits(800, 600));
        assertTrue(waits(700, 650));
        assertEquals(30, (int) shelf.value.get("a"));
    }

    @Test public void aFirstMoveEndsTheGameForAnotherFieldAlsoWhenTheNewOneIsOver() {
        shelf.keep("a", "800x600 half way", 1240);
        session.open("a", new Fake("a", null, "700x650 begun"), 700, 650);
        session.value(30);
        session.newGame();
        session.close();
        assertNull(shelf.kept("a"));
    }

    @Test public void aGameThatWasCarriedOnAndStartedAgainNoLongerWaits() {
        shelf.keep("a", "800x600 half way", 1240);
        session.open("a", new Fake("a", null, "800x600 half way"), 800, 600);
        session.value(1240);
        session.newGame();
        session.close();
        assertNull(shelf.kept("a"));
    }

    @Test public void aMoveAndARecordAreKeptWhileTheGameGoesOn() {
        Fake a = new Fake("a", null, "800x600 one move");
        shelf.record.put("a", 100);
        session.open("a", a, 800, 600);
        session.value(120);
        session.record(120);
        session.keep();
        // The power goes here: nothing more is asked of the session.
        assertEquals("800x600 one move", shelf.kept("a"));
        assertEquals(120, (int) shelf.value.get("a"));
        assertEquals(120, shelf.record("a"));
        assertSame("it is still open", a, session.game());
        assertEquals("a saves, ", did.toString());

        a.text = null;
        session.keep();
        assertNull("a game that is over does not wait", shelf.kept("a"));
        assertEquals("the same record is written once", 1, shelf.written);
    }

    @Test public void aGameThatWasKeptNoLongerWaitsOnceItIsStartedAgain() {
        session.open("a", new Fake("a", null, "800x600 half way"), 800, 600);
        session.value(500);
        session.keep();
        assertTrue(waits(800, 600));
        session.newGame();
        // The power goes here: the game is not left.
        assertNull(shelf.kept("a"));
        assertEquals(0, (int) shelf.value.get("a"));
    }

    @Test public void aGameThatWasKeptBeforeItScoredNoLongerWaitsOnceItIsStartedAgain() {
        session.open("a", new Fake("a", null, "800x600 a ball lost"), 800, 600);
        session.value(0);
        session.keep();
        assertTrue(waits(800, 600));
        session.newGame();
        assertNull(shelf.kept("a"));
    }

    @Test public void keepingANewGameWithoutAMoveLeavesTheOneForAnotherField() {
        shelf.keep("a", "800x600 half way", 1240);
        session.open("a", new Fake("a", null, null), 700, 650);
        session.keep();
        assertTrue(waits(800, 600));
    }

    @Test public void aGameThatBreaksWhileItIsKeptGoesOn() {
        Fake a = new Fake("a", "saves", "a's game");
        session.open("a", a, 800, 600);
        session.record(50);
        session.keep();
        assertEquals("its record counts", 50, shelf.record("a"));
        assertSame(a, session.game());
    }

    @Test public void aRecordShowsAtOnceAndIsWrittenWhenTheGameIsLetGo() {
        shelf.record.put("a", 100);
        session.open("a", new Fake("a", null, null), 800, 600);
        assertFalse("no higher", session.record(100));
        for (int score = 110; score <= 500; score += 10) {
            assertTrue(session.record(score));
            assertEquals(score, session.record());
        }
        assertEquals("nothing is written while it is played", 0, shelf.written);
        session.close();
        assertEquals(500, shelf.record("a"));
        assertEquals(1, shelf.written);
        session.open("a", new Fake("a", null, null), 800, 600);
        session.record(20);
        session.close();
        assertEquals("a worse game changes nothing", 500, shelf.record("a"));
        assertEquals(1, shelf.written);
    }

    @Test public void aRecordIsWrittenWhenTheGameIsStartedAgain() {
        session.open("a", new Fake("a", null, null), 800, 600);
        session.record(70);
        session.newGame();
        assertEquals(70, shelf.record("a"));
        assertEquals("a starts again, ", did.toString());
    }
}
