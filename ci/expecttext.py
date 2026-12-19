#!/usr/bin/env python3
"""Check that an exact text is on the emulator screen. Exits non-zero when it is not.

Whitespace is collapsed on both sides before matching, so a two-line label such as
"All\\nApps" matches its one-line form.

Use: expecttext.py <text>
"""
import sys

from tapbytext import dump, norm, nodes


def main():
    want = norm(sys.argv[1])
    if want not in [view["text"] for view in nodes(dump())]:
        sys.exit("text %r is not on screen" % want)


main()
