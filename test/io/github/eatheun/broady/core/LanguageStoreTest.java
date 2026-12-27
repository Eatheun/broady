package io.github.eatheun.broady.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.sun.net.httpserver.HttpServer;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

/** A language is downloaded over https from a server on this machine, which misbehaves, and kept in a folder that is damaged. */
public class LanguageStoreTest {
    private static final byte[] FILE = "cancel=Batal\n".getBytes(StandardCharsets.UTF_8);
    private static final String HASH = "0c8f95497c79c16eb31e32d204925051064291aa568a62fead265c49566a97d2";
    private static final byte[] NEWER = "cancel=Batalkan\n".getBytes(StandardCharsets.UTF_8);
    private static final String NEWER_HASH = "7e712c7dd0549887c3ff9fe8590a3d20407fa656abced8d906e090985846238f";

    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    @Rule public final HttpsHere server = new HttpsHere();
    private File dir;

    @Before public void start() {
        // Not there yet, as on a unit that never had a language.
        dir = new File(folder.getRoot(), "languages");
    }

    @Test public void theFileTheListNamesIsKept() throws Exception {
        server.reply("/in", FILE, FILE.length);
        assertNull(get("/in", HASH));
        kept(FILE, HASH, 7);
        assertArrayEquals(new String[] {"in"}, dir.list());
        assertNull("another language", LanguageStore.read(dir, "de"));
    }

    @Test public void anotherFileIsRefusedAndTheKeptOneStays() throws Exception {
        LanguageStore.save(dir, language(HASH), 7, FILE);
        server.reply("/in", NEWER, NEWER.length);
        assertEquals("another file", get("/in", HASH));
        keptAlone();
    }

    @Test public void aNewerFileTakesThePlaceOfTheKeptOne() throws Exception {
        LanguageStore.save(dir, language(HASH), 7, FILE);
        server.reply("/in", NEWER, NEWER.length);
        assertNull(LanguageStore.get(dir, language(NEWER_HASH), 8, server.address("/in")));
        kept(NEWER, NEWER_HASH, 8);
        assertArrayEquals(new String[] {"in"}, dir.list());
    }

    @Test public void aFileThatIsTooLargeIsRefused() throws Exception {
        LanguageStore.save(dir, language(HASH), 7, FILE);
        byte[] large = new byte[LanguageStore.MAX_BYTES + 1];
        server.reply("/told", large, large.length);
        assertEquals("too large", get("/told", HASH));
        // The size is not told, so it is found out while the reply comes in.
        server.reply("/untold", large, 0);
        assertEquals("too large", get("/untold", HASH));
        keptAlone();
    }

    @Test public void aDownloadBrokenOffHalfwayIsRefused() throws Exception {
        LanguageStore.save(dir, language(HASH), 7, FILE);
        server.reply("/in", Arrays.copyOf(FILE, FILE.length / 2), FILE.length);
        assertTrue(get("/in", HASH) != null);
        keptAlone();
    }

    @Test public void onlyHttpsIsAsked() throws Exception {
        HttpServer plain = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.serve(plain, "/in", FILE, FILE.length, null);
        plain.start();
        try {
            String there = "http://127.0.0.1:" + plain.getAddress().getPort() + "/in";
            assertEquals("not https", getAt(there, HASH));
            assertEquals("[]", server.asked.toString());
            server.redirect("/moved", there);
            assertEquals("redirect to http", get("/moved", HASH));
            assertEquals("[/moved]", server.asked.toString());
        } finally {
            plain.stop(0);
        }
        assertFalse(dir.exists());
    }

    @Test public void whyItFailedNeverHoldsTheAddress() throws Exception {
        assertEquals("HTTP 404", get("/nowhere", HASH));
        assertEquals("ConnectException", getAt("https://127.0.0.1:1/in", HASH));
        assertEquals("MalformedURLException", getAt("https://127.0.0.1:port/in", HASH));
    }

    @Test public void aFolderThatCannotBeWrittenIsAFailure() throws Exception {
        Files.write(dir.toPath(), FILE);
        server.reply("/in", FILE, FILE.length);
        assertEquals("FileNotFoundException", get("/in", HASH));
        assertNull(LanguageStore.read(dir, "in"));
    }

    @Test public void aMissingFileIsNone() {
        assertNull(LanguageStore.read(dir, "in"));
    }

    @Test public void aDamagedOrHalfFileIsNone() throws Exception {
        LanguageStore.save(dir, language(HASH), 7, FILE);
        File kept = new File(dir, "in");
        byte[] whole = Files.readAllBytes(kept.toPath());
        for (int length = 0; length < whole.length; length++) {
            Files.write(kept.toPath(), Arrays.copyOf(whole, length));
            assertNull(length + " bytes", LanguageStore.read(dir, "in"));
        }
        for (int at = 0; at < whole.length; at++) {
            byte[] damaged = whole.clone();
            damaged[at] ^= 1;
            Files.write(kept.toPath(), damaged);
            assertNull("byte " + at, LanguageStore.read(dir, "in"));
        }
        Files.write(kept.toPath(), new byte[1 << 20]);
        assertNull("far too large", LanguageStore.read(dir, "in"));
        Files.write(kept.toPath(), whole);
        kept(FILE, HASH, 7);
    }

    /** What a power cut leaves while a file is written is never read, and the next download writes over it. */
    @Test public void aHalfWrittenFileIsNotTaken() throws Exception {
        assertTrue(dir.mkdirs());
        Files.write(new File(dir, "in.part").toPath(), HASH.getBytes(StandardCharsets.US_ASCII));
        assertNull(LanguageStore.read(dir, "in"));
        LanguageStore.save(dir, language(HASH), 7, FILE);
        keptAlone();
    }

    private void keptAlone() {
        kept(FILE, HASH, 7);
        assertArrayEquals("nothing is left over", new String[] {"in"}, dir.list());
    }

    private void kept(byte[] file, String hash, int number) {
        LanguageStore.Kept kept = LanguageStore.read(dir, "in");
        assertArrayEquals(file, kept.file);
        assertEquals(hash, kept.sha256);
        assertEquals(number, kept.number);
    }

    private static LanguageList.Language language(String hash) {
        return new LanguageList.Language("in", "Bahasa Indonesia", hash);
    }

    private String get(String path, String hash) {
        return getAt(server.address(path), hash);
    }

    /** Why the download failed, or null. */
    private String getAt(String address, String hash) {
        return LanguageStore.get(dir, language(hash), 7, address);
    }
}
