package io.github.eatheun.broady.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.sun.net.httpserver.HttpServer;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.concurrent.atomic.AtomicInteger;

/** The limits on a download, against a server on this machine that misbehaves. */
public class FetchTest {
    private static final int MAX = 1 << 20;

    private HttpServer server;
    private final AtomicInteger requests = new AtomicInteger();

    @Before public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.start();
    }

    @After public void stop() {
        server.stop(0);
    }

    @Test public void aReplyComesWhole() throws IOException {
        reply("/tile", 200, new byte[] {1, 2, 3});
        assertArrayEquals(new byte[] {1, 2, 3}, get("/tile"));
    }

    @Test(timeout = 20_000) public void aReplyThatNeverEndsIsGivenUpAtTheLimit() {
        InputStream endless = new InputStream() {
            private long sent;

            @Override public int read() {
                throw new AssertionError("read in blocks");
            }

            @Override public int read(byte[] b, int off, int len) {
                sent += len;
                assertTrue("still reading after " + sent + " bytes", sent <= MAX + 2 * len);
                return len;
            }
        };
        refused(() -> Fetch.read(endless, -1, MAX, System.nanoTime() + 15_000_000_000L));
    }

    @Test public void aReplyThatSaysItIsTooLargeIsNotRead() {
        InputStream in = new InputStream() {
            @Override public int read() {
                throw new AssertionError("nothing may be read");
            }
        };
        refused(() -> Fetch.read(in, MAX + 1L, MAX, System.nanoTime() + 15_000_000_000L));
    }

    @Test public void aReplyOfExactlyTheLimitIsKept() throws IOException {
        byte[] full = new byte[MAX];
        assertEquals(MAX, Fetch.read(new ByteArrayInputStream(full), MAX, MAX, System.nanoTime() + 15_000_000_000L).length);
        refused(() -> Fetch.read(new ByteArrayInputStream(new byte[MAX + 1]), -1, MAX, System.nanoTime() + 15_000_000_000L));
    }

    @Test public void theStreamIsClosedWhetherItIsReadOrRefused() throws IOException {
        AtomicInteger closed = new AtomicInteger();
        class Counted extends ByteArrayInputStream {
            Counted(int size) {
                super(new byte[size]);
            }

            @Override public void close() {
                closed.incrementAndGet();
            }
        }
        Fetch.read(new Counted(MAX), MAX, MAX, System.nanoTime() + 15_000_000_000L);
        assertEquals(1, closed.get());
        refused(() -> Fetch.read(new Counted(MAX + 1), -1, MAX, System.nanoTime() + 15_000_000_000L));
        assertEquals(2, closed.get());
    }

    @Test(timeout = 20_000) public void aReplyThatDripsIsGivenUpWhenItsTimeIsOver() {
        InputStream drip = new InputStream() {
            @Override public int read() {
                return 'x';
            }

            @Override public int read(byte[] b, int off, int len) throws IOException {
                try {
                    Thread.sleep(20);
                } catch (InterruptedException e) {
                    throw new IOException(e);
                }
                b[off] = 'x';
                return 1;
            }
        };
        refused(() -> Fetch.read(drip, -1, MAX, System.nanoTime() + 200_000_000L));
    }

    @Test(timeout = 20_000) public void aReplyThatEndsAfterItsTimeIsNotTakenAsWhole() {
        InputStream closedLate = new InputStream() {
            @Override public int read() throws IOException {
                try {
                    Thread.sleep(200);
                } catch (InterruptedException e) {
                    throw new IOException(e);
                }
                return -1;
            }
        };
        refused(() -> Fetch.read(closedLate, -1, MAX, System.nanoTime() + 100_000_000L));
    }

    @Test public void threeRedirectsAreFollowed() throws IOException {
        redirect("/a", "/b");
        redirect("/b", "/c");
        redirect("/c", "/tile");
        reply("/tile", 200, new byte[] {7});
        assertArrayEquals(new byte[] {7}, get("/a"));
    }

    @Test public void aRedirectLoopCostsFourRequests() {
        redirect("/loop", "/loop");
        refused(() -> get("/loop"));
        assertEquals(4, requests.get());
    }

    @Test(timeout = 20_000) public void slowRedirectsShareOneTimeLimit() {
        server.createContext("/slow", x -> {
            requests.incrementAndGet();
            try {
                Thread.sleep(400);
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
            x.getResponseHeaders().set("Location", "/slow");
            x.sendResponseHeaders(301, -1);
            x.close();
        });
        refused(() -> Fetch.get(address("/slow"), "test", 5000, MAX, System.nanoTime() + 600_000_000L));
        assertTrue(requests + " requests", requests.get() <= 2);
    }

    @Test(timeout = 20_000) public void aServerThatNeverAnswersIsGivenUpWhenTheTimeIsOver() throws IOException {
        try (ServerSocket silent = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            String at = "http://127.0.0.1:" + silent.getLocalPort() + "/tile";
            refused(() -> Fetch.get(at, "test", 60_000, MAX, System.nanoTime() + 300_000_000L));
        }
    }

    @Test public void nothingIsAskedOnceTheTimeIsOver() {
        reply("/tile", 200, new byte[] {1});
        refused(() -> Fetch.get(address("/tile"), "test", 5000, MAX, System.nanoTime() - 1));
        assertEquals(0, requests.get());
    }

    @Test public void aRedirectToAnotherProtocolIsNotFollowed() {
        redirect("/away", "https://127.0.0.1:1/tile");
        refused(() -> get("/away"));
        assertEquals(1, requests.get());
    }

    @Test public void aRedirectWithNoAddressAndAnErrorAreFailures() {
        reply("/nowhere", 302, new byte[0]);
        refused(() -> get("/nowhere"));
        reply("/broken", 500, new byte[] {1});
        refused(() -> get("/broken"));
    }

    private interface Call {
        void run() throws IOException;
    }

    private static void refused(Call c) {
        try {
            c.run();
        } catch (IOException expected) {
            return;
        }
        fail("no IOException");
    }

    private byte[] get(String path) throws IOException {
        return Fetch.get(address(path), "test", 5000, MAX);
    }

    private String address(String path) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + path;
    }

    private void reply(String path, int code, byte[] body) {
        serve(path, code, null, body);
    }

    private void redirect(String path, String to) {
        serve(path, 301, to, new byte[] {0});
    }

    private void serve(String path, int code, String location, byte[] body) {
        server.createContext(path, x -> {
            requests.incrementAndGet();
            if (location != null) x.getResponseHeaders().set("Location", location);
            x.sendResponseHeaders(code, body.length == 0 ? -1 : body.length);
            if (body.length > 0) x.getResponseBody().write(body);
            x.close();
        });
    }
}
