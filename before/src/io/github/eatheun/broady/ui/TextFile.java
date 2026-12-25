package io.github.eatheun.broady.ui;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Reads a user's file as UTF-8 text, without the byte-order mark some editors put first. The whole text is held in
 * memory, so every file has a limit and no more than that is ever read of one: a huge file cannot end Broady.
 */
public final class TextFile {
    private TextFile() { }

    /** The whole file, or null when it is longer than {@code max} bytes. */
    public static String read(InputStream in, int max) throws IOException {
        byte[] b = bytes(in, max + 1);
        return b.length > max ? null : text(b);
    }

    /** The first {@code max} bytes of a file, or all of a shorter one. */
    public static String start(InputStream in, int max) throws IOException {
        return text(bytes(in, max));
    }

    private static byte[] bytes(InputStream in, int max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while (out.size() < max && (n = in.read(buf, 0, Math.min(buf.length, max - out.size()))) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static String text(byte[] b) {
        String s = new String(b, StandardCharsets.UTF_8);
        return s.startsWith("\uFEFF") ? s.substring(1) : s;
    }
}
