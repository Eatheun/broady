package io.github.eatheun.broady.core;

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
        if (is(b, 0, "\u0089PNG")) {
            // The signature, then chunks: length, name, data and checksum. IEND is the last.
            for (long at = 8; at + 12 <= b.length; at += 12 + (int4(b, (int) at) & 0xFFFFFFFFL)) {
                if (is(b, (int) at + 4, "IEND")) return true;
            }
            return false;
        }
        if (b.length > 2 && int2(b, 0) == 0xFFD8) {
            // From the end: the end mark comes before the start of the last scan, and neither can be inside a scan.
            for (int i = b.length - 2; i > 1; i--) {
                if (int2(b, i) == 0xFFD9) return true;
                if (int2(b, i) == 0xFFDA) return false;
            }
            return false;
        }
        // RIFF, then the size of the rest, lowest byte first.
        if (is(b, 0, "RIFF") && is(b, 8, "WEBP")) {
            return b.length - 8L >= (Integer.reverseBytes(int4(b, 4)) & 0xFFFFFFFFL);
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

    private static boolean is(byte[] b, int at, String name) {
        for (int i = 0; i < 4; i++) {
            if (at + i >= b.length || (b[at + i] & 0xFF) != name.charAt(i)) return false;
        }
        return true;
    }

    private static int int4(byte[] b, int at) {
        return int2(b, at) << 16 | int2(b, at + 2);
    }

    private static int int2(byte[] b, int at) {
        return (b[at] & 0xFF) << 8 | b[at + 1] & 0xFF;
    }
}
