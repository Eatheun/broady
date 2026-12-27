#!/usr/bin/env python3
"""Find a view by its text or its content description on the emulator, then tap its centre.

The app draws its whole interface itself with no resource-ids, so the only stable
handle is the visible text. Some controls are icons with no visible label and are
carried by a content description instead, so a description counts as a match too;
that is how the menu is tapped, since the shell's buttons are icons. The tap point
comes from the hierarchy that is actually on screen, so this script does not care
about the 1280x720 stage scale or about whether the system bars are present.

The other screen checks import dump, nodes, box and norm from here, and tapbyid.py tap.

Use: tapbytext.py <text> [--exact] [--desc | --text] [--where]
  --exact   match exactly, not just a substring
  --desc    match the content description only, for a control whose name is written beside it too
  --text    match the visible text only, for a control whose name another view is described with too
  --where   print the point as "x y" and do not tap, for a tap that cannot wait for the screen to be read

Whitespace is collapsed on both sides before matching, so a two-line label such as
"All\\nApps" matches its one-line form. Exits 0 when the text is present, non-zero
when it is not or when the device did not take the tap.

When several views match, the one nearest the top or the left edge of the screen
wins. Broady's menu is the shell, along one edge of every screen: across the top in
the built-in layout, and down the left side whenever this script taps it on a start
shell. Content can carry the same name further in, such as the Android Settings app
among the Home shortcuts or in the All Apps grid, and must not be tapped in its place.
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

REMOTE = "/sdcard/broady-ui.xml"


def adb(*args):
    """Run adb. For ci/boot.sh, ADB_SECONDS is the limit of one call and ADB_HUNG the file that names one with no answer."""
    try:
        return subprocess.run(["adb", *args], capture_output=True, timeout=int(os.environ.get("ADB_SECONDS", 120)))
    except subprocess.TimeoutExpired:
        if "ADB_HUNG" in os.environ:
            with open(os.environ["ADB_HUNG"], "w") as hung:
                print("adb", *args, file=hung)
        raise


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


def tap(x, y):
    """Tap the screen once, and exit with what the device said when it did not take the tap."""
    done = adb("shell", "input", "tap", str(x), str(y))
    if done.returncode:
        sys.exit("the tap at %d %d failed: %s" % (x, y, (done.stdout + done.stderr).decode("utf-8", "replace").strip()))


def norm(text):
    """Collapse whitespace, so a two-line label matches its one-line form."""
    return " ".join(text.split())


def box(node):
    """The bounds of one view as (left, top, right, bottom)."""
    return tuple(int(v) for v in re.findall(r"-?\d+", node.get("bounds", "[0,0][0,0]")))


def nodes(xml):
    """The attributes of every view, with normalised text, its name, how many views it holds, and its bounds as (left, top,
    right, bottom)."""
    found = []
    for node in ET.fromstring(xml).iter("node"):
        view = dict(node.attrib)
        view["text"] = norm(node.get("text", ""))
        view["content-desc"] = norm(node.get("content-desc", ""))
        view["name"] = view["content-desc"] or view["text"]
        view["holds"] = len(node)
        view["bounds"] = box(node)
        found.append(view)
    return found


def main():
    args = sys.argv[1:]
    if not args:
        sys.exit("usage: tapbytext.py <text> [--exact] [--desc | --text] [--where]")
    needle = norm(args[0])
    exact = "--exact" in args
    fields = ("content-desc",) if "--desc" in args else ("text",) if "--text" in args else ("text", "content-desc")

    hits = []
    for view in nodes(dump()):
        for label in (view[field] for field in fields):
            if not label:
                continue
            if (label == needle) if exact else (needle in label):
                hits.append((view["bounds"], label))
                break
    if not hits:
        sys.exit("text %r is not on screen" % needle)

    (x1, y1, x2, y2), text = min(hits, key=lambda hit: (min(hit[0][0], hit[0][1]), hit))
    cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
    if "--where" in args:
        print(cx, cy)
        return
    tap(cx, cy)
    print("tapped %r at %d %d" % (text, cx, cy))


if __name__ == "__main__":
    main()
