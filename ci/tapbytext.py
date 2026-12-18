#!/usr/bin/env python3
"""Temukan view berdasarkan teksnya di emulator, lalu ketuk titik tengahnya.

Aplikasi ini menggambar seluruh antarmukanya sendiri tanpa resource-id, jadi satu-satunya
penanda yang stabil adalah teks yang terlihat. Titik sentuh diambil dari hierarki yang
sebenarnya, jadi skrip ini tidak peduli soal skala panggung 1280x720 atau ada tidaknya
bilah sistem.

Pakai: tapbytext.py <teks> [--exact] [--no-tap]
  --exact   cocok persis, bukan sekadar berisi
  --no-tap  cukup periksa ada atau tidak, jangan ketuk

Keluar 0 bila teks ada, bukan nol bila tidak. Bila beberapa view cocok, yang paling kiri
atas yang dipilih karena bilah menu selalu berada di tepi kiri layar.
"""
import re
import subprocess
import sys
import time
from xml.sax.saxutils import unescape

REMOTE = "/sdcard/goldendash-ui.xml"


def adb(*args, timeout=120):
    return subprocess.run(["adb", *args], capture_output=True, timeout=timeout)


def dump():
    """Minta uiautomator menulis hierarki, lalu baca ulang sampai berhasil."""
    out = ""
    for _ in range(5):
        # File lama dihapus dulu supaya hierarki basi tidak ikut terbaca.
        adb("shell", "rm", "-f", REMOTE)
        adb("shell", "uiautomator", "dump", REMOTE)
        out = adb("exec-out", "cat", REMOTE).stdout.decode("utf-8", "replace")
        if "<hierarchy" in out:
            return out
        time.sleep(2)
    sys.exit("uiautomator dump gagal: " + out[:300])


def nodes(xml):
    found = []
    for tag in re.findall(r"<node\b[^>]*>", xml):
        text = re.search(r'\btext="([^"]*)"', tag)
        bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
        if not (text and bounds):
            continue
        x1, y1, x2, y2 = (int(v) for v in bounds.groups())
        found.append((unescape(text.group(1)), x1, y1, x2, y2))
    return found


def main():
    args = sys.argv[1:]
    if not args:
        sys.exit("pakai: tapbytext.py <teks> [--exact] [--no-tap]")
    needle = args[0]
    exact = "--exact" in args
    no_tap = "--no-tap" in args

    hits = []
    for text, x1, y1, x2, y2 in nodes(dump()):
        if (text == needle) if exact else (needle in text):
            hits.append((x1, y1, x2, y2, text))
    if not hits:
        sys.exit("teks %r tidak ada di layar" % needle)

    hits.sort(key=lambda h: (h[0], h[1]))
    x1, y1, x2, y2, text = hits[0]
    cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
    if no_tap:
        print("%d %d %s" % (cx, cy, text))
        return
    adb("shell", "input", "tap", str(cx), str(cy))
    print("ketuk %r di %d %d" % (text, cx, cy))


main()