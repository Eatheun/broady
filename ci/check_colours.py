#!/usr/bin/env python3
"""Fail when a colour is written in the code of the app or of the kit.

The look lives in two files: res/raw/theme.css, and res/raw/stone.css for the parts of the kit.
A lint, like ci/check_strings.py; test.sh runs it first. Three files may hold eight-digit numbers:
the reader that turns the colours in those files into Android's, the ADB protocol, whose numbers
are not colours, and the kit's Style, which has the black and the white that light and shade are
made of in every palette. The kit's sample is no part of the app and has colours of its own.

Use: python3 ci/check_colours.py
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
EXEMPT = {"RuleFile.java", "LocalAdb.java", "Style.java"}
COLOUR = re.compile(r'0x[0-9A-Fa-f]{8}\b|\bColor\.|"#[0-9A-Fa-f]{3,8}"')

files = [f for src in ("src", "kit/src") for f in sorted((ROOT / src).rglob("*.java")) if f.name not in EXEMPT]
if not files:
    sys.exit("FAIL: no source files under %s" % ROOT)
bad = ["%s:%d: %s" % (f.relative_to(ROOT), n, line.strip())
       for f in files for n, line in enumerate(f.read_text(encoding="utf-8").splitlines(), 1)
       if COLOUR.search(line)]
if bad:
    sys.exit("FAIL: a colour is written in the code; put it in res/raw/theme.css, or in res/raw/stone.css for the kit:\n" + "\n".join(bad))
print("OK: no colour is written in the code")
