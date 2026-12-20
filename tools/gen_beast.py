"""Beast's three looks (3.22): the classic X-Men '97 suit and two more on the same blue-furred body.

Eilon's ask: the classic suit is the existing skin (tools/beast_97.png, from mcskincraft "Beast X-Men 97"), and the same
body wears the clothes of the others: the films' black leather X-Men jacket (short sleeves with orange stripes, the X on the
chest, open over the fur) with leather trousers, and the lab coat with glasses.

Run from the repository root: python3 tools/gen_beast.py
"""
import random
from PIL import Image

SRC = 'tools/redrawn/beast_97.png'
OUT = 'src/main/resources/assets/enhanced/textures/entity/suit/'

# ---- the faces of a wide (Steve) skin, base layer and overlay ----
BODY = dict(top=(20, 16, 28, 20), bottom=(28, 16, 36, 20), right=(16, 20, 20, 32), front=(20, 20, 28, 32),
            left=(28, 20, 32, 32), back=(32, 20, 40, 32))
RARM = dict(top=(44, 16, 48, 20), bottom=(48, 16, 52, 20), right=(40, 20, 44, 32), front=(44, 20, 48, 32),
            left=(48, 20, 52, 32), back=(52, 20, 56, 32))
LARM = dict(top=(36, 48, 40, 52), bottom=(40, 48, 44, 52), right=(32, 52, 36, 64), front=(36, 52, 40, 64),
            left=(40, 52, 44, 64), back=(44, 52, 48, 64))
RLEG = dict(top=(4, 16, 8, 20), bottom=(8, 16, 12, 20), right=(0, 20, 4, 32), front=(4, 20, 8, 32),
            left=(8, 20, 12, 32), back=(12, 20, 16, 32))
LLEG = dict(top=(20, 48, 24, 52), bottom=(24, 48, 28, 52), right=(16, 52, 20, 64), front=(20, 52, 24, 64),
            left=(24, 52, 28, 64), back=(28, 52, 32, 64))
# The overlays of the body and limbs (the head's hat layer is kept: his hair and brows).
OVERLAYS = [(16, 32, 40, 48), (40, 32, 56, 48), (48, 48, 64, 64), (0, 32, 16, 48), (0, 48, 16, 64)]

rng = random.Random(22)


def px(im, x, y, c, a=255):
    im.putpixel((x, y), (c[0], c[1], c[2], a))


def hexc(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def paint(im, box, pal, rows=None, cols=None, weights=None):
    """Fills a face (or some of its rows/cols, face-relative) with a noisy palette."""
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        if rows is not None and (y - y0) not in rows:
            continue
        for x in range(x0, x1):
            if cols is not None and (x - x0) not in cols:
                continue
            px(im, x, y, rng.choices(pal, weights=weights)[0])


def limb(im, faces, pal, rows, weights=None, top=True):
    for name in ('right', 'front', 'left', 'back'):
        paint(im, faces[name], pal, rows=rows, weights=weights)
    if top:
        paint(im, faces['top'], pal, weights=weights)


def clear_overlays(im):
    for x0, y0, x1, y1 in OVERLAYS:
        for y in range(y0, y1):
            for x in range(x0, x1):
                im.putpixel((x, y), (0, 0, 0, 0))


FUR = [hexc('#014d8f'), hexc('#0259a6')]


def base():
    im = Image.open(SRC).convert('RGBA')
    clear_overlays(im)
    # (the '97 belt and its red buckle become fur: the other suits show his belly between their open fronts)
    paint(im, BODY['front'], FUR, rows=[9], cols=[2, 3, 4, 5])
    return im


# ---- the films' leather ----
LEATHER = [hexc('#1a1a1c'), hexc('#202023'), hexc('#26262a'), hexc('#2e2e33')]
LEATHER_W = [3, 4, 3, 1]
SHINE = hexc('#45464d')
ORANGE = [hexc('#e39a1c'), hexc('#efac2a')]
TROUSERS = [hexc('#141416'), hexc('#19191c'), hexc('#1f1f23')]
GOLD = hexc('#f2c230')
X_BLACK = hexc('#101012')


def film():
    im = base()
    # The jacket: open over the fur of his chest (the middle two columns), leather everywhere else down to the waist.
    paint(im, BODY['front'], LEATHER, rows=range(0, 10), cols=[0, 1, 2, 5, 6, 7], weights=LEATHER_W)
    for name in ('right', 'left', 'back'):
        paint(im, BODY[name], LEATHER, rows=range(0, 10), weights=LEATHER_W)
    paint(im, BODY['top'], LEATHER, weights=LEATHER_W)
    x0, y0 = BODY['front'][:2]
    for r in range(0, 6):  # (the lapels catch the light)
        px(im, x0 + 2, y0 + r, SHINE)
        px(im, x0 + 5, y0 + r, SHINE)
    # The X on his left breast: a gold disc crossed in black.
    for dy, row in enumerate(('KYK', 'YKY', 'KYK')):
        for dx, ch in enumerate(row):
            px(im, x0 + 5 + dx, y0 + 2 + dy, X_BLACK if ch == 'K' else GOLD)
    # The leather trousers, from the waist to the ankle (his big blue feet are bare).
    paint(im, BODY['front'], TROUSERS, rows=[10, 11])
    for name in ('right', 'left', 'back'):
        paint(im, BODY[name], TROUSERS, rows=[10, 11])
    for leg in (RLEG, LLEG):
        limb(im, leg, TROUSERS, rows=range(0, 11), top=False)
    # The short sleeves: leather with two orange stripes, the fur of his arms below.
    for arm in (RARM, LARM):
        limb(im, arm, LEATHER, rows=[0, 2, 4], weights=LEATHER_W)
        limb(im, arm, ORANGE, rows=[1, 3], top=False)
    return im


# ---- the lab coat ----
COAT = [hexc('#eef1f3'), hexc('#e4e8eb'), hexc('#d9dee3')]
COAT_W = [4, 3, 1]
COAT_SHADE = hexc('#bcc4cc')
BUTTON = hexc('#9aa3ad')
PEN = hexc('#2b4a8a')
SLACKS = [hexc('#2a2f3a'), hexc('#303644'), hexc('#262a33')]
FRAME = hexc('#2b2f36')
LENS = hexc('#d6ecff')


def lab():
    im = base()
    # The coat: open over his furry chest, white to below the hips.
    paint(im, BODY['front'], COAT, cols=[0, 1, 2, 5, 6, 7], weights=COAT_W)
    for name in ('right', 'left', 'back'):
        paint(im, BODY[name], COAT, weights=COAT_W)
    paint(im, BODY['top'], COAT, weights=COAT_W)
    x0, y0 = BODY['front'][:2]
    paint(im, BODY['front'], SLACKS, rows=[10, 11], cols=[3, 4])
    for r in range(0, 5):
        px(im, x0 + 2, y0 + r, COAT_SHADE)
        px(im, x0 + 5, y0 + r, COAT_SHADE)
    for r in (6, 9):
        px(im, x0 + 2, y0 + r, BUTTON)
    # The breast pocket with its pen.
    for dx in (5, 6, 7):
        px(im, x0 + dx, y0 + 5, COAT_SHADE)
    px(im, x0 + 6, y0 + 3, PEN)
    px(im, x0 + 6, y0 + 4, PEN)
    bx = BODY['back'][0]
    for r in range(0, 12):  # (the seam down the back)
        if r % 3 == 0:
            px(im, bx + 4, y0 + r, COAT_SHADE)
    # The long sleeves, a cuff, and his furry hands.
    for arm in (RARM, LARM):
        limb(im, arm, COAT, rows=range(0, 9), weights=COAT_W)
        limb(im, arm, [COAT_SHADE], rows=[9], top=False)
    # The trousers, and the coat's skirt over the top of his legs (open at the front between them).
    for leg in (RLEG, LLEG):
        limb(im, leg, SLACKS, rows=range(0, 11), top=False)
    for r in range(0, 4):
        for face, cols in ((RLEG['right'], range(4)), (RLEG['back'], range(4)), (RLEG['front'], range(3)),
                           (LLEG['left'], range(4)), (LLEG['back'], range(4)), (LLEG['front'], range(1, 4))):
            for c in cols:
                px(im, face[0] + c, face[1] + r, rng.choices(COAT, weights=COAT_W)[0])
    for face in (RLEG['right'], RLEG['back'], RLEG['front'], LLEG['left'], LLEG['back'], LLEG['front']):
        for c in range(4):
            p = im.getpixel((face[0] + c, face[1] + 3))
            if p[0] > 150:
                px(im, face[0] + c, face[1] + 3, COAT_SHADE)
    # The glasses (on the hat layer, over his eyes on row 12): thin dark frames, pale lenses, the arms to his ears.
    hx, hy = 40, 8
    for c in (0, 3, 4, 7):
        px(im, hx + c, hy + 4, FRAME)
    for c in (1, 2, 5, 6):
        px(im, hx + c, hy + 4, LENS, 70)
        px(im, hx + c, hy + 3, FRAME)
        px(im, hx + c, hy + 5, FRAME)
    for c in range(4, 8):  # (the right side of the head: its front edge is the last column)
        px(im, 32 + c, hy + 4, FRAME)
    for c in range(0, 4):  # (the left side: its front edge is the first column)
        px(im, 48 + c, hy + 4, FRAME)
    return im


def main():
    Image.open(SRC).convert('RGBA').save(OUT + 'beast_classic.png')
    film().save(OUT + 'beast_film.png')
    lab().save(OUT + 'beast_lab.png')


if __name__ == '__main__':
    main()
