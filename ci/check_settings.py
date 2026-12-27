#!/usr/bin/env python3
"""Fail when a page of Settings does not hold to its rules.

first: the first page shows at most 9 rows and then Advanced, the last one. With "whole" all of it must
be in sight, with nothing to scroll to.

advanced: the Advanced page has rows. With its switch on all of them can be used; with it off none can,
but for those named after it: Custom cards while recovery mode is on, as that row is the way out of it,
and USB debugging while it is on, as its warning asks to turn it off.

On both, what a finger taps must be at least 76 pixels wide and high. Run this where a pixel is a unit.

A row is counted by its controls: the spoken description of each starts with the title of its row,
"Text size, Large". Only what is inside the scroll view counts, so the shell and the title row do not.

Use: python3 ci/check_settings.py first <Advanced label> [whole]
     python3 ci/check_settings.py advanced on
     python3 ci/check_settings.py advanced off [label of a row to be used all the same, from the top]...
"""
import sys
import xml.etree.ElementTree as ET

from tapbytext import box, dump, norm

MAX_BEFORE = 9
FINGER = 76


def check_first(rows, scroll, advanced, whole):
    if advanced not in rows:
        sys.exit("FAIL: the %r row is not on screen; the rows are %s" % (advanced, list(rows)))
    names = list(rows)
    before, after = names[:names.index(advanced)], names[names.index(advanced) + 1:]
    if not 0 < len(before) <= MAX_BEFORE:
        sys.exit("FAIL: Settings shows %d rows before %r, it must show 1 to %d: %s"
                 % (len(before), advanced, MAX_BEFORE, before))
    if after:
        sys.exit("FAIL: %r must be the last row, but %s follow it" % (advanced, after))
    if whole and scroll.get("scrollable") == "true":
        sys.exit("FAIL: the first page of Settings does not fit on this screen: it scrolls")
    print("OK: %d rows before %r" % (len(before), advanced))


def check_advanced(rows, on, still):
    usable = [name for name in rows if rows[name]]
    want = list(rows) if on else still
    if not rows or usable != want:
        sys.exit("FAIL: Advanced is %s, the rows to be used must be %s, but they are %s"
                 % ("on" if on else "off", want, usable))
    print("OK: %d of %d rows can be used" % (len(usable), len(rows)))


def main():
    args = [norm(arg) for arg in sys.argv[1:]]
    first = args[:1] == ["first"] and (len(args) == 2 or args[2:] == ["whole"])
    advanced = args[:1] == ["advanced"] and (args[1:] == ["on"] or args[1:2] == ["off"])
    if not first and not advanced:
        sys.exit("usage: python3 ci/check_settings.py first <Advanced label> [whole]\n"
                 "       python3 ci/check_settings.py advanced on|off [row to be used all the same, with off]...")
    scroll = next((n for n in ET.fromstring(dump()).iter("node")
                   if n.get("class") == "android.widget.ScrollView"), None)
    if scroll is None:
        sys.exit("FAIL: Settings is not on screen")
    # The title of each row, and whether a control in it can be used.
    rows = {}
    _, top, _, bottom = box(scroll)
    for node in scroll.iter("node"):
        name = norm(node.get("content-desc", ""))
        if node.get("clickable") != "true" or not name:
            continue
        row = name.split(", ")[0]
        rows[row] = rows.get(row, False) or node.get("enabled") == "true"
        x1, y1, x2, y2 = box(node)
        # What the end of the screen cuts off shows less than its size.
        if y1 > top and y2 < bottom and min(x2 - x1, y2 - y1) < FINGER:
            sys.exit("FAIL: %r is %d by %d pixels, less than a finger needs" % (name, x2 - x1, y2 - y1))
    if first:
        check_first(rows, scroll, args[1], len(args) == 3)
    else:
        check_advanced(rows, args[1] == "on", args[2:])


if __name__ == "__main__":
    main()
