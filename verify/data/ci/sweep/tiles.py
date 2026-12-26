"""tiles.py <folder> <size> <rgb|rgba> <lat> <lon> [cut]: made-up tiles, the same picture everywhere; cut keeps that share of each file."""
import math, os, struct, sys, zlib
folder, size, kind, lat, lon = sys.argv[1], int(sys.argv[2]), sys.argv[3], float(sys.argv[4]), float(sys.argv[5])
cut = float(sys.argv[6]) if len(sys.argv) > 6 else 1
n = 1 << 16
x, y = int((lon + 180) / 360 * n), int((1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2 * n)
a = b"\xc8" if kind == "rgba" else b""
road, land = b"\xff\xff\xff" + a, b"\xc0\xd8\xb0" + a
s = size // 4
row = b"".join(road if i % s < s // 6 else land for i in range(size))
rows = b"".join(b"\0" + (road * size if j % s < s // 6 else row) for j in range(size))
def chunk(k, d): return struct.pack(">I", len(d)) + k + d + struct.pack(">I", zlib.crc32(k + d) & 0xffffffff)
png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6 if kind == "rgba" else 2, 0, 0, 0))
       + chunk(b"IDAT", zlib.compress(rows, 1)) + chunk(b"IEND", b""))
png = png[:int(len(png) * cut)]
for tx in range(x - 8, x + 8):
    d = os.path.join(folder, "16", str(tx)); os.makedirs(d, exist_ok=True)
    for ty in range(y - 6, y + 6): open(os.path.join(d, "%d.png" % ty), "wb").write(png)
