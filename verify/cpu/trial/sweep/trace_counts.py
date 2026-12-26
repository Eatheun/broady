#!/usr/bin/env python3
"""What a full (not sampled) ART method trace of Broady holds: how often each thing ran a minute, and who asked for it.
Use: trace_counts.py <trace> <title>. Reads the streaming and the plain form of trace version 3."""
import collections, struct, sys
data = open(sys.argv[1], "rb").read()
BR = "io.github.eatheun.broady"
methods, threads, records = {}, {}, []
def method_line(l):
    p = l.split("\t")
    if len(p) >= 4: methods[int(p[0], 16)] = (p[1].replace("/", "."), p[2])
def text(t):
    part = None
    for l in t.splitlines():
        if l.startswith("*"): part = l[1:]; continue
        if part == "threads" and "\t" in l: a, b = l.split("\t", 1); threads[int(a)] = b
        elif part == "methods": method_line(l)
at = data.find(b"SLOW")
if at > 0: text(data[:at].decode("utf-8", "replace"))
_, version, off = struct.unpack_from("<4sHH", data, at)
size = struct.unpack_from("<H", data, at + 16)[0] if (version & 0xF) >= 3 else 14
p, stream = at + off, bool(version & 0xF0)
while p + size <= len(data):
    tid = struct.unpack_from("<H", data, p)[0]
    if stream and tid == 0:
        op = data[p + 2]
        if op == 1:
            n = struct.unpack_from("<H", data, p + 3)[0]; method_line(data[p + 5:p + 5 + n].decode("utf-8", "replace").strip()); p += 5 + n
        elif op == 2:
            t, n = struct.unpack_from("<HH", data, p + 3); threads[t] = data[p + 7:p + 7 + n].decode("utf-8", "replace"); p += 7 + n
        elif op == 3:
            n = struct.unpack_from("<I", data, p + 3)[0]; text(data[p + 7:p + 7 + n].decode("utf-8", "replace")); break
        else: sys.exit("bad op %d at %d" % (op, p))
        continue
    records.append(struct.unpack_from("<HIII", data, p) if size >= 14 else struct.unpack_from("<HII", data, p) + (0,)); p += size
wall = max(r[3] for r in records) / 1e6 if records else 1
k = 60 / wall
print("#### %s: %.1f s, %d records; every number is a minute" % (sys.argv[2], wall, len(records)))
calls, cpu = collections.Counter(), collections.Counter()
by = {}
WATCH = {("android.os.BinderProxy", "transact"): "binder calls", ("android.view.View", "requestLayout"): "requestLayout",
    ("android.view.View", "invalidate"): "invalidate", ("android.widget.TextView", "setText"): "setText",
    ("android.widget.TextView", "makeNewLayout"): "text layouts made", ("android.graphics.drawable.Drawable", "inflate"): "drawables inflated",
    ("android.view.ViewRootImpl", "performTraversals"): "traversals", ("android.view.ViewRootImpl", "performMeasure"): "measure passes",
    ("android.view.ViewRootImpl", "performLayout"): "layout passes", ("android.view.ViewRootImpl", "performDraw"): "draws",
    ("android.view.ViewRootImpl", "scheduleTraversals"): "scheduleTraversals", ("android.text.StaticLayout", "generate"): "StaticLayout.generate",
    ("android.widget.TextView", "onDraw"): "TextView.onDraw", ("android.widget.ImageView", "onDraw"): "ImageView.onDraw",
    ("android.os.Handler", "dispatchMessage"): "main messages", ("java.lang.Thread", "start"): "threads started"}
stacks = collections.defaultdict(list)
def name(m): c = methods.get(m, ("?", "?")); return c
def short(n): return (n[0].replace(BR + ".", "") if n[0].startswith(BR) else n[0].split(".")[-1]) + "." + n[1]
for tid, ma, c, w in records:
    m, act = ma & ~3, ma & 3
    s = stacks[tid]
    if act == 0:
        n = name(m); calls[n] += 1
        what = WATCH.get(n)
        if what and not (s and name(s[-1][0])[1] == n[1] and n[1] in ("requestLayout", "invalidate", "setText")):
            who = next((short(name(x[0])) for x in reversed(s) if name(x[0])[0].startswith(BR)), "-")
            if what == "binder calls":
                f = [short(name(x[0])) for x in reversed(s) if not name(x[0])[0].startswith(("android.os.BinderProxy", "android.os.Binder"))][:2]
                who = " < ".join(f) + "  [Broady: " + who + "; " + threads.get(tid, "?") + "]"
            elif who == "-" and s: who = "framework: " + short(name(s[-1][0]))
            by.setdefault(what, collections.Counter())[who] += 1
        s.append((m, c))
    else:
        while s:
            x, c0 = s.pop()
            if not any(y[0] == x for y in s): cpu[name(x)] += c - c0
            if x == m: break
for what in WATCH.values():
    if what in by:
        print("%-22s %.0f" % (what, sum(by[what].values()) * k))
        for who, n in by[what].most_common(14): print("      %6.1f  %s" % (n * k, who))
print("Broady's own methods, calls and inclusive CPU ms (slowed by the tracing: compare, do not add)")
own = [(cpu[n], calls[n], n) for n in calls if n[0].startswith(BR)]
for c, n, m in sorted(own, reverse=True)[:45]: print("   %8.1f calls %8.1f ms  %s" % (n * k, c * k / 1000, short(m)))
print("all methods by inclusive CPU")
for m, c in cpu.most_common(60): print("   %8.1f calls %8.1f ms  %s" % (calls[m] * k, c * k / 1000, short(m)))
