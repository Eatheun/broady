#!/usr/bin/env python3
"""Fail when a screen's content does not start and end where Home's cards do.

First, on Home, --card prints where the card with this text starts and ends, in pixels. A card is the
outermost view around the text that does not fill the whole width.

Then, on another screen, the widest part of it that does not fill the whole width, such as the card of
All Apps or a row of Settings, must start and end at the pixels measured on Home, but for one of rounding.

Use: python3 ci/check_edges.py <screen width> --card <text>
     python3 ci/check_edges.py <screen width> <start> <end>
"""
import sys
import xml.etree.ElementTree as ET

from tapbytext import box, dump, nodes, norm

PKG = "io.github.eatheun.broady"


def around(node, text):
    """The views from this one down to the one with the text, or none."""
    if norm(node.get("text", "")) == text:
        return [node]
    for child in node:
        path = around(child, text)
        if path:
            return [node] + path
    return []


def main():
    width = int(sys.argv[1])

    def narrower(bounds):
        return 0 < bounds[2] - bounds[0] < 0.99 * width

    if sys.argv[2] == "--card":
        text = norm(sys.argv[3])
        card = next((box(v) for v in around(ET.fromstring(dump()), text) if narrower(box(v))), None)
        if card is None:
            sys.exit("FAIL: no card with %r is on screen" % text)
        print(card[0], card[2])
        return
    start, end = int(sys.argv[2]), int(sys.argv[3])
    parts = [v["bounds"] for v in nodes(dump()) if v.get("package") == PKG and narrower(v["bounds"])]
    if not parts:
        sys.exit("FAIL: nothing of Broady's is on screen")
    widest = max(parts, key=lambda b: b[2] - b[0])
    said = "the content spans x=%d..%d, Home's cards x=%d..%d" % (widest[0], widest[2], start, end)
    if abs(widest[0] - start) > 1 or abs(widest[2] - end) > 1:
        sys.exit("FAIL: " + said)
    print("OK: " + said)


main()
