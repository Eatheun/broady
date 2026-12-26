#!/usr/bin/env python3
"""The network sweep's cases on the emulator. Use: net.py <part> <out folder> <server folder>"""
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
        n = bare = 0
        for y in range(300 if h > 700 else 200, 660 if h > 700 else 500, 5):
            for x in range(330, 850, 5):
                p = rows[y][x * bpp:x * bpp + 3]
                n += 1
                bare += all(abs(p[i] - MAP[i]) <= 2 for i in range(3))
        return round(100 * bare / n, 1)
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
    text = json.dumps({"url": url or "https://10.0.2.2:%d/t/{z}/{x}/{y}.png?key={key}" % port, "key": "SWEEPKEY",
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


# ---------- part A: what each bad answer does at a start, with no cache and with tiles 8 days old ----------
def part_a():
    good_cache()
    stop(); cache_from(6.9); t = time.time(); start(); fix(); time.sleep(8)
    rec("age-6.9-days", requests=len(tiles(t)), bare=shot("age-6-9-days"))
    stop(); cache_from(7.1); t = time.time(); start(); fix(); time.sleep(8)
    rec("age-7.1-days", requests=len(tiles(t)), bare=shot("age-7-1-days"),
        conditional=sum(bool(e["ims"]) for e in tiles(t)))
    cases = [(m, 8443) for m in ("403", "404", "429", "500", "301ok", "301http", "301loop", "json", "portal", "empty",
                                "halflen", "halfopen", "damaged", "hang", "slow1")]
    cases += [("expired-cert", 8444), ("wrong-name-cert", 8445), ("unknown-cert", 8446), ("refused", 8449)]
    for m, port in cases:
        for old in (False, True):
            stop(); mode(m)
            source(port)
            # Tiles are named by their address, so the old ones get the name this source gives them.
            if old and port == 8443:
                cache_from(8)
            elif old and port != 8449:
                cache_from(8); rename_cache(port)
            elif old:
                continue
            else:
                cache_none()
            c0, t = crashes(), time.time()
            start(); fix()
            time.sleep(12)
            t1 = time.time()
            name = "bad-%s-%s" % (m, "old" if old else "none")
            b = shot(name)
            ev = events(t, t1)
            rec(name, bare=b, requests=len(tiles(t, t1)), conns=sum(e["ev"] == "conn" for e in ev),
                tlsfail=sum(e["ev"] == "tlsfail" for e in ev), crashes=crashes() - c0, cache=cache_info())
            if not old and m in ("halfopen", "damaged"):
                mode("ok"); stop(); t = time.time(); start(); fix(); time.sleep(8)
                rec(name + "-then-good-server", bare=shot(name + "-then-good"), requests=len(tiles(t)))
    source()
    # Does a parked car's map heal by itself once the server is well, and at the first metres driven?
    for m in ("500", "portal"):
        stop(); cache_none(); mode(m); start(); fix(); time.sleep(10)
        mode("ok"); t = time.time()
        for _ in range(45):
            fix(); time.sleep(1)
        a, n = shot("heal-%s-parked-45s" % m), len(tiles(t))
        for i in range(6):
            fix(LAT + 0.0001 * (i + 1), LON, 20); time.sleep(1)
        time.sleep(3)
        rec("heal-" + m, parked_bare=a, parked_requests=n, moved_bare=shot("heal-%s-moved" % m), moved_requests=len(tiles(t)) - n)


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


# ---------- part B: size, pace, hiding, offline, disk ----------
def part_b():
    good_cache()
    for kind in ("ok", "256a", "512", "1024"):
        stop(); cache_none(); mode(kind); start(); fix(); time.sleep(12)
        watch("parked-tiles-" + kind, 30, picture="tiles-" + kind, every=10)
    # The same from tiles kept in Broady's folder, and the usual size on other screens.
    home()
    watch_local()
    for size in ("1024x600", "1920x1080", "1920x720"):
        sh("wm size " + size)
        for kind in ("ok", "256a"):
            stop(); cache_none(); mode(kind); start(); fix(); time.sleep(10)
            watch("size-%s-%s" % (size, kind), 15, picture="size-%s-%s" % (size, kind))
    sh("wm size 1280x720")
    home(); start(); fix(); time.sleep(5)
    # 0.00018 degrees a second each way is about 100 km/h here.
    watch("drive-ok", 120, 0.00018, picture="drive-ok", every=30)
    for m in ("429", "404"):
        stop(); cache_none(); mode(m); start(); fix(); time.sleep(3)
        watch("drive-" + m, 90, 0.00018)
    for m in ("slow2", "slow4", "hang"):
        stop(); cache_none(); mode(m); start(); fix(); time.sleep(3)
        watch("drive-" + m, 60, 0.00018, picture="drive-" + m)
    # Order of the first screen's tiles.
    home(); mode("slow1"); t = time.time(); start(); fix(); time.sleep(6)
    b = shot("order-slow1-6s"); time.sleep(24)
    n = 1 << 16
    import math
    car = "%d/%d" % (int((LON + 180) / 360 * n), int((1 - math.asinh(math.tan(math.radians(LAT))) / math.pi) / 2 * n))
    order = ["/".join(e["path"].split("?")[0][:-4].split("/")[-2:]) for e in tiles(t)]
    rec("order", bare_after_6s=b, tiles=len(order), car_tile_number=order.index(car) + 1 if car in order else None)
    # Hidden behind Settings, and behind Broady's own All Apps.
    for where in ("settings", "allapps"):
        stop(); cache_none(); mode("slow1"); start(); fix(); time.sleep(4)
        if where == "settings":
            sh("am start -n com.android.settings/.Settings")
        else:
            run("python3", os.path.join(HERE, "..", "tapbytext.py"), "All Apps")
        time.sleep(1.5)
        t = time.time(); time.sleep(20)
        rec("hidden-by-" + where, requests_started_after=len(tiles(t)))
        shot("hidden-" + where)
    # A long reply that was already coming in when Broady is hidden: about 128 KB a second.
    home(); mode("pour"); start(); fix(); time.sleep(4)
    sh("am start -n com.android.settings/.Settings"); time.sleep(3); t = time.time(); time.sleep(20)
    rec("hidden-long-reply", wire_down_while_hidden_20s=wire(t, time.time() - 1.2)[0])
    # One slow drip: the server is well again, but the only thread waits on.
    home(); mode("drip"); start(); fix(); time.sleep(5); mode("ok"); t = time.time()
    watch("drip-then-ok", 60, 0.00018, picture="drip-then-ok")
    # Offline at the start, then online; then lost in use, and back.
    stop(); cache_none(); mode("ok"); net(False); time.sleep(4); t = time.time(); start(); fix(); time.sleep(8)
    a = shot("offline-start"); t = time.time(); net(True); first = None
    for _ in range(60):
        time.sleep(1)
        if tiles(t):
            first = round(tiles(t)[0]["t"] - t, 1); break
    time.sleep(5)
    rec("offline-start-then-online", bare_offline=a, first_request_s=first, bare_online=shot("offline-then-online"))
    net(False); time.sleep(3)
    watch("drive-offline", 60, 0.00018, picture="drive-offline")
    net(True); t = time.time(); first = None
    for _ in range(60):
        time.sleep(1)
        if tiles(t):
            first = round(tiles(t)[0]["t"] - t, 1); break
    time.sleep(5)
    rec("drive-offline-then-online", first_request_s=first, bare=shot("drive-back-online"))
    # A file cut short, as when the ignition goes off during the write: 8000 bytes of each tile are left.
    home(); cache_from(0.1); sh("for f in %s/*; do truncate -s 8000 $f; done" % CACHE); t = time.time(); start(); fix(); time.sleep(7)
    rec("cut-short-files", requests=len(tiles(t)), bare=shot("cut-short-files"))
    # The disk cache: over its limit, with fewer than 50 new tiles at each start, then with more.
    u = owner()
    stop(); cache_none()
    sh("mkdir -p {c}; i=0; while [ $i -lt 60 ]; do head -c 1000000 /dev/zero > {c}/old_16_$i.png; i=$((i+1)); done; TZ=UTC touch -t 202601010000 {c}/old_*; chown -R {u}:{u} {c}; restorecon -R {c}".format(c=CACHE, u=u))
    for n in range(3):
        stop(); sh("rm -f %s/[!o]*" % CACHE); start(); fix(LAT + 0.1 * n, LON); time.sleep(8)
        rec("over-limit-start-%d" % (n + 1), files_kb=cache_info())
    watch("over-limit-drive", 60, 0.0005)
    rec("over-limit-after-drive", files_kb=cache_info())
    # A full disk, then room again.
    home()
    free = int(sh("df -k /data | tail -1").split()[3])
    sh("fallocate -l %dk /data/local/tmp/fill || dd if=/dev/zero of=/data/local/tmp/fill bs=1024k count=%d" % (free - 100, free // 1024), timeout=300)
    left = sh("df -k /data | tail -1").split()[3]
    sh("dd if=/dev/zero of=/data/local/tmp/fill2 bs=4k count=100000 2>/dev/null; true", timeout=200)
    c0 = crashes(); start(); fix(); time.sleep(10)
    a = shot("disk-full"); sizes = sh("ls -l %s" % CACHE).split("\n")
    sizes = [l.split()[4] for l in sizes if ".png" in l]
    stop(); sh("rm -f /data/local/tmp/fill /data/local/tmp/fill2"); t = time.time(); start(); fix(); time.sleep(8)
    rec("disk-full", left_kb=left, bare=a, sizes=sizes, crashes=crashes() - c0, after_room_bare=shot("disk-full-then-room"), after_requests=len(tiles(t)))
    # Last, because they can end the process: huge replies and huge pictures.
    for m in ("big60", "endless", "bomb8192", "bomb12000"):
        for again in range(3 if m.startswith("bomb") else 2):
            stop(); 
            if not again: cache_none()
            mode(m); c0 = crashes(); t = time.time(); start(); p = pid(); k0 = ticks(p); fix(); peak = 0
            for _ in range(8 if m.startswith("bomb") else 14):
                peak = max(peak, pss()); time.sleep(1)
            rec("%s-start-%d" % (m, again + 1), crashes=crashes() - c0, same_process=pid() == p, peak_kb=peak, cpu_ticks=ticks(p) - k0 if pid() == p else None, seconds=round(time.time() - t),
                bytes=sum(e["down"] for e in events(t) if e["ev"] == "conn"), requests=len(tiles(t)), bare=shot("%s-%d" % (m, again + 1)))
        with open(os.path.join(OUT, "crash-%s.txt" % m), "w") as f:
            f.write(sh("logcat -d -b crash | tail -40"))
        # Recovery mode, if it came, is put away for the next case.
        stop(); sh("rm -f %s/cards.xml" % PREFS)


def watch_local():
    import importlib.util, math
    n = 1 << 16
    x = int((LON + 180) / 360 * n); y = int((1 - math.asinh(math.tan(math.radians(LAT))) / math.pi) / 2 * n)
    spec = open(os.path.join(HERE, "server.py")).read().split("TILES = {}")[0].split("def chunk")[1]
    env = {"struct": struct, "zlib": zlib, "random": __import__("random")}
    exec("def chunk" + spec, env)
    data = env["png"](512, 130)
    for tx in range(x - 5, x + 5):
        os.makedirs("/tmp/local/tiles/16/%d" % tx, exist_ok=True)
        for ty in range(y - 4, y + 4):
            with open("/tmp/local/tiles/16/%d/%d.png" % (tx, ty), "wb") as f:
                f.write(data)
    run("adb", "push", "/tmp/local/tiles", FILES + "/")
    source(url="tiles/{z}/{x}/{y}.png")
    start(); fix(); time.sleep(12)
    watch("parked-tiles-512-from-folder", 30, picture="tiles-512-folder")
    stop(); source()


def ui(name):
    x = sh("uiautomator dump /sdcard/n.xml >/dev/null; cat /sdcard/n.xml")
    texts = [t for t in re.findall(r'text="([^"]+)"', x)]
    shot(name)
    return texts


def weather_text(texts):
    return [t for t in texts if "°" in t or t in ("No GPS", "Clear", "Cloudy", "Rain", "Snow", "Weather", "Nearville", "Farville", "Location off", "Heavy rain")]


LAYOUT = json.dumps({"format": 2, "name": "Sweep", "shell": {"edge": "top", "items": ["home", "apps", "settings", "clock", "weather"]},
                     "backdrop": "map", "home": [{"card": "clock", "col": 1, "row": 1, "cols": 5, "rows": 4}]})


# ---------- part C: the weather ----------
def part_c():
    sh("rm -f %s/tiles.json" % FILES)
    wreqs = lambda t: [e for e in events(t) if e["ev"] == "start" and e["path"].startswith("/weather")]

    def clean():
        stop(); sh("rm -f %s/weather.xml" % PREFS)
    clean(); mode(w="ok"); put("temp", 21); put("code", 0); put("city", "Nearville")
    t = time.time(); start(); fix(knots=20); time.sleep(6)
    rec("weather-ok", shown=weather_text(ui("weather-ok")), requests=len(wreqs(t)))
    # First start with no internet, and with the server ill: the speed shows that GPS works.
    clean(); net(False); time.sleep(3); start()
    for _ in range(8):
        fix(knots=20); time.sleep(1)
    rec("weather-first-offline", shown=ui("weather-first-offline")); net(True); time.sleep(15)
    for m in ("500", "portal", "nulls", "half", "empty", "hang"):
        clean(); mode(w=m); t = time.time(); start(); fix(knots=20); time.sleep(14 if m == "hang" else 6)
        rec("weather-first-" + m, shown=weather_text(ui("weather-first-" + m)), requests=len(wreqs(t)))
    # Three days old.
    clean(); mode(w="ok"); put("temp", 31); start(); fix(); time.sleep(6); stop()
    old = int((time.time() - 3 * 86400) * 1000)
    sh("sed -i 's/name=\"at\" value=\"[0-9]*\"/name=\"at\" value=\"%d\"/' %s/weather.xml" % (old, PREFS))
    mode(w="500"); start(); fix(); time.sleep(8)
    rec("weather-3-days-old", shown=weather_text(ui("weather-3-days-old")), prefs=sh("cat %s/weather.xml" % PREFS))
    # A clock card and a bar that both show the weather.
    look("layout.json", LAYOUT)
    clean(); mode(w="ok"); put("temp", 21); start(); fix(); time.sleep(8)
    rec("weather-two-places", shown=weather_text(ui("weather-two-places")))
    time.sleep(70); fix(); time.sleep(2)
    rec("weather-two-places-70s-later", shown=weather_text(ui("weather-two-places-later")))
    # A new city with the old place's weather: 300 km further, the weather fails and the name does not.
    stop(); start(); fix(); time.sleep(5); put("city", "Farville"); put("temp", 2); mode(w="500"); time.sleep(62)
    fix(LAT + 3, LON, 20); time.sleep(8)
    rec("weather-new-city-old-temp", shown=weather_text(ui("weather-new-city-old-temp")))
    mode(w="ok"); time.sleep(62); fix(LAT + 3, LON, 20); time.sleep(6)
    rec("weather-new-city-after", shown=weather_text(ui("weather-new-city-after")))
    sh("rm -f %s/layout.json" % FILES); put("city", "Nearville"); put("temp", 21)
    # The pace of retries: standing still, and after a new place.
    home(); clean(); start(); fix(); time.sleep(5); stop()
    sh("sed -i 's/name=\"at\" value=\"[0-9]*\"/name=\"at\" value=\"%d\"/' %s/weather.xml" % (old, PREFS))
    mode(w="429"); t = time.time(); start()
    for _ in range(330):
        fix(); time.sleep(1)
    rec("weather-429-parked-330s", at=[round(e["t"] - t) for e in wreqs(t)])
    t = time.time()
    for _ in range(200):
        fix(LAT + 6, LON, 20); time.sleep(1)
    rec("weather-429-moved-200s", at=[round(e["t"] - t) for e in wreqs(t)])
    # A reply that never ends holds the only request.
    clean(); mode(w="drip"); t = time.time(); start(); fix(); time.sleep(5); mode(w="ok")
    for _ in range(130):
        fix(); time.sleep(1)
    rec("weather-drip-130s", requests=len(wreqs(t)), shown=weather_text(ui("weather-drip")))
    sh("am start -n com.android.settings/.Settings"); time.sleep(5); t2 = time.time(); time.sleep(10)
    rec("weather-drip-hidden", still_open=not [e for e in events(t) if e["ev"] == "req" and e["path"].startswith("/weather")])
    clean(); mode(w="endless"); c0 = crashes(); start(); p = pid(); fix(); peak = 0
    for _ in range(14):
        peak = max(peak, pss()); time.sleep(1)
    rec("weather-endless", crashes=crashes() - c0, same_process=pid() == p, peak_kb=peak)
    with open(os.path.join(OUT, "crash-weather.txt"), "w") as f:
        f.write(sh("logcat -d -b crash | tail -40"))


prepare()
try:
    {"a": part_a, "b": part_b, "c": part_c}[PART]()
finally:
    with open(os.path.join(OUT, "logcat.txt"), "w") as f:
        f.write(run("adb", "logcat", "-d", "-s", "Broady", "AndroidRuntime", "art", "BSN"))
    rec("end", crashes=crashes(), key_in_log="SWEEPKEY" in sh("logcat -d | grep -c SWEEPKEY; logcat -d | grep SWEEPKEY | head -2"))
