#!/usr/bin/env python3
"""Cetak "lebar tinggi" sebuah PNG. Hanya membaca header IHDR."""
import struct
import sys


def main():
    with open(sys.argv[1], "rb") as f:
        head = f.read(24)
    if head[:8] != b"\x89PNG\r\n\x1a\n":
        sys.exit("bukan PNG: " + sys.argv[1])
    width, height = struct.unpack(">II", head[16:24])
    print(width, height)


main()