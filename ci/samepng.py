#!/usr/bin/env python3
"""Check that two screenshots show the same pixels from one row down to the bottom.

The rows above that row are left out, for what changes with the time, such as the clock. A pixel
counts as the same when no channel differs by more than TOLERANCE levels: the emulator does not
draw the edges of text and bitmaps exactly alike in every frame (some builds are one or two levels
apart, on text that never changed too), while a picture that is missing or drawn at another size or
place differs by far more. Up to STRAY pixels may differ by more: a redraw of part of the screen,
such as a card that changes after the first frame, clips the shapes its edge crosses, and
a clipped shape's rounded corners can be anti-aliased a few levels apart. A missing picture differs on
hundreds of pixels: without the smallest app icon on Home, the player's, over 400 differ. Exits
non-zero, with how many pixels differ and where the first one is, when more than STRAY compared
pixels differ by more than TOLERANCE. PNG decoding uses only the standard library, as in pngcheck.py.

Use: samepng.py <first.png> <second.png> <first row to compare> [<columns from the left to compare, all if left out>]
"""
import struct
import sys
import zlib

from pngcheck import chunks, rows

# The most a channel may differ, in levels of 255, for a pixel to count as the same.
TOLERANCE = 3
# The most pixels that may differ by more than TOLERANCE: the corners of shapes a partial redraw clips.
STRAY = 16


def pixels(path):
    """The size, bytes per pixel and unfiltered rows of a PNG that is 8 bits a channel and not interlaced."""
    with open(path, "rb") as f:
        data = f.read()
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        sys.exit("%s: not a PNG" % path)
    width = height = depth = colour = interlace = None
    idat = []
    for kind, body in chunks(data):
        if kind == b"IHDR":
            width, height, depth, colour, _, _, interlace = struct.unpack(">IIBBBBB", body[:13])
        elif kind == b"IDAT":
            idat.append(body)
    if depth != 8 or interlace != 0:
        sys.exit("%s: bit depth %s, interlace %s; expected 8 and none" % (path, depth, interlace))
    bpp = {0: 1, 2: 3, 4: 2, 6: 4}.get(colour)
    if not bpp:
        sys.exit("%s: colour type %s is not supported" % (path, colour))
    return width, height, bpp, list(rows(zlib.decompress(b"".join(idat)), width, height, bpp))


def main():
    first, second, top = sys.argv[1], sys.argv[2], int(sys.argv[3])
    columns = int(sys.argv[4]) if len(sys.argv) > 4 else sys.maxsize
    w1, h1, bpp1, rows1 = pixels(first)
    w2, h2, bpp2, rows2 = pixels(second)
    if (w1, h1, bpp1) != (w2, h2, bpp2):
        sys.exit("%s is %dx%d with %d bytes a pixel, %s is %dx%d with %d" % (first, w1, h1, bpp1, second, w2, h2, bpp2))
    differ, where = 0, None
    for y in range(top, h1):
        a, b = rows1[y], rows2[y]
        if a == b:
            continue
        for x in range(min(w1, columns)):
            p, q = a[x * bpp1:(x + 1) * bpp1], b[x * bpp1:(x + 1) * bpp1]
            if p != q and max(abs(i - j) for i, j in zip(p, q)) > TOLERANCE:
                differ += 1
                if where is None:
                    where = (x, y)
    if differ > STRAY:
        sys.exit("%d pixels differ by more than %d levels from row %d down, more than %d, the first at x=%d, y=%d"
                 % (differ, TOLERANCE, top, STRAY, where[0], where[1]))
    print("%s and %s: the same from row %d down, to within %d levels but for %d pixels"
          % (first, second, top, TOLERANCE, differ))


if __name__ == "__main__":
    main()
