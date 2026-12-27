package io.github.eatheun.broady.core;

import java.util.ArrayList;
import java.util.List;

/** What a list of languages says about one of them, and what can be done with it. Pure rules with no Android. */
public final class LanguageRow {
    /** What stands under its name. */
    public enum Line { NONE, LOADING, FAILED, UPDATE }

    /** What stands at its end, from the first to the last. */
    public enum End { REMOVE, IN_USE, CHOSEN, USE, DOWNLOAD, UPDATE, AGAIN }

    public final Line line;
    public final List<End> ends = new ArrayList<>();

    /** One that is in the app itself, so it is always there, or the choice to follow the unit. */
    LanguageRow(boolean used) {
        line = Line.NONE;
        ends.add(used ? End.IN_USE : End.USE);
    }

    /**
     * One to download.
     *
     * @param kept    it is on this unit, and {@code due} there is a file of it to download, another one if it is kept
     * @param loading it is being downloaded, and {@code failed} the last try to do so did not work
     * @param used    Broady is in it, and {@code chosen} Broady will be once it is there
     */
    LanguageRow(boolean kept, boolean due, boolean loading, boolean failed, boolean used, boolean chosen) {
        line = loading ? Line.LOADING : failed ? Line.FAILED : kept && due ? Line.UPDATE : Line.NONE;
        if (kept && !loading && !(used && due)) ends.add(End.REMOVE);
        if (used) ends.add(End.IN_USE);
        if (loading) {
            if (chosen && !used) ends.add(End.CHOSEN);
        } else if (!kept) {
            ends.add(failed ? End.AGAIN : End.DOWNLOAD);
        } else if (used) {
            if (due) ends.add(failed ? End.AGAIN : End.UPDATE);
        } else {
            // An older file still works, so with no way to the newer one it can be used as it is.
            ends.add(due && !failed ? End.UPDATE : End.USE);
        }
    }
}
