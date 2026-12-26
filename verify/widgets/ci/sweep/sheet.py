#!/usr/bin/env python3
"""Contact sheets: sheet.py <out.png> <x,y,w,h> <columns> <png>..."""
import os, sys
from PIL import Image, ImageDraw
out, box, cols, files = sys.argv[1], [int(v) for v in sys.argv[2].split(",")], int(sys.argv[3]), sys.argv[4:]
x, y, w, h = box
rows = -(-len(files) // cols)
sheet = Image.new("RGB", (cols * (w + 8), rows * (h + 26)), "#444")
d = ImageDraw.Draw(sheet)
for i, f in enumerate(files):
    im = Image.open(f).convert("RGB").crop((x, y, x + w, y + h))
    px, py = (i % cols) * (w + 8), (i // cols) * (h + 26)
    sheet.paste(im, (px, py + 20))
    d.text((px + 4, py + 4), os.path.basename(f)[:-4], fill="white")
sheet.save(out)
