"""What All Apps costs: loading the list, its memory, pages kept, frames while paging, for 20 to 300 apps."""
import lib; from lib import *  # noqa
setup(big=False); y = 420
def loaded(ls): return [re.search(r"n=(\d+) ms=(\d+) cpu=(\d+)", x).groups() for x in ls if "apps loaded" in x]
def measure(tag):
    for i in range(4):
        ls = start(settle=2); gc(); a = mem(); result("cost %s: start" % tag, None, run=i, load_n_ms_cpu=loaded(ls), home=a)
@case
def forty():
    for i in range(40): install("sweep.pk%02d" % i)
    time.sleep(3); print("--- 59 apps")
@case
def paging_59():
    for r in range(4):
        start(settle=2); gc(); a = mem(); open_apps(); gc(); b = mem(); m = mark(); frames(True); swipe(1000, y, 400, y, 200); time.sleep(.7); f1 = frames(); frames(True)
        swipe(400, y, 1000, y, 200); time.sleep(.7); f2 = frames(); frames(True); swipe(1000, y, 400, y, 200); time.sleep(.7); f3 = frames()
        result("frames of a swipe: new page, back, again", None, run=r, new=f1, back=f2, again=f3, built=[x.split("built ")[1] for x in since(m) if "built" in x])
        for _ in range(6): swipe(1000, y, 300, y, 80); time.sleep(.25)
        gc(); c = mem(); m2 = since(m); home(); time.sleep(1); gc(); d = mem()
        pages = [x.split("built ")[1] for x in m2 if "built" in x]
        result("memory: Home, page 1, all pages seen, Home again", None, run=r, home=a, page1=b, all=c, home_after=d, built=pages[-2:], us=[int(re.search(r"us=(\d+)", p).group(1)) for p in pages])
        sh("am start -W -a android.settings.SETTINGS"); time.sleep(3); gc(); result("memory hidden after all pages seen", None, run=r, hidden=mem()); start(settle=2); sh("am start -W -a android.settings.SETTINGS"); time.sleep(3); gc(); result("memory hidden, All Apps never opened", None, run=r, hidden=mem()); home(); open_apps(); print([x[-60:] for x in since(m) if "refilter" in x][-3:])
@case
def three_hundred(): print(install("sweep.many")); time.sleep(4); print("--- 359 apps")
@case
def paging():
    for r in range(4):
        start(settle=2); gc(); a = mem(); open_apps(); gc(); b = mem(); m = mark(); frames(True); swipe(1000, y, 400, y, 200); time.sleep(.7); f1 = frames(); frames(True)
        swipe(400, y, 1000, y, 200); time.sleep(.7); f2 = frames(); frames(True); swipe(1000, y, 400, y, 200); time.sleep(.7); f3 = frames()
        result("frames of a swipe: new page, back, again", None, run=r, new=f1, back=f2, again=f3, built=[x.split("built ")[1] for x in since(m) if "built" in x])
        for _ in range(32): swipe(1000, y, 300, y, 80); time.sleep(.25)
        gc(); c = mem(); m2 = since(m); home(); time.sleep(1); gc(); d = mem()
        pages = [x.split("built ")[1] for x in m2 if "built" in x]
        result("memory: Home, page 1, all pages seen, Home again", None, run=r, home=a, page1=b, all=c, home_after=d, built=pages[-2:], us=[int(re.search(r"us=(\d+)", p).group(1)) for p in pages])
        sh("am start -W -a android.settings.SETTINGS"); time.sleep(3); gc(); result("memory hidden after all pages seen", None, run=r, hidden=mem()); start(settle=2); sh("am start -W -a android.settings.SETTINGS"); time.sleep(3); gc(); result("memory hidden, All Apps never opened", None, run=r, hidden=mem()); home(); open_apps(); print([x[-60:] for x in since(m) if "refilter" in x][-3:])
finish()
