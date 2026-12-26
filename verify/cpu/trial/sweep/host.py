import glob
t = 0
for p in glob.glob("/proc/[0-9]*/stat"):
    try:
        s = open(p).read()
    except OSError:
        continue
    name, rest = s[s.index("(") + 1:s.rindex(")")], s[s.rindex(")") + 2:].split()
    if name.startswith("qemu"):
        t += int(rest[11]) + int(rest[12])
print(t)
