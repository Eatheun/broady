#!/usr/bin/env python3
"""Fail when the emulator shows a clickable or adjustable control with no description.

It checks every interactive view on the screen. A view that is clickable, or an adjustable
widget such as a slider or progress bar, must carry a spoken name: its text or its content
description. Static and decorative views are not interactive and are skipped.

Use: python3 ci/check_a11y.py
"""
import sys

from tapbytext import dump, nodes

# Widget classes that are adjustable controls and must be announced with a value and a name.
ADJUSTABLE = ("SeekBar", "Slider", "ProgressBar", "RangeBar", "RatingBar")


def main():
    bad = []
    for view in nodes(dump()):
        cls = view.get("class", "")
        if view.get("clickable") != "true" and not any(k in cls for k in ADJUSTABLE):
            continue
        if not view["text"] and not view["content-desc"]:
            bad.append("class=%s bounds=%s" % (cls, view["bounds"]))

    if bad:
        for b in bad:
            print("FAIL: interactive control with no description: " + b)
        sys.exit(1)
    print("OK: every clickable and adjustable control has a description")


main()
