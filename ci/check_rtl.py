#!/usr/bin/env python3
"""Fail when a right-to-left layout is not mirrored.

The sidebar sits at the start edge of the layout. When the interface language reads
right-to-left the whole stage mirrors, so the sidebar - and any node inside it - must
appear on the right half of the screen. The script dumps the hierarchy from the device
and checks one node by its text; whitespace is collapsed on both sides, so a two-line
label such as "All\\nApps" matches its one-line form.

Use: check_rtl.py <label> <screen-width>
"""
import re
import subprocess
import sys
import time
from xml.sax.saxutils import unescape

REMOTE = "/sdcard/broady-rtl.xml"


def norm(text):
    return " ".join(text.split())


def dump():
    """Ask uiautomator to write the hierarchy, then read it back until it works."""
    out = ""
    for _ in range(5):
        subprocess.run(["adb", "shell", "rm", "-f", REMOTE], capture_output=True)
        subprocess.run(["adb", "shell", "uiautomator", "dump", REMOTE], capture_output=True)
        out = subprocess.run(["adb", "exec-out", "cat", REMOTE],
                             capture_output=True).stdout.decode("utf-8", "replace")
        if "<hierarchy" in out:
            return out
        time.sleep(2)
    sys.exit("uiautomator dump failed: " + out[:300])


def main():
    if len(sys.argv) != 3:
        sys.exit("usage: check_rtl.py <label> <screen-width>")
    label, width = norm(sys.argv[1]), int(sys.argv[2])
    for tag in re.findall(r"<node\b[^>]*>", dump()):
        text = re.search(r'\btext="([^"]*)"', tag)
        bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
        if not (text and bounds):
            continue
        if norm(unescape(text.group(1))) != label:
            continue
        x1 = int(bounds.group(1))
        if x1 * 2 < width:
            sys.exit("FAIL: %r sits at x=%d of %d; the right-to-left layout is not mirrored"
                     % (label, x1, width))
        print("OK: %r is mirrored onto the right half (x=%d of %d)" % (label, x1, width))
        return
    sys.exit("FAIL: %r is not on screen" % label)


main()