"""Turn a copy of the source into one of the builds that are compared. Use: variant.py <copy> <name>
before, after: log the main thread's time in the list's listeners, and before logs its reads as after does.
noleave, twice, hiddenread: the fix with one part taken out, to see that part's check fail."""
import sys
root, name = sys.argv[1:3]
p = root + "/src/io/github/eatheun/broady/core/Apps.java"; s = open(p).read()
def r(a, b):
    global s
    assert s.count(a) == 1, (name, s.count(a), a); s = s.replace(a, b)
r("for (Listener l : new ArrayList<>(listeners)) l.onAppsChanged();",
  "long t0 = System.nanoTime(); for (Listener l : new ArrayList<>(listeners)) l.onAppsChanged();"
  " android.util.Log.i(\"Broady\", \"apps changed, us: \" + (System.nanoTime() - t0) / 1000);")
if name == "before":
    r("Collections.sort(out, (a, b) -> col.compare(a.label, b.label));", "Collections.sort(out, (a, b) -> col.compare(a.label, b.label));"
      " android.util.Log.i(\"Broady\", \"app list: read \" + out.size() + \" of \" + out.size() + \" apps\");")
if name == "noleave": r("if (instance != null) instance.free(false, left);", "")
if name == "twice":
    r("if (!hidden) main.postDelayed(read, SETTLE_MS);", "if (!hidden) read();")
    r("&& Intent.ACTION_PACKAGE_REMOVED.equals(intent.getAction())) return;", "&& hidden) return;")
if name == "hiddenread": r("if (!hidden) main.postDelayed(read, SETTLE_MS);", "main.postDelayed(read, SETTLE_MS);")
open(p, "w").write(s)
