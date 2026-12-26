"""With Android's animations on, as on a real unit: taps during a page slide, frames of a slide, the app picker."""
import lib; from lib import *  # noqa
setup(); sh("settings put global animator_duration_scale 1; settings put global window_animation_scale 1; settings put global transition_animation_scale 1")
start(apps=dict(hidden=[], recent="")); open_apps(); C0 = cells(); X0 = sorted({c["bounds"][0] for c in C0}); Y = sorted({c["bounds"][1] for c in C0}); y = Y[0] + 50; gap = (C0[0]["bounds"][3] + Y[1]) // 2
def look(label, words, pic, ok_if_open=False):
    home(); open_apps(); m = mark(); touch(words); time.sleep(1.2); ls = since(m); op = [x.split("launch ")[1] for x in ls if "launch " in x]; shot(pic)
    g = [re.sub(r".*?: ", "", x) for x in ls if "grid" in x]
    if PKG in focus():
        off = [c["bounds"][0] for c in cells() if all(abs(c["bounds"][0] - x) > 2 for x in X0)]; result(label, not off and not op, opened=op, off=off[:4], grid=g)
    else: result(label, None if ok_if_open else False, opened=op, grid=g)
@case
def stuck():
    for ms in (30, 80, 140):
        for i in range(3): look("tap between the rows %d ms into a slide: the page still comes to rest" % ms, f"d 0 900 {y} m 0 600 {y} 90 u 0 w {ms} d 0 640 {gap} w 30 u 0", "slide-gap-%d-%d" % (ms, i))
        for i in range(2): look("tap on an app %d ms into a slide" % ms, f"d 0 900 {y} m 0 600 {y} 90 u 0 w {ms} d 0 640 {y} w 30 u 0", "slide-cell-%d-%d" % (ms, i), True)
    for i in range(2): look("a small nudge 80 ms into a slide", f"d 0 900 {y} m 0 600 {y} 90 u 0 w 80 d 0 640 {gap} m 0 636 {gap} 40 u 0", "slide-nudge-%d" % i)
    for i in range(2): look("long press an app 80 ms into a slide", f"d 0 900 {y} m 0 600 {y} 90 u 0 w 80 d 0 640 {y} w 800 u 0", "slide-long-%d" % i, True); sh("input keyevent BACK"); time.sleep(.5); shot("slide-long-%d-after" % i)
@case
def smooth():
    for r in range(4):
        start(settle=2); open_apps(); out = []
        for a, b in ((1000, 400), (400, 1000), (1000, 400)): frames(True); swipe(a, y, b, y, 200); time.sleep(1); out.append(frames())
        result("frames of a swipe with its slide: new page, back, again", None, run=r, new=out[0], back=out[1], again=out[2])
@case
def picker():
    start(ui=dict(layout="solid"))
    for i in range(3):
        home(); v = find("Phone"); x, yy = mid(v); touch("d 0 %d %d w 800 u 0" % (x, yy)); time.sleep(1); shot("picker-%d" % i); vs = screen()
        if i == 0:
            result("app picker", None, rows=[(v["text"], v["bounds"]) for v in vs if v["text"]][:12]); frames(True)
            for _ in range(4): swipe(640, 520, 640, 220, 80); time.sleep(.15)
            time.sleep(1.5); shot("picker-flung"); result("app picker, 4 flings", None, frames=frames())
        sh("input keyevent HOME"); time.sleep(1); shot("home-key-picker-%d" % i); f = [v["text"] for v in screen() if v["text"]]
        result("Home key closes the app picker", not any(t.upper() == "CANCEL" for t in f), on_screen=f[:8]); sh("input keyevent BACK"); time.sleep(.5)
@case
def manage_twice():
    for g in (90, 150, 250):
        for i in range(2):
            home(); open_apps(); x, yy = mid(find("Manage")); touch("d 0 %d %d w 30 u 0 w %d d 0 %d %d w 30 u 0" % (x, yy, g, x, yy)); time.sleep(1.2); n = 0
            while find("Sort by most used") and n < 4: n += 1; sh("input keyevent BACK"); time.sleep(.6)
            result("double tap (%d ms) on Manage: one dialog, open" % g, n == 1, dialogs=n)
finish()
