"""Iceman (3.21): his two looks and their ice forms.

  film           X-Men films: the black leather suit (Eilon's photo of the X-Men suit): black leather with grey piping in a V
                 down the chest, the silver X at the collar and on the belt buckle, ribbed padding on the arms, black gloves
                 and boots; Bobby's face (fair, blue eyes, short spiky dark-blond hair). Wide (4 px) arms.
  animated       X-Men '97: outofspace2's skin (tools/iceman_pmc.png, from Planet Minecraft, the link Eilon sent) with the
                 films' face put on it (Eilon: "take the face from the first suit and put it on the second"); out of the ice
                 his arms and legs are the navy of his suit, his hands bare. Slim (3 px) arms, as the skin is.
  film_ice       the ice form of the films' look: his whole body ice, made of the '97 skin's ice (Eilon: "use his ice body
                 parts from the second skin for both"), on wide arms.
  animated_ice   the ice form of '97: outofspace2's skin itself.

Writes iceman_film(_ice).png and iceman_animated(_ice).png under textures/entity/suit/. Run from the repository root:
    python3 tools/gen_iceman.py
"""
import os
import random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = 'src/main/resources/assets/enhanced/textures/entity/suit/'

rnd = random.Random(2121)

ICE = [(0xCE, 0xE7, 0xEF), (0xB2, 0xD7, 0xE8), (0x8F, 0xC2, 0xE1), (0x66, 0xA9, 0xDE), (0xE1, 0xF1, 0xF5)]
SKIN = [(0xE9, 0xBC, 0x9A), (0xDA, 0xA8, 0x84), (0xF3, 0xCD, 0xAE), (0xC4, 0x92, 0x70)]
HAIR = [(0x9A, 0x74, 0x40), (0x7C, 0x5A, 0x2E), (0xBE, 0x96, 0x58), (0x5E, 0x42, 0x20)]
EYE_WHITE = (0xF4, 0xF6, 0xFA)
IRIS = (0x4A, 0x86, 0xC8)
BROW = (0x6A, 0x4C, 0x26)
LIPS = (0xC0, 0x7A, 0x6A)
LEATHER = [(0x1E, 0x1F, 0x24), (0x16, 0x17, 0x1B), (0x2C, 0x2E, 0x35), (0x0E, 0x0E, 0x11)]
PIPING = [(0x5A, 0x5E, 0x68), (0x46, 0x4A, 0x53), (0x74, 0x78, 0x82)]
SILVER = [(0xD2, 0xD6, 0xDC), (0xA8, 0xAE, 0xB6), (0xEE, 0xF0, 0xF3)]
NAVY = [(0x22, 0x26, 0x3C), (0x19, 0x1C, 0x2C), (0x2B, 0x30, 0x4C), (0x10, 0x12, 0x1C)]


def new():
    return Image.new('RGBA', (64, 64), (0, 0, 0, 0))


def px(im, x, y, c, a=255):
    im.putpixel((x, y), tuple(c[:3]) + (a,))


def fill(im, box, pal, noise=0.15):
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            px(im, x, y, pal[1] if noise and rnd.random() < noise else pal[0])


# ---- the faces of a 64x64 skin, as (x0, y0, x1, y1) ----

def head_faces(ox=0):
    return {'top': (8 + ox, 0, 16 + ox, 8), 'bottom': (16 + ox, 0, 24 + ox, 8), 'right': (0 + ox, 8, 8 + ox, 16),
            'front': (8 + ox, 8, 16 + ox, 16), 'left': (16 + ox, 8, 24 + ox, 16), 'back': (24 + ox, 8, 32 + ox, 16)}


def body_faces(oy=0):
    return {'top': (20, 16 + oy, 28, 20 + oy), 'bottom': (28, 16 + oy, 36, 20 + oy), 'right': (16, 20 + oy, 20, 32 + oy),
            'front': (20, 20 + oy, 28, 32 + oy), 'left': (28, 20 + oy, 32, 32 + oy), 'back': (32, 20 + oy, 40, 32 + oy)}


def rarm_faces(w, oy=0):
    return {'top': (44, 16 + oy, 44 + w, 20 + oy), 'bottom': (44 + w, 16 + oy, 44 + 2 * w, 20 + oy), 'right': (40, 20 + oy, 44, 32 + oy),
            'front': (44, 20 + oy, 44 + w, 32 + oy), 'left': (44 + w, 20 + oy, 48 + w, 32 + oy),
            'back': (48 + w, 20 + oy, 48 + 2 * w, 32 + oy)}


def larm_faces(w, ox=0):
    return {'top': (36 + ox, 48, 36 + w + ox, 52), 'bottom': (36 + w + ox, 48, 36 + 2 * w + ox, 52), 'right': (32 + ox, 52, 36 + ox, 64),
            'front': (36 + ox, 52, 36 + w + ox, 64), 'left': (36 + w + ox, 52, 40 + w + ox, 64),
            'back': (40 + w + ox, 52, 40 + 2 * w + ox, 64)}


def rleg_faces(oy=0):
    return {'top': (4, 16 + oy, 8, 20 + oy), 'bottom': (8, 16 + oy, 12, 20 + oy), 'right': (0, 20 + oy, 4, 32 + oy),
            'front': (4, 20 + oy, 8, 32 + oy), 'left': (8, 20 + oy, 12, 32 + oy), 'back': (12, 20 + oy, 16, 32 + oy)}


def lleg_faces(ox=0):
    return {'top': (20 + ox, 48, 24 + ox, 52), 'bottom': (24 + ox, 48, 28 + ox, 52), 'right': (16 + ox, 52, 20 + ox, 64),
            'front': (20 + ox, 52, 24 + ox, 64), 'left': (24 + ox, 52, 28 + ox, 64), 'back': (28 + ox, 52, 32 + ox, 64)}


def sides(faces):
    return [faces['right'], faces['front'], faces['left'], faces['back']]


# ---- Bobby's face (both looks) ----

def bobby_head():
    """The head, both layers (x 0-64, y 0-16): fair skin, blue eyes, short spiky dark-blond hair."""
    im = new()
    hf = head_faces()
    for box in hf.values():
        fill(im, box, SKIN, 0.1)
    # hair: the top, the back, the upper sides
    fill(im, hf['top'], HAIR, 0.3)
    x0, y0, x1, y1 = hf['back']
    fill(im, (x0, y0, x1, y0 + 6), HAIR, 0.3)
    for x in range(x0, x1):
        px(im, x, y0 + 6, HAIR[1] if x % 2 else SKIN[1])
    for side in ('right', 'left'):
        x0, y0, x1, y1 = hf[side]
        fill(im, (x0, y0, x1, y0 + 3), HAIR, 0.3)
        # short at the temples, back over the ear
        for x in range(x0, x1):
            back = (x - x0) >= 5 if side == 'right' else (x - x0) <= 2
            if back:
                px(im, x, y0 + 3, HAIR[1])
                px(im, x, y0 + 4, HAIR[0])
        ex = x0 + 4 if side == 'right' else x0 + 3
        px(im, ex, y0 + 4, SKIN[3])
        px(im, ex, y0 + 5, SKIN[1])
    # the face
    x0, y0 = hf['front'][:2]
    for x in range(x0, x0 + 8):
        px(im, x, y0, HAIR[0] if x % 3 else HAIR[2])
        px(im, x, y0 + 1, HAIR[1] if x in (x0, x0 + 7) else (HAIR[0] if x in (x0 + 1, x0 + 2, x0 + 5) else SKIN[2]))
    for x in range(x0 + 1, x0 + 7):
        px(im, x, y0 + 2, SKIN[2])
    # brows, eyes, nose, mouth
    for x in (x0 + 1, x0 + 2, x0 + 5, x0 + 6):
        px(im, x, y0 + 3, BROW)
    px(im, x0 + 1, y0 + 4, EYE_WHITE)
    px(im, x0 + 2, y0 + 4, IRIS)
    px(im, x0 + 5, y0 + 4, IRIS)
    px(im, x0 + 6, y0 + 4, EYE_WHITE)
    px(im, x0 + 3, y0 + 4, SKIN[0])
    px(im, x0 + 4, y0 + 4, SKIN[0])
    px(im, x0 + 3, y0 + 5, SKIN[1])
    px(im, x0 + 4, y0 + 5, SKIN[3])
    px(im, x0 + 3, y0 + 6, LIPS)
    px(im, x0 + 4, y0 + 6, LIPS)
    px(im, x0 + 2, y0 + 6, SKIN[1])
    px(im, x0 + 5, y0 + 6, SKIN[1])
    for x in range(x0, x0 + 8):
        px(im, x, y0 + 7, SKIN[1] if x in (x0, x0 + 7) else SKIN[0])
    px(im, x0, y0 + 5, SKIN[1])
    px(im, x0 + 7, y0 + 5, SKIN[1])
    # the hat layer: spikes of hair standing up over the top and the front
    hat = head_faces(32)
    x0, y0, x1, y1 = hat['top']
    for y in range(y0, y1):
        for x in range(x0, x1):
            if rnd.random() < 0.55:
                px(im, x, y, HAIR[2] if rnd.random() < 0.4 else HAIR[0])
    x0, y0 = hat['front'][:2]
    for x in range(x0, x0 + 8):
        if x % 2 == 0 or x in (x0 + 3,):
            px(im, x, y0, HAIR[2] if x % 4 == 0 else HAIR[0])
    for side in ('right', 'left', 'back'):
        x0, y0 = hat[side][:2]
        for x in range(x0, x0 + 8):
            if (x + (1 if side == 'back' else 0)) % 2 == 0:
                px(im, x, y0, HAIR[0] if x % 3 else HAIR[2])
    return im


# ---- the ice ----

def is_ice(c):
    r, g, b = c[:3]
    return b > r + 10 and r + g + b > 330


def iceify(im, box, seed=0):
    """Every pixel in the box that is not ice yet becomes ice (the '97 skin's own ice colours), with a few deeper cracks."""
    r = random.Random(seed)
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            c = im.getpixel((x, y))
            if c[3] == 0 or is_ice(c):
                continue
            t = r.random()
            col = ICE[0] if t < 0.35 else ICE[1] if t < 0.65 else ICE[2] if t < 0.85 else ICE[4] if t < 0.95 else ICE[3]
            px(im, x, y, col, c[3])


def slim_to_wide(src):
    """The '97 skin's slim (3 px) arms widened to 4 px (the middle column twice), both layers; the rest as it is."""
    out = src.copy()
    for oy, (rf_s, rf_w) in enumerate([(rarm_faces(3), rarm_faces(4)), (rarm_faces(3, 16), rarm_faces(4, 16))]):
        for box in rf_w.values():
            out.paste((0, 0, 0, 0), box)
        for name in rf_s:
            copy_face(src, out, rf_s[name], rf_w[name])
    for lf_s, lf_w in [(larm_faces(3), larm_faces(4)), (larm_faces(3, 16), larm_faces(4, 16))]:
        for box in lf_w.values():
            out.paste((0, 0, 0, 0), box)
        for name in lf_s:
            copy_face(src, out, lf_s[name], lf_w[name])
    return out


def copy_face(src, dst, s, d):
    sw, sh = s[2] - s[0], s[3] - s[1]
    dw = d[2] - d[0]
    cols = list(range(sw))
    if dw > sw:
        cols = [0, 1, 1, 2] if sw == 3 else cols + [sw - 1] * (dw - sw)
    for y in range(sh):
        for i, cx in enumerate(cols[:dw]):
            dst.putpixel((d[0] + i, d[1] + y), src.getpixel((s[0] + cx, s[1] + y)))


# ---- the looks ----

def film():
    im = new()
    im.alpha_composite(bobby_head(), (0, 0))
    bf = body_faces()
    for box in bf.values():
        fill(im, box, LEATHER, 0.18)
    # the V of grey piping down the chest, a panel either side, the collar with the silver X
    x0, y0 = bf['front'][:2]
    for i in range(5):
        px(im, x0 + i, y0 + 1 + i, PIPING[0])
        px(im, x0 + 7 - i, y0 + 1 + i, PIPING[0])
    for y in range(y0 + 6, y0 + 9):
        px(im, x0 + 2, y, PIPING[1])
        px(im, x0 + 5, y, PIPING[1])
    for x in range(x0 + 2, x0 + 6):
        px(im, x, y0, LEATHER[2])
    px(im, x0 + 3, y0 + 1, SILVER[0])
    px(im, x0 + 4, y0 + 1, SILVER[1])
    # the belt and the X buckle
    for x in range(x0, x0 + 8):
        px(im, x, y0 + 9, PIPING[1])
    for x in (x0 + 3, x0 + 4):
        px(im, x, y0 + 9, SILVER[2])
        px(im, x, y0 + 10, SILVER[1])
    px(im, x0 + 2, y0 + 10, SILVER[1])
    px(im, x0 + 5, y0 + 10, SILVER[1])
    for side in ('right', 'left', 'back'):
        sx0, sy0, sx1, _ = bf[side]
        for x in range(sx0, sx1):
            px(im, x, sy0 + 9, PIPING[1])
    bx0, by0 = bf['back'][:2]
    for y in range(by0 + 1, by0 + 8):
        px(im, bx0 + 3, y, PIPING[1] if y % 2 else LEATHER[2])
        px(im, bx0 + 4, y, LEATHER[3])
    # the arms: ribbed padding on the upper arm and forearm, black gloves
    for faces in (rarm_faces(4), larm_faces(4)):
        for box in faces.values():
            fill(im, box, LEATHER, 0.15)
        for box in sides(faces):
            x0, y0, x1, _ = box
            for row in (1, 3, 5, 8, 9):
                for x in range(x0, x1):
                    px(im, x, y0 + row, PIPING[1] if row != 9 else PIPING[0])
            for y in range(y0 + 10, y0 + 12):
                for x in range(x0, x1):
                    px(im, x, y, LEATHER[3])
        x0, y0, x1, y1 = faces['bottom']
        fill(im, (x0, y0, x1, y1), [LEATHER[3], LEATHER[1]])
    # the legs: black leather, a knee pad, boots
    for faces in (rleg_faces(), lleg_faces()):
        for box in faces.values():
            fill(im, box, LEATHER, 0.15)
        for box in sides(faces):
            x0, y0, x1, _ = box
            for x in range(x0, x1):
                px(im, x, y0 + 5, PIPING[1])
                for y in range(y0 + 9, y0 + 12):
                    px(im, x, y, LEATHER[3] if y < y0 + 11 else (0x08, 0x08, 0x0A))
        x0, y0 = faces['front'][:2]
        px(im, x0 + 1, y0 + 6, PIPING[2])
        px(im, x0 + 2, y0 + 6, PIPING[2])
        x0, y0, x1, y1 = faces['bottom']
        fill(im, (x0, y0, x1, y1), [(0x08, 0x08, 0x0A), LEATHER[3]])
    # the jacket's collar stands up a little (the body's outer layer)
    bo = body_faces(16)
    x0, y0 = bo['front'][:2]
    for x in range(x0 + 1, x0 + 7):
        if x not in (x0 + 3, x0 + 4):
            px(im, x, y0, LEATHER[2])
    return im


def animated_ice(pmc):
    return pmc.copy()


def animated(pmc):
    """The '97 suit with Bobby's own face: the ice of his arms and legs is the navy of the suit, his hands bare."""
    im = pmc.copy()
    im.paste((0, 0, 0, 0), (0, 0, 64, 16))
    im.alpha_composite(bobby_head(), (0, 0))
    for faces, w in ((rarm_faces(3), 3), (larm_faces(3), 3)):
        for box in faces.values():
            x0, y0, x1, y1 = box
            for y in range(y0, y1):
                for x in range(x0, x1):
                    c = im.getpixel((x, y))
                    if c[3] and is_ice(c):
                        hand = box in sides(faces) and y >= y0 + 10 or box == faces['bottom']
                        px(im, x, y, SKIN[0] if hand and (x + y) % 4 else SKIN[1] if hand else NAVY[0] if (x * 7 + y) % 5 else NAVY[2])
    for faces in (rleg_faces(), lleg_faces()):
        for box in faces.values():
            x0, y0, x1, y1 = box
            for y in range(y0, y1):
                for x in range(x0, x1):
                    c = im.getpixel((x, y))
                    if c[3] and is_ice(c):
                        boot = box in sides(faces) and y >= y0 + 9 or box == faces['bottom']
                        px(im, x, y, NAVY[3] if boot else NAVY[0] if (x * 3 + y) % 6 else NAVY[2])
    # the outer layers' ice edges (the sleeves and trouser cuffs of the '97 skin) go navy too
    for box in [(0, 32, 16, 48), (16, 32, 40, 48), (40, 32, 56, 48), (0, 48, 16, 64), (48, 48, 64, 64)]:
        x0, y0, x1, y1 = box
        for y in range(y0, y1):
            for x in range(x0, x1):
                c = im.getpixel((x, y))
                if c[3] and is_ice(c):
                    px(im, x, y, NAVY[2], c[3])
    return im


def film_ice(pmc):
    """The films' look as ice: the '97 skin's ice everywhere (its suit iced over), on wide arms."""
    im = slim_to_wide(pmc)
    for i, box in enumerate([(16, 16, 40, 32), (0, 16, 16, 32), (16, 48, 32, 64), (32, 48, 48, 64), (40, 16, 56, 32),
                             (0, 32, 64, 48), (0, 48, 16, 64), (48, 48, 64, 64)]):
        iceify(im, box, seed=i)
    return im


def main():
    pmc = Image.open(os.path.join(HERE, 'redrawn', 'iceman_97.png')).convert('RGBA')
    looks = {'iceman_film': film(), 'iceman_film_ice': film_ice(pmc), 'iceman_animated': animated(pmc),
             'iceman_animated_ice': animated_ice(pmc)}
    for name, im in looks.items():
        im.save(os.path.join(OUT, name + '.png'))
        print('wrote', name)


if __name__ == '__main__':
    main()
