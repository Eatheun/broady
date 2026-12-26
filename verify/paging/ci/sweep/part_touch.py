"""Swipes, flings, taps and two fingers on the All Apps grid, with 300 test apps."""
import lib; from lib import *  # noqa
setup(); start(ui=dict(shortcutsFolded=False)); open_apps(); shot("grid-300-page1")
C0 = cells(); X0 = sorted({c["bounds"][0] for c in C0}); Y = sorted({c["bounds"][1] for c in C0})
PW = 6 * (X0[1] - X0[0]); CY = Y[0] + 50; RIGHT, LEFT = 1100, 150
result("page of 12", len(C0) == 12, lefts=X0, tops=Y, sample=[c["content-desc"] for c in C0][:12])

def rest():
    """(at rest on a page, names of the cells in view)"""
    time.sleep(.6); cs = cells()
    off = [c["bounds"][0] for c in cs if all(abs(c["bounds"][0] - x) > 2 for x in X0)]
    return not off, [c["content-desc"] for c in cs][:3], off
def fresh():
    home(); open_apps()
def page(lines):
    p = [re.search(r"snap page=(\d+)", x) for x in lines]; p = [int(x.group(1)) for x in p if x]; return p[-1] if p else None
def opened(lines): return [x.split("launch ")[1] for x in lines if "launch " in x]
def do(words, wait=.5):
    m = mark(); touch(words); time.sleep(wait); return since(m)
def check(label, words, want_page, times=2, want_open=0, pic=None, before=fresh):
    for i in range(times):
        before(); ls = do(words); op = opened(ls); f = focus()
        if op or PKG not in f: result(label, want_open == len(op), run=i, opened=op, focus=f, page=page(ls)); shot("%s-%d" % (pic or label.replace(" ", "-")[:40], i)); continue
        ok, names, off = rest(); p = page(ls)
        good = ok and p == want_page and want_open == 0
        if not good or pic: shot("%s-%d" % (pic or label.replace(" ", "-")[:40], i))
        result(label, good, run=i, page=p, want=want_page, at_rest=ok, off=off[:3], names=names, grid=[re.sub(r".*SWEEP\S*\s*", "", x) for x in ls if "grid" in x])

y = CY
@case
def half_swipes():
    check("slow drag under a quarter page stays", f"d 0 700 {y} m 0 450 {y} 500 w 250 u 0", 0)
    check("slow drag over a quarter page turns", f"d 0 900 {y} m 0 500 {y} 500 w 250 u 0", 1)
    check("short fling turns", f"d 0 700 {y} m 0 580 {y} 60 u 0", 1)
    check("drag that comes back stays, and opens nothing", f"d 0 700 {y} m 0 500 {y} 200 m 0 700 {y} 300 w 200 u 0", 0)
@case
def change_of_mind():
    check("dragged left, flung back right: must stay", f"d 0 900 {y} m 0 400 {y} 400 w 60 m 0 560 {y} 60 u 0", 0, 3, pic="flung-back")
    def p2(): fresh(); swipe(900, y, 500, y)
    check("page 2, dragged right, flung back left: must stay on 2", f"d 0 400 {y} m 0 850 {y} 400 w 60 m 0 680 {y} 60 u 0", 1, 3, before=p2)
@case
def tap_while_sliding():
    gap = (C0[0]["bounds"][3] + Y[1]) // 2 if len(Y) > 1 else y
    print("gap between rows at", gap, C0[0]["bounds"])
    for ms in (20, 70, 120):
        check("tap %d ms into a page slide" % ms, f"d 0 900 {y} m 0 500 {y} 100 u 0 w {ms} d 0 640 {y} w 30 u 0", 1, 2, pic="tap-in-slide-%d" % ms)
        check("tap between the rows %d ms into a page slide" % ms, f"d 0 900 {y} m 0 500 {y} 100 u 0 w {ms} d 0 640 {gap} w 30 u 0", 1, 2, pic="gaptap-in-slide-%d" % ms)
    check("finger rests 700 ms from 60 ms into a slide", f"d 0 900 {y} m 0 500 {y} 100 u 0 w 60 d 0 640 {gap} w 700 u 0", 1, 2, pic="hold-in-slide")
@case
def many_flings():
    one = f"d 0 1000 {y} m 0 500 {y} 80 u 0 w 40 "
    check("5 quick flings go 5 pages", one * 5, 5)
    back = f"d 0 500 {y} m 0 1000 {y} 80 u 0 w 40 "
    check("5 flings on, 2 back", one * 5 + back * 2, 3)
    check("30 flings stop at the last page", one * 30, 26, 1, pic="last-page")
@case
def ends():
    check("pull past the first page", f"d 0 300 {y} m 0 1100 {y} 300 w 200 u 0", 0, 1)
    check("fling past the first page", f"d 0 300 {y} m 0 800 {y} 80 u 0", 0, 1)
@case
def up_and_down():
    check("an upward swipe of 100 inside a cell opens nothing", f"d 0 500 {Y[0]+115} m 0 500 {Y[0]+15} 150 u 0", None, 2, pic="vertical")
    check("a downward swipe that leaves the grid opens nothing", f"d 0 500 {Y[0]+130} m 0 500 700 300 u 0", None, 1)
    check("press a cell, slide to the shell, let go", f"d 0 500 {y} m 0 500 40 300 u 0", None, 1)
@case
def two_fingers():
    check("second finger lands, first lifts: 10 more units must not turn the page", f"d 0 900 {y} m 0 700 {y} 300 d 1 300 {Y[1]+40} w 80 u 0 w 80 m 1 290 {Y[1]+40} 80 w 200 u 1", 0, 3, pic="two-fingers")
    check("two fingers tap two apps: one opens", f"d 0 {X0[1]+80} {y} w 20 d 1 {X0[3]+80} {Y[1]+40} w 40 u 1 w 10 u 0", None, 3, want_open=1, pic="two-taps")
    check("pinch out opens nothing and stays", f"d 0 600 {y} d 1 700 {y} m 0 400 {y} 150 m 1 900 {y} 150 u 1 u 0", 0, 2)
@case
def cancel():
    check("a gesture Android takes over must not turn the page", f"d 0 900 {y} m 0 500 {y} 300 c", 0, 2)
@case
def long_press_then_move():
    for i in range(2):
        fresh(); do(f"d 0 700 {y} w 800 m 0 300 {y} 200 w 100 u 0"); shot("longpress-move-%d" % i); f = focus()
        sh("input keyevent BACK"); time.sleep(.5); ok, names, off = rest()
        result("long press, then the finger moves: the grid stays under the menu", ok and names[0] == C0[0]["content-desc"], names=names, off=off[:3], focus=f)
@case
def double_tap_app():
    for i in range(3):
        fresh(); ls = do(f"d 0 {X0[2]+80} {y} w 30 u 0 w 90 d 0 {X0[2]+80} {y} w 30 u 0", 2)
        result("double tap on an app opens it once", len(opened(ls)) == 1, opened=opened(ls))
    print(sh("cat /data/data/%s/shared_prefs/apps.xml | head -c 1500" % PKG))
@case
def one_page_swipe():
    many = only(8); start(apps=dict(hidden=many)); 
    def b(): home(); open_apps()
    for dist in (60, 110, 150):
        check("one page only: a sideways swipe of %d on an app opens nothing" % dist, f"d 0 {X0[2]+170} {y} m 0 {X0[2]+170-dist} {y} 120 u 0", None, 2, before=b, pic="onepage-swipe-%d" % dist)
@case
def knob():
    start(apps=dict(hidden=[])); open_apps(); m = mark()
    for i, k in enumerate(["TAB"] + ["DPAD_DOWN"] * 3 + ["DPAD_LEFT"] * 5 + ["DPAD_RIGHT"] * 9):
        sh("input keyevent " + k)
        f = [v for v in screen() if v.get("focused") == "true"]
        print(i, k, [(name(v), v["bounds"]) for v in f])
    shot("dpad-right-16"); ok, names, off = rest(); result("keys (a wheel) can reach the second page", bool(page(since(m))), names=names, focus=[name(v) for v in f])
@case
def shell_again():
    fresh(); swipe(900, y, 500, y); time.sleep(.4); a = rest(); tap(*shell_btn("All Apps")); b = rest()
    result("All Apps tapped again on page 2", None, before=a[1], after=b[1])
    sh("input keyevent BACK"); time.sleep(.6); result("Back on page 2 goes Home", find("Search when parked") is None)
finish()
