package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * A card from the folder the user edits to the snapshot that is shown, on real folders. What runs must always be
 * exactly the files that were checked and that the approval names: a broken edit never runs, and a working one is
 * asked about again.
 */
public class CardStoreTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private static final String CARD_JSON = "{\"format\": 1, \"id\": \"hello\", \"title\": \"Hello\", "
            + "\"permissions\": [\"speed\", \"system-commands\"]}";
    private static final String INDEX = "<!DOCTYPE html>\n<html><head><link rel=\"stylesheet\" href=\"style.css\">"
            + "</head><body><div id=\"card\"></div><script src=\"app.js\"></script></body></html>\n";
    private static final String APP_V1 = "document.getElementById('card').textContent = 'v1';\n";
    private static final String APP_V2 = "broady.systemCommand('reboot');\n";
    private static final String STYLE = "#card { color: red; }\n";

    private File live, snapshots;

    @Before public void setUp() throws IOException {
        live = tmp.newFolder("cards", "hello");
        snapshots = tmp.newFolder("snapshots");
        write("card.json", CARD_JSON);
        write("index.html", INDEX);
        write("app.js", APP_V1);
        write("style.css", STYLE);
    }

    private void write(String path, String text) throws IOException {
        File f = new File(live, path);
        f.getParentFile().mkdirs();
        Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(File f) throws IOException {
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    private CardStore.Result load() {
        return new CardStore(snapshots).load("hello", live);
    }

    /** The state the bridge decides from, for a card the user approved at {@code approved}, with system commands. */
    private static BridgeRules.State approvedAt(CardStore.Loaded loaded, String approved) {
        return BridgeRules.forVersion(loaded.card.permissions, loaded.fingerprint, approved, approved, false, true, false);
    }

    /** The cards that go beside a release, as release.sh lists them, load as they are. */
    @Test public void theCardsOfferedWithAReleaseLoad() throws IOException {
        Matcher line = Pattern.compile("(?m)^CARDS=\"([^\"]+)\"").matcher(read(new File("release.sh")));
        assertTrue(line.find());
        for (String path : line.group(1).split(" ")) {
            File card = new File(path);
            CardStore.Result r = new CardStore(snapshots).load(card.getName(), card);
            assertNull(path + ": " + r.brokenFile + " line " + r.brokenLine, r.brokenFile);
            assertNotNull(path, r.loaded);
            assertTrue(path + ": " + r.unknownKeys, r.unknownKeys.isEmpty());
        }
    }

    @Test public void aWorkingCardIsServedFromItsOwnSnapshotNotTheUsersFolder() throws IOException {
        CardStore.Result r = load();
        assertNull(r.brokenFile);
        assertNotNull(r.loaded);
        assertTrue(r.loaded.dir.getPath().startsWith(snapshots.getPath()));
        assertEquals(APP_V1, read(new File(r.loaded.dir, "app.js")));
        assertEquals(CardStore.fingerprint(live), r.loaded.fingerprint);
        assertEquals(r.loaded.fingerprint, CardStore.fingerprint(r.loaded.dir));
    }

    /**
     * The sequence from the review: v1 is approved with system commands, then app.js is changed to run a command and
     * style.css is broken. The last working version stays - its own files, not the new script - under the
     * fingerprint the approval names, and the message names the broken file and line.
     */
    @Test public void aBrokenEditNeverRunsTheNewFilesUnderTheOldApproval() throws IOException {
        CardStore.Loaded v1 = load().loaded;
        String approved = v1.fingerprint;
        write("app.js", APP_V2);
        write("style.css", STYLE + "}\n");

        CardStore.Result r = load();
        assertEquals("style.css", r.brokenFile);
        assertEquals(2, r.brokenLine);
        assertNotNull(r.loaded);
        assertEquals(approved, r.loaded.fingerprint);
        assertEquals(APP_V1, read(new File(r.loaded.dir, "app.js")));
        assertEquals(approved, CardStore.fingerprint(r.loaded.dir));
        assertEquals(BridgeRules.Decision.ALLOW,
                BridgeRules.check(approvedAt(r.loaded, approved), CardPermissions.SYSTEM_COMMANDS));
    }

    /** The last working version is on disk, so a new start with the broken files still shows it. */
    @Test public void theLastWorkingVersionSurvivesARestart() throws IOException {
        String approved = load().loaded.fingerprint;
        write("app.js", "function f( {\n");
        CardStore.Result again = new CardStore(snapshots).load("hello", live);
        assertEquals("app.js", again.brokenFile);
        assertEquals(approved, again.loaded.fingerprint);
        assertEquals(APP_V1, read(new File(again.loaded.dir, "app.js")));
    }

    /** A working edit is a new version: it is shown, and the old approval no longer covers it, so it asks again. */
    @Test public void aWorkingEditIsShownAndAskedAboutAgain() throws IOException {
        String approved = load().loaded.fingerprint;
        write("app.js", APP_V2);
        CardStore.Result r = load();
        assertNull(r.brokenFile);
        assertNotEquals(approved, r.loaded.fingerprint);
        assertEquals(APP_V2, read(new File(r.loaded.dir, "app.js")));
        BridgeRules.State s = approvedAt(r.loaded, approved);
        assertEquals(BridgeRules.LoadGate.ASK, BridgeRules.loadGate(s));
        assertEquals(BridgeRules.Decision.DENY_CHANGED, BridgeRules.check(s, CardPermissions.SYSTEM_COMMANDS));
        File[] kept = new File(snapshots, "hello").listFiles();
        assertEquals("only the current snapshot is kept", 1, kept.length);
    }

    /** Files in subfolders are part of the card: changing one changes the fingerprint, and they are checked. */
    @Test public void filesInSubfoldersAreFingerprintedAndChecked() throws IOException {
        write("index.html", "<html><body><script src=\"js/app.js\"></script></body></html>");
        write("js/app.js", APP_V1);
        CardStore.Loaded first = load().loaded;
        assertEquals(APP_V1, read(new File(first.dir, "js/app.js")));

        write("js/app.js", APP_V2);
        CardStore.Loaded second = load().loaded;
        assertNotEquals(first.fingerprint, second.fingerprint);

        write("js/app.js", "var s = 'open;\n");
        CardStore.Result broken = load();
        assertEquals("js/app.js", broken.brokenFile);
        assertEquals(1, broken.brokenLine);
        assertEquals(second.fingerprint, broken.loaded.fingerprint);
    }

    /** A script the page loads as ./app.js is still app.js: a broken edit of it keeps the last working version. */
    @Test public void aBrokenScriptIsFoundHoweverThePageNamesIt() throws IOException {
        write("index.html", "<html><body><script src=\"./app.js?v=2\"></script></body></html>");
        CardStore.Loaded first = load().loaded;
        write("app.js", "var a = 1;\nvar s = 'open;\n");
        CardStore.Result r = load();
        assertEquals("app.js", r.brokenFile);
        assertEquals(2, r.brokenLine);
        assertEquals(first.fingerprint, r.loaded.fingerprint);
    }

    /** A script written inside index.html is checked too, and the message names the page's own line. */
    @Test public void aBrokenInlineScriptKeepsTheLastWorkingVersion() throws IOException {
        CardStore.Loaded first = load().loaded;
        write("index.html", "<!DOCTYPE html>\n<html><body>\n<script>\nrefresh(;\n</script>\n</body></html>\n");
        CardStore.Result r = load();
        assertEquals(CardStore.ENTRY, r.brokenFile);
        assertEquals(4, r.brokenLine);
        assertEquals(first.fingerprint, r.loaded.fingerprint);
    }

    /** A card always starts from the index.html at the top of its folder, whatever card.json says. */
    @Test public void theCardAlwaysStartsFromItsIndexHtml() throws IOException {
        write("card.json", "{\"format\": 1, \"id\": \"hello\", \"title\": \"Hello\", \"entry\": \"pages/main.html\"}");
        write("pages/main.html", "<html><body></body></html>");
        write("index.html", "<html><body><div></body></html>");
        CardStore.Result r = load();
        assertNull(r.loaded);
        assertEquals(CardStore.ENTRY, r.brokenFile);
        assertEquals(Arrays.asList("entry"), r.unknownKeys);
    }

    /** A version whose page stopped responding stays off, after a restart too, until the card's files change. */
    @Test public void aVersionThatStoppedRespondingStaysOffUntilItsFilesChange() throws IOException {
        CardStore.Loaded first = load().loaded;
        new CardStore(snapshots).markHung(first);
        CardStore.Result restarted = new CardStore(snapshots).load("hello", live);
        assertNull(restarted.loaded);
        assertTrue(restarted.hung);

        write("app.js", "var s = 'open;\n");
        CardStore.Result broken = load();
        assertNull("a broken edit must not bring back the version that hung", broken.loaded);
        assertTrue(broken.hung);
        assertEquals("app.js", broken.brokenFile);

        write("app.js", APP_V2);
        CardStore.Result fixed = load();
        assertFalse(fixed.hung);
        assertNotNull(fixed.loaded);
        assertNotEquals(first.fingerprint, fixed.loaded.fingerprint);
    }

    /** Approvals and snapshots are kept by the folder's name, so card.json must carry the same id. */
    @Test public void aCardWhoseIdIsNotItsFolderNameIsRefused() throws IOException {
        write("card.json", "{\n  \"format\": 1,\n  \"id\": \"other\",\n  \"title\": \"Hello\"\n}");
        CardStore.Result r = load();
        assertNull(r.loaded);
        assertEquals("card.json", r.brokenFile);
        assertEquals(3, r.brokenLine);
    }

    @Test public void aBrokenFirstVersionShowsNothingAndSaysWhere() throws IOException {
        write("card.json", "{\n  \"format\": 1,\n  \"id\": \"hello\n}");
        CardStore.Result r = load();
        assertNull(r.loaded);
        assertEquals("card.json", r.brokenFile);
        assertEquals(3, r.brokenLine);
        assertFalse("a broken version leaves no snapshot behind",
                new File(snapshots, "hello").exists() && new File(snapshots, "hello").list().length > 0);
    }

    @Test public void aMissingFileIsNamed() throws IOException {
        new File(live, "card.json").delete();
        CardStore.Result r = load();
        assertNull(r.loaded);
        assertEquals("card.json", r.brokenFile);
        assertEquals(0, r.brokenLine);
        write("card.json", CARD_JSON);
        new File(live, "style.css").delete();
        r = load();
        assertEquals("index.html", r.brokenFile);
        assertEquals(2, r.brokenLine);
    }

    /** A link the page does not need, such as an icon or a manifest, need not exist for the card to load. */
    @Test public void aMissingIconDoesNotRefuseTheCard() throws IOException {
        write("index.html", "<!DOCTYPE html>\n<html><head><link rel=\"icon\" href=\"favicon.ico\">\n"
                + "<link rel=\"manifest\" href=\"app.webmanifest\">" + INDEX.substring(INDEX.indexOf("<link")));
        CardStore.Result r = load();
        assertNull(r.brokenFile);
        assertNotNull(r.loaded);
    }

    @Test public void aFolderThatIsGoneShowsNothing() {
        CardStore.Result r = new CardStore(snapshots).load("hello", new File(live.getParentFile(), "gone"));
        assertNull(r.loaded);
        assertNull(r.brokenFile);
    }

    @Test public void unknownKeysOfANewVersionAreReported() throws IOException {
        write("card.json", "{\"format\": 1, \"id\": \"hello\", \"title\": \"Hello\", \"author\": \"me\"}");
        List<String> unknown = load().unknownKeys;
        assertEquals(Arrays.asList("author"), unknown);
    }

    /** Some editors on Windows save "UTF-8 with BOM"; layout.json and theme.css read with the mark, so a card does. */
    @Test public void aCardSavedWithAByteOrderMarkLoads() throws IOException {
        write("card.json", "\uFEFF" + CARD_JSON);
        write("index.html", "\uFEFF" + INDEX);
        CardStore.Result r = load();
        assertNull(r.brokenFile);
        assertEquals("Hello", r.loaded.card.title);
    }

    /** A card.json of nothing but brackets is a broken file like any other. */
    @Test public void aCardJsonNestedTooDeepIsRefused() throws IOException {
        char[] deep = new char[60_000];
        Arrays.fill(deep, '[');
        write("card.json", new String(deep));
        CardStore.Result r = load();
        assertNull(r.loaded);
        assertEquals("card.json", r.brokenFile);
        assertEquals(1, r.brokenLine);
    }

    private void writeBig(String path, long bytes) throws IOException {
        try (RandomAccessFile f = new RandomAccessFile(new File(live, path), "rw")) {
            f.setLength(bytes);
        }
    }

    /** Home waits for a card's files, so a folder over the limit is refused unread, and nothing of it is copied. */
    @Test public void aFolderOverTheLimitIsRefusedAndKeepsTheLastWorkingVersion() throws IOException {
        writeBig("video.mp4", CardStore.MAX_FOLDER);
        CardStore.Result r = load();
        assertNull(r.loaded);
        assertEquals(CardStore.FOLDER, r.brokenFile);
        assertEquals(CardStore.MAX_FOLDER, r.limit);
        assertFalse("nothing is copied", new File(snapshots, "hello").exists());

        new File(live, "video.mp4").delete();
        CardStore.Loaded first = load().loaded;
        writeBig("video.mp4", CardStore.MAX_FOLDER);
        r = load();
        assertEquals(CardStore.MAX_FOLDER, r.limit);
        assertEquals(first.fingerprint, r.loaded.fingerprint);

        writeBig("video.mp4", CardStore.MAX_FOLDER / 2);
        r = load();
        assertNull(r.brokenFile);
        assertEquals(0, r.limit);
    }

    /** A copy made before there was a limit is not read at every start, nor kept. */
    @Test public void aSnapshotOverTheLimitIsDeleted() throws IOException {
        CardStore.Loaded first = load().loaded;
        try (RandomAccessFile f = new RandomAccessFile(new File(first.dir, "video.mp4"), "rw")) {
            f.setLength(CardStore.MAX_FOLDER);
        }
        writeBig("video.mp4", CardStore.MAX_FOLDER);
        assertNull(load().loaded);
        assertFalse(first.dir.exists());
    }

    @Test public void aCardJsonOverItsLimitIsNamed() throws IOException {
        writeBig("card.json", CardStore.MAX_MANIFEST + 1);
        CardStore.Result r = load();
        assertNull(r.loaded);
        assertEquals("card.json", r.brokenFile);
        assertEquals(CardStore.MAX_MANIFEST, r.limit);
    }

    /** A card may bring a whole chart library: inside the folder's limit it loads, after an edit too, and is checked. */
    @Test public void aCardWithABigScriptLoadsAndLoadsAgainAfterAnEdit() throws IOException {
        int lines = 300_000;
        StringBuilder library = new StringBuilder();
        for (int i = 0; i < lines; i++) library.append("var a = 1;\n");
        write("app.js", library.toString());
        CardStore.Result r = load();
        assertNull(r.brokenFile);
        CardStore.Loaded first = r.loaded;

        write("style.css", "#card { color: blue; }\n");
        r = load();
        assertNull(r.brokenFile);
        assertNotEquals(first.fingerprint, r.loaded.fingerprint);
        assertEquals("#card { color: blue; }\n", read(new File(r.loaded.dir, "style.css")));
        CardStore.Loaded edited = r.loaded;

        write("app.js", library + "function f( {\n");
        r = load();
        assertEquals("app.js", r.brokenFile);
        assertEquals(lines + 1, r.brokenLine);
        assertEquals(edited.fingerprint, r.loaded.fingerprint);
    }

    /** The page itself may be big too, with its scripts and pictures written into it. */
    @Test public void aCardWithABigPageLoads() throws IOException {
        char[] picture = new char[2 << 20];
        Arrays.fill(picture, 'A');
        write("index.html", INDEX.replace("<div id=\"card\">",
                "<div id=\"card\"><img src=\"data:image/png;base64," + new String(picture) + "\">"));
        CardStore.Result r = load();
        assertNull(r.brokenFile);
        assertNotNull(r.loaded);
    }

    /** A power cut can leave Broady's own copy empty or cut short: it is made again from the user's whole folder. */
    @Test public void aDamagedSnapshotIsMadeAgain() throws IOException {
        for (String name : new String[] {"app.js", "card.json", "index.html", "style.css"}) {
            for (int length : new int[] {0, 7}) {
                CardStore.Loaded first = load().loaded;
                try (RandomAccessFile f = new RandomAccessFile(new File(first.dir, name), "rw")) {
                    f.setLength(length);
                }
                CardStore.Result r = load();
                assertNull(name, r.brokenFile);
                assertEquals(name, first.fingerprint, r.loaded.fingerprint);
                assertEquals(name, first.fingerprint, CardStore.fingerprint(r.loaded.dir));
            }
        }
        File gone = new File(load().loaded.dir, "app.js");
        gone.delete();
        assertNotNull(load().loaded);
        assertTrue("a file the copy lost is back", gone.isFile());
    }

    /** With the user's folder broken as well there is nothing whole to show, and never the damaged copy. */
    @Test public void aDamagedSnapshotIsNeverTheLastWorkingVersion() throws IOException {
        CardStore.Loaded first = load().loaded;
        try (RandomAccessFile f = new RandomAccessFile(new File(first.dir, "app.js"), "rw")) {
            f.setLength(3);
        }
        write("app.js", "function f( {\n");
        CardStore.Result r = load();
        assertEquals("app.js", r.brokenFile);
        assertNull(r.loaded);
    }

    /** Making the copy again is not a change of the card's files, so a version that hung stays off. */
    @Test public void aVersionThatHungStaysOffWhenItsSnapshotIsMadeAgain() throws IOException {
        CardStore.Loaded first = load().loaded;
        new CardStore(snapshots).markHung(first);
        new File(first.dir, "app.js").delete();
        CardStore.Result r = load();
        assertTrue(r.hung);
        assertNull(r.loaded);
        assertTrue(load().hung);
    }

    /** The copy of a card whose folder is gone goes too; one whose folder is there stays. */
    @Test public void theSnapshotOfARemovedCardIsDeleted() throws IOException {
        CardStore.Loaded kept = load().loaded;
        File gone = new File(snapshots, "gone/" + kept.fingerprint);
        assertTrue(gone.mkdirs());
        Files.write(new File(gone, "app.js").toPath(), new byte[10]);
        new CardStore(snapshots).dropRemoved(live.getParentFile());
        assertFalse(new File(snapshots, "gone").exists());
        assertTrue(new File(kept.dir, "app.js").isFile());

        new CardStore(new File(snapshots, "none")).dropRemoved(live.getParentFile());
        new CardStore(snapshots).dropRemoved(new File(live, "no-cards-folder"));
        assertEquals(0, snapshots.list().length);
    }
}
