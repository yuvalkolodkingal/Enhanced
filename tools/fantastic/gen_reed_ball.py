#!/usr/bin/env python3
"""Mister Fantastic's ball (3.28.6, Yuval's reference picture): a blue rubber ball wrapped in his stretched arms and legs
(bands round it, with dark seams between them), the 4 in a white circle, two black gloved hands on it, and a dark opening
low on its front where his face lies flat in it (the face itself is his own skin's, drawn by ReedFx.ball).

An equirectangular sheet, 128x64: u is the longitude (0 = the ball's front, +z, then round by its left), v from its top
to its bottom. Run from the repository root."""
import math

from PIL import Image

OUT = "src/main/resources/assets/enhanced/textures/entity/reed/ball.png"
W, H = 128, 64

# (3.34.3, Yuval: "the design is good, the colours aren't") his First Steps suit's own colours, read off its skin
BLUE = (20, 128, 177)
BAND = (19, 100, 147)
SEAM = (10, 60, 109)
BLACK = (21, 25, 39)
WHITE = (231, 233, 239)
GLOVE = (215, 219, 229)


def direction(lon, lat):
    return (math.cos(lat) * math.sin(lon), math.sin(lat), math.cos(lat) * math.cos(lon))


def angle(a, b):
    d = max(-1.0, min(1.0, sum(x * y for x, y in zip(a, b))))
    return math.acos(d)


def deg(lon, lat):
    return direction(math.radians(lon), math.radians(lat))


LOGO = deg(-18, 22)
FACE = deg(-8, -34)
HANDS = [(deg(28, -2), 0.0), (deg(-62, 18), 0.6)]
# the bands wind round an axis tipped toward the back-right: everything but the clear front is wrapped
AXIS = (0.55, 0.62, -0.55)
norm = math.sqrt(sum(a * a for a in AXIS))
AXIS = tuple(a / norm for a in AXIS)
CLEAR = deg(-20, -5)


def hand(n, centre, turn):
    """A black glove: a palm and four fingers and a thumb, on the ball's surface about {@code centre}."""
    # local frame round the centre
    up = (0.0, 1.0, 0.0)
    east = (up[1] * centre[2] - up[2] * centre[1], up[2] * centre[0] - up[0] * centre[2], up[0] * centre[1] - up[1] * centre[0])
    e = math.sqrt(sum(a * a for a in east))
    east = tuple(a / e for a in east)
    north = (centre[1] * east[2] - centre[2] * east[1], centre[2] * east[0] - centre[0] * east[2],
             centre[0] * east[1] - centre[1] * east[0])
    x = sum(a * b for a, b in zip(n, east))
    y = sum(a * b for a, b in zip(n, north))
    if sum(a * b for a, b in zip(n, centre)) < 0.6:
        return False
    x, y = x * 0.45, y * 0.45
    c, s = math.cos(turn), math.sin(turn)
    x, y = x * c - y * s, x * s + y * c
    # palm
    if abs(x) < 0.075 and -0.11 < y < 0.02:
        return True
    # fingers
    for i, fx in enumerate((-0.055, -0.018, 0.018, 0.055)):
        length = (0.11, 0.13, 0.125, 0.1)[i]
        if abs(x - fx) < 0.014 and 0.0 < y < length:
            return True
    # thumb
    if 0.07 < x < 0.13 and -0.06 < y < -0.035 + (x - 0.07) * 0.6:
        return True
    return False


FOUR = ["X.X", "X.X", "XXX", "..X", "..X"]


def main():
    img = Image.new("RGBA", (W, H))
    px = img.load()
    for yy in range(H):
        lat = math.pi / 2 - (yy + 0.5) / H * math.pi
        for xx in range(W):
            lon = (xx + 0.5) / W * 2 * math.pi
            n = direction(lon, lat)
            colour = BLUE
            # the wrapping bands, on all but the clear front
            if angle(n, CLEAR) > math.radians(62):
                a = math.degrees(math.asin(max(-1, min(1, sum(p * q for p, q in zip(n, AXIS))))))
                k = (a % 11.0) / 11.0
                colour = SEAM if k < 0.09 else (BAND if k < 0.55 else BLUE)
            # the 4: a white disc in a dark ring
            da = math.degrees(angle(n, LOGO))
            if da < 15:
                colour = SEAM
            if da < 12.5:
                colour = WHITE
                # the 4 itself, in the disc's own frame
                east = (math.cos(math.radians(-18)), 0, -math.sin(math.radians(-18)))
                lx = sum(a * b for a, b in zip(n, east))
                ly = n[1] - LOGO[1]
                col = int((lx + 0.09) / 0.06)
                row = int((0.11 - ly) / 0.045)
                if 0 <= row < 5 and 0 <= col < 3 and FOUR[row][col] == "X":
                    colour = BLACK
            # the opening his face lies in
            if math.degrees(angle(n, FACE)) < 19:
                colour = BLACK
            for centre, turn in HANDS:
                if hand(n, centre, turn):
                    colour = GLOVE
            px[xx, yy] = colour + (255,)
    img.save(OUT)


if __name__ == "__main__":
    main()
