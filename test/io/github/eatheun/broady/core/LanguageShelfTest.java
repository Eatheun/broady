package io.github.eatheun.broady.core;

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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * Choosing, downloading, changing over to and removing languages, with an https server on this machine as the project. A
 * download runs when a test says so ({@link #network}), and {@link #start} is a new start of Broady.
 */
public class LanguageShelfTest implements LanguageShelf.App, LanguageShelf.Listener {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    @Rule public final HttpsHere server = new HttpsHere();
    private final ArrayDeque<Runnable> downloads = new ArrayDeque<>();
    private final List<String> told = new ArrayList<>(), logged = new ArrayList<>(), looked = new ArrayList<>();
    /** What reads files does it at once, or when a test says so ({@link #slowFiles}). */
    private final ArrayDeque<Runnable> reads = new ArrayDeque<>();
    private Executor files = Runnable::run;
    private SignedLists signed;
    private File dir;
    private byte[] own, brought;
    private LanguageShelf shelf;
    private String used = "", next = "", shown, unlettered = "";
    private Locale unit = Locale.US;
    private boolean waits, listRead;

    @Before public void project() throws Exception {
        signed = new SignedLists();
        dir = new File(folder.getRoot(), "languages");
        own = signed.list(5, "de", "eins", "in", "satu", "zh-CN", "yi");
        file("de", "eins");
        file("in", "satu");
        file("zh-CN", "yi");
    }

    // ---------- choosing ----------

    @Test public void aChosenLanguageIsDownloadedAndThenUsed() {
        start();
        is("de", "NONE [DOWNLOAD]");
        shelf.use("de");
        is("de", "LOADING [CHOSEN]");
        saved("", "de");
        assertNull("the texts are still the app's own", shown);
        told.clear();
        network();
        assertEquals("[changed de, came]", told.toString());
        assertNull("nothing changes by itself", shown);
        shelf.change();
        assertEquals("eins", shown);
        saved("de", "");
        is("de", "NONE [REMOVE, IN_USE]");
        is("", "NONE [USE]");
        assertFalse(waits);
        shelf.change();
        assertEquals("only once", 1, told.stream().filter("changedOver"::equals).count());
    }

    @Test public void aLanguageThatIsThereIsUsedAtOnce() {
        with("de");
        shelf.use("en");
        assertNull(shown);
        saved("en", "");
        is("de", "NONE [REMOVE, USE]");
        shelf.use("de");
        assertEquals("eins", shown);
        saved("de", "");
        assertTrue(downloads.isEmpty());
    }

    @Test public void theLastChoiceCounts() {
        start();
        shelf.use("de");
        shelf.use("in");
        is("de", "LOADING []");
        is("in", "LOADING [CHOSEN]");
        network();
        assertFalse("nobody waits for the first one", told.contains("came"));
        is("de", "NONE [REMOVE, USE]");
        network();
        shelf.change();
        assertEquals("satu", shown);
    }

    @Test public void choosingWhatIsThereEndsTheWait() {
        start();
        shelf.use("de");
        shelf.use("en");
        saved("en", "");
        network();
        shelf.change();
        assertNull(shown);
        saved("en", "");
    }

    @Test public void aChangeThatNoLongerCountsShowsNothing() {
        with("in");
        with("de");
        slowFiles();
        start();
        filesRead();
        server.reply(path("zh-CN"), new byte[0], 0);
        shelf.use("in");
        shelf.use("zh-CN");
        filesRead();
        network();
        assertEquals("eins", shown);
        saved("de", "zh-CN");
    }

    @Test public void aDamagedFileLeavesTheTextsAsTheyAre() throws Exception {
        with("in");
        with("de");
        damage("in");
        file("in", "not ours");
        shelf.use("in");
        network();
        assertEquals("eins", shown);
        saved("de", "in");
        is("in", "FAILED [AGAIN]");
    }

    // ---------- a new start ----------

    @Test public void aNewTimeBeforeTheLanguagesAreReadLosesNoChoice() {
        next = "de";
        slowFiles();
        start();
        shelf.again();
        saved("", "de");
        filesRead();
        is("de", "LOADING [CHOSEN]");
        assertEquals("one download", 1, downloads.size());
    }

    @Test public void aRestartInADownloadLosesNeitherLanguage() {
        with("in");
        shelf.use("de");
        saved("in", "de");
        downloads.clear();
        start();
        assertEquals("satu", shown);
        is("de", "LOADING [CHOSEN]");
        is("in", "NONE [REMOVE, IN_USE]");
        network();
        shelf.change();
        assertEquals("eins", shown);
        saved("de", "");
    }

    @Test public void whatCameIsUsedAtTheNextStart() {
        start();
        shelf.use("de");
        network();
        start();
        assertEquals("eins", shown);
        saved("de", "");
        assertTrue("nothing is fetched again", downloads.isEmpty());
    }

    @Test public void whatCameIsToldToANewScreenToo() {
        start();
        shelf.use("de");
        network();
        told.clear();
        shelf.begin();
        assertTrue(told.toString(), told.contains("came"));
    }

    @Test public void aDamagedFileIsDownloadedAgain() throws Exception {
        with("de");
        damage("de");
        start();
        assertNull("the app's own texts until then", shown);
        saved("", "de");
        is("de", "LOADING [CHOSEN]");
        network();
        shelf.change();
        assertEquals("eins", shown);
        shelf.use("en");
        damage("de");
        shelf.use("de");
        saved("en", "de");
        network();
        shelf.change();
        assertEquals("eins", shown);
    }

    @Test public void aChosenLanguageThatIsInNoListIsGivenUp() {
        next = "xx";
        start();
        saved("", "");
        used = "xx";
        start();
        saved("", "");
        assertNull(shown);
    }

    // ---------- what can go wrong ----------

    @Test public void withoutInternetTheChoiceIsKept() throws Exception {
        server.reply(path("de"), new byte[0], 0);
        start();
        shelf.use("de");
        network();
        is("de", "FAILED [AGAIN]");
        saved("", "de");
        assertTrue("it is tried again with a network", waits);
        assertTrue(logged.toString(), logged.get(0).startsWith("de was not downloaded: "));
        file("de", "eins");
        shelf.again();
        is("de", "LOADING [CHOSEN]");
        shelf.again();
        assertEquals("once at a time", 1, downloads.size());
        network();
        shelf.change();
        assertEquals("eins", shown);
    }

    @Test public void aNetworkThatComesInADownloadIsTriedOnceMore() {
        file("de", "not ours");
        start();
        shelf.use("de");
        shelf.again();
        shelf.again();
        network();
        is("de", "LOADING [CHOSEN]");
        network();
        is("de", "FAILED [AGAIN]");
        assertTrue("only once", downloads.isEmpty());
    }

    @Test public void theSecondTryOutlivesANewList() throws Exception {
        file("de", "not ours");
        start();
        shelf.use("de");
        shelf.again();
        list(signed.list(6, "de", "eins", "ta", "onru"));
        shelf.look();
        downloads.addFirst(downloads.removeLast());
        network();
        network();
        file("de", "eins");
        network();
        is("de", "NONE [REMOVE, USE]");
    }

    @Test public void onlyWhatIsStillWaitedForIsTriedOnceMore() {
        file("de", "not ours");
        start();
        shelf.use("de");
        shelf.again();
        shelf.use("in");
        network();
        is("de", "FAILED [AGAIN]");
        network();
        assertTrue(downloads.isEmpty());
    }

    @Test public void anotherFileIsRefusedAndCanBeTriedAgain() {
        file("de", "not ours");
        start();
        shelf.use("de");
        network();
        is("de", "FAILED [AGAIN]");
        assertEquals("[de was not downloaded: another file]", logged.toString());
        file("de", "eins");
        shelf.download("de");
        network();
        is("de", "NONE [REMOVE, USE]");
        assertTrue(told.contains("came"));
    }

    @Test public void aFullDiskLeavesEverythingAsItIs() throws Exception {
        start();
        Files.write(dir.toPath(), new byte[1]);
        shelf.use("de");
        network();
        is("de", "FAILED [AGAIN]");
        saved("", "de");
        assertNull(shown);
        assertTrue(dir.delete());
        shelf.download("de");
        network();
        shelf.change();
        assertEquals("eins", shown);
    }

    @Test public void aFailureOfAnEarlierChoiceIsForgotten() {
        file("de", "not ours");
        start();
        shelf.use("de");
        network();
        shelf.use("in");
        is("de", "NONE [DOWNLOAD]");
    }

    @Test public void withoutAListWhatIsThereStillWorks() {
        with("de");
        own = new byte[0];
        start();
        assertEquals("eins", shown);
        assertEquals("[de]", shelf.tags().toString());
        is("de", "NONE [REMOVE, IN_USE]");
    }

    // ---------- the list ----------

    @Test public void aNewLanguageIsOfferedWithoutAnUpdate() throws Exception {
        start();
        list(signed.list(6, "de", "eins", "ta", "onru"));
        told.clear();
        shelf.look();
        network();
        assertEquals("[listed]", told.toString());
        assertEquals("[de, ta]", shelf.tags().toString());
        shelf.look();
        assertTrue("not asked for again so soon", downloads.isEmpty());
    }

    @Test public void anOldListChangesNothing() throws Exception {
        start();
        list(signed.list(4, "ta", "onru"));
        told.clear();
        shelf.look();
        network();
        assertEquals("[]", told.toString());
        assertEquals("[de, in, zh-CN]", shelf.tags().toString());
        assertEquals("[the list was not fetched: an older list]", logged.toString());
        shelf.look();
        assertEquals("asked for again at the next look", 1, downloads.size());
    }

    @Test public void aNewListDoesNotEndADownload() throws Exception {
        start();
        shelf.use("de");
        list(signed.list(6, "de", "eins", "ta", "onru"));
        shelf.look();
        downloads.addFirst(downloads.removeLast());
        network();
        is("de", "LOADING [CHOSEN]");
        network();
        is("de", "NONE [REMOVE, USE]");
    }

    @Test public void theyStandByTheirOwnNames() throws Exception {
        String hash = SignedLists.hash("eins");
        own = signed.sign("5\n" + SignedLists.COMMIT + "\nde\tDeutsch\t" + hash + "\nin\tBahasa Indonesia\t" + hash
                + "\nja\t日本語\t" + hash + "\nru\tРусский\t" + hash + "\nzh-CN\t简体中文\t" + hash + "\n");
        start();
        assertEquals("[in, de, ru, ja, zh-CN]", shelf.tags().toString());
        assertEquals("Bahasa Indonesia", shelf.name("in"));
    }

    @Test public void aLanguageWithoutLettersIsLeftOut() {
        unlettered = "zh-CN";
        start();
        shelf.look();
        assertEquals("[de, in]", shelf.tags().toString());
        assertTrue("the screen is told", told.contains("listed"));
        assertEquals("[en, de, in]", offered(Collections.singletonMap("en", "English")));
    }

    @Test public void aChosenLanguageWithoutLettersIsGivenUp() {
        unlettered = "zh-CN";
        slowFiles();
        start();
        filesRead();
        shelf.onScreen();
        shelf.use("zh-CN");
        saved("", "zh-CN");
        filesRead();
        saved("", "");
        assertFalse(shelf.chosen());
        assertFalse(waits);
        network();
        assertFalse(told.contains("came"));
        assertNull(shown);
    }

    @Test public void oneWithoutLettersThatCameBeforeTheCheckIsNotUsed() {
        unlettered = "zh-CN";
        slowFiles();
        start();
        filesRead();
        shelf.onScreen();
        shelf.use("zh-CN");
        network();
        shelf.change();
        filesRead();
        assertNull(shown);
        saved("", "");
        assertFalse(told.contains("changedOver"));
    }

    @Test public void theLettersAreLookedAtOnlyForAScreen() {
        start();
        assertEquals("a start opens no large fonts", "[]", looked.toString());
        shelf.onScreen();
        assertEquals("[de, in, zh-CN]", looked.toString());
        told.clear();
        shelf.onScreen();
        assertEquals("once for each language", 3, looked.size());
        assertEquals("nothing is made again when all of them stay", "[]", told.toString());
    }

    @Test public void aScreenMayComeBeforeTheLanguagesAreRead() {
        unlettered = "in";
        shelf = new LanguageShelf(dir, this, Runnable::run, downloads::add, Runnable::run);
        shelf.load();
        shelf.onScreen();
        shelf.begin();
        assertEquals("[de, zh-CN]", shelf.tags().toString());
    }

    // ---------- the first start ----------

    @Test public void theLanguageOfTheUnitIsOfferedFirst() {
        Map<String, String> inApp = Collections.singletonMap("en", "English");
        start();
        assertEquals("English for a unit in it", "[en, de, in, zh-CN]", offered(inApp));
        unit = Locale.forLanguageTag("zh-CN");
        assertEquals("[zh-CN, en, de, in]", offered(inApp));
        unit = Locale.forLanguageTag("th-TH");
        assertEquals("English for a unit in none of them", "[en, de, in, zh-CN]", offered(inApp));
    }

    @Test public void itSaysWhenItWasReadWhichThereAre() {
        shelf = new LanguageShelf(dir, this, Runnable::run, downloads::add, Runnable::run);
        shelf.load();
        assertFalse("a screen would show English alone", shelf.known());
        shelf.begin();
        assertFalse("nothing needs it yet", shelf.known());
        shelf.onScreen();
        assertTrue(shelf.known());
    }

    @Test public void aStartInALanguageOfTheAppReadsNoList() {
        startAlone();
        used = "en";
        startAlone();
        assertFalse(shelf.known());
        assertFalse("neither the list nor its signature is looked at", listRead);
        shelf.prepare();
        assertTrue(shelf.known());
        assertTrue(listRead);
        assertEquals("[de, in, zh-CN]", tags());
    }

    @Test public void aStartReadsTheListForWhatIsWaitedFor() {
        next = "de";
        startAlone();
        is("de", "LOADING [CHOSEN]");
        network();
        startAlone();
        assertEquals("eins", shown);
        assertTrue("a newer file of it may be due", shelf.known());
    }

    @Test public void theLanguagePageAsksForTheListAlsoBeforeItWasRead() throws Exception {
        startAlone();
        list(signed.list(6, "de", "eins", "ta", "onru"));
        shelf.look();
        assertEquals("[de, in, zh-CN]", tags());
        network();
        assertEquals("[de, ta]", tags());
    }

    @Test public void aPageOpenedWhileTheListIsReadIsToldOnceAllAreThere() {
        with("in");
        shelf.use("en");
        slowFiles();
        startAlone();
        filesRead();
        shelf.prepare();
        shelf.look();
        assertFalse("nothing says yet that there are no others", shelf.known());
        assertEquals("[]", tags());
        is("en", "NONE [IN_USE]");
        assertEquals("[]", told.toString());
        filesRead();
        assertTrue("the page is made again", told.contains("listed"));
        assertEquals("[de, in, zh-CN]", tags());
        is("en", "NONE [IN_USE]");
        is("in", "NONE [REMOVE, USE]");
        is("de", "NONE [DOWNLOAD]");
        assertEquals("the newest list is asked for once", 1, downloads.size());
    }

    @Test public void aUnitInALanguageThatIsNotThereChangesNothingBeforeTheListWasRead() {
        with("de");
        shelf.use("");
        startAlone();
        unit = Locale.FRANCE;
        assertTrue(shelf.unitChanged());
        assertNull("the app's own texts stay", shown);
        saved("", "");
        assertEquals("the screens are built once, as for any new locale of the unit", "[changedOver]", told.toString());
        assertTrue("nothing is downloaded", downloads.isEmpty());
        assertFalse(waits);
        assertFalse("the list is still not needed", shelf.known());
        used = "en";
        startAlone();
        unit = Locale.GERMANY;
        assertFalse("a chosen language does not follow", shelf.unitChanged());
        assertNull(shown);
        assertEquals("[]", told.toString());
    }

    @Test public void aUnitInAKeptLanguageIsFollowedBeforeTheListWasRead() {
        with("de");
        shelf.use("");
        startAlone();
        assertNull(shown);
        assertFalse(shelf.known());
        unit = Locale.GERMANY;
        assertTrue(shelf.unitChanged());
        assertEquals("eins", shown);
        assertEquals("the screens are built once", 1, Collections.frequency(told, "changedOver"));
        assertTrue("its file is the newest", downloads.isEmpty());
    }

    @Test public void aUnitInAnOlderKeptLanguageGetsItsNewerFileBeforeTheListWasRead() throws Exception {
        with("de");
        shelf.use("");
        own = signed.list(6, "de", "zwei", "in", "satu");
        file("de", "zwei");
        startAlone();
        assertNull(shown);
        assertFalse(shelf.known());
        unit = Locale.GERMANY;
        assertTrue(shelf.unitChanged());
        assertEquals("the older texts until then", "eins", shown);
        assertTrue(waits);
        assertEquals(1, downloads.size());
        network();
        shelf.change();
        assertEquals("zwei", shown);
        saved("", "");
        assertFalse(waits);
    }

    @Test public void withoutAListItIsKnownThatThereIsNone() {
        own = new byte[0];
        start();
        assertTrue("English is offered alone", shelf.known());
        assertEquals("[en]", offered(Collections.singletonMap("en", "English")));
    }

    @Test public void onlyWhatIsNotHereIsDownloaded() {
        with("de");
        assertTrue(shelf.here("en"));
        assertTrue(shelf.here("de"));
        assertFalse(shelf.here("in"));
    }

    @Test public void aLanguageIsChosenOnceItIsAskedFor() {
        start();
        assertFalse(shelf.chosen());
        shelf.use("de");
        assertTrue("it is on its way", shelf.chosen());
        start();
        assertTrue("after a restart too", shelf.chosen());
        shelf.use("en");
        assertTrue(shelf.chosen());
    }

    @Test public void whoeverPicksAnotherOneIsNotChangedOver() {
        start();
        shelf.use("de");
        shelf.waitForNone();
        saved("", "");
        network();
        assertFalse(told.contains("came"));
        is("de", "NONE [REMOVE, USE]");
    }

    @Test public void aChangeThatIsQueuedEndsWithAnotherPick() {
        slowFiles();
        start();
        filesRead();
        shelf.use("en");
        shelf.waitForNone();
        filesRead();
        saved("", "");
        assertFalse(told.contains("changedOver"));
        shelf.use("de");
        network();
        shelf.change();
        shelf.waitForNone();
        filesRead();
        assertNull(shown);
        saved("", "");
        assertFalse(shelf.chosen());
        shelf.use("de");
        filesRead();
        assertEquals("the next choice counts", "eins", shown);
        saved("de", "");
    }

    // ---------- a newer file ----------

    @Test public void theLanguageInUseIsUpdatedByItself() throws Exception {
        with("de");
        own = signed.list(6, "de", "zwei", "in", "satu");
        file("de", "zwei");
        start();
        assertEquals("eins", shown);
        is("de", "LOADING [IN_USE]");
        network();
        shelf.change();
        assertEquals("zwei", shown);
        saved("de", "");
    }

    @Test public void anUpdateThatFailsByItselfIsNoAlarm() throws Exception {
        with("de");
        own = signed.list(6, "de", "zwei", "in", "satu");
        start();
        network();
        is("de", "UPDATE [IN_USE, UPDATE]");
        assertTrue(waits);
        shelf.download("de");
        network();
        is("de", "FAILED [IN_USE, AGAIN]");
        assertEquals("eins", shown);
    }

    @Test public void anotherLanguageIsUpdatedWhenAsked() throws Exception {
        with("de");
        shelf.use("en");
        own = signed.list(6, "de", "zwei", "in", "satu");
        start();
        assertTrue("not by itself", downloads.isEmpty());
        is("de", "UPDATE [REMOVE, UPDATE]");
        shelf.download("de");
        network();
        is("de", "FAILED [REMOVE, USE]");
        shelf.use("de");
        assertEquals("the older file works", "eins", shown);
        file("de", "zwei");
        shelf.use("en");
        shelf.download("de");
        network();
        is("de", "NONE [REMOVE, USE]");
        saved("en", "");
        assertFalse("it was not chosen", told.contains("came") && !next.isEmpty());
    }

    @Test public void anUpdateDoesNotEndTheWaitForAnother() throws Exception {
        with("de");
        own = signed.list(6, "de", "zwei", "in", "satu");
        file("de", "zwei");
        start();
        shelf.use("in");
        network();
        shelf.change();
        assertEquals("zwei", shown);
        saved("de", "in");
        network();
        shelf.change();
        assertEquals("satu", shown);
        saved("in", "");
    }

    // ---------- removing ----------

    @Test public void aRemovedLanguageCanBeDownloadedAgain() {
        with("de");
        shelf.use("en");
        told.clear();
        shelf.remove("de");
        assertNull(LanguageStore.read(dir, "de"));
        is("de", "NONE [DOWNLOAD]");
        assertTrue(told.contains("changed de"));
        assertFalse("the one in use stays", told.contains("changedOver"));
        saved("en", "");
    }

    @Test public void afterTheOneInUseBroadyFollowsTheUnit() {
        with("in");
        shelf.use("de");
        shelf.remove("in");
        assertNull(shown);
        saved("", "de");
        is("", "NONE [IN_USE]");
        is("in", "NONE [DOWNLOAD]");
        network();
        shelf.change();
        assertEquals("the one waited for still comes", "eins", shown);
    }

    @Test public void oneThatIsInNoListIsGone() throws Exception {
        with("de");
        own = signed.list(6, "in", "satu");
        start();
        assertEquals("eins", shown);
        assertEquals("[de, in]", tags());
        shelf.remove("de");
        assertEquals("[in]", tags());
        assertNull(shown);
    }

    // ---------- following the unit ----------

    @Test public void aKeptLanguageIsUsedForAUnitInIt() {
        with("de");
        shelf.use("en");
        unit = Locale.GERMANY;
        shelf.use("");
        assertEquals("eins", shown);
        assertEquals("de", shelf.followed());
        is("", "NONE [IN_USE]");
        is("de", "NONE [REMOVE, USE]");
        unit = Locale.US;
        told.clear();
        assertTrue(shelf.unitChanged());
        assertNull(shown);
        assertNull(shelf.followed());
        assertEquals("the screens are built once", 1, Collections.frequency(told, "changedOver"));
        told.clear();
        assertFalse(shelf.unitChanged());
        assertEquals("nothing else to change", "[]", told.toString());
    }

    @Test public void aRemovedLanguageIsNotFollowed() {
        unit = Locale.GERMANY;
        with("de");
        shelf.use("");
        shelf.remove("de");
        assertNull(shown);
        assertTrue("and not downloaded either", downloads.isEmpty());
    }

    @Test public void aChosenLanguageDoesNotFollowTheUnit() {
        with("de");
        unit = new Locale("in", "ID");
        assertFalse(shelf.unitChanged());
        assertEquals("eins", shown);
    }

    @Test public void aUnitInTraditionalChineseStaysInEnglish() {
        with("zh-CN");
        unit = Locale.TAIWAN;
        shelf.use("");
        assertNull(shown);
        unit = Locale.CHINA;
        shelf.unitChanged();
        assertEquals("yi", shown);
    }

    // ---------- Indonesian, which was in the app before ----------

    @Test public void whoeverChoseIndonesianKeepsItWithoutInternet() {
        brought = bytes("satu");
        used = "in";
        start();
        assertEquals("satu", shown);
        saved("in", "");
        is("in", "NONE [REMOVE, IN_USE]");
        assertEquals("[]", server.asked.toString());
        assertTrue(downloads.isEmpty());
    }

    @Test public void whoeverFollowedAUnitInIndonesianKeepsItToo() {
        brought = bytes("satu");
        unit = new Locale("in", "ID");
        start();
        assertEquals("satu", shown);
        saved("", "");
        shelf.remove("in");
        start();
        assertNull("it does not come back once removed", shown);
    }

    @Test public void aFullDiskAtTheFirstStartDoesNotLoseIt() {
        brought = bytes("satu");
        unit = new Locale("in", "ID");
        File free = dir;
        // The folder can be made, and no file in it: a folder has the name the file is written under.
        dir = new File(free.getPath()) {
            @Override public boolean mkdirs() {
                boolean made = super.mkdirs();
                return new File(this, "in.part").mkdir() && made;
            }
        };
        start();
        assertNull(shown);
        assertEquals("[in was not taken over: FileNotFoundException]", logged.toString());
        dir = free;
        start();
        assertEquals("satu", shown);
        saved("", "");
    }

    @Test public void nobodyElseGetsIt() {
        brought = bytes("satu");
        start();
        assertNull(LanguageStore.read(dir, "in"));
        used = "de";
        start();
        assertNull(LanguageStore.read(dir, "in"));
    }

    @Test public void theFileBroughtAlongIsCheckedLikeADownload() {
        brought = bytes("not ours");
        used = "in";
        start();
        assertNull(shown);
        assertEquals("[in was not taken over: another file]", logged.toString());
        saved("", "in");
        network();
        shelf.change();
        assertEquals("satu", shown);
    }

    // ---------- the unit, the project and the screens ----------

    /** A new start of Broady, and Settings opened. */
    private void start() {
        startAlone();
        shelf.prepare();
    }

    private void startAlone() {
        told.clear();
        logged.clear();
        shown = "nothing yet";
        shelf = new LanguageShelf(dir, this, files, downloads::add, Runnable::run);
        shelf.load();
        shelf.listen(this);
        shelf.begin();
    }

    /** Broady is in this language, which was downloaded. */
    private void with(String tag) {
        start();
        shelf.use(tag);
        network();
        shelf.change();
        saved(tag, "");
        told.clear();
        logged.clear();
    }

    /** From now on files are read only at {@link #filesRead}. */
    private void slowFiles() {
        files = reads::add;
    }

    private void filesRead() {
        while (!reads.isEmpty()) reads.remove().run();
    }

    /** The oldest request that is open gets its answer. */
    private void network() {
        downloads.remove().run();
    }

    private void is(String tag, String row) {
        LanguageRow r = shelf.row(tag);
        assertEquals(tag, row, r.line + " " + r.ends);
    }

    private void saved(String used, String next) {
        assertEquals(Arrays.asList(used, next), Arrays.asList(this.used, this.next));
    }

    private String offered(Map<String, String> inApp) {
        return shelf.offered(inApp).toString();
    }

    private String tags() {
        List<String> tags = shelf.tags();
        tags.sort(null);
        return tags.toString();
    }

    private void list(byte[] list) {
        server.reply("/main/languages.list", list, list.length);
    }

    private void file(String tag, String text) {
        server.reply(path(tag), bytes(text), bytes(text).length);
    }

    private static String path(String tag) {
        return "/" + SignedLists.COMMIT + "/languages/" + tag + ".properties";
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private void damage(String tag) throws Exception {
        File file = new File(dir, tag);
        byte[] all = Files.readAllBytes(file.toPath());
        all[all.length - 1] ^= 1;
        Files.write(file.toPath(), all);
    }

    @Override public String used() {
        return used;
    }

    @Override public String next() {
        return next;
    }

    @Override public void save(String used, String next) {
        this.used = used;
        this.next = next;
    }

    @Override public Locale unit() {
        return unit;
    }

    @Override public boolean has(String tag) {
        return tag.equals("en");
    }

    @Override public boolean draws(String tag, String name) {
        looked.add(tag);
        return !tag.equals(unlettered);
    }

    @Override public byte[] brought() {
        return brought;
    }

    @Override public LanguageDownloads downloads(File dir) throws Exception {
        listRead = true;
        return new LanguageDownloads(dir, new String(own, StandardCharsets.UTF_8), server.address("/"), signed.key);
    }

    @Override public Runnable texts(byte[] file) {
        return () -> shown = file == null ? null : new String(file, StandardCharsets.UTF_8);
    }

    @Override public void waits(boolean on) {
        waits = on;
    }

    @Override public void log(String what) {
        logged.add(what);
    }

    @Override public void listed() {
        told.add("listed");
    }

    @Override public void changed(String tag) {
        told.add("changed " + tag);
    }

    @Override public void came() {
        told.add("came");
    }

    @Override public void changedOver() {
        told.add("changedOver");
    }
}
