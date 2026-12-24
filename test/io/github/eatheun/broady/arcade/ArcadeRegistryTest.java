package io.github.eatheun.broady.arcade;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The games stand apart: each in its own folder, listed once in the registry, and named nowhere else. */
public class ArcadeRegistryTest {
    private static final Path SRC = Paths.get("src/io/github/eatheun/broady"), ARCADE = SRC.resolve("arcade");

    private static String read(Path p) throws IOException {
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }

    private static List<Path> files(Path under) throws IOException {
        try (Stream<Path> all = Files.walk(under)) {
            return all.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
        }
    }

    /** The folders with a game: all but the shared one. */
    private static TreeSet<String> folders() throws IOException {
        try (Stream<Path> all = Files.list(ARCADE)) {
            return all.filter(Files::isDirectory).map(p -> p.getFileName().toString()).filter(n -> !"common".equals(n))
                    .collect(Collectors.toCollection(TreeSet::new));
        }
    }

    @Test public void everyFolderIsListedOnceWithAGameThatCanBeMade() throws IOException {
        Matcher entry = Pattern.compile("new Entry\\(\"(\\w+)\", \"(\\w+)\\.(\\w+)\"").matcher(read(ARCADE.resolve("ArcadeRegistry.java")));
        TreeSet<String> ids = new TreeSet<>(), listed = new TreeSet<>();
        while (entry.find()) {
            assertTrue("two games are kept under " + entry.group(1), ids.add(entry.group(1)));
            assertTrue(entry.group(2) + " is listed twice", listed.add(entry.group(2)));
            String game = read(ARCADE.resolve(entry.group(2)).resolve(entry.group(3) + ".java"));
            assertTrue(entry.group(3), game.contains("public final class " + entry.group(3) + " implements ArcadeGame {"));
            assertFalse("the registry makes it without arguments", game.contains("    public " + entry.group(3) + "("));
        }
        assertEquals(folders(), listed);
    }

    @Test public void nothingElseNamesAGame() throws IOException {
        for (String folder : folders()) {
            for (Path p : files(SRC)) {
                if (p.startsWith(ARCADE.resolve(folder))) continue;
                assertFalse(p + " names a class of " + folder, read(p).contains("arcade." + folder + "."));
            }
        }
    }

    /** So that the arcade costs nothing until it is opened. */
    @Test public void onlyTheActivityReachesIntoTheArcade() throws IOException {
        for (Path p : files(SRC)) {
            if (p.startsWith(ARCADE) || p.endsWith("HomeActivity.java")) continue;
            assertFalse(p.toString(), read(p).contains("broady.arcade."));
        }
    }
}
