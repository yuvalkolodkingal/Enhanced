#!/usr/bin/env python3
"""The three witches of Doctor Doom's court (Enhanced 3.29): dark sorceresses' suits in purple, green and orange.

Each suit comes twice: with the smooth black mask that shows no eyes (doom_witch_<colour>.png) and without it
(doom_witch_<colour>_bare.png). 64x64 player skins with slim (3-pixel) arms. Drawn here pixel by pixel:

  * a deep hood of the suit's colour, its rim turned back in black, framing the face;
  * the mask: one glossy black plate over the whole face, no eyes, a cold sheen down one side;
  * a high black collar with an emerald clasp (Doom's green: they serve him), a corset of the colour laced in black,
    ornate trims of dull gold, a sash of runes;
  * long black gloves to the elbow, sleeves of the colour with black runes;
  * a long skirt of the colour over the legs, slit, its hem dark and edged, black boots below.

Run: python3 tools/doom/gen_witches.py   (writes into src/main/resources/assets/enhanced/textures/entity/suit/ and a
x8 preview sheet next to this script)
"""
import os
import random
import zlib

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "..", "src", "main", "resources", "assets", "enhanced", "textures", "entity", "suit")

SUITS = {
    # base, light, dark, deepest
    "purple": ((122, 47, 208), (176, 112, 240), (70, 22, 130), (34, 10, 66)),
    "green": ((47, 158, 74), (110, 214, 120), (22, 92, 44), (10, 44, 22)),
    "orange": ((224, 118, 31), (255, 178, 90), (150, 66, 14), (72, 30, 8)),
}
BLACK = (14, 13, 17)
BLACK2 = (26, 24, 31)
BLACK3 = (40, 37, 46)
GOLD = (176, 142, 70)
GOLD_D = (112, 86, 38)
GOLD_L = (226, 196, 120)
EMERALD = (43, 217, 87)
EMERALD_L = (190, 255, 205)
EMERALD_D = (12, 100, 40)
SKIN = (222, 192, 172)
SKIN_D = (188, 152, 134)
SKIN_S = (160, 124, 110)
HAIR = (24, 18, 22)
HAIR_L = (52, 40, 48)


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def shade(c, f):
    return tuple(max(0, min(255, int(round(v * f)))) for v in c)


class Skin:
    def __init__(self, seed):
        self.im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        self.px = self.im.load()
        self.rnd = random.Random(seed)

    def put(self, x, y, c, a=255):
        self.px[x, y] = (c[0], c[1], c[2], a)

    def fill(self, x0, y0, w, h, fn):
        """fn(u, v, w, h) -> colour or None, u/v relative to the face."""
        for v in range(h):
            for u in range(w):
                c = fn(u, v, w, h)
                if c is not None:
                    self.put(x0 + u, y0 + v, c[:3], c[3] if len(c) > 3 else 255)

    def noise(self, c, amount=0.06):
        f = 1.0 + (self.rnd.random() - 0.5) * 2 * amount
        return shade(c, f)


# ---- the faces of the boxes (u0, v0 of each face; w, h) ----

def head_faces():
    return {"top": (8, 0, 8, 8), "bottom": (16, 0, 8, 8), "right": (0, 8, 8, 8), "front": (8, 8, 8, 8),
            "left": (16, 8, 8, 8), "back": (24, 8, 8, 8)}


def offset(faces, dx, dy):
    return {k: (u + dx, v + dy, w, h) for k, (u, v, w, h) in faces.items()}


def box_faces(x, y, w, h, d):
    """The faces of a box of width w, height h, depth d whose texture starts at x, y."""
    return {"top": (x + d, y, w, d), "bottom": (x + d + w, y, w, d), "right": (x, y + d, d, h),
            "front": (x + d, y + d, w, h), "left": (x + d + w, y + d, d, h), "back": (x + d + w + d, y + d, w, h)}


BODY = box_faces(16, 16, 8, 12, 4)
BODY_O = box_faces(16, 32, 8, 12, 4)
R_ARM = box_faces(40, 16, 3, 12, 4)
R_ARM_O = box_faces(40, 32, 3, 12, 4)
L_ARM = box_faces(32, 48, 3, 12, 4)
L_ARM_O = box_faces(48, 48, 3, 12, 4)
R_LEG = box_faces(0, 16, 4, 12, 4)
R_LEG_O = box_faces(0, 32, 4, 12, 4)
L_LEG = box_faces(16, 48, 4, 12, 4)
L_LEG_O = box_faces(0, 48, 4, 12, 4)
HEAD = head_faces()
HAT = offset(HEAD, 32, 0)


def draw(name, suit, masked):
    base, light, dark, deep = suit
    s = Skin(zlib.crc32(name.encode()))

    # ---------------- the head ----------------
    # The face (front of the head): the mask, or her face under the hood.
    u, v, w, h = HEAD["front"]

    def mask(x, y, w_, h_):
        # one glossy black plate, a cold sheen down her right side and over the brow; the faintest ridge of a nose
        c = BLACK
        if x == 1 and 1 <= y <= 6 or y == 1 and 2 <= x <= 5:
            c = BLACK3
        elif x == 2 and 2 <= y <= 5:
            c = BLACK2
        if x in (3, 4) and y in (4, 5):
            c = mix(BLACK, BLACK2, 0.6)
        if y == 7:
            c = mix(BLACK, deep, 0.3)
        return s.noise(c, 0.03)

    def face(x, y, w_, h_):
        # pale, high cheeks; dark brows, eyes lined in black with irises of her suit's colour, glowing faintly; dark lips
        c = SKIN
        if x in (0, 7):
            c = HAIR if y < 6 else SKIN_D  # her dark hair falls along her cheeks
        elif y <= 1:
            c = HAIR if y == 0 or x in (1, 6) else HAIR_L
        elif y == 2:
            c = SKIN_S if x in (1, 2, 5, 6) else SKIN  # the brows
            if x in (1, 2, 5, 6):
                c = (58, 40, 44)
        elif y == 3:
            if x in (1, 6):
                c = (240, 236, 232)
            elif x in (2, 5):
                c = mix(base, light, 0.55)
            else:
                c = SKIN_D if x in (3, 4) else SKIN
        elif y == 4:
            c = mix(SKIN, deep, 0.22) if x in (1, 2, 5, 6) else SKIN
            if x == 3:
                c = SKIN_D
        elif y == 5:
            c = SKIN_D if x in (1, 6) else SKIN
        elif y == 6:
            c = (104, 30, 52) if x in (3, 4) else (SKIN_D if x in (1, 6) else SKIN)
        elif y == 7:
            c = SKIN_D if x in (2, 3, 4, 5) else SKIN_S
        return s.noise(c, 0.02)

    s.fill(u, v, w, h, mask if masked else face)
    # The rest of the head: dark hair (seen at the sides under the hood), the mask's edge reaches the ears.
    for side in ("right", "left", "back", "top", "bottom"):
        u, v, w, h = HEAD[side]
        s.fill(u, v, w, h, lambda x, y, w_, h_: s.noise(HAIR if (x + y) % 5 else HAIR_L, 0.08))
    if masked:
        for side in ("right", "left"):
            u, v, w, h = HEAD[side]
            front_col = 7 if side == "right" else 0
            for y in range(1, 7):
                s.put(u + front_col, v + y, BLACK2)
    # The hood (hat layer): the colour all round, its rim turned back in black and edged in gold round the face.
    for side in ("top", "right", "left", "back"):
        u, v, w, h = HAT[side]

        def hood(x, y, w_, h_, side=side):
            t = y / 7.0
            c = mix(light if y < 2 else base, dark, t * 0.9)
            if side == "top":
                c = mix(base, light, 0.25 + 0.2 * ((x + y) % 3 == 0))
            if side == "back":
                c = mix(base, deep, 0.15 + 0.6 * t)
                if x in (3, 4) and y >= 3:
                    c = mix(c, deep, 0.5)  # the hood's seam
                if y == 7:
                    c = BLACK2
            if side in ("right", "left"):
                rim = 7 if side == "right" else 0
                if x == rim:
                    c = BLACK2 if y > 0 else BLACK3
                elif x == (6 if side == "right" else 1):
                    c = GOLD_D if y % 2 else GOLD
                if y == 7 and x != rim:
                    c = mix(dark, deep, 0.5)
            return s.noise(c, 0.05)

        s.fill(u, v, w, h, hood)
    # the hood's front: only its rim over the brow (the face shows through), a peak at the top
    u, v, w, h = HAT["front"]
    for x in range(8):
        s.put(u + x, v, BLACK2 if x not in (3, 4) else BLACK3)
        if x in (0, 7):
            for y in range(1, 8):
                s.put(u + x, v + y, BLACK2 if y < 7 else mix(dark, deep, 0.5))
    for x in (1, 6):
        s.put(u + x, v + 1, GOLD_D)
    s.put(u + 3, v + 1, GOLD)
    s.put(u + 4, v + 1, GOLD)

    # ---------------- the body ----------------
    def torso(x, y, w_, h_):
        # the corset: the colour, darker toward the sides, laced in black down the middle; the collar black
        side_dark = abs(x - 3.5) / 3.5
        c = mix(base, dark, 0.15 + 0.55 * side_dark)
        if y < 2:
            c = BLACK if y == 0 else BLACK2  # the high collar
            if y == 1 and x in (3, 4):
                c = EMERALD if x == 3 else EMERALD_D  # the clasp
            if y == 0 and x in (3, 4):
                c = GOLD_D
        if 2 <= y <= 3 and x in (0, 7):
            c = BLACK2  # the shoulders' black
        if y == 2 and 1 <= x <= 6:
            c = GOLD if x % 2 else GOLD_D  # the corset's top trim
        if 3 <= y <= 8 and x in (3, 4):
            c = BLACK if (y + x) % 2 else mix(light, base, 0.4)  # the lacing
        if y in (5, 6) and x in (1, 6):
            c = mix(c, light, 0.25)  # a sheen on the boning
        if y == 8:
            c = GOLD if x % 3 == 0 else GOLD_D  # the belt
            if x in (3, 4):
                c = EMERALD if x == 4 else GOLD_L
        if y >= 9:
            # the skirt begins: dark panels, a rune sash
            c = mix(base, deep, 0.35 + 0.1 * (x % 2))
            if y == 10 and x in (1, 3, 5, 7):
                c = BLACK2
        return s.noise(c, 0.05)

    def back(x, y, w_, h_):
        c = mix(base, dark, 0.35)
        if y < 2:
            c = BLACK2
        if 3 <= y <= 8 and x in (3, 4):
            c = mix(base, deep, 0.6)
        if y == 8:
            c = GOLD_D
        if y >= 9:
            c = mix(base, deep, 0.45)
        return s.noise(c, 0.05)

    def flank(x, y, w_, h_):
        c = mix(base, dark, 0.55)
        if y < 2:
            c = BLACK2
        if y == 8:
            c = GOLD_D
        if y >= 9:
            c = mix(base, deep, 0.5)
        return s.noise(c, 0.05)

    for k, fn in (("front", torso), ("back", back), ("right", flank), ("left", flank)):
        u, v, w, h = BODY[k]
        s.fill(u, v, w, h, fn)
    for k in ("top", "bottom"):
        u, v, w, h = BODY[k]
        s.fill(u, v, w, h, lambda x, y, w_, h_: s.noise(BLACK2, 0.05))
    # the jacket layer: black shoulder mantles with an edge of the colour, and the sash of runes
    u, v, w, h = BODY_O["front"]
    for y in range(0, 3):
        for x in (0, 1, 6, 7):
            if y == 2 and x in (1, 6):
                continue
            s.put(u + x, v + y, BLACK if y < 2 else mix(base, light, 0.3))
    for x in range(8):
        if x % 2 == 0:
            s.put(u + x, v + 10, mix(EMERALD_D, BLACK, 0.3))
    u, v, w, h = BODY_O["back"]
    for y in range(0, 12):
        for x in range(8):
            # a short black cape-back from the shoulders
            if y < 7:
                c = BLACK if y < 6 else mix(base, light, 0.25)
                s.put(u + x, v + y, s.noise(c, 0.05))
    for x in range(1, 7, 2):
        s.put(u + x, v + 3, mix(base, BLACK, 0.4))  # runes stitched in the colour
    for k in ("right", "left"):
        u, v, w, h = BODY_O[k]
        for y in range(0, 3):
            for x in range(4):
                s.put(u + x, v + y, BLACK if y < 2 else mix(base, light, 0.3))
    u, v, w, h = BODY_O["top"]
    for y in range(h):
        for x in range(w):
            if x < 2 or x > 5:
                s.put(u + x, v + y, BLACK)

    # ---------------- the arms (slim) ----------------
    def arm(face_name):
        def fn(x, y, w_, h_):
            # the sleeve: the colour from the shoulder to the elbow, lit from the front; long black gloves below
            if y < 5:
                lit = {"front": 0.15, "right": 0.45, "left": 0.45, "back": 0.6}.get(face_name, 0.4)
                c = mix(mix(light, base, 0.55), dark, lit + 0.07 * y)
                if y == 0:
                    c = BLACK2
                if face_name == "front" and y == 3 and x == 1:
                    c = mix(c, BLACK, 0.6)  # a rune
            elif y == 5:
                c = GOLD if x % 2 == 0 else GOLD_D  # the glove's cuff
            else:
                c = BLACK if (x + y) % 5 else BLACK2
                if y == 11:
                    c = BLACK3  # the fingers' sheen
                if face_name == "front" and y == 7 and x == 1:
                    c = EMERALD_D  # a ring of Latveria
            return s.noise(c, 0.04)
        return fn

    for faces in (R_ARM, L_ARM):
        for k in ("front", "back", "right", "left"):
            u, v, w, h = faces[k]
            s.fill(u, v, w, h, arm(k))
        u, v, w, h = faces["top"]
        s.fill(u, v, w, h, lambda x, y, w_, h_: s.noise(BLACK2, 0.05))
        u, v, w, h = faces["bottom"]
        s.fill(u, v, w, h, lambda x, y, w_, h_: s.noise(BLACK3, 0.05))
    # sleeves layer: a flared cuff of the colour over the glove
    for faces in (R_ARM_O, L_ARM_O):
        for k in ("front", "back", "right", "left"):
            u, v, w, h = faces[k]
            for x in range(w):
                s.put(u + x, v + 6, s.noise(mix(base, light, 0.2), 0.05))
                s.put(u + x, v + 7, s.noise(dark, 0.05))
            for x in range(w):
                s.put(u + x, v + 0, BLACK)  # the mantle over the shoulder
                s.put(u + x, v + 1, mix(base, light, 0.3))

    # ---------------- the legs: the long skirt and the boots ----------------
    def leg(face_name, right):
        def fn(x, y, w_, h_):
            # the skirt's panel down to the shin, the colour darkening to its hem; black boots under it
            c = mix(base, deep, 0.25 + 0.45 * (y / 11.0))
            if face_name in ("right", "left"):
                c = mix(c, deep, 0.25)
            # the slit at the front of the right leg: the black of the boot showing
            if face_name == "front" and right and x == 0 and y >= 4:
                c = BLACK2
            if face_name == "front" and ((x == 3 and right) or (x == 0 and not right)) and y < 9:
                c = mix(c, light, 0.18)  # the fold's light
            if y == 8:
                c = GOLD if (x + (0 if right else 1)) % 2 == 0 else GOLD_D  # the hem's trim
            if y == 9:
                c = mix(dark, BLACK, 0.4)
            if y >= 10:
                c = BLACK if y == 11 else BLACK2  # the boots
            return s.noise(c, 0.05)
        return fn

    for faces, right in ((R_LEG, True), (L_LEG, False)):
        for k in ("front", "back", "right", "left"):
            u, v, w, h = faces[k]
            s.fill(u, v, w, h, leg(k, right))
        u, v, w, h = faces["top"]
        s.fill(u, v, w, h, lambda x, y, w_, h_: s.noise(dark, 0.05))
        u, v, w, h = faces["bottom"]
        s.fill(u, v, w, h, lambda x, y, w_, h_: s.noise(BLACK, 0.05))
    # the skirt's outer layer: the panel stands off the leg a little, its edge ornate (pants layer)
    for faces, right in ((R_LEG_O, True), (L_LEG_O, False)):
        for k in ("front", "right", "left", "back"):
            u, v, w, h = faces[k]
            for y in range(0, 9):
                for x in range(w):
                    if k == "front" and right and x == 0 and y >= 3:
                        continue  # the slit stays open
                    c = mix(base, deep, 0.2 + 0.5 * (y / 8.0))
                    if k in ("right", "left"):
                        c = mix(c, deep, 0.2)
                    if y == 8:
                        c = GOLD if x % 2 == 0 else GOLD_D
                    if y == 7 and (x + y) % 2 == 0:
                        c = mix(c, BLACK, 0.5)  # a band of runes over the hem
                    s.put(u + x, v + y, s.noise(c, 0.05))
    return s.im


def figure(im, back=False):
    """A flat front (or back) view of the skin, base and outer layers, for looking at."""
    fig = Image.new("RGBA", (16, 32), (0, 0, 0, 0))
    k = "back" if back else "front"

    def blit(faces, at, mirror=False):
        u, v, w, h = faces[k]
        part = im.crop((u, v, u + w, v + h))
        if mirror:
            part = part.transpose(Image.FLIP_LEFT_RIGHT)
        fig.alpha_composite(part, at)

    order = [(HEAD, (4, 0)), (BODY, (4, 8)), (R_ARM, (1, 8) if not back else (12, 8)), (L_ARM, (12, 8) if not back else (1, 8)),
             (R_LEG, (4, 20) if not back else (8, 20)), (L_LEG, (8, 20) if not back else (4, 20))]
    outer = [(HAT, (4, 0)), (BODY_O, (4, 8)), (R_ARM_O, (1, 8) if not back else (12, 8)), (L_ARM_O, (12, 8) if not back else (1, 8)),
             (R_LEG_O, (4, 20) if not back else (8, 20)), (L_LEG_O, (8, 20) if not back else (4, 20))]
    for faces, at in order + outer:
        blit(faces, at)
    return fig


def main():
    os.makedirs(OUT, exist_ok=True)
    sheet = Image.new("RGBA", (64 * 8 * 3, 64 * 8 * 2), (40, 40, 40, 255))
    for i, (colour, suit) in enumerate(SUITS.items()):
        for j, masked in enumerate((True, False)):
            name = "doom_witch_" + colour + ("" if masked else "_bare")
            im = draw(name, suit, masked)
            im.save(os.path.join(OUT, name + ".png"))
            sheet.alpha_composite(im.resize((512, 512), Image.NEAREST), (i * 512, j * 512))
    sheet.save(os.path.join(HERE, "witches_preview.png"))
    figs = Image.new("RGBA", (16 * 12 * 6 + 60, 32 * 12), (70, 74, 80, 255))
    x = 0
    for colour, suit in SUITS.items():
        for masked in (True, False):
            im = draw("doom_witch_" + colour + ("" if masked else "_bare"), suit, masked)
            figs.alpha_composite(figure(im).resize((96, 192), Image.NEAREST), (x, 0))
            figs.alpha_composite(figure(im, True).resize((96, 192), Image.NEAREST), (x, 192))
            x += 106
    figs.save(os.path.join(HERE, "witches_figures.png"))


if __name__ == "__main__":
    main()
