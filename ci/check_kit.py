#!/usr/bin/env python3
"""Fail when the app makes by hand what the kit has a part for, or when the kit is more than parts.

Every screen of Broady is made of the parts in kit/, so that all of it looks and feels like one thing. What draws a
surface, a corner or a press in any other way is not allowed in src/. If a part is missing, add it to the kit.

Only the pen draws shapes itself, as it draws small pictures: the pieces of the games and the previews of the layouts.

The kit has no logic of an app: it saves nothing, reads no file and uses no network. That it knows nothing of Broady's
code build.sh shows, which compiles it alone.

Use: python3 ci/check_kit.py
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
PEN = pathlib.Path("src/io/github/eatheun/broady/ui/Pen.java")
# What is not allowed, the words that show it, and what of the kit to use in its place.
BANNED = [
    ("a dialog or a message that is not the kit's", r"\bAlertDialog\b|\bToast\.|\bnew (?:Toast|Dialog)\(|\bclass \w+ extends Dialog\b",
     "the kit's Popup, Question, Picker or Message"),
    ("a control that is not the kit's", r"\bandroid\.widget\.(?:\w*Button|Switch|CheckBox|CheckedTextView|SeekBar|EditText|Spinner)\b",
     "the kit's Button, Switch, TickBox, Choice, Slider or Field"),
    ("a surface or a press made by hand", r"\b(?:Gradient|Ripple|Shape|Paint|RoundedBitmap|StateList)Drawable\b", "the kit's Plate"),
    ("a round corner cut by hand", r"\bViewOutlineProvider\b|\bsetClipToOutline\(", "the kit's Plate.pane"),
    ("a round shape drawn by hand", r"\bdrawRoundRect\(|\baddRoundRect\(", "the kit's Plate"),
    ("a corner typed as a number", r"\bPlate\.\w+\([^;\n]*,\s*\d+f?\)", "one of the corners in Style"),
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
    app = sources("src")
    if app.pop(PEN, None) is None:
        sys.exit("FAIL: %s is gone: name the file that draws the small pictures here" % PEN)
    wrong = ["%s: %s. Use %s instead" % (at, what, use) for what, words, use in BANNED for at in places(app, words)]
    for at in places(sources("kit/src"), NOT_IN_KIT):
        wrong.append("%s: the kit has parts only; what is saved, read or sent belongs to the app" % at)
    if wrong:
        sys.exit("FAIL: " + "\nFAIL: ".join(wrong))
    print("OK: nothing is made by hand that the kit has a part for, and the kit is parts only")


main()
