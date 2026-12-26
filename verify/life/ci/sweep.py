#!/usr/bin/env python3
"""Throwaway sweep of life cycle, custom cards and arcade on an emulator. Never fails on a finding: it records it."""
import json, os, re, subprocess, sys, threading, time, traceback
HERE = os.path.dirname(os.path.abspath(__file__)); ROOT = os.path.dirname(HERE)
sys.path.insert(0, HERE)
from tapbytext import dump, nodes, norm
PKG = "io.github.eatheun.broady"; ACT = PKG + "/.HomeActivity"; SIM = "net.osmand"
OUT = os.path.join(ROOT, "sweep-out"); os.makedirs(OUT, exist_ok=True)
FILES = "/sdcard/Android/data/%s/files" % PKG; DATA = "/data/data/%s" % PKG
LOGF = os.path.join(OUT, "logcat.txt")

def run(*a, timeout=120, inp=None):
    try: p = subprocess.run(a, capture_output=True, timeout=timeout, input=inp)
    except subprocess.TimeoutExpired: return "TIMEOUT"
    return (p.stdout + p.stderr).decode("utf-8", "replace").replace("\r", "").strip()
def sh(c, timeout=120): return run("adb", "shell", c, timeout=timeout)
def note(case, result, detail=""):
    line = "%s | %s | %s" % (case, result, str(detail).replace("\n", " // ")[:900]); print(line, flush=True)
    open(os.path.join(OUT, "results.txt"), "a").write(line + "\n")
def logcat():
    def loop():
        while True:
            with open(LOGF, "ab") as f:
                subprocess.run(["adb", "logcat", "-b", "main,system,crash", "-v", "threadtime", "-T", "1"], stdout=f, stderr=subprocess.DEVNULL)
            time.sleep(1)
    threading.Thread(target=loop, daemon=True).start()
def mark(): return os.path.getsize(LOGF) if os.path.exists(LOGF) else 0
def since(m, pat=""):
    with open(LOGF, "rb") as f:
        f.seek(m); t = f.read().decode("utf-8", "replace")
    return [l for l in t.splitlines() if re.search(pat, l)]
def wait(m, pat, s=20):
    end = time.time() + s
    while time.time() < end:
        r = since(m, pat)
        if r: return r[0]
        time.sleep(0.25)
    return None
def broady(m, n=14): return " // ".join(re.sub(r"^\S+ \S+ +\d+ +\d+ ", "", l) for l in since(m, r" Broady *:")[-n:])
def pid(): return sh("pidof " + PKG).split(" ")[0]
def crashes(m): return since(m, r"FATAL EXCEPTION|Process: %s|ANR in %s|beginning of crash" % (PKG, PKG))
def focus():
    r = re.findall(r"mCurrentFocus=.*", sh("dumpsys window")); return r[-1] if r else ""
def shot(name):
    p = os.path.join(OUT, name + ".png")
    with open(p, "wb") as f: subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=f, timeout=60)
    return p
def views():
    try: return nodes(dump())
    except SystemExit: return []
def find(text, vs=None, sub=False):
    t = norm(text); vs = views() if vs is None else vs
    hit = [v["bounds"] for v in vs if any((t in x) if sub else (t == x) for x in (v["text"], v["content-desc"]) if x)]
    if not hit: return None
    b = min(hit, key=lambda b: (min(b[0], b[1]), b)); return (b[0]+b[2])//2, (b[1]+b[3])//2
def tapxy(p): sh("input tap %d %d" % p)
ASK = "Allow this card?"
def asks():
    """The question about a card is up; a card that waits is touched first, as it no longer asks by itself."""
    if has(ASK): return True
    p = find("is not allowed yet", sub=True)
    if p: tapxy(p); time.sleep(1.2)
    return has(ASK)
def tap(text, sub=False, tries=3):
    if text in ("Allow", "Not now"): asks()
    for _ in range(tries):
        p = find(text, sub=sub)
        if p: tapxy(p); return p
        time.sleep(0.7)
    raise RuntimeError("not on screen: " + text)
def has(text, sub=False): return find(text, sub=sub) is not None
def key(k): sh("input keyevent " + k)
def push(path, data):
    t = "/tmp/sweep.tmp"; open(t, "wb").write(data if isinstance(data, bytes) else data.encode())
    sh("mkdir -p '%s'" % os.path.dirname(path)); run("adb", "push", t, path)
DIRTY = [False]
def prefs(name, **kv):
    DIRTY[0] = True
    x = ["<?xml version='1.0' encoding='utf-8' standalone='yes' ?>", "<map>"]
    for k, v in kv.items():
        k = k.replace("__", ".")
        if isinstance(v, bool): x.append('<boolean name="%s" value="%s" />' % (k, str(v).lower()))
        elif isinstance(v, int): x.append('<int name="%s" value="%d" />' % (k, v))
        else: x.append('<string name="%s">%s</string>' % (k, v))
    push("/data/local/tmp/p.xml", "\n".join(x + ["</map>"]))
    d = DATA + "/shared_prefs"
    sh("mkdir -p {d}; rm -f {d}/{n}.xml.bak; cat /data/local/tmp/p.xml > {d}/{n}.xml; chown -R $(stat -c %u:%g {b}) {d}; chmod 660 {d}/{n}.xml; restorecon -R {d}".format(d=d, n=name, b=DATA))
def stop(): sh("am force-stop " + PKG)
def start(extra=None, s=25):
    if DIRTY[0]: stop(); DIRTY[0] = False  # the notification listener restarts Broady at once, with the old settings read
    m = mark(); sh("am start -W -n " + ACT); wait(m, "Home drawn", s); return m
def ui(**kv): d = dict(lang="en", theme="light", advanced=True, arcade=True); d.update(kv); stop(); prefs("ui", **d)
def case(name, fn, *a):
    m = mark()
    try: fn(*a)
    except Exception as e: note(name, "SCRIPT-ERROR", traceback.format_exc()[-500:]); shot("err-" + re.sub(r"\W+", "-", name))
    c = crashes(m)
    if c: note(name, "CRASH-SEEN", " // ".join(c[:6]))
def setup():
    run("adb", "wait-for-device")
    for _ in range(150):
        if sh("getprop sys.boot_completed") == "1": break
        time.sleep(2)
    run("adb", "root"); time.sleep(2); run("adb", "wait-for-device")
    sh("logcat -G 16M")
    for k in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"): sh("settings put global %s 0" % k)
    sh("settings put system accelerometer_rotation 0; settings put system user_rotation 0; settings put secure location_mode 0; settings put global stay_on_while_plugged_in 7; settings put global auto_time 0")
    sh("wm size 1280x720; wm density 160"); sh("date 122612002026.00")
    if os.path.exists(LOGF): os.remove(LOGF)
    logcat(); time.sleep(2)
    print(run("adb", "install", "-r", ROOT + "/build/broady.apk")); sh("pm clear " + PKG); grants()
    sh("am start -W -n " + ACT); time.sleep(6); stop()
    prefs("firstrun", done=True, had=0)
def grants():
    for p in ("FINE", "COARSE"): sh("pm grant %s android.permission.ACCESS_%s_LOCATION" % (PKG, p))
    sh("cmd notification allow_listener %s/%s.NotifListener" % (PKG, PKG)); sh("appops set %s WRITE_SETTINGS allow" % PKG)
def sim():
    if not os.path.exists(HERE + "/simapp/build/sim.apk"): print(run("bash", HERE + "/simapp/build.sh", timeout=300)[-300:])
    run("adb", "install", "-r", HERE + "/simapp/build/sim.apk")
    sh("settings put global hidden_api_policy 1; pm grant %s android.permission.CHANGE_CONFIGURATION; appops set %s WRITE_SETTINGS allow" % (SIM, SIM))
def sim_on(): sh("am start-foreground-service -n %s/.Sim" % SIM)
def lang(tag): sh("am broadcast -f 0x20 -n %s/.Language --es tag %s" % (SIM, tag))
def ticks(p):
    a = sh("cat /proc/%s/stat" % p).rsplit(") ", 1)[-1].split(); return int(a[11]) + int(a[12])
def frames(s=5):
    sh("dumpsys gfxinfo %s reset" % PKG); time.sleep(s)
    r = re.search(r"Total frames rendered: (\d+)", sh("dumpsys gfxinfo " + PKG)); return int(r.group(1)) if r else -1
def pss():
    sh("kill -10 $(pidof %s)" % PKG); time.sleep(4)
    r = re.search(r"TOTAL(?: PSS:)? +(\d+)", sh("dumpsys meminfo " + PKG)); return int(r.group(1)) if r else -1
SAVED = dict(match3__kept="10x7,1240,3202401423414412401324214203241200402320342031241314432034243131421103", match3__value=1240, match3__record=8310,
             breakout__kept="230,2,0,11111111111110110111110000101110000001100000000100", breakout__value=230, breakout__record=1260,
             tubes__kept="9,13222000333.111.2...0...", tubes__value=9, tubes__record=4)
NAMES = dict(match3="Gem Swap", breakout="Brick Break", tubes="Liquid Tubes")
def field(g):
    v = [v["bounds"] for v in views() if v["content-desc"] == NAMES[g] and not v["text"]]; return v[0]
def tapfield(g, x, y, b=None): b = b or field(g); tapxy((int(b[0]+(b[2]-b[0])*x), int(b[1]+(b[3]-b[1])*y))); return b
def goto(s):
    if s == "home": tap("Home"); return
    if s in ("apps", "manage", "appmenu"): tap("All Apps")
    elif s in ("settings", "language", "permissions", "layout"): tap("Settings")
    elif s in ("volume", "brightness", "picker"): tap("Home")
    else: tap("Arcade")
    time.sleep(1)
    if s == "manage": tap("Manage")
    if s in ("language", "permissions", "layout"):  # the button at the right end of the row, not the row's name
        want = dict(language=("English", "Follow unit"), permissions=("Open", "Allowed"), layout=("Solid", "Column", "Dock", "layout.json"))[s]
        vs = views(); at = [q for q in (find(x, vs) for x in want) if q]
        if not at: raise RuntimeError("no button for " + s)
        tapxy(at[0])
    if s == "volume": tap("Volume")
    if s == "brightness": tap("Brightness")
    if s in NAMES: tap(NAMES[s], sub=True)
    if s in ("appmenu", "picker"):
        want = [v for v in views() if v.get("long-clickable") == "true" and v.get("package") == PKG]
        b = want[0]["bounds"]; x, y = (b[0]+b[2])//2, (b[1]+b[3])//2; sh("input swipe %d %d %d %d 900" % (x, y, x, y))
    time.sleep(0.8)
CHANGES = dict(small=("wm size 1024x600", "wm size 1280x720"), upright=("settings put system user_rotation 1", "settings put system user_rotation 0"),
               dense=("wm density 213", "wm density 160"), night=("cmd uimode night yes", "cmd uimode night no"),
               font=("settings put system font_scale 1.3", "settings put system font_scale 1.0"), language=(None, None))
def change(c, on):
    if c == "language": lang("in-ID" if on else "en-US")
    else: sh(CHANGES[c][0 if on else 1])
    time.sleep(1.8)

def config(screens):
    sim(); sh("cmd uimode night no")
    def one(s, c):

        goto(s); p = pid(); m = mark(); change(c, True); shot("cfg-%s-%s" % (s, c))
        f = focus(); n = len(since(m, "Home built|arcade: opened")); change(c, False); shot("cfg-%s-%s-back" % (s, c))
        note("config %s %s" % (s, c), "ok" if pid() == p and PKG in f else "LOOK", "pid same %s focus %s builds %d log %s" % (pid() == p, f[-60:], n, broady(m, 8)))
        if s in ("manage", "appmenu", "language", "volume", "brightness", "picker"): key("KEYCODE_BACK"); time.sleep(.5)
        if s in ("permissions", "layout"): key("KEYCODE_BACK"); time.sleep(.5)
    ui(theme="auto", lang=""); prefs("arcade", **SAVED); start(); time.sleep(1)
    for s in screens:
        for c in CHANGES: case("config %s %s" % (s, c), one, s, c)

def job_config1(): config(["home", "apps", "settings", "permissions", "layout"])
def job_config3():
    config(["permissions", "layout", "language", "brightness", "picker", "appmenu", "manage"])
    ui(); start()
    for i in range(2):
        for s in ("permissions", "layout", "language"):
            goto(s); shot("kill3-%s-%d-before" % (s, i)); p = pid(); sh("kill -9 " + p); time.sleep(4); sh("am start -W -n " + ACT); time.sleep(2.5); shot("kill3-%s-%d-after" % (s, i)); note("killed on %s, try %d" % (s, i), "back" if PKG in focus() and pid() != p else "LOOK")
def job_config2(): config(["arcade", "match3", "breakout", "tubes", "volume", "manage"])

def job_life():
    sim(); ui(); prefs("arcade", **SAVED); start()
    def home_dialog(d):
        for i in range(2):
            goto(d); before = focus(); key("KEYCODE_HOME"); time.sleep(1.5); f = focus(); vs = views()
            up = any(v["text"] in ("Cancel", "Language", "Manage") or v["content-desc"] == "Close" for v in vs); shot("home-over-%s-%d" % (d, i))
            note("HOME with dialog %s try %d" % (d, i), "DIALOG STAYS" if up else "closed", "%s -> %s" % (before[-70:], f[-70:]))
            if up: key("KEYCODE_BACK"); time.sleep(.6)
            tap("Home")
    for d in ("volume", "brightness", "manage", "language", "picker", "appmenu"): case("home dialog " + d, home_dialog, d)
    def rapid():
        for i in range(3):
            m = mark(); p = pid()
            sh("for i in 1 2 3 4 5 6 7 8 9 10; do input keyevent KEYCODE_HOME; input keyevent KEYCODE_BACK; done")
            sh("for i in 1 2 3 4 5; do input keyevent KEYCODE_APP_SWITCH; input keyevent KEYCODE_HOME; done", 90)
            sh("for i in 1 2 3 4 5; do am start -a android.settings.SETTINGS >/dev/null; input keyevent KEYCODE_HOME; am start -n %s >/dev/null; done" % ACT, 90)
            sh("am start -n " + ACT); time.sleep(3)
            note("rapid keys %d" % i, "ok" if pid() == p and PKG in focus() and has("Home") else "LOOK", "same pid %s, let go %d, built %d, %s" % (pid() == p, len(since(m, "hidden: let go")), len(since(m, "Home built")), focus()[-60:]))
        shot("rapid-after")
    case("rapid", rapid)
    def finish():
        sh("settings put global always_finish_activities 1; am set-debug-app --persistent x 2>/dev/null; true")
        for i, s in enumerate(["home", "settings", "match3"]):
            goto(s); m = mark(); sh("am start -W -a android.settings.SETTINGS"); time.sleep(3); start(s=8); time.sleep(1.5); shot("finish-" + s)
            note("activity destroyed while hidden, from " + s, "seen", broady(m))
        # after a new activity in the same process a saved card file must still reload Home
        sh("settings put global always_finish_activities 0")
    case("finish", finish)
    def cleartask():
        push(FILES + "/cards/hello/card.json", open(ROOT + "/examples/cards/hello/card.json").read())
        for f in ("index.html", "style.css", "app.js"): push(FILES + "/cards/hello/" + f, open(ROOT + "/examples/cards/hello/" + f).read())
        push(FILES + "/layout.json", layout(["hello"])); ui(); start(); time.sleep(1); tap("Allow"); time.sleep(3)
        for i in range(3):
            m = mark(); sh("am start --activity-clear-task -n " + ACT); time.sleep(16)
            m2 = mark(); push(FILES + "/cards/hello/app.js", open(ROOT + "/examples/cards/hello/app.js").read() + "\n// %d\n" % i); time.sleep(4)
            r = since(m2, "Home built"); note("hot reload after a second activity took over, try %d" % i, "reloads" if r else "HOT RELOAD DEAD", broady(m))
            if asks(): tap("Allow"); time.sleep(2)
            stop(); start(); time.sleep(2)
            if asks(): tap("Allow"); time.sleep(2)
        sh("rm -rf %s/cards %s/layout.json" % (FILES, FILES))
    case("cleartask", cleartask)
    def killed():
        ui(); start()
        for s in ("home", "apps", "settings", "permissions", "arcade", "tubes"):
            goto(s); m = mark(); p = pid(); sh("kill -9 " + p); time.sleep(4); sh("am start -W -n " + ACT); time.sleep(2.5); shot("killed-" + s)
            note("killed on " + s, "back" if PKG in focus() and pid() != p else "LOOK", broady(m, 6))
    case("killed", killed)
    def trim():
        for lvl in ("RUNNING_MODERATE", "RUNNING_LOW", "RUNNING_CRITICAL"):
            r = sh("am send-trim-memory %s %s" % (PKG, lvl)); note("trim in front " + lvl, "ok" if has("Home") else "LOOK", r)
        sh("am start -a android.settings.SETTINGS"); time.sleep(3)
        for lvl in ("BACKGROUND", "MODERATE", "COMPLETE"):
            m = mark(); r = sh("am send-trim-memory %s %s" % (PKG, lvl)); time.sleep(1); note("trim hidden " + lvl, "seen", r + broady(m))
        start(s=4); shot("after-trim")
        for i in range(3):
            goto("breakout"); m = mark(); key("KEYCODE_POWER"); time.sleep(2); key("KEYCODE_WAKEUP"); sh("wm dismiss-keyguard"); time.sleep(2.5); shot("screen-off-%d" % i)
            note("screen off and on in a game %d" % i, "seen", broady(m)); goto("home")
    case("trim", trim)

def job_access():
    sim(); ui(); prefs("arcade", **SAVED); start(); L = "%s/%s.NotifListener" % (PKG, PKG)
    def music(want, s=6):
        end = time.time() + s
        while time.time() < end:
            if any("Long Drive Home" in v["text"] + v["content-desc"] for v in quick()): return True
        return False
    def quick():
        run("adb", "shell", "uiautomator dump /sdcard/q.xml"); x = run("adb", "exec-out", "cat", "/sdcard/q.xml")
        try: return nodes(x)
        except Exception: return []
    def seen_music(): # the simulator keeps the screen busy, so the activity's own view tree is not needed: read a picture and the listeners
        return sh("dumpsys media_session | grep -c %s" % PKG)
    def regrant():
        for i in range(3):
            stop(); sh("am force-stop " + SIM); sh("cmd notification allow_listener " + L); start(); time.sleep(2)
            shot("music-%d-0-none" % i)
            sim_on(); time.sleep(4); shot("music-%d-1-first" % i); a = seen_music(); sh("am force-stop " + SIM); time.sleep(2)
            sh("cmd notification disallow_listener " + L); time.sleep(3); shot("music-%d-2-revoked" % i); b = seen_music()
            sh("cmd notification allow_listener " + L); time.sleep(3); c = seen_music(); p = pid()
            sim_on(); time.sleep(5); shot("music-%d-3-after-regrant" % i); d = seen_music()
            sh("am start -a android.settings.SETTINGS"); time.sleep(2); sh("am start -n " + ACT); time.sleep(3); shot("music-%d-4-after-return" % i)
            sh("am force-stop " + SIM); time.sleep(2); shot("music-%d-5-sim-gone" % i)
            sim_on(); time.sleep(5); shot("music-%d-6-again" % i); sh("am force-stop " + SIM)
            note("access revoked and given back %d" % i, "seen", "session listeners first %s revoked %s regranted %s with music %s pid %s" % (a, b, c, d, p))
    case("regrant", regrant)
    def access_in_game():
        ui(); start(); goto("tubes"); sim_on(); time.sleep(3); shot("turn-tubes"); sh("cmd notification disallow_listener " + L); time.sleep(3); shot("turn-revoked"); m = mark()
        sh("cmd notification allow_listener " + L); time.sleep(3); shot("turn-regranted"); note("turn beside a game across a revoke", "seen", broady(m)); sh("am force-stop " + SIM)
    case("access in game", access_in_game)
    def location():
        for s in ("home", "settings", "tubes"):
            sh("pm grant %s android.permission.ACCESS_FINE_LOCATION; pm grant %s android.permission.ACCESS_COARSE_LOCATION" % (PKG, PKG)); prefs("firstrun", done=True, had=2); start(); goto(s); p = pid(); m = mark()
            sh("pm revoke %s android.permission.ACCESS_FINE_LOCATION; pm revoke %s android.permission.ACCESS_COARSE_LOCATION" % (PKG, PKG)); time.sleep(4); sh("am start -n " + ACT); time.sleep(3); shot("loc-revoked-" + s)
            note("location taken back on " + s, "seen", "pid same %s; card up %s; %s" % (pid() == p, has("Set up Broady"), broady(m, 8)))
            key("KEYCODE_BACK"); time.sleep(1); shot("loc-revoked-back-" + s); stop(); prefs("firstrun", done=True, had=0)
        grants()
    case("location", location)
    def storage():
        ui(theme="light"); push(FILES + "/layout.json", layout([], extra=[{"id": "clock", "x": 400, "y": 200, "w": 400, "h": 220}], name=True)); start(); time.sleep(1); shot("storage-0")
        for i in range(2):
            m = mark(); p = pid(); note("unmount", "", sh("sm unmount emulated\\;0")); time.sleep(4); note("storage state", "", sh("sm list-volumes; getprop | grep -i sdcard"))
            sh("am start -n " + ACT); time.sleep(2); shot("storage-%d-1-gone" % i); note("storage gone", "pid same %s" % (pid() == p), broady(m))
            m = mark(); tap("Settings"); time.sleep(1); tap("Dark"); time.sleep(2); tap("Home"); time.sleep(2); shot("storage-%d-2-gone-theme" % i); note("theme changed with storage gone", "seen", broady(m))
            m = mark(); note("mount", "", sh("sm mount emulated\\;0")); time.sleep(8); shot("storage-%d-3-back" % i); note("storage back", "seen", broady(m))
            m = mark(); tap("Settings"); time.sleep(1); tap("Light"); time.sleep(2); tap("Home"); time.sleep(2); shot("storage-%d-4-back-theme" % i); note("theme changed with storage back", "seen", broady(m))
        sh("rm -f %s/layout.json" % FILES)
    case("storage", storage)
    def firstrun_over_card():
        push(FILES + "/cards/hello/card.json", open(ROOT + "/examples/cards/hello/card.json").read())
        for f in ("index.html", "style.css", "app.js"): push(FILES + "/cards/hello/" + f, open(ROOT + "/examples/cards/hello/" + f).read())
        push(FILES + "/layout.json", layout(["hello"])); ui(); prefs("firstrun", done=False, had=0); start(); time.sleep(3); shot("firstrun-and-approval"); note("approval prompt over the first-run card", "BOTH UP" if has("Allow this card?") else "one", focus()[-60:])
        prefs("firstrun", done=True, had=0); sh("rm -rf %s/cards %s/layout.json" % (FILES, FILES))
    case("first run and approval", firstrun_over_card)

def layout(ids, extra=(), name=False, w=300, h=220, cols=4):
    cards = [{"id": "map", "x": 0, "y": 0, "w": 1280, "h": 720}]
    for i, c in enumerate(ids): cards.append({"id": "custom:" + c, "x": 20 + (i % cols) * (w + 10), "y": 106 + (i // cols) * (h + 10), "w": w, "h": h})
    return json.dumps({"format": 1, "default": cards + list(extra)})
def card(cid, body, perms=(), internet=(), title=None, **files):
    sh("rm -rf %s/cards/%s" % (FILES, cid))
    push("%s/cards/%s/card.json" % (FILES, cid), json.dumps({"format": 1, "id": cid, "title": title or cid, "permissions": list(perms), "internet": list(internet)}))
    push("%s/cards/%s/index.html" % (FILES, cid), "<!DOCTYPE html><html><head><meta charset=\"utf-8\"></head><body>" + body + "</body></html>")
def reset_cards(): stop(); sh("rm -rf %s/cards %s/layout.json %s/files/card-snapshots %s/files/card-loading %s/shared_prefs/cards.xml" % (FILES, FILES, DATA, DATA, DATA))
def show(ids, allow=True, **kw):
    push(FILES + "/layout.json", layout(ids, **kw)); m = start(); time.sleep(1)
    if allow:
        for _ in ids:
            if asks(): tap("Allow"); time.sleep(.6)
    return m
def pixel(p, x, y): return run("convert", p, "-crop", "1x1+%d+%d" % (x, y), "-depth", "8", "txt:-").split("\n")[-1]

def job_cards1():
    ui()
    def white():
        reset_cards(); card("plain", "<p style=\"font-size:30px\">Plain card, no background of its own</p>"); ui(theme="dark"); show(["plain"]); time.sleep(4)
        p = shot("white-plain-night"); note("a card with no background at night", "seen", pixel(p, 200, 280))
        card("dark", "<style>body{background:#101418;color:#ddd;margin:0;height:100vh}</style><p>Dark card</p>"); show(["dark"]); time.sleep(3)
        for i in range(3):
            tap("Settings"); time.sleep(1); at = find("Home")
            rec = subprocess.Popen(["adb", "shell", "screenrecord", "--time-limit", "5", "--bit-rate", "8000000", "/sdcard/r.mp4"]); time.sleep(1.5); tapxy(at); rec.wait(); time.sleep(1)
            v = os.path.join(OUT, "flash-%d.mp4" % i); run("adb", "pull", "/sdcard/r.mp4", v); d = os.path.join(OUT, "flash-%d" % i); os.makedirs(d, exist_ok=True)
            run("ffmpeg", "-i", v, "-vsync", "0", d + "/f%03d.png"); seq = [pixel(d + "/" + f, 200, 290).split(" ")[-2:] for f in sorted(os.listdir(d))]
            br = [s[-1] if s else "?" for s in seq]; note("white flash of a dark card on return, try %d" % i, "seen", "%d frames, card pixel by frame %s" % (len(br), br))
    case("white", white)
    def notnow():
        reset_cards(); card("one", "<p>one</p>"); ui(theme="auto"); sh("cmd uimode night no"); show(["one"], allow=False)
        tap("Not now"); time.sleep(1); note("not now: note", "note up %s" % has("not allowed", sub=True)); n = 0
        for i in range(3):
            sh("cmd uimode night " + ("yes" if i % 2 == 0 else "no")); time.sleep(3); up = has("Allow this card?"); n += up; shot("notnow-switch-%d" % i)
            note("day or night switch after Not now, %d" % i, "ASKS AGAIN" if up else "quiet")
            if up: tap("Not now"); time.sleep(.6)
        for i in range(2):
            stop(); start(); time.sleep(2); up = has("Allow this card?"); note("start after Not now, %d" % i, "ASKS AGAIN" if up else "quiet")
            if up: tap("Not now")
        sh("cmd uimode night no"); m = mark()
        if has("not allowed", sub=True): tap("not allowed", sub=True); time.sleep(1)
        key("KEYCODE_HOME"); time.sleep(1.5); note("HOME with the approval up", "STAYS" if has("Allow this card?") else "closed")
    case("notnow", notnow)
    def three():
        reset_cards(); ids = ["ca", "cb", "cc"]
        for c in ids: card(c, "<p>%s</p>" % c, perms=["speed"], title="Card " + c)
        show(ids, allow=False); shot("three-prompts"); w = len(re.findall(r"Window #\d+ Window\{[^}]*%s/%s\.HomeActivity" % (PKG, PKG), sh("dumpsys window windows"))); note("three cards not approved yet", "seen", "%d windows of Broady" % w)
        for c in ids:
            if has("Not now"): tap("Not now"); time.sleep(.7)
        shot("three-denied")
    case("three", three)
    def alert():
        for i in range(2):
            reset_cards(); card("al", "<p>alert card</p><script>setTimeout(function(){alert('Hello from the card')},1500)</script>"); m = show(["al"]); time.sleep(4); shot("alert-%d-1" % i); f = focus()
            time.sleep(20); shot("alert-%d-2" % i); note("a card that calls alert(), try %d" % i, "STOPPED" if since(m, "stopped responding") else "stays", "%s ; %s" % (f[-60:], broady(m)))
            stop(); m = start(); time.sleep(3); note("the same card at the next start", "KEPT OFF" if since(m, "stopped responding before") else "shown", broady(m, 6))
    case("alert", alert)
    def misc():
        for cid, body in dict(reload="<p>reload</p><script>setTimeout(function(){location.reload()},50)</script>",
                              hog="<p>hog</p><script>var a=[];setInterval(function(){for(var i=0;i<20;i++)a.push(new Array(1e6).fill(i+Math.random()))},50)</script>",
                              thrower="<p>throws</p><script>setInterval(function(){throw new Error('x')},300)</script>",
                              focus="<input id=i autofocus><script>document.getElementById('i').focus()</script>",
                              raf="<div id=d>0</div><script>var n=0;(function f(){document.getElementById('d').textContent=n++;requestAnimationFrame(f)})()</script>").items():
            reset_cards(); card(cid, body); m = show([cid]); time.sleep(3); p = pid(); t = ticks(p); shot("card-%s-1" % cid); time.sleep(22); cpu = (ticks(p) - t) / 25.0 if pid() == p else -1; shot("card-%s-2" % cid)
            note("card " + cid, "seen", "same process %s; Broady ticks/s %.1f; web views made %d let go %d; keyboard %s; %s" % (pid() == p, cpu, len(since(m, "web view made")), len(since(m, "web view let go")), "mInputShown=true" in sh("dumpsys input_method"), broady(m, 7)))
    case("misc", misc)
    def bridge():
        reset_cards(); card("br", "<pre id=o></pre><script>var o='';function r(n,f){try{o+=n+' '+f()+'\\n'}catch(e){o+=n+' threw '+e+'\\n'}document.getElementById('o').textContent=o}r('bri0',function(){return broady.getBrightness()});r('vol0',function(){return broady.getVolume()});r('b(undef)',function(){return broady.setBrightness(undefined)});r('v(undef)',function(){return broady.setVolume(undefined)});r('v(text)',function(){return broady.setVolume('loud')});setTimeout(function(){r('bri1',function(){return broady.getBrightness()});r('vol1',function(){return broady.getVolume()});console.log('RESULT '+o)},1500)</script>", perms=["volume", "brightness"])
        for i in range(2):
            sh("settings put system screen_brightness 200; cmd media_session volume --stream 3 --set 10"); m = show(["br"]); time.sleep(4); shot("bridge-%d" % i)
            note("setBrightness and setVolume without a number, try %d" % i, "seen", "brightness %s ; %s" % (sh("settings get system screen_brightness"), sh("cmd media_session volume --stream 3 --get")[-60:])); stop()
        sh("settings put system screen_brightness 200")
    case("bridge", bridge)

def job_cards2():
    ui()
    def many():
        reset_cards(); ids = ["m%d" % i for i in range(8)]
        for c in ids: card(c, "<style>body{background:#22252b;color:#fff}</style><p>%s</p><script>setInterval(function(){},1000)</script>" % c)
        m = show(ids); time.sleep(4); shot("many-8"); note("eight cards", "seen", "made %d, PSS Broady %d KB" % (len(since(m, "web view made")), pss()))
        note("web processes", "", sh("ps -A -o RSS,NAME | grep -i sandboxed"))
    case("many", many)
    def edits():
        reset_cards(); card("ed", "<p>v0</p>"); show(["ed"]); time.sleep(3)
        for r in range(2):
            m = mark(); p = pid()
            for i in range(20): push(FILES + "/cards/ed/index.html", "<html><body><p>r%d v%d</p></body></html>" % (r, i))
            time.sleep(4); note("20 saves in a row, round %d" % r, "seen", "Homes built %d, prompt %s, same process %s" % (len(since(m, "Home built")), has("Allow this card?"), pid() == p))
            tap("Allow"); time.sleep(2); shot("edits-%d" % r)
        push(FILES + "/cards/ed/index.html", "<html><body><div><p>broken</p></body></html>"); time.sleep(3); shot("edit-broken"); note("broken edit", "seen", broady(mark() - 1, 3))
        push(FILES + "/cards/ed/index.html", "<html><body><p>changed again</p></body></html>"); time.sleep(3); tap("Not now"); time.sleep(1); shot("edit-refused"); note("approved, changed, refused", "note %s" % has("not allowed", sub=True))
        m = mark(); sh("rm -rf %s/cards/ed" % FILES); time.sleep(3); shot("edit-removed"); note("folder removed while shown", "seen", broady(m)); note("private copy left after the folder is gone", "", sh("du -s %s/files/card-snapshots/*" % DATA))
    case("edits", edits)
    def crashers():
        for name, make in (("nested card.json", "awk 'BEGIN{for(i=0;i<100000;i++)printf \"[\"}' > {d}/card.json"), ("index.html of 120 MB", "(echo '<html><body>'; yes '<p>text text text text text text</p>' | head -c 120000000; echo '</body></html>') > {d}/index.html")):
            reset_cards(); sh("rm -f %s/shared_prefs/cards.xml" % DATA); card("big", "<p>x</p>"); sh(make.replace("{d}", FILES + "/cards/big")); push(FILES + "/layout.json", layout(["big"]))
            for i in range(4):
                m = mark(); sh("am start -n " + ACT); time.sleep(14); shot("crash-%s-%d" % (name.split()[0], i)); c = since(m, r"FATAL EXCEPTION|StackOverflowError|OutOfMemoryError|recovery mode on|crash marked|Home drawn|ANR in")
                note("%s, start %d" % (name, i), "CRASH" if any("FATAL" in x for x in c) else "up", " // ".join(x[33:150] for x in c[:7])); 
                if any("Home drawn" in x for x in c): break
    case("crashers", crashers)
    def slow():
        reset_cards(); srv = subprocess.Popen(["sudo", "python3", "-c", "import socket,time\ns=socket.socket();s.setsockopt(1,2,1);s.bind(('0.0.0.0',443));s.listen(50);k=[]\nwhile 1:k.append(s.accept())"])
        card("sl", "<p>slow</p><script src=\"https://10.0.2.2/never.js\"></script><p>after</p>", internet=["10.0.2.2"]); m = show(["sl"]); time.sleep(35); shot("slow"); note("a page whose script never arrives", "stays" if not since(m, "stopped responding") else "STOPPED", broady(m)); subprocess.run(["sudo", "pkill", "-f", "bind"]); srv.kill()
    case("slow", slow)
    def block():
        reset_cards(); card("huge", "<p>huge</p>"); note("space", "", sh("df -h /data | tail -1")); sh("dd if=/dev/urandom of=%s/cards/huge/v.bin bs=1048576 count=600" % FILES, 200); push(FILES + "/layout.json", layout(["huge"])); start(s=90); time.sleep(2)
        if asks(): tap("Allow"); time.sleep(2)
        tap("Settings"); time.sleep(1); vs = views(); big, normal = find("Large", vs, True) or find("Text size, Large", vs), find("Normal", vs, True); home = find("Home", vs); sett = find("Settings", vs); note("points", "", (big, normal, home, sett)); tapxy(home); time.sleep(12)
        for i in range(3):
            m = mark(); sh("echo %d > %s/cards/huge/t.txt; sleep 0.9; input tap %d %d; sleep 0.5; input tap %d %d" % ((i, FILES) + sett + (big if i % 2 == 0 else normal))); time.sleep(25); shot("block-%d" % i)
            note("a 600 MB card is being checked and the text size is changed, try %d" % i, "seen", " // ".join(x[18:140] for x in since(m, r"Skipped \d+ frames|ANR in|Home built|Slow|Davey")[:8]))
            if has("Wait"): tap("Wait")
            tapxy(home); time.sleep(8); 
            if asks(): tap("Allow"); time.sleep(1)
        reset_cards()
    case("block", block)

def job_cost():
    """Release build: what custom cards cost, with three runs of each."""
    def cold(tag, n=3):
        r = []
        for i in range(n):
            stop(); time.sleep(1); sh("sync; echo 3 > /proc/sys/vm/drop_caches"); m = mark(); sh("am start -W -n " + ACT, 180); l = wait(m, "Fully drawn " + PKG, 90); g = re.search(r"\+(?:(\d+)s)?(\d+)ms", l or ""); r.append(int(g.group(1) or 0) * 1000 + int(g.group(2)) if g else -1); time.sleep(2)
        note("cold start " + tag, r, "ms to Fully drawn")
    def mem():
        ui(); reset_cards()
        for i in range(3):
            stop(); start(); time.sleep(20); a = pss(); sh("am start -a android.settings.SETTINGS"); time.sleep(8); b = pss(); note("memory with no custom card, run %d" % i, "home %d hidden %d KB" % (a, b))
        card("clock", ""); 
        for f in ("card.json", "index.html", "style.css", "app.js"): push(FILES + "/cards/clock/" + f, open(ROOT + "/examples/cards/clock/" + f).read())
        show(["clock"]); time.sleep(3)
        for i in range(3):
            stop(); start(); time.sleep(20); a = pss(); p = pid(); t = ticks(p); time.sleep(20); cpu = ticks(p) - t; rend = sh("ps -A -o RSS,NAME | grep -i sandboxed"); sh("am start -a android.settings.SETTINGS"); time.sleep(8); b = pss(); time.sleep(30); c = pss()
            note("memory with the clock card, run %d" % i, "home %d hidden %d hidden 40 s later %d KB" % (a, b, c), "ticks in 20 s %d; renderer on Home %s; hidden %s" % (cpu, rend, sh("ps -A -o RSS,NAME | grep -i sandboxed")))
    case("mem", mem)
    def starts():
        reset_cards(); push(FILES + "/layout.json", layout([])); cold("no custom card"); reset_cards(); card("v", "<p>v</p>"); show(["v"]); cold("small card")
        for mb in (100, 400):
            sh("dd if=/dev/urandom of=%s/cards/v/v.bin bs=1048576 count=%d" % (FILES, mb), 200); stop(); start(s=90); time.sleep(2)
            if asks(): tap("Allow"); time.sleep(1)
            cold("card of %d MB" % mb)
        reset_cards()
    case("starts", starts)
    def energy():
        sim(); ui(); prefs("arcade", **SAVED); start(); p = pid()
        def three(tag):
            r = []
            for _ in range(3): t = ticks(p); f = frames(15); r.append((f, ticks(p) - t))
            note("at rest: " + tag, r, "(frames, ticks) in about 15 s")
        three("Home"); goto("arcade"); three("list of games")
        for g in NAMES: goto(g); three(g); tap("All games"); time.sleep(.5)
        goto("tubes"); sim_on(); time.sleep(3); three("tubes with a route and music on"); sh("input tap 20 700"); sh("am force-stop " + SIM); time.sleep(2); p2 = pid(); goto("home"); note("process", p == p2)
        r = []
        for i in range(3):
            a = pss()
            for k in range(12): tapxy(arc); time.sleep(.35); tapxy(card1[k % 3]); time.sleep(.35); tapxy(hom); time.sleep(.3)
            r.append((a, pss()))
        note("36 games opened and left, PSS before and after each 12", r)
    ui(); start(); hom = find("Home"); arc = find("Arcade"); goto("arcade"); vs = views(); card1 = [find(n, vs, True) for n in NAMES.values()]; goto("home")
    case("energy", energy)

def job_arcade():
    sim(); full = "1" * 50; board = SAVED["match3__kept"]
    bad = dict(match3=["", "x", "10x7,1240,", board[:-1], board + "0", board.replace("1240", "9999999999"), "10x7,-5," + board[10:], "8x7,1240,03234413343232422141204443322001304004002203022310103440", "10x7,1240," + "0" * 70],
               breakout=["", "1,3,0," + "0" * 50, "10,0,0," + full, "10,4,0," + full, "999999999,1,9999," + full, "0,3,0," + full, "10,1,0"],
               tubes=["", "9,", "9,0000111122223333........", "9,000011110000222.3.......", "999999999,13222000333.111.2...0...", "9,1322200033.3111.2...0..."])
    def damaged(g):
        for i, k in enumerate(bad[g]):
            ui(); d = dict(SAVED); d[g + "__kept"] = k; prefs("arcade", **d); start(); p = pid(); goto("arcade"); 
            if i == 0: shot("bad-%s-list" % g)
            tap(NAMES[g], sub=True); time.sleep(1); shot("bad-%s-%d" % (g, i)); note("damaged save %s %d" % (g, i), "ok" if pid() == p else "LOOK", k[:40])
    for g in NAMES: case("damaged " + g, damaged, g)
    def saved(): return sh("cat %s/shared_prefs/arcade.xml" % DATA)
    def lost():
        for i in range(3):
            ui(); prefs("arcade", tubes__record=4, breakout__record=10, breakout__kept="230,2,0,11111111111110110111110000101110000001100000000100", breakout__value=230, match3__kept=board, match3__value=1240, match3__record=1240); start(); goto("match3")
            b = field("match3"); tapfield("match3", .45, .5, b); time.sleep(.3); tapfield("match3", .55, .5, b); time.sleep(2.5); shot("lost-%d-before" % i); scr = [v["text"] for v in views() if re.match(r"^[\d,]+$|^Best", v["text"])]
            sh("kill -9 " + pid()); time.sleep(3); x = saved(); note("Broady killed in a game, try %d" % i, "seen", "on screen %s; on disk %s" % (scr, re.findall(r'match3\.(\w+)"[^>]*?(?:value="(\d+)"|>([^<]{0,14}))', x)))
    case("lost", lost)
    def leave():
        for how in ("KEYCODE_HOME", "KEYCODE_BACK", "KEYCODE_APP_SWITCH", "KEYCODE_POWER"):
            for g in NAMES:
                ui(); prefs("arcade", **SAVED); start(); goto(g); b = field(g)
                if g == "match3": x = lambda f: int(b[0]+(b[2]-b[0])*f); y = (b[1]+b[3])//2; act = "input tap %d %d; input tap %d %d" % (x(.45), y, x(.55), y)
                elif g == "breakout": act = "input tap %d %d" % ((b[0]+b[2])//2, b[3]-60)
                else: act = "input tap %d %d; input tap %d %d" % (b[0]+(b[2]-b[0])*9//100, (b[1]+b[3])//2, b[0]+(b[2]-b[0])*75//100, (b[1]+b[3])//2)
                m = mark(); sh(act + "; input keyevent " + how); time.sleep(2); k = re.findall(r'%s\.(?:kept">([^<]*)|value" value="(\d+))' % g, saved())
                if how != "KEYCODE_HOME": key("KEYCODE_WAKEUP"); sh("wm dismiss-keyguard")
                sh("am start -n " + ACT); time.sleep(2); shot("leave-%s-%s" % (how[8:].lower(), g)); note("leave %s in motion by %s" % (g, how), "seen", "kept %s ; %s" % (str(k)[:120], broady(m, 5)))
    case("leave", leave)
    def shade():
        for i in range(2):
            ui(); prefs("arcade", **SAVED); start(); goto("breakout"); b = field("breakout"); sh("input tap %d %d; cmd statusbar expand-notifications" % ((b[0]+b[2])//2, b[3]-60)); time.sleep(1.5); shot("shade-%d-1" % i); f = frames(4); shot("shade-%d-2" % i); sh("cmd statusbar collapse; sleep 0.15; screencap -p /sdcard/s.png"); run("adb", "pull", "/sdcard/s.png", OUT + "/shade-%d-3.png" % i); note("ball flying under the notification shade %d" % i, "frames in 4 s %d" % f)
    case("shade", shade)
    def quick():
        ui(); prefs("arcade", **SAVED); start(); goto("arcade"); at = [find(n, sub=True) for n in NAMES.values()]
        for i, a in enumerate(at):
            m = mark(); sh("input tap %d %d & input tap %d %d; wait" % (a + a)); time.sleep(1.2); shot("doubletap-%d" % i); note("double tap on a game %d" % i, "seen", broady(m, 5)); tap("All games"); time.sleep(.7)
    case("quick", quick)

def job_again():
    """Second tries, and the cases whose first script was wrong."""
    ui()
    def flash():
        reset_cards(); card("dark", "<style>body{background:#101418;color:#ddd;margin:0;height:100vh}</style><p>Dark card</p>"); ui(theme="dark"); show(["dark"]); time.sleep(4); note("dark card at rest", "seen", pixel(shot("dark-rest"), 200, 290))
        for i in range(3):
            tap("Settings"); time.sleep(1); at = find("Home")
            rec = subprocess.Popen(["adb", "shell", "screenrecord", "--time-limit", "6", "--bit-rate", "8000000", "/sdcard/r.mp4"]); time.sleep(1.5); tapxy(at); rec.wait(); time.sleep(1)
            v = os.path.join(OUT, "flash-%d.mp4" % i); run("adb", "pull", "/sdcard/r.mp4", v); d = os.path.join(OUT, "flash-%d" % i); os.makedirs(d, exist_ok=True)
            run("ffmpeg", "-i", v, "-vsync", "0", d + "/f%03d.png")
            at_s = run("ffprobe", "-v", "error", "-select_streams", "v", "-show_entries", "frame=pkt_pts_time,best_effort_timestamp_time", "-of", "csv=p=0", v).split()
            br = [pixel(d + "/" + f, 200, 290).split(" ")[-1] for f in sorted(os.listdir(d))]; note("return to a dark card, try %d" % i, "seen", list(zip([a.strip(",").split(",")[-1] for a in at_s], br)))
    case("flash", flash)
    def saved(): return sh("cat %s/shared_prefs/arcade.xml" % DATA)
    def ended():
        ui(); d = dict(SAVED); d["tubes__kept"] = "9,0000111122223...333....."; d["breakout__kept"] = "990,1,0," + "1" * 50; prefs("arcade", **d); start(); goto("tubes"); shot("nearly-solved"); b = field("tubes")
        tapfield("tubes", .585, .5, b); time.sleep(.4); tapfield("tubes", .75, .5, b); time.sleep(1.5); shot("solved"); note("frames once solved", frames(5)); sh("am start -a android.settings.SETTINGS"); time.sleep(3); note("kept after solving", "", re.findall(r'tubes[^/]*', saved())); start(s=5); time.sleep(1); shot("solved-after-return"); tap("Arcade"); time.sleep(1); shot("list-after-solved")
        if not has(NAMES["breakout"], sub=True): tap("All games"); time.sleep(1)
        tap(NAMES["breakout"], sub=True); time.sleep(1); b = field("breakout")
        for k in range(12):
            tapfield("breakout", .08, .93, b); time.sleep(3)
            if any("over" in v["text"].lower() for v in views()): break
        shot("breakout-over"); note("frames once over", frames(5)); sh("am start -a android.settings.SETTINGS"); time.sleep(3); note("kept after the end", "", re.findall(r'breakout[^/]*', saved())); start(s=5); time.sleep(1); shot("over-after-return")
    case("ended", ended)
    reset_cards()
    def plain():
        for i in range(2):
            reset_cards(); card("plain", "<p>Plain card</p>"); ui(theme="dark"); show(["plain"]); time.sleep(4); note("no background at night, try %d" % i, "seen", pixel(shot("plain-%d" % i), 200, 280))
    case("plain", plain)
    def prompts():
        for i in range(2):
            reset_cards(); ids = ["ca", "cb", "cc"]
            for c in ids: card(c, "<p>%s</p>" % c, perms=["speed"], title="Card " + c)
            ui(); show(ids, allow=False); n = 0
            while has("Not now") and n < 6: tap("Not now"); n += 1; time.sleep(.7)
            shot("three-%d" % i); note("three unapproved cards, try %d" % i, "%d prompts one after another" % n)
            reset_cards(); card("one", "<p>one</p>"); push(FILES + "/layout.json", layout(["one"])); ui(); prefs("firstrun", done=False, had=0); start(); time.sleep(2); shot("firstrun-%d" % i); note("approval over the first-run card, try %d" % i, "BOTH" if has("Allow this card?") else "one"); stop(); prefs("firstrun", done=True, had=0)
    case("prompts", prompts)
    def slow():
        srv = subprocess.Popen(["sudo", "python3", "-c", "import socket\ns=socket.socket();s.setsockopt(1,2,1);s.bind(('0.0.0.0',443));s.listen(50);k=[]\nwhile 1:\n c=s.accept();k.append(c);print('GOT',len(k),flush=True)"], stdout=open(OUT + "/server.txt", "w"), stderr=subprocess.STDOUT); time.sleep(2)
        for i in range(2):
            reset_cards(); card("sl", "<p>slow</p><script src=\"https://10.0.2.2/never.js\"></script><p>after</p>", internet=["10.0.2.2"]); ui(); m = show(["sl"]); time.sleep(35); shot("slow-%d" % i)
            note("script that never arrives, try %d" % i, "STOPPED" if since(m, "stopped responding") else "stays", "server: %s ; %s" % (open(OUT + "/server.txt").read()[-200:], since(m, r"chromium|Broady  : card")[-6:]))
        subprocess.run(["sudo", "kill", str(srv.pid)])
    case("slow", slow)
    def nested():
        for i in range(2):
            reset_cards(); sh("pm clear " + PKG); grants(); ui(); prefs("firstrun", done=True, had=0); push(FILES + "/layout.json", "[" * 16000); m = mark(); sh("am start -n " + ACT); time.sleep(8); c = since(m, r"FATAL EXCEPTION|StackOverflowError|Home drawn|recovery mode on")
            note("layout.json of 16,000 brackets, try %d" % i, "CRASH" if any("FATAL" in x for x in c) else "up", [x[33:140] for x in c[:4]])
        reset_cards(); sh("pm clear " + PKG); grants(); ui(); prefs("firstrun", done=True, had=0)
    case("nested", nested)
    def storage():
        push(FILES + "/layout.json", layout([], extra=[{"id": "clock", "x": 400, "y": 200, "w": 400, "h": 260}])); ui(); start(); time.sleep(1); shot("storage-start")
        for i in range(2):
            m = mark(); p = pid(); note("unmount", "", sh("sm unmount emulated")); time.sleep(4); note("volumes", "", sh("sm list-volumes")); q = pid(); sh("am start -n " + ACT); time.sleep(3); shot("storage-%d-1-gone" % i); note("storage gone, try %d" % i, "same process %s %s" % (q == p, pid() == p), broady(m))
            m = mark(); tap("Settings"); time.sleep(1); tap("Dark"); time.sleep(2); tap("Home"); time.sleep(2); shot("storage-%d-2-gone-dark" % i); note("theme changed while gone", "seen", broady(m))
            m = mark(); note("mount", "", sh("sm mount emulated")); time.sleep(10); note("volumes", "", sh("sm list-volumes")); shot("storage-%d-3-back" % i); note("storage back", "seen", broady(m))
            m = mark(); tap("Settings"); time.sleep(1); tap("Light"); time.sleep(2); tap("Home"); time.sleep(2); shot("storage-%d-4-back-light" % i); note("theme changed after", "seen", broady(m))
    case("storage", storage)

def job_home():
    """Broady is the home app here, so the HOME key comes to it."""
    sim()
    for a in set(re.findall(r"packageName=(\S+)", sh("cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME"))):
        if a not in (PKG, "com.android.settings"): sh("pm disable-user --user 0 " + a)
    note("home app", "", sh("cmd package set-home-activity " + ACT)); ui(); prefs("arcade", **SAVED); start()
    def dialog(d):
        for i in range(2):
            sh("am start -n " + ACT); time.sleep(1); goto(d); shot("home-%s-%d-before" % (d, i)); w = windows(); p = pid(); key("KEYCODE_HOME"); time.sleep(2); w2 = windows(); shot("home-%s-%d-after" % (d, i))
            note("HOME with %s up, try %d" % (d, i), "STAYS" if w2 > 1 else "closed", "windows of Broady %d then %d, same process %s, %s" % (w, w2, pid() == p, focus()[-60:]))
            if w2 > 1: key("KEYCODE_BACK"); time.sleep(1)
    def windows(): return len(set(re.findall(r"Window\{(\S+) u0 %s/%s\.HomeActivity" % (PKG, PKG), sh("dumpsys window windows"))))
    for d in ("volume", "brightness", "manage", "language", "picker", "appmenu"): case("home " + d, dialog, d)
    def screens():
        for s in ("settings", "permissions", "layout", "apps", "arcade", "match3"):
            goto(s); m = mark(); key("KEYCODE_HOME"); time.sleep(1.5); shot("homekey-" + s); note("HOME from " + s, "seen", broady(m, 4)); sh("am start -n " + ACT); time.sleep(.5)
    case("screens", screens)
    def approval():
        for i in range(2):
            reset_cards(); card("one", "<p>one</p>"); ui(); show(["one"], allow=False); asks(); up = has("Allow this card?"); key("KEYCODE_HOME"); time.sleep(2); shot("home-approval-%d" % i); note("HOME with the approval up, try %d" % i, "STAYS" if has("Allow this card?") else "closed", "up before %s" % up)
        reset_cards()
    case("approval", approval)
    def rapid():
        ui(); start()
        for i in range(3):
            m = mark(); p = pid(); sh("for i in 1 2 3 4 5 6 7 8 9 10; do input keyevent KEYCODE_HOME; input keyevent KEYCODE_BACK; input keyevent KEYCODE_APP_SWITCH; input keyevent KEYCODE_HOME; done", 100); time.sleep(3); shot("home-rapid-%d" % i)
            note("rapid HOME, back and recents as home app, try %d" % i, "ok" if pid() == p and PKG in focus() else "LOOK", "built %d %s" % (len(since(m, "Home built")), focus()[-60:]))
    case("rapid", rapid)
    def finish():
        sh("settings put global always_finish_activities 1; stop; sleep 3; setprop sys.boot_completed 0; start", 60)
        for _ in range(100):
            if sh("getprop sys.boot_completed") == "1": break
            time.sleep(2)
        time.sleep(10); sh("wm dismiss-keyguard"); ui(); prefs("arcade", **SAVED); start()
        for s in ("settings", "match3", "tubes"):
            goto(s); m = mark(); sh("am start -a android.settings.SETTINGS"); time.sleep(3); sh("am start -n " + ACT); time.sleep(4); shot("finished-" + s); note("activity thrown away while hidden, from " + s, "destroyed" if since(m, "Home built") else "NOT DESTROYED", broady(m, 6))
        sh("settings put global always_finish_activities 0")
    case("finish", finish)

def fresh_card(ids):
    """Put cards on Home, allow each and make sure its web view was made: a cost without its card is worth nothing."""
    push(FILES + "/layout.json", layout(ids)); stop(); m = start(s=90); end = time.time() + 90
    while len(since(m, "web view made")) < len(ids) and time.time() < end:
        if asks(): tap("Allow")
        time.sleep(1)
    time.sleep(16); ok = len(since(m, "web view made")) >= len(ids); note("cards on Home", "yes" if ok else "NO", ids); shot("cost-" + ids[0])
    return ok
def clean():
    sh("pm clear " + PKG); grants(); reset_cards(); sh("am start -W -n " + ACT); time.sleep(5); ui(); prefs("firstrun", done=True, had=0); push(FILES + "/layout.json", layout([]))
def example_clock():
    for f in ("card.json", "index.html", "style.css", "app.js"): push(FILES + "/cards/clock/" + f, open(ROOT + "/examples/cards/clock/" + f).read())

def job_cost2():
    """Release build: memory and processor time with and without the clock example card."""
    def one(tag, i):
        stop(); m = start(); time.sleep(20); a = pss(); p = pid(); t = ticks(p); r = [x.split() for x in sh("ps -A -o PID,RSS,NAME | grep sandboxed").splitlines() if x]; rt = [ticks(x[0]) for x in r]; time.sleep(20)
        cpu = ticks(p) - t; rcpu = [ticks(x[0]) - y for x, y in zip(r, rt)]
        sh("am start -a android.settings.SETTINGS"); time.sleep(8); b = pss(); time.sleep(30); c = pss()
        note("%s, run %d" % (tag, i), "Home %d, hidden %d, hidden 40 s later %d KB PSS" % (a, b, c), "web views made %d; ticks in 20 s: Broady %d renderer %s; renderer RSS on Home %s, hidden %s" % (len(since(m, "web view made")), cpu, rcpu, [x[1] for x in r], sh("ps -A -o RSS,NAME | grep sandboxed")))
    def body():
        clean()
        for i in range(3): one("no custom card", i)
        example_clock()
        if fresh_card(["clock"]):
            for i in range(3): one("clock card", i)
    case("mem", body)

def job_cost3():
    """Release build: cold start with a card of 0, 100 and 400 MB. The card finishes loading before each stop."""
    def cold(tag):
        r = []; w = 0
        for i in range(4):
            stop(); time.sleep(1); sh("sync; echo 3 > /proc/sys/vm/drop_caches"); m = mark(); sh("am start -W -n " + ACT, 180); l = wait(m, "Fully drawn " + PKG, 90); g = re.search(r"\+(?:(\d+)s)?(\d+)ms", l or "")
            r.append(int(g.group(1) or 0) * 1000 + int(g.group(2)) if g else -1); time.sleep(17); w += len(since(m, "web view made"))
        note("cold start " + tag, r, "ms to Fully drawn, web views made in the 4 starts: %d, recovery mode: %s" % (w, bool(since(0, "recovery mode on"))))
    def body():
        clean(); cold("no custom card"); card("v", "<p>v</p>")
        if fresh_card(["v"]): cold("small card")
        for mb in (100, 400):
            stop(); sh("dd if=/dev/urandom of=%s/cards/v/v.bin bs=1048576 count=%d" % (FILES, mb), 200)
            if fresh_card(["v"]): cold("card of %d MB" % mb)
    case("starts", body)

def job_third():
    """What the settings race spoiled: Broady is the home app and Advanced is on."""
    for a in set(re.findall(r"packageName=(\S+)", sh("cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME"))):
        if a not in (PKG, "com.android.settings"): sh("pm disable-user --user 0 " + a)
    note("home app", "", sh("cmd package set-home-activity " + ACT)); ui(); prefs("arcade", **SAVED); start()
    def screens():
        for i in range(2):
            for s in ("settings", "permissions", "layout", "apps", "arcade", "match3", "breakout", "tubes"):
                goto(s); shot("home3-%s-%d-before" % (s, i)); key("KEYCODE_HOME"); time.sleep(1.5); shot("home3-%s-%d-after" % (s, i)); note("HOME from %s, try %d" % (s, i), "on Home" if has("Shortcuts") else "LOOK")
    case("screens", screens)
    def approval():
        for i in range(3):
            reset_cards(); card("one", "<p>one</p>"); ui(); show(["one"], allow=False); time.sleep(2); asks(); up = has("Allow this card?"); key("KEYCODE_HOME"); time.sleep(2); shot("approval3-%d" % i); note("HOME with the approval up, try %d" % i, "INVALID" if not up else "STAYS" if has("Allow this card?") else "closed")
        reset_cards()
    case("approval", approval)
    def menu():
        ui(); start()
        for i in range(2):
            tap("All Apps"); time.sleep(1.5); x, y = find("Calendar"); sh("input swipe %d %d %d %d 1200" % (x, y - 50, x, y - 50)); time.sleep(1); shot("menu3-%d-before" % i); f = focus(); vs = [v["text"] for v in views() if v["text"]][:12]; key("KEYCODE_HOME"); time.sleep(2); shot("menu3-%d-after" % i); note("HOME with an app's menu up, try %d" % i, "seen", "before: %s; after: %s" % (vs, [v["text"] for v in views() if v["text"]][:6])); key("KEYCODE_BACK")
    case("menu", menu)
    def storage():  # the view dump lies on the shared storage, so every point is taken before it goes
        push(FILES + "/layout.json", layout([], extra=[{"id": "clock", "x": 400, "y": 200, "w": 400, "h": 300}])); ui(); start(); time.sleep(1); home, sett = find("Home"), find("Settings"); tapxy(sett); time.sleep(1.5); vs = views(); dark, light = find("Dark", vs), find("Light", vs); tapxy(home); time.sleep(1); shot("storage3-start")
        for i in range(2):
            m = mark(); p = pid(); sh("sm unmount emulated"); time.sleep(4); note("volumes", "", sh("sm list-volumes")); note("storage gone, try %d" % i, "same process %s" % (pid() == p), broady(m))
            m = mark(); tapxy(sett); time.sleep(1.5); tapxy(dark); time.sleep(2.5); tapxy(home); time.sleep(2); shot("storage3-%d-1-gone-dark" % i); note("theme changed while gone", "same process %s" % (pid() == p), broady(m))
            m = mark(); sh("sm mount emulated"); time.sleep(12); note("volumes", "", sh("sm list-volumes")); shot("storage3-%d-2-back" % i); note("storage back for 12 s", "same process %s" % (pid() == p), broady(m))
            m = mark(); sh("am start -a android.settings.SETTINGS"); time.sleep(3); sh("am start -n " + ACT); time.sleep(3); shot("storage3-%d-3-back-returned" % i); note("Broady left and opened again", "same process %s" % (pid() == p), broady(m))
            stop(); start(); time.sleep(1); shot("storage3-%d-4-restarted" % i); tapxy(sett); time.sleep(1.5); tapxy(light); time.sleep(2); tapxy(home); time.sleep(1)
        sh("rm -f %s/layout.json" % FILES)
    case("storage", storage)
    def over():
        for i in range(2):
            ui(); d = dict(SAVED); d["breakout__kept"] = "1300,1,0," + "1" * 50; d["breakout__value"] = 1300; prefs("arcade", **d); start(); goto("breakout"); b = field("breakout"); tapfield("breakout", .08, .93, b); f = -1
            for k in range(12):
                time.sleep(1); shot("over3-%d" % i)
                if any("Tap for a new game" in v["text"] for v in views()): f = frames(5); break
            note("last ball lost, try %d" % i, "frames in 5 s after it: %d" % f, [v["text"] for v in views() if v["text"]]); goto("arcade"); time.sleep(.5); note("saved", "", re.findall(r'breakout[^/]*', sh("cat %s/shared_prefs/arcade.xml" % DATA)))
    case("over", over)

def job_boot():
    """The time between the boot and the unlock: keys, sizes, night and language before it."""
    sim(); note("fbe", sh("getprop ro.crypto.type"))
    def up():
        time.sleep(8)
        for _ in range(150):
            if sh("getprop sys.boot_completed") == "1": break
            time.sleep(2)
        run("adb", "root"); time.sleep(2); run("adb", "wait-for-device"); sh("wm size 1280x720; wm density 160")
    if sh("getprop ro.crypto.type") != "file": sh("sm set-emulate-fbe true"); time.sleep(10); up()
    ui(theme="auto", lang=""); push(FILES + "/layout.json", layout([], extra=[{"id": "clock", "x": 400, "y": 200, "w": 400, "h": 220}])); start(); time.sleep(3)
    for a in re.findall(r"packageName=(\S+)", sh("cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME")):
        if a not in (PKG, "com.android.settings"): sh("pm disable-user --user 0 " + a)
    sh("cmd package set-home-activity " + ACT); sh("locksettings set-pin 1357")
    for i in range(3):
        time.sleep(12); run("adb", "reboot"); up(); m = 0; st = sh("am get-started-user-state 0"); m = mark(); time.sleep(3); shot("lock-%d-0" % i)
        sh("cmd uimode night %s; wm size 1024x600" % ("yes" if i % 2 == 0 else "no")); sh("am start -n " + ACT)
        sh("for k in 1 2 3 4 5 6; do input keyevent KEYCODE_HOME; input keyevent KEYCODE_BACK; input keyevent KEYCODE_APP_SWITCH; done", 60); sh("input tap 100 40"); time.sleep(1); shot("lock-%d-1" % i)
        sh("am send-trim-memory %s RUNNING_CRITICAL" % PKG); p = pid(); note("before the unlock %d" % i, st, "pid %s focus %s" % (p, focus()[-70:]))
        sh("wm size 1280x720"); key("KEYCODE_WAKEUP"); sh("wm dismiss-keyguard"); time.sleep(2); sh("input text 1357; input keyevent KEYCODE_ENTER; input keyevent KEYCODE_HOME; input keyevent KEYCODE_BACK; input keyevent KEYCODE_HOME"); time.sleep(10); shot("lock-%d-2" % i)
        note("after the unlock %d" % i, sh("am get-started-user-state 0"), "same process %s focus %s ; %s ; crash %s" % (pid() == p, focus()[-60:], broady(m), crashes(m)[:3])); sh("cmd uimode night no")

if __name__ == "__main__":
    job = sys.argv[1]; t = time.time(); setup()
    try: globals()["job_" + job]()
    except Exception: note(job, "JOB-ERROR", traceback.format_exc()[-800:])
    strict = {}
    p = None
    for l in since(0, r"StrictMode: \tat io\.github\.eatheun"): k = l.split("at ", 1)[1]; strict[k] = strict.get(k, 0) + 1
    note("StrictMode frames of Broady", len(strict), sorted(strict.items(), key=lambda x: -x[1])[:25]); note("crashes in the whole run", "", crashes(0)[:12]); note("minutes", "%.1f" % ((time.time() - t) / 60))
    pics = sorted(f for f in os.listdir(OUT) if f.endswith(".png")); os.makedirs(OUT + "/sheets", exist_ok=True)
    for i in range(0, len(pics), 9): run("montage", *["-label", "%f", "-geometry", "640x360+4+4", "-tile", "3x3"], *[OUT + "/" + f for f in pics[i:i+9]], OUT + "/sheets/%s-%02d.jpg" % (job, i // 9), timeout=200)
