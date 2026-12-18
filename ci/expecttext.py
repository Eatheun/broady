#!/usr/bin/env python3
"""Pastikan sebuah teks ada di layar emulator, cocok persis. Keluar bukan nol bila tidak ada.

Pakai: expecttext.py <teks>
"""
import sys

from tapbytext import dump, nodes


def main():
    want = sys.argv[1]
    if want not in [node[0] for node in nodes(dump())]:
        sys.exit("teks %r tidak ada di layar" % want)


main()
