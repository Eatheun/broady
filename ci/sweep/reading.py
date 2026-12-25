"""One line of a settled reading: label, then name=value for each number."""
import re, sys
label, mem, gfx, counts = sys.argv[1], open(sys.argv[2]).read(), open(sys.argv[3]).read(), sys.argv[4].split()
def first(rx, t, d="0"):
    m = re.search(rx, t, re.M); return m.group(1) if m else d
out = [label]
for n, rx in (("pss", r"^\s*TOTAL:\s+(\d+)"), ("java", r"Java Heap:\s+(\d+)"), ("native", r"^\s*Native Heap\s+(\d+)"),
              ("code", r"Code:\s+(\d+)"), ("system", r"System:\s+(\d+)"), ("dalvik", r"^\s*Dalvik Heap\s+(\d+)"),
              ("natalloc", r"^\s*Native Heap(?:\s+\d+){5}\s+(\d+)"), ("dalalloc", r"^\s*Dalvik Heap(?:\s+\d+){5}\s+(\d+)"),
              ("unknown", r"^\s*Unknown\s+(\d+)"), ("so", r"^\s*\.so mmap\s+(\d+)"), ("dex", r"^\s*\.dex mmap\s+(\d+)"),
              ("art", r"^\s*\.art mmap\s+(\d+)"), ("oat", r"^\s*\.oat mmap\s+(\d+)"), ("jar", r"^\s*\.jar mmap\s+(\d+)"), ("apk", r"^\s*\.apk mmap\s+(\d+)"), ("ttf", r"^\s*\.ttf mmap\s+(\d+)"),
              ("views", r"Views:\s+(\d+)"), ("roots", r"ViewRootImpl:\s+(\d+)"), ("ctx", r"AppContexts:\s+(\d+)"),
              ("acts", r"Activities:\s+(\d+)"), ("lbind", r"Local Binders:\s+(\d+)"), ("pbind", r"Proxy Binders:\s+(\d+)")):
    out.append(n + "=" + first(rx, mem))
out.append("gpu=" + first(r"Total GPU memory usage:\s+(\d+)", gfx))
out += [n + "=" + v for n, v in zip(("threads", "fds", "receivers", "observers"), counts)]
print("\t".join(out))
