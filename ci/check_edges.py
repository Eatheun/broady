#!/usr/bin/env python3
"""Fail when a screen's content does not start and end where Home's cards do.

First, on Home, --card prints where the card with this text starts and ends, in pixels. A card is the
outermost view around the text that does not fill the whole width.

Then, on another screen, the widest line of it that does not fill all the width beside the bar, such as the
card of All Apps or two cards of Settings side by side, must start and end at the pixels measured on Home, but for
one of rounding. Parts are on one line when they share their top and their bottom and only a gap is
between them. The bar, which is a card with the edges of Home's cards on every screen, is left out with
all that is in it, as one of its buttons may stand beside a line of the screen: it is the outermost view
around the button named last that does not fill the whole width. A view with no name and nothing in it is left out too:
nobody sees it, as the stage under All Apps while no Home stands on it.

Use: python3 ci/check_edges.py <screen width> --card <text>
     python3 ci/check_edges.py <screen width> <start> <end> <a button of the bar>
"""
import sys
import xml.etree.ElementTree as ET

from tapbytext import box, dump, nodes, norm

PKG = "io.github.eatheun.broady"


def around(node, text):
    """The views from this one down to the one with the text or the description, or none."""
    if text in (norm(node.get("text", "")), norm(node.get("content-desc", ""))):
        return [node]
    for child in node:
        path = around(child, text)
        if path:
            return [node] + path
    return []


def within(part, card):
    """Whether a part is all inside a card, or is the card."""
    return part[0] >= card[0] and part[1] >= card[1] and part[2] <= card[2] and part[3] <= card[3]


def room(bar, width):
    """From where to where the bar leaves the screen free: beside it when it stands at a side."""
    if bar[2] - bar[0] > bar[3] - bar[1]:
        return 0, width
    return (bar[2], width) if bar[0] < width - bar[2] else (0, bar[0])


def main():
    width = int(sys.argv[1])

    def narrower(left, right):
        return 0 < right - left < 0.99 * width

    def card(screen, text):
        """Where the card with this text or button is."""
        path = [box(v) for v in around(ET.fromstring(screen), norm(text))]
        found = next((b for b in path if narrower(b[0], b[2])), None)
        return found or sys.exit("FAIL: no card with %r is on screen" % text)

    screen = dump()
    if sys.argv[2] == "--card":
        left, _, right, _ = card(screen, sys.argv[3])
        print(left, right)
        return
    start, end, bar = int(sys.argv[2]), int(sys.argv[3]), card(screen, sys.argv[4])
    free, close = room(bar, width), 0.005 * width
    parts = [v["bounds"] for v in nodes(screen) if v.get("package") == PKG and (v["holds"] or v["name"])
             and not within(v["bounds"], bar)
             and (v["bounds"][0] > free[0] + close or v["bounds"][2] < free[1] - close)]
    spans = []
    line = None
    for top, bottom, left, right in sorted((t, b, l, r) for l, t, r, b in parts if narrower(l, r)):
        if line == (top, bottom) and left - spans[-1][1] <= 0.02 * width:
            spans[-1][1] = max(spans[-1][1], right)
        else:
            spans.append([left, right])
        line = top, bottom
    spans = [span for span in spans if narrower(*span)]
    if not spans:
        sys.exit("FAIL: nothing of Broady's is on screen")
    left, right = max(spans, key=lambda span: span[1] - span[0])
    said = "the content spans x=%d..%d, Home's cards x=%d..%d" % (left, right, start, end)
    if abs(left - start) > 1 or abs(right - end) > 1:
        sys.exit("FAIL: " + said)
    print("OK: " + said)


main()
