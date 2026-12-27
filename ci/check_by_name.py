#!/usr/bin/env python3
"""Fail when the app's code finds a class, method, field or resource by its name.

R8 (see build.sh) leaves out what no code names, and does not warn when something is found by a name in a text: that
fails only while Broady runs. Such code needs a rule in shrink.pro.
This is a hint that knows the usual forms, not a proof.
The methods a custom card calls have their rule; ci/boot.sh calls each of them on an emulator.

Use: python3 ci/check_by_name.py
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
BY_NAME = re.compile(
    r"\bClass\.forName\b|\bloadClass\(|\bnewInstance\(|\bgetIdentifier\(|\bEnum\.valueOf\(|\bServiceLoader\b"
    r"|\.get(Declared)?(Method|Field|Constructor)s?\(|\b(ObjectAnimator|PropertyValuesHolder)\.of\w+\([^;]*\"|\bAnimatorInflater\b"
    r"|\bLayoutInflater\b|\bParcelable\b|\bSerializable\b|\bObjectInputStream\b|\bnative\s+\w")
TEXT_OR_COMMENT = re.compile(r'"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\'|//[^\n]*|/\*.*?\*/', re.S)


def without_comments(java):
    """The source with each comment as a space and its line breaks, so every line keeps its number."""
    return TEXT_OR_COMMENT.sub(lambda m: " " + "\n" * m[0].count("\n") if m[0][0] == "/" else m[0], java)


files = [f for d in ("src", "kit/src", "debug") for f in sorted((ROOT / d).rglob("*.java"))]
if not files:
    sys.exit("FAIL: no source files under %s" % ROOT)
bad = ["%s:%d: %s" % (f.relative_to(ROOT), n, line.strip())
       for f in files for n, line in enumerate(without_comments(f.read_text(encoding="utf-8")).split("\n"), 1)
       if BY_NAME.search(line)]
if bad:
    sys.exit("FAIL: found by name, so R8 may have left it out; see the top of ci/check_by_name.py:\n" + "\n".join(bad))
print("OK: nothing in the code is found by name")
