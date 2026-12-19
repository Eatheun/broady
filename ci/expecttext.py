#!/usr/bin/env python3
"""Check that an exact text is on the emulator screen. Exits non-zero when it is not.

Use: expecttext.py <text>
"""
import sys

from tapbytext import dump, nodes


def main():
    want = sys.argv[1]
    if want not in [node[0] for node in nodes(dump())]:
        sys.exit("text %r is not on screen" % want)


main()
