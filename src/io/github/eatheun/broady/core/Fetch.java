package io.github.eatheun.broady.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.TimeUnit;

/**
 * One small download with limits, so no server can fill the memory or hold a thread for long: a reply has a largest
 * size and a time in all, and at most {@link #REDIRECTS} redirects are followed. An object of this class is one download
 * that can be stopped from another thread. Pure, with no Android, so it is tested without a device; {@link Tiles} and
 * {@link Weather} download through it.
 */
final class Fetch {
    /** The time for one download in all, redirects included, unless the caller gives another. */
    static final int TOTAL_MS = 15_000;
    static final int REDIRECTS = 3;
    /** The longest wait a server can ask for. */
    static final long DAY_MS = 24 * 3600_000L;

    /** Why a download was given up, in words that never hold its address or key, so they may go to the log. */
    static final class Failed extends IOException {
        /** The server's status when it answered with an error, or 0; and how long it asked to be left alone, or 0. */
        final int code;
        final long waitMs;

        Failed(String why, int code, long waitMs) {
            super(why);
            this.code = code;
            this.waitMs = waitMs;
        }
    }

    private boolean stopped;
    /** Closes the connection in use when the time is over, or at once when it is interrupted by {@link #stop}. */
    private Thread closer;

    /** The body at this address. {@code waitMs} limits connecting and each read, and {@code agent} may be null. */
    static byte[] get(String address, String agent, int waitMs, int max) throws IOException {
        return get(address, agent, waitMs, max, System.nanoTime() + TOTAL_MS * 1_000_000L);
    }

    /** As above, given up once {@link System#nanoTime} is past {@code end}. */
    static byte[] get(String address, String agent, int waitMs, int max, long end) throws IOException {
        return new Fetch().load(address, agent, waitMs, max, end, 0);
    }

    /** Give this download up now, or before it starts; {@link #load} then throws. It never waits, so any thread may. */
    synchronized void stop() {
        stopped = true;
        if (closer != null) closer.interrupt();
    }

    private synchronized boolean stopped() {
        return stopped;
    }

    /**
     * The body at this address, or null when {@code since}, the date of the copy the caller has, is not 0 and the server
     * says nothing changed after it. {@code waitMs} only limits each wait for a few more bytes, so a reply that drips
     * in, headers too, is stopped by closing its connection at the end.
     */
    byte[] load(String address, String agent, int waitMs, int max, long end, long since) throws IOException {
        URL url = new URL(address);
        for (int hop = 0; ; hop++) {
            int wait = (int) Math.min(waitMs, (end - System.nanoTime()) / 1_000_000L);
            if (hop > REDIRECTS) throw new Failed("too many redirects", 0, 0);
            if (wait <= 0) throw new Failed("no whole reply in time", 0, 0);
            HttpURLConnection con = (HttpURLConnection) url.openConnection();
            con.setInstanceFollowRedirects(false);
            con.setConnectTimeout(wait);
            con.setReadTimeout(wait);
            if (agent != null) con.setRequestProperty("User-Agent", agent);
            if (since != 0) con.setIfModifiedSince(since);
            Thread closes = new Thread(() -> {
                try {
                    TimeUnit.NANOSECONDS.sleep(end - System.nanoTime());
                } catch (InterruptedException e) {
                    if (!stopped()) return;
                }
                con.disconnect();
            }, "fetch limit");
            synchronized (this) {
                if (stopped) throw new Failed("stopped", 0, 0);
                closer = closes;
                closes.start();
            }
            try {
                int code = con.getResponseCode();
                if (since != 0 && code == HttpURLConnection.HTTP_NOT_MODIFIED) return null;
                if (code / 100 == 2) return read(con.getInputStream(), con.getContentLength(), max, end);
                if (code / 100 != 3) throw new Failed("HTTP " + code, code, retryAfter(con));
                con.getInputStream().close();
                URL next = new URL(url, con.getHeaderField("Location"));
                // As Android's own redirects do: never from https to http.
                if (!next.getProtocol().equals(url.getProtocol())) throw new Failed("redirect to " + next.getProtocol(), 0, 0);
                url = next;
            } finally {
                closes.interrupt();
                con.disconnect();
            }
        }
    }

    /** The wait in the reply's Retry-After, in seconds or as a date by the server's own clock; 0 for none, a day at most. */
    private static long retryAfter(HttpURLConnection con) {
        String after = con.getHeaderField("Retry-After");
        if (after == null) return 0;
        long ms;
        try {
            ms = TimeUnit.SECONDS.toMillis(Long.parseLong(after.trim()));
        } catch (NumberFormatException e) {
            long at = con.getHeaderFieldDate("Retry-After", 0);
            ms = at - con.getHeaderFieldDate("Date", System.currentTimeMillis());
        }
        return Math.max(0, Math.min(DAY_MS, ms));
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
                if (Math.max(length, out.size() + n) > max) throw new Failed("too large", 0, 0);
                if (System.nanoTime() - end > 0) throw new Failed("no whole reply in time", 0, 0);
                if (n < 0) return out.toByteArray();
                out.write(buf, 0, n);
            }
        } finally {
            in.close();
        }
    }
}
