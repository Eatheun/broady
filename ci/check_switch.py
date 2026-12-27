#!/usr/bin/env python3
"""Fail unless a switch is on, or off, in what Android hands to a screen reader.

A switch, or the row of Settings it stands in, is found by its spoken description. In such a row only the row
can be tapped, not the switch. The app sets this state together with the place of the thumb.

Use: python3 ci/check_switch.py <description> on|off
"""
import sys

from tapbytext import dump, nodes, norm


def main():
    if len(sys.argv) != 3 or sys.argv[2] not in ("on", "off"):
        sys.exit("usage: python3 ci/check_switch.py <description> on|off")
    want = norm(sys.argv[1])
    found = [v for v in nodes(dump())
             if v["content-desc"] == want and v.get("checkable") == "true" and v.get("clickable") == "true"]
    if len(found) != 1:
        sys.exit("FAIL: %d switches are named %r, there must be one" % (len(found), want))
    if (found[0].get("checked") == "true") != (sys.argv[2] == "on"):
        sys.exit("FAIL: the switch %r is not %s" % (want, sys.argv[2]))
    print("OK: %r is %s" % (want, sys.argv[2]))


if __name__ == "__main__":
    main()
