"""Storm (3.20): her four looks, drawn after the reference pictures Eilon sent (our own pixel art, not copies).

  classic     the comics' white suit: gold trim down the chest and a gold belt, black side panels, red X discs on the
              shoulders, a big white mane, white eyes; a white cape edged in gold
  animated    X-Men '97: white suit with black panels and a yellow outline, yellow belt and wrist bands, white mohawk,
              white eyes; a big white cape edged in yellow
  film        X-Men (2000): black leather suit with silver piping, quilted shoulders, the X belt buckle and the X at the
              collar, long white hair with bangs; a long dark leather cape
  apocalypse  X-Men: Apocalypse (young Storm): silver-grey armoured top of vertical plates, bare shoulders with a grey arm
              guard, dark leggings, a white-blonde mohawk with an undercut and a braid, white eyes; no cape

Slim (3 px) arms. Writes the skins and capes under textures/entity/suit/. Run from the repository root:
    python3 tools/gen_storm.py
"""
import os
import random
from PIL import Image

OUT = 'src/main/resources/assets/enhanced/textures/entity/suit/'

rnd = random.Random(2026)

# ---- colours ----
SKIN_DARK = [(0x6E, 0x47, 0x30), (0x5E, 0x3C, 0x28), (0x82, 0x57, 0x3B), (0x4A, 0x2F, 0x1F)]
# the skin of Yuval's chosen face (tools/storm_face.png); the bare arms/hands of every look are recoloured to it
SKIN_FACE = [(0x88, 0x40, 0x25), (0x74, 0x34, 0x20), (0x9E, 0x4C, 0x2A), (0x60, 0x29, 0x1A)]
SKIN_LIGHT = [(0x9C, 0x6B, 0x4B), (0x88, 0x5C, 0x40), (0xAE, 0x7C, 0x5A), (0x70, 0x4A, 0x32)]
WHITE = [(0xF4, 0xF5, 0xF8), (0xE2, 0xE5, 0xEC), (0xC9, 0xCE, 0xD8), (0xAE, 0xB4, 0xC0)]
HAIR_W = [(0xF6, 0xF6, 0xF8), (0xE4, 0xE5, 0xEC), (0xCC, 0xCF, 0xDA), (0xB4, 0xB8, 0xC6)]
HAIR_B = [(0xF4, 0xEE, 0xD2), (0xE6, 0xDD, 0xB6), (0xD2, 0xC6, 0x98), (0xB8, 0xAA, 0x7C)]  # white-blonde
GOLD = [(0xF2, 0xC2, 0x3A), (0xD9, 0xA4, 0x26), (0xB8, 0x84, 0x18)]
YELLOW = [(0xFF, 0xDE, 0x2E), (0xF0, 0xC4, 0x14), (0xC8, 0x9C, 0x0C)]
BLACK = [(0x1C, 0x1D, 0x22), (0x14, 0x15, 0x19), (0x2A, 0x2C, 0x33), (0x0C, 0x0C, 0x0F)]
LEATHER = [(0x24, 0x24, 0x28), (0x1A, 0x1A, 0x1E), (0x34, 0x34, 0x3A), (0x10, 0x10, 0x13)]
SILVER = [(0xC4, 0xC8, 0xCF), (0xA6, 0xAB, 0xB4), (0xE0, 0xE3, 0xE8), (0x7E, 0x84, 0x8E)]
GREY = [(0x5C, 0x61, 0x6B), (0x4A, 0x4E, 0x57), (0x70, 0x76, 0x80), (0x38, 0x3B, 0x42)]
RED = [(0xD0, 0x22, 0x26), (0xA8, 0x16, 0x1A), (0xE8, 0x4A, 0x48)]
EYE_WHITE = (0xF6, 0xFA, 0xFF)
LIPS = (0x5A, 0x2A, 0x26)
LIPS_LIGHT = (0x8C, 0x4E, 0x48)
BROW = (0x2A, 0x1C, 0x14)
IRIS = (0x3A, 0x24, 0x18)


def new():
    return Image.new('RGBA', (64, 64), (0, 0, 0, 0))


def px(im, x, y, c, a=255):
    im.putpixel((x, y), tuple(c[:3]) + (a,))


def fill(im, box, pal, noise=0.15, weights=None):
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            c = pal[0]
            if noise and rnd.random() < noise:
                c = pal[1]
            px(im, x, y, c)


def vshade(im, box, pal):
    """A soft vertical shading: the top row lighter, the bottom row darker."""
    x0, y0, x1, y1 = box
    for x in range(x0, x1):
        if len(pal) > 2:
            px(im, x, y0, pal[2])
        px(im, x, y1 - 1, pal[-1] if len(pal) > 3 else pal[1])


def clear(im, box):
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            im.putpixel((x, y), (0, 0, 0, 0))


# ---- the parts of a 64x64 slim skin: (x, y) of each face, as (x0, y0, x1, y1) boxes ----

def head_faces(ox=0):
    return {'top': (8 + ox, 0, 16 + ox, 8), 'bottom': (16 + ox, 0, 24 + ox, 8), 'right': (0 + ox, 8, 8 + ox, 16),
            'front': (8 + ox, 8, 16 + ox, 16), 'left': (16 + ox, 8, 24 + ox, 16), 'back': (24 + ox, 8, 32 + ox, 16)}


def body_faces(oy=0):
    return {'top': (20, 16 + oy, 28, 20 + oy), 'bottom': (28, 16 + oy, 36, 20 + oy), 'right': (16, 20 + oy, 20, 32 + oy),
            'front': (20, 20 + oy, 28, 32 + oy), 'left': (28, 20 + oy, 32, 32 + oy), 'back': (32, 20 + oy, 40, 32 + oy)}


def rarm_faces(oy=0):
    return {'top': (44, 16 + oy, 47, 20 + oy), 'bottom': (47, 16 + oy, 50, 20 + oy), 'right': (40, 20 + oy, 44, 32 + oy),
            'front': (44, 20 + oy, 47, 32 + oy), 'left': (47, 20 + oy, 51, 32 + oy), 'back': (51, 20 + oy, 54, 32 + oy)}


def larm_faces(ox=0):
    return {'top': (36 + ox, 48, 39 + ox, 52), 'bottom': (39 + ox, 48, 42 + ox, 52), 'right': (32 + ox, 52, 36 + ox, 64),
            'front': (36 + ox, 52, 39 + ox, 64), 'left': (39 + ox, 52, 43 + ox, 64), 'back': (43 + ox, 52, 46 + ox, 64)}


def rleg_faces(oy=0):
    return {'top': (4, 16 + oy, 8, 20 + oy), 'bottom': (8, 16 + oy, 12, 20 + oy), 'right': (0, 20 + oy, 4, 32 + oy),
            'front': (4, 20 + oy, 8, 32 + oy), 'left': (8, 20 + oy, 12, 32 + oy), 'back': (12, 20 + oy, 16, 32 + oy)}


def lleg_faces(ox=0):
    return {'top': (20 + ox, 48, 24 + ox, 52), 'bottom': (24 + ox, 48, 28 + ox, 52), 'right': (16 + ox, 52, 20 + ox, 64),
            'front': (20 + ox, 52, 24 + ox, 64), 'left': (24 + ox, 52, 28 + ox, 64), 'back': (28 + ox, 52, 32 + ox, 64)}


def all_faces(faces, im, pal, noise=0.12):
    for box in faces.values():
        fill(im, box, pal, noise)


def side_boxes(faces):
    return [faces['right'], faces['front'], faces['left'], faces['back']]


def band(im, faces, row, pal, rows=1):
    """A band round a limb or the body, {@code row} rows down from the top of the side faces."""
    for box in side_boxes(faces):
        x0, y0, x1, _ = box
        for y in range(y0 + row, y0 + row + rows):
            for x in range(x0, x1):
                px(im, x, y, pal[0] if (x + y) % 5 else pal[1])


# ---- the head ----

def face(im, skin, eyes, hair, bangs=0, sides=True, top=True, brow_hair=False):
    """The head's base layer: skin all round, the face on the front, the hair on top/back/sides.

    eyes: 'white' (glowing white, as when her powers rise) or 'brown'."""
    hf = head_faces()
    all_faces(hf, im, skin, 0.06)
    fx0, fy0 = hf['front'][0], hf['front'][1]
    # brows (row 2), eyes (row 3), nose shade (row 4), lips (row 5), chin shade (row 7)
    for dx in (1, 2):
        px(im, fx0 + dx, fy0 + 2, BROW)
    for dx in (5, 6):
        px(im, fx0 + dx, fy0 + 2, BROW)
    if eyes == 'white':
        for dx in (1, 2, 5, 6):
            px(im, fx0 + dx, fy0 + 3, EYE_WHITE)
    else:
        px(im, fx0 + 1, fy0 + 3, EYE_WHITE)
        px(im, fx0 + 2, fy0 + 3, IRIS)
        px(im, fx0 + 5, fy0 + 3, IRIS)
        px(im, fx0 + 6, fy0 + 3, EYE_WHITE)
    px(im, fx0 + 0, fy0 + 3, skin[1])
    px(im, fx0 + 7, fy0 + 3, skin[1])
    px(im, fx0 + 3, fy0 + 4, skin[2])
    px(im, fx0 + 4, fy0 + 4, skin[1])
    px(im, fx0 + 3, fy0 + 5, LIPS)
    px(im, fx0 + 4, fy0 + 5, LIPS)
    px(im, fx0 + 3, fy0 + 6, LIPS_LIGHT if skin is SKIN_LIGHT else skin[1])
    px(im, fx0 + 4, fy0 + 6, LIPS_LIGHT if skin is SKIN_LIGHT else skin[1])
    for dx in range(8):
        px(im, fx0 + dx, fy0 + 7, skin[1])
    # cheek highlights
    px(im, fx0 + 1, fy0 + 4, skin[2])
    px(im, fx0 + 6, fy0 + 4, skin[2])
    if top:
        fill(im, hf['top'], hair, 0.25)
    for dx in range(8):
        for dy in range(bangs):
            px(im, fx0 + dx, fy0 + dy, hair[0] if (dx + dy) % 3 else hair[1])
    if sides:
        for key in ('right', 'left'):
            x0, y0, x1, y1 = hf[key]
            for x in range(x0, x1):
                for y in range(y0, y0 + 5):
                    px(im, x, y, hair[rnd.randrange(2)])
            # the hair sweeps further down at the back of each side
            back_cols = range(x0, x0 + 3) if key == 'right' else range(x1 - 3, x1)
            for x in back_cols:
                for y in range(y0 + 5, y1):
                    px(im, x, y, hair[rnd.randrange(2)])
        fill(im, hf['back'], hair, 0.3)


def mane_overlay(im, hair, long_back=True):
    """The hat layer: a big white mane (the comics), puffed round the head, longer at the back and sides."""
    hf = head_faces(32)
    fill(im, hf['top'], hair, 0.35)
    fill(im, hf['back'], hair, 0.35)
    for key in ('right', 'left'):
        x0, y0, x1, y1 = hf[key]
        for x in range(x0, x1):
            for y in range(y0, y1):
                # keep the ear area open near the front, the rest full
                front_edge = (x >= x1 - 2) if key == 'right' else (x < x0 + 2)
                if front_edge and y > y0 + 2:
                    continue
                px(im, x, y, hair[rnd.randrange(3)])
    # the fringe across the top of the front, with wisps
    fx0, fy0 = hf['front'][0], hf['front'][1]
    for dx in range(8):
        px(im, fx0 + dx, fy0, hair[rnd.randrange(2)])
    for dx in (0, 1, 6, 7):
        px(im, fx0 + dx, fy0 + 1, hair[0])
    for dx in (0, 7):
        for dy in range(2, 6):
            px(im, fx0 + dx, fy0 + dy, hair[rnd.randrange(2)])
    # a parting peak in the middle of the fringe
    px(im, fx0 + 3, fy0 + 1, hair[1])


def mohawk(im, hair, undercut_skin=None, braid=False):
    """A mohawk: a strip of hair over the middle of the head (base + raised hat layer); the sides shaved."""
    hf = head_faces()
    tx0, ty0 = hf['top'][0], hf['top'][1]
    for y in range(8):
        for dx in (2, 3, 4, 5):
            px(im, tx0 + dx, ty0 + y, hair[rnd.randrange(3)])
    # the front: the quiff over the forehead
    fx0, fy0 = hf['front'][0], hf['front'][1]
    for dx in (2, 3, 4, 5):
        px(im, fx0 + dx, fy0, hair[rnd.randrange(2)])
    # the back: a strip down the middle
    bx0, by0 = hf['back'][0], hf['back'][1]
    for y in range(0, 6):
        for dx in (2, 3, 4, 5):
            px(im, bx0 + dx, by0 + y, hair[rnd.randrange(3)])
    if undercut_skin:
        # the shaved sides: a faint stubble
        for key in ('right', 'left'):
            x0, y0, x1, y1 = hf[key]
            for x in range(x0, x1):
                for y in range(y0, y0 + 4):
                    if rnd.random() < 0.35:
                        px(im, x, y, undercut_skin[3])
    if braid:
        for y in range(5, 8):
            px(im, bx0 + 3, by0 + y, hair[2])
            px(im, bx0 + 4, by0 + y, hair[1])
    # the raised crest in the hat layer: on top, sweeping up and forward
    ho = head_faces(32)
    hx0, hy0 = ho['top'][0], ho['top'][1]
    for y in range(8):
        for dx in (2, 3, 4, 5):
            if rnd.random() < 0.92:
                px(im, hx0 + dx, hy0 + y, hair[rnd.randrange(3)])
    # the crest seen from the front (the hat layer's front, top rows) and from the sides
    hfx, hfy = ho['front'][0], ho['front'][1]
    for dx in (2, 3, 4, 5):
        px(im, hfx + dx, hfy, hair[0])
    px(im, hfx + 3, hfy + 1, hair[1])
    px(im, hfx + 4, hfy + 1, hair[0])
    for key in ('right', 'left'):
        x0, y0, x1, _ = ho[key]
        for x in range(x0, x1):
            px(im, x, y0, hair[rnd.randrange(2)])
    hbx, hby = ho['back'][0], ho['back'][1]
    for dx in (2, 3, 4, 5):
        px(im, hbx + dx, hby, hair[1])
        px(im, hbx + dx, hby + 1, hair[2])


def long_hair_back(im, hair, rows=6):
    """Long hair down the back: over the jacket layer's back, from the shoulders down {@code rows} rows."""
    bf = body_faces(16)
    x0, y0, x1, _ = bf['back']
    for y in range(y0, y0 + rows):
        for x in range(x0 + (1 if y >= y0 + rows - 1 else 0), x1 - (1 if y >= y0 + rows - 1 else 0)):
            px(im, x, y, hair[rnd.randrange(3)])
    # a ragged end
    for x in range(x0 + 1, x1 - 1):
        if rnd.random() < 0.5:
            px(im, x, y0 + rows, hair[2])
    # over the shoulders: the top of the jacket layer
    tx0, ty0, tx1, ty1 = bf['top']
    for x in range(tx0 + 1, tx1 - 1):
        for y in range(ty0 + 2, ty1):
            px(im, x, y, hair[rnd.randrange(2)])


# ---- the looks ----

def classic():
    im = new()
    face(im, SKIN_DARK, 'white', HAIR_W, bangs=1)
    mane_overlay(im, HAIR_W)
    long_hair_back(new(), HAIR_W, rows=7)   # drawn off-skin: Yuval's face has a mohawk, not long hair (keeps the noise the same)
    # the suit: white, with black side panels
    for faces in (body_faces(), rarm_faces(), larm_faces(), rleg_faces(), lleg_faces()):
        all_faces(faces, im, WHITE, 0.04)
    bf = body_faces()
    # black panels down the sides of the body and the outer legs
    for y in range(bf['right'][1] + 4, bf['right'][3]):
        for x in range(bf['right'][0], bf['right'][2]):
            px(im, x, y, BLACK[rnd.randrange(2)])
        for x in range(bf['left'][0], bf['left'][2]):
            px(im, x, y, BLACK[rnd.randrange(2)])
    fx0, fy0 = bf['front'][0], bf['front'][1]
    # the black panels curving in at the waist (front corners)
    for y in range(fy0 + 5, fy0 + 9):
        px(im, fx0, y, BLACK[0])
        px(im, fx0 + 7, y, BLACK[0])
    # gold collar and the gold line down the chest (offset, as in the comics)
    for dx in range(2, 6):
        px(im, fx0 + dx, fy0, GOLD[0])
    for y in range(fy0 + 1, fy0 + 8):
        px(im, fx0 + 4, y, GOLD[1] if y % 3 else GOLD[0])
    # the gold belt
    for dx in range(8):
        px(im, fx0 + dx, fy0 + 8, GOLD[0] if dx % 3 else GOLD[2])
    bx0, by0 = bf['back'][0], bf['back'][1]
    for dx in range(8):
        px(im, bx0 + dx, by0 + 8, GOLD[1])
    for key in ('right', 'left'):
        x0, y0, x1, _ = bf[key]
        for x in range(x0, x1):
            px(im, x, y0 + 8, GOLD[1])
    # under the belt: white briefs with black hips
    for y in range(fy0 + 9, fy0 + 12):
        px(im, fx0, y, BLACK[0])
        px(im, fx0 + 7, y, BLACK[0])
    # red X discs on the shoulders (front, top corners of the chest) - jacket layer for a raised look
    jf = body_faces(16)
    jx0, jy0 = jf['front'][0], jf['front'][1]
    for (cx, cy) in ((jx0 + 0, jy0 + 0), (jx0 + 6, jy0 + 0)):
        for dx in (0, 1):
            for dy in (0, 1):
                px(im, cx + dx, cy + dy, RED[0])
        px(im, cx + (0 if cx == jx0 else 1), cy, BLACK[0])
        px(im, cx + (1 if cx == jx0 else 0), cy + 1, BLACK[0])
    # the shoulders: white pads with the disc wrapping onto the arms' tops
    for faces in (rarm_faces(), larm_faces()):
        t = faces['top']
        fill(im, t, WHITE, 0)
        px(im, t[0] + 1, t[1] + 1, RED[0])
        px(im, t[0] + 1, t[1] + 2, RED[1])
        # gold bracelets (row 9) and white gloves
        band(im, faces, 9, GOLD)
        for box in side_boxes(faces):
            for x in range(box[0], box[2]):
                px(im, x, box[1] + 3, BLACK[0] if box is faces['back'] else WHITE[2])
    # legs: black inner stripe, white boots with a black cuff
    for faces, inner in ((rleg_faces(), 'left'), (lleg_faces(), 'right')):
        x0, y0, x1, y1 = faces[inner]
        for y in range(y0, y1 - 4):
            for x in range(x0, x1):
                px(im, x, y, BLACK[rnd.randrange(2)])
        outer = 'right' if inner == 'left' else 'left'
        x0, y0, x1, y1 = faces[outer]
        for y in range(y0, y0 + 4):
            for x in range(x0, x1):
                px(im, x, y, BLACK[0])
        band(im, faces, 7, BLACK)
        for box in side_boxes(faces):
            for x in range(box[0], box[2]):
                px(im, x, box[3] - 1, WHITE[3])
    return im


def animated():
    im = new()
    face(im, SKIN_DARK, 'white', HAIR_W, bangs=0, sides=False, top=False)
    mohawk(im, HAIR_W)
    for faces in (body_faces(), rarm_faces(), larm_faces(), rleg_faces(), lleg_faces()):
        all_faces(faces, im, WHITE, 0.03)
    bf = body_faces()
    fx0, fy0 = bf['front'][0], bf['front'][1]
    # black panels: curving stripes down the sides of the torso, outlined in yellow
    for (x, y0, y1) in ((fx0 + 0, 2, 9), (fx0 + 1, 3, 8), (fx0 + 7, 2, 9), (fx0 + 6, 3, 8)):
        for y in range(fy0 + y0, fy0 + y1):
            px(im, x, y, BLACK[0])
    for key in ('right', 'left'):
        x0, y0, x1, y1 = bf[key]
        for x in range(x0, x1):
            for y in range(y0 + 2, y0 + 9):
                px(im, x, y, BLACK[rnd.randrange(2)])
            px(im, x, y0 + 1, YELLOW[1])
    # the yellow outline of the collar and the V down to the chest
    px(im, fx0 + 3, fy0, YELLOW[0])
    px(im, fx0 + 4, fy0, YELLOW[0])
    px(im, fx0 + 2, fy0 + 1, YELLOW[1])
    px(im, fx0 + 5, fy0 + 1, YELLOW[1])
    # small red discs on the chest
    px(im, fx0 + 2, fy0 + 3, RED[0])
    px(im, fx0 + 5, fy0 + 3, RED[0])
    # yellow belt
    for dx in range(8):
        px(im, fx0 + dx, fy0 + 9, YELLOW[0] if dx not in (3, 4) else YELLOW[2])
    for key in ('right', 'left', 'back'):
        x0, y0, x1, _ = bf[key]
        for x in range(x0, x1):
            px(im, x, y0 + 9, YELLOW[1])
    # shoulders: white pads edged in black (jacket layer), yellow outline under them
    jf = body_faces(16)
    jx0, jy0 = jf['front'][0], jf['front'][1]
    for dx in (0, 1, 6, 7):
        px(im, jx0 + dx, jy0, WHITE[0])
    px(im, jx0 + 0, jy0 + 1, BLACK[0])
    px(im, jx0 + 7, jy0 + 1, BLACK[0])
    for faces in (rarm_faces(), larm_faces()):
        t = faces['top']
        fill(im, t, WHITE, 0)
        band(im, faces, 0, WHITE)
        band(im, faces, 1, BLACK)
        # yellow wrist bands, dark-skinned hands (no gloves)
        band(im, faces, 9, YELLOW)
        for box in side_boxes(faces):
            for x in range(box[0], box[2]):
                for y in range(box[1] + 10, box[3]):
                    px(im, x, y, SKIN_DARK[rnd.randrange(2)])
        fill(im, faces['bottom'], SKIN_DARK, 0)
    # legs: a black stripe down the inside, outlined in yellow, white boots
    for faces, inner in ((rleg_faces(), 'left'), (lleg_faces(), 'right')):
        x0, y0, x1, y1 = faces[inner]
        for y in range(y0, y1 - 3):
            for x in range(x0 + 1, x1 - 1):
                px(im, x, y, BLACK[rnd.randrange(2)])
            px(im, x0, y, YELLOW[1])
            px(im, x1 - 1, y, YELLOW[1])
        for box in side_boxes(faces):
            for x in range(box[0], box[2]):
                px(im, x, box[3] - 1, WHITE[3])
                px(im, x, box[3] - 4, YELLOW[2] if box is faces[inner] else WHITE[2])
    return im


def film():
    im = new()
    face(im, SKIN_DARK, 'brown', HAIR_W, bangs=2)
    # the hat layer: long straight hair with bangs, framing the face
    hf = head_faces(32)
    fill(im, hf['top'], HAIR_W, 0.3)
    fill(im, hf['back'], HAIR_W, 0.3)
    for key in ('right', 'left'):
        x0, y0, x1, y1 = hf[key]
        for x in range(x0, x1):
            for y in range(y0, y1):
                px(im, x, y, HAIR_W[rnd.randrange(3)])
    fx0, fy0 = hf['front'][0], hf['front'][1]
    for dx in range(8):
        px(im, fx0 + dx, fy0, HAIR_W[rnd.randrange(2)])
        if dx not in (3, 4):
            px(im, fx0 + dx, fy0 + 1, HAIR_W[rnd.randrange(2)])
    for dx in (0, 7):
        for dy in range(2, 8):
            px(im, fx0 + dx, fy0 + dy, HAIR_W[rnd.randrange(2)])
    long_hair_back(new(), HAIR_W, rows=5)   # drawn off-skin, as in classic()
    # black leather everywhere
    for faces in (body_faces(), rarm_faces(), larm_faces(), rleg_faces(), lleg_faces()):
        all_faces(faces, im, LEATHER, 0.18)
    bf = body_faces()
    fx0, fy0 = bf['front'][0], bf['front'][1]
    # the high collar with the X badge
    for dx in range(1, 7):
        px(im, fx0 + dx, fy0, LEATHER[2])
    px(im, fx0 + 5, fy0, SILVER[0])
    # silver piping: down the front from the shoulders, curving in to the belt
    for (dx, dy) in ((1, 1), (1, 2), (2, 3), (2, 4), (2, 5), (2, 6), (2, 7), (2, 8),
                     (6, 1), (6, 2), (5, 3), (5, 4), (5, 5), (5, 6), (5, 7), (5, 8)):
        px(im, fx0 + dx, fy0 + dy, SILVER[1])
    # the leather's sheen between the piping
    for dy in (2, 4, 6):
        px(im, fx0 + 3, fy0 + dy, LEATHER[2])
        px(im, fx0 + 4, fy0 + dy + 1, LEATHER[2])
    # the belt with the round X buckle
    for dx in range(8):
        px(im, fx0 + dx, fy0 + 9, LEATHER[3])
    px(im, fx0 + 3, fy0 + 9, SILVER[2])
    px(im, fx0 + 4, fy0 + 9, SILVER[0])
    px(im, fx0 + 3, fy0 + 10, SILVER[1])
    px(im, fx0 + 4, fy0 + 10, SILVER[2])
    for key in ('right', 'left', 'back'):
        x0, y0, x1, _ = bf[key]
        for x in range(x0, x1):
            px(im, x, y0 + 9, LEATHER[3])
    # quilted shoulders and sleeves: ribs every other row
    for faces in (rarm_faces(), larm_faces()):
        for box in side_boxes(faces):
            for y in range(box[1], box[1] + 5, 2):
                for x in range(box[0], box[2]):
                    px(im, x, y, LEATHER[2])
        # black gloves with a silver cuff line
        band(im, faces, 8, SILVER)
        for box in side_boxes(faces):
            for x in range(box[0], box[2]):
                for y in range(box[1] + 9, box[3]):
                    px(im, x, y, BLACK[3])
    # piping down the outside of the legs, boots
    for faces, outer in ((rleg_faces(), 'right'), (lleg_faces(), 'left')):
        x0, y0, x1, y1 = faces[outer]
        for y in range(y0, y1 - 3):
            px(im, x0 + 1, y, SILVER[1])
        for box in side_boxes(faces):
            for x in range(box[0], box[2]):
                for y in range(box[3] - 3, box[3]):
                    px(im, x, y, BLACK[3])
    return im


def apocalypse():
    im = new()
    face(im, SKIN_LIGHT, 'white', HAIR_B, bangs=0, sides=False, top=False)
    mohawk(im, HAIR_B, undercut_skin=SKIN_LIGHT, braid=True)
    # the armoured top: vertical silver plates with dark seams
    bf = body_faces()
    for key, box in bf.items():
        x0, y0, x1, y1 = box
        for y in range(y0, y1):
            for x in range(x0, x1):
                seam = (x - x0) % 2 == 1
                c = GREY[3] if seam else SILVER[rnd.randrange(2)]
                if y == y1 - 1:
                    c = GREY[1]
                px(im, x, y, c)
    fx0, fy0 = bf['front'][0], bf['front'][1]
    # the neckline: a dark V collar
    px(im, fx0 + 3, fy0, GREY[3])
    px(im, fx0 + 4, fy0, GREY[3])
    px(im, fx0 + 3, fy0 + 1, GREY[2])
    px(im, fx0 + 4, fy0 + 1, GREY[2])
    # a dark belt and the dark leggings below the plates
    for key in ('right', 'front', 'left', 'back'):
        x0, y0, x1, y1 = bf[key]
        for x in range(x0, x1):
            px(im, x, y0 + 9, GREY[3])
            for y in range(y0 + 10, y1):
                px(im, x, y, LEATHER[rnd.randrange(2)])
    # plate highlights (jacket layer) on the chest
    jf = body_faces(16)
    jx0, jy0 = jf['front'][0], jf['front'][1]
    for dx in (0, 2, 5, 7):
        for dy in range(1, 6):
            if rnd.random() < 0.5:
                px(im, jx0 + dx, jy0 + dy, SILVER[2])
    # arms: bare upper arms, a grey arm guard, dark gloves
    for faces in (rarm_faces(), larm_faces()):
        all_faces(faces, im, SKIN_LIGHT, 0.08)
        for row in (3, 4, 5):
            band(im, faces, row, SILVER if row == 4 else GREY)
        for box in side_boxes(faces):
            for x in range(box[0], box[2]):
                for y in range(box[1] + 9, box[3]):
                    px(im, x, y, LEATHER[3])
        fill(im, faces['bottom'], LEATHER, 0)
    # legs: dark leggings, dark boots with a grey strap
    for faces in (rleg_faces(), lleg_faces()):
        all_faces(faces, im, LEATHER, 0.15)
        band(im, faces, 8, GREY)
        for box in side_boxes(faces):
            for x in range(box[0], box[2]):
                for y in range(box[3] - 3, box[3]):
                    px(im, x, y, BLACK[3])
    return im


# ---- capes (64x32: the outer face at (1,1)-(11,17), the inner at (12,1)-(22,17)) ----

def cape(body, edge, edge_rows=1, fold=None):
    im = Image.new('RGBA', (64, 32), (0, 0, 0, 0))
    fill(im, (1, 0, 21, 1), body, 0)           # top and bottom edges
    for (x0, x1) in ((1, 11), (12, 22)):
        fill(im, (x0, 1, x1, 17), body, 0.10)
        # folds: darker vertical lines
        for x in range(x0 + 2, x1 - 1, 3):
            for y in range(3, 17):
                if rnd.random() < 0.8:
                    px(im, x, y, fold or body[2])
        if edge:
            for y in range(1, 17):
                px(im, x0, y, edge[0])
                px(im, x1 - 1, y, edge[0])
            for x in range(x0, x1):
                for r in range(edge_rows):
                    px(im, x, 16 - r, edge[0] if r == 0 else edge[1])
    fill(im, (0, 1, 1, 17), edge or body, 0)   # the cape's sides
    fill(im, (11, 1, 12, 17), edge or body, 0)
    return im


def main():
    looks = {'storm_classic': classic(), 'storm_animated': animated(), 'storm_film': film(), 'storm_apocalypse': apocalypse()}
    # Yuval's chosen face (tools/storm_face.png, 3.20.0): its whole head, both layers, goes on every look
    head = Image.open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'redrawn', 'storm_face.png')).convert('RGBA').crop((0, 0, 64, 16))
    to_face = {}
    for pal in (SKIN_DARK, SKIN_LIGHT):
        for i, c in enumerate(pal):
            to_face[c] = SKIN_FACE[i]
    state = rnd.getstate()  # (the manes below draw from rnd; the capes after them stay as they were)
    for name, im in looks.items():
        for y in range(16, 64):
            for x in range(64):
                r, g, b, a = im.getpixel((x, y))
                if a and (r, g, b) in to_face:
                    im.putpixel((x, y), to_face[(r, g, b)] + (a,))
        im.paste(head, (0, 0))
        if name in ('storm_classic', 'storm_film'):
            # 3.20.1: these two looks have her long white mane (Yuval: more hair); drawn round the chosen face,
            # whose own hat-layer pixels (the mohawk streak, the earrings) stay on top
            mane_overlay(im, HAIR_W)
            long_hair_back(im, HAIR_W, rows=7 if name == 'storm_classic' else 6)
            hat = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
            hat.paste(head.crop((32, 0, 64, 16)), (32, 0))
            im.alpha_composite(hat)
        im.save(OUT + name + '.png')
    rnd.setstate(state)
    cape(WHITE, GOLD, 1).save(OUT + 'storm_classic_cape.png')
    cape(WHITE, YELLOW, 1).save(OUT + 'storm_animated_cape.png')
    cape(LEATHER, None, 0, fold=LEATHER[3]).save(OUT + 'storm_film_cape.png')


if __name__ == '__main__':
    main()
