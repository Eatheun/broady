#!/usr/bin/env python3
"""Print every text and description of Broady's on the screen, with its box."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from tapbytext import dump, nodes
for v in nodes(dump()):
    if v["text"] or v["content-desc"]:
        print(v["bounds"], v.get("package", "").split(".")[-1], "T=%r" % v["text"], "D=%r" % v["content-desc"])
