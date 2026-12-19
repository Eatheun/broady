#!/usr/bin/env python3
"""Fail when the emulator shows a clickable or adjustable control with no description.

It reads a uiautomator hierarchy - dumped from the device when run with no argument, or read from a
file given as an argument - and checks every interactive node. A node that is clickable, or an
adjustable widget such as a slider or progress bar, must carry a spoken name: its text or its
content description. Static and decorative views are not interactive and are skipped.

Use: python3 ci/check_a11y.py [dump.xml]
"""
import re
import subprocess
import sys
import time
from xml.sax.saxutils import unescape

REMOTE = "/sdcard/broady-a11y.xml"
# Widget classes that are adjustable controls and must be announced with a value and a name.
ADJUSTABLE = ("SeekBar", "Slider", "ProgressBar", "RangeBar", "RatingBar")


def dump():
    """Ask uiautomator to write the hierarchy, then read it back until it works."""
    out = ""
    for _ in range(5):
        subprocess.run(["adb", "shell", "rm", "-f", REMOTE], capture_output=True)
        subprocess.run(["adb", "shell", "uiautomator", "dump", REMOTE], capture_output=True)
        out = subprocess.run(["adb", "exec-out", "cat", REMOTE], capture_output=True).stdout.decode("utf-8", "replace")
        if "<hierarchy" in out:
            return out
        time.sleep(2)
    sys.exit("uiautomator dump failed: " + out[:300])


def attrs_of(tag):
    return dict(re.findall(r'([\w-]+)="([^"]*)"', tag))


def main():
    if len(sys.argv) > 1:
        with open(sys.argv[1], encoding="utf-8") as f:
            xml = f.read()
    else:
        xml = dump()

    bad = []
    for tag in re.findall(r"<node\b[^>]*>", xml):
        a = attrs_of(tag)
        clickable = a.get("clickable") == "true"
        cls = a.get("class", "")
        adjustable = any(k in cls for k in ADJUSTABLE)
        if not (clickable or adjustable):
            continue
        text = unescape(a.get("text", "")).strip()
        desc = unescape(a.get("content-desc", "")).strip()
        if not text and not desc:
            bad.append("class=%s bounds=%s" % (cls, a.get("bounds", "?")))

    if bad:
        for b in bad:
            print("FAIL: interactive control with no description: " + b)
        sys.exit(1)
    print("OK: every clickable and adjustable control has a description")


main()