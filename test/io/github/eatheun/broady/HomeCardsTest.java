package io.github.eatheun.broady;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Test;

import io.github.eatheun.broady.cards.custom.CardStore;
import io.github.eatheun.broady.ui.LayoutFile;

/**
 * The custom cards are checked off the main thread before every Home, and one Home comes of it, whatever is asked for
 * while a check runs. The two threads are queues here, so a test decides what ends first.
 */
public class HomeCardsTest {
    private static final Path SRC = Paths.get("src/io/github/eatheun/broady");

    private final ArrayDeque<Runnable> background = new ArrayDeque<>(), main = new ArrayDeque<>();
    private final HomeCards cards = new HomeCards();
    /** What was checked, and what a Home was built with, in order. */
    private final List<String> checked = new ArrayList<>(), built = new ArrayList<>();

    private void ask(String name) {
        // As HomeActivity.checkCards and showHome do it.
        int mark = cards.ask();
        background.add(() -> {
            checked.add(name);
            main.add(() -> {
                if (mark != cards.mark) return;
                built.add(name);
                cards.end();
            });
        });
    }

    private static void run(ArrayDeque<Runnable> thread) {
        while (!thread.isEmpty()) thread.poll().run();
    }

    @Test public void theCheckRunsInTheBackgroundAndHomeIsBuiltOnTheMainThread() {
        ask("a");
        assertTrue(checked.isEmpty());
        assertTrue(cards.waiting);
        run(background);
        assertEquals(Arrays.asList("a"), checked);
        assertTrue("built on the background thread", built.isEmpty());
        assertTrue(cards.waiting);
        run(main);
        assertEquals(Arrays.asList("a"), built);
        assertFalse(cards.waiting);
    }

    @Test public void askedAgainWhileACheckRunsOneHomeIsBuiltFromTheLatest() {
        ask("a");
        ask("b");
        run(background);
        run(main);
        assertEquals(Arrays.asList("b"), built);

        // The older check ends last.
        ask("c");
        ask("d");
        Runnable older = background.poll();
        run(background);
        run(main);
        older.run();
        run(main);
        assertEquals(Arrays.asList("b", "d"), built);

        // The older check is done, but not handed over yet.
        ask("e");
        run(background);
        ask("f");
        run(main);
        assertTrue("the newer check is still waited for", cards.waiting);
        run(background);
        run(main);
        assertEquals(Arrays.asList("b", "d", "f"), built);
        assertFalse(cards.waiting);
    }

    @Test public void nothingIsBuiltOnceTheActivityIsGoneOrAnotherScreenWasOpened() {
        ask("a");
        cards.end();
        assertFalse(cards.waiting);
        run(background);
        run(main);
        ask("b");
        run(background);
        cards.end();
        run(main);
        assertTrue(built.isEmpty());
        ask("c");
        run(background);
        run(main);
        assertEquals(Arrays.asList("c"), built);
    }

    @Test public void cardsCheckedElsewhereAreOnlyAsNewWhileNoCheckWasAskedForOrEnded() {
        int mark = cards.mark;
        assertEquals(mark, cards.mark);
        ask("a");
        assertFalse(mark == cards.mark);
        mark = cards.mark;
        cards.end();
        assertFalse(mark == cards.mark);
    }

    private static LayoutFile layout(String... ids) {
        String all = Stream.of(ids).map(id -> "{\"id\": \"" + id + "\", \"x\": 0, \"y\": 0, \"w\": 300, \"h\": 200}")
                .collect(Collectors.joining(", "));
        LayoutFile f = LayoutFile.parse("{\"format\": 1, \"default\": [" + all + "]}", 1280, 720, LayoutFile.CARDS);
        assertEquals(ids.length, f.cards().size());
        return f;
    }

    @Test public void aLayoutWithoutCustomCardsWaitsForNoCheck() {
        assertTrue(HomeCards.covers(null, null));
        assertTrue(HomeCards.covers(layout("map", "shortcuts"), null));
        assertEquals(Collections.<String>emptyList(), HomeCards.named(layout("map", "shortcuts")));
    }

    @Test public void homeWaitsUntilEveryCustomCardItNamesWasChecked() {
        LayoutFile f = layout("map", "custom:hello", "custom:clock", "custom:hello");
        assertEquals(Arrays.asList("hello", "clock"), HomeCards.named(f));
        assertFalse(HomeCards.covers(f, null));
        Map<String, CardStore.Loaded> found = new HashMap<>();
        found.put("hello", null);
        assertFalse(HomeCards.covers(f, found));
        // A card that is missing or broken was checked all the same: Home leaves it out and does not wait for it.
        found.put("clock", null);
        assertTrue(HomeCards.covers(f, found));
    }

    private static String source(Path file) {
        try {
            return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int count(String text, String part) {
        return text.split(java.util.regex.Pattern.quote(part), -1).length - 1;
    }

    /**
     * No Home build can read a card's files on the main thread: only {@code HomeScreen.check} loads cards, and it is
     * called only from the start thread, the theme's thread and the background check.
     */
    @Test public void onlyTheBackgroundCheckLoadsACard() throws IOException {
        String all;
        try (Stream<Path> files = Files.walk(SRC)) {
            all = files.filter(p -> p.toString().endsWith(".java")).map(HomeCardsTest::source)
                    .collect(Collectors.joining("\n"));
        }
        assertEquals("callers of CustomCards.load", 1, count(all, "CustomCards.load("));
        String home = source(SRC.resolve("HomeScreen.java"));
        String check = home.substring(home.indexOf("> check(Context c,"), home.indexOf("void fill()"));
        assertEquals(1, count(check, "CustomCards.load("));

        assertEquals("callers of HomeScreen.check", 2, count(all, "HomeScreen.check("));
        String activity = source(SRC.resolve("HomeActivity.java"));
        for (String[] thread : new String[][] {{"new Thread(() -> {\n            if (look) Look.preload(app);", "\"look\""},
                {"private static Map<String, CardStore.Loaded> load(Context app", "private void loaded("}}) {
            int from = activity.indexOf(thread[0]);
            assertTrue(thread[0], from >= 0);
            assertEquals(1, count(activity.substring(from, activity.indexOf(thread[1], from)), "HomeScreen.check("));
        }
        // The start's load, which holds one of them, runs only on the start thread.
        assertEquals(1, count(activity, " load(app, w, h, s)"));
        assertTrue(activity.contains("new Thread(() -> {\n            Map<String, CardStore.Loaded> cards = load(app, w, h, s);"));
    }
}
