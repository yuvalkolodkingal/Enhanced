"""Latveria's people (3.29): ten townsfolk in winter coats, four food-stall keepers in aprons and a Doombot, as 64x64
player skins drawn from scratch. The townsfolk look out with wide, frightened eyes (raised brows, a small mouth).
Run from the repository root:  python3 tools/doom/gen_latveria_people.py"""
import random

from PIL import Image

OUT = 'src/main/resources/assets/enhanced/textures/entity/asgardian/'

# the faces of each part of the skin: (x, y, w, h) of top, bottom, right, front, left, back
PARTS = {
    'head': {'top': (8, 0, 8, 8), 'bottom': (16, 0, 8, 8), 'right': (0, 8, 8, 8), 'front': (8, 8, 8, 8), 'left': (16, 8, 8, 8), 'back': (24, 8, 8, 8)},
    'body': {'top': (20, 16, 8, 4), 'bottom': (28, 16, 8, 4), 'right': (16, 20, 4, 12), 'front': (20, 20, 8, 12), 'left': (28, 20, 4, 12), 'back': (32, 20, 8, 12)},
    'rarm': {'top': (44, 16, 4, 4), 'bottom': (48, 16, 4, 4), 'right': (40, 20, 4, 12), 'front': (44, 20, 4, 12), 'left': (48, 20, 4, 12), 'back': (52, 20, 4, 12)},
    'rleg': {'top': (4, 16, 4, 4), 'bottom': (8, 16, 4, 4), 'right': (0, 20, 4, 12), 'front': (4, 20, 4, 12), 'left': (8, 20, 4, 12), 'back': (12, 20, 4, 12)},
    'lleg': {'top': (20, 48, 4, 4), 'bottom': (24, 48, 4, 4), 'right': (16, 52, 4, 12), 'front': (20, 52, 4, 12), 'left': (24, 52, 4, 12), 'back': (28, 52, 4, 12)},
    'larm': {'top': (36, 48, 4, 4), 'bottom': (40, 48, 4, 4), 'right': (32, 52, 4, 12), 'front': (36, 52, 4, 12), 'left': (40, 52, 4, 12), 'back': (44, 52, 4, 12)},
}
OVERLAY = {'head': (32, 0), 'body': (0, 16), 'rarm': (0, 16), 'rleg': (0, 16), 'lleg': (-16, 0), 'larm': (16, 0)}


def clamp(v):
    return max(0, min(255, int(v)))


def sh(c, k):
    return tuple(clamp(v * k) for v in c[:3])


class Skin:
    def __init__(self, seed):
        self.im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
        self.px = self.im.load()
        self.rnd = random.Random(seed)

    def paint(self, part, fn, overlay=False, noise=6):
        """fn(face, u, v, w, h) -> colour or None, for every pixel of every face of a part."""
        for face, (x, y, w, h) in PARTS[part].items():
            if overlay:
                dx, dy = OVERLAY[part]
                x, y = x + dx, y + dy
            for v in range(h):
                for u in range(w):
                    c = fn(face, u, v, w, h)
                    if c is None:
                        continue
                    n = self.rnd.randint(-noise, noise)
                    self.px[x + u, y + v] = (clamp(c[0] + n), clamp(c[1] + n), clamp(c[2] + n), 255)

    def save(self, name):
        self.im.save(OUT + name)


def townsman(seed, skin, hair, coat, trim, scarf, legs, hat, woman, apron=None):
    s = Skin(seed)
    boots = (44, 34, 28)

    def head(face, u, v, w, h):
        c = skin
        if face == 'top':
            return hair
        if face == 'bottom':
            return sh(skin, 0.8)
        if face == 'back':
            return hair if v < 7 or woman else sh(skin, 0.9)
        if face in ('right', 'left'):
            if v < 3 or (woman and v < 7 and ((face == 'right' and u < 3) or (face == 'left' and u > 4))):
                return hair
            if v == 4 and ((face == 'right' and u == 6) or (face == 'left' and u == 1)):
                return sh(skin, 0.8)
            return sh(skin, 0.95)
        # the front: hair, raised brows, wide frightened eyes, a small open mouth
        if v < 2 or (v == 2 and (u in (0, 7))) or (woman and u in (0, 7) and v < 6):
            return hair
        if v == 2:
            return sh(skin, 1.05)
        if v == 3 and u in (1, 2, 5, 6):
            return sh(hair, 0.8)
        if v in (4, 5) and u in (1, 2, 5, 6):
            if v == 4 and u in (1, 6):
                return (236, 236, 232)
            if v == 5 and u in (2, 5):
                return (236, 236, 232)
            return (40, 46, 52) if v == 4 else (64, 72, 80)
        if v == 5 and u in (3, 4):
            return sh(skin, 0.86)
        if v == 6 and u in (3, 4):
            return (92, 40, 40)
        if v == 7 and u in (3, 4):
            return sh(skin, 0.9)
        if not woman and v >= 6 and seed % 3 == 0:
            return sh(hair, 0.9) if u not in (3, 4) or v == 7 else c
        return c
    s.paint('head', head)

    def hatfn(face, u, v, w, h):
        if hat == 'fur':
            if face == 'top':
                return sh((112, 84, 60), 0.9 + 0.2 * ((u + v) % 2))
            if face == 'bottom':
                return None
            if v < 3:
                return sh((112, 84, 60), 0.85 + 0.25 * ((u * 3 + v) % 3 == 0))
            if v == 3 and face != 'front':
                return (96, 70, 50)
            return None
        if hat == 'cap':
            if face == 'top':
                return trim
            if face == 'bottom':
                return None
            if v < 2:
                return sh(trim, 0.9)
            return None
        if hat == 'scarf':
            if face == 'top':
                return scarf
            if face == 'bottom':
                return None
            if face == 'front':
                return scarf if v < 2 or ((u in (0, 7)) and v < 7) else None
            if face == 'back':
                return sh(scarf, 0.9) if v < 8 else None
            return sh(scarf, 0.95) if v < 7 else None
        return None
    if hat:
        s.paint('head', hatfn, overlay=True, noise=4)

    def body(face, u, v, w, h):
        c = coat
        if face == 'top':
            return scarf
        if face == 'bottom':
            return sh(coat, 0.7)
        if v < 2:
            return scarf if face != 'back' else sh(scarf, 0.9)
        if face == 'front':
            if apron and v >= 3 and 1 <= u <= 6:
                return apron if v > 3 else sh(apron, 0.85)
            if v == 7:
                return (54, 40, 30) if u not in (3, 4) else (180, 150, 80)
            if u in (3, 4):
                return sh(coat, 0.78) if v % 3 else (170, 150, 110)
            if v == 11:
                return trim
            return sh(c, 0.95 + 0.08 * (u % 2))
        if v == 7:
            return (54, 40, 30)
        if v == 11:
            return trim
        return sh(c, 0.9 if face in ('left', 'right') else 0.85)
    s.paint('body', body)

    def arm(face, u, v, w, h):
        if face == 'top':
            return coat
        if face == 'bottom':
            return sh(skin, 0.9)
        if v >= 11:
            return skin
        if v >= 9:
            return trim
        return sh(coat, 0.92 + 0.08 * (v % 3 == 0))
    s.paint('rarm', arm)
    s.paint('larm', arm)

    def leg(face, u, v, w, h):
        if face == 'top':
            return legs
        if face == 'bottom':
            return boots
        if v >= 8:
            return sh(boots, 1.0 + 0.15 * (v == 8))
        if woman:
            return sh(coat, 0.85) if v < 6 else sh(legs, 1.0)
        return sh(legs, 0.95 + 0.07 * (u % 2))
    s.paint('rleg', leg)
    s.paint('lleg', leg)

    # the coat's skirt over the legs (pants layer) and a collar of fur over the body (jacket layer)
    def skirt(face, u, v, w, h):
        if face in ('top', 'bottom'):
            return None
        if v < (8 if woman else 3):
            return sh(coat, 0.88) if face != 'front' or u != (3 if w == 4 else 0) else sh(coat, 0.75)
        return None
    s.paint('rleg', skirt, overlay=True, noise=4)
    s.paint('lleg', skirt, overlay=True, noise=4)

    def collar(face, u, v, w, h):
        if face in ('top', 'bottom'):
            return None
        if v < 2:
            return sh(trim, 1.0 + 0.2 * ((u + v) % 2))
        return None
    s.paint('body', collar, overlay=True, noise=4)
    return s


def doombot():
    """Doom's iron guard: dark gunmetal plates, the face a dark copy of Doom's mask with green eyes, a green emblem on
    the chest, heavy shoulders, plated boots."""
    s = Skin(404)
    metal = (66, 70, 76)
    dark = (34, 36, 40)
    light = (110, 116, 124)
    glow = (110, 255, 140)

    def head(face, u, v, w, h):
        if face in ('top', 'bottom'):
            return sh(metal, 0.9 + 0.2 * ((u + v) % 3 == 0))
        if face == 'front':
            mask = ["LLLLLLLL",
                    "LMMMMMML",
                    "MMMMMMMM",
                    "MggMMggM",
                    "MMMLLMMM",
                    "MMMLLMMM",
                    "MDMDMDMM",
                    "LMMMMMML"]
            ch = mask[v][u]
            return {'L': dark, 'M': (128, 134, 140), 'g': glow, 'D': (20, 22, 24)}[ch]
        if v in (3, 4) and face in ('right', 'left') and u in (3, 4):
            return (40, 120, 70)
        return sh(metal, 0.85 + 0.15 * (v % 4 == 0))
    s.paint('head', head)

    def body(face, u, v, w, h):
        if face == 'front':
            if 2 <= v <= 6 and 2 <= u <= 5:
                r = abs(u - 3.5) + abs(v - 4)
                return glow if r < 1.2 else (40, 120, 70) if r < 2.3 else dark
            if v == 7 or v == 8:
                return dark if u not in (3, 4) else light
            if u in (0, 7):
                return sh(metal, 0.8)
            return sh(metal, 1.0 + 0.15 * (v % 4 == 0))
        if face == 'back':
            return dark if 3 <= u <= 4 and 2 <= v <= 9 else sh(metal, 0.9)
        return sh(metal, 0.85 + 0.1 * (v % 3 == 0))
    s.paint('body', body)

    def arm(face, u, v, w, h):
        if v <= 3:
            return sh(light, 0.95 + 0.1 * ((u + v) % 2))
        if v >= 10:
            return dark
        if v in (6, 7):
            return dark
        return sh(metal, 1.0 + 0.1 * (u % 2))
    s.paint('rarm', arm)
    s.paint('larm', arm)

    def leg(face, u, v, w, h):
        if v >= 9:
            return dark
        if v in (4, 5):
            return light if face == 'front' else dark
        return sh(metal, 0.95 + 0.1 * (u % 2))
    s.paint('rleg', leg)
    s.paint('lleg', leg)

    # pauldrons on the sleeves
    def pauldron(face, u, v, w, h):
        if face == 'bottom':
            return None
        if face == 'top' or v < 3:
            return sh(light, 0.9 + 0.2 * ((u + v) % 2))
        return None
    s.paint('rarm', pauldron, overlay=True, noise=3)
    s.paint('larm', pauldron, overlay=True, noise=3)
    s.save('doombot.png')


SKINS = [(234, 196, 160), (214, 170, 130), (198, 150, 110), (240, 208, 178), (182, 132, 96)]
HAIRS = [(60, 40, 28), (34, 28, 24), (120, 84, 50), (150, 150, 150), (90, 60, 36), (200, 196, 190)]
COATS = [(108, 74, 48), (88, 84, 80), (70, 60, 52), (124, 96, 66), (60, 66, 72), (96, 62, 44), (82, 70, 58), (110, 104, 92)]
TRIMS = [(150, 120, 86), (60, 50, 40), (176, 160, 130), (40, 36, 34)]
SCARVES = [(140, 40, 40), (60, 90, 60), (170, 150, 110), (70, 70, 110), (120, 90, 50), (150, 60, 50)]
LEGS = [(60, 54, 48), (48, 44, 42), (84, 70, 54), (70, 66, 64)]
HATS = ['fur', 'cap', 'scarf', None, 'fur']


if __name__ == '__main__':
    r = random.Random(1229)
    for i in range(10):
        woman = i % 2 == 1
        hat = 'scarf' if woman and i % 4 == 1 else HATS[i % len(HATS)] if not woman else (None if i % 4 == 3 else 'fur')
        sk = townsman(100 + i, SKINS[r.randrange(len(SKINS))], HAIRS[i % len(HAIRS)], COATS[i % len(COATS)], TRIMS[i % len(TRIMS)],
                      SCARVES[i % len(SCARVES)], LEGS[i % len(LEGS)], hat, woman)
        sk.save('latverian_%d.png' % i)
    for i in range(4):
        woman = i % 2 == 0
        sk = townsman(300 + i, SKINS[(i * 2) % len(SKINS)], HAIRS[(i + 2) % len(HAIRS)], COATS[(i * 3) % len(COATS)], TRIMS[i % len(TRIMS)],
                      SCARVES[(i + 3) % len(SCARVES)], LEGS[i % len(LEGS)], 'scarf' if woman else 'cap', woman, apron=(226, 218, 196))
        sk.save('latverian_vendor_%d.png' % i)
    doombot()
    # a sheet of the fronts, to look at
    sheet = Image.new('RGBA', (15 * 20, 40), (150, 160, 172, 255))
    names = ['latverian_%d.png' % i for i in range(10)] + ['latverian_vendor_%d.png' % i for i in range(4)] + ['doombot.png']
    for k, n in enumerate(names):
        im = Image.open(OUT + n)
        x0 = k * 20 + 2
        sheet.paste(im.crop((8, 8, 16, 16)), (x0 + 4, 0))
        sheet.paste(im.crop((40, 8, 48, 16)), (x0 + 4, 0), im.crop((40, 8, 48, 16)))
        sheet.paste(im.crop((20, 20, 28, 32)), (x0 + 4, 8))
        sheet.paste(im.crop((44, 20, 48, 32)), (x0, 8))
        sheet.paste(im.crop((36, 52, 40, 64)), (x0 + 12, 8))
        sheet.paste(im.crop((4, 20, 8, 32)), (x0 + 4, 20))
        sheet.paste(im.crop((20, 52, 24, 64)), (x0 + 8, 20))
    sheet.resize((sheet.width * 4, sheet.height * 4), Image.NEAREST).save('/tmp/people_sheet.png')
    print('ok')
