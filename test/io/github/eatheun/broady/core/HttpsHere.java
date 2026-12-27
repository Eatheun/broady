package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;

import org.junit.rules.ExternalResource;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;

/** An https server on this machine for one test, with a certificate made for this run that only the test trusts. */
final class HttpsHere extends ExternalResource {
    private static final char[] PASS = "only for this test".toCharArray();
    private static SSLContext tls;

    /** The paths asked for, on every server of the test. */
    final List<String> asked = Collections.synchronizedList(new ArrayList<>());
    private final Set<String> replies = new HashSet<>();
    private SSLSocketFactory before;
    private HttpsServer server;

    @Override protected void before() throws Exception {
        if (tls == null) tls = certificate();
        before = HttpsURLConnection.getDefaultSSLSocketFactory();
        HttpsURLConnection.setDefaultSSLSocketFactory(tls.getSocketFactory());
        server = HttpsServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(tls));
        server.start();
    }

    @Override protected void after() {
        server.stop(0);
        HttpsURLConnection.setDefaultSSLSocketFactory(before);
    }

    private static SSLContext certificate() throws Exception {
        File dir = Files.createTempDirectory("https").toFile(), keys = new File(dir, "keys");
        try {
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
            SSLContext made = SSLContext.getInstance("TLS");
            made.init(own.getKeyManagers(), trusted.getTrustManagers(), null);
            return made;
        } finally {
            keys.delete();
            dir.delete();
        }
    }

    String address(String path) {
        return "https://127.0.0.1:" + server.getAddress().getPort() + path;
    }

    /** In place of what this path gave before. {@code length} is the size the reply tells, or 0 for one that does not. */
    void reply(String path, byte[] body, int length) {
        if (!replies.add(path)) server.removeContext(path);
        serve(server, path, body, length, null);
    }

    void redirect(String path, String to) {
        serve(server, path, new byte[0], -1, to);
    }

    void serve(HttpServer on, String path, byte[] body, int length, String location) {
        on.createContext(path, x -> {
            asked.add(path);
            if (location != null) x.getResponseHeaders().set("Location", location);
            x.sendResponseHeaders(location != null ? 301 : 200, length);
            try {
                if (body.length > 0) x.getResponseBody().write(body);
            } catch (IOException e) {
                // The other side has seen enough.
            } finally {
                x.close();
            }
        });
    }
}
