package io.github.eatheun.broady.core;

import java.nio.ByteBuffer;

/**
 * What a tile's file must be before it is unpacked or kept: whole, and of a sensible size. Pure, with no Android, so it
 * is tested without a device; {@link Tiles} unpacks the picture.
 */
final class TileImage {
    /** The side a tile is kept at in memory, in pixels; a larger one is made this small as it is unpacked. */
    static final int SIDE = 256;
    /** A tile with a longer side is refused: a small file can unpack to hundreds of megabytes. */
    static final int MAX_SIDE = 2048;

    private TileImage() { }

    /**
     * False for a PNG, JPEG or WebP that stops before its end, as after a lost connection or a power cut: Android
     * unpacks the part that is there without an error. Any other kind of file is left to Android.
     */
    static boolean whole(byte[] b) {
        ByteBuffer d = ByteBuffer.wrap(b);
        // A name is compared as one number, made of its four bytes.
        int kind = b.length < 4 ? 0 : d.getInt(0);
        if (kind == (0x89 << 24 | 'P' << 16 | 'N' << 8 | 'G')) {
            // The signature, then chunks: length, name, data and checksum. IEND is the last.
            for (long at = 8; at + 12 <= b.length; at += 12 + (d.getInt((int) at) & 0xFFFFFFFFL)) {
                if (d.getInt((int) at + 4) == ('I' << 24 | 'E' << 16 | 'N' << 8 | 'D')) return true;
            }
            return false;
        }
        if (kind >>> 16 == 0xFFD8) {
            // From the end: the end mark comes before the start of the last scan, and neither can be inside a scan.
            for (int i = b.length - 2; i > 1; i--) {
                int mark = d.getShort(i) & 0xFFFF;
                if (mark == 0xFFD9) return true;
                if (mark == 0xFFDA) return false;
            }
            return false;
        }
        // RIFF, then the size of the rest, lowest byte first, then WEBP.
        if (kind == ('R' << 24 | 'I' << 16 | 'F' << 8 | 'F') && b.length >= 12
                && d.getInt(8) == ('W' << 24 | 'E' << 16 | 'B' << 8 | 'P')) {
            return b.length - 8L >= (Integer.reverseBytes(d.getInt(4)) & 0xFFFFFFFFL);
        }
        return true;
    }

    /**
     * How much Android may skip as it unpacks a picture with this longer side, as inSampleSize: what is left is at least
     * twice {@link #SIDE}, or the whole, so making it that small after still blends its pixels. 0 to refuse it.
     */
    static int sample(int side) {
        if (side <= 0 || side > MAX_SIDE) return 0;
        return Math.max(1, Integer.highestOneBit(side / (2 * SIDE)));
    }
}
