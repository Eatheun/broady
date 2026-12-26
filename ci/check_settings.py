#!/usr/bin/env python3
"""Fail when Settings is not the short screen it must be.

Settings shows at most 8 rows before its Advanced switch. With the switch off, that row is the last
one and the whole screen fits without scrolling; with it on, more rows follow it. While recovery
mode is on, one row must follow the switch even when it is off: name that row as the last argument.

A button must leave the edge of its row in sight above and below it.

A row is counted by its buttons: each one's spoken description starts with the title of its row,
"High contrast, On". Only what is inside the scroll view counts, so the shell does not.

Use: python3 ci/check_settings.py <Advanced label> on
     python3 ci/check_settings.py <Advanced label> off [recovery row label]
"""
import re
import sys
import xml.etree.ElementTree as ET

from tapbytext import dump, norm

MAX_BEFORE = 8


def span(node):
    """The top and the bottom of a view."""
    box = [int(v) for v in re.findall(r"-?\d+", node.get("bounds"))]
    return box[1], box[3]


def main():
    args = sys.argv[1:]
    if args[1:] != ["on"] and (args[1:2] != ["off"] or len(args) > 3):
        sys.exit("usage: python3 ci/check_settings.py <Advanced label> on|off [recovery row label, with off]")
    advanced, state, recovery = norm(args[0]), args[1], [norm(row) for row in args[2:]]
    scroll = next((n for n in ET.fromstring(dump()).iter("node")
                   if n.get("class") == "android.widget.ScrollView"), None)
    if scroll is None:
        sys.exit("FAIL: Settings is not on screen")
    rows, view = [], span(scroll)
    for row in scroll.iter("node"):
        top, bottom = span(row)
        # A row cut off by the end of the screen shows no edge there.
        if top <= view[0] or bottom >= view[1]:
            continue
        for button in row.findall("node"):
            if button.get("clickable") == "true" and not top < span(button)[0] < span(button)[1] < bottom:
                sys.exit("FAIL: the button %r covers the edge of its row" % button.get("content-desc"))
    for node in scroll.iter("node"):
        title = norm(node.get("content-desc", "")).split(", ")[0]
        if node.get("clickable") == "true" and title and title not in rows:
            rows.append(title)
    if advanced not in rows:
        sys.exit("FAIL: the %r row is not on screen; the rows are %s" % (advanced, rows))
    before, after = rows[:rows.index(advanced)], rows[rows.index(advanced) + 1:]
    if not 0 < len(before) <= MAX_BEFORE:
        sys.exit("FAIL: Settings shows %d rows before %r, it must show 1 to %d: %s"
                 % (len(before), advanced, MAX_BEFORE, before))
    if state == "off" and after != recovery:
        sys.exit("FAIL: Advanced is off, the rows after it must be %s, but they are %s" % (recovery, after))
    if state == "off" and scroll.get("scrollable") == "true":
        sys.exit("FAIL: Settings does not fit on one screen: it scrolls with Advanced off")
    if state == "on" and not after:
        sys.exit("FAIL: Advanced is on, but no row follows it")
    print("OK: %d rows before %r, %d after it" % (len(before), advanced, len(after)))


if __name__ == "__main__":
    main()
