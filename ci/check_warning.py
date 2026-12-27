#!/usr/bin/env python3
"""Fail unless a warning on the screen is written as strongly as the title of its row.

Both are found by their texts, and their colours are read from a picture of the same screen. A text is as strong as the
pixel in its box that differs most from the box's corner, which is the card. Quiet text reaches 0.89 of its title at most
in any palette (res/raw/palettes.css), and what is not available less.

Use: python3 ci/check_warning.py <picture> <title> <warning>
"""
import sys

from samepng import pixels
from tapbytext import dump, nodes, norm

LEAST = 0.94


def strength(picture, views, text):
    """How far the letters of a text are from what they stand on, in levels of 255."""
    boxes = [v["bounds"] for v in views if v["text"] == norm(text)]
    if len(boxes) != 1:
        sys.exit("FAIL: %r is on the screen %d times, it must be there once" % (text, len(boxes)))
    left, top, right, bottom = boxes[0]
    width, height, bpp, rows = picture
    left, top, right, bottom = max(left, 0), max(top, 0), min(right, width), min(bottom, height)
    card = rows[top][left * bpp:left * bpp + 3]
    return max(abs(a - b) for y in range(top, bottom) for x in range(left, right)
               for a, b in zip(rows[y][x * bpp:x * bpp + 3], card))


def main():
    if len(sys.argv) != 4:
        sys.exit("usage: python3 ci/check_warning.py <picture> <title> <warning>")
    picture, views = pixels(sys.argv[1]), nodes(dump())
    title, warning = (strength(picture, views, text) for text in sys.argv[2:])
    if warning < LEAST * title:
        sys.exit("FAIL: the warning is %d levels from its card, and its title %d" % (warning, title))
    print("OK: the warning is %d levels from its card, and its title %d" % (warning, title))


if __name__ == "__main__":
    main()
