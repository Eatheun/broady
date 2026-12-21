package io.github.eatheun.broady.cards.custom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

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
}
