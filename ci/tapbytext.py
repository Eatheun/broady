#!/usr/bin/env python3
"""Find a view by its text on the emulator, then tap its centre.

The app draws its whole interface itself with no resource-ids, so the only stable
handle is the visible text. The tap point comes from the hierarchy that is actually
on screen, so this script does not care about the 1280x720 stage scale or about
whether the system bars are present.

Use: tapbytext.py <text> [--exact]
  --exact   match exactly, not just a substring

Whitespace is collapsed on both sides before matching, so a two-line label such as
"All\nApps" matches its one-line form. Exits 0 when the text is present, non-zero
when it is not. When several views match, the top-most left one wins; the callers
pass labels that appear once on the screen they tap on.
"""
import re
import subprocess
import sys
import time
from xml.sax.saxutils import unescape

REMOTE = "/sdcard/broady-ui.xml"


def adb(*args, timeout=120):
    return subprocess.run(["adb", *args], capture_output=True, timeout=timeout)


def dump():
    """Ask uiautomator to write the hierarchy, then read it back until it works."""
    out = ""
    for _ in range(5):
        # The old file is removed first so a stale hierarchy is never read back.
        adb("shell", "rm", "-f", REMOTE)
        adb("shell", "uiautomator", "dump", REMOTE)
        out = adb("exec-out", "cat", REMOTE).stdout.decode("utf-8", "replace")
        if "<hierarchy" in out:
            return out
        time.sleep(2)
    sys.exit("uiautomator dump failed: " + out[:300])


def norm(text):
    """Collapse whitespace, so a two-line label matches its one-line form."""
    return " ".join(text.split())


def nodes(xml):
    found = []
    for tag in re.findall(r"<node\b[^>]*>", xml):
        text = re.search(r'\btext="([^"]*)"', tag)
        bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
        if not (text and bounds):
            continue
        x1, y1, x2, y2 = (int(v) for v in bounds.groups())
        found.append((norm(unescape(text.group(1))), x1, y1, x2, y2))
    return found


def main():
    args = sys.argv[1:]
    if not args:
        sys.exit("usage: tapbytext.py <text> [--exact]")
    needle = norm(args[0])
    exact = "--exact" in args

    hits = []
    for text, x1, y1, x2, y2 in nodes(dump()):
        if (text == needle) if exact else (needle in text):
            hits.append((x1, y1, x2, y2, text))
    if not hits:
        sys.exit("text %r is not on screen" % needle)

    hits.sort(key=lambda h: (h[0], h[1]))
    x1, y1, x2, y2, text = hits[0]
    cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
    adb("shell", "input", "tap", str(cx), str(cy))
    print("tapped %r at %d %d" % (text, cx, cy))


if __name__ == "__main__":
    main()
