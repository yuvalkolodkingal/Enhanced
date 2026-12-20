#!/usr/bin/env python3
"""Rogue's looks (3.23): the classic X-Men '97 skin (tools/rogue_97.png, the Planet Minecraft skin "Rogue X-Men 97"
Eilon picked, used as it is) and the films' black leather bodysuit painted on the same head and hair (Anna Paquin:
brown hair with the white streak, black leather with a zip, the X belt buckle, gloves and knee boots).

Run from the repository root: python3 tools/gen_rogue.py [preview.png]
"""
import os
import random
import sys

from PIL import Image, ImageDraw

OUT = "src/main/resources/assets/enhanced/textures/entity/suit"
SRC = "tools/redrawn/rogue_97.png"

BROWNS = {0x4f2123, 0x4f2122, 0x7a432f, 0x64312a, 0x64302a, 0x8d5436, 0x8d5437}
SKIN = 0xF7CDB8

LEATHER = [0x0E0E11, 0x141418, 0x1A1A1F, 0x222228, 0x2C2C33]
GLOSS = 0x4A4A55
GLOVE = [0x09090B, 0x111114, 0x18181C]
BOOT = [0x07070A, 0x0F0F12, 0x17171B]
SILVER = 0xB9BEC6
SILVER_DARK = 0x7C828C
BELT = 0x1E1E22


def rgb(h, a=255):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)


def code(p):
    return (p[0] << 16) | (p[1] << 8) | p[2]


def box(im, x0, y0, x1, y1, pal, keep_hair=False, seed=0):
    rnd = random.Random(seed)
    for y in range(y0, y1):
        for x in range(x0, x1):
            p = im.getpixel((x, y))
            if keep_hair and p[3] and (code(p) in BROWNS or code(p) == SKIN):
                continue
            im.putpixel((x, y), rgb(pal[min(len(pal) - 1, max(0, int(round(rnd.gauss(1.4, 0.55)))))]))


def clear(im, x0, y0, x1, y1):
    for y in range(y0, y1):
        for x in range(x0, x1):
            im.putpixel((x, y), (0, 0, 0, 0))


def film(src):
    im = src.copy()
    # every overlay but the hair on the head goes (the jacket's yellow and green lived there)
    clear(im, 16, 32, 40, 48)
    clear(im, 40, 32, 56, 48)
    clear(im, 0, 32, 16, 48)
    clear(im, 0, 48, 16, 64)
    clear(im, 48, 48, 64, 64)
    # the body: black leather, her hair falling over the shoulders and the back kept
    box(im, 16, 16, 40, 32, LEATHER, keep_hair=True, seed=1)
    # the open collar: a narrow V of skin and the zip running down the middle
    for (x, y) in [(23, 20), (24, 20), (23, 21), (24, 21)]:
        im.putpixel((x, y), rgb(SKIN))
    for y in range(22, 27):
        im.putpixel((23, y), rgb(SILVER_DARK))
        im.putpixel((24, y), rgb(LEATHER[0]))
    # bodice seams catching the light
    for y in range(22, 27):
        im.putpixel((21, y), rgb(GLOSS))
        im.putpixel((26, y), rgb(GLOSS))
    # the belt and the round buckle with the X
    for x in range(16, 40):
        im.putpixel((x, 28), rgb(BELT))
    for x in range(22, 26):
        for y in range(27, 30):
            im.putpixel((x, y), rgb(SILVER))
    for (x, y) in [(22, 27), (25, 27), (23, 28), (24, 28), (22, 29), (25, 29)]:
        im.putpixel((x, y), rgb(0x23232A))  # (the X, dark on the silver disc)
    # the arms (slim): leather sleeves, gloves to the elbow's end
    for (x0, x1, top) in [(40, 54, (44, 50)), (32, 46, (36, 42))]:
        y0 = 16 if x0 == 40 else 48
        box(im, top[0], y0, top[1], y0 + 4, LEATHER, seed=x0)
        box(im, x0, y0 + 4, x1, y0 + 12, LEATHER, seed=x0 + 1)
        box(im, x0, y0 + 12, x1, y0 + 16, GLOVE, seed=x0 + 2)
        for x in range(x0, x1):
            im.putpixel((x, y0 + 4), rgb(LEATHER[3]))  # (the shoulder's sheen)
    # the legs: leather to the knee, then the knee boots with a lighter shine down the front
    for (x0, y0) in [(0, 16), (16, 48)]:
        box(im, x0 + 4, y0, x0 + 12, y0 + 4, LEATHER, seed=x0 + 7)
        box(im, x0, y0 + 4, x0 + 16, y0 + 10, LEATHER, seed=x0 + 8)
        box(im, x0, y0 + 10, x0 + 16, y0 + 16, BOOT, seed=x0 + 9)
        for y in range(y0 + 4, y0 + 10):
            im.putpixel((x0 + 1, y), rgb(GLOSS))  # (the seam down the outside of the leg)
        for y in range(y0 + 11, y0 + 15):
            im.putpixel((x0 + 6, y), rgb(0x2E2E36))
        for x in range(x0, x0 + 16):
            im.putpixel((x, y0 + 10), rgb(0x24242A))  # (the boot's top)
    # the face: no dark bangs over the brow, brown hair parted round the forehead and the white streak in front
    for x in range(8, 16):
        im.putpixel((x, 10), rgb(0xEAE2D9 if 9 <= x <= 11 else 0x4F2123 if x in (8, 15) else 0x64312A))
        im.putpixel((x, 11), rgb(0xF5C0AA if 10 <= x <= 13 else 0xEAE2D9 if x == 9 else 0x4F2123))
    return im


def flat(skin, scale, back=False):
    """A flat front (or back) view of a slim skin with its overlays, scale px per skin px."""
    v = Image.new("RGBA", (16 * scale, 32 * scale), (0, 0, 0, 0))

    def part(base, over, dx, dy):
        for b in (base, over):
            if b is None:
                continue
            crop = skin.crop(b)
            if back:
                crop = crop.transpose(Image.FLIP_LEFT_RIGHT)
            crop = crop.resize((crop.width * scale, crop.height * scale), Image.NEAREST)
            v.alpha_composite(crop, (dx * scale, dy * scale))

    if not back:
        part((8, 8, 16, 16), (40, 8, 48, 16), 4, 0)
        part((20, 20, 28, 32), (20, 36, 28, 48), 4, 8)
        part((44, 20, 47, 32), (44, 36, 47, 48), 1, 8)
        part((36, 52, 39, 64), (52, 52, 55, 64), 12, 8)
        part((4, 20, 8, 32), (4, 36, 8, 48), 4, 20)
        part((20, 52, 24, 64), (4, 52, 8, 64), 8, 20)
    else:
        part((24, 8, 32, 16), (56, 8, 64, 16), 4, 0)
        part((32, 20, 40, 32), (32, 36, 40, 48), 4, 8)
        part((51, 20, 54, 32), (51, 36, 54, 48), 12, 8)
        part((43, 52, 46, 64), (59, 52, 62, 64), 1, 8)
        part((12, 20, 16, 32), (12, 36, 16, 48), 8, 20)
        part((28, 52, 32, 64), (12, 52, 16, 64), 4, 20)
    return v


def preview(looks, path):
    s = 10
    w = 16 * s
    sheet = Image.new("RGBA", (len(looks) * (2 * w + 60) + 40, 32 * s + 70), (236, 239, 244, 255))
    d = ImageDraw.Draw(sheet)
    for i, (name, skin) in enumerate(looks):
        x = 30 + i * (2 * w + 60)
        d.text((x, 15), name, fill=(30, 36, 56, 255))
        sheet.alpha_composite(flat(skin, s), (x, 45))
        sheet.alpha_composite(flat(skin, s, back=True), (x + w + 20, 45))
    sheet.save(path)


def main():
    src = Image.open(SRC).convert("RGBA")
    classic = src.copy()
    f = film(src)
    os.makedirs(OUT, exist_ok=True)
    classic.save(os.path.join(OUT, "rogue_classic.png"))
    f.save(os.path.join(OUT, "rogue_film.png"))
    if len(sys.argv) > 1:
        preview([("Classic (X-Men '97)", classic), ("Film (black leather)", f)], sys.argv[1])


if __name__ == "__main__":
    main()
