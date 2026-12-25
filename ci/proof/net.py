#!/usr/bin/env python3
"""The proof run's cases on the emulator. Use: net.py <part> <out folder> <server folder>"""
import json, os, re, struct, subprocess, sys, threading, time, zlib

PART, OUT, SRV = sys.argv[1:4]
PKG = "io.github.eatheun.broady"
ACT = PKG + "/.HomeActivity"
FILES = "/sdcard/Android/data/%s/files" % PKG
CACHE = "/data/data/%s/cache/maptiles" % PKG
PREFS = "/data/data/%s/shared_prefs" % PKG
LAT, LON = -20.0, 60.0          # open sea, a made-up place
MAP = (0xE6, 0xE8, 0xEB)
HERE = os.path.dirname(os.path.abspath(__file__))
RES = open(os.path.join(OUT, "results.jsonl"), "a", buffering=1)


def run(*a, timeout=90, binary=False):
    try:
        p = subprocess.run(a, capture_output=True, timeout=timeout)
        return p.stdout if binary else (p.stdout + p.stderr).decode("utf-8", "replace").replace("\r", "")
    except subprocess.TimeoutExpired:
        return b"" if binary else "TIMEOUT"


def sh(cmd, timeout=90):
    return run("adb", "shell", cmd, timeout=timeout)


def rec(case, **k):
    k = dict(case=case, **k)
    RES.write(json.dumps(k) + "\n")
    print("RESULT", json.dumps(k), flush=True)


def mode(t=None, w=None):
    for name, v in (("tmode", t), ("wmode", w)):
        if v is not None:
            with open(os.path.join(SRV, name), "w") as f:
                f.write(v)


def put(name, v):
    with open(os.path.join(SRV, name), "w") as f:
        f.write(str(v))


def events(since, until=None):
    out = []
    with open(os.path.join(SRV, "server.jsonl")) as f:
        for line in f:
            try:
                e = json.loads(line)
            except ValueError:
                continue
            if e["t"] >= since and (until is None or e["t"] <= until):
                out.append(e)
    return out


def tiles(since, until=None):
    return [e for e in events(since, until) if e["ev"] == "start" and e["path"].startswith("/t/")]


def fix(lat=LAT, lon=LON, knots=0):
    run("adb", "emu", "geo", "fix", "%.6f" % lon, "%.6f" % lat, "40", "8", str(knots))


def pid():
    p = sh("pidof " + PKG).split()
    return p[0] if p and p[0].isdigit() else ""


def ticks(p):
    s = sh("cat /proc/%s/stat" % p)
    try:
        f = s.rsplit(") ", 1)[1].split()
        return int(f[11]) + int(f[12])
    except (IndexError, ValueError):
        return -1


def pss():
    m = re.search(r"^\s*TOTAL:?\s+(\d+)", sh("dumpsys meminfo " + PKG), re.M)
    return int(m.group(1)) if m else -1


def crashes():
    return sh("logcat -d -b crash").count("Process: " + PKG)


def mark():
    m = "bsn%d" % time.time_ns()
    sh("log -t BSN " + m)
    return m


def logs(m, *filt):
    lines = run("adb", "logcat", "-d", "-s", "BSN:I", *filt).split("\n")
    for i, l in enumerate(lines):
        if m in l:
            return lines[i + 1:]
    return lines


def frames(m):
    return sum("map drawn" in l for l in logs(m, "BroadyMap:D"))


def pixels(png):
    """Width, height and rows of RGB(A) from an 8-bit PNG."""
    pos, idat = 8, b""
    while pos < len(png):
        n, kind = struct.unpack(">I4s", png[pos:pos + 8])
        if kind == b"IHDR":
            w, h, _, colour = struct.unpack(">IIBB", png[pos + 8:pos + 18])
        elif kind == b"IDAT":
            idat += png[pos + 8:pos + 8 + n]
        pos += 12 + n
    raw, bpp = zlib.decompress(idat), {2: 3, 6: 4}[colour]
    stride, prev, rows = w * bpp, bytearray(w * bpp), []
    for y in range(h):
        f, row = raw[y * (stride + 1)], bytearray(raw[y * (stride + 1) + 1:(y + 1) * (stride + 1)])
        if f == 1:
            for i in range(bpp, stride):
                row[i] = (row[i] + row[i - bpp]) & 255
        elif f == 2:
            for i in range(stride):
                row[i] = (row[i] + prev[i]) & 255
        elif f == 3:
            for i in range(stride):
                row[i] = (row[i] + (((row[i - bpp] if i >= bpp else 0) + prev[i]) >> 1)) & 255
        elif f == 4:
            for i in range(stride):
                a, b, c = row[i - bpp] if i >= bpp else 0, prev[i], prev[i - bpp] if i >= bpp else 0
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                row[i] = (row[i] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        rows.append(row)
        prev = row
    return w, h, bpp, rows


def shot(name):
    """Keep a picture; return the share in % of the open part of Solid's map that has no tile."""
    png = run("adb", "exec-out", "screencap", "-p", binary=True)
    with open(os.path.join(OUT, name + ".png"), "wb") as f:
        f.write(png)
    try:
        w, h, bpp, rows = pixels(png)
        n = bare = dark = 0
        for y in range(300 if h > 700 else 200, 660 if h > 700 else 500, 5):
            for x in range(330, 850, 5):
                p = rows[y][x * bpp:x * bpp + 3]
                n += 1
                dark += max(p) < 0x60
                bare += all(abs(p[i] - MAP[i]) <= 2 for i in range(3))
        return {"empty": round(100 * bare / n, 1), "dark": round(100 * dark / n, 1)}
    except Exception as e:
        return "unreadable: %s" % e


def stop():
    for _ in range(4):
        sh("am force-stop " + PKG)
        time.sleep(0.7)
        if not pid():
            return


def start(wait=True):
    m = mark()
    sh("am start -W -n " + ACT)
    for _ in range(40):
        if any("Home drawn" in l for l in logs(m, "Broady:I")):
            return True
        time.sleep(0.5)
    return False


def source(port=8443, url=None):
    text = json.dumps({"url": url or "https://10.0.2.2:%d/t/{z}/{x}/{y}.png?key={key}" % port, "key": "TESTKEY",
                       "attribution": "Test tiles"})
    look("tiles.json", text)


def look(name, text):
    p = os.path.join("/tmp", name)
    with open(p, "w") as f:
        f.write(text)
    sh("mkdir -p " + FILES)
    run("adb", "push", p, FILES + "/" + name)


def jhash(url):
    h = 0
    for c in url:
        h = (h * 31 + ord(c)) & 0xFFFFFFFF
    return "%x" % h


def rename_cache(port):
    """The old tiles, under the name the source on this port gives them."""
    a, b = [jhash("https://10.0.2.2:%d/t/{z}/{x}/{y}.png?key={key}" % p) for p in (8443, port)]
    sh("cd %s && for f in *; do mv $f %s_${f#%s_}; done" % (CACHE, b, a))


def wire(since, until):
    """Raw bytes to and from the unit, TLS included, from the server's running totals."""
    before = {"up": 0, "down": 0}; after = None
    for e in events(0, until + 1.2):
        if e["ev"] == "bytes":
            if e["t"] <= since:
                before = e
            after = e
    after = after or before
    return after["down"] - before["down"], after["up"] - before["up"]


def home():
    """Leave the last fix at the start place, so a case is not mixed with the place of the one before."""
    stop(); mode("ok", "ok"); start()
    for _ in range(4):
        fix(); time.sleep(1)
    stop(); cache_none()


def owner():
    return sh("stat -c %%u /data/data/%s" % PKG).strip()


def cache_none():
    sh("rm -rf " + CACHE)


def cache_from(days, src="/data/local/tmp/oldtiles"):
    stamp = time.strftime("%Y%m%d%H%M", time.gmtime(time.time() - days * 86400))
    u = owner()
    sh("rm -rf {c}; cp -r {s} {c}; TZ=UTC touch -t {t} {c}/*; chown -R {u}:{u} {c}; restorecon -R {c}".format(
        c=CACHE, s=src, t=stamp, u=u))


def cache_info():
    return sh("ls %s | wc -l; du -sk %s" % (CACHE, CACHE)).split()[:2]


def net(on):
    w = "enable" if on else "disable"
    sh("svc wifi %s; svc data %s" % (w, w))


def wait_net():
    for _ in range(60):
        if "VALIDATED" in sh("dumpsys connectivity | grep -A3 'Active default network'; dumpsys connectivity | grep 'NetworkAgentInfo' | head -3"):
            return
        time.sleep(1)


def prepare():
    run("adb", "wait-for-device", timeout=300)
    for _ in range(150):
        if sh("getprop sys.boot_completed").strip() == "1":
            break
        time.sleep(2)
    run("adb", "root")
    time.sleep(3)
    run("adb", "wait-for-device", timeout=60)
    sh("setprop log.tag.BroadyMap DEBUG; logcat -G 8M; settings put system accelerometer_rotation 0; wm size 1280x720; wm density 160")
    print(run("adb", "install", "-r", "build/broady.apk", timeout=180))
    sh("pm clear " + PKG)
    for p in ("ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION"):
        sh("pm grant %s android.permission.%s" % (PKG, p))
    sh("cmd package compile -m speed -f " + PKG, timeout=180)
    rec("setup", heap=sh("getprop dalvik.vm.heapsize; getprop dalvik.vm.heapgrowthlimit").split(), df=sh("df -k /data").split("\n")[-2:])
    mode("ok", "ok")
    fix()
    start()
    time.sleep(3)
    done = run("python3", os.path.join(HERE, "..", "strkey.py"), os.path.join(HERE, "..", "..", "res/values/strings.xml"), "action_done").strip()
    for _ in range(5):
        if "tapped" in run("python3", os.path.join(HERE, "..", "tapbytext.py"), done, "--exact"):
            break
        time.sleep(2)
    fix()
    time.sleep(4)
    source()


def good_cache():
    """A full set of good tiles for the start place, kept to be put back with any age."""
    stop(); cache_none(); mode("ok"); start(); fix()
    time.sleep(8)
    h = shot("baseline-ok")
    rec("baseline", bare=h, cache=cache_info())
    stop()
    sh("rm -rf /data/local/tmp/oldtiles; cp -r %s /data/local/tmp/oldtiles" % CACHE)


def watch(case, seconds, drive=0.0, knots=54, picture=None, every=None):
    """Run a while, parked or driving `drive` degrees a second to the north-east, and measure."""
    p, m, t = pid(), mark(), time.time()
    c0, k0, lat, lon, peak = crashes(), ticks(p), LAT, LON, 0
    for i in range(seconds):
        lat += drive; lon += drive
        fix(lat, lon, knots if drive else 0)
        time.sleep(max(0, t + i + 1 - time.time()))
        if every and i % every == every - 1:
            peak = max(peak, pss())
    t1 = time.time()
    k1 = ticks(p)
    time.sleep(1.3)
    down, up = wire(t, t1)
    ev = events(t, t1)
    conn = [e for e in ev if e["ev"] == "conn"]
    r = dict(seconds=round(t1 - t), requests=len(tiles(t, t1)), conns=len(conn), wire_down=down, wire_up=up, body=sum(e["n"] for e in ev if e["ev"] == "req"),
             map_frames=frames(m), cpu_ticks=k1 - k0, pss_kb=pss(), peak_kb=peak, same_process=pid() == p, crashes=crashes() - c0)
    if picture:
        r["bare"] = shot(picture)
    rec(case, **r)
    return lat, lon



def begin(kind=None, wait=12, keep=False):
    stop()
    if not keep:
        cache_none()
    if kind:
        mode(kind)
    start(); fix(LAT, LON)
    time.sleep(wait)


def settled():
    """TOTAL PSS after Broady collected its garbage, the median of three readings."""
    r = []
    for _ in range(3):
        sh("kill -10 " + pid()); time.sleep(2); r.append(pss())
    return sorted(r)[1]


def place(fx, fy):
    """The position this far into a tile, in tiles, by the open sea where the runs are."""
    import math
    n = 1 << 16
    x = int((60.0 + 180) / 360 * n) + fx
    y = int((1 - math.asinh(math.tan(math.radians(-20.0))) / math.pi) / 2 * n) + fy
    return math.degrees(math.atan(math.sinh(math.pi * (1 - 2 * y / n)))), x / n * 360 - 180


def part_load():
    global LAT, LON
    begin("ok"); a = settled()
    lat, lon = watch("drive-256", 60, 0.0018)
    time.sleep(4)
    rec("memory", home_kb=a, after_drive_kb=settled())
    begin("512"); watch("parked-512-at-1280x720", 20, picture="parked-512")
    LAT, LON = place(0.3, 0.25)
    sh("wm size 1920x1080"); time.sleep(3)
    begin("256a"); watch("parked-transparent-at-1920x1080", 20, picture="parked-transparent-1920")
    sh("wm size 2160x1600; wm density 140"); time.sleep(3)
    begin("ok", 20); watch("parked-256-at-2160x1600-140dpi", 20, picture="parked-2160")
    rec("parked-2160-memory", kb=settled())
    sh("wm size 1280x720; wm density 160")


def bad(name, seconds, **m):
    stop(); cache_none(); mode(**m)
    c0, t = crashes(), time.time()
    start(); p = pid(); k0 = ticks(p); fix(); peak = 0
    while time.time() - t < seconds:
        peak = max(peak, pss()); time.sleep(0.5)
    same = pid() == p
    rec(name, crashes=crashes() - c0, same_process=same, peak_kb=peak, cpu_ticks=ticks(p) - k0 if same else None,
        requests=len(tiles(t)), different=len({e["path"] for e in tiles(t)}), picture=shot(name))
    stop(); sh("rm -f %s/cards.xml" % PREFS)


def part_faults():
    bad("huge-picture", 12, t="bomb12000", w="ok")
    bad("redirect-loop", 12, t="301loop", w="ok")
    begin("halfopen", 10); half = shot("cut-reply"); stop()
    mode("ok"); t = time.time(); begin(keep=True, wait=8)
    rec("cut-reply", bad_server=half, then_good_server=shot("cut-reply-then-good"), requests=len(tiles(t)))
    begin("ok", 8); stop()
    sh("for f in %s/*; do truncate -s 8000 $f; done" % CACHE); t = time.time(); begin(keep=True, wait=8)
    rec("cut-files", picture=shot("cut-files"), requests=len(tiles(t)))
    begin("drip", 5); mode("ok"); watch("one-slow-reply-then-60s-drive", 60, 0.00018, picture="slow-reply")
    sh("rm -f %s/weather.xml" % PREFS)
    bad("endless-weather", 15, t="ok", w="endless")
    bad("endless-tile", 15, t="endless", w="ok")


prepare()
try:
    {"load": part_load, "faults": part_faults}[PART]()
finally:
    with open(os.path.join(OUT, "logcat.txt"), "w") as f:
        f.write(run("adb", "logcat", "-d", "-s", "Broady", "AndroidRuntime", "BSN"))
    rec("end", crashes=crashes())
