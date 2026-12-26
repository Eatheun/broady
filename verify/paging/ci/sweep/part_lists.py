"""Page counts, the app list changing under the finger, search, hidden apps and sort."""
import lib; from lib import *  # noqa
setup(); y = 420
def names(): return [c["content-desc"] for c in cells()]
def opened(ls): return [x.split("launch ")[1] for x in ls if "launch " in x]
@case
def counts():
    for n in (0, 1, 6, 7, 12, 13, 24, 25):
        start(apps=dict(hidden=only(n))); open_apps(); a = names(); shot("count-%02d" % n)
        m = mark(); touch(f"d 0 900 {y} m 0 500 {y} 100 u 0"); time.sleep(.5); ls = since(m); b = names() if PKG in focus() else ["LEFT THE GRID"]
        rf = [x for x in ls if "refilter" in x]
        want2 = min(12, max(0, n - 12)) if n > 12 else min(12, n)
        result("count %d" % n, len(a) == min(12, n) and (len(b) == want2), first=len(a), after_swipe=len(b), what=b[:2], opened=opened(ls))
        if n in (13, 25): shot("count-%02d-page2" % n)
@case
def last_app_on_page_goes():
    print(install("sweep.solo")); comps_hidden = only(12)
    for i in range(3):
        if not installed("sweep.solo"): install("sweep.solo"); time.sleep(1)
        start(apps=dict(hidden=comps_hidden)); open_apps(); swipe(900, y, 500, y); time.sleep(.5); a = names()
        m = mark(); uninstall("sweep.solo"); time.sleep(2.5); b = names(); shot("removed-last-%d" % i)
        result("the only app of the page in view is removed", a == ["Zzz Solo"] and len(b) == 12, before=a, after=len(b), log=[x[-70:] for x in since(m)][:9])
@case
def change_under_drag():
    start(apps=dict(hidden=[]))
    for i in range(3):
        home(); open_apps(); swipe(900, y, 500, y); time.sleep(.6); a = names(); xs = sorted({c["bounds"][0] for c in cells()})
        t = threading.Thread(target=touch, args=(f"d 0 700 {y} m 0 560 {y} 200 w 7000 m 0 540 {y} 100 w 300 u 0",)); m = mark(); t.start(); time.sleep(1)
        (install if i % 2 == 0 else uninstall)("sweep.first"); time.sleep(.5); shot("drag-reload-%d" % i); t.join(); time.sleep(.6)
        cs = cells(); off = [c["bounds"][0] for c in cs if all(abs(c["bounds"][0] - x) > 2 for x in xs)]
        result("app list changes during a held drag: page 2 stays, at rest", not off, before=a[:3], after=[c["content-desc"] for c in cs][:3], off=off[:3], log=[x[-80:] for x in since(m)][:14])
    uninstall("sweep.first")
@case
def tap_during_reload():
    """Press a cell so that the new list arrives between finger down and finger up."""
    lost = hit = 0; install("sweep.other")
    for i in range(24):
        home(); open_apps(); c = cells()[2]; x, yy = mid(c); m = mark()
        sh(("pm disable-user --user 0" if i % 2 == 0 else "pm enable") + " sweep.other >/dev/null; sleep %.2f; CLASSPATH=/data/local/tmp/touch.jar app_process /system/bin Touch d 0 %d %d w 300 u 0" % (i % 12 * .15, x, yy)); time.sleep(1.2)
        ls = since(m); k = ["d" if "finger 0" in l else "u" if "finger 1" in l else "R" if "refilter" in l else "o" if "launch " in l else "" for l in ls]; k = "".join(k)
        inside = "R" in k[k.find("d"):k.find("u")] if "d" in k and "u" in k else False
        if inside: hit += 1; lost += "o" not in k
        print(i, k, opened(ls), c["content-desc"], flush=True)
        if find("Hide"): sh("input keyevent BACK")
    result("a tap while the list reloads still opens the app", lost == 0 if hit else None, reload_inside_press=hit, lost=lost)
@case
def one_app_change_costs():
    for i in range(3):
        home(); m = mark(); install("sweep.pk01"); time.sleep(3); a = [x[19:] for x in since(m) if "reload" in x or "loaded" in x]
        m = mark(); install("sweep.pk01"); time.sleep(3); b = [x[19:] for x in since(m) if "reload" in x or "loaded" in x]
        m = mark(); uninstall("sweep.pk01"); time.sleep(3); c = [x[19:] for x in since(m) if "reload" in x or "loaded" in x]
        result("reloads for one app installed, updated, removed", None, install=a, update=b, remove=c)
@case
def menu_of_a_removed_app():
    install("sweep.first"); start(apps=dict(hidden=[], recent="")); open_apps(); v = find("Aaa First"); assert v, "Aaa First not on page 1"
    x, yy = mid(v); touch(f"d 0 {x} {yy} w 800 u 0"); time.sleep(.6); shot("app-menu"); uninstall("sweep.first"); time.sleep(1.5)
    press("Add to Shortcuts"); shot("which-shortcut"); rows = [name(v) for v in screen() if v["text"]]; print(rows)
    press("1. ", exact=False); time.sleep(.5); shot("removed-to-shortcut"); print(sh("cat /data/data/%s/shared_prefs/shortcuts.xml" % PKG)); home(); shot("home-after-removed-shortcut")
    result("a removed app added to a shortcut from its open menu", None, prefs=sh("cat /data/data/%s/shared_prefs/shortcuts.xml" % PKG)[-160:])
@case
def home_key_with_a_dialog():
    for i in range(3):
        home(); open_apps(); x, yy = mid(cells()[1]); touch(f"d 0 {x} {yy} w 800 u 0"); time.sleep(.5); sh("input keyevent HOME"); time.sleep(1); shot("home-key-menu-%d" % i)
        up = [v["text"] for v in screen() if v["text"]]; result("Home key closes the app menu", "Hide" not in up, on_screen=up[:8], focus=focus()); sh("input keyevent BACK"); time.sleep(.4)
@case
def search():
    GPS.knots = 0; start(apps=dict(hidden=[], recent="")); open_apps(); time.sleep(3)
    b = find("Search apps"); result("search is on while parked", b is not None)
    x0, y0, x1, y1 = b["bounds"]; print("field", b["bounds"])
    tap(x0 - 30, (y0 + y1) // 2); time.sleep(1); up = "mInputShown=true" in sh("dumpsys input_method"); shot("search-icon-tap"); result("a tap on the magnifier opens search", up)
    if up: sh("input keyevent BACK")
    tap(*mid(b)); time.sleep(1.2); m = mark(); sh("input text app%s2"); time.sleep(1); shot("search-app2"); print("cells", names()); print([x[-60:] for x in since(m)])
    y2 = cells()[0]["bounds"][1] + 60
    m = mark(); touch(f"d 0 900 {y2} m 0 500 {y2} 100 u 0"); time.sleep(.6); shot("search-page2-keyboard"); print([x[-60:] for x in since(m)])
    sh("input keyevent BACK"); time.sleep(.8); frames(True); time.sleep(6); f = frames(); foc = [name(v) for v in screen() if v.get("focused") == "true"]
    result("frames in 6 s parked with search left focused", None, frames=f, focused=foc); shot("search-kb-closed")
    home(); open_apps(); time.sleep(1); shot("search-next-visit"); q = [v["text"] for v in screen() if v["class"].endswith("EditText")]
    result("the next visit starts with the whole list", q == ["Search apps"], field=q, cells=names()[:3])
    def ask(t, want):
        home(); start(apps=dict(hidden=[])); open_apps(); time.sleep(3); press("Search apps"); sh("input text " + t); time.sleep(1); n = names(); shot("search-" + t)
        result("search %r finds %s" % (t, want), any(want in x for x in n) if want else n == [], cells=n[:4], text=[v["text"] for v in screen() if v["text"]][:12])
    ask("cafe", "Café"); ask("istanbul", "İstanbul"); ask("qqqq", None)
    GPS.knots = 40; time.sleep(4); result("moving off empties search", find("Search when parked") is not None, cells=len(names())); GPS.knots = None
@case
def hide_and_sort():
    start(apps=dict(hidden=[], recent="", byUse=False)); open_apps()
    for _ in range(2): swipe(900, y, 500, y); time.sleep(.5)
    a = names(); x, yy = mid(cells()[4]); touch(f"d 0 {x} {yy} w 800 u 0"); time.sleep(.6); press("Hide"); time.sleep(.6); b = names(); shot("hidden-page3")
    result("hiding an app on page 3 stays there and closes the gap", b[:4] == a[:4] and b[4:11] == a[5:12], before=a, after=b)
    press("Manage"); shot("manage"); rows = [(v["text"], v["bounds"]) for v in screen() if v["text"]]; result("Manage dialog", None, rows=rows)
    press("Hidden apps", exact=False); shot("hidden-dialog"); time.sleep(.3); press("Cancel" if find("Cancel") else "CANCEL"); print("after cancel", names()[:2])
    press("Manage"); press("Sort by most used"); c = names(); result("sort by most used goes to page 1", None, names=c)
@case
def tabs():
    start(apps=dict(hidden=[], recent="", byUse=False)); open_apps()
    for t in ("Navigation", "Media", "System", "All"): press(t); shot("tab-" + t); result("tab " + t, None, n=len(names()), names=names()[:4])
    swipe(900, y, 500, y); time.sleep(.4); press("Media"); home(); open_apps(); s = [v["text"] for v in screen() if v.get("selected") == "true"]; result("the tab after another visit", None, selected=s)
finish()
