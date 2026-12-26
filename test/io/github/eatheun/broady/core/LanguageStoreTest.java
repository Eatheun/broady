package io.github.eatheun.broady.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.KeyStore;
import java.util.Arrays;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;

/** A language is downloaded over https from a server on this machine, which misbehaves, and kept in a folder that is damaged. */
public class LanguageStoreTest {
    private static final byte[] FILE = "cancel=Batal\n".getBytes(StandardCharsets.UTF_8);
    private static final String HASH = "0c8f95497c79c16eb31e32d204925051064291aa568a62fead265c49566a97d2";
    private static final byte[] NEWER = "cancel=Batalkan\n".getBytes(StandardCharsets.UTF_8);
    private static final String NEWER_HASH = "7e712c7dd0549887c3ff9fe8590a3d20407fa656abced8d906e090985846238f";
    private static final char[] PASS = "only for this test".toCharArray();

    @ClassRule public static final TemporaryFolder KEYS = new TemporaryFolder();
    private static SSLContext tls;

    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    private final AtomicInteger requests = new AtomicInteger();
    private SSLSocketFactory before;
    private HttpsServer server;
    private File dir;

    /** A certificate for this machine alone, made for this run. */
    @BeforeClass public static void certificate() throws Exception {
        File keys = new File(KEYS.getRoot(), "keys");
        Process p = new ProcessBuilder(System.getProperty("java.home") + "/bin/keytool", "-genkeypair", "-alias", "test",
                "-keyalg", "EC", "-dname", "CN=test", "-ext", "san=ip:127.0.0.1", "-storetype", "PKCS12",
                "-keystore", keys.getPath(), "-storepass", new String(PASS)).redirectErrorStream(true).start();
        while (p.getInputStream().read() >= 0) { }
        assertEquals(0, p.waitFor());
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream in = new FileInputStream(keys)) {
            store.load(in, PASS);
        }
        KeyManagerFactory own = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        own.init(store, PASS);
        TrustManagerFactory trusted = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trusted.init(store);
        tls = SSLContext.getInstance("TLS");
        tls.init(own.getKeyManagers(), trusted.getTrustManagers(), null);
    }

    @Before public void start() throws IOException {
        // Not there yet, as on a unit that never had a language.
        dir = new File(folder.getRoot(), "languages");
        before = HttpsURLConnection.getDefaultSSLSocketFactory();
        HttpsURLConnection.setDefaultSSLSocketFactory(tls.getSocketFactory());
        server = HttpsServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(tls));
        server.start();
    }

    @After public void stop() {
        server.stop(0);
        HttpsURLConnection.setDefaultSSLSocketFactory(before);
    }

    @Test public void theFileTheAppNamesIsKept() throws Exception {
        reply("/in", FILE, FILE.length);
        assertNull(get("/in", HASH));
        assertArrayEquals(FILE, LanguageStore.read(dir, "in"));
        assertArrayEquals(new String[] {"in"}, dir.list());
        assertNull("another language", LanguageStore.read(dir, "de"));
    }

    @Test public void anotherFileIsRefusedAndTheKeptOneStays() throws Exception {
        LanguageStore.save(dir, "in", HASH, FILE);
        reply("/in", NEWER, NEWER.length);
        assertEquals("not the file this Broady names", get("/in", HASH));
        keptAlone();
    }

    @Test public void aNewerFileTakesThePlaceOfTheKeptOne() throws Exception {
        LanguageStore.save(dir, "in", HASH, FILE);
        reply("/in", NEWER, NEWER.length);
        assertNull(get("/in", NEWER_HASH));
        assertArrayEquals(NEWER, LanguageStore.read(dir, "in"));
        assertArrayEquals(new String[] {"in"}, dir.list());
    }

    @Test public void aFileThatIsTooLargeIsRefused() throws Exception {
        LanguageStore.save(dir, "in", HASH, FILE);
        byte[] large = new byte[LanguageStore.MAX_BYTES + 1];
        reply("/told", large, large.length);
        assertEquals("too large", get("/told", HASH));
        // The size is not told, so it is found out while the reply comes in.
        reply("/untold", large, 0);
        assertEquals("too large", get("/untold", HASH));
        keptAlone();
    }

    @Test public void aDownloadBrokenOffHalfwayIsRefused() throws Exception {
        LanguageStore.save(dir, "in", HASH, FILE);
        reply("/in", Arrays.copyOf(FILE, FILE.length / 2), FILE.length);
        assertTrue(get("/in", HASH) != null);
        keptAlone();
    }

    @Test public void onlyHttpsIsAsked() throws Exception {
        HttpServer plain = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        serve(plain, "/in", FILE, FILE.length, null);
        plain.start();
        try {
            String there = "http://127.0.0.1:" + plain.getAddress().getPort() + "/in";
            assertEquals("not https", getAt(there, HASH));
            assertEquals(0, requests.get());
            serve(server, "/moved", new byte[0], -1, there);
            assertEquals("redirect to http", get("/moved", HASH));
            assertEquals(1, requests.get());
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
        reply("/in", FILE, FILE.length);
        assertEquals("FileNotFoundException", get("/in", HASH));
        assertNull(LanguageStore.read(dir, "in"));
    }

    @Test public void aMissingFileIsNone() {
        assertNull(LanguageStore.read(dir, "in"));
    }

    @Test public void aDamagedOrHalfFileIsNone() throws Exception {
        LanguageStore.save(dir, "in", HASH, FILE);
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
        assertArrayEquals(FILE, LanguageStore.read(dir, "in"));
    }

    /** What a power cut leaves while a file is written is never read, and the next download writes over it. */
    @Test public void aHalfWrittenFileIsNotTaken() throws Exception {
        assertTrue(dir.mkdirs());
        Files.write(new File(dir, "in.part").toPath(), HASH.getBytes(StandardCharsets.US_ASCII));
        assertNull(LanguageStore.read(dir, "in"));
        LanguageStore.save(dir, "in", HASH, FILE);
        keptAlone();
    }

    private void keptAlone() {
        assertArrayEquals(FILE, LanguageStore.read(dir, "in"));
        assertArrayEquals("nothing is left over", new String[] {"in"}, dir.list());
    }

    private String get(String path, String hash) throws InterruptedException {
        return getAt("https://127.0.0.1:" + server.getAddress().getPort() + path, hash);
    }

    /** Why the download failed, or null. */
    private String getAt(String address, String hash) throws InterruptedException {
        SynchronousQueue<String[]> told = new SynchronousQueue<>();
        Thread caller = Thread.currentThread();
        LanguageStore.get(dir, "in", address, hash, why -> {
            assertNotSame(caller, Thread.currentThread());
            try {
                told.offer(new String[] {why}, 20, TimeUnit.SECONDS);
            } catch (InterruptedException end) { }
        });
        String[] why = told.poll(20, TimeUnit.SECONDS);
        if (why == null) fail("the caller was not told");
        return why[0];
    }

    /** {@code length} is the size the reply tells, or 0 for one that does not. */
    private void reply(String path, byte[] body, int length) {
        serve(server, path, body, length, null);
    }

    private void serve(HttpServer on, String path, byte[] body, int length, String location) {
        on.createContext(path, x -> {
            requests.incrementAndGet();
            if (location != null) x.getResponseHeaders().set("Location", location);
            x.sendResponseHeaders(location != null ? 301 : 200, length);
            try {
                if (body.length > 0) x.getResponseBody().write(body);
            } finally {
                x.close();
            }
        });
    }
}
