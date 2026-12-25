#!/usr/bin/env python3
"""Fail unless exactly the named button of a choice row in Settings is selected.

This reads the selected state Android hands to a screen reader. The app sets it together with the
highlight. A button is found by its spoken description, "Speedometer, mph".

Use: python3 ci/check_choice.py <row title> <label that must be selected> <every label of the row>...
"""
import sys

from tapbytext import dump, nodes, norm


def main():
    if len(sys.argv) < 5:
        sys.exit("usage: python3 ci/check_choice.py <row title> <selected label> <every label of the row>...")
    title, want, *labels = [norm(arg) for arg in sys.argv[1:]]
    views = nodes(dump())
    selected = []
    for label in labels:
        found = [v for v in views if v["content-desc"] == "%s, %s" % (title, label)]
        if len(found) != 1:
            sys.exit("FAIL: %d buttons are named '%s, %s', there must be one" % (len(found), title, label))
        if found[0].get("selected") == "true":
            selected.append(label)
    if selected != [want]:
        sys.exit("FAIL: %s has %s selected, it must be only %s" % (title, selected or "nothing", want))
    print("OK: %s has only %s selected" % (title, want))


if __name__ == "__main__":
    main()
