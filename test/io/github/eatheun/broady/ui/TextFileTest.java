package io.github.eatheun.broady.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

/** Reading a user's file: never more of it than its limit, and without the byte-order mark some editors put first. */
public class TextFileTest {
    private static InputStream in(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }

    /** A file that never ends, which counts what is read of it. */
    private static final class Endless extends InputStream {
        long read;

        @Override public int read() {
            read++;
            return 'x';
        }
    }

    @Test public void readsAFileUpToItsLimit() throws IOException {
        assertEquals("12345", TextFile.read(in("12345"), 5));
        assertNull(TextFile.read(in("123456"), 5));
        assertEquals("", TextFile.read(in(""), 5));
        assertEquals("the limit is in bytes", null, TextFile.read(in("\u00e9\u00e9\u00e9"), 5));
    }

    @Test public void readsNoMoreOfAHugeFileThanItsLimit() throws IOException {
        Endless huge = new Endless();
        assertNull(TextFile.read(huge, 10_000));
        assertTrue("read " + huge.read, huge.read <= 10_001);
        huge = new Endless();
        assertEquals(10_000, TextFile.start(huge, 10_000).length());
        assertEquals(10_000, huge.read);
    }

    @Test public void leavesOutAByteOrderMark() throws IOException {
        assertEquals("{}", TextFile.read(in("\uFEFF{}"), 100));
        assertEquals("{}", TextFile.start(in("\uFEFF{}"), 100));
        assertEquals("only one, at the start", "a\uFEFF", TextFile.read(in("a\uFEFF"), 100));
    }
}
