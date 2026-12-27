#!/usr/bin/env python3
"""Fail when a colour is written in the code, or when something written in a palette's colours cannot be read.

Every colour is in res/raw/palettes.css. A lint, like ci/check_strings.py; test.sh runs it first. Three files of the
code may hold eight-digit numbers: the reader that turns the colours in that file into Android's, the ADB protocol,
whose numbers are not colours, and the kit's Style, which has the black and the white that light and shade are made of
in every palette. The kit's sample is no part of the app and has colours of its own.

Each palette is checked in its four looks: by day, by night, and both in high contrast. Text has 4.5 to 1 or more to what
it stands on, and 7 to 1 in high contrast; icons, lines and the pieces of the games have 3 to 1, and icons and lines of
what is chosen 4.5 to 1 in high contrast. Every look has every name.

Use: python3 ci/check_colours.py
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
EXEMPT = {"RuleFile.java", "LocalAdb.java", "Style.java"}
COLOUR = re.compile(r'0x[0-9A-Fa-f]{8}\b|\bColor\.|"#[0-9A-Fa-f]{3,8}"')

LYING = ["ground", "card", "card-2", "raised", "raised-2", "press", "well", "well-2"]
# What is written or drawn, on what, and the least contrast: in normal and in high contrast.
PAIRS = [
    (["ink"], LYING + ["soft"], 4.5, 7),
    (["ink-2"], LYING + ["soft"], 4.5, 4.5),
    (["on-accent"], ["accent", "accent-1", "accent-2"], 4.5, 4.5),
    (["accent"], ["card", "card-2"], 4.5, 4.5),
    (["accent"], ["ground", "raised", "raised-2"], 3, 4.5),
    (["accent"], ["soft", "well", "well-2"], 3, 3),
    (["off"], ["card", "card-2"], 3, 3),
    (["piece-%d" % i for i in range(1, 6)], ["card", "card-2"], 3, 3),
]
# What a look may leave to the look under it: the names that high contrast does not change.
KEPT = {"shadow", "map", "map-ink"} | {"piece-%d" % i for i in range(1, 6)}


def written():
    """The places in the code that hold a colour."""
    files = [f for src in ("src", "kit/src") for f in sorted((ROOT / src).rglob("*.java")) if f.name not in EXEMPT]
    if not files:
        sys.exit("FAIL: no source files under %s" % ROOT)
    return ["%s:%d: %s" % (f.relative_to(ROOT), n, line.strip())
            for f in files for n, line in enumerate(f.read_text(encoding="utf-8").splitlines(), 1)
            if COLOUR.search(line)]


def light(colour):
    """How light a colour is, as the web's rules for contrast say."""
    parts = [int(colour[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    parts = [v / 12.92 if v <= .04045 else ((v + .055) / 1.055) ** 2.4 for v in parts]
    return sum(share * v for share, v in zip((.2126, .7152, .0722), parts))


def contrast(a, b):
    a, b = light(a), light(b)
    return (max(a, b) + .05) / (min(a, b) + .05)


def main():
    bad = written()
    if bad:
        sys.exit("FAIL: a colour is written in the code; put it in res/raw/palettes.css:\n" + "\n".join(bad))

    text = re.sub(r"/\*.*?\*/", "", (ROOT / "res/raw/palettes.css").read_text(encoding="utf-8"), flags=re.DOTALL)
    blocks = {}
    for name, body in re.findall(r"([a-z -]+?)\s*\{([^}]*)\}", text):
        blocks.setdefault(name.strip(), {}).update(re.findall(r"([\w-]+):\s*(#[0-9A-Fa-f]+);", body))
    palettes = list(dict.fromkeys(name.split()[0] for name in blocks if " " in name))
    wrong, pairs, lowest = [], 0, (99, "")
    for palette in palettes:
        for look in ("day", "night"):
            normal = {**blocks.get(look, {}), **blocks.get("%s %s" % (palette, look), {})}
            changed = blocks.get("%s %s-contrast" % (palette, look), {})
            missing = set(normal) - KEPT - set(changed)
            if missing or "line" not in changed:
                wrong.append("%s %s-contrast does not set %s" % (palette, look, ", ".join(sorted(missing)) or "line"))
            for high, colours in enumerate((normal, {**normal, **changed})):
                where = "%s %s%s" % (palette, look, "-contrast" if high else "")
                for inks, under, *least in PAIRS:
                    for ink in inks:
                        for on in under:
                            if ink not in colours or on not in colours:
                                wrong.append("%s has no %s" % (where, ink if ink not in colours else on))
                                continue
                            pairs += 1
                            ratio = contrast(colours[ink], colours[on])
                            if ratio < least[high]:
                                wrong.append("%s: %s on %s is %.2f to 1, and must be %s" % (where, ink, on, ratio, least[high]))
                            if least[high] >= 4.5:
                                lowest = min(lowest, (ratio, "%s on %s, %s" % (ink, on, where)))
    if len(palettes) < 2 or wrong:
        sys.exit("FAIL: res/raw/palettes.css: " + ("\n  ".join(dict.fromkeys(wrong)) or "has no palettes to pick from"))
    print("OK: no colour is written in the code, and %d pairs in %d palettes can be read, text at %.2f to 1 or more (%s)"
          % (pairs, len(palettes), *lowest))


main()
