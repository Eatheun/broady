#!/usr/bin/env python3
"""CPU between pairs of snap.sh outputs: cpu_table.py <folder>. Files are <scenario>.<rep>.before/.after, with
.gfx (dumpsys gfxinfo) and .host (the emulator's own ticks before and after)."""
import glob, os, re, statistics as st, sys, json
d = sys.argv[1]
def read(f):
    r = {"P": {}, "T": {}}
    for l in open(f, errors="replace"):
        w = l.split()
        if not w: continue
        if w[0] == "UP": r["up"] = float(w[1])
        elif w[0] == "P" and len(w) >= 5: r["P"][(w[1], w[2])] = int(w[3]) + int(w[4])
        elif w[0] == "T" and len(w) >= 7: r["T"][(w[1], w[2])] = (int(w[3]), int(w[5]), " ".join(w[6:]))
    return r
rows, threads = {}, {}
for b in sorted(glob.glob(os.path.join(d, "*.before"))):
    key = os.path.basename(b)[:-7]
    scen, rep = key.rsplit(".", 1)
    a = b[:-7] + ".after"
    if not os.path.exists(a): continue
    x, y = read(b), read(a)
    m = 60.0 / (y["up"] - x["up"])
    v = {"secs": round(y["up"] - x["up"], 1)}
    for (n, p), t in y["P"].items():
        if (n, p) in x["P"]: v[n] = v.get(n, 0) + (t - x["P"][(n, p)]) * m
        else: v["NEWPID_" + n] = 1
    g = b[:-7] + ".gfx"
    if os.path.exists(g):
        s = open(g, errors="replace").read()
        f = re.search(r"Total frames rendered: (\d+)", s); j = re.search(r"Janky frames: (\d+)", s)
        if f: v["frames"] = int(f.group(1)) * m
        if j: v["janky"] = int(j.group(1)) * m
    h = b[:-7] + ".host"
    if os.path.exists(h):
        t = open(h).read().split()
        if len(t) == 2: v["host_emulator"] = (int(t[1]) - int(t[0])) * m
    rows.setdefault(scen, []).append(v)
    for k, (ns, sl, name) in y["T"].items():
        n0, s0, _ = x["T"].get(k, (0, 0, ""))
        if ns - n0 > 0:
            q = threads.setdefault(scen, {}).setdefault((k[0], re.sub(r"\d+$", "#", name)), {})
            if k[0] == "io.github.eatheun.broady" and name in ("RenderThread", "eatheun.broady", "github.eatheun.b", "io.github.eathe") or k[1] == next((p for n, p in y["P"] if n == k[0]), "") and k[0] != "surfaceflinger":
                c0 = "render" if name == "RenderThread" else "main" if k[0].startswith("io.") else "sys_main"
                v[c0] = (ns - n0) / 1e7 * m
            c, w = q.get(rep, (0, 0)); q[rep] = (c + (ns - n0) / 1e7 * m, w + (sl - s0) * m)
cols = ["io.github.eatheun.broady", "main", "render", "system_server", "surfaceflinger", "com.android.systemui", "net.osmand", "frames", "janky", "host_emulator"]
print("ticks (10 ms of CPU) a minute, every run, then the median")
print("%-18s" % "scenario" + "".join("%-30s" % c.split(".")[-1] for c in cols))
for s in rows:
    out = "%-18s" % s
    for c in cols:
        vals = [r[c] for r in rows[s] if c in r]
        out += "%-30s" % (("%s = %.0f" % (" ".join("%.0f" % q for q in vals), st.median(vals))) if vals else "-")
    print(out + (" NEWPID" if any(k.startswith("NEWPID") for r in rows[s] for k in r) else ""))
print("\nby thread: median ticks a minute (run slices a minute)")
for s in threads:
    n = len(rows[s])
    print("--", s)
    L = []
    for k, q in threads[s].items():
        c = st.median([q.get(str(i + 1), (0, 0))[0] for i in range(n)]); w = st.median([q.get(str(i + 1), (0, 0))[1] for i in range(n)])
        L.append((k[0], c, w, k[1]))
    for p in ("io.github.eatheun.broady", "system_server", "surfaceflinger"):
        top = sorted([l for l in L if l[0] == p], key=lambda l: -l[1])[:9]
        if top: print("   %-16s" % p.split(".")[-1], "; ".join("%s %.1f (%.0f)" % (l[3], l[1], l[2]) for l in top))
json.dump(rows, open(os.path.join(d, "rows.json"), "w"))
