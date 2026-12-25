package io.github.eatheun.broady.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.TimeUnit;

/**
 * One small download with limits, so no server can fill the memory or hold a thread for long: a reply has a largest
 * size and a time in all, and at most {@link #REDIRECTS} redirects are followed. Pure, with no Android, so it is tested
 * without a device; {@link Tiles} and {@link Weather} download through it.
 */
final class Fetch {
    /** The time for one download in all, redirects included, unless the caller gives another. */
    static final int TOTAL_MS = 15_000;
    static final int REDIRECTS = 3;

    private Fetch() { }

    /** The body at this address. {@code waitMs} limits connecting and each read, and {@code agent} may be null. */
    static byte[] get(String address, String agent, int waitMs, int max) throws IOException {
        return get(address, agent, waitMs, max, System.nanoTime() + TOTAL_MS * 1_000_000L);
    }

    /**
     * As above, given up once {@link System#nanoTime} is past {@code end}. {@code waitMs} only limits each wait for a few
     * more bytes, so a reply that drips in, headers too, is stopped by closing its connection at the end.
     */
    static byte[] get(String address, String agent, int waitMs, int max, long end) throws IOException {
        URL url = new URL(address);
        byte[] body = null;
        for (int hop = 0; body == null; hop++) {
            int wait = (int) Math.min(waitMs, (end - System.nanoTime()) / 1_000_000L);
            if (hop > REDIRECTS || wait <= 0) throw new IOException("limit");
            HttpURLConnection con = (HttpURLConnection) url.openConnection();
            con.setInstanceFollowRedirects(false);
            con.setConnectTimeout(wait);
            con.setReadTimeout(wait);
            if (agent != null) con.setRequestProperty("User-Agent", agent);
            Thread stop = new Thread(() -> {
                try {
                    TimeUnit.NANOSECONDS.sleep(end - System.nanoTime());
                    con.disconnect();
                } catch (InterruptedException done) { }
            }, "fetch limit");
            stop.start();
            try {
                InputStream in = con.getInputStream();
                if (con.getResponseCode() / 100 == 3) {
                    in.close();
                    URL next = new URL(url, con.getHeaderField("Location"));
                    // As Android's own redirects do: never from https to http.
                    if (!next.getProtocol().equals(url.getProtocol())) throw new IOException("redirect");
                    url = next;
                } else {
                    body = read(in, con.getContentLength(), max, end);
                }
            } finally {
                stop.interrupt();
                con.disconnect();
            }
        }
        return body;
    }

    /**
     * Everything in the stream, or an exception once it is over {@code max} bytes or {@link System#nanoTime} is past
     * {@code end}, also after the last read: a connection closed at the end can look like the end of the reply.
     * {@code length} is the size the sender tells, or -1. The stream is closed either way.
     */
    static byte[] read(InputStream in, long length, int max, long end) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        try {
            for (int n = 0; ; n = in.read(buf)) {
                if (Math.max(length, out.size() + n) > max || System.nanoTime() - end > 0) throw new IOException("limit");
                if (n < 0) return out.toByteArray();
                out.write(buf, 0, n);
            }
        } finally {
            in.close();
        }
    }
}
