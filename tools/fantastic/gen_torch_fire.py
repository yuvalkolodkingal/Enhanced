#!/usr/bin/env python3
"""The Human Torch's body of fire (3.26.1; 3.27.2, Yuval: like Johnny Storm in the film, but a bit more gamified): a
64x64 skin-sized sheet laid over his whole body while he burns. As in the film, he is not a man with flames on him but a
body of fire: dark molten plates (deep red, glowing orange at their edges) split by bright cracks of white-hot flame,
brightest down the middle of each part where the fire is hottest, and two white-hot eyes. Gamified: crisp one-pixel
veins and a short palette of pixel-art colours. Run from the repository root."""
import math
import os
import random

from PIL import Image

OUT = "src/main/resources/assets/enhanced/textures/entity/torch/fire_body.png"
random.seed(27)
W = H = 64

# the parts of the skin (x, y, w, h): head, hat, body, jacket, arms, sleeves, legs, pants (all faces, both layers)
PARTS = [(0, 0, 32, 16), (32, 0, 32, 16), (16, 16, 24, 16), (16, 32, 24, 16), (40, 16, 16, 16), (40, 32, 16, 16),
         (32, 48, 16, 16), (48, 48, 16, 16), (0, 16, 16, 16), (0, 32, 16, 16), (16, 48, 16, 16), (0, 48, 16, 16)]

PALETTE = [
    (0.00, (92, 14, 6)),     # the dark heart of a plate
    (0.30, (156, 30, 8)),
    (0.55, (214, 64, 12)),
    (0.75, (246, 118, 20)),  # its glowing edge
    (0.90, (255, 178, 44)),
    (1.00, (255, 226, 110)),
]
VEIN = (255, 214, 80)
VEIN_HOT = (255, 250, 214)


def colour(v):
    for (a, ca), (b, cb) in zip(PALETTE, PALETTE[1:]):
        if v <= b:
            t = (v - a) / (b - a)
            # (pixel art: a few steps, not a smooth blend)
            t = round(t * 2) / 2
            return tuple(int(ca[i] + (cb[i] - ca[i]) * t) for i in range(3))
    return PALETTE[-1][1]


img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
for (px, py, pw, ph) in PARTS:
    # the plates: a Voronoi of points in the part, its cracks between them
    seeds = [(px + random.random() * pw, py + random.random() * ph) for _ in range(max(3, pw * ph // 34))]
    for y in range(py, py + ph):
        for x in range(px, px + pw):
            d = sorted(math.hypot(x + 0.5 - sx, y + 0.5 - sy) for sx, sy in seeds)
            d1, d2 = d[0], d[1]
            edge = d2 - d1
            # the fire is hottest low in each face (it rises out of the body), and down the middle of the part
            fy = ((y - py) % 8) / 8.0
            heat = 0.25 * (1.0 - fy) + 0.1 * random.random()
            if edge < 0.42:
                c = VEIN_HOT if heat > 0.24 else VEIN
            elif edge < 1.0:
                c = colour(min(1.0, 0.7 + heat * 0.5))
            else:
                c = colour(min(1.0, max(0.0, 0.5 - d1 * 0.09 + heat * 0.6)))
            img.putpixel((x, y), c + (255,))

# the face (the head's front, x 8-16, y 8-16): two white-hot eyes, a glow round them, a bright mouth line of fire
for (ex, ey) in [(9, 12), (10, 12), (13, 12), (14, 12)]:
    img.putpixel((ex, ey), (255, 255, 240, 255))
for y in range(10, 15):
    for x in range(8, 16):
        img.putpixel((x, y), (120, 20, 6, 255))
for (ex, ey) in [(9, 11), (10, 11), (13, 11), (14, 11), (9, 13), (10, 13), (13, 13), (14, 13), (8, 12), (11, 12), (12, 12), (15, 12)]:
    img.putpixel((ex, ey), (255, 150, 30, 255))
for x in (11, 12):
    img.putpixel((x, 14), (255, 170, 40, 255))
# (the hat layer's front stays mostly clear so the face shows: only flames licking at its top)
for y in range(8, 16):
    for x in range(40, 48):
        r, g, b, a = img.getpixel((x, y))
        img.putpixel((x, y), (r, g, b, 255 if y < 10 else 0))
os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print("wrote", OUT)
