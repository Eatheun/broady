"""Throwaway: custom cards before and after, and what a card costs in memory. Records, never fails on a finding.

Use: lab.py <apk> <name> <cases|mem-none|mem-card>
"""
import json, os, re, subprocess, sys, time, xml.etree.ElementTree as ET
APK, NAME, JOB = sys.argv[1:4]
PKG = "io.github.eatheun.broady"; ACT = PKG + "/.HomeActivity"; DATA = "/data/data/" + PKG
FILES = "/sdcard/Android/data/%s/files" % PKG
OUT = "lab-out"; os.makedirs(OUT, exist_ok=True)
def run(*a, timeout=60, raw=False):
    try: r = subprocess.run(a, capture_output=True, timeout=timeout)
    except subprocess.TimeoutExpired: return b"" if raw else ""
    return r.stdout if raw else (r.stdout + r.stderr).decode("utf-8", "replace").replace("\r", "").strip()
def sh(c, **k): return run("adb", "shell", c, **k)
def note(case, **k):
    line = json.dumps(dict(app=NAME, case=case, **k)); print(line, flush=True)
    open(OUT + "/results.jsonl", "a").write(line + "\n")
def mark():
    m = "lab-%d" % time.time_ns(); sh("logcat -G 8M; log -t Lab " + m); return m
def since(m, *f):
    t = run("adb", "logcat", "-d", "-s", "Lab:I", *f, timeout=60); return t.split(m, 1)[-1].split("\n")[1:]
def shot(n): open("%s/%s-%s.png" % (OUT, NAME, n), "wb").write(run("adb", "exec-out", "screencap", "-p", raw=True))
def nodes():
    for _ in range(4):
        sh("rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml"); x = run("adb", "exec-out", "cat", "/sdcard/u.xml")
        try: return [(" ".join(n.get("text", "").split()), " ".join(n.get("content-desc", "").split()), [int(v) for v in re.findall(r"\d+", n.get("bounds"))]) for n in ET.fromstring(x[x.index("<?xml"):]).iter("node")]
        except Exception: time.sleep(1)
    return []
def texts(): return [t for t, _, _ in nodes() if t]
def tap(p):
    for t, d, b in nodes():
        if re.fullmatch(p, t) or re.fullmatch(p, d):
            sh("input tap %d %d" % ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)); return True
    return False
def push(path, text):
    open("/tmp/lab.txt", "w").write(text); sh("mkdir -p '%s'" % os.path.dirname(path)); run("adb", "push", "/tmp/lab.txt", path)
def prefs(name, **kv):
    x = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n"
    for k, v in kv.items(): x += '<boolean name="%s" value="%s" />\n' % (k, str(v).lower()) if isinstance(v, bool) else '<string name="%s">%s</string>\n' % (k, v)
    push("/sdcard/p.xml", x + "</map>\n"); f = "%s/shared_prefs/%s.xml" % (DATA, name)
    sh("[ -e {0} ] || {{ touch {0}; chown $(stat -c %u:%g {1}) {0}; restorecon {0}; }}; cat /sdcard/p.xml > {0}".format(f, DATA))
def card(cid, body, title=None, **more):
    push("%s/cards/%s/card.json" % (FILES, cid), json.dumps(dict(format=1, id=cid, title=title or cid, **more)))
    push("%s/cards/%s/index.html" % (FILES, cid), "<!DOCTYPE html><html><body>%s</body></html>" % body)
def layout(*ids):
    c = [dict(id="map", x=0, y=0, w=1280, h=720)] + [dict(id="custom:" + i, x=20 + 340 * n, y=106, w=330, h=220) for n, i in enumerate(ids)]
    push(FILES + "/layout.json", json.dumps(dict(format=1, default=c)))
def start(wait=6):
    m = mark(); t = run("adb", "shell", "am", "start", "-W", "-n", ACT); time.sleep(wait); return m, t
def fresh(theme="light", wait=6):
    sh("am force-stop " + PKG); sh("rm -f %s/shared_prefs/cards.xml %s/files/card-loading; rm -rf %s/files/card-snapshots" % (DATA, DATA, DATA))
    prefs("ui", lang="en", theme=theme, advanced=True); return start(wait)[0]
PROMPT = "Allow this card?"
def allow():
    if PROMPT not in texts(): tap(r".*(is not allowed).*"); time.sleep(1.5)
    r = tap("Allow"); time.sleep(3); return r
def clear(): sh("am force-stop " + PKG); sh("rm -rf %s/cards %s/layout.json" % (FILES, FILES))

def setup():
    run("adb", "wait-for-device")
    while sh("getprop sys.boot_completed") != "1": time.sleep(2)
    run("adb", "root"); time.sleep(3); run("adb", "wait-for-device")
    for k in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"): sh("settings put global %s 0" % k)
    sh("settings put system accelerometer_rotation 0; settings put system user_rotation 0; wm size 1280x720; wm density 160; settings put secure location_mode 0")
    print(run("adb", "install", "-r", APK, timeout=180))
    sh("pm grant {0} android.permission.ACCESS_FINE_LOCATION; pm grant {0} android.permission.ACCESS_COARSE_LOCATION; appops set {0} WRITE_SETTINGS allow; cmd notification allow_listener {0}/{0}.NotifListener".format(PKG))
    start(8); tap("Done"); time.sleep(2)

def cases():
    card("alert", "<h1>Alert</h1><script>setTimeout(function(){alert('x');console.error('after alert')},500)</script>"); layout("alert")
    m = fresh(); allow(); time.sleep(2); shot("alert"); time.sleep(22)
    log = since(m, "Broady:I"); note("alert", hung=any("stopped responding" in l for l in log), went_on=any("after alert" in l for l in log)); shot("alert-later"); clear()
    card("level", "<h1>Level</h1><script>var r=[broady.setBrightness(undefined),broady.setVolume(undefined),broady.setVolume('loud')];console.error('got '+r)</script>", permissions=["volume", "brightness"]); layout("level")
    sh("settings put system screen_brightness_mode 0; settings put system screen_brightness 200; media volume --stream 3 --set 8")
    m = fresh(); allow(); time.sleep(3)
    note("levels", brightness=sh("settings get system screen_brightness"), volume=sh("media volume --stream 3 --get")[-60:], log=[l for l in since(m, "Broady:I") if "got " in l][-1:]); shot("levels"); clear()
    card("plain", "<h1>Plain card</h1><p>No colours of its own</p>", title="Plain card"); layout("plain")
    fresh("dark"); allow(); shot("plain-night"); clear()
    card("dark", "<style>html{background:#101418;color:#eee}</style><h1>Dark card</h1>", title="Dark card"); layout("dark")
    fresh("dark"); allow()
    for n in range(3):
        tap("Settings"); time.sleep(3); at = next((b for t, d, b in nodes() if d == "Home"), None)
        rec = subprocess.Popen(["adb", "shell", "screenrecord", "--time-limit", "4", "--bit-rate", "8000000", "/sdcard/r.mp4"]); time.sleep(1.2)
        if at: sh("input tap %d %d" % ((at[0] + at[2]) // 2, (at[1] + at[3]) // 2))
        rec.wait(); time.sleep(1); f = "%s/%s-flash-%d.mp4" % (OUT, NAME, n); run("adb", "pull", "/sdcard/r.mp4", f)
        raw = run("ffmpeg", "-v", "error", "-i", f, "-vf", "fps=50,crop=200:100:120:160,scale=1:1,format=gray", "-f", "rawvideo", "-", raw=True)
        white = [i for i, v in enumerate(raw) if v > 200]; note("flash", run=n, frames=len(raw), white_ms=20 * len(white), brightest=max(raw or b"\0"))
        if white: run("ffmpeg", "-y", "-v", "error", "-ss", str(white[len(white) // 2] / 50), "-i", f, "-frames:v", "1", "%s/%s-flash-%d.png" % (OUT, NAME, n))
    shot("dark-rest"); clear()
    for i in ("one", "two", "three"): card(i, "<p>Test</p>", title="Card " + i)
    layout("one", "two", "three"); sh("am force-stop " + PKG); sh("rm -f %s/shared_prefs/firstrun.xml" % DATA)
    fresh(wait=9); t = texts(); note("first-run", first_run="Set up Broady" in t, asked=PROMPT in t); shot("first-run")
    for _ in range(4):
        if PROMPT not in texts(): break
        tap("Not now"); time.sleep(1)
    tap("Done"); time.sleep(2)
    fresh(); n = 0; shot("three")
    while PROMPT in texts() and n < 5: tap("Not now"); time.sleep(1); n += 1
    note("three", asked=n, notes=[t for t in texts() if "not allowed" in t]); shot("three-notes")
    sh("am force-stop " + PKG); start(); note("restart after Not now", asked=PROMPT in texts()); shot("restart"); clear()
    card("long", "<p>Test</p>", title="A clock, a trip counter, a weather map and the next turn for long drives across the country", permissions=["speed", "volume"], internet=["cdn.example.com", "api.example.org"]); layout("long")
    fresh();
    if PROMPT not in texts(): tap(r".*(is not allowed).*"); time.sleep(2)
    shot("long-title"); clear()
    card("sites", "<p>Test</p>", title="Trip map", permissions=["speed", "volume"], internet=["cdn.example.com", "api.example.org"]); layout("sites")
    fresh()
    if PROMPT not in texts(): tap(r".*(is not allowed).*"); time.sleep(2)
    note("sites", text=[t for t in texts() if "Trip map" in t]); shot("sites"); clear()
    card("loop", "<p>Loop</p><script>setTimeout(function(){while(true){}},300)</script>"); layout("loop")
    m = fresh(); allow(); time.sleep(24)
    note("hung mark", stopped=any("stopped responding" in l for l in since(m, "Broady:I")), main_thread=any("CardStore.markHung(" in l for l in since(m, "StrictMode:D")), marked=sh("ls %s/files/card-snapshots/loop" % DATA)); clear()

def library():
    card("lib", "<h1 id=a>Library</h1><script src=d3.min.js></script><script>console.error('d3 is '+(window.d3&&d3.version))</script>", title="Library"); run("adb", "push", "lab/d3.min.js", FILES + "/cards/lib/d3.min.js"); layout("lib")
    m = fresh(); r = allow(); time.sleep(3); note("library", allowed=r, log=[l for l in since(m, "Broady:I") if "d3 is" in l or "broken" in l][-2:]); shot("library"); clear()

def mem(with_card):
    def read(where, n):
        p = sh("pidof " + PKG).split(" ")[0]; sh("kill -USR1 " + p); time.sleep(4)
        d = sh("dumpsys meminfo " + PKG); open("%s/%s-%s-%s-%d.txt" % (OUT, NAME, JOB, where, n), "w").write(d)
        r = {}
        for l in d.split("\n"):
            v = re.match(r"\s*(TOTAL|\.so mmap|\.apk mmap|Native Heap|Dalvik Heap|\.dex mmap|Unknown|Other mmap|GL mtrack|EGL mtrack|Gfx dev|\.oat mmap|\.art mmap):?\s+(\d+)\s+(\d+)\s+(\d+)\s+(\d+)", l)
            if v and v[1] not in r: r[v[1]] = [int(x) for x in v.groups()[1:]]
        note("memory", job=JOB, where=where, run=n, pid=p, kb_pss_privdirty_privclean_swap=r)
        if n == 0: sh("showmap -a %s > /sdcard/map.txt" % p); run("adb", "pull", "/sdcard/map.txt", "%s/%s-%s-%s-map.txt" % (OUT, NAME, JOB, where))
    def back(n, how):
        m = mark(); t = run("adb", "shell", "am", "start", "-W", "-n", ACT); time.sleep(6)
        log = run("adb", "logcat", "-d", "-v", "epoch", "-s", "Lab:I", "Broady:I", "ActivityTaskManager:I").split(m, 1)
        t0 = float(re.findall(r"(\d+\.\d+)[^\n]*$", log[0])[-1]) if re.findall(r"(\d+\.\d+)[^\n]*$", log[0]) else 0
        ev = {w: round((float(l.split()[0]) - t0) * 1000) for l in log[1].split("\n") for w in ("Home drawn", "web view made", "Home built") if w in l and l.split() and re.match(r"\d+\.", l.split()[0])}
        note("return", job=JOB, how=how, run=n, total=re.findall(r"TotalTime: (\d+)", t), ms_after_mark=ev)
    if with_card:
        run("adb", "push", "examples/cards/clock/.", FILES + "/cards/clock/"); layout("clock"); fresh(); allow()
    else: layout(); fresh()
    time.sleep(14)
    for n in range(3):
        sh("am force-stop " + PKG); start(14); read("home", n)
        sh("am start -a android.settings.SETTINGS"); time.sleep(16); read("hidden", n)
        back(n, "warm"); sh("am start -a android.settings.SETTINGS"); time.sleep(5)
        p = sh("pidof " + PKG); sh("kill -9 " + p); time.sleep(12)
        now = sh("pidof " + PKG); note("killed while hidden", run=n, was=p, now=now)
        if now: read("restarted", n)
        back(n, "after kill")
        time.sleep(12)
setup()
{"cases": cases, "library": library, "mem-none": lambda: mem(False), "mem-card": lambda: mem(True)}[JOB]()
