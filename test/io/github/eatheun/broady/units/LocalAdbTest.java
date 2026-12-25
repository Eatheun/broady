package io.github.eatheun.broady.units;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;
import java.security.KeyPair;
import java.util.Arrays;

/** The key Broady shows the unit's ADB is kept, and one that was damaged is replaced. */
public class LocalAdbTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    private File dir, file;
    private KeyPair first;

    @Before public void aKeyIsMade() throws Exception {
        dir = folder.getRoot();
        file = new File(dir, "adbkey");
        first = LocalAdb.load(dir);
    }

    @Test public void theSameKeyIsReadEachTime() throws Exception {
        byte[] kept = Files.readAllBytes(file.toPath());
        KeyPair again = LocalAdb.load(dir);
        assertEquals(first.getPrivate(), again.getPrivate());
        assertEquals(first.getPublic(), again.getPublic());
        assertArrayEquals(kept, Files.readAllBytes(file.toPath()));
    }

    /** The file holds this: a new key takes its place, and is the one read from then on. */
    private void isReplaced(byte[] damaged) throws Exception {
        Files.write(file.toPath(), damaged);
        KeyPair made = LocalAdb.load(dir);
        assertEquals(made.getPrivate(), LocalAdb.load(dir).getPrivate());
        assertEquals(made.getPublic(), LocalAdb.load(dir).getPublic());
    }

    @Test public void anEmptyFileIsReplaced() throws Exception {
        isReplaced(new byte[0]);
    }

    @Test public void aKeyThatWasCutShortIsReplaced() throws Exception {
        isReplaced(Arrays.copyOf(Files.readAllBytes(file.toPath()), 600));
    }

    @Test public void aFileOfZerosIsReplaced() throws Exception {
        isReplaced(new byte[(int) file.length()]);
    }
}
