package io.github.eatheun.broady;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import io.github.eatheun.broady.cards.custom.CardStore;
import io.github.eatheun.broady.ui.LayoutFile;

/**
 * Which check of custom cards the next Home is built from. A Home whose layout names custom cards waits until they are
 * checked off the main thread, and only the newest check asked for counts: however many are asked for while one runs,
 * one Home is built, from the last. Used on the main thread only, and nothing here touches Android, so the order of
 * things is a unit test.
 */
final class HomeCards {
    /** Changes each time a check is asked for or no longer waited for. A check is the newest only while it is as it was. */
    int mark;
    /** Home waits for a check. */
    boolean waiting;

    /** A check is asked for, and Home waits for it; any earlier one no longer counts. Its mark is returned. */
    int ask() {
        waiting = true;
        return ++mark;
    }

    /** Nothing waits for a check any more: Home was built, another screen was opened, or the activity went. */
    void end() {
        waiting = false;
        mark++;
    }

    /** The ids of the custom cards {@code layout}, which may be null, names, each once. */
    static List<String> named(LayoutFile layout) {
        List<String> ids = new ArrayList<>();
        if (layout == null) return ids;
        for (LayoutFile.Card card : layout.cards()) {
            String id = LayoutFile.customCardId(card.id);
            if (id != null && !ids.contains(id)) ids.add(id);
        }
        return ids;
    }

    /**
     * Whether Home can be built from {@code layout} with {@code cards}, which may be null: every custom card it names
     * was checked, whatever the check found. A layout that names none needs no check.
     */
    static boolean covers(LayoutFile layout, Map<String, CardStore.Loaded> cards) {
        List<String> ids = named(layout);
        return ids.isEmpty() || cards != null && cards.keySet().containsAll(ids);
    }
}
