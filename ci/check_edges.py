#!/usr/bin/env python3
"""Fail when a screen's content does not run from edge to edge, as Home's does.

The widest part of Broady's screen that does not fill the whole width, such as the card of All Apps
or a row of Settings, must start and end the same gap from the edges of the screen. Run this under a
layout whose shell is along the top or the bottom.

Use: python3 ci/check_edges.py <screen width> <gap>
"""
import sys

from tapbytext import dump, nodes

PKG = "io.github.eatheun.broady"


def main():
    width, gap = int(sys.argv[1]), int(sys.argv[2])
    spans = [(v["bounds"][2] - v["bounds"][0], v["bounds"]) for v in nodes(dump()) if v.get("package") == PKG]
    wide, box = max([s for s in spans if s[0] < 0.99 * width] or [(0, (0, 0, 0, 0))])
    if abs(box[0] - gap) > 1 or abs(width - box[2] - gap) > 1:
        sys.exit("FAIL: the content spans x=%d..%d of %d, it must leave %d on both sides" % (box[0], box[2], width, gap))
    print("OK: the content spans x=%d..%d of %d" % (box[0], box[2], width))


main()
