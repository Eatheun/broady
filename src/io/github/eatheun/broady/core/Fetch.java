package io.github.eatheun.broady.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * One small download with limits, so no server can fill the memory or hold a thread for long: a reply has a largest
 * size and {@link #TOTAL_MS} in all, and at most {@link #REDIRECTS} redirects are followed. Pure, with no Android, so it
 * is tested without a device; {@link Tiles} and {@link Weather} download through it.
 */
final class Fetch {
    /**
     * The time for one download in all, redirects included. It is looked at before each request and between reads of the
     * body, so a wait under way when it ends can still run to its own limit.
     */
    static final int TOTAL_MS = 15_000;
    static final int REDIRECTS = 3;

    private Fetch() { }

    /** The body at this address. {@code waitMs} limits connecting and each read, and {@code agent} may be null. */
    static byte[] get(String address, String agent, int waitMs, int max) throws IOException {
        return get(address, agent, waitMs, max, System.nanoTime() + TOTAL_MS * 1_000_000L);
    }

    /** As above, given up once {@link System#nanoTime} is past {@code end}. */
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
                con.disconnect();
            }
        }
        return body;
    }

    /**
     * Everything in the stream, or an exception once it is over {@code max} bytes or {@link System#nanoTime} is past
     * {@code end}. {@code length} is the size the sender tells, or -1. The stream is closed either way.
     */
    static byte[] read(InputStream in, long length, int max, long end) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        try {
            for (int n = 0; n >= 0; n = in.read(buf)) {
                out.write(buf, 0, n);
                if (Math.max(length, out.size()) > max || System.nanoTime() - end > 0) throw new IOException("limit");
            }
        } finally {
            in.close();
        }
        return out.toByteArray();
    }
}
