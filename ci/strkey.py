#!/usr/bin/env python3
"""Print the on-screen text of one string key, the way the app shows it.

The screenshot script taps buttons by their text and checks screens by their text, and that
text depends on the language of the pass. This reads the same strings.xml file the app reads,
so the script works in every language. ci/check_strings.py uses the same reader.

Android escapes inside a string: \\n newline, \\t tab, \\' quote, \\" quote, \\\\ backslash.

Use: strkey.py <strings.xml> <key>
"""
import re
import sys
import xml.etree.ElementTree as ET

ANDROID_ESCAPES = {"n": "\n", "t": "\t", "'": "'", '"': '"', "\\": "\\"}


def read_strings(path):
    """name -> (translatable, text) for every string in one strings.xml, with the Android escapes left in."""
    try:
        root = ET.parse(path).getroot()
    except ET.ParseError as e:
        sys.exit("FAIL: %s is not valid XML: %s" % (path, e))
    return {s.get("name"): (s.get("translatable") != "false", "".join(s.itertext()))
            for s in root.iter("string")}


def unescape_android(text):
    """One pass over the backslash escapes, so \\\\n stays a backslash and an n."""
    def sub(m):
        return ANDROID_ESCAPES.get(m.group(1), m.group(0))
    return re.sub(r"\\(.)", sub, text)


def main():
    if len(sys.argv) != 3:
        sys.exit("usage: strkey.py <strings.xml> <key>")
    path, key = sys.argv[1], sys.argv[2]
    strings = read_strings(path)
    if key not in strings:
        sys.exit("key %r is not in %s" % (key, path))
    sys.stdout.write(unescape_android(strings[key][1]))


if __name__ == "__main__":
    main()
