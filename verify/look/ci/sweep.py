#!/usr/bin/env python3
"""Throwaway: every screen of Broady over sizes, layouts, looks, text sizes and languages, with a picture and a dump of
the views of each. Use: sweep.py <size name>. Never merged."""
import json, os, re, struct, subprocess, sys, time, traceback
import xml.etree.ElementTree as ET

PKG, ACT, SIM = "io.github.eatheun.broady", "io.github.eatheun.broady/.HomeActivity", "net.osmand"
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = "/data/data/%s/shared_prefs" % PKG
FILES = "/sdcard/Android/data/%s/files" % PKG
SIZES = {"1024x600": (1024, 600, 0), "1280x672": (1280, 720, 1), "1280x720": (1280, 720, 0),
         "1920x720": (1920, 720, 0), "2560x1440": (2560, 1440, 0), "1170x720": (1170, 720, 0)}
MAP = ["1.0", "20.0"]
LAYOUTS, LANGS, TEXTS = ["solid", "dock", "column"], ["en", "in", "ar-XB"], ["normal", "large"]
LOOKS = [("day", "light", False), ("night", "dark", False), ("dayhc", "light", True), ("nighthc", "dark", True)]
size = sys.argv[1]
SW, SH, BAR = SIZES[size]
OUT = os.path.join(ROOT, "perf-out")
os.makedirs(OUT, exist_ok=True)
index = open(os.path.join(OUT, "index.jsonl"), "w")
errors = []


def strings(lang):
    f = "res/values-in/strings.xml" if lang == "in" else "res/values/strings.xml"
    return {e.get("name"): (e.text or "").replace("\\n", "\n").replace("\\'", "'").replace('\\"', '"').strip('"')
            for e in ET.parse(os.path.join(ROOT, f)).getroot().iter("string")}


def adb(*a, check=True, binary=False, tries=3):
    for n in range(tries):
        try:
            r = subprocess.run(["adb"] + list(a), stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=60)
            if r.returncode == 0 or not check:
                return r.stdout if binary else r.stdout.decode("utf-8", "replace").replace("\r", "")
        except subprocess.TimeoutExpired:
            pass
        time.sleep(1)
    raise RuntimeError("adb %s failed" % (a,))


def sh(cmd, **k):
    return adb("shell", cmd, **k)


def write(name, **kv):
    """One preferences file, written as the app writes it."""
    rows = []
    for k, v in kv.items():
        if isinstance(v, bool): rows.append('<boolean name="%s" value="%s" />' % (k, str(v).lower()))
        elif isinstance(v, tuple): rows.append('<%s name="%s" value="%d" />' % (v[0], k, v[1]))
        else: rows.append('<string name="%s">%s</string>' % (k, v))
    p = "/tmp/%s" % name
    open(p, "w").write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n%s\n</map>\n" % "\n".join(rows))
    adb("push", p, "/sdcard/" + name)
    sh("rm -f {d}/{n}.bak; cat /sdcard/{n} > {d}/{n} && chown $(stat -c %u:%g {d}) {d}/{n} && chmod 660 {d}/{n} && "
       "restorecon {d}/{n}; rm /sdcard/{n}".format(d=DATA, n=name))


def bits(x):
    return struct.unpack(">q", struct.pack(">d", x))[0]


def dump(tag="d"):
    sh("rm -f %s/dump.json; am broadcast -a sweep.DUMP -p %s --es id %s >/dev/null" % (FILES, PKG, tag))
    for _ in range(40):
        t = sh("cat %s/dump.json 2>/dev/null || true" % FILES)
        if t.strip().endswith("}"):
            return json.loads(t)
        time.sleep(0.25)
    raise RuntimeError("no dump for " + tag)


def shot(name, **info):
    d = dump(name)
    raw = adb("exec-out", "screencap", "-p", binary=True)
    open(os.path.join(OUT, name + ".png"), "wb").write(raw)
    d.update(info)
    json.dump(d, open(os.path.join(OUT, name + ".json"), "w"), ensure_ascii=False)
    index.write(json.dumps({"name": name, **info}) + "\n")
    index.flush()
    return d


def find(d, want, root=None):
    hits = []
    for v in d["views"]:
        if not v.get("click") or not v.get("seen"): continue
        if want in (v.get("desc"), v.get("text")): hits.append(v)
    if not hits: raise RuntimeError("nothing says %r" % want)
    top = max(v["root"] for v in hits)
    hits = [v for v in hits if v["root"] == top]

    def bar(v):  # the shell's own button first: Android's Settings app has the name of Broady's
        while v["p"] >= 0:
            v = d["views"][v["p"]]
            if v["c"] == "Shell": return True
        return False
    return next((v for v in hits if bar(v)), hits[-1])


def middle(d, v):
    """The middle of what shows of a view on screen: a dialog's rectangles are counted from its own corner."""
    l, t, r, b = map(int, v["vis"].split(","))
    w = next(o for o in d["views"] if o["root"] == v["root"])
    return w["x"] + (l + r) // 2, w["y"] + (t + b) // 2


def tap(want, wait=0.9, long=False, d=None):
    d = d or dump()
    x, y = middle(d, find(d, want))
    sh("input swipe %d %d %d %d 900" % (x, y, x, y) if long else "input tap %d %d" % (x, y))
    time.sleep(wait)


def launch(first=False, **ui):
    sh("am force-stop " + PKG)
    base = {"lang": "en", "advanced": False}
    base.update(ui)
    write("ui.xml", **base)
    write("firstrun.xml", done=not first, had=("int", 0))
    write("weather.xml", city="Testville", temp=("int", -12), code=("int", 61), day=True,
          at=("long", int(sh("date +%s").strip()) * 1000), lat=("long", bits(1.0)), lon=("long", bits(20.0)))
    adb("logcat", "-c", check=False)
    print(sh("date 093020082026.00").strip(), end=" ", flush=True)
    sh("am start -W -n %s >/dev/null" % ACT)
    for _ in range(60):
        if "Home drawn" in adb("logcat", "-d", "-s", "Broady:I"): break
        time.sleep(0.25)
    else: raise RuntimeError("Home was not drawn")
    time.sleep(1.2)


def look(k):
    n, theme, hc = LOOKS[k % 4]
    return n, {"theme": theme, "highContrast": hc}


def sim(on, dist="300 m", road="Turn right onto Example Street", trip="12 min · 8.4 km · ETA 09:12", song="Long Drive Home",
        by="Test Artist"):
    if not on:
        sh("am force-stop " + SIM)
        time.sleep(0.5)
        return
    args = " ".join("--es %s %s" % (k, "'" + v.replace(" ", "_").replace("'", "") + "'") for k, v in
                    dict(dist=dist, road=road, trip=trip, song=song, by=by).items())
    sh("am start-foreground-service -n %s/.Sim %s >/dev/null" % (SIM, args))
    time.sleep(1.8)


def step(what, f):
    try:
        f()
    except Exception as e:
        errors.append("%s: %s" % (what, e))
        print("!! %s: %s" % (what, e), flush=True)
        traceback.print_exc()
        sh("input keyevent 4", check=False)
        # Broady's own crash is a finding.
        log = adb("logcat", "-d", "-b", "crash", check=False)
        if PKG in log: open(os.path.join(OUT, "crash-%d.txt" % len(errors)), "w").write(log)


def main_pass(i, layout, lang, text):
    S = strings(lang)
    lk, prefs = look(i + LAYOUTS.index(layout))
    tag = "-".join([size, layout, lang.replace("-", ""), text, lk])
    info = dict(size=size, layout=layout, lang=lang, text=text, look=lk)
    print("==", tag, flush=True)
    launch(lang=lang, textSize=text, layout=layout, speedUnit="kmh", **prefs)
    shot(tag + "-home", screen="home", **info)
    sim(True)
    shot(tag + "-drive", screen="drive", **info)
    sim(False)
    tap(S["nav_apps"])
    shot(tag + "-apps", screen="apps", **info)
    tap(S["nav_settings"])
    shot(tag + "-settings", screen="settings", **info)
    name = {"solid": "Solid", "dock": "Dock", "column": "Column"}[layout]
    tap("%s, %s" % (S["settings_layout_title"], name))
    shot(tag + "-layoutpage", screen="layoutpage", **info)
    tap(S["action_go_back"])
    tap("%s, %s" % (S["settings_permissions_title"], S["action_open"]))
    shot(tag + "-permissions", screen="permissions", **info)
    # With Advanced and the arcade on.
    launch(lang=lang, textSize=text, layout=layout, speedUnit="kmh", advanced=True, arcade=True, **prefs)
    shot(tag + "-home-arcade", screen="home-arcade", **info)
    tap(S["nav_settings"])
    for _ in range(3): sh("input swipe %d %d %d %d 200" % (SW * .55, SH * .75, SW * .55, SH * .25))
    time.sleep(1.8)
    shot(tag + "-advanced", screen="advanced", **info)
    tap(S["nav_apps"])
    shot(tag + "-apps-arcade", screen="apps-arcade", **info)
    tap(S["nav_arcade"])
    shot(tag + "-arcade", screen="arcade", **info)


def firstrun(i, lang, text):
    lk, prefs = look(i)
    tag = "-".join([size, "firstrun", lang.replace("-", ""), text, lk])
    launch(first=True, lang=lang, textSize=text, layout=LAYOUTS[i % 3], **prefs)
    time.sleep(1)
    shot(tag, screen="firstrun", size=size, layout=LAYOUTS[i % 3], lang=lang, text=text, look=lk)


def dialogs(i, lang, text):
    S = strings(lang)
    lk, prefs = look(i)
    info = dict(size=size, layout="solid", lang=lang, text=text, look=lk)
    tag = "-".join([size, "dlg", lang.replace("-", ""), text, lk])
    print("==", tag, flush=True)
    back = lambda: (sh("input keyevent 4"), time.sleep(0.7))
    launch(lang=lang, textSize=text, layout="solid", **prefs)

    def one(name, *taps):
        def go():
            for t in taps:
                tap(t[0], long=t[1]) if isinstance(t, tuple) else tap(t)
            shot(tag + "-" + name, screen="dlg-" + name, **info)
        step(tag + "-" + name, go)
    one("volume", S["volume"]); back()
    one("brightness", S["brightness"]); back()
    one("edit", S["cd_edit"])
    one("picker", S["shortcut_add"]); back()
    one("editdone", S["cd_done"])
    one("folded", S["cd_fold"])
    step("unfold", lambda: tap(S["cd_unfold"]))
    one("menu", S["nav_apps"], ("Chrome", True))
    one("replace", S["menu_add_shortcut"]) if False else None
    d = dump()
    # Android's list rows are not clickable themselves, so the row is found by its text.
    def row(text):
        d = dump()
        v = [x for x in d["views"] if x.get("text") == text and x.get("vis")]
        if not v: raise RuntimeError("no row %r" % text)
        sh("input tap %d %d" % middle(d, v[-1])); time.sleep(0.8)
    def replace():
        row(S["menu_add_shortcut"]); shot(tag + "-replace", screen="dlg-replace", **info)
    step("replace", replace); back()
    def hide():
        tap("Chrome", long=True); row(S["menu_hide"]); time.sleep(0.3)
        shot(tag + "-toast", screen="dlg-toast", **info)
        time.sleep(2.5)
        tap(S["apps_manage"]); shot(tag + "-manage", screen="dlg-manage", **info)
        row(S["hidden_apps_count"].replace("%1$d", "1")); shot(tag + "-hidden", screen="dlg-hidden", **info)
    step("hidden", hide); back()
    step("clear hidden", lambda: (sh("am force-stop " + PKG), sh("rm -f %s/apps.xml" % DATA)))
    launch(lang=lang, textSize=text, layout="solid", **prefs)
    def tabs():
        tap(S["nav_apps"]); tap(S["tab_media"]); shot(tag + "-tabmedia", screen="apps-media", **info)
        tap(S["tab_all"])
        a, b = (.3, .7) if lang == "ar-XB" else (.7, .3)
        sh("input swipe %d %d %d %d 200" % (SW * a, SH * .55, SW * b, SH * .55)); time.sleep(1)
        shot(tag + "-page2", screen="apps-page2", **info)
    step("tabs", tabs)
    names = {"en": "English", "in": "Bahasa Indonesia", "ar-XB": "ar-XB"}
    one("language", S["nav_settings"], "%s, %s" % (S["settings_lang_title"], names[lang])); back()


def states():
    """States of Home the passes above do not reach."""
    n = 0
    for layout in LAYOUTS:
        for text in TEXTS:
            for lang in LANGS:
                n += 1
                if (n + LAYOUTS.index(layout)) % 2 and size not in ("1024x600", "1280x720"): continue
                info = dict(size=size, layout=layout, lang=lang, text=text, look="day")
                tag = "-".join([size, layout, lang.replace("-", ""), text])
                def off():
                    launch(lang=lang, textSize=text, layout=layout, showSpeed=False)
                    shot(tag + "-nospeed", screen="nospeed", **info)
                    sim(True, "1.2 km", "Keep left at the fork towards Northern Ring Road and Airport",
                        "1 hr 25 min · 104 km · ETA 11:47 PM", "The Very Long Name of a Song That Never Ends (Live at the Hall)",
                        "An Orchestra With a Long Name")
                    shot(tag + "-nospeed-long", screen="nospeed-long", **info)
                    sim(False)
                step(tag + "-nospeed", off)
                def long():
                    launch(lang=lang, textSize=text, layout=layout, speedUnit="kmh")
                    sim(True, "1.2 km", "Keep left at the fork towards Northern Ring Road and Airport",
                        "1 hr 25 min · 104 km · ETA 11:47 PM", "The Very Long Name of a Song That Never Ends (Live at the Hall)",
                        "An Orchestra With a Long Name")
                    shot(tag + "-long", screen="long", **info)
                    sim(False)
                step(tag + "-long", long)
    # The menu on the right, both directions.
    for lang in ("en", "ar-XB"):
        def right():
            S = strings(lang)
            launch(lang=lang, layout="column", sidebarRight=True, advanced=True, arcade=True)
            info = dict(size=size, layout="column", lang=lang, text="normal", look="day")
            t = "%s-right-%s" % (size, lang.replace("-", ""))
            shot(t + "-home", screen="right-home", **info)
            tap(S["nav_apps"]); shot(t + "-apps", screen="right-apps", **info)
            tap(S["nav_settings"]); shot(t + "-settings", screen="right-settings", **info)
            if not any(v.get("desc") == S["nav_arcade"] for v in dump()["views"]): tap(S["nav_apps"])
            tap(S["nav_arcade"]); shot(t + "-arcade", screen="right-arcade", **info)
        step("right " + lang, right)
    # Speeds, with fixes: 3 digits, both units.
    sh("settings put secure location_mode 3")
    for layout in LAYOUTS:
        for text in TEXTS:
            for unit in ("kmh", "mph"):
                for kmh in (7, 88, 188):
                    def speed():
                        if kmh == 7: launch(textSize=text, layout=layout, speedUnit=unit)
                        for _ in range(3):
                            adb("emu", "geo", "fix", "20.0", "1.0", "40", "8", "%.2f" % (kmh / 3.6)); time.sleep(1)
                        shot("-".join([size, layout, text, unit, str(kmh)]), screen="speed", size=size, layout=layout,
                             lang="en", text=text, look="day", kmh=kmh, unit_name=unit)
                    if kmh == 7 or text == "large" or unit == "kmh": step("speed", speed)
    # Search while parked.
    def search():
        launch(layout="solid")
        for _ in range(3):
            adb("emu", "geo", "fix", "20.0", "1.0", "40", "8", "0"); time.sleep(1)
        tap(strings("en")["nav_apps"])
        for _ in range(2):
            adb("emu", "geo", "fix", "20.0", "1.0", "40", "8", "0"); time.sleep(1)
        shot(size + "-search-parked", screen="search", size=size, layout="solid", lang="en", text="normal", look="day")
        v = [x for x in dump()["views"] if x["c"] == "EditText"][0]
        l, t, r, b = map(int, v["vis"].split(","))
        sh("input tap %d %d" % ((l + r) // 2, (t + b) // 2)); time.sleep(1)
        adb("emu", "geo", "fix", "20.0", "1.0", "40", "8", "0")
        sh("input text zzz"); time.sleep(1)
        shot(size + "-search-none", screen="search", size=size, layout="solid", lang="en", text="normal", look="day")
    step("search", search)
    sh("settings put secure location_mode 0")
    # Both levels at 100%, the widest they get.
    def levels():
        old = sh("settings get system screen_brightness").strip()
        sh("settings put system screen_brightness 255; media volume --stream 3 --set 15 >/dev/null 2>&1", check=False)
        for layout in LAYOUTS:
            for text in TEXTS:
                launch(layout=layout, textSize=text)
                shot("-".join([size, layout, text, "full"]), screen="full", size=size, layout=layout, lang="en", text=text, look="day")
        sh("settings put system screen_brightness %s; media volume --stream 3 --set 5 >/dev/null 2>&1" % old, check=False)
    step("levels", levels)
    # The map with tiles from Broady's folder and a credit as long as a real one.
    def tiles():
        import tempfile
        t = tempfile.mkdtemp()
        subprocess.run([sys.executable, os.path.join(ROOT, "ci/maptiles.py"), os.path.join(t, "tiles")] + MAP, check=True)
        for f in os.listdir(t): adb("push", os.path.join(t, f), FILES + "/")
        open("/tmp/tiles.json", "w").write(json.dumps({"url": "tiles/{z}/{x}/{y}.png",
            "attribution": "\u00a9 Example Maps, \u00a9 OpenStreetMap contributors"}))
        adb("push", "/tmp/tiles.json", FILES + "/tiles.json")
        sh("settings put secure location_mode 3")
        for k, layout in enumerate(LAYOUTS):
            for lang in ("en", "ar-XB"):
                launch(layout=layout, lang=lang, theme="light" if lang == "en" else "dark")
                for _ in range(3): adb("emu", "geo", "fix", MAP[1], MAP[0], "40", "8", "14"); time.sleep(1)
                time.sleep(2)
                shot("-".join([size, layout, lang.replace("-", ""), "tiles"]), screen="tiles", size=size, layout=layout, lang=lang, text="normal", look="day")
                if lang == "en":
                    sim(True); shot("-".join([size, layout, "tiles-drive"]), screen="tiles", size=size, layout=layout, lang=lang, text="normal", look="day"); sim(False)
        sh("settings put secure location_mode 0; rm -rf %s/tiles %s/tiles.json" % (FILES, FILES))
    step("tiles", tiles)
    # Grants missing.
    sh("cmd notification disallow_listener %s/%s.NotifListener" % (PKG, PKG))
    sh("pm revoke %s android.permission.ACCESS_FINE_LOCATION; pm revoke %s android.permission.ACCESS_COARSE_LOCATION" % (PKG, PKG))
    sh("rm -f %s/fix.xml %s/weather.xml" % (DATA, DATA))
    n = 0
    for layout in LAYOUTS:
        for lang in LANGS:
            for text in TEXTS:
                n += 1
                def bare():
                    lk, prefs = look(n)
                    launch(lang=lang, textSize=text, layout=layout, **prefs)
                    sh("am force-stop " + PKG); sh("rm -f %s/weather.xml" % DATA)
                    sh("am start -W -n %s >/dev/null" % ACT); time.sleep(3)
                    shot("-".join([size, layout, lang.replace("-", ""), text, "nogrants"]), screen="nogrants", size=size,
                         layout=layout, lang=lang, text=text, look=lk)
                step("no grants", bare)


def setup():
    adb("wait-for-device")
    for _ in range(150):
        if adb("shell", "getprop sys.boot_completed", check=False).strip() == "1": break
        time.sleep(2)
    adb("root", check=False); time.sleep(3); adb("wait-for-device")
    print("heap", sh("getprop dalvik.vm.heapsize").strip())
    for s in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        sh("settings put global %s 0" % s)
    sh("settings put global hidden_api_policy 1; settings put system accelerometer_rotation 0; settings put system user_rotation 0")
    sh("settings put secure location_mode 0; settings put global stay_on_while_plugged_in 7")
    sh("wm size %dx%d; wm density 160" % (SW, SH))
    if not BAR:
        sh("settings put global policy_control immersive.navigation=%s:immersive.preconfirms=%s" % (PKG, PKG))
    # The widest usual clock and date: a 24-hour time, and Wednesday 30 September.
    sh("settings put system time_12_24 24; settings put global auto_time 0; settings put global auto_time_zone 0")
    sh("setprop persist.sys.timezone UTC; date 093020082026.00")
    adb("install", "-r", os.path.join(ROOT, "build/broady.apk"))
    adb("install", "-r", os.path.join(ROOT, "ci/simapp/build/sim.apk"))
    for p in ("ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION"): sh("pm grant %s android.permission.%s" % (PKG, p))
    sh("appops set %s WRITE_SETTINGS allow; cmd notification allow_listener %s/%s.NotifListener" % (PKG, PKG, PKG))
    sh("am start -W -n %s >/dev/null" % ACT); time.sleep(6)


setup()
part = sys.argv[2] if len(sys.argv) > 2 else "all"
t0 = time.time()
if part in ("all", "main"):
    i = 0
    for text in TEXTS:
        for lang in LANGS:
            for layout in LAYOUTS:
                step("pass %s %s %s" % (layout, lang, text), lambda: main_pass(i, layout, lang, text))
            i += 1
if part in ("all", "rest"):
    i = 0
    for text in TEXTS:
        for lang in LANGS:
            step("first run", lambda: firstrun(i, lang, text)); i += 1
    for k, (lang, text) in enumerate([("en", "normal"), ("in", "large"), ("ar-XB", "normal"), ("en", "large")]):
        step("dialogs", lambda: dialogs(k, lang, text))
    states()
print("took %d s, %d errors" % (time.time() - t0, len(errors)))
open(os.path.join(OUT, "errors.txt"), "w").write("\n".join(errors) + "\n")
