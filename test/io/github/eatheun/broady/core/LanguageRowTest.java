package io.github.eatheun.broady.core;

import static io.github.eatheun.broady.core.LanguageRow.End.AGAIN;
import static io.github.eatheun.broady.core.LanguageRow.End.CHOSEN;
import static io.github.eatheun.broady.core.LanguageRow.End.DOWNLOAD;
import static io.github.eatheun.broady.core.LanguageRow.End.IN_USE;
import static io.github.eatheun.broady.core.LanguageRow.End.REMOVE;
import static io.github.eatheun.broady.core.LanguageRow.End.UPDATE;
import static io.github.eatheun.broady.core.LanguageRow.End.USE;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

/** What a list of languages says about each, and what can be done with it. */
public class LanguageRowTest {
    private boolean kept, due, loading, failed, used, chosen;

    @Test public void oneInTheApp() {
        is(new LanguageRow(true), LanguageRow.Line.NONE, IN_USE);
        is(new LanguageRow(false), LanguageRow.Line.NONE, USE);
    }

    @Test public void oneThatIsNotThere() {
        due = true;
        is(row(), LanguageRow.Line.NONE, DOWNLOAD);
        loading = true;
        is(row(), LanguageRow.Line.LOADING);
        chosen = true;
        is(row(), LanguageRow.Line.LOADING, CHOSEN);
        loading = false;
        failed = true;
        is(row(), LanguageRow.Line.FAILED, AGAIN);
    }

    @Test public void oneThatIsThere() {
        kept = true;
        is(row(), LanguageRow.Line.NONE, REMOVE, USE);
        used = true;
        is(row(), LanguageRow.Line.NONE, REMOVE, IN_USE);
    }

    @Test public void oneWithANewerFile() {
        kept = due = true;
        is(row(), LanguageRow.Line.UPDATE, REMOVE, UPDATE);
        loading = true;
        is(row(), LanguageRow.Line.LOADING);
        loading = false;
        failed = true;
        is("the older file still works", row(), LanguageRow.Line.FAILED, REMOVE, USE);
    }

    @Test public void theOneInUseWithANewerFile() {
        kept = due = used = true;
        is(row(), LanguageRow.Line.UPDATE, IN_USE, UPDATE);
        loading = true;
        is(row(), LanguageRow.Line.LOADING, IN_USE);
        loading = false;
        failed = true;
        is(row(), LanguageRow.Line.FAILED, IN_USE, AGAIN);
    }

    /** Beside a name is room for two things, and every row that waits for nothing has a way on. */
    @Test public void noRowIsFullOrADeadEnd() {
        for (int i = 0; i < 64; i++) {
            kept = (i & 1) > 0;
            due = (i & 2) > 0;
            loading = (i & 4) > 0;
            failed = (i & 8) > 0;
            used = (i & 16) > 0;
            chosen = (i & 32) > 0;
            LanguageRow r = row();
            assertTrue(i + ": " + r.ends, r.ends.size() <= 2 && (loading || !r.ends.isEmpty()));
        }
    }

    private LanguageRow row() {
        return new LanguageRow(kept, due, loading, failed, used, chosen);
    }

    private static void is(LanguageRow r, LanguageRow.Line line, LanguageRow.End... ends) {
        is("", r, line, ends);
    }

    private static void is(String why, LanguageRow r, LanguageRow.Line line, LanguageRow.End... ends) {
        assertEquals(why, line, r.line);
        assertEquals(why, Arrays.asList(ends), r.ends);
    }
}
