#!/usr/bin/env python3
"""Fail when the app makes by hand what the kit has a part for, more often than it did, or when the kit is more than parts.

The screens move to the parts in kit/ one after another. Until all have, LEFT holds how often each old way is still used
in src/. A count may only go down: over its number is a failure, and so is under it until the number here is made the
same, so what is gone does not come back.

The kit has no logic of an app: it saves nothing, reads no file and uses no network. That it knows nothing of Broady's
code build.sh shows, which compiles it alone.

Use: python3 ci/check_kit.py
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
# What is counted, the words that show it, and how often it is left.
LEFT = [
    ("a dialog or a message that is not the kit's", r"\bAlertDialog\b|\bToast\.|\bnew (?:Toast|Dialog)\(|\bclass \w+ extends Dialog\b", 0),
    ("a button or a row made by hand", r"\bShapes\.pressable\(", 16),
    ("a surface made by hand", r"\bShapes\.(?:card|quiet|chosen|accent|round)\(", 29),
    ("a corner typed as a number", r"\bShapes\.(?:pressable|card|quiet|chosen|accent|round|clip)\([^;\n]*?\b\d+f?\)", 33),
    ("a rounded shape drawn by hand", r"\bdrawRoundRect\(|\baddRoundRect\(", 7),
]
NOT_IN_KIT = r"\bSharedPreferences\b|\bjava\.(?:io|net)\b|\bandroid\.(?:net|provider|database|location|media)\b"
COMMENT = re.compile(r"//[^\n]*|/\*.*?\*/", re.DOTALL)


def sources(folder):
    """The code under a folder by file, without its comments, but with the lines where they were."""
    found = {}
    for f in sorted((ROOT / folder).rglob("*.java")):
        text = f.read_text(encoding="utf-8")
        found[f.relative_to(ROOT)] = COMMENT.sub(lambda m: "\n" * m.group().count("\n"), text)
    if not found:
        sys.exit("FAIL: no source files under " + folder)
    return found


def places(code, words):
    """Where the words are, as file:line."""
    return ["%s:%d" % (f, text.count("\n", 0, m.start()) + 1) for f, text in code.items() for m in re.finditer(words, text)]


def main():
    wrong = []
    app = sources("src")
    for what, words, left in LEFT:
        found = places(app, words)
        print("%d left: %s" % (len(found), what))
        if len(found) > left:
            wrong.append("%s: %d, and it may be %d at most. Use a part of kit/ instead. All of them:\n  %s"
                         % (what, len(found), left, "\n  ".join(found)))
        elif len(found) < left:
            wrong.append("%s: %d now. Good: make its number in ci/check_kit.py %d too" % (what, len(found), len(found)))
    for at in places(sources("kit/src"), NOT_IN_KIT):
        wrong.append("%s: the kit has parts only; what is saved, read or sent belongs to the app" % at)
    if wrong:
        sys.exit("FAIL: " + "\nFAIL: ".join(wrong))
    print("OK: nothing more is made by hand, and the kit is parts only")


main()
