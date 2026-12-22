#!/usr/bin/env python3
"""Draw made-up 256 px map tiles for the screenshot run's map check.

Broady ships no tile source. An owner can keep tiles on the unit, in Broady's folder, and name
them in tiles.json; the screenshot run does the same with these tiles, so no provider is used and
nothing is downloaded. Each tile is a street grid with a river and a park on light land, and the
same tile is written for every place, as <folder>/16/<x>/<y>.png around one position: enough to
fill a 1280x720 map with the car where Broady puts it. Standard library only.

Use: maptiles.py <folder> <latitude> <longitude>
"""
import math
import os
import struct
import sys
import zlib

ZOOM = 16
SIZE = 256

LAND = (242, 239, 233)
ROAD = (255, 255, 255)
EDGE = (190, 186, 180)
WATER = (170, 211, 223)
PARK = (200, 250, 204)
LABEL = (60, 60, 60)


def png(rows):
    """An 8-bit RGB PNG from rows of bytes."""
    def chunk(kind, data):
        body = kind + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)
    raw = b"".join(b"\x00" + row for row in rows)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", SIZE, SIZE, 8, 2, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def colour(x, y):
    for a in (x, y):
        m = a % 128
        if 58 <= m < 70:
            return ROAD
        if 54 <= m < 58 or 70 <= m < 74:
            return EDGE
    if 100 <= x < 140 and 30 <= y < 38:
        return LABEL
    if abs(y - 200) < 14:
        return WATER
    if 150 <= x < 230 and 10 <= y < 50:
        return PARK
    return LAND


def tile():
    return png([b"".join(bytes(colour(x, y)) for x in range(SIZE)) for y in range(SIZE)])


def main():
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    folder, lat, lon = sys.argv[1], float(sys.argv[2]), float(sys.argv[3])
    n = 1 << ZOOM
    x = int((lon + 180) / 360 * n)
    y = int((1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2 * n)
    data = tile()
    count = 0
    for tx in range(x - 4, x + 4):
        os.makedirs(os.path.join(folder, str(ZOOM), str(tx)), exist_ok=True)
        for ty in range(y - 3, y + 3):
            with open(os.path.join(folder, str(ZOOM), str(tx), "%d.png" % ty), "wb") as f:
                f.write(data)
            count += 1
    print("%d tiles around %d/%d/%d" % (count, ZOOM, x, y))


main()
