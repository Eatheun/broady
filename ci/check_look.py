#!/usr/bin/env python3
"""Fail when parts of a screen of Broady do not line up, or run into each other.

Use: check_look.py home <screen width> <screen height> <play> <pause>
     check_look.py mini <play>
     check_look.py firstrun <done> <start of a layout tile's description>
     check_look.py setup <every text of the first-run card> ...
     check_look.py languages <the arrow's description> <how many languages>

home: the play button, found by its description while music is paused or plays, ends 8 units or more above the bottom of
its card; the player's icon is level with its name; and a level in the bar, whose percent keeps 6 units free at each side of
its button, is 12 units or more from the next text beside it. mini: nothing thinner than a letter, such as a line, is in the mini player. firstrun: Done ends where the layout
tiles do. setup: a screen reader finds the first-run card and nothing else, so no part of Home behind it. languages: the first start offers so many languages, none of them picked, and its arrow does nothing yet. The screen is at 160 dpi.
"""
import re
import sys

from tapbytext import dump, nodes

LEVEL = r"\d+%"


def inside(a, b):
    """Whether box a lies wholly inside box b; boxes are (left, top, right, bottom)."""
    return b[0] <= a[0] and b[1] <= a[1] and a[2] <= b[2] and a[3] <= b[3]


def area(b):
    return (b[2] - b[0]) * (b[3] - b[1])


def described(views, names):
    hits = [v["bounds"] for v in views if v["content-desc"] in names]
    if not hits:
        sys.exit("FAIL: none of %s is on screen" % (names,))
    return hits


def card_of(views, box):
    """The smallest clickable view around a box."""
    around = [v["bounds"] for v in views
              if v.get("clickable") == "true" and v["bounds"] != box and inside(box, v["bounds"])]
    return min(around, key=area) if around else sys.exit("FAIL: no card around %s" % (box,))


def home(views, w, h, *play):
    unit = max(1, min(w / 1600, h / 900))
    bad = []
    button = described(views, play)[0]
    card = card_of(views, button)
    gap = (card[3] - button[3]) / unit
    print("the play button ends %.1f units above the bottom of its card: %s in %s" % (gap, button, card))
    # What is read of the screen ends where the navigation bar would be, also while that is hidden.
    if button[3] - button[1] < button[2] - button[0] - 1:
        print("not checked: the button is cut off where the reading of the screen ends")
    elif gap < 8:
        bad.append("the play button is on the bottom edge of its card")

    size = round(24 * unit)
    icons = [v["bounds"] for v in views if v["class"].endswith("ImageView") and inside(v["bounds"], card)
             and abs(v["bounds"][2] - v["bounds"][0] - size) <= 1 and abs(v["bounds"][3] - v["bounds"][1] - size) <= 1]
    texts = [v["bounds"] for v in views if v["text"] and inside(v["bounds"], card)]
    if len(icons) != 1 or not texts:
        sys.exit("FAIL: the player's icon is not on its card: %s" % icons)
    name = min(texts, key=lambda b: b[1])
    off = (icons[0][1] + icons[0][3] - name[1] - name[3]) / 2 / unit
    print("the player's icon is %.1f units below the middle of its name" % off)
    if abs(off) > 3:
        bad.append("the player's icon is not level with its name")

    def words(v):
        """Where the text of a view can be: a level's is in the middle of its button."""
        left, top, right, bottom = v["bounds"]
        side = 6 * unit if re.fullmatch(LEVEL, v["text"]) and v.get("clickable") == "true" else 0
        return left + side, top, right - side, bottom

    shown = [(words(v), v["text"]) for v in views if v["text"]]
    for a, level in shown:
        if not re.fullmatch(LEVEL, level):
            continue
        for b, text in shown:
            if b[1] < a[3] and a[1] < b[3] and b[0] > a[0]:
                gap = (b[0] - a[2]) / unit
                if gap < 11.9:
                    bad.append("%s is %.1f units from %r" % (level, gap, text))
    return bad


def mini(views, play):
    # The lowest one, as Home may have one too.
    card = card_of(views, max(described(views, (play,)), key=lambda b: b[1]))
    thin = [v["bounds"] for v in views if inside(v["bounds"], card) and v["bounds"][2] - v["bounds"][0] < 6]
    return ["a line is in the mini player: %s" % (b,) for b in thin]


def firstrun(views, done, tile):
    end = described(views, (done,))[0][3] if any(v["content-desc"] == done for v in views) else \
        next((v["bounds"][3] for v in views if v["text"] == done), 0)
    tiles = {v["bounds"][3] for v in views if v["content-desc"].startswith(tile + ", ")}
    print("Done ends at %d and the layout tiles at %s" % (end, sorted(tiles)))
    return [] if tiles and all(abs(end - t) <= 2 for t in tiles) else ["Done does not end where the layout tiles do"]


def setup(views, title, *texts):
    one = "|".join(re.escape(" ".join(t.split())) for t in (title, *texts))
    # A row's button and a layout's tile are read with what they belong to: "Location, Allow".
    names = [t for v in views for t in (v["text"], v["content-desc"]) if t]
    print("a screen reader finds: %s" % "; ".join(names))
    bad = [] if title in names else ["the first-run card is not up"]
    return bad + ["not on the first-run card: %r" % n for n in names if not re.fullmatch("(%s)(, (%s))*" % (one, one), n)]


def languages(views, arrow, count):
    tiles = [v for v in views if v.get("checkable") == "true"]
    picked = [v["name"] for v in tiles if v.get("checked") == "true"]
    arrows = [v for v in views if v["content-desc"] == arrow]
    print("languages: %s" % ", ".join(v["name"] for v in tiles))
    bad = [] if len(tiles) == int(count) else ["%d languages are offered, it must be %s" % (len(tiles), count)]
    bad += ["%s is picked before anything was tapped" % name for name in picked]
    if len(arrows) != 1:
        return bad + ["%d views are named '%s', there must be one" % (len(arrows), arrow)]
    return bad + (["the arrow goes on with nothing picked"] if arrows[0].get("enabled") == "true" else [])


def main():
    what, args = sys.argv[1], sys.argv[2:]
    views = nodes(dump())
    if what == "home":
        bad = home(views, int(args[0]), int(args[1]), *args[2:])
    else:
        bad = {"mini": mini, "firstrun": firstrun, "setup": setup, "languages": languages}[what](views, *args)
    for b in bad:
        print("FAIL: " + b)
    if bad:
        sys.exit(1)
    print("OK: %s is as it should be" % what)


main()
