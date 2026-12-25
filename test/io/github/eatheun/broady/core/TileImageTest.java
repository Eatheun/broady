package io.github.eatheun.broady.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

import javax.imageio.ImageIO;

/** Which tile files are whole, and how far a large tile is made smaller as it is unpacked. */
public class TileImageTest {

    @Test public void aPngOrJpegCutAnywhereIsNotWhole() throws IOException {
        for (String kind : new String[] {"png", "jpg"}) {
            byte[] b = picture(kind);
            assertTrue(kind, TileImage.whole(b));
            for (int n = 8; n < b.length; n++) {
                assertFalse(kind + " cut to " + n + " of " + b.length, TileImage.whole(Arrays.copyOf(b, n)));
            }
        }
    }

    @Test public void bytesAfterTheEndDoNotMatter() throws IOException {
        for (String kind : new String[] {"png", "jpg"}) {
            byte[] b = picture(kind);
            assertTrue(kind, TileImage.whole(Arrays.copyOf(b, b.length + 9)));
        }
    }

    @Test public void aWebpIsWholeWhenItHasTheSizeItTells() {
        byte[] b = {'R', 'I', 'F', 'F', 12, 0, 0, 0, 'W', 'E', 'B', 'P', 'V', 'P', '8', ' ', 0, 0, 0, 0};
        assertTrue(TileImage.whole(b));
        assertFalse(TileImage.whole(Arrays.copyOf(b, 19)));
    }

    @Test public void aBrokenChunkLengthEndsTheLook() throws IOException {
        byte[] b = picture("png");
        b[8] = (byte) 0xFF;
        assertFalse(TileImage.whole(b));
    }

    @Test public void anyOtherFileIsLeftToAndroid() {
        assertTrue(TileImage.whole(new byte[0]));
        assertTrue(TileImage.whole(new byte[] {'G', 'I', 'F', '8', '9', 'a'}));
        assertTrue(TileImage.whole("{\"error\":\"bad key\"}".getBytes()));
    }

    @Test public void aLargeTileIsUnpackedSmaller() {
        assertEquals(1, TileImage.sample(1));
        assertEquals(1, TileImage.sample(256));
        assertEquals(1, TileImage.sample(512));
        assertEquals(1, TileImage.sample(1023));
        assertEquals(2, TileImage.sample(1024));
        assertEquals(4, TileImage.sample(2048));
    }

    @Test public void aHugeTileOrNoPictureIsRefused() {
        assertEquals(0, TileImage.sample(2049));
        assertEquals(0, TileImage.sample(12_000));
        assertEquals(0, TileImage.sample(0));
        assertEquals(0, TileImage.sample(-1));
    }

    private static byte[] picture(String kind) throws IOException {
        BufferedImage p = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 64 * 64; i++) p.setRGB(i % 64, i / 64, i * 7919);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(p, kind, out));
        return out.toByteArray();
    }
}
