#!/usr/bin/env python3
"""Print the on-screen text of one string key, the way the app shows it.

The screenshot script taps buttons by their text and checks screens by their text, and that
text depends on the language of the pass. This reads the same strings.xml file the app reads,
so the script never hard-codes a label and works in every language.

Android escapes inside a string: \\n newline, \\t tab, \\' quote, \\" quote, \\\\ backslash.
XML entities (&amp; and the like) are decoded first.

Use: strkey.py <strings.xml> <key>
"""
import re
import sys
from xml.sax.saxutils import unescape

STRING_RE = re.compile(r'<string\s+name="([^"]+)"[^>]*>(.*?)</string>', re.S)
ANDROID_ESCAPES = {"n": "\n", "t": "\t", "'": "'", '"': '"', "\\": "\\"}


def unescape_android(text):
    """One pass over the backslash escapes, so \\\\n stays a backslash and an n."""
    def sub(m):
        return ANDROID_ESCAPES.get(m.group(1), m.group(0))
    return re.sub(r"\\(.)", sub, text)


def main():
    if len(sys.argv) != 3:
        sys.exit("usage: strkey.py <strings.xml> <key>")
    path, key = sys.argv[1], sys.argv[2]
    with open(path, encoding="utf-8") as f:
        text = f.read()
    for m in STRING_RE.finditer(text):
        if m.group(1) == key:
            sys.stdout.write(unescape_android(unescape(m.group(2))))
            return
    sys.exit("key %r is not in %s" % (key, path))


main()