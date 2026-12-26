"""Log lines for the paging checks, added to a copy of the source. Use: patch.py <copy>"""
import sys
R = sys.argv[1] + "/src/io/github/eatheun/broady/"
L = 'android.util.Log.i("SWEEP", '
def edit(path, *pairs):
    s = open(R + path).read()
    for a, b in pairs:
        assert s.count(a) == 1, (path, s.count(a), a)
        s = s.replace(a, b)
    open(R + path, "w").write(s)
edit("AppsScreen.java",
     ("    private void fill() {\n", "    private void fill() {\n        final long t0 = System.nanoTime();\n"),
     ("        grid.setApps(out, toFirst);\n", "        grid.setApps(out, toFirst);\n        " + L + '"refilter n=" + out.size() + " us=" + (System.nanoTime() - t0) / 1000);\n'))
edit("cards/AppGrid.java",
     ("        built[p] = true;\n", "        built[p] = true;\n        final long t0 = System.nanoTime();\n"),
     ("cellW, top + i % per / COLS * rowStep, cellW, cellH));\n        }\n", "cellW, top + i % per / COLS * rowStep, cellW, cellH));\n        }\n        " + L + '"built page=" + p + " us=" + (System.nanoTime() - t0) / 1000 + " cells=" + cells.size());\n'),
     ("        page = Math.max(0, Math.min(pages - 1, target));\n", "        page = Math.max(0, Math.min(pages - 1, target));\n        " + L + '"snap page=" + page + " of " + pages + " from tx=" + strip.getTranslationX());\n'),
     ("        startTx = strip.getTranslationX();\n", "        startTx = strip.getTranslationX();\n        " + L + '"grid down tx=" + startTx + " page=" + page + " want=" + rest());\n'))
edit("core/Apps.java",
     ("        if (!Env.start(c, i)) return false;\n        prefs.edit()", "        final boolean ok = Env.start(c, i);\n        " + L + '"launch " + a.key() + " ok=" + ok);\n        if (!ok) return false;\n        prefs.edit()'),
     ("        main.removeCallbacks(read);\n        if (changed", "        " + L + '"reload asked, loading=" + loading);\n        main.removeCallbacks(read);\n        if (changed'),
     ("            final List<App> list = load(size, pkgs);\n", "            final long t0 = android.os.SystemClock.uptimeMillis(), c0 = android.os.SystemClock.currentThreadTimeMillis();\n            final List<App> list = load(size, pkgs);\n            " + L + '"apps loaded n=" + list.size() + " ms=" + (android.os.SystemClock.uptimeMillis() - t0) + " cpu=" + (android.os.SystemClock.currentThreadTimeMillis() - c0));\n'))
