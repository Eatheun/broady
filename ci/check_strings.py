#!/usr/bin/env python3
"""Static string checks for Broady. Exits non-zero when either check fails.

1. Translations match the default. Every translation folder (res/values-<lang>) is compared with
   res/values: the same keys, and the same format placeholders in each string. A missing key, an
   extra key or a different placeholder set is a failure.

2. No hard-coded on-screen label. The Java sources must not pass a literal string to a method that
   puts text on the screen; labels come from the string resources instead. Matching words that are
   data (app category words, notification distance rules) are not labels and are not flagged.

Use: python3 ci/check_strings.py   (from the repository root)
"""
import glob
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

STRING_RE = re.compile(r'<string\s+name="([^"]+)"([^>]*)>(.*?)</string>', re.S)
# A format placeholder: positional (%1$s, %2$d) or simple (%s, %d). %% is a literal percent.
PLACEHOLDER_RE = re.compile(r'%\d+\$[a-z]|%[a-z]')

# Methods whose argument is text put straight on the screen.
FIRST_ARG_TEXT = ("setText", "setHint", "setTitle", "setMessage",
                  "setNegativeButton", "setPositiveButton", "setNeutralButton", "drawText")
FIRST_ARG_RE = re.compile(r'\b(?:%s)\(\s*"((?:[^"\\]|\\.)*)"' % "|".join(FIRST_ARG_TEXT))
# Toast text is the second argument of makeText; the context is the first and has no comma here.
MAKETEXT_RE = re.compile(r'\bmakeText\([^,]*,\s*"((?:[^"\\]|\\.)*)"')


def read_strings(path):
    """name -> (translatable, body) for one strings.xml."""
    with open(path, encoding="utf-8") as f:
        text = f.read()
    out = {}
    for m in STRING_RE.finditer(text):
        name, attrs, body = m.group(1), m.group(2), m.group(3)
        translatable = 'translatable="false"' not in attrs
        out[name] = (translatable, body)
    return out


def placeholders(body):
    return sorted(PLACEHOLDER_RE.findall(body or ""))


def check_translations():
    default_path = os.path.join(ROOT, "res", "values", "strings.xml")
    if not os.path.exists(default_path):
        print("FAIL: the default res/values/strings.xml is missing")
        return False
    default = read_strings(default_path)
    default_keys = {k for k, (t, _) in default.items() if t}
    ok = True

    for path in sorted(glob.glob(os.path.join(ROOT, "res", "values-*", "strings.xml"))):
        lang = os.path.basename(os.path.dirname(path))
        other = read_strings(path)
        other_keys = {k for k, (t, _) in other.items() if t}
        for key in sorted(default_keys - other_keys):
            print("FAIL: %s is missing the key '%s'" % (lang, key))
            ok = False
        for key in sorted(other_keys - default_keys):
            print("FAIL: %s has an extra key '%s' that the default does not" % (lang, key))
            ok = False
        for key in sorted(default_keys & other_keys):
            if placeholders(default[key][1]) != placeholders(other[key][1]):
                print("FAIL: '%s' has different placeholders in %s: %s vs %s"
                      % (key, lang, placeholders(default[key][1]), placeholders(other[key][1])))
                ok = False
    return ok


def check_hardcoded_labels():
    ok = True
    for path in sorted(glob.glob(os.path.join(ROOT, "src", "**", "*.java"), recursive=True)):
        with open(path, encoding="utf-8") as f:
            for lineno, line in enumerate(f, 1):
                # Skip comment lines: a label in a comment is not on the screen.
                stripped = line.lstrip()
                if stripped.startswith("*") or stripped.startswith("//") or stripped.startswith("/*"):
                    continue
                for m in FIRST_ARG_RE.finditer(line):
                    if re.search(r"[A-Za-z]", m.group(1)):
                        print("FAIL: %s:%d hard-codes an on-screen label: %s" % (rel(path), lineno, m.group(0)))
                        ok = False
                for m in MAKETEXT_RE.finditer(line):
                    if re.search(r"[A-Za-z]", m.group(1)):
                        print("FAIL: %s:%d hard-codes a toast label: %s" % (rel(path), lineno, m.group(0)))
                        ok = False
    return ok


def rel(path):
    return os.path.relpath(path, ROOT)


def main():
    ok = check_translations()
    ok = check_hardcoded_labels() and ok
    if not ok:
        sys.exit(1)
    print("OK: translations match the default and no on-screen label is hard-coded")


main()