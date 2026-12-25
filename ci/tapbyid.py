#!/usr/bin/env python3
"""Tap a view of Android's own screens by its resource-id, for the dialogs Broady hands over to.

Broady's own views have no resource-ids and are tapped by their text (tapbytext.py). The
system dialogs it opens, such as the location permission and the home app choice, have
resource-ids, while their wording changes between Android versions and languages, so they
are tapped by id instead. The pattern is a regular expression searched in the resource-id,
so ':id/permission_allow' matches every allow button of the permission dialog whatever
its package. When several views match, the one nearest the top wins.

Use: tapbyid.py <pattern>
Exits 0 after the tap, non-zero when the device did not take it or when no view matches;
for no match the views on screen that have a resource-id or a text are listed, to show
what was there instead.
"""
import re
import sys

from tapbytext import dump, nodes, tap


def main():
    if len(sys.argv) != 2:
        sys.exit("usage: tapbyid.py <pattern>")
    pattern = re.compile(sys.argv[1])
    views = nodes(dump())
    hits = [v for v in views if pattern.search(v.get("resource-id", ""))]
    if not hits:
        for v in views:
            if v.get("resource-id") or v["text"]:
                print("  on screen: id=%r text=%r" % (v.get("resource-id", ""), v["text"]), file=sys.stderr)
        sys.exit("no view with a resource-id matching %r" % sys.argv[1])
    view = min(hits, key=lambda v: (v["bounds"][1], v["bounds"][0]))
    x1, y1, x2, y2 = view["bounds"]
    tap((x1 + x2) // 2, (y1 + y2) // 2)
    print("tapped %s %r" % (view.get("resource-id"), view["text"]))


if __name__ == "__main__":
    main()
