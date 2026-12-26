import glob, io, math, sys, tarfile
tmp, lat, lon = sys.argv[1], float(sys.argv[2]), float(sys.argv[3])
data = open(glob.glob(tmp + "/one/16/*/*.png")[0], "rb").read()
n = 1 << 16
x = int((lon + 180) / 360 * n)
y = int((1 - math.asinh(math.tan(math.radians(lat))) / math.pi) / 2 * n)
with tarfile.open(tmp + "/tiles.tar", "w") as t:
    for tx in range(x - 6, x + 12):
        for ty in range(y - 14, y + 7):
            i = tarfile.TarInfo("tiles/16/%d/%d.png" % (tx, ty))
            i.size, i.mode = len(data), 0o644
            t.addfile(i, io.BytesIO(data))
