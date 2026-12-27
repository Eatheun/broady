#!/usr/bin/env python3
"""Read res/raw/palettes.css for the checks, or check that a picture of Settings is in the colours it should be.

Use: python3 ci/palettes.py <picture> <palette> <day|night>   the ground is that of the palette
     python3 ci/palettes.py <picture> <#RRGGBB>               the ground is this colour

The ground is looked at in the margin at the right end of Settings, three quarters down, where no page has anything.
"""
import pathlib
import re
import sys

FILE = pathlib.Path(__file__).resolve().parent.parent / "res/raw/palettes.css"


def blocks():
    """The colours of each block by name, in the order of the file: {"day": ..., "stone day": {"ground": "#E5E2DE", ...}}"""
    text = re.sub(r"/\*.*?\*/", "", FILE.read_text(encoding="utf-8"), flags=re.DOTALL)
    found = {}
    for name, body in re.findall(r"([a-z -]+?)\s*\{([^}]*)\}", text):
        found.setdefault(name.strip(), {}).update(re.findall(r"([\w-]+):\s*(#[0-9A-Fa-f]+);", body))
    return found


def main():
    if len(sys.argv) not in (3, 4):
        sys.exit("usage: python3 ci/palettes.py <picture> <palette> <day|night> | <picture> <#RRGGBB>")
    from samepng import pixels
    want = sys.argv[2] if len(sys.argv) == 3 else blocks()["%s %s" % (sys.argv[2], sys.argv[3])]["ground"]
    width, height, bpp, rows = pixels(sys.argv[1])
    at = (width - 4) * bpp
    got = bytes(rows[height * 3 // 4][at:at + 3])
    if max(abs(a - b) for a, b in zip(got, bytes.fromhex(want[1:]))) > 2:
        sys.exit("FAIL: the ground in %s is #%s, it must be %s" % (sys.argv[1], got.hex().upper(), want))
    print("OK: the ground is %s" % want)


if __name__ == "__main__":
    main()
