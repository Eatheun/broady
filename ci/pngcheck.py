#!/usr/bin/env python3
"""Periksa satu potret layar: ukurannya harus persis dan gambarnya tidak boleh kosong.

"Kosong" di sini berarti warnanya seragam (layar polos atau hitam), bukan perbandingan
piksel dengan gambar emas; perbandingan emas baru ikut di PR berikutnya. Dekode PNG memakai
pustaka standar saja supaya tidak perlu memasang apa-apa di CI.
"""
import struct
import sys
import zlib

# Warna berbeda minimum agar sebuah potret dianggap benar-benar menggambarkan sesuatu.
MIN_COLOURS = 32


def chunks(data):
    pos = 8
    while pos + 8 <= len(data):
        (length,) = struct.unpack(">I", data[pos:pos + 4])
        yield data[pos + 4:pos + 8], data[pos + 8:pos + 8 + length]
        pos += 12 + length


def paeth(a, b, c):
    p = a + b - c
    pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
    if pa <= pb and pa <= pc:
        return a
    return b if pb <= pc else c


def rows(raw, width, height, bpp):
    """Kembalikan tiap baris setelah filter PNG dibatalkan, satu per satu."""
    stride = width * bpp
    prev = bytearray(stride)
    pos = 0
    for _ in range(height):
        kind = raw[pos]
        pos += 1
        line = bytearray(raw[pos:pos + stride])
        pos += stride
        if kind == 1:
            for i in range(bpp, stride):
                line[i] = (line[i] + line[i - bpp]) & 0xFF
        elif kind == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif kind == 3:
            for i in range(stride):
                left = line[i - bpp] if i >= bpp else 0
                line[i] = (line[i] + ((left + prev[i]) >> 1)) & 0xFF
        elif kind == 4:
            for i in range(stride):
                left = line[i - bpp] if i >= bpp else 0
                upleft = prev[i - bpp] if i >= bpp else 0
                line[i] = (line[i] + paeth(left, prev[i], upleft)) & 0xFF
        elif kind:
            sys.exit("filter PNG tak dikenal: %d" % kind)
        yield line
        prev = line


def main():
    path, want_w, want_h = sys.argv[1], int(sys.argv[2]), int(sys.argv[3])
    with open(path, "rb") as f:
        data = f.read()
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        sys.exit("%s: bukan PNG" % path)

    width = height = depth = colour = None
    idat = []
    for kind, body in chunks(data):
        if kind == b"IHDR":
            width, height, depth, colour = struct.unpack(">IIBB", body[:10])
        elif kind == b"IDAT":
            idat.append(body)

    if (width, height) != (want_w, want_h):
        sys.exit("%s: ukuran %dx%d, harus %dx%d" % (path, width, height, want_w, want_h))
    if depth != 8:
        sys.exit("%s: bit depth %d, harus 8" % (path, depth))
    bpp = {0: 1, 2: 3, 4: 2, 6: 4}.get(colour)
    if not bpp:
        sys.exit("%s: tipe warna %d tidak didukung" % (path, colour))

    raw = zlib.decompress(b"".join(idat))
    seen = set()
    step = max(1, bpp * 4)
    for line in rows(raw, width, height, bpp):
        for i in range(0, len(line) - bpp + 1, step):
            seen.add(bytes(line[i:i + bpp]))
            if len(seen) >= MIN_COLOURS:
                break
        if len(seen) >= MIN_COLOURS:
            break

    if len(seen) < MIN_COLOURS:
        sys.exit("%s: kosong, hanya %d warna berbeda" % (path, len(seen)))
    print("%s: %dx%d, %d warna berbeda" % (path, width, height, len(seen)))


main()
