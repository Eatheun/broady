#!/usr/bin/env python3
"""Fail when a right-to-left screen is laid out wrongly.

In a right-to-left language the content mirrors, so a label that starts a row lies nearer to the
right edge of the screen than to the left edge. The menu bar does not mirror: Left and Right in
Settings are physical sides, because the choice is about where the driver sits.

Use: check_rtl.py <menu label> <left|right> <row label> <screen width>
"""
import sys

from tapbytext import dump, norm, nodes


def find(views, label):
    for view in views:
        if view["text"] == label:
            return view["bounds"]
    sys.exit("FAIL: %r is not on screen" % label)


def main():
    if len(sys.argv) != 5 or sys.argv[2] not in ("left", "right"):
        sys.exit("usage: check_rtl.py <menu label> <left|right> <row label> <screen width>")
    menu, side, row, width = norm(sys.argv[1]), sys.argv[2], norm(sys.argv[3]), int(sys.argv[4])
    views = nodes(dump())

    x1, _, x2, _ = find(views, menu)
    if (x1 + x2 < width) != (side == "left"):
        sys.exit("FAIL: the menu bar is not on the %s: %r spans x=%d..%d of %d" % (side, menu, x1, x2, width))
    x1, _, x2, _ = find(views, row)
    if width - x2 >= x1:
        sys.exit("FAIL: the content is not mirrored: %r spans x=%d..%d of %d" % (row, x1, x2, width))
    print("OK: the content is mirrored and the menu bar is on the %s" % side)


main()
