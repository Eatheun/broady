import sys
sys.path.insert(0, sys.argv[1])
from tapbytext import dump, nodes
at = [v["bounds"] for v in nodes(dump()) if v["content-desc"] == sys.argv[2] and not v["text"]]
if len(at) != 1:
    sys.exit("%d fields" % len(at))
l, t, r, b = at[0]
print(l + (r - l) * int(sys.argv[3]) // 1000, t + (b - t) * int(sys.argv[4]) // 1000)
