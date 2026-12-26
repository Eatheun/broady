#!/usr/bin/env python3
"""Fail when two of Broady's controls on the screen partly overlap, or one leaves the screen.

A control is a clickable view of Broady's. Two controls may sit side by side, or one may
hold the other, as a card holds its buttons; one that covers part of another is the
overlap class of bug, where a tap meant for one lands on the other. Every control must
also lie inside the screen of the given size and have an area.

Use: python3 ci/check_overlap.py <screen width> <screen height> [<pixels two may share>]

At a scale that is no whole number, places and sizes are rounded apart, so neighbours can share one pixel.
"""
import sys

from tapbytext import dump, nodes

PKG = "io.github.eatheun.broady"


def inside(a, b):
    """Whether box a lies wholly inside box b; boxes are (left, top, right, bottom)."""
    return b[0] <= a[0] and b[1] <= a[1] and a[2] <= b[2] and a[3] <= b[3]


def overlap(a, b, slack):
    """Whether boxes a and b share an area, not just an edge or slack pixels of one."""
    return a[0] < b[2] - slack and b[0] < a[2] - slack and a[1] < b[3] - slack and b[1] < a[3] - slack


def name(view):
    return "%s %r %s" % (view.get("class", ""), view["text"] or view["content-desc"], view["bounds"])


def main():
    w, h = int(sys.argv[1]), int(sys.argv[2])
    slack = int(sys.argv[3]) if len(sys.argv) > 3 else 0
    screen = (0, 0, w, h)
    controls = [v for v in nodes(dump()) if v.get("package") == PKG and v.get("clickable") == "true"]
    bad = []
    for view in controls:
        box = view["bounds"]
        if box[2] <= box[0] or box[3] <= box[1] or not inside(box, screen):
            bad.append("off the %dx%d screen or empty: %s" % (w, h, name(view)))
    for i, a in enumerate(controls):
        for b in controls[i + 1:]:
            p, q = a["bounds"], b["bounds"]
            if overlap(p, q, slack) and not inside(p, q) and not inside(q, p):
                bad.append("overlapping: %s and %s" % (name(a), name(b)))
    if bad:
        for b in bad:
            print("FAIL: " + b)
        sys.exit(1)
    print("OK: %d controls, none partly over another, all on the screen" % len(controls))


main()
