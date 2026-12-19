#!/usr/bin/env python3
"""Check that every translation matches the default strings. Exits non-zero when one does not.

Every translation folder (res/values-<language>) is compared with res/values: the same keys, and
the same format placeholders in each string. A missing key, an extra key or a different
placeholder set is a failure.

Use: python3 ci/check_strings.py
"""
import glob
import os
import re
import sys

from strkey import read_strings

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# A format placeholder: positional (%1$s, %2$d) or simple (%s, %d). %% is a literal percent.
PLACEHOLDER_RE = re.compile(r'%\d+\$[a-z]|%[a-z]')


def placeholders(text):
    return sorted(PLACEHOLDER_RE.findall(text))


def main():
    default = {k: text for k, (t, text) in read_strings(os.path.join(ROOT, "res", "values", "strings.xml")).items() if t}
    ok = True

    for path in sorted(glob.glob(os.path.join(ROOT, "res", "values-*", "strings.xml"))):
        lang = os.path.basename(os.path.dirname(path))
        other = {k: text for k, (t, text) in read_strings(path).items() if t}
        for key in sorted(default.keys() - other.keys()):
            print("FAIL: %s is missing the key '%s'" % (lang, key))
            ok = False
        for key in sorted(other.keys() - default.keys()):
            print("FAIL: %s has an extra key '%s' that the default does not" % (lang, key))
            ok = False
        for key in sorted(default.keys() & other.keys()):
            want, got = placeholders(default[key]), placeholders(other[key])
            if want != got:
                print("FAIL: '%s' has different placeholders in %s: %s vs %s" % (key, lang, want, got))
                ok = False

    if not ok:
        sys.exit(1)
    print("OK: every translation matches the default strings")


main()
