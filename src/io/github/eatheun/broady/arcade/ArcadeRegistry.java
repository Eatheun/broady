package io.github.eatheun.broady.arcade;

import io.github.eatheun.broady.R;

/**
 * The games the arcade offers, in the order of the list. An entry holds only the words around a game and the name of
 * its class; the class is loaded by {@link Entry#create}, once the arcade is open. To add a game, add its folder and
 * one entry here.
 */
final class ArcadeRegistry {
    private static final String HERE = "io.github.eatheun.broady.arcade.";

    static final class Entry {
        /** What its score and its saved game are kept under, so it never changes. */
        final String id;
        final String className;
        /** Its name, a few words for the list and one line on how to play. */
        final int name, line, how;
        /** The label of the number in the panel, and in the list the record and a game that waits, each with a number. */
        final int value, record, carry;

        Entry(String id, String className, int name, int line, int how, int value, int record, int carry) {
            this.id = id;
            this.className = className;
            this.name = name;
            this.line = line;
            this.how = how;
            this.value = value;
            this.record = record;
            this.carry = carry;
        }

        /** Make the game: the only place its class is named or loaded. */
        ArcadeGame create() {
            try {
                return (ArcadeGame) Class.forName(HERE + className).getDeclaredConstructor().newInstance();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(id, e);
            }
        }
    }

    static final Entry[] GAMES = {
        new Entry("match3", "match3.Match3Game", R.string.match3_name, R.string.match3_line, R.string.match3_how,
                R.string.arcade_score, R.string.arcade_best, R.string.arcade_carry_score),
        new Entry("breakout", "breakout.BreakoutGame", R.string.breakout_name, R.string.breakout_line,
                R.string.breakout_how, R.string.arcade_score, R.string.arcade_best, R.string.arcade_carry_score),
        new Entry("tubes", "tubes.TubeGame", R.string.tubes_name, R.string.tubes_line, R.string.tubes_how,
                R.string.arcade_pours, R.string.arcade_solved, R.string.arcade_carry_pours),
    };

    private ArcadeRegistry() { }

    /** The game with this id, or null. */
    static Entry find(String id) {
        for (Entry e : GAMES) if (e.id.equals(id)) return e;
        return null;
    }
}
