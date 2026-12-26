"""Search in All Apps, with the keyboard up."""
import lib; from lib import *  # noqa
setup(); y = 420
def names(): return [c["content-desc"] for c in cells()]
def opened(ls): return [x.split("launch ")[1] for x in ls if "launch " in x]
@case
def search():
    lib.TOP = 150
    GPS.knots = 0; start(apps=dict(hidden=[], recent="")); open_apps(); time.sleep(3)
    b = find("Search apps"); result("search is on while parked", b is not None)
    x0, y0, x1, y1 = b["bounds"]; print("field", b["bounds"])
    print(x0); tap(x0 + 22, (y0 + y1) // 2); time.sleep(1); up = "mInputShown=true" in sh("dumpsys input_method"); shot("search-icon-tap"); result("a tap on the magnifier opens search", up)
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
        lib.TOP = 150
        result("search %r finds %s" % (t, want), any(want in x for x in n) if want else n == [], cells=n[:4], text=[v["text"] for v in screen() if v["text"]][:12])
    ask("cafe", "Café"); ask("istanbul", "İstanbul"); ask("qqqq", None)
    GPS.knots = 40; time.sleep(4); result("moving off empties search", find("Search when parked") is not None, cells=len(names())); GPS.knots = None
finish()
