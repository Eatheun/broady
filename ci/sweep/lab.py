"""lab.py frames|memory|taps : builds side by side on one emulator, with 300 more apps, in turn, each in a new process."""
import os, re, subprocess, sys, threading, time
sys.path.insert(0, "ci")
from tapbytext import nodes, dump
PKG = "io.github.eatheun.broady"; ACT = PKG + "/.HomeActivity"; OUT = "perf-out"; os.makedirs(OUT, exist_ok=True)
def sh(c, t=120): return subprocess.run(["adb", "shell", c], capture_output=True, timeout=t).stdout.decode("utf-8", "replace").replace("\r", "")
def adb(*a): return subprocess.run(["adb", *a], capture_output=True, timeout=240).stdout.decode("utf-8", "replace")
def touch(w): return sh("CLASSPATH=/data/local/tmp/sim.apk app_process /system/bin net.osmand.Touch " + w)
def shot(n): open("%s/%s.png" % (OUT, n), "wb").write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
def log(): return adb("logcat", "-d", "-s", "Broady:I", "ActivityTaskManager:I").replace("\r", "")
def until(f, n=120):
    for _ in range(n):
        if f(): return
        time.sleep(.25)
    raise SystemExit("timed out")
def setup():
    adb("wait-for-device"); until(lambda: sh("getprop sys.boot_completed").strip() == "1", 400)
    adb("root"); time.sleep(2); adb("wait-for-device")
    for c in ("wm size 1280x720", "wm density 160", "settings put system accelerometer_rotation 0", "settings put system user_rotation 0", "logcat -G 8M",
              "settings put global animator_duration_scale 1", "settings put global verifier_verify_adb_installs 0"): sh(c)
    adb("push", "ci/simapp/build/sim.apk", "/data/local/tmp/sim.apk"); print(adb("install", "-r", "sweep-apps/sweep.many.apk"))
def put(v):
    adb("uninstall", PKG); print("==", v, adb("install", "-r", "apks/%s.apk" % v).strip(), flush=True)
    sh("cmd package compile -m speed -f " + PKG); start()
    for n in nodes(dump()):
        if n["text"] == "Done": b = n["bounds"]; sh("input tap %d %d" % ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2))
    time.sleep(1)
AT = {}
def start():
    sh("am force-stop " + PKG); sh("logcat -c"); sh("am start -W -n " + ACT)
    until(lambda: "app list: read" in log() and "Home drawn" in log()); time.sleep(2)
def go(what):
    if what not in AT:
        v = min((n for n in nodes(dump()) if n["content-desc"] == what), key=lambda n: min(n["bounds"][:2])); b = v["bounds"]; AT[what] = ((b[0] + b[2]) // 2, (b[1] + b[3]) // 2)
    sh("input tap %d %d" % AT[what]); time.sleep(1)
def swipe(on=True): touch("d 0 %d 400 w 20 m 0 %d 400 150 u 0" % ((1000, 500) if on else (500, 1000)))
def frames():
    rows = []
    for r in sh("dumpsys gfxinfo %s framestats" % PKG).splitlines():
        c = r.split(",")
        if len(c) > 13 and c[0] == "0" and c[1].isdigit(): c = [int(x) for x in c[:14]]; rows.append(c)
    ms = lambda c, a, b: round((c[b] - c[a]) / 1e6, 1)
    late = sum(1 for c in rows if ms(c, 1, 13) > 16.7)
    w = max(rows, key=lambda c: c[13] - c[1]); m = max(rows, key=lambda c: c[13] - c[5])
    print("  each ms:", [ms(c, 5, 13) for c in rows], flush=True)
    return "late %d of %d, slowest %s ms; most work %s ms: input %s anim %s layout %s draw %s wait %s sync %s issue %s swap %s" % (late, len(rows), ms(w, 1, 13),
        ms(m, 5, 13), ms(m, 5, 6), ms(m, 6, 7), ms(m, 7, 8), ms(m, 8, 9), ms(m, 9, 10), ms(m, 10, 11), ms(m, 11, 12), ms(m, 12, 13))
def mem():
    sh("kill -10 $(pidof %s)" % PKG); time.sleep(2.5); t = sh("dumpsys meminfo " + PKG)
    g = lambda k: int(re.search(k + r":?\s+(\d+)", t).group(1)); return "PSS %d KB graphics %d views %d" % (g("TOTAL"), g("Graphics"), g("Views"))
def do_frames(n):
    vs = ["before", "after", "control"]
    for r in range(6):
        for v in vs[r % 3:] + vs[:r % 3]:
            put(v); start(); go("All Apps"); time.sleep(1.5)
            for k, what in enumerate(["first"] + ["new"] * 3 + ["back", "again"] * 5):
                sh("dumpsys gfxinfo %s reset" % PKG); swipe(what != "back"); time.sleep(.7); print("FRAMES", v, r, k, what, frames(), flush=True)
def do_memory(n):
    for r in range(n):
        for v in ("before", "after"):
            put(v); start(); print("MEM", v, r, "home first", mem(), flush=True)
            go("All Apps"); print("MEM", v, r, "page one ", mem(), flush=True)
            for _ in range(27): swipe(); time.sleep(.45)
            print("MEM", v, r, "all seen ", mem(), flush=True); go("Home"); print("MEM", v, r, "home after", mem(), flush=True)
            go("All Apps"); go("Home"); print("REOPEN", v, r, re.findall(r"All Apps drawn, ms: (\d+)", log()), flush=True)
            sh("am start -n com.android.settings/.Settings"); time.sleep(3); print("MEM", v, r, "hidden    ", mem(), flush=True); sh("am start -W -n " + ACT)
def do_taps(n):
    """A press that a new app list arrives in, and two fingers on two apps."""
    for v in ("before", "after"):
        put(v); start(); go("All Apps"); lost = hit = 0; wait = .7
        for r in range(24):
            sh("am start -W -n " + ACT); go("Home"); go("All Apps"); sh("logcat -c")
            sh("pm %s sweep.first" % ("disable-user" if r % 2 == 0 else "enable"))
            time.sleep(max(0, wait))
            touch("d 0 400 400 w 300 u 0"); time.sleep(1.5)
            t = adb("logcat", "-d", "-v", "epoch", "-s", "Broady:I", "ActivityTaskManager:I", "Touch:I"); at = lambda k: [float(x.split()[0]) for x in t.splitlines() if re.search(k, x) and x.split()[0][0].isdigit()]
            dn, up, ls = at("finger 0$"), at("finger 1$"), at("app list: read"); opened = len([x for x in at("START u0.*LAUNCHER") if dn and x > dn[-1]])
            under = bool(dn and up and any(dn[-1] < x < up[-1] + .03 for x in ls)); print("TAP", v, r, "opened", opened, "list came under the finger" if under else "list came at another time", [round(x - dn[-1], 3) for x in ls if x > dn[-1] - 1] if dn else "", flush=True)
            near = [x - dn[-1] for x in ls if x > dn[-1] - 1.2] if dn else []
            if near: wait += near[-1] - (.04 + (r + 1) % 6 * .05)
        for r in range(0):
            sh("am start -W -n " + ACT); go("Home"); go("All Apps"); sh("logcat -c")
            touch("d 0 400 400 d 1 800 400 w 60 u %d u %d" % ((0, 1) if r % 2 else (1, 0))); time.sleep(2); print("TWO", v, r, "opened", len(re.findall("START u0.*LAUNCHER", log())), flush=True)
def do_pics(n):
    for v in ("before", "after"):
        put(v); start()
        def fresh(): sh("am start -W -n " + ACT); go("Home"); go("All Apps")
        fresh(); touch("d 0 1000 357 m 0 600 357 60 u 0 w 60 d 0 700 287 w 40 u 0"); time.sleep(1); shot("slide-" + v)
        fresh(); touch("d 0 155 357 w 900 m 0 755 357 100 m 0 300 357 300 w 100 u 0"); time.sleep(1); shot("menu-" + v); sh("input keyevent 4"); time.sleep(.6)
        fresh(); touch("d 0 1100 357 m 0 400 357 500 m 0 700 357 60 u 0"); time.sleep(1); shot("fling-" + v)
        fresh(); go("All Apps"); sh("input keyevent 20 20 20"); sh("input keyevent 22 22 22 22 22 22"); time.sleep(1); shot("keys-" + v)
setup()
if sys.argv[1] == "taps": adb("install", "-r", "sweep-apps/sweep.first.apk")
{"frames": do_frames, "memory": do_memory, "taps": do_taps, "pics": do_pics}[sys.argv[1]](3)
c = adb("logcat", "-d", "-b", "crash"); print("CRASH" if PKG in c else "no crash", c[-1500:] if PKG in c else "")
