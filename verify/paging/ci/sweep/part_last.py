"""Cases that had one try only: keys to the right in the grid, Settings after Go back, two fingers on two apps."""
from lib import *  # noqa
setup(); start(ui=dict(advanced=True), apps=dict(hidden=[], recent="")); open_apps(); C0 = cells(); X0 = sorted({c["bounds"][0] for c in C0}); Y = sorted({c["bounds"][1] for c in C0})
@case
def keys_right():
    for i in range(2):
        home(); open_apps(); first = cells()[0]["content-desc"]; sh("input keyevent TAB"); seen = []
        for k in ["DPAD_DOWN"] * 3 + ["DPAD_LEFT"] * 2 + ["DPAD_RIGHT"] * 8:
            sh("input keyevent " + k); seen.append((k[5:], [v["text"] or v["content-desc"] for v in screen() if v.get("focused") == "true"]))
        shot("keys-right-%d" % i); result("keys to the right in the grid reach page 2", cells()[0]["content-desc"] != first, path=seen)
@case
def two_apps():
    for i in range(8):
        home(); open_apps(); m = mark(); touch(f"d 0 {X0[1]+80} {Y[0]+50} w 20 d 1 {X0[3]+80} {Y[1]+40} w 40 u 1 w 10 u 0"); time.sleep(.8); op = [x.split("launch ")[1] for x in since(m) if "launch " in x]
        result("two fingers tap two apps: one opens", len(op) == 1, opened=op)
@case
def go_back():
    for i in range(3):
        start(ui=dict(advanced=True)); tap(*shell_btn("Settings")); time.sleep(1); swipe(300, 600, 300, 440, 500); time.sleep(1)
        p = find("Permissions, ", exact=False); a = p["bounds"]; tap(*mid(p)); time.sleep(1); tap(*mid(find("Go back"))); time.sleep(1); b = find("Permissions, ", exact=False)["bounds"]
        shot("go-back-%d" % i); result("back from a page, Settings is where it was", a == b, before=a, after=b)
finish()
