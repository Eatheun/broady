#!/usr/bin/env python3
"""Check that every translation matches the default strings. Exits non-zero when one does not.

Every translation, a folder in the app (res/values-<language>) or a language file (languages/<language>.properties), is
compared with res/values: the same keys, and the same format placeholders in each string. A missing key, an extra key or
a different placeholder set is a failure.

A language file is UTF-8 and under 128 KB, and each of its lines is <key>=<text>. In a text \\n is a line break and \\\\ a
backslash; no other escape is allowed, so this check and the app's reader (core/LanguageFile.java) read the same texts.
Indonesian is in both places for now: res/values-in is what the app shows, and languages/in.properties must say the same.

Use: python3 ci/check_strings.py
"""
import glob
import os
import re
import sys

from strkey import read_strings, unescape_android

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

# A % and what follows it, by the same rule as LanguageFile.PLACE, so the app takes every text that passes here: %1$s,
# %d, but also the "% " of a percentage, which a text the app fills in could not hold.
PLACEHOLDER_RE = re.compile(r'%[0-9$]*.?', re.DOTALL)
# The app refuses a language file that is larger (LanguageStore.MAX_BYTES).
MAX_BYTES = 128 * 1024
# One line of a language file, without control characters.
LINE_RE = re.compile(r'([a-z0-9_]+)=([^\s\x00-\x1f][^\x00-\x1f]*)')
WRONG_ESCAPE_RE = re.compile(r'\\(?![n\\])')

ok = True


def fail(why):
    global ok
    print("FAIL: " + why)
    ok = False


def placeholders(text):
    return sorted(PLACEHOLDER_RE.findall(text))


def read_folder(path):
    """key -> text of a strings.xml, without the strings that are not translated."""
    return {k: unescape_android(text) for k, (t, text) in read_strings(path).items() if t}


def read_language(path, lang):
    """key -> text of a language file, or None when it is not text. A line that breaks a rule fails the check."""
    with open(path, "rb") as f:
        raw = f.read()
    if len(raw) >= MAX_BYTES:
        fail("%s is %d bytes; a language file must be under %d" % (lang, len(raw), MAX_BYTES))
    try:
        text = raw.decode("utf-8")
    except UnicodeDecodeError as e:
        fail("%s is not valid UTF-8: %s" % (lang, e))
        return None
    texts = {}
    for number, line in enumerate(text.removesuffix("\n").split("\n"), 1):
        m = LINE_RE.fullmatch(line)
        if not m:
            fail("%s line %d is not <key>=<text>" % (lang, number))
        elif WRONG_ESCAPE_RE.search(m[2].replace("\\\\", "")):
            fail("%s line %d has a backslash that is not \\n or \\\\" % (lang, number))
        elif m[1] in texts:
            fail("%s line %d has the key '%s' again" % (lang, number, m[1]))
        else:
            texts[m[1]] = unescape_android(m[2])
    return texts


def compare(lang, default, other):
    for key in sorted(default.keys() - other.keys()):
        fail("%s is missing the key '%s'" % (lang, key))
    for key in sorted(other.keys() - default.keys()):
        fail("%s has an extra key '%s' that the default does not" % (lang, key))
    for key in sorted(default.keys() & other.keys()):
        want, got = placeholders(default[key]), placeholders(other[key])
        if want != got:
            fail("'%s' has different placeholders in %s: %s vs %s" % (key, lang, want, got))


def main():
    default = read_folder(os.path.join(ROOT, "res", "values", "strings.xml"))
    read = {}
    for path in sorted(glob.glob(os.path.join(ROOT, "res", "values-*", "strings.xml"))):
        lang = os.path.basename(os.path.dirname(path))
        read[lang] = read_folder(path)
        compare(lang, default, read[lang])
    for path in sorted(glob.glob(os.path.join(ROOT, "languages", "*"))):
        lang = os.path.relpath(path, ROOT)
        read[lang] = read_language(path, lang)
        if read[lang] is not None:
            compare(lang, default, read[lang])

    folder, file = read.get("values-in"), read.get("languages/in.properties")
    if folder is None or file is None:
        fail("Indonesian is not in both res/values-in/strings.xml and languages/in.properties")
    else:
        for key in sorted(folder.keys() & file.keys()):
            if folder[key] != file[key]:
                fail("'%s' is not the same in values-in and languages/in.properties" % key)

    if not ok:
        sys.exit(1)
    print("OK: every translation matches the default strings")


main()
