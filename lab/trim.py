# Throwaway variant: once hidden, tell everything registered with the app, the web engine too, to free what it can.
p = "src/io/github/eatheun/broady/HomeActivity.java"
s = open(p).read()
a = '        int tiles = Tiles.letGo(), icons = Apps.letGo();\n'
assert s.count(a) == 1
s = s.replace(a, a + '''        new android.os.Handler().postDelayed(() -> {
            if (front == null) getApplication().onTrimMemory(TRIM_MEMORY_COMPLETE);
            Runtime.getRuntime().gc();
        }, 2000);
''')
open(p, "w").write(s)
