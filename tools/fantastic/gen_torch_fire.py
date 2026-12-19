#!/usr/bin/env python3
"""The Human Torch's body of fire (3.26.1): a 64x64 skin-sized sheet of flame (yellow-white heart, orange, red edges,
tongues rising up each part) laid over his whole body while he burns. Run from the repository root."""
import math
import os
import random

from PIL import Image

OUT = "src/main/resources/assets/enhanced/textures/entity/torch/fire_body.png"
random.seed(4)
W = H = 64
# smooth value noise
grid = [[random.random() for _ in range(17)] for _ in range(17)]


def noise(x, y):
    x0, y0 = int(x) % 16, int(y) % 16
    fx, fy = x - int(x), y - int(y)
    sx, sy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a = grid[y0][x0] * (1 - sx) + grid[y0][x0 + 1] * sx
    b = grid[y0 + 1][x0] * (1 - sx) + grid[y0 + 1][x0 + 1] * sx
    return a * (1 - sy) + b * sy


def fbm(x, y):
    return sum(noise(x * f, y * f) / f for f in (1, 2, 4, 8)) / 1.875


PALETTE = [(0.0, (150, 20, 4)), (0.35, (230, 70, 10)), (0.6, (255, 140, 25)), (0.8, (255, 210, 70)), (1.0, (255, 250, 200))]


def colour(v):
    for (a, ca), (b, cb) in zip(PALETTE, PALETTE[1:]):
        if v <= b:
            t = (v - a) / (b - a)
            return tuple(int(ca[i] + (cb[i] - ca[i]) * t) for i in range(3))
    return PALETTE[-1][1]


img = Image.new("RGBA", (W, H))
for y in range(H):
    for x in range(W):
        # tongues: noise stretched upward, brighter where each 8-pixel tile's lower half sits (fire rising up the parts)
        v = fbm(x / 2.2, y / 7.0)
        rise = 0.5 + 0.5 * math.sin((y % 8) / 8.0 * math.pi)
        v = max(0.0, min(1.0, (v - 0.35) * 1.8 + 0.25 * rise))
        img.putpixel((x, y), colour(v) + (240,))
os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print("wrote", OUT)
