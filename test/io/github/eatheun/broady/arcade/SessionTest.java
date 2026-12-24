package io.github.eatheun.broady.arcade;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

import org.junit.Test;

/** Leaving a game lets go of it, whatever the game does. */
public class SessionTest {
    private final StringBuilder did = new StringBuilder();

    /** A game that writes down what is asked of it, and breaks where {@code breaks} says. */
    private final class Fake implements ArcadeGame {
        private final String name, breaks;

        Fake(String name, String breaks) {
            this.name = name;
            this.breaks = breaks;
        }

        private void did(String what) {
            did.append(name).append(' ').append(what).append(", ");
            if (what.equals(breaks)) throw new IllegalStateException(what);
        }

        @Override public void picture(Canvas c, float w, float h) { }

        @Override public View view(Context c, float w, float h, String kept, Table table) {
            return null;
        }

        @Override public void onEnter() {
            did("enters");
        }

        @Override public void onExit() {
            did("exits");
        }

        @Override public String save() {
            did("saves");
            return name + "'s game";
        }

        @Override public void newGame() { }
    }

    @Test public void aGameThatIsLeftSavesAndExitsOnce() {
        Session s = new Session();
        Fake a = new Fake("a", null);
        s.open(a);
        assertSame(a, s.game());
        assertEquals("a's game", s.close());
        assertNull("it is let go", s.game());
        assertNull(s.close());
        assertEquals("a enters, a saves, a exits, ", did.toString());
    }

    @Test public void theNextGameEntersOnlyWhenTheLastOneIsGone() {
        Session s = new Session();
        s.open(new Fake("a", null));
        s.open(new Fake("b", null));
        assertEquals("a enters, a saves, a exits, b enters, ", did.toString());
    }

    @Test public void aGameThatBreaksIsLetGoToo() {
        Session s = new Session();
        s.open(new Fake("a", "saves"));
        assertNull("nothing to carry on", s.close());
        assertNull(s.game());
        s.open(new Fake("b", "exits"));
        assertEquals("what it saved first is kept", "b's game", s.close());
        assertNull(s.game());
        assertEquals("a enters, a saves, a exits, b enters, b saves, b exits, ", did.toString());
    }
}
