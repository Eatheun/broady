#!/usr/bin/env python3
"""Fail when a colour is written in the app's code: the look lives in res/raw/theme.css only.

A lint, like ci/check_strings.py; test.sh runs it first. Two files may hold eight-digit numbers:
the reader that turns the theme's colours into Android's, and the ADB protocol, whose numbers are
not colours.

Use: python3 ci/check_colours.py
"""
import pathlib
import re
import sys

SRC = pathlib.Path(__file__).resolve().parent.parent / "src"
EXEMPT = {"ThemeFile.java", "LocalAdb.java"}
COLOUR = re.compile(r'0x[0-9A-Fa-f]{8}\b|\bColor\.|"#[0-9A-Fa-f]{3,8}"')

files = [f for f in sorted(SRC.rglob("*.java")) if f.name not in EXEMPT]
if not files:
    sys.exit("FAIL: no source files under %s" % SRC)
bad = ["%s:%d: %s" % (f.relative_to(SRC.parent), n, line.strip())
       for f in files for n, line in enumerate(f.read_text(encoding="utf-8").splitlines(), 1)
       if COLOUR.search(line)]
if bad:
    sys.exit("FAIL: a colour is written in the code; put it in res/raw/theme.css:\n" + "\n".join(bad))
print("OK: no colour is written in the code")
