package io.github.eatheun.broady.arcade;

import io.github.eatheun.broady.R;

/**
 * The list of games the arcade offers. Entries hold only an id, a class name and a title
 * resource: the game class itself is loaded by {@link #create} and only when a game is opened,
 * never when the registry is read to draw the list. To add a game, add one entry here and one
 * folder under {@code arcade/} (see docs/ARCADE.md).
 */
public final class ArcadeRegistry {
    public static final class Entry {
        public final String id, className;
        public final int titleRes;

        Entry(String id, String className, int titleRes) {
            this.id = id;
            this.className = className;
            this.titleRes = titleRes;
        }
    }

    private static final Entry[] ENTRIES = {
        new Entry("match3", "io.github.eatheun.broady.arcade.match3.Match3Game", R.string.arcade_match3),
        new Entry("breakout", "io.github.eatheun.broady.arcade.breakout.BreakoutGame", R.string.arcade_breakout),
        new Entry("tubes", "io.github.eatheun.broady.arcade.tubes.TubeGame", R.string.arcade_tubes),
    };

    private ArcadeRegistry() { }

    /** The games offered, in the order the arcade list shows them. */
    public static Entry[] entries() {
        return ENTRIES;
    }

    public static Entry find(String id) {
        if (id == null) return null;
        for (Entry e : ENTRIES)
            if (e.id.equals(id)) return e;
        return null;
    }

    /**
     * Load and build the game named by {@code id}, or return null when there is no such game or
     * its class cannot be built. This is the only place a game class is loaded.
     */
    public static ArcadeGame create(String id) {
        Entry e = find(id);
        if (e == null) return null;
        try {
            Object game = Class.forName(e.className, true, ArcadeRegistry.class.getClassLoader())
                    .getDeclaredConstructor().newInstance();
            return game instanceof ArcadeGame ? (ArcadeGame) game : null;
        } catch (RuntimeException | ReflectiveOperationException ex) {
            return null;
        }
    }
}
