#!/usr/bin/env python3
"""Fail when Settings is not the short screen it must be.

Settings shows at most 8 rows before its Advanced switch. With the switch off, that row is the last
one and the whole screen fits without scrolling; with it on, more rows follow it.

A row is counted by its buttons: each one's spoken description starts with the title of its row,
"High contrast, On". Only what is inside the scroll view counts, so the shell does not.

Use: python3 ci/check_settings.py <Advanced label> <off|on>
"""
import sys
import xml.etree.ElementTree as ET

from tapbytext import dump, norm

MAX_BEFORE = 8


def main():
    if len(sys.argv) != 3 or sys.argv[2] not in ("off", "on"):
        sys.exit("usage: python3 ci/check_settings.py <Advanced label> <off|on>")
    advanced, state = norm(sys.argv[1]), sys.argv[2]
    scroll = next((n for n in ET.fromstring(dump()).iter("node")
                   if n.get("class") == "android.widget.ScrollView"), None)
    if scroll is None:
        sys.exit("FAIL: Settings is not on screen")
    rows = []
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
    if state == "off" and after:
        sys.exit("FAIL: Advanced is off, but these rows follow it: %s" % after)
    if state == "off" and scroll.get("scrollable") == "true":
        sys.exit("FAIL: Settings does not fit on one screen: it scrolls with Advanced off")
    if state == "on" and not after:
        sys.exit("FAIL: Advanced is on, but no row follows it")
    print("OK: %d rows before %r, %d after it" % (len(before), advanced, len(after)))


if __name__ == "__main__":
    main()
