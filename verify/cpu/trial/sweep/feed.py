import subprocess, sys, time
mode, lat0, lon0 = sys.argv[1], float(sys.argv[2]), float(sys.argv[3])
i, at = 0, time.time()
while True:
    if mode == "parked":
        la, lo, kn = lat0 + 0.000005 * (i % 2), lon0, 0
    else:
        k = i % 120
        k = k if k <= 60 else 120 - k
        la, lo, kn = lat0 + 0.00018 * k, lon0 + 0.0003 * k, 54 - i % 3
    subprocess.run(["adb", "emu", "geo", "fix", "%.6f" % lo, "%.6f" % la, "40", "8", str(kn)], stdout=subprocess.DEVNULL)
    i += 1
    at += 1
    time.sleep(max(0, at - time.time()))
