"""What the sweep's parts share: adb, Broady's saved settings, exact touches, what is on the screen, and the results."""
import json, os, re, subprocess, sys, threading, time, traceback
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from tapbytext import nodes, dump  # noqa: E402

PKG = "io.github.eatheun.broady"; ACT = PKG + "/.HomeActivity"
OUT = os.environ.get("SWEEP_OUT", "sweep-out"); APPS = os.environ.get("SWEEP_APPS", "sweep-apps")
os.makedirs(OUT, exist_ok=True)
RESULTS = open(OUT + "/results.jsonl", "a")


def sh(cmd, timeout=90):
    for _ in range(3):
        r = subprocess.run(["adb", "shell", cmd], capture_output=True, timeout=timeout)
        if r.returncode == 0 or b"device" not in r.stderr: break
        time.sleep(2)
    return r.stdout.decode("utf-8", "replace").replace("\r", "")

def adb(*a, timeout=180):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=timeout)
    return (r.stdout + r.stderr).decode("utf-8", "replace")

def result(case, ok, **facts):
    line = dict(case=case, ok=ok, **facts)
    RESULTS.write(json.dumps(line, ensure_ascii=False) + "\n"); RESULTS.flush()
    print(("OK    " if ok else "FAULT " if ok is not None else "NOTE  ") + case, json.dumps(facts, ensure_ascii=False)[:900], flush=True)

def shot(name):
    name = re.sub(r"[^A-Za-z0-9_.-]+", "-", name)
    with open("%s/%s.png" % (OUT, name), "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout)

def case(fn):
    """Run one case; a failure of the harness is written down and does not stop the others."""
    print("== " + fn.__name__, flush=True); t = time.time()
    try: fn()
    except (Exception, SystemExit) as e:  # noqa: BLE001
        result(fn.__name__, None, harness=repr(e)[:300]); traceback.print_exc()
        try: shot("harness-" + fn.__name__)
        except Exception: pass  # noqa: BLE001
    print("   %.0f s" % (time.time() - t), flush=True)

def touch(words):
    return sh("CLASSPATH=/data/local/tmp/touch.jar app_process /system/bin Touch " + words)

def tap(x, y): touch("d 0 %d %d w 40 u 0" % (x, y))

def swipe(x0, y0, x1, y1, ms=150): touch("d 0 %d %d w 20 m 0 %d %d %d u 0" % (x0, y0, x1, y1, ms))

# ---- what is on the screen
def screen(): return nodes(dump())
def mine(v): return v.get("package") == PKG
def name(v): return v["text"] or v["content-desc"]
def find(text, vs=None, exact=True):
    for v in vs or screen():
        if (name(v) == text or v["content-desc"] == text) if exact else (text in v["text"] or text in v["content-desc"]): return v
    return None
def mid(v): b = v["bounds"]; return (b[0] + b[2]) // 2, (b[1] + b[3]) // 2
def press(text, exact=True):
    v = find(text, exact=exact)
    if not v: raise AssertionError("not on screen: " + text)
    tap(*mid(v)); time.sleep(.7); return v
def shell_btn(text):
    """The shell's own button: the match nearest a top or left edge."""
    hits = [v for v in screen() if v["content-desc"] == text]
    v = min(hits, key=lambda v: min(v["bounds"][0], v["bounds"][1])); return mid(v)
def cells(vs=None):
    """The grid's cells: Broady's clickable boxes with a name, at least 150 by 100, below the tabs."""
    return [v for v in vs or screen() if mine(v) and v["clickable"] == "true" and v["content-desc"]
            and v["bounds"][1] > TOP * SCALE and v["bounds"][3] - v["bounds"][1] >= 90 * SCALE and v["class"].endswith("FrameLayout")]
SCALE = 1.0
TOP = 250
def focus():
    m = re.search(r"mCurrentFocus=(.*)", sh("dumpsys window")); return m.group(1) if m else ""

# ---- Broady's log
def mark():
    m = "m%d" % time.time_ns(); sh("log -t SWEEPM " + m); return m
def since(m, tag="SWEEP"):
    t = adb("logcat", "-d", "-v", "time", "-s", "SWEEPM:I", tag + ":I", "Broady:I")
    return t.split(m, 1)[1].splitlines()[1:] if m in t else ["LOST"]

# ---- Broady's state
def write_prefs(file, **kv):
    d = "/data/data/%s/shared_prefs" % PKG; p = "%s/%s.xml" % (d, file)
    old = sh("cat %s 2>/dev/null" % p)
    body = re.search(r"<map>(.*)</map>", old, re.S); body = body.group(1) if body else ""
    for k, v in kv.items():
        body = re.sub(r'\s*<(\w+) name="%s"[^>]*/>' % re.escape(k), "", body)
        body = re.sub(r'\s*<(string|set) name="%s"[^>]*>.*?</\1>' % re.escape(k), "", body, flags=re.S)
        if v is None: continue
        if isinstance(v, bool): body += '<boolean name="%s" value="%s" />' % (k, str(v).lower())
        elif isinstance(v, int): body += '<int name="%s" value="%d" />' % (k, v)
        elif isinstance(v, (list, set, tuple)): body += '<set name="%s">%s</set>' % (k, "".join("<string>%s</string>" % x for x in v))
        else: body += '<string name="%s">%s</string>' % (k, v)
    with open("/tmp/prefs.xml", "w") as f: f.write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>%s</map>\n" % body)
    adb("push", "/tmp/prefs.xml", "/data/local/tmp/prefs.xml")
    sh("mkdir -p {d}; cp /data/local/tmp/prefs.xml {p}; chown -R $(stat -c %u:%g /data/data/{k}) {d}; chmod 771 {d}; chmod 660 {p}; restorecon -R {d}".format(d=d, p=p, k=PKG))

def start(ui=None, apps=None, settle=1.0):
    sh("am force-stop " + PKG)
    if ui: write_prefs("ui", **ui)
    if apps: write_prefs("apps", **apps)
    m = mark(); sh("am start -W -n " + ACT)
    for _ in range(80):
        lines = since(m)
        if any("Home drawn" in x for x in lines) and any("apps loaded" in x for x in lines): break
        time.sleep(.25)
    else: raise AssertionError("no start: %r" % lines[-5:])
    time.sleep(settle); return lines

def open_apps():
    m = mark(); tap(*shell_btn("All Apps"))
    for _ in range(40):
        if any("All Apps drawn" in x for x in since(m)): break
        time.sleep(.2)
    time.sleep(.5)
def home(): sh("am start -W -n " + ACT + " -a android.intent.action.MAIN -c android.intent.category.HOME"); time.sleep(.6)

_all = []
def components():
    if not _all:
        t = sh("cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER")
        _all.extend(x.strip() for x in t.splitlines() if "/" in x and not x.strip().startswith(PKG))
    return _all
def only(n):
    """Hide all but the first n of the 300 test apps, so the grid has exactly n."""
    keep = {"sweep.many/.A%03d" % i for i in range(20, 20 + n)}
    return [c for c in components() if c not in keep]

def installed(pkg): return "package:" + pkg in sh("pm list packages " + pkg).split()
def install(pkg): return adb("install", "-r", "%s/%s.apk" % (APPS, pkg))
def uninstall(pkg): return adb("uninstall", pkg)

# ---- GPS: a parked fix a second, until told otherwise
class Gps(threading.Thread):
    knots = None
    def run(self):
        lat = 52.5
        while True:
            if self.knots is not None:
                if self.knots: lat += .0003
                subprocess.run(["adb", "emu", "geo", "fix", "13.4", "%.5f" % lat, "40", "8", str(self.knots)], capture_output=True)
            time.sleep(1)
GPS = Gps(daemon=True)

def frames(reset=False):
    if reset: sh("dumpsys gfxinfo %s reset" % PKG); return None
    t = sh("dumpsys gfxinfo %s framestats" % PKG)
    g = lambda k: (re.search(k + r": (\d+)", t) or [0, "-1"])[1]
    ms = []
    for row in t.splitlines():
        c = row.split(",")
        if len(c) > 13 and c[0] == "0" and c[1].isdigit(): ms.append((int(c[13]) - int(c[1])) / 1e6)
    return dict(total=int(g("Total frames rendered")), janky=int(g("Janky frames")), p50=int(g("50th percentile")),
                p90=int(g("90th percentile")), worst=[round(x) for x in sorted(ms)[-4:]])
def mem():
    t = sh("dumpsys meminfo " + PKG)
    g = lambda k: int((re.search(r"%s:?\s+(\d+)" % k, t) or [0, "-1"])[1])
    return dict(total_kb=g("TOTAL"), java_kb=g("Java Heap"), native_kb=g("Native Heap"), graphics_kb=g("Graphics"), views=g("Views"))
def gc(): sh("kill -10 $(pidof %s)" % PKG); time.sleep(1.2)

def setup(big=True):
    global SCALE
    adb("wait-for-device")
    while sh("getprop sys.boot_completed").strip() != "1": time.sleep(1)
    adb("root"); time.sleep(2); adb("wait-for-device")
    print("heap", sh("getprop dalvik.vm.heapsize"))
    for c in ("settings put system accelerometer_rotation 0", "settings put system user_rotation 0", "wm size 1280x720", "wm density 160",
              "settings put secure show_ime_with_hard_keyboard 1", "settings put global verifier_verify_adb_installs 0", "logcat -G 8M"): sh(c)
    adb("push", APPS + "/touch.jar", "/data/local/tmp/touch.jar")
    print(adb("install", "-r", "build/broady.apk"))
    sh("pm clear " + PKG)
    for p in ("ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION"): sh("pm grant %s android.permission.%s" % (PKG, p))
    sh("appops set %s WRITE_SETTINGS allow" % PKG)
    print(sh("cmd package set-home-activity " + ACT))
    sh("cmd package compile -m speed -f " + PKG, timeout=180)
    if big: print(install("sweep.many"))
    write_prefs("firstrun", done=True, had=0)
    GPS.start(); time.sleep(3)

def finish():
    t = adb("logcat", "-d", "-b", "crash")
    result("no crash in the whole part", PKG not in t, log=t[-1500:] if PKG in t else "")
    open(OUT + "/log.txt", "w").write(adb("logcat", "-d", "-s", "SWEEP:I", "Broady:*", "AndroidRuntime:*"))
    print("DONE", flush=True)
