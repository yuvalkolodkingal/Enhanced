#!/usr/bin/env python3
"""The comic-book symbols of the hero upgrade menu (3.39): one picture for each ability of each hero, in his colours, drawn
the way old comics are printed: flat colours, a thick ink outline, a shadow of halftone dots, a jagged star behind a blow.

What an ability's picture is made of is in tools/comic_icons.json: "<hero>": {"<ability id>": "<layer> <layer> ..."}, drawn
one over the other. Every layer is a function below ("fist", "star", "speed"...); a layer may be moved and sized,
"fist@x,y,scale", and turned, "sword@50,50,0.8,45".

Drawn at 256 px and shrunk to 64: src/main/resources/assets/enhanced/textures/gui/upgrade/<hero>_<id>.png, with the menu's
own pieces (ui_*.png) beside them. Run from the repository root: python3 tools/gen_comic_icons.py [hero]"""
import json
import math
import os
import re
import sys

from PIL import Image, ImageChops, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "src/main/resources/assets/enhanced/textures/gui/upgrade")
S = 256
INK = (14, 12, 20)
WHITE = (255, 255, 255)
YELLOW = (255, 214, 40)
ORANGE = (255, 128, 24)
RED = (226, 40, 44)
STEEL = (176, 190, 206)
DARK = (74, 84, 102)
SKIN = (240, 188, 146)
WOOD = (140, 88, 48)
STONE = (150, 142, 132)
GREEN = (74, 176, 76)
ICE = (150, 222, 255)


def mix(a, b, t):
    return tuple(int(x + (y - x) * t) for x, y in zip(a, b))


class Pen:
    """Draws on one layer, in a square of 100 x 100. m: the hero's colour, l: his glow, d: his colour in shadow."""

    def __init__(self, main, glow):
        self.img = Image.new("RGBA", (S, S))
        self.draw = ImageDraw.Draw(self.img)
        self.m, self.l = main, glow
        self.d = mix(main, INK, 0.5)

    def p(self, pts):
        return [(x * S / 100.0, y * S / 100.0) for x, y in pts]

    def poly(self, pts, c):
        self.draw.polygon(self.p(pts), fill=c + (255,))

    def line(self, pts, w, c):
        q = self.p(pts)
        r = w * S / 200.0
        self.draw.line(q, fill=c + (255,), width=int(r * 2), joint="curve")
        for x, y in (q[0], q[-1]):
            self.draw.ellipse([x - r, y - r, x + r, y + r], fill=c + (255,))

    def disc(self, x, y, r, c, ry=None):
        ry = r if ry is None else ry
        self.draw.ellipse(self.p([(x - r, y - ry), (x + r, y + ry)]), fill=c + (255,))

    def ring(self, x, y, r, w, c, ry=None):
        ry = r if ry is None else ry
        self.draw.ellipse(self.p([(x - r, y - ry), (x + r, y + ry)]), outline=c + (255,), width=int(w * S / 100))

    def arc(self, x, y, r, a, b, w, c, ry=None):
        ry = r if ry is None else ry
        self.line([(x + math.cos(math.radians(t)) * r, y + math.sin(math.radians(t)) * ry)
                   for t in [a + (b - a) * i / 24.0 for i in range(25)]], w, c)

    def rect(self, x0, y0, x1, y1, c, r=0):
        box = self.p([(x0, y0), (x1, y1)])
        self.draw.rounded_rectangle(box, r * S / 100.0, fill=c + (255,))

    def star(self, x, y, r, inner, points, c, turn=0.0, wild=0.0):
        pts = []
        for i in range(points * 2):
            a = math.radians(turn) + math.pi * i / points - math.pi / 2
            far = r * (1.0 - wild * ((i * 7 % 5) / 5.0)) if i % 2 == 0 else r * inner
            pts.append((x + math.cos(a) * far, y + math.sin(a) * far))
        self.poly(pts, c)

    def curve(self, f, w, c, n=40):
        self.line([f(i / float(n)) for i in range(n + 1)], w, c)


LAYERS = {}


def layer(f):
    LAYERS[f.__name__.rstrip("_")] = f
    return f


# ---- what is behind: no outline of its own weight, it is the noise of the blow ----

@layer
def star(p):
    p.star(50, 50, 48, 0.62, 13, YELLOW, 8, 0.25)
    p.star(50, 50, 34, 0.66, 13, WHITE, 8, 0.25)


@layer
def redstar(p):
    p.star(50, 50, 48, 0.62, 12, RED, 0, 0.25)
    p.star(50, 50, 35, 0.66, 12, ORANGE, 0, 0.25)


@layer
def glowstar(p):
    p.star(50, 50, 48, 0.6, 14, p.m, 4, 0.2)
    p.star(50, 50, 35, 0.64, 14, p.l, 4, 0.2)


@layer
def speed(p):
    for i, (y, x0) in enumerate(((20, 14), (34, 4), (50, 10), (66, 2), (80, 16))):
        p.poly([(x0, y), (62, y - 3), (62, y + 3)], WHITE if i % 2 else p.l)


@layer
def fall(p):
    for i, (x, y0) in enumerate(((22, 14), (36, 4), (64, 6), (80, 16))):
        p.poly([(x, y0), (x - 3, 60), (x + 3, 60)], WHITE if i % 2 else p.l)


@layer
def halo(p):
    p.ring(50, 50, 46, 7, p.l)
    p.ring(50, 50, 36, 4, p.m)


@layer
def waves(p):
    for i, r in enumerate((46, 35, 24)):
        p.arc(50, 50, r, -38, 38, 5, p.l if i % 2 else p.m)
        p.arc(50, 50, r, 142, 218, 5, p.l if i % 2 else p.m)


@layer
def puff(p):
    for x, y, r in ((26, 40, 20), (50, 28, 22), (74, 42, 20), (34, 66, 20), (64, 68, 22), (50, 50, 24)):
        p.disc(x, y, r, mix(p.l, WHITE, 0.4))


@layer
def night(p):
    p.disc(50, 50, 46, (28, 24, 66))
    for x, y, r in ((30, 30, 3), (66, 24, 4), (74, 56, 3), (26, 62, 4), (50, 78, 3), (48, 16, 2)):
        p.star(x, y, r * 2, 0.4, 4, WHITE)


# ---- hands and bodies ----

@layer
def fist(p):
    c = p.m
    p.rect(26, 60, 62, 96, p.d, 4)
    p.rect(18, 24, 74, 68, c, 10)
    for i in range(4):
        p.rect(19 + i * 14, 18, 32 + i * 14, 48, mix(c, WHITE, 0.25), 6)
    for i in range(1, 4):
        p.line([(18.5 + i * 14, 24), (18.5 + i * 14, 46)], 2.5, INK)
    p.rect(44, 46, 84, 62, mix(c, WHITE, 0.4), 7)


@layer
def punch(p):
    p.poly([(0, 40), (44, 34), (44, 68), (0, 74)], p.d)
    p.rect(38, 26, 88, 76, p.m, 12)
    for i in range(4):
        p.rect(70, 27 + i * 12.5, 94, 38 + i * 12.5, mix(p.m, WHITE, 0.35), 5)
    p.rect(44, 38, 68, 54, mix(p.m, WHITE, 0.2), 6)


@layer
def palm(p):
    c = p.m
    p.rect(30, 48, 72, 84, c, 12)
    p.rect(36, 78, 64, 98, p.d, 3)
    for x, y, h in ((31, 20, 40), (42, 12, 46), (53, 14, 44), (64, 24, 36)):
        p.rect(x, y, x + 9, y + h, mix(c, WHITE, 0.2), 4.5)
    p.line([(74, 70), (86, 48)], 9, mix(c, WHITE, 0.2))
    p.disc(50, 64, 8, p.l)


@layer
def grip(p):
    """A hand that lifts something with its mind: open from below, sparks round it."""
    p.rect(30, 62, 70, 88, p.m, 10)
    for x, a in ((30, -12), (43, -4), (57, 4), (70, 12)):
        p.line([(x, 66), (x + a, 46)], 9, mix(p.m, WHITE, 0.25))
    p.rect(38, 84, 62, 99, p.d, 3)
    p.arc(50, 30, 26, 150, 390, 4, p.l, 14)


@layer
def block(p):
    p.poly([(50, 6), (76, 18), (50, 30), (24, 18)], mix(p.l, WHITE, 0.4))
    p.poly([(24, 18), (50, 30), (50, 56), (24, 44)], p.m)
    p.poly([(76, 18), (50, 30), (50, 56), (76, 44)], p.d)


@layer
def person(p):
    p.disc(50, 24, 13, p.l)
    p.poly([(30, 44), (70, 44), (64, 74), (36, 74)], p.m)
    p.line([(32, 46), (22, 70)], 9, p.m)
    p.line([(68, 46), (78, 70)], 9, p.m)
    p.line([(42, 72), (38, 94)], 11, p.d)
    p.line([(58, 72), (62, 94)], 11, p.d)


@layer
def dashed(p):
    """Someone half gone: only his stripes are there."""
    person(p)
    keep = Image.new("L", (S, S))
    d = ImageDraw.Draw(keep)
    for y in range(0, 100, 11):
        d.rectangle([0, y * S / 100, S, (y + 6.4) * S / 100], fill=255)
    p.img.putalpha(ImageChops.multiply(p.img.getchannel("A"), keep))


@layer
def flier(p):
    p.poly([(44, 44), (4, 60), (12, 74), (2, 88), (48, 66)], p.d)
    p.line([(52, 52), (24, 78)], 13, p.m)
    p.line([(54, 50), (86, 20)], 10, p.m)
    p.poly([(40, 44), (62, 34), (68, 48), (46, 64)], p.m)
    p.disc(66, 30, 10, SKIN)
    p.disc(88, 17, 7, p.l)


@layer
def runner(p):
    p.disc(64, 18, 10, SKIN)
    p.line([(58, 32), (46, 56)], 15, p.m)
    p.line([(58, 34), (78, 46), (88, 34)], 8, p.m)
    p.line([(54, 34), (34, 38), (26, 54)], 8, p.d)
    p.line([(48, 58), (68, 68), (62, 90)], 10, p.m)
    p.line([(44, 58), (30, 74), (8, 72)], 10, p.d)


@layer
def leaper(p):
    p.disc(62, 20, 10, SKIN)
    p.line([(56, 32), (44, 54)], 16, p.m)
    p.line([(56, 34), (80, 26)], 8, p.m)
    p.line([(50, 36), (30, 24)], 8, p.d)
    p.line([(46, 56), (68, 60), (72, 78)], 10, p.m)
    p.line([(40, 56), (28, 72), (38, 86)], 10, p.d)


@layer
def kick(p):
    p.disc(26, 28, 11, SKIN)
    p.line([(32, 40), (44, 58)], 16, p.m)
    p.line([(44, 56), (90, 40)], 13, p.m)
    p.line([(42, 58), (38, 92)], 11, p.d)
    p.line([(30, 42), (14, 58)], 8, p.m)
    p.rect(80, 26, 94, 54, p.d, 4)


@layer
def giant(p):
    p.poly([(14, 40), (86, 40), (72, 78), (28, 78)], p.m)
    p.disc(50, 26, 15, p.m)
    p.line([(18, 44), (10, 80)], 17, p.m)
    p.line([(82, 44), (90, 80)], 17, p.m)
    p.line([(38, 78), (36, 96)], 16, p.d)
    p.line([(62, 78), (64, 96)], 16, p.d)
    p.line([(41, 24), (47, 27)], 4, WHITE)
    p.line([(59, 24), (53, 27)], 4, WHITE)
    p.line([(38, 52), (62, 52)], 3, p.d)
    p.line([(50, 52), (50, 72)], 3, p.d)


@layer
def crowd(p):
    for x, y, s, c in ((24, 30, 0.8, p.d), (76, 30, 0.8, p.d), (50, 40, 1.1, p.m)):
        p.disc(x, y, 12 * s, mix(c, WHITE, 0.35))
        p.poly([(x - 18 * s, y + 46 * s), (x - 15 * s, y + 16 * s), (x + 15 * s, y + 16 * s), (x + 18 * s, y + 46 * s)], c)


@layer
def helmet(p):
    p.disc(50, 44, 32, p.m)
    p.rect(18, 44, 82, 82, p.m, 8)
    p.poly([(26, 46), (46, 52), (44, 62), (28, 58)], p.l)
    p.poly([(74, 46), (54, 52), (56, 62), (72, 58)], p.l)
    p.rect(38, 70, 62, 76, p.d, 2)


@layer
def robot(p):
    p.poly([(26, 20), (74, 20), (80, 60), (62, 90), (38, 90), (20, 60)], STEEL)
    p.poly([(28, 40), (46, 48), (44, 56), (30, 52)], RED)
    p.poly([(72, 40), (54, 48), (56, 56), (70, 52)], RED)
    p.poly([(36, 68), (64, 68), (58, 80), (42, 80)], RED)
    p.line([(50, 20), (50, 40)], 3, DARK)
    p.line([(20, 30), (12, 14)], 5, STEEL)
    p.line([(80, 30), (88, 14)], 5, STEEL)


@layer
def skull(p):
    p.disc(50, 42, 33, WHITE)
    p.rect(32, 58, 68, 88, WHITE, 6)
    p.disc(37, 46, 10, INK)
    p.disc(63, 46, 10, INK)
    p.poly([(50, 56), (44, 67), (56, 67)], INK)
    for x in (41, 50, 59):
        p.line([(x, 76), (x, 88)], 2.5, INK)
    p.disc(37, 46, 4, p.l)
    p.disc(63, 46, 4, p.l)


@layer
def mask(p):
    p.poly([(16, 20), (54, 26), (54, 62), (36, 76), (18, 56)], WHITE)
    p.arc(35, 50, 11, 10, 160, 4, INK)
    p.line([(25, 38), (33, 40)], 5, INK)
    p.line([(41, 41), (48, 42)], 5, INK)
    p.poly([(48, 36), (86, 28), (86, 66), (68, 90), (48, 74)], p.m)
    p.line([(56, 50), (63, 48)], 5, INK)
    p.line([(72, 46), (79, 44)], 5, INK)
    p.arc(68, 76, 10, 195, 330, 4, INK)


@layer
def coat(p):
    """A man's jacket and tie: someone ordinary."""
    p.disc(50, 20, 13, SKIN)
    p.poly([(18, 94), (24, 46), (42, 36), (58, 36), (76, 46), (82, 94)], DARK)
    p.poly([(42, 36), (58, 36), (50, 66)], WHITE)
    p.poly([(47, 40), (53, 40), (55, 62), (50, 70), (45, 62)], p.m)
    p.poly([(36, 14), (50, 4), (64, 14), (62, 17), (38, 17)], WOOD)


@layer
def armor(p):
    p.poly([(22, 18), (40, 26), (60, 26), (78, 18), (90, 40), (76, 48), (72, 88), (28, 88), (24, 48), (10, 40)], p.m)
    p.poly([(34, 40), (66, 40), (50, 60)], p.l)
    p.line([(50, 60), (50, 84)], 3, p.d)
    p.line([(32, 72), (68, 72)], 3, p.d)


@layer
def face_roar(p):
    p.disc(50, 50, 40, p.m)
    p.poly([(20, 30), (44, 40), (24, 44)], WHITE)
    p.poly([(80, 30), (56, 40), (76, 44)], WHITE)
    p.disc(50, 66, 19, INK, 16)
    for x in (38, 46, 54, 62):
        p.poly([(x - 4, 52), (x + 4, 52), (x, 60)], WHITE)
        p.poly([(x - 4, 80), (x + 4, 80), (x, 72)], WHITE)


@layer
def brain(p):
    p.poly([(26, 92), (28, 70), (14, 62), (22, 50), (22, 34), (36, 14), (62, 10), (82, 26), (84, 50), (72, 66), (74, 92)], p.d)
    for x, y, r in ((40, 34, 13), (56, 26, 12), (70, 38, 13), (54, 44, 14), (40, 48, 9), (68, 50, 9)):
        p.disc(x, y, r, p.l)
    p.arc(48, 34, 10, 0, 180, 3, p.m)
    p.arc(62, 40, 9, 180, 360, 3, p.m)
    p.arc(56, 24, 6, 20, 200, 3, p.m)


@layer
def eye(p):
    p.poly([(4, 50), (26, 28), (50, 20), (74, 28), (96, 50), (74, 72), (50, 80), (26, 72)], WHITE)
    p.disc(50, 50, 22, p.m)
    p.disc(50, 50, 10, INK)
    p.disc(43, 42, 6, WHITE)


@layer
def eyebeams(p):
    p.poly([(36, 40), (100, 26), (100, 42), (36, 48)], p.l)
    p.poly([(36, 52), (100, 56), (100, 74), (36, 60)], p.l)
    p.poly([(4, 24), (34, 34), (42, 50), (34, 68), (4, 78)], SKIN)
    p.poly([(18, 38), (40, 40), (40, 48), (20, 48)], RED)
    p.poly([(18, 54), (40, 52), (40, 60), (20, 62)], RED)


@layer
def heart(p):
    p.disc(34, 38, 20, RED)
    p.disc(66, 38, 20, RED)
    p.poly([(15.5, 45), (84.5, 45), (50, 90)], RED)
    p.disc(30, 32, 6, WHITE)


@layer
def plus(p):
    p.rect(40, 16, 60, 84, WHITE, 3)
    p.rect(16, 40, 84, 60, WHITE, 3)


# ---- weapons ----

@layer
def sword(p):
    p.poly([(50, 2), (58, 14), (57, 66), (43, 66), (42, 14)], STEEL)
    p.poly([(50, 2), (58, 14), (57, 66), (50, 66)], WHITE)
    p.rect(28, 64, 72, 73, YELLOW, 3)
    p.rect(45, 72, 55, 92, WOOD, 2)
    p.disc(50, 93, 6, YELLOW)


@layer
def dagger(p):
    p.poly([(50, 6), (60, 26), (56, 58), (44, 58), (40, 26)], STEEL)
    p.poly([(50, 6), (60, 26), (56, 58), (50, 58)], WHITE)
    p.rect(34, 56, 66, 65, p.m, 3)
    p.rect(45, 64, 55, 88, p.d, 3)


@layer
def katana(p):
    p.curve(lambda t: (50 + 7 * math.sin(t * 3.0), 4 + t * 64), 7, STEEL)
    p.disc(51, 70, 10, YELLOW, 4)
    p.rect(46, 72, 55, 97, INK, 3)
    for y in (76, 83, 90):
        p.line([(47, y), (54, y + 3)], 2, RED)


@layer
def spear(p):
    p.line([(50, 34), (50, 98)], 6, WOOD)
    p.poly([(50, 0), (64, 24), (56, 40), (44, 40), (36, 24)], YELLOW)
    p.poly([(50, 0), (64, 24), (56, 40), (50, 40)], WHITE)
    p.rect(40, 38, 60, 45, p.m, 2)


@layer
def hammer(p):
    p.rect(44, 38, 56, 94, WOOD, 3)
    p.rect(14, 10, 86, 44, STEEL, 5)
    p.rect(22, 10, 30, 44, DARK)
    p.rect(70, 10, 78, 44, DARK)
    p.disc(50, 95, 6, STEEL)


@layer
def axe(p):
    p.line([(50, 10), (50, 96)], 8, WOOD)
    p.poly([(50, 16), (82, 4), (94, 32), (82, 58), (50, 44)], STEEL)
    p.poly([(82, 4), (94, 32), (82, 58), (86, 32)], WHITE)
    p.poly([(50, 20), (26, 14), (26, 42), (50, 40)], DARK)


@layer
def shield(p):
    p.poly([(50, 6), (86, 18), (82, 60), (50, 94), (18, 60), (14, 18)], p.m)
    p.poly([(50, 18), (74, 26), (71, 56), (50, 79), (29, 56), (26, 26)], p.l)
    p.poly([(50, 18), (74, 26), (71, 56), (50, 79)], mix(p.l, p.m, 0.4))


@layer
def capshield(p):
    for r, c in ((44, RED), (34, WHITE), (25, RED), (17, (40, 80, 180))):
        p.disc(50, 50, r, c)
    p.star(50, 50, 16, 0.4, 5, WHITE)


@layer
def runeshield(p):
    p.ring(50, 50, 45, 5, p.l)
    p.star(50, 50, 40, 0.72, 4, p.m, 0)
    p.star(50, 50, 40, 0.72, 4, p.m, 45)
    p.ring(50, 50, 28, 4, p.l)
    p.star(50, 50, 22, 0.45, 6, p.l)


@layer
def dome(p):
    p.poly([(6, 82)] + [(50 + 44 * math.cos(math.radians(a)), 78 - 66 * math.sin(math.radians(a))) for a in range(180, -1, -6)] + [(94, 82)],
           mix(p.l, p.m, 0.35))
    for a in (30, 60, 90, 120, 150):
        p.line([(50, 12), (50 + 44 * math.cos(math.radians(a)), 80)], 2.5, WHITE)
    p.arc(50, 78, 30, 180, 360, 2.5, WHITE, 40)
    p.disc(50, 82, 46, p.d, 8)


@layer
def bubble(p):
    p.disc(50, 50, 45, mix(p.l, p.m, 0.3))
    p.disc(50, 50, 37, mix(p.l, WHITE, 0.45))
    p.arc(50, 50, 30, 190, 260, 7, WHITE)


@layer
def barrier(p):
    for x, y in ((50, 18), (22, 34), (78, 34), (50, 50), (22, 66), (78, 66), (50, 82)):
        p.star(x, y, 17, 0.87, 3, p.l if (x + y) % 4 else p.m)
        p.poly([(x + 16 * math.cos(math.radians(a)), y + 16 * math.sin(math.radians(a))) for a in range(0, 360, 60)],
               p.l if x == 50 else p.m)


@layer
def pistol(p):
    p.poly([(4, 24), (92, 24), (92, 44), (52, 46), (50, 58), (34, 58), (28, 92), (6, 92), (14, 46), (4, 42)], DARK)
    p.rect(8, 27, 88, 33, STEEL)
    p.ring(42, 52, 9, 4, DARK)


@layer
def bow(p):
    p.arc(34, 50, 40, -75, 75, 7, ICE, 44)
    p.line([(44, 8), (44, 92)], 2, WHITE)
    p.line([(20, 50), (88, 50)], 5, STEEL)
    p.poly([(98, 50), (80, 40), (80, 60)], WHITE)


@layer
def missile(p):
    p.poly([(94, 50), (76, 36), (30, 36), (30, 64), (76, 64)], STEEL)
    p.poly([(94, 50), (76, 36), (68, 36), (68, 64), (76, 64)], RED)
    p.poly([(44, 36), (28, 18), (22, 36)], RED)
    p.poly([(44, 64), (28, 82), (22, 64)], RED)
    p.poly([(30, 40), (4, 50), (30, 60)], ORANGE)
    p.poly([(30, 45), (14, 50), (30, 55)], YELLOW)


@layer
def claws(p):
    for dx in (0, 24, 48):
        p.poly([(18 + dx, 4), (32 + dx, 8), (24 + dx, 94), (6 + dx, 70)], WHITE)
        p.poly([(26 + dx, 6), (32 + dx, 8), (24 + dx, 94), (18 + dx, 84)], p.l)


@layer
def clawhand(p):
    p.rect(20, 56, 66, 92, p.m, 10)
    for i in range(3):
        p.poly([(24 + i * 15, 58), (34 + i * 15, 58), (56 + i * 15, 4)], STEEL)
        p.poly([(29 + i * 15, 58), (34 + i * 15, 58), (56 + i * 15, 4)], WHITE)


@layer
def staff(p):
    p.line([(8, 92), (92, 8)], 8, STEEL)
    p.line([(4, 96), (18, 82)], 10, p.m)
    p.line([(82, 18), (96, 4)], 10, p.m)


@layer
def cards(p):
    for turn, c in ((-24, WHITE), (0, WHITE), (24, WHITE)):
        a = math.radians(turn)

        def at(x, y):
            return (50 + x * math.cos(a) - y * math.sin(a), 92 + x * math.sin(a) + y * math.cos(a))
        p.poly([at(-15, -80), at(15, -80), at(15, -30), at(-15, -30)], p.d)
        p.poly([at(-13, -78), at(13, -78), at(13, -32), at(-13, -32)], c)
        p.poly([at(0, -68), at(8, -55), at(0, -42), at(-8, -55)], RED)


@layer
def web(p):
    for a in range(0, 360, 45):
        p.line([(50, 50), (50 + 47 * math.cos(math.radians(a)), 50 + 47 * math.sin(math.radians(a)))], 3.5, WHITE)
    for r in (16, 29, 42):
        for a in range(0, 360, 45):
            x0, y0 = 50 + r * math.cos(math.radians(a)), 50 + r * math.sin(math.radians(a))
            x1, y1 = 50 + r * math.cos(math.radians(a + 45)), 50 + r * math.sin(math.radians(a + 45))
            mx, my = 50 + r * 0.76 * math.cos(math.radians(a + 22.5)), 50 + r * 0.76 * math.sin(math.radians(a + 22.5))
            p.line([(x0, y0), (mx, my), (x1, y1)], 3, WHITE)


@layer
def webline(p):
    p.line([(4, 96), (96, 4)], 5, WHITE)
    for t in (0.2, 0.4, 0.6, 0.8):
        x, y = 4 + 92 * t, 96 - 92 * t
        p.line([(x - 6, y - 6), (x + 6, y + 6)], 3, WHITE)


@layer
def spider(p):
    for s in (-1, 1):
        for y0, x1, y1, x2, y2 in ((40, 26, 22, 34, 4), (46, 34, 36, 46, 26), (54, 34, 62, 46, 74), (60, 26, 78, 32, 96)):
            p.line([(50, y0), (50 + s * x1, y1), (50 + s * x2, y2)], 5, INK if p.m[0] > 90 else p.d)
    p.disc(50, 38, 12, p.m)
    p.disc(50, 62, 15, p.m, 21)
    p.disc(45, 34, 4, WHITE)
    p.disc(55, 34, 4, WHITE)


@layer
def legs(p):
    for s in (-1, 1):
        for y0, x1, y1, x2, y2 in ((44, 22, 14, 44, 26), (52, 30, 34, 46, 54), (60, 26, 58, 40, 86)):
            p.line([(50, y0), (50 + s * x1, y1), (50 + s * x2, y2)], 6, YELLOW)
    p.poly([(34, 34), (66, 34), (60, 78), (40, 78)], p.m)
    p.disc(50, 24, 12, p.m)
    p.poly([(41, 20), (48, 25), (42, 28)], WHITE)
    p.poly([(59, 20), (52, 25), (58, 28)], WHITE)


# ---- energy ----

@layer
def beam(p):
    p.poly([(10, 44), (100, 22), (100, 78), (10, 56)], p.m)
    p.poly([(10, 46), (100, 36), (100, 64), (10, 54)], p.l)
    p.star(18, 50, 22, 0.5, 9, WHITE, 0, 0.2)


@layer
def bolt(p):
    p.poly([(60, 2), (22, 54), (44, 54), (30, 98), (80, 40), (56, 40), (76, 2)], YELLOW)
    p.poly([(60, 2), (22, 54), (32, 54), (66, 6)], WHITE)


@layer
def bolts(p):
    for x, y, s in ((4, 4, 0.55), (42, 0, 0.62), (28, 40, 0.58)):
        p.poly([(x + a * s, y + b * s) for a, b in ((60, 2), (22, 54), (44, 54), (30, 98), (80, 40), (56, 40), (76, 2))],
               p.l if x == 42 else YELLOW)


@layer
def orb(p):
    p.disc(50, 50, 40, p.m)
    p.disc(50, 50, 30, mix(p.m, p.l, 0.6))
    p.disc(50, 50, 18, WHITE)
    p.arc(50, 50, 35, 200, 280, 4, WHITE)


@layer
def orbs(p):
    for x, y, r in ((30, 34, 22), (72, 28, 16), (58, 70, 24)):
        p.disc(x, y, r, p.m)
        p.disc(x, y, r * 0.66, p.l)
        p.disc(x - r * 0.25, y - r * 0.25, r * 0.28, WHITE)


@layer
def nova(p):
    p.star(50, 50, 49, 0.5, 16, p.m, 0, 0.15)
    p.star(50, 50, 38, 0.55, 16, p.l, 11, 0.15)
    p.disc(50, 50, 16, WHITE)


@layer
def crack(p):
    p.poly([(2, 78), (98, 78), (90, 96), (10, 96)], STONE)
    p.line([(50, 76), (40, 84), (50, 90), (44, 97)], 4, INK)
    p.line([(50, 78), (70, 84), (66, 95)], 3.5, INK)
    p.line([(46, 80), (24, 86), (26, 95)], 3.5, INK)


@layer
def down(p):
    p.poly([(36, 6), (64, 6), (64, 42), (84, 42), (50, 80), (16, 42), (36, 42)], p.l)


@layer
def up(p):
    p.poly([(36, 94), (64, 94), (64, 48), (84, 48), (50, 8), (16, 48), (36, 48)], p.l)


@layer
def pull(p):
    p.curve(lambda t: (88 - 60 * t, 20 + 50 * math.sin(t * 2.2)), 9, p.l)
    p.poly([(12, 60), (42, 52), (34, 84)], p.l)


@layer
def rewind(p):
    p.arc(50, 50, 36, -60, 215, 9, p.l)
    p.poly([(4, 38), (40, 26), (30, 62)], p.l)


@layer
def ricochet(p):
    p.line([(4, 24), (48, 74), (92, 22)], 8, p.l)
    p.poly([(98, 8), (74, 20), (94, 38)], p.l)
    p.star(48, 78, 18, 0.5, 8, YELLOW)


@layer
def sun(p):
    p.star(50, 50, 48, 0.62, 12, ORANGE)
    p.disc(50, 50, 27, YELLOW)
    p.disc(43, 43, 9, WHITE)


# ---- fire, ice, wind, earth ----

FLAME = [(50, 2), (62, 22), (78, 36), (84, 60), (74, 84), (50, 97), (26, 84), (16, 60), (24, 40), (34, 48), (36, 24)]


@layer
def flame(p):
    p.poly(FLAME, RED)
    p.poly([(50 + (x - 50) * 0.7, 97 + (y - 97) * 0.72) for x, y in FLAME], ORANGE)
    p.poly([(50 + (x - 50) * 0.4, 97 + (y - 97) * 0.44) for x, y in FLAME], YELLOW)


@layer
def firebird(p):
    for s in (-1, 1):
        p.poly([(50, 40), (50 + s * 20, 22), (50 + s * 48, 6), (50 + s * 42, 34), (50 + s * 46, 50), (50 + s * 32, 54), (50 + s * 34, 68),
                (50 + s * 14, 62)], ORANGE)
        p.poly([(50, 44), (50 + s * 20, 32), (50 + s * 36, 22), (50 + s * 26, 46), (50 + s * 10, 56)], YELLOW)
    p.poly([(42, 36), (58, 36), (62, 66), (70, 94), (50, 78), (30, 94), (38, 66)], RED)
    p.disc(50, 28, 11, YELLOW)
    p.poly([(50, 28), (62, 32), (52, 38)], RED)


@layer
def fireball(p):
    p.poly([(4, 8), (52, 26), (30, 32), (14, 34), (34, 48), (10, 60), (38, 72), (60, 60), (62, 34)], RED)
    p.poly([(16, 20), (56, 34), (34, 46), (44, 62), (60, 54)], ORANGE)
    p.disc(64, 60, 30, ORANGE)
    p.disc(66, 62, 21, YELLOW)
    p.disc(68, 64, 11, WHITE)


@layer
def firewall(p):
    for x, h in ((20, 0.72), (50, 1.0), (80, 0.8)):
        for k, c in ((1.0, RED), (0.68, ORANGE), (0.38, YELLOW)):
            p.poly([(x + (a - 50) * 0.5 * k, 96 + (b - 97) * h * k) for a, b in FLAME], c)


@layer
def snow(p):
    for a in range(0, 360, 60):
        r = math.radians(a)
        x, y = math.cos(r), math.sin(r)
        p.line([(50, 50), (50 + 45 * x, 50 + 45 * y)], 7, WHITE)
        for t in (22, 34):
            for s in (-1, 1):
                b = r + s * 0.8
                p.line([(50 + t * x, 50 + t * y), (50 + t * x + 12 * math.cos(b), 50 + t * y + 12 * math.sin(b))], 5, ICE)
    p.disc(50, 50, 8, ICE)


@layer
def spikes(p):
    for x, h, w in ((14, 40, 11), (32, 66, 13), (54, 88, 15), (76, 58, 13), (90, 34, 9)):
        p.poly([(x - w, 96), (x, 96 - h), (x + w, 96)], ICE)
        p.poly([(x, 96), (x, 96 - h), (x + w, 96)], WHITE)


@layer
def iceblock(p):
    p.poly([(16, 24), (30, 8), (90, 8), (90, 78), (76, 94), (16, 94)], ICE)
    p.poly([(16, 24), (76, 24), (76, 94), (16, 94)], mix(ICE, WHITE, 0.4))
    p.poly([(76, 24), (90, 8), (90, 78), (76, 94)], mix(ICE, INK, 0.25))
    p.line([(26, 40), (44, 34)], 4, WHITE)


@layer
def slide(p):
    p.curve(lambda t: (4 + 92 * t, 84 - 46 * t - 16 * math.sin(t * 6)), 15, ICE)
    p.curve(lambda t: (4 + 92 * t, 80 - 46 * t - 16 * math.sin(t * 6)), 4, WHITE)


@layer
def tornado(p):
    for i, (w, y) in enumerate(((44, 14), (36, 29), (28, 44), (20, 59), (13, 73), (7, 87))):
        x = 50 + 6 * math.sin(i * 1.4)
        p.disc(x, y, w, mix(p.l, WHITE, 0.3) if i % 2 else p.m, 9)
        p.disc(x, y - 2, w * 0.7, WHITE if i % 2 else p.l, 4)


@layer
def gust(p):
    for y, x1, r in ((30, 70, 12), (52, 82, 13), (74, 60, 11)):
        p.line([(6, y), (x1, y)], 7, p.l if y == 52 else WHITE)
        p.arc(x1, y - r, r, -180, 90, 7, p.l if y == 52 else WHITE)


@layer
def cloud(p):
    for x, y, r in ((28, 40, 20), (52, 28, 23), (74, 42, 19)):
        p.disc(x, y, r, (96, 104, 128))
    p.rect(14, 38, 90, 60, (96, 104, 128), 10)
    p.disc(46, 26, 10, (150, 160, 184))


@layer
def rain(p):
    for x, y in ((22, 68), (40, 78), (76, 68), (62, 82), (88, 80)):
        p.line([(x, y), (x - 5, y + 12)], 5, ICE)


@layer
def sprout(p):
    p.curve(lambda t: (50 + 6 * math.sin(t * 3.0), 96 - 58 * t), 8, GREEN)
    p.poly([(50, 50), (28, 46), (8, 20), (34, 20), (50, 36)], GREEN)
    p.poly([(52, 40), (62, 18), (92, 6), (88, 34), (64, 46)], mix(GREEN, WHITE, 0.35))
    p.line([(50, 48), (24, 28)], 2.5, mix(GREEN, INK, 0.5))
    p.line([(54, 40), (80, 18)], 2.5, mix(GREEN, INK, 0.5))


@layer
def roots(p):
    for x, k in ((22, 1.0), (50, -1.0), (78, 1.2)):
        p.curve(lambda t, x=x, k=k: (x + k * 12 * math.sin(t * 5.5), 96 - 84 * t), 10, WOOD)
        p.curve(lambda t, x=x, k=k: (x + k * 12 * math.sin(t * 5.5) - 2, 96 - 84 * t), 3, mix(WOOD, WHITE, 0.35))
        p.poly([(x, 40), (x + 16, 28), (x + 18, 42)], GREEN)


@layer
def dunes(p):
    p.poly([(0, 96), (0, 72), (22, 54), (42, 68), (64, 44), (86, 62), (100, 56), (100, 96)], (226, 184, 104))
    p.poly([(22, 54), (42, 68), (34, 96), (10, 96)], (190, 140, 66))
    p.poly([(64, 44), (86, 62), (80, 96), (54, 96)], (190, 140, 66))


@layer
def tomb(p):
    p.poly([(32, 4), (68, 4), (80, 26), (66, 96), (34, 96), (20, 26)], YELLOW)
    p.disc(50, 24, 12, (190, 140, 66))
    for y in (46, 58, 70, 82):
        p.line([(30, y), (70, y)], 4, p.m)


@layer
def rock(p):
    p.poly([(20, 28), (46, 8), (78, 16), (94, 48), (80, 82), (44, 94), (12, 74), (6, 46)], STONE)
    p.poly([(46, 8), (78, 16), (94, 48), (60, 40)], mix(STONE, WHITE, 0.35))
    p.poly([(12, 74), (44, 94), (80, 82), (56, 66)], mix(STONE, INK, 0.35))
    p.line([(30, 40), (42, 50), (36, 62)], 3.5, INK)


@layer
def bricks(p):
    for r in range(4):
        for k in range(-1, 3):
            x = k * 40 + (r % 2) * 20 - 4
            if min(96, x + 37) - max(4, x) < 6:
                continue
            p.rect(max(4, x), 10 + r * 21, min(96, x + 37), 28 + r * 21, p.m if (r + k) % 3 else mix(p.m, WHITE, 0.25), 2)


@layer
def magnet(p):
    p.arc(50, 46, 30, 180, 360, 20, RED)
    p.rect(10, 44, 30, 74, RED)
    p.rect(70, 44, 90, 74, RED)
    p.rect(10, 70, 30, 88, STEEL)
    p.rect(70, 70, 90, 88, STEEL)


@layer
def shards(p):
    for x, y, a in ((20, 24, 20), (52, 14, 40), (80, 32, 10), (34, 54, 60), (66, 58, 30), (22, 82, 45), (58, 88, 15), (86, 76, 70)):
        r = math.radians(a)
        c, s = math.cos(r), math.sin(r)
        p.poly([(x + 15 * c, y + 15 * s), (x - 6 * s, y + 6 * c), (x - 13 * c, y - 13 * s), (x + 6 * s, y - 6 * c)], STEEL)


# ---- magic, space and time ----

@layer
def portal(p):
    p.disc(50, 50, 46, p.m)
    p.disc(50, 50, 37, p.d)
    p.curve(lambda t: (50 + 34 * t * math.cos(t * 13), 50 + 34 * t * math.sin(t * 13)), 5, p.l, 70)
    for a in range(0, 360, 40):
        x, y = 50 + 46 * math.cos(math.radians(a)), 50 + 46 * math.sin(math.radians(a))
        p.star(x, y, 9, 0.45, 5, p.l, a)


@layer
def rainbow(p):
    for r, c in ((44, RED), (36, ORANGE), (28, YELLOW), (20, GREEN), (12, (50, 120, 230))):
        p.poly([(50 - r, 98), (50 - r * 0.55, 2), (50 + r * 0.55, 2), (50 + r, 98)], c)
    p.poly([(46, 98), (48, 2), (52, 2), (54, 98)], WHITE)


@layer
def hexagon(p):
    for r, c in ((47, p.m), (37, p.l), (28, p.m)):
        p.poly([(50 + r * math.cos(math.radians(a)), 50 + r * math.sin(math.radians(a))) for a in range(0, 360, 60)], c)


@layer
def runes(p):
    p.disc(50, 56, 47, p.d, 36)
    p.ring(50, 56, 47, 5, p.l, 36)
    p.ring(50, 56, 30, 4, p.m, 22)
    for i, (x, y) in enumerate(((50, 28), (78, 46), (68, 78), (32, 78), (22, 46))):
        p.line([(x - 4, y + 6), (x, y - 7), (x + 4, y + 6)], 3.5, WHITE)
        if i % 2:
            p.line([(x - 6, y), (x + 6, y)], 3, WHITE)
    p.star(50, 56, 15, 0.4, 5, p.l)


@layer
def gem(p):
    p.poly([(28, 10), (72, 10), (94, 38), (50, 94), (6, 38)], p.m)
    p.poly([(28, 10), (72, 10), (64, 38), (36, 38)], mix(p.l, WHITE, 0.4))
    p.poly([(6, 38), (36, 38), (50, 94)], mix(p.m, WHITE, 0.3))
    p.poly([(94, 38), (64, 38), (50, 94)], p.d)


def _stone(color):
    def draw(p):
        p.m, p.l, p.d = color, mix(color, WHITE, 0.6), mix(color, INK, 0.45)
        gem(p)
    return draw


LAYERS["gem_power"] = _stone((150, 60, 220))
LAYERS["gem_space"] = _stone((50, 120, 240))
LAYERS["gem_reality"] = _stone((224, 40, 48))
LAYERS["gem_soul"] = _stone((255, 140, 30))
LAYERS["gem_time"] = _stone((50, 190, 80))
LAYERS["gem_mind"] = _stone((255, 206, 50))


@layer
def clock(p):
    p.disc(50, 54, 42, p.m)
    p.disc(50, 54, 33, WHITE)
    p.rect(44, 2, 56, 14, STEEL, 2)
    for a in range(0, 360, 30):
        p.line([(50 + 27 * math.cos(math.radians(a)), 54 + 27 * math.sin(math.radians(a))),
                (50 + 30 * math.cos(math.radians(a)), 54 + 30 * math.sin(math.radians(a)))], 3, INK)
    p.line([(50, 54), (50, 32)], 5, INK)
    p.line([(50, 54), (66, 62)], 5, RED)


@layer
def ghost(p):
    p.poly([(20, 90), (20, 40)] + [(50 + 30 * math.cos(math.radians(a)), 40 - 34 * math.sin(math.radians(a))) for a in range(180, -1, -10)]
           + [(80, 90), (70, 78), (60, 92), (50, 78), (40, 92), (30, 78)], mix(p.l, WHITE, 0.55))
    p.disc(39, 40, 6, INK, 9)
    p.disc(61, 40, 6, INK, 9)


@layer
def book(p):
    p.poly([(6, 22), (48, 30), (48, 88), (6, 78)], p.m)
    p.poly([(94, 22), (52, 30), (52, 88), (94, 78)], p.d)
    p.poly([(12, 18), (49, 28), (49, 80), (12, 70)], (250, 240, 210))
    p.poly([(88, 18), (51, 28), (51, 80), (88, 70)], (232, 218, 182))
    for y in (34, 44, 54):
        p.line([(18, y - 3), (42, y + 4)], 3, p.d)
        p.line([(82, y - 3), (58, y + 4)], 3, p.d)


@layer
def goldcrown(p):
    p.poly([(10, 84), (6, 26), (28, 50), (50, 10), (72, 50), (94, 26), (90, 84)], YELLOW)
    p.rect(10, 74, 90, 88, ORANGE, 2)
    p.disc(50, 62, 8, RED)
    p.disc(28, 66, 5, (60, 140, 240))
    p.disc(72, 66, 5, (60, 140, 240))


@layer
def horns(p):
    for s in (-1, 1):
        for x, y in ((14, 6), (30, 0), (44, 18)):
            p.poly([(50 + s * (x * 0.4 + 4), 60), (50 + s * (x * 0.5 + 12), 56), (50 + s * (x + 4), y), (50 + s * x * 0.75, 34)], INK)
    p.poly([(28, 48), (72, 48), (66, 90), (50, 98), (34, 90)], SKIN)
    p.poly([(26, 44), (74, 44), (72, 62), (50, 56), (28, 62)], p.m)
    p.poly([(34, 64), (46, 67), (36, 71)], p.l)
    p.poly([(66, 64), (54, 67), (64, 71)], p.l)


@layer
def infinity(p):
    p.ring(28, 50, 23, 10, p.l)
    p.ring(72, 50, 23, 10, p.l)
    p.line([(41, 38), (59, 62)], 10, WHITE)


@layer
def code(p):
    p.rect(8, 12, 92, 88, (12, 26, 24), 6)
    for y, runs in ((24, ((16, 40), (46, 60))), (38, ((22, 34), (40, 78))), (52, ((22, 58), (64, 72))), (66, ((16, 30), (36, 52))), (78, ((16, 70),))):
        for a, b in runs:
            p.line([(a, y), (b, y)], 5, ORANGE if a == 22 else YELLOW if b > 60 else (90, 230, 150))
    p.poly([(70, 60), (82, 72), (70, 84), (58, 72)], RED)


@layer
def vortex(p):
    for k in range(3):
        p.curve(lambda t, k=k: (50 + 46 * t * math.cos(t * 5 + k * 2.09), 50 + 46 * t * math.sin(t * 5 + k * 2.09)), 9, p.l if k else WHITE)


# ---- machines and things ----

@layer
def reactor(p):
    p.disc(50, 50, 44, STEEL)
    p.disc(50, 50, 35, DARK)
    for a in range(0, 360, 45):
        p.arc(50, 50, 27, a + 6, a + 38, 8, p.l)
    p.disc(50, 50, 16, WHITE)


@layer
def drone(p):
    p.line([(18, 26), (82, 70)], 6, DARK)
    p.line([(82, 26), (18, 70)], 6, DARK)
    for x, y in ((18, 26), (82, 26), (18, 70), (82, 70)):
        p.disc(x, y, 16, mix(p.l, WHITE, 0.3), 7)
    p.disc(50, 48, 20, STEEL)
    p.disc(50, 48, 10, RED)
    p.disc(47, 45, 4, WHITE)


@layer
def redwing(p):
    p.poly([(50, 10), (60, 34), (98, 52), (62, 58), (58, 84), (50, 74), (42, 84), (38, 58), (2, 52), (40, 34)], RED)
    p.poly([(50, 10), (56, 40), (50, 70), (44, 40)], STEEL)


@layer
def wings(p):
    for s in (-1, 1):
        for i in range(5):
            p.poly([(50 + s * 6, 30 + i * 8), (50 + s * (48 - i * 6), 14 + i * 16), (50 + s * (40 - i * 6), 26 + i * 16), (50 + s * 6, 44 + i * 8)],
                   mix(p.m, WHITE, 0.15 * i))
    p.rect(42, 26, 58, 80, p.d, 6)


@layer
def animalwings(p):
    for s in (-1, 1):
        p.poly([(50, 40), (50 + s * 22, 12), (50 + s * 48, 14), (50 + s * 44, 42), (50 + s * 34, 38), (50 + s * 28, 62), (50 + s * 18, 52), (50, 72)], p.m)
        p.line([(50, 42), (50 + s * 46, 16)], 3, p.d)
        p.line([(50, 46), (50 + s * 28, 58)], 3, p.d)


@layer
def glasses(p):
    p.poly([(4, 32), (96, 32), (88, 60), (60, 62), (50, 48), (40, 62), (12, 60)], RED)
    p.line([(4, 34), (96, 34)], 6, INK)
    p.poly([(16, 40), (34, 40), (24, 54)], ORANGE)


@layer
def cassette(p):
    p.rect(6, 22, 94, 80, p.m, 6)
    p.rect(14, 28, 86, 50, WHITE, 2)
    p.disc(34, 62, 10, INK)
    p.disc(66, 62, 10, INK)
    p.disc(34, 62, 4, WHITE)
    p.disc(66, 62, 4, WHITE)


@layer
def notes(p):
    p.line([(24, 74), (24, 20), (72, 10), (72, 62)], 7, p.l)
    p.disc(16, 76, 12, p.l, 9)
    p.disc(64, 64, 12, p.l, 9)


@layer
def bag(p):
    p.poly([(36, 26), (64, 26), (88, 66), (76, 92), (24, 92), (12, 66)], WOOD)
    p.line([(34, 26), (66, 26)], 7, YELLOW)
    p.poly([(30, 6), (50, 16), (70, 6), (62, 24), (38, 24)], WOOD)
    p.disc(50, 64, 15, YELLOW)
    p.line([(50, 56), (50, 72)], 4, WOOD)


@layer
def taco(p):
    p.poly([(8, 62), (76, 18), (94, 36), (26, 84)], (222, 160, 78))
    p.disc(17, 73, 13, (222, 160, 78))
    p.disc(85, 27, 12, GREEN)
    p.disc(88, 24, 6, RED)
    p.line([(28, 58), (40, 74)], 3, (150, 96, 40))
    p.line([(46, 46), (58, 62)], 3, (150, 96, 40))


@layer
def bubblespeech(p):
    p.disc(50, 40, 44, WHITE, 32)
    p.poly([(22, 60), (48, 66), (14, 96)], WHITE)
    for x in (30, 50, 70):
        p.disc(x, 40, 6, p.m)


@layer
def crosshair(p):
    p.ring(50, 50, 38, 6, RED)
    for a in range(0, 360, 90):
        x, y = math.cos(math.radians(a)), math.sin(math.radians(a))
        p.line([(50 + 22 * x, 50 + 22 * y), (50 + 48 * x, 50 + 48 * y)], 6, RED)
    p.disc(50, 50, 6, RED)


@layer
def pin(p):
    p.poly([(22, 48), (78, 48), (50, 98)], RED)
    p.disc(50, 36, 31, RED)
    p.disc(50, 36, 13, WHITE)


@layer
def pointer(p):
    p.arc(50, 34, 30, 0, 360, 4, WHITE, 12)
    p.poly([(38, 40), (62, 40), (62, 66), (78, 66), (50, 96), (22, 66), (38, 66)], p.l)


@layer
def paw(p):
    p.disc(50, 66, 25, p.m, 21)
    for x, y in ((18, 40), (38, 20), (62, 20), (82, 40)):
        p.disc(x, y, 11, p.m, 14)


@layer
def nose(p):
    p.poly([(12, 30), (30, 8), (36, 28), (64, 28), (70, 8), (88, 30), (80, 66), (60, 92), (40, 92), (20, 66)], p.m)
    p.poly([(26, 42), (42, 48), (30, 54)], YELLOW)
    p.poly([(74, 42), (58, 48), (70, 54)], YELLOW)
    p.poly([(40, 70), (60, 70), (50, 82)], INK)


@layer
def scent(p):
    for x, c in ((22, GREEN), (50, YELLOW), (78, GREEN)):
        p.curve(lambda t, x=x: (x + 8 * math.sin(t * 9), 6 + 60 * t), 6, c)


@layer
def steps(p):
    for x, y in ((22, 78), (46, 58), (40, 30), (70, 14)):
        p.disc(x, y, 9, p.l, 13)
        p.disc(x + 1, y + 18, 6, p.l, 5)


@layer
def raven(p):
    p.poly([(96, 30), (74, 24), (60, 18), (48, 30), (4, 8), (20, 34), (8, 40), (30, 52), (20, 62), (46, 66), (30, 92), (56, 80), (72, 56), (78, 38)], (44, 42, 62))
    p.poly([(96, 30), (76, 26), (78, 36)], YELLOW)
    p.disc(68, 28, 3.5, WHITE)


@layer
def tail(p):
    p.curve(lambda t: (14 + 56 * t + 16 * math.sin(t * 6.3), 92 - 66 * t), 9, p.m)
    p.poly([(94, 6), (84, 42), (72, 30), (56, 24)], p.m)


@layer
def rope(p):
    p.curve(lambda t: (6 + 88 * t, 78 - 60 * t + 17 * math.sin(t * 9)), 8, p.m)
    p.curve(lambda t: (6 + 88 * t, 76 - 60 * t + 17 * math.sin(t * 9)), 3, p.l)
    p.star(92, 20, 12, 0.45, 6, YELLOW)


@layer
def bands(p):
    for y, a in ((26, 8), (46, -7), (66, 8), (84, -6)):
        p.line([(12, y - a), (88, y + a)], 10, RED)
        p.line([(12, y - a - 2), (88, y + a - 2)], 2.5, ORANGE)


@layer
def arm(p):
    p.curve(lambda t: (4 + 66 * t, 74 - 30 * t + 14 * math.sin(t * 9)), 13, p.m)
    p.rect(62, 22, 96, 58, mix(p.m, WHITE, 0.25), 9)
    for y in (31, 40, 49):
        p.line([(82, y), (95, y)], 2.5, INK)


@layer
def neck(p):
    p.curve(lambda t: (22 + 40 * t + 10 * math.sin(t * 7), 94 - 58 * t), 12, SKIN)
    p.disc(70, 26, 20, SKIN)
    p.arc(68, 20, 18, 180, 350, 9, WOOD)
    p.disc(76, 26, 3, INK)
    p.poly([(8, 98), (12, 84), (34, 84), (40, 98)], p.m)


@layer
def ball(p):
    p.disc(50, 50, 42, p.m)
    p.arc(50, 50, 30, 200, 280, 7, WHITE)
    p.disc(50, 50, 14, WHITE)
    p.line([(46, 56), (46, 44), (54, 44), (54, 56)], 3, p.m)
    p.line([(46, 50), (54, 50)], 3, p.m)


@layer
def rings(p):
    for x, y in ((30, 28), (70, 28), (50, 52), (26, 74), (74, 74)):
        p.ring(x, y, 19, 7, YELLOW, 15)
        p.ring(x, y, 16, 2, WHITE, 12)


@layer
def bigring(p):
    p.ring(50, 50, 44, 11, YELLOW)
    p.ring(50, 50, 40, 3, WHITE)


@layer
def cityface(p):
    """A palace of the mind."""
    p.poly([(10, 40), (50, 8), (90, 40)], p.l)
    p.rect(8, 82, 92, 94, p.l, 2)
    for x in (18, 38, 58, 78):
        p.rect(x - 3, 42, x + 7, 82, WHITE)
    p.disc(50, 28, 6, p.m)


@layer
def heat(p):
    p.disc(50, 22, 14, YELLOW)
    p.poly([(28, 40), (72, 40), (68, 96), (32, 96)], RED)
    p.poly([(36, 46), (64, 46), (60, 84), (40, 84)], ORANGE)
    p.poly([(43, 50), (57, 50), (54, 70), (46, 70)], YELLOW)


@layer
def twins(p):
    """One becomes another."""
    p.disc(28, 28, 12, p.d)
    p.poly([(12, 76), (14, 44), (42, 44), (44, 76)], p.d)
    p.disc(72, 28, 12, p.l)
    p.poly([(56, 76), (58, 44), (86, 44), (88, 76)], p.l)
    p.poly([(34, 84), (56, 84), (56, 76), (72, 88), (56, 100), (56, 92), (34, 92)], YELLOW)


@layer
def cap(p):
    """A pair of wings on a helmet: come to me."""
    p.poly([(4, 40), (66, 14), (66, 72), (4, 54)], p.l)
    p.rect(64, 10, 74, 78, p.m, 3)
    p.poly([(14, 56), (28, 58), (30, 84), (18, 84)], p.d)
    for y0, y1 in ((26, 18), (44, 44), (62, 70)):
        p.line([(82, y0), (96, y1)], 5, YELLOW)


@layer
def two(p):
    crowd2 = [(30, 34), (70, 34)]
    for x, y in crowd2:
        p.disc(x, y, 13, YELLOW)
        p.poly([(x - 17, 84), (x - 14, 52), (x + 14, 52), (x + 17, 84)], YELLOW if x > 50 else p.m)


# ---- the printing ----

def outline(img, width):
    """The ink round a layer."""
    alpha = img.getchannel("A")
    small = alpha.resize((S // 2, S // 2), Image.BILINEAR)
    fat = small.filter(ImageFilter.MaxFilter(width | 1)).filter(ImageFilter.GaussianBlur(0.8)).resize((S, S), Image.BILINEAR)
    ink = Image.new("RGBA", (S, S), INK + (0,))
    ink.putalpha(fat)
    return Image.alpha_composite(ink, img)


DOTS = None


def halftone(img):
    """Dots of shadow over the lower right of the drawing, bigger the lower they are."""
    global DOTS
    if DOTS is None:
        DOTS = Image.new("L", (S, S))
        d = ImageDraw.Draw(DOTS)
        step = 15
        for row in range(-1, S // step + 2):
            for col in range(-1, S // step + 2):
                x = col * step + (row % 2) * step / 2
                y = row * step
                far = (x * 0.45 + y) / (S * 1.45)
                r = max(0.0, (far - 0.45) * 13.0)
                if r > 0.6:
                    d.ellipse([x - r, y - r, x + r, y + r], fill=84)
    shade = Image.new("RGBA", (S, S), INK + (0,))
    shade.putalpha(ImageChops.multiply(DOTS, img.getchannel("A")))
    return Image.alpha_composite(img, shade)


BEHIND = {"star", "redstar", "glowstar", "speed", "fall", "halo", "waves", "puff", "night"}


def draw(spec, main, glow):
    out = Image.new("RGBA", (S, S))
    for word in spec.split():
        name, _, where = word.partition("@")
        pen = Pen(main, glow)
        LAYERS[name](pen)
        img = pen.img
        if where:
            v = [float(n) for n in where.split(",")] + [0.0]
            size = max(8, int(S * v[2]))
            piece = img
            if len(v) > 4:
                piece = piece.rotate(-v[3], Image.BICUBIC)
            piece = piece.resize((size, size), Image.LANCZOS)
            img = Image.new("RGBA", (S, S))
            x, y = int(v[0] * S / 100 - size / 2), int(v[1] * S / 100 - size / 2)
            whole = Image.new("RGBA", (S * 3, S * 3))
            whole.paste(piece, (S + x, S + y))
            img = whole.crop((S, S, S * 2, S * 2))
        out = Image.alpha_composite(out, halftone(outline(img, 5 if name in BEHIND else 7)))
    # (a margin, so that no outline is cut)
    small = out.resize((60, 60), Image.LANCZOS)
    done = Image.new("RGBA", (64, 64))
    done.paste(small, (2, 2))
    return done


def colours():
    """Every hero's two colours, from Power.java."""
    java = open(os.path.join(ROOT, "src/main/java/com/kolodkingal/enhanced/power/Power.java"), encoding="utf-8").read()

    def rgb(h):
        n = int(h, 16)
        return (n >> 16 & 255, n >> 8 & 255, n & 255)
    return {name.lower(): (rgb(a), rgb(b)) for name, a, b in re.findall(r"^    ([A-Z_]+)\(0x(\w+), 0x(\w+)\)", java, re.M)}


def pieces():
    """The menu's own: the rays behind the hero, the dots of the page, the star of a price, the lock and the tick."""
    rays = Image.new("RGBA", (512, 512), (255, 255, 255, 0))
    mask = Image.new("L", (512, 512))
    d = ImageDraw.Draw(mask)
    for i in range(16):
        a = math.radians(i * 22.5)
        b = math.radians(i * 22.5 + 11.25)
        d.polygon([(256, 256), (256 + 400 * math.cos(a), 256 + 400 * math.sin(a)), (256 + 400 * math.cos(b), 256 + 400 * math.sin(b))], fill=70)
    rays.putalpha(mask)
    rays.resize((256, 256), Image.LANCZOS).save(os.path.join(OUT, "ui_rays.png"))
    dots = Image.new("L", (256, 256))
    d = ImageDraw.Draw(dots)
    for row in range(9):
        for col in range(9):
            x, y = col * 32 + (row % 2) * 16, row * 32
            d.ellipse([x - 8, y - 8, x + 8, y + 8], fill=34)
    page = Image.new("RGBA", (256, 256), (255, 255, 255, 0))
    page.putalpha(dots)
    page.resize((64, 64), Image.LANCZOS).save(os.path.join(OUT, "ui_dots.png"))
    pen = Pen(YELLOW, WHITE)
    pen.star(50, 50, 47, 0.7, 13, YELLOW, 6, 0.18)
    outline(pen.img, 7).resize((64, 64), Image.LANCZOS).save(os.path.join(OUT, "ui_burst.png"))
    pen = Pen(YELLOW, WHITE)
    pen.arc(50, 40, 21, 180, 360, 11, STEEL)
    pen.line([(29, 40), (29, 52)], 11, STEEL)
    pen.line([(71, 40), (71, 52)], 11, STEEL)
    pen.rect(16, 46, 84, 92, YELLOW, 6)
    pen.disc(50, 64, 8, INK)
    pen.poly([(46, 66), (54, 66), (57, 82), (43, 82)], INK)
    halftone(outline(pen.img, 9)).resize((32, 32), Image.LANCZOS).save(os.path.join(OUT, "ui_lock.png"))
    pen = Pen(GREEN, WHITE)
    pen.disc(50, 50, 42, (74, 176, 60))
    pen.line([(28, 52), (44, 68), (74, 34)], 13, WHITE)
    outline(pen.img, 9).resize((32, 32), Image.LANCZOS).save(os.path.join(OUT, "ui_check.png"))


def main():
    os.makedirs(OUT, exist_ok=True)
    table = json.load(open(os.path.join(ROOT, "tools/comic_icons.json"), encoding="utf-8"))
    look = colours()
    # The witches of the spellbooks (Spellbook.java) and of the Demiurge's gift: their levels are upgrades too.
    magic = {"ethereal": ((0xA6, 0x4D, 0xFF), (0xE6, 0xC8, 0xFF)), "eldritch": ((0xF2, 0x9A, 0x2E), (0xFF, 0xE0, 0xA8)),
             "green": ((0x3F, 0xBF, 0x4A), (0xC8, 0xF5, 0xA0)), "gift": ((0x5C, 0xC8, 0xFF), (0xCF, 0xEF, 0xFF))}
    only = sys.argv[1] if len(sys.argv) > 1 else None
    pieces()
    count = 0
    for hero, icons in table.items():
        if only and hero != only:
            continue
        for ability, spec in icons.items():
            draw(spec, *(magic[ability.split("_")[0]] if hero == "custom" else look[hero])).quantize(96, method=Image.FASTOCTREE).save(os.path.join(OUT, "%s_%s.png" % (hero, ability)))
            count += 1
    print(count, "symbols")


if __name__ == "__main__":
    main()
