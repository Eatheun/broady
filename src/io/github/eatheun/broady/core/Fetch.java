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
    /** The time for one download in all, looked at between reads, so the last read can add its own time limit. */
    static final int TOTAL_MS = 15_000;
    static final int REDIRECTS = 3;

    private Fetch() { }

    /** The body at this address. {@code waitMs} limits connecting and each read, and {@code agent} may be null. */
    static byte[] get(String address, String agent, int waitMs, int max) throws IOException {
        long end = System.nanoTime() + TOTAL_MS * 1_000_000L;
        URL url = new URL(address);
        for (int hop = 0; hop <= REDIRECTS; hop++) {
            HttpURLConnection con = (HttpURLConnection) url.openConnection();
            con.setInstanceFollowRedirects(false);
            con.setConnectTimeout(waitMs);
            con.setReadTimeout(waitMs);
            if (agent != null) con.setRequestProperty("User-Agent", agent);
            try (InputStream in = con.getInputStream()) {
                if (con.getResponseCode() / 100 != 3) return read(in, con.getContentLength(), max, end);
                URL next = new URL(url, con.getHeaderField("Location"));
                // As Android's own redirects do: never from https to http.
                if (!next.getProtocol().equals(url.getProtocol())) throw new IOException("redirect");
                url = next;
            } finally {
                con.disconnect();
            }
        }
        throw new IOException("redirects");
    }

    /**
     * Everything in the stream, or an exception once it is over {@code max} bytes or {@link System#nanoTime} is past
     * {@code end}. {@code length} is the size the sender tells, or -1.
     */
    static byte[] read(InputStream in, long length, int max, long end) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n = 0; n >= 0; n = in.read(buf)) {
            out.write(buf, 0, n);
            if (Math.max(length, out.size()) > max || System.nanoTime() - end > 0) throw new IOException("limit");
        }
        return out.toByteArray();
    }
}
