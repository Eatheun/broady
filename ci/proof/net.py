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



def car(lat=None, lon=None):
    import math
    lat, lon = LAT if lat is None else lat, LON if lon is None else lon
    n = 1 << 16
    return "/t/16/%d/%d.png" % (int((lon + 180) / 360 * n), int((1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2 * n))


def why(m):
    return [l.split("Broady")[-1].strip() for l in logs(m, "Broady:W") if "tile" in l]


def part_old():
    good_cache()
    for kind in ("hang", "slow1", "json", "damaged", "403"):
        stop(); cache_from(8); mode(kind); m = mark(); t = time.time(); start(); fix(); time.sleep(3)
        early = shot("old-%s-early" % kind)
        time.sleep(9)
        rec("old-tiles", server=kind, after_3s=early, after_12s=shot("old-%s" % kind), requests=len(tiles(t)), log=why(m))
    # Leave Home and come back, parked, while no newer tile can be had.
    for kind in ("403", "429", "404", "hang"):
        stop(); cache_from(8); mode(kind); start(); fix(); time.sleep(5)
        sh("am start -W -a android.settings.SETTINGS"); time.sleep(3)
        sh("am force-stop com.android.settings"); sh("am start -W -n " + ACT); time.sleep(4)
        rec("left-and-back", server=kind, picture=shot("back-" + kind))
    # A source that answers 403 for the tiles west of the car's column only.
    x = int(car().split("/")[3])
    stop(); cache_none(); mode("west%d" % x); t = time.time(); start(); fix(); time.sleep(8)
    got = {e["path"].split("?")[0] for e in events(t) if e["ev"] == "req" and e["path"].startswith("/t/") and e["n"] > 100}
    asked = {e["path"].split("?")[0] for e in tiles(t)}
    rec("edge", tiles_there_are=sum(1 for q in asked if int(q.split("/")[3]) >= x), came=len(got), asked=len(asked), columns=sorted({int(q.split("/")[3]) - x for q in got}), picture=shot("edge"))
    stop(); cache_from(7.1); mode("ok"); t = time.time(); start(); fix(); time.sleep(8)
    t1 = time.time(); time.sleep(1.3)
    ev = events(t, t1)
    rec("unchanged", requests=len(tiles(t, t1)), dated=sum(bool(e["ims"]) for e in tiles(t, t1)), wire=wire(t, t1),
        body=sum(e["n"] for e in ev if e["ev"] == "req" and e["path"].startswith("/t/")), picture=shot("unchanged"))
    t = time.time(); begin(keep=True, wait=8)
    rec("unchanged-next-start", requests=len(tiles(t)), picture=shot("unchanged-next"))
    # A tile dated a year ahead.
    stop(); cache_from(-365); t = time.time(); begin(keep=True, wait=8)
    rec("dated-a-year-ahead", requests=len(tiles(t)), picture=shot("year-ahead"))
    # 60 MB in the cache, then short trips.
    stop(); cache_from(1); u = owner()
    sh("cd {c}; i=0; while [ $i -lt 60 ]; do dd if=/dev/zero of=pad_16_1_$i.png bs=1048576 count=1 2>/dev/null; touch -d '2026-01-01 00:00:00' pad_16_1_$i.png; i=$((i+1)); done; chown {u}:{u} *; restorecon -R {c}".format(c=CACHE, u=u))
    sizes = [cache_info()]
    for k in range(3):
        begin(keep=True, wait=1)
        fix(LAT + 0.05 * (k + 1), LON); time.sleep(8)
        sizes.append(cache_info())
    rec("short-trips", files_and_kb=sizes)
    for port, name in ((8444, "expired-certificate"), (8446, "unknown-certificate")):
        stop(); cache_none(); source(port); m = mark(); start(); fix(); time.sleep(8)
        rec("why", kind=name, log=why(m))
    source()
    stop(); cache_none(); source(url="https://{s}.10.0.2.2/{z}/{x}/{y}{r}.png"); m = mark(); start(); fix(); time.sleep(6)
    rec("why", kind="address-with-s-and-r", log=why(m))
    source()


def apps(tap):
    return run("python3", os.path.join(HERE, "..", "tapbytext.py"), tap, "--exact")


def part_queue():
    # A clean start with the last fix saved at the place, one second a tile.
    home(); mode("slow1"); t = time.time(); start(); fix()
    while not tiles(t) and time.time() - t < 20:
        time.sleep(0.1)
    time.sleep(2.5); early = shot("slow-early"); time.sleep(20)
    order = [e["path"].split("?")[0] for e in tiles(t)]
    rec("order", car_is_request=order.index(car()) + 1 if car() in order else None, of=len(order), empty_early=early, picture=shot("slow-late"))
    # Behind All Apps.
    home(); mode("slow1"); start(); fix(); time.sleep(4)
    said = apps("All Apps"); time.sleep(1); t = time.time(); time.sleep(20)
    n = len(tiles(t)); shot("behind-apps"); apps("Home"); time.sleep(25)
    rec("behind-all-apps", tapped=said.strip()[-60:], requests_in_20s=n, after_back_home=len(tiles(t)) - n, picture=shot("back-from-apps"))
    # A long reply, then Android's Settings.
    home(); mode("pour"); start(); fix(); time.sleep(4)
    sh("am start -W -a android.settings.SETTINGS"); time.sleep(2); t = time.time(); time.sleep(20)
    rec("behind-settings", wire_down_in_20s=wire(t, time.time())[0]); mode("ok")
    sh("am force-stop com.android.settings")
    for kind in ("429", "403", "404", "ok"):
        home(); mode(kind); start(); fix(); time.sleep(2)
        watch("drive-90s-" + kind, 90, 0.00018, picture="drive-" + kind)
    # Slow while driving: how much of the map is empty.
    home(); mode("slow4"); start(); fix(); time.sleep(2)
    watch("drive-60s-slow4", 60, 0.00018, picture="drive-slow4")


def gfx():
    g = sh("dumpsys gfxinfo " + PKG)
    v = {k: re.search(p, g) for k, p in (("frames", r"Total frames rendered: (\d+)"), ("p50", r"50th percentile: (\d+)ms"), ("p90", r"90th percentile: (\d+)ms"))}
    return {k: int(m.group(1)) if m else None for k, m in v.items()}


def host():
    n = 0
    for p in os.listdir("/proc"):
        if p.isdigit():
            try:
                f = open("/proc/%s/stat" % p).read()
                if "qemu-system" in f:
                    f = f.rsplit(") ", 1)[1].split(); n += int(f[11]) + int(f[12])
            except OSError:
                pass
    return n


def part_cpu():
    for i in range(3):
        home(); mode("ok"); start(); fix(); time.sleep(4)
        sh("dumpsys gfxinfo %s reset" % PKG)
        watch("drive-60s-web", 60, 0.0009, picture="cpu-web-%d" % i)
        rec("frames", **gfx())
        a = settled()
        m = mark(); sh("am send-trim-memory %s RUNNING_LOW" % PKG); time.sleep(2)
        rec("low-memory", before_kb=a, after_kb=settled(), log=[l.split("Broady")[-1] for l in logs(m, "Broady:I") if "let go" in l],
            picture=shot("after-trim-%d" % i))
    # The same roads again, from the disk.
    for i in range(3):
        stop(); start(); fix(); time.sleep(4)
        watch("drive-60s-disk", 60, 0.0009)
    if "BroadySpin" not in open("src/io/github/eatheun/broady/cards/LiveMap.java").read():
        return
    home(); mode("ok"); start(); fix(); time.sleep(6)
    sh("setprop log.tag.BroadyMap ''; setprop log.tag.BroadySpin DEBUG"); fix(LAT + 0.0002, LON); time.sleep(2)
    for i in range(5):
        for fill in ((True, False) if i % 2 else (False, True)):
            sh("setprop log.tag.BroadyFill %s" % ("DEBUG" if fill else "INFO")); time.sleep(1)
            sh("dumpsys gfxinfo %s reset" % PKG)
            p = pid(); k, h = ticks(p), host(); time.sleep(12)
            k, h = ticks(p) - k, host() - h; g = gfx()
            rec("paint", fill=fill, app_ticks=k, host_ticks=h, **g)


def layout(name):
    stop()
    f = PREFS + "/ui.xml"
    sh("""sed -i -e 's|<string name="layout">[^<]*</string>||' -e 's|</map>|<string name="layout">%s</string></map>|' %s""" % (name, f))


def part_credit():
    look("tiles.json", json.dumps({"url": "https://10.0.2.2:8443/t/{z}/{x}/{y}.png?key={key}", "key": "TESTKEY",
                                   "attribution": "\u00a9 Example Maps, \u00a9 OpenStreetMap contributors"}))
    run("bash", "ci/simapp/build.sh")
    print(run("adb", "install", "-r", "ci/simapp/build/sim.apk"))
    sh("cmd notification allow_listener %s/%s.NotifListener" % (PKG, PKG))
    plain = re.sub(r'"backdrop": "map",', "", open("res/raw/dock.json").read())
    for size in ("1280x720", "1024x600", "1920x720"):
        sh("wm size " + size); time.sleep(3)
        for name in ("solid", "dock", "column"):
            layout(name); start(); fix(); time.sleep(6); shot("credit-%s-%s" % (name, size))
            if name == "solid":
                continue
            sh("am start-foreground-service -n net.osmand/.Sim"); time.sleep(6); fix(); time.sleep(2)
            shot("credit-%s-route-%s" % (name, size)); sh("am force-stop net.osmand"); time.sleep(1)
        # The drive card's map with no map behind it.
        look("layout.json", plain); layout("own"); start(); fix(); time.sleep(6); shot("credit-card-only-%s" % size)
        sh("am start-foreground-service -n net.osmand/.Sim"); time.sleep(6); shot("credit-card-only-route-%s" % size)
        sh("am force-stop net.osmand; rm -f %s/layout.json" % FILES)


prepare()
try:
    {"old": part_old, "queue": part_queue, "cpu": part_cpu, "credit": part_credit}[PART]()
finally:
    with open(os.path.join(OUT, "logcat.txt"), "w") as f:
        f.write(run("adb", "logcat", "-d", "-s", "Broady", "AndroidRuntime", "BSN"))
    rec("end", crashes=crashes())
