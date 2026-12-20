#!/usr/bin/env python3
"""The Human Torch's body of fire (3.26.1; 3.27.2, Yuval: like Johnny Storm in the film; 3.27.7, Yuval: half as strong, no
blocky look, see-through): a 64x64 skin-sized sheet laid over his whole body while he burns. Soft rising tongues of flame,
orange to yellow, brightest down the middle of each part, see-through everywhere (more at the edges and between the tongues),
smooth blends only: no plates, cracks or hard pixel steps. Run from the repository root."""
import math
import random

from PIL import Image

OUT = "src/main/resources/assets/enhanced/textures/entity/torch/fire_body.png"
random.seed(277)
W = H = 64

# the parts of the skin (x, y, w, h): head, hat, body, jacket, arms, sleeves, legs, pants (all faces, both layers)
PARTS = [(0, 0, 32, 16), (32, 0, 32, 16), (16, 16, 24, 16), (16, 32, 24, 16), (40, 16, 16, 16), (40, 32, 16, 16),
         (32, 48, 16, 16), (48, 48, 16, 16), (0, 16, 16, 16), (0, 32, 16, 16), (16, 48, 16, 16), (0, 48, 16, 16)]

PALETTE = [(0.0, (215, 42, 8)), (0.45, (248, 92, 16)), (0.75, (255, 140, 30)), (1.0, (255, 205, 90))]  # (3.28.8: redder orange)

# smooth value noise
GRID = {}


def lattice(ix, iy):
    if (ix, iy) not in GRID:
        GRID[(ix, iy)] = random.random()
    return GRID[(ix, iy)]


def noise(x, y):
    ix, iy = math.floor(x), math.floor(y)
    fx, fy = x - ix, y - iy
    sx, sy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a = lattice(ix, iy) + (lattice(ix + 1, iy) - lattice(ix, iy)) * sx
    b = lattice(ix, iy + 1) + (lattice(ix + 1, iy + 1) - lattice(ix, iy + 1)) * sx
    return a + (b - a) * sy


def colour(v):
    for (a, ca), (b, cb) in zip(PALETTE, PALETTE[1:]):
        if v <= b:
            t = (v - a) / (b - a)
            return tuple(int(ca[i] + (cb[i] - ca[i]) * t) for i in range(3))
    return PALETTE[-1][1]


def main():
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    px = img.load()
    for (x0, y0, w, h) in PARTS:
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                # tongues: stretched up (y squashed), two octaves
                n = 0.65 * noise(x * 0.35, y * 0.12) + 0.35 * noise(x * 0.8 + 40, y * 0.3 + 40)
                # brighter down the middle of each face (every 8 or 4 pixels a face of a part)
                face = 8 if h == 16 and w >= 24 else 4
                mid = 1.0 - abs(((x - x0) % face) + 0.5 - face / 2) / (face / 2)
                v = max(0.0, min(1.0, 0.25 + 0.55 * n + 0.3 * mid))
                alpha = int(255 * max(0.25, min(0.75, 0.2 + 0.6 * n + 0.15 * mid)))
                r, g, b = colour(v)
                px[x, y] = (r, g, b, alpha)
    # two soft bright eyes on the face (front of the head: 8..16, 8..16)
    for ex in (10, 13):
        for dx in range(-1, 2):
            for dy in range(0, 2):
                x, y = ex + dx, 12 + dy
                k = 1.0 if dx == 0 else 0.6
                r, g, b, a = px[x, y]
                px[x, y] = (255, int(g + (240 - g) * k), int(b + (190 - b) * k), max(a, int(220 * k)))
    img.save(OUT)


if __name__ == "__main__":
    main()
