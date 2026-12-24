#!/usr/bin/env python3
"""Fail when a right-to-left screen is laid out wrongly.

In a right-to-left language the content mirrors, so a label that starts a row lies nearer to the
right edge of the screen than to the left edge. A shell on the start edge does not mirror: Left and
Right in Settings are physical sides, because the choice is about where the driver sits, and the
shell must be on the side the setting names. Run this under a layout whose shell is on the start
edge: a shell along the top or the bottom spans the whole screen and has no side to check.

The shell's menu buttons are icons carried by a content description, so the menu label is matched
by text or by content description, like ci/tapbytext.py. It must be on screen exactly once: a
second one is a shell that was left behind.

Use: python3 ci/check_rtl.py <menu label> <left|right> <row label> <screen width>
"""
import sys

from tapbytext import dump, norm, nodes


def find_text(views, label):
    for view in views:
        if view["text"] == label:
            return view["bounds"]
    sys.exit("FAIL: %r is not on screen" % label)


def find_menu(views, label):
    hits = [view["bounds"] for view in views if label in (view["text"], view["content-desc"])]
    if not hits:
        sys.exit("FAIL: %r is not on screen" % label)
    if len(hits) > 1:
        sys.exit("FAIL: %r is on screen %d times: a shell was left behind" % (label, len(hits)))
    return hits[0]


def main():
    if len(sys.argv) != 5 or sys.argv[2] not in ("left", "right"):
        sys.exit("usage: python3 ci/check_rtl.py <menu label> <left|right> <row label> <screen width>")
    menu, side, row, width = norm(sys.argv[1]), sys.argv[2], norm(sys.argv[3]), int(sys.argv[4])
    views = nodes(dump())

    x1, _, x2, _ = find_menu(views, menu)
    if (x1 + x2 < width) != (side == "left"):
        sys.exit("FAIL: the shell is not on the %s: %r spans x=%d..%d of %d" % (side, menu, x1, x2, width))
    x1, _, x2, _ = find_text(views, row)
    if width - x2 >= x1:
        sys.exit("FAIL: the content is not mirrored: %r spans x=%d..%d of %d" % (row, x1, x2, width))
    print("OK: the content is mirrored and the shell is on the %s" % side)


if __name__ == "__main__":
    main()
