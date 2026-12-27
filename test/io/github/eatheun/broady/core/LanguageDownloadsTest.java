package io.github.eatheun.broady.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;

/**
 * Which list counts and when a language is downloaded, against an https server on this machine. A new
 * {@link LanguageDownloads} with another list of its own stands for an update of Broady.
 */
public class LanguageDownloadsTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    @Rule public final HttpsHere server = new HttpsHere();
    private SignedLists signed;
    private File dir;

    @Before public void start() throws Exception {
        signed = new SignedLists();
        dir = new File(folder.getRoot(), "languages");
    }

    @Test public void theOwnListIsThereWithNoInternet() throws Exception {
        LanguageDownloads d = broady(5, "de", "eins");
        assertEquals(5, d.list().number);
        assertTrue(d.due("de"));
        assertEquals("nothing is fetched by itself", "[]", server.asked.toString());
        assertFalse(dir.exists());
    }

    @Test public void aNewLanguageComesWithoutAnUpdate() throws Exception {
        LanguageDownloads d = broady(5, "de", "eins");
        assertEquals("not in the list", d.get("ta"));
        assertNull(fetch(d, signed.list(6, "de", "eins", "ta", "onru")));
        assertTrue(d.due("ta"));
        file("ta", "onru");
        assertNull(d.get("ta"));
        kept("ta", "onru");
        assertFalse(d.due("ta"));
    }

    @Test public void aFetchedListIsKept() throws Exception {
        assertNull(fetch(broady(5, "de", "eins"), signed.list(6, "de", "eins", "ta", "onru")));
        LanguageDownloads later = broady(5, "de", "eins");
        assertEquals(6, later.list().number);
        assertTrue(later.list().languages.containsKey("ta"));
        assertEquals("an update brings a newer list", 7, broady(7, "de", "eins").list().number);
        assertEquals("or an older one", 6, broady(5, "de", "eins").list().number);
    }

    @Test public void aFileTheListDoesNotNameIsRefused() throws Exception {
        LanguageDownloads d = broady(5, "de", "eins");
        file("de", "another");
        assertEquals("another file", d.get("de"));
        assertNull(LanguageStore.read(dir, "de"));
        assertTrue(d.due("de"));
    }

    @Test public void aChangedFileWaitsForTheNextVersion() throws Exception {
        LanguageDownloads d = withGerman(5, "eins");
        assertNull(fetch(d, signed.list(6, "de", "zwei")));
        assertFalse(d.due("de"));
        assertNull(d.get("de"));
        kept("de", "eins");
        assertFalse("also after a new start", broady(5, "de", "eins").due("de"));
        assertEquals("only the first file was asked for", 1, Collections.frequency(server.asked, path("de")));
    }

    @Test public void aChangedFileComesWithTheNextVersion() throws Exception {
        withGerman(5, "eins");
        LanguageDownloads updated = broady(6, "de", "zwei");
        assertTrue(updated.due("de"));
        file("de", "zwei");
        kept("de", "eins");
        assertNull(updated.get("de"));
        kept("de", "zwei");
        assertFalse(updated.due("de"));
    }

    /** The kept file, the list of the update and the one fetched after it each have another text. */
    @Test public void anUpdateBringsItsOwnFileAndNoNewerOne() throws Exception {
        withGerman(5, "eins");
        LanguageDownloads updated = broady(6, "de", "zwei");
        assertNull(fetch(updated, signed.list(7, "de", "drei")));
        assertTrue(updated.due("de"));
        file("de", "zwei");
        assertNull(updated.get("de"));
        kept("de", "zwei");
        assertFalse(updated.due("de"));
        assertNull(updated.get("de"));
        kept("de", "zwei");
        assertFalse("also after a new start", broady(6, "de", "zwei").due("de"));
        LanguageDownloads next = broady(7, "de", "drei");
        assertTrue(next.due("de"));
        file("de", "drei");
        assertNull(next.get("de"));
        kept("de", "drei");
    }

    @Test public void eachFileComesFromTheCommitOfTheListThatNamesIt() throws Exception {
        withGerman(5, "eins");
        LanguageDownloads updated = broady(6, "de", "zwei");
        signed.commit = "89abcdef0123456789abcdef0123456789abcdef";
        assertNull(fetch(updated, signed.list(7, "de", "zwei", "ta", "onru")));
        file("de", "zwei");
        assertNull(updated.get("de"));
        kept("de", "zwei");
        byte[] tamil = "onru".getBytes(StandardCharsets.UTF_8);
        server.reply("/" + signed.commit + "/languages/ta.properties", tamil, tamil.length);
        assertNull(updated.get("ta"));
        kept("ta", "onru");
    }

    /** An update with the same file is no reason to take one that is corrected later, while that version is in use. */
    @Test public void anUpdateWithoutAChangedFileChangesNothing() throws Exception {
        withGerman(5, "eins");
        LanguageDownloads updated = broady(6, "de", "eins");
        assertFalse(updated.due("de"));
        assertNull(fetch(updated, signed.list(7, "de", "zwei")));
        assertFalse(updated.due("de"));
        assertTrue("the version after it brings it", broady(7, "de", "zwei").due("de"));
    }

    /** The language came from a fetched list, and a list after that one has yet another file. */
    @Test public void aNewLanguageThatIsCorrectedWaitsToo() throws Exception {
        LanguageDownloads d = broady(5, "de", "eins");
        assertNull(fetch(d, signed.list(6, "de", "zwei")));
        file("de", "zwei");
        assertNull(d.get("de"));
        assertNull(fetch(d, signed.list(7, "de", "drei")));
        assertFalse(d.due("de"));
        assertFalse("an update with a list from before", broady(6, "de", "zwei").due("de"));
        assertTrue(broady(7, "de", "drei").due("de"));
    }

    /** The version of Broady has a corrected file, and a list after it went back to the one that is kept. */
    @Test public void aCorrectionThatWasTakenBackIsNotDownloaded() throws Exception {
        withGerman(5, "eins");
        LanguageDownloads updated = broady(6, "de", "zwei");
        assertNull(fetch(updated, signed.list(7, "de", "eins")));
        assertFalse(updated.due("de"));
    }

    /** The language came from a fetched list, newer than the one the next version of Broady comes with. */
    @Test public void anUpdateWithAnOlderListChangesNothing() throws Exception {
        LanguageDownloads d = broady(5, "de", "eins");
        assertNull(fetch(d, signed.list(7, "de", "zwei")));
        file("de", "zwei");
        assertNull(d.get("de"));
        kept("de", "zwei");
        LanguageDownloads updated = broady(6, "de", "eins");
        assertEquals(7, updated.list().number);
        assertFalse(updated.due("de"));
    }

    @Test public void aRemovedLanguageStaysWhereItIsKept() throws Exception {
        LanguageDownloads d = withGerman(5, "eins");
        assertNull(fetch(d, signed.list(6, "ta", "onru")));
        assertFalse(d.due("de"));
        assertEquals("not in the list", d.get("de"));
        kept("de", "eins");
        assertFalse(broady(6, "ta", "onru").due("de"));
        kept("de", "eins");
    }

    @Test public void anOlderListIsRefused() throws Exception {
        LanguageDownloads d = broady(5, "de", "eins");
        assertEquals("an older list", fetch(d, signed.list(4, "de", "eins", "ta", "onru")));
        assertNull(fetch(d, signed.list(7, "de", "eins", "ta", "onru")));
        assertEquals("an older list", fetch(d, signed.list(6, "de", "eins")));
        assertEquals(7, d.list().number);
        assertEquals("also after a new start", "an older list", fetch(broady(5, "de", "eins"), signed.list(6, "de", "eins")));
    }

    @Test public void theSameListAgainIsNoFailure() throws Exception {
        LanguageDownloads d = broady(5, "de", "eins");
        assertNull(fetch(d, signed.list(5, "de", "eins")));
        assertFalse("nothing is written", dir.exists());
    }

    @Test public void aListWithAWrongSignatureChangesNothing() throws Exception {
        LanguageDownloads d = broady(5, "de", "eins");
        assertEquals("wrong signature", fetch(d, new SignedLists().list(6, "de", "zwei")));
        assertEquals(5, d.list().number);
        assertFalse(dir.exists());
        byte[] large = new byte[LanguageList.MAX_BYTES + 1];
        assertEquals("too large", fetch(d, large));
        assertEquals("HTTP 404", new LanguageDownloads(dir, text(signed.list(5, "de", "eins")), server.address("/none/"),
                signed.key).fetch());
    }

    @Test public void aDamagedListLeavesTheOwnOne() throws Exception {
        LanguageDownloads d = broady(5, "de", "eins");
        assertNull(fetch(d, signed.list(6, "de", "zwei")));
        file("de", "zwei");
        assertNull(d.get("de"));
        File kept = new File(dir, "list");
        byte[] all = Files.readAllBytes(kept.toPath());
        all[all.length / 2] ^= 1;
        Files.write(kept.toPath(), all);
        LanguageDownloads later = broady(5, "de", "eins");
        assertEquals(5, later.list().number);
        assertFalse("the newer file stays", later.due("de"));
    }

    /** The next version takes another key: what was signed with the lost one counts no more, however high its number. */
    @Test public void aNewKeyEndsWhatTheOldOneSigned() throws Exception {
        LanguageDownloads d = broady(5, "de", "eins");
        byte[] old = signed.list(999_999_999, "de", "not ours");
        assertNull(fetch(d, old));
        signed = new SignedLists();
        LanguageDownloads updated = broady(6, "de", "eins");
        assertEquals(6, updated.list().number);
        assertEquals("wrong signature", fetch(updated, old));
        assertEquals(6, updated.list().number);
    }

    /** Broady with a list of its own, its languages as in {@link SignedLists#list}. */
    private LanguageDownloads broady(int number, String... languages) throws Exception {
        return new LanguageDownloads(dir, text(signed.list(number, languages)), server.address("/"), signed.key);
    }

    private LanguageDownloads withGerman(int number, String text) throws Exception {
        LanguageDownloads d = broady(number, "de", text);
        file("de", text);
        assertNull(d.get("de"));
        kept("de", text);
        return d;
    }

    /** What asking the project for its list says when it has this one. */
    private String fetch(LanguageDownloads d, byte[] list) {
        server.reply("/main/languages.list", list, list.length);
        return d.fetch();
    }

    /** The project has this file for a language at the commit its lists name. */
    private void file(String tag, String text) {
        byte[] file = text.getBytes(StandardCharsets.UTF_8);
        server.reply(path(tag), file, file.length);
    }

    private static String path(String tag) {
        return "/" + SignedLists.COMMIT + "/languages/" + tag + ".properties";
    }

    private void kept(String tag, String text) {
        assertArrayEquals(text.getBytes(StandardCharsets.UTF_8), LanguageStore.read(dir, tag).file);
    }

    private static String text(byte[] list) {
        return new String(list, StandardCharsets.UTF_8);
    }
}
