#!/usr/bin/env python3
"""Check that an exact text is on the emulator screen. Exits non-zero when it is not.

Whitespace is collapsed on both sides before matching, so a two-line label such as
"All\\nApps" matches its one-line form. With --desc the spoken description is matched
instead of the visible text, which tells apart two buttons with the same label, such as
"Location (GPS), Allowed" and "Notification access, Allowed".

Use: expecttext.py <text> [--desc]
"""
import sys

from tapbytext import dump, norm, nodes


def main():
    want = norm(sys.argv[1])
    field = "content-desc" if "--desc" in sys.argv[2:] else "text"
    if want not in [view[field] for view in nodes(dump())]:
        sys.exit("%s %r is not on screen" % ("description" if field == "content-desc" else "text", want))


main()
