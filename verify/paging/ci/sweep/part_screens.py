"""Target sizes and overlaps on every list screen, fast double taps, the pickers, Settings scrolling, right to left."""
import lib; from lib import *  # noqa
setup()
def controls():
    return [v for v in screen() if mine(v) and (v["clickable"] == "true" or v["class"].endswith("EditText")) and v["class"] != "android.widget.ScrollView"]
def sizes(where, scale, bottom=9999):
    vs = controls(); small = []; over = []
    for v in vs:
        l, t, r, b = v["bounds"]
        if min(r - l, b - t) < round(76 * scale) - 1: small.append((name(v), v["class"].split(".")[-1], v["bounds"]))
    ins = lambda a, b: b[0] <= a[0] and b[1] <= a[1] and a[2] <= b[2] and a[3] <= b[3]
    for i, a in enumerate(vs):
        for b in vs[i + 1:]:
            p, q = a["bounds"], b["bounds"]
            if p[0] < q[2] and q[0] < p[2] and p[1] < q[3] and q[1] < p[3] and not ins(p, q) and not ins(q, p): over.append((name(a), p, name(b), q))
    noname = [v["bounds"] for v in vs if not name(v)]
    result("targets: " + where, not small and not over and not noname, n=len(vs), small=small, overlap=over, noname=noname)
@case
def targets():
    for w, h in ((1280, 720), (1024, 600)):
        sh("wm size %dx%d" % (w, h)); time.sleep(1); k = 1.0 if w == 1280 else 600 / 720; lib.SCALE = k
        k = min(w / 1280, (h - 48) / 720)
        for lay in ("solid", "dock", "column"):
            start(ui=dict(layout=lay, lang="", advanced=False), apps=dict(hidden=[])); tag = "%s-%d" % (lay, w)
            open_apps(); shot("apps-" + tag); sizes("All Apps " + tag, k)
            tap(*shell_btn("Settings")); time.sleep(1); shot("settings-" + tag); sizes("Settings " + tag, k)
            tap(*mid(find("Layout, ", exact=False))); time.sleep(1); shot("layoutpage-" + tag); sizes("Layout page " + tag, k)
            press("Go back") if find("Go back") else sh("input keyevent BACK"); time.sleep(.5)
            tap(*mid(find("Permissions, ", exact=False))); time.sleep(1); shot("permissions-" + tag); sizes("Permissions " + tag, k)
    sh("wm size 1280x720"); lib.SCALE = 1.0; time.sleep(1)
def dbl(x, y, gap=90): touch("d 0 %d %d w 30 u 0 w %d d 0 %d %d w 30 u 0" % (x, y, gap, x, y))
def pref(k): 
    t = sh("cat /data/data/%s/shared_prefs/ui.xml" % PKG); m = re.search(r'name="%s"(?: value="([^"]*)")?[^>]*>([^<]*)' % k, t); return m and (m.group(1) or m.group(2))
def settings():
    home(); tap(*shell_btn("Settings")); time.sleep(.8)
@case
def double_taps():
    for lay in ("solid", "column"):
        for gap in (60, 120, 200):
            start(ui=dict(layout=lay)); settings(); v = find("Permissions, ", exact=False); dbl(*mid(v), gap); time.sleep(1.5); f = focus(); shot("dbl-permissions-%s-%d" % (lay, gap))
            result("double tap (%d ms) on Permissions stays in Broady" % gap, PKG in f, layout=lay, focus=f, at=v["bounds"])
            sh("input keyevent BACK"); start(ui=dict(layout=lay)); settings(); v = find("Layout, ", exact=False); l, t, r, b = v["bounds"]
            for side, x in (("left", l + 40), ("right", r - 40)):
                start(ui=dict(layout=lay)); settings(); dbl(x, (t + b) // 2, gap); time.sleep(1.5); now = pref("layout"); shot("dbl-layout-%s-%s-%d" % (lay, side, gap))
                result("double tap (%d ms) on Layout, %s part, keeps the layout" % (gap, side), now == lay, was=lay, now=now)
    start(ui=dict(layout="solid"))
    for gap in (60, 120, 200):
        home(); open_apps(); x, y = mid(find("Manage")); dbl(x, y, gap); time.sleep(1); vs = [v["text"] for v in screen() if v["text"]]; shot("dbl-manage-%d" % gap)
        result("double tap (%d ms) on Manage leaves its dialog open" % gap, any("Sort by" in t for t in vs), on_screen=vs[:6]); sh("input keyevent BACK"); time.sleep(.3)
        n = 0
        while "PopupWindow" not in focus() and find("Sort by most used") and n < 4: sh("input keyevent BACK"); n += 1; time.sleep(.3)
        if n: result("a second dialog was under the first", False, more=n)
        settings(); v = find("Language, ", exact=False); dbl(*mid(v), gap); time.sleep(1); vs = [v["text"] for v in screen() if v["text"]]; shot("dbl-language-%d" % gap)
        result("double tap (%d ms) on Language leaves its list open, language kept" % gap, "Indonesia" in " ".join(vs) or "Bahasa" in " ".join(vs), on_screen=vs[:8], lang=pref("lang"))
        sh("input keyevent BACK"); time.sleep(.3)
@case
def same_choice_again():
    start(ui=dict(layout="solid", textSize="normal")); settings()
    def ids(): return set(re.findall(r"\{([0-9a-f]+) [VIG]", sh("dumpsys activity " + ACT)))
    for what in ("Text size, Normal", "High contrast, Off", "Reduced motion, Off", "Theme, Light"):
        v = find(what) or find(what.split(", ")[0], exact=False); a = ids(); frames(True); tap(*mid(v)); time.sleep(1); b = ids()
        result("tapping the choice already made builds nothing: " + what, len(a & b) > len(a) * .8, kept=len(a & b), of=len(a), hit=name(v))
@case
def home_key_with_picker():
    start(ui=dict(layout="solid"))
    for i in range(3):
        home(); v = find("Settings", [c for c in screen() if c["bounds"][1] > 150]); x, y = mid(v); touch("d 0 %d %d w 800 u 0" % (x, y)); time.sleep(.8); shot("picker-%d" % i); vs = screen()
        if i == 0:
            rows = [(v["text"], v["bounds"]) for v in vs if v["text"]]; result("app picker", None, rows=rows[:12])
            frames(True)
            for _ in range(4): swipe(640, 520, 640, 220, 80); time.sleep(.15)
            time.sleep(1); shot("picker-flung"); result("app picker, 4 flings", None, frames=frames())
        sh("input keyevent HOME"); time.sleep(1); shot("home-key-picker-%d" % i); f = [v["text"] for v in screen() if v["text"]]
        result("Home key closes the app picker", not any(t.upper() == "CANCEL" for t in f), on_screen=f[:8]); sh("input keyevent BACK"); time.sleep(.4)
@case
def settings_scroll():
    start(ui=dict(layout="solid", advanced=True)); settings(); shot("settings-advanced-top")
    swipe(640, 650, 640, 250, 300); time.sleep(1); shot("settings-advanced-down")
    pos = lambda: (find("Unit report", exact=False) or find("Developer mode, On") or {"bounds": None})["bounds"]
    a = pos(); press("Developer mode, On"); b = pos(); result("a choice low in Settings keeps the scroll", a == b, before=a, after=b)
    press("Arcade, On"); b = pos(); result("a choice that rebuilds Settings keeps the scroll", a == b, before=a, after=b); shot("settings-after-arcade")
    v = find("Permissions, ", exact=False); print("permissions in view", v and v["bounds"])
    swipe(640, 300, 640, 420, 400); time.sleep(.6); v = find("Permissions, ", exact=False); a = v and v["bounds"]
    if v: tap(*mid(v)); time.sleep(.7); shot("permissions-from-scrolled"); press("Go back"); v = find("Permissions, ", exact=False); result("back from a page, Settings is where it was", a == (v and v["bounds"]), before=a, after=v and v["bounds"])
    touch("d 0 640 600 m 0 640 400 120 u 0 w 60 d 0 640 400 w 40 u 0"); time.sleep(.6); f = focus(); result("a tap that stops a fling presses nothing", PKG in f, focus=f)
    start(ui=dict(advanced=False, arcade=False))
@case
def layout_picker():
    d = "/sdcard/Android/data/%s/files/layouts" % PKG; sh("mkdir -p " + d); src = json.load(open("res/raw/dock.json"))
    for i in range(6):
        src["name"] = ["My own", "A layout with a very long name", "Weekend", "Night drive", "Taxi", "Kids"][i]; json.dump(src, open("/tmp/l.json", "w")); adb("push", "/tmp/l.json", d + "/l%d.json" % i)
    for lang in ("", "ar-XB"):
        start(ui=dict(layout="solid", lang=lang)); home(); tap(*shell_btn("Settings")); time.sleep(.8); tap(*mid(find("Layout, ", exact=False))); time.sleep(1.2); t = "rtl" if lang else "ltr"; shot("layouts9-" + t)
        a = [(name(v)[-14:], v["bounds"][0], v["bounds"][2]) for v in screen() if "Layout, " in v["content-desc"]]
        s = (1100, 300) if not lang else (200, 1000); swipe(s[0], 330, s[1], 330, 300); time.sleep(.8); shot("layouts9-%s-scrolled" % t)
        b = [(name(v)[-14:], v["bounds"][0], v["bounds"][2]) for v in screen() if "Layout, " in v["content-desc"]]; result("layout picker with 9, " + t, a != b, first=a, scrolled=b)
        for _ in range(3): swipe(s[0], 330, s[1], 330, 100); time.sleep(.3)
        time.sleep(.6); shot("layouts9-%s-end" % t); vs = [v for v in screen() if "Layout, " in v["content-desc"]]; last = vs[-1] if not lang else vs[-1]; n = name(last); tap(*mid(last)); time.sleep(1.5); shot("layouts9-%s-picked" % t)
        c = [(name(v)[-14:], v["bounds"][0], v["bounds"][2], v["selected"]) for v in screen() if "Layout, " in v["content-desc"]]; result("a pick at the end stays in sight, " + t, any(x[3] == "true" for x in c), picked=n, now=c)
    sh("rm -r " + d)
@case
def right_to_left():
    start(ui=dict(layout="solid", lang="ar-XB"), apps=dict(hidden=[], recent="")); open_apps(); a = [c["content-desc"] for c in sorted(cells(), key=lambda c: (c["bounds"][1], -c["bounds"][0]))]; shot("rtl-1")
    y = 420; swipe(400, y, 900, y); time.sleep(.6); b = [c["content-desc"] for c in cells()]; shot("rtl-2"); m = mark()
    swipe(900, y, 400, y); time.sleep(.6); c = [c["content-desc"] for c in cells()]; result("right to left: a swipe to the right goes on, left goes back", set(a) != set(b) and set(a) == set(c), page1=a[:4], page2=b[:4])
    touch(f"d 0 400 {y} m 0 800 {y} 100 u 0 w 70 d 0 640 {y+130} w 30 u 0"); time.sleep(.8); shot("rtl-tap-in-slide"); start(ui=dict(lang=""))
@case
def night_falls():
    GPS.knots = 0; time.sleep(4); start(ui=dict(theme="auto", lang="", layout="solid"), apps=dict(hidden=[])); sh("cmd uimode night no"); time.sleep(3); print([x for x in adb("logcat", "-d", "-s", "Broady:I").splitlines() if "auto theme" in x][-2:])
    for i in range(3):
        home(); open_apps(); [ (swipe(900, 420, 500, 420), time.sleep(.5)) for _ in range(3) ]; a = [c["content-desc"] for c in cells()][:3]
        night = sh("cmd uimode night"); sh("cmd uimode night " + ("no" if "yes" in night else "yes")); time.sleep(2.5); b = [c["content-desc"] for c in cells()][:3]; shot("night-page-%d" % i)
        result("the day or night look changes on page 4: the page stays", a == b, before=a, after=b, was=night.strip())
    sh("cmd uimode night no"); start(ui=dict(theme="light"))
finish()
