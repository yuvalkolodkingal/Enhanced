#!/usr/bin/env python3
"""The three witches of Doctor Doom's court (Enhanced 3.29), as the film's costumes (Yuval's photo of them, 2026-12-20):
long hooded robes of green, purple and gold-orange that fall to the floor, a smooth metal face-mask with dark eye slits
(silver-gold, gunmetal, gold), a ribbed metal neck-piece, two round gold medallions on the shoulders with chains hung
between them across the chest, a belt with a twin-bar silver clasp, and metal clawed gauntlets.

Each suit comes masked (doom_witch_<colour>.png) and bare-faced under the hood (doom_witch_<colour>_bare.png). 64x64,
slim arms. Uses the box layout helpers of gen_witches.py.

Run: python3 tools/doom/gen_witches_film.py
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_witches as G  # noqa: E402

mix, shade = G.mix, G.shade

SUITS = {
    # robe: light, base, dark, deep; mask metal: light, base, dark
    "green": (((96, 206, 128), (36, 152, 86), (16, 96, 54), (6, 52, 30)),
              ((236, 228, 190), (196, 186, 146), (128, 118, 86))),
    "purple": (((160, 108, 222), (106, 52, 172), (66, 28, 122), (34, 14, 70)),
               ((196, 198, 206), (128, 130, 140), (72, 74, 84))),
    "orange": (((246, 196, 96), (212, 142, 44), (150, 92, 22), (86, 50, 10)),
               ((250, 222, 150), (210, 170, 90), (140, 104, 44))),
}
GOLD_L, GOLD, GOLD_D = (240, 210, 120), (200, 160, 74), (130, 98, 40)
SIL_L, SIL, SIL_D = (226, 228, 234), (170, 172, 180), (96, 98, 108)
SLIT = (10, 10, 12)


def draw(name, robe, metal, masked):
    light, base, dark, deep = robe
    m_l, m, m_d = metal
    s = G.Skin(hash(name) & 0xFFFF)
    n = s.noise

    # ---------------- head ----------------
    u, v, w, h = G.HEAD["front"]

    def mask(x, y, *_):
        # a smooth feminine face of metal, lit from her right; dark slits for eyes; a ridge of nose; closed lips
        t = x / 7.0
        c = mix(m_l, m, 0.25 + 0.6 * t)
        if x in (0, 7):
            return n(mix(deep, (0, 0, 0), 0.4), 0.03)  # the hood's shadow round the mask
        if y == 0:
            c = mix(deep, (0, 0, 0), 0.3)
        elif y == 1:
            c = mix(m_l, m, 0.15 + 0.4 * t)  # the brow catches the light
        elif y == 3 and x in (1, 2, 5, 6):
            c = SLIT if x in (2, 5) else mix(m_d, SLIT, 0.7)
        elif y == 2 and x in (2, 5):
            c = mix(c, m_d, 0.35)  # the brow's shadow over the eye
        elif y == 4 and x in (3, 4):
            c = mix(c, m_l, 0.5) if x == 3 else mix(c, m_d, 0.4)  # the nose
        elif y == 6 and x in (3, 4):
            c = mix(c, m_d, 0.55)  # the lips
        elif y == 7:
            c = mix(m, m_d, 0.4 + 0.3 * t)
        return n(c, 0.008)

    def face(x, y, *_):
        if x in (0, 7) or y == 0:
            return n(mix(deep, (0, 0, 0), 0.4), 0.03)
        c = G.SKIN
        if y == 1:
            c = G.HAIR
        elif y == 2 and x in (1, 2, 5, 6):
            c = (58, 40, 44)
        elif y == 3:
            c = (236, 232, 228) if x in (1, 6) else (mix(base, light, 0.4) if x in (2, 5) else (G.SKIN_D if x in (3, 4) else G.SKIN))
        elif y == 4 and x == 3:
            c = G.SKIN_D
        elif y == 6 and x in (3, 4):
            c = (110, 34, 54)
        elif y == 7:
            c = G.SKIN_D
        return n(c, 0.02)

    s.fill(u, v, w, h, mask if masked else face)
    for side in ("right", "left", "back", "top", "bottom"):
        u, v, w, h = G.HEAD[side]
        s.fill(u, v, w, h, lambda x, y, *_: n(mix(dark, deep, 0.5), 0.06))
    # the hood (hat layer): deep folds of the robe, its rim framing the face
    for side in ("top", "right", "left", "back"):
        u, v, w, h = G.HAT[side]

        def hood(x, y, w_, h_, side=side):
            c = mix(base, dark, 0.2 + 0.5 * (y / 7.0))
            if side == "top":
                c = mix(light, base, 0.45 + 0.25 * ((x + 2 * y) % 3 == 0))
            elif side == "back":
                c = mix(base, deep, 0.2 + 0.5 * (y / 7.0))
                if x in (2, 5):
                    c = mix(c, deep, 0.35)  # folds
            else:
                rim = 7 if side == "right" else 0
                if x == rim:
                    c = mix(light, base, 0.3)  # the rim catches the light
                elif (x + 1) % 3 == 0:
                    c = mix(c, deep, 0.3)
            return n(c, 0.05)

        s.fill(u, v, w, h, hood)
    u, v, w, h = G.HAT["front"]
    for x in range(8):
        s.put(u + x, v, n(mix(light, base, 0.35), 0.04))
    for y in range(1, 8):
        s.put(u, v + y, n(mix(light, base, 0.45), 0.04))
        s.put(u + 7, v + y, n(mix(base, dark, 0.4), 0.04))

    # ---------------- body ----------------
    def torso(x, y, *_):
        fold = 0.12 if x in (1, 6) else 0.0
        c = mix(base, dark, 0.15 + 0.4 * abs(x - 3.5) / 3.5 + fold)
        if y == 0 and 2 <= x <= 5:
            c = SIL_L if x in (3, 4) else SIL  # the metal neck-piece
        if y == 1 and 3 <= x <= 4:
            c = SIL_D if x == 3 else SIL
        if y in (1, 2) and x in (0, 1, 6, 7):  # the shoulder medallions
            c = GOLD_L if (x, y) in ((0, 1), (6, 1)) else (GOLD_D if (x, y) in ((1, 2), (7, 2)) else GOLD)
        chain = {(1, 3), (2, 4), (3, 4), (4, 4), (5, 4), (6, 3), (1, 5), (2, 6), (3, 6), (4, 6), (5, 6), (6, 5)}
        if (x, y) in chain and y <= 7:
            c = GOLD if (x + y) % 2 else GOLD_D
        if y in (8, 9):
            c = mix(dark, deep, 0.35)  # the belt
            if x in (2, 5):
                c = SIL_L if y == 8 else SIL  # the twin bars of the clasp
            elif x in (3, 4):
                c = SIL_D
        if y >= 10:
            c = mix(base, dark, 0.25 + (0.3 if x in (2, 5) else 0.0))
        return n(c, 0.045)

    def back(x, y, *_):
        c = mix(base, dark, 0.3 + (0.25 if x in (2, 5) else 0.0))
        if y < 1:
            c = mix(dark, deep, 0.4)
        return n(c, 0.05)

    def flank(x, y, *_):
        c = mix(base, dark, 0.45 + (0.2 if x == 1 else 0.0))
        if y in (8, 9):
            c = mix(dark, deep, 0.4)
        return n(c, 0.05)

    for k, fn in (("front", torso), ("back", back), ("right", flank), ("left", flank)):
        u, v, w, h = G.BODY[k]
        s.fill(u, v, w, h, fn)
    for k in ("top", "bottom"):
        u, v, w, h = G.BODY[k]
        s.fill(u, v, w, h, lambda x, y, *_: n(dark, 0.05))
    # the jacket layer: the cloak over the shoulders and down the back, open at the front
    u, v, w, h = G.BODY_O["back"]
    for y in range(12):
        for x in range(8):
            c = mix(base, deep, 0.15 + 0.4 * (y / 11.0) + (0.2 if x in (1, 4, 6) else 0.0))
            s.put(u + x, v + y, n(c, 0.05))
    for k in ("right", "left"):
        u, v, w, h = G.BODY_O[k]
        for y in range(12):
            for x in range(4):
                s.put(u + x, v + y, n(mix(base, dark, 0.3 + 0.3 * (y / 11.0) + (0.15 if x == 2 else 0)), 0.05))
    u, v, w, h = G.BODY_O["front"]
    for y in range(12):
        for x in (0, 7):
            s.put(u + x, v + y, n(mix(light, base, 0.5) if x == 0 else mix(base, dark, 0.35), 0.05))
    u, v, w, h = G.BODY_O["top"]
    for y in range(h):
        for x in range(w):
            if x < 2 or x > 5 or y == 3:
                s.put(u + x, v + y, n(base, 0.05))

    # ---------------- arms: sleeves of the robe, clawed gauntlets of metal ----------------
    def arm(face_name):
        def fn(x, y, *_):
            lit = {"front": 0.1, "right": 0.35, "left": 0.35, "back": 0.5}.get(face_name, 0.3)
            if y < 8:
                c = mix(mix(light, base, 0.5), dark, lit + 0.04 * y)
                if (x + y) % 4 == 0:
                    c = mix(c, deep, 0.2)
            elif y == 8:
                c = SIL_D
            else:
                c = SIL_L if (x == 0 and y < 11) else SIL
                if y == 11:
                    c = SIL_D if x % 2 else SIL  # the claws
                if face_name == "front" and y == 10 and x == 1:
                    c = GOLD
            return n(c, 0.04)
        return fn

    for faces in (G.R_ARM, G.L_ARM):
        for k in ("front", "back", "right", "left"):
            u, v, w, h = faces[k]
            s.fill(u, v, w, h, arm(k))
        u, v, w, h = faces["top"]
        s.fill(u, v, w, h, lambda x, y, *_: n(base, 0.05))
        u, v, w, h = faces["bottom"]
        s.fill(u, v, w, h, lambda x, y, *_: n(SIL_D, 0.05))
    # the sleeves layer: the cloak hanging over the arm's outer side
    for faces, outer in ((G.R_ARM_O, "right"), (G.L_ARM_O, "left")):
        for k in (outer, "back"):
            u, v, w, h = faces[k]
            for y in range(9):
                for x in range(w):
                    s.put(u + x, v + y, n(mix(base, dark, 0.25 + 0.35 * (y / 8.0)), 0.05))

    # ---------------- legs: the gown falls to the floor ----------------
    def leg(face_name, right):
        def fn(x, y, *_):
            c = mix(base, dark, 0.2 + 0.35 * (y / 11.0))
            if face_name in ("right", "left", "back"):
                c = mix(c, deep, 0.2)
            if (x == (1 if right else 2)) and face_name == "front":
                c = mix(c, deep, 0.25)  # a fold
            if (x == (3 if right else 0)) and face_name == "front" and y < 10:
                c = mix(c, light, 0.2)
            if y == 11:
                c = mix(dark, deep, 0.5)  # the hem on the floor
            return n(c, 0.05)
        return fn

    for faces, right in ((G.R_LEG, True), (G.L_LEG, False)):
        for k in ("front", "back", "right", "left"):
            u, v, w, h = faces[k]
            s.fill(u, v, w, h, leg(k, right))
        u, v, w, h = faces["top"]
        s.fill(u, v, w, h, lambda x, y, *_: n(dark, 0.05))
        u, v, w, h = faces["bottom"]
        s.fill(u, v, w, h, lambda x, y, *_: n(deep, 0.05))
    # the gown's outer layer stands off the legs and flares to the floor
    for faces, right in ((G.R_LEG_O, True), (G.L_LEG_O, False)):
        for k in ("front", "right", "left", "back"):
            u, v, w, h = faces[k]
            for y in range(12):
                for x in range(w):
                    c = mix(base, dark, 0.15 + 0.4 * (y / 11.0))
                    if k != "front":
                        c = mix(c, deep, 0.2)
                    if (x + (0 if right else 2)) % 3 == 0:
                        c = mix(c, deep, 0.2)
                    if y == 11:
                        c = mix(dark, deep, 0.4)
                    s.put(u + x, v + y, n(c, 0.05))
    return s.im


def main():
    sheet = Image.new("RGBA", (6 * 18, 2 * 34), (60, 62, 70, 255))
    i = 0
    for colour, (robe, metal) in SUITS.items():
        for masked in (True, False):
            name = "doom_witch_" + colour + ("" if masked else "_bare")
            im = draw(name, robe, metal, masked)
            im.save(os.path.join(G.OUT, name + ".png"))
            sheet.alpha_composite(G.figure(im), (i * 18 + 1, 1))
            sheet.alpha_composite(G.figure(im, back=True), (i * 18 + 1, 35))
            i += 1
    sheet.resize((sheet.width * 6, sheet.height * 6), Image.NEAREST).save(os.path.join(G.HERE, "witches_film_preview.png"))


if __name__ == "__main__":
    main()
