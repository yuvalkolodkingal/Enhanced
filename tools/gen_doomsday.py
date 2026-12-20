#!/usr/bin/env python3
"""The Avengers: Doomsday looks of 3.27 (Eilon's Planet Minecraft skins, each changed a little, as he asked):
Magneto, Cyclops, Spider-Man and Thor in their Doomsday suits, and Wolverine in the MCU suit. The sources are in
tools/doomsday/ (as Eilon sent them); this writes the suits into textures/entity/suit.

Run from the repository root: python3 tools/gen_doomsday.py [preview.png]
"""
import colorsys
import os
import sys

from PIL import Image, ImageDraw

OUT = "src/main/resources/assets/enhanced/textures/entity/suit"
SRC = "tools/doomsday"

# name: (source, slim, suit file)
LOOKS = [
    ("Magneto (Doomsday)", "magneto", True, "magneto_doomsday"),
    ("Wolverine (MCU)", "wolverine", False, "wolverine_mcu"),
    ("Cyclops (Doomsday)", "cyclops", True, "cyclops_doomsday"),
    ("Spider-Man (Doomsday)", "spider", True, "spider_doomsday"),
    ("Thor (Doomsday)", "thor", False, "thor_doomsday"),
]


def shift(im, test, dh=0.0, ds=1.0, dv=1.0):
    """Every opaque pixel that passes test(h, s, v) gets its hue moved by dh and saturation and value scaled."""
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if not test(h * 360, s, v):
                continue
            h = (h + dh / 360) % 1.0
            s = min(1.0, s * ds)
            v = min(1.0, v * dv)
            r, g, b = colorsys.hsv_to_rgb(h, s, v)
            px[x, y] = (round(r * 255), round(g * 255), round(b * 255), a)


def red(h, s, v):
    return (h < 20 or h > 330) and s > 0.35


def blue(h, s, v):
    return 195 < h < 250 and s > 0.3


def yellow(h, s, v):
    return 35 < h < 60 and s > 0.4


def purple(h, s, v):
    return 260 < h < 330 and s > 0.25


def dark(h, s, v):
    return v < 0.35


def make(name, src):
    im = src.copy()
    if name == "magneto":
        # a deeper crimson cape and suit, the helmet's purple a touch brighter
        shift(im, red, dh=-4, ds=1.08, dv=0.95)
        shift(im, purple, dh=6, dv=1.1)
    elif name == "wolverine":
        # a warmer gold and a deeper navy
        shift(im, yellow, dh=-4, ds=1.1, dv=1.04)
        shift(im, blue, dh=4, dv=0.9)
    elif name == "cyclops":
        # a brighter ruby visor and a little more yellow in the straps
        shift(im, red, ds=1.1, dv=1.12)
        shift(im, yellow, ds=1.1, dv=1.06)
        shift(im, blue, dh=-5, dv=0.95)
    elif name == "spider":
        # a brighter red and a royal blue
        shift(im, red, dh=3, ds=1.05, dv=1.08)
        shift(im, blue, dh=-8, ds=1.08)
    elif name == "thor":
        # a brighter red cape and the armour a little bluer, like steel
        shift(im, red, ds=1.05, dv=1.1)
        shift(im, lambda h, s, v: s < 0.25 and v < 0.6, ds=1.0, dv=1.0)
        shift(im, lambda h, s, v: 190 < h < 260, ds=1.15)
    return im


def flat(skin, scale, slim, back=False):
    """A flat front (or back) view of a skin with its overlays, scale px per skin px."""
    v = Image.new("RGBA", (16 * scale, 32 * scale), (0, 0, 0, 0))
    aw = 3 if slim else 4

    def part(base, over, dx, dy):
        for b in (base, over):
            crop = skin.crop(b)
            if back:
                crop = crop.transpose(Image.FLIP_LEFT_RIGHT)
            crop = crop.resize((crop.width * scale, crop.height * scale), Image.NEAREST)
            v.alpha_composite(crop, (dx * scale, dy * scale))

    if not back:
        part((8, 8, 16, 16), (40, 8, 48, 16), 4, 0)
        part((20, 20, 28, 32), (20, 36, 28, 48), 4, 8)
        part((44, 20, 44 + aw, 32), (44, 36, 44 + aw, 48), 4 - aw, 8)
        part((36, 52, 36 + aw, 64), (52, 52, 52 + aw, 64), 12, 8)
        part((4, 20, 8, 32), (4, 36, 8, 48), 4, 20)
        part((20, 52, 24, 64), (4, 52, 8, 64), 8, 20)
    else:
        part((24, 8, 32, 16), (56, 8, 64, 16), 4, 0)
        part((32, 20, 40, 32), (32, 36, 40, 48), 4, 8)
        part((44 + aw + 4, 20, 44 + 2 * aw + 4, 32), (44 + aw + 4, 36, 44 + 2 * aw + 4, 48), 12, 8)
        part((36 + aw + 4, 52, 36 + 2 * aw + 4, 64), (52 + aw + 4, 52, 52 + 2 * aw + 4, 64), 4 - aw, 8)
        part((12, 20, 16, 32), (12, 36, 16, 48), 8, 20)
        part((28, 52, 32, 64), (12, 52, 16, 64), 4, 20)
    return v


# (3.27.3, Yuval) the Doomsday mask gets the white lenses in the black frame of Spider-Man's other suits: face rows 10-13
SPIDER_EYES = ["BBBRRBBB",
               "BWWBBWWB",
               "BWLBBLWB",
               "RBBRRBBR"]


def spider_eyes(im):
    px = im.load()
    for dy, row in enumerate(SPIDER_EYES):
        for dx, ch in enumerate(row):
            x, y = 8 + dx, 10 + dy
            if ch in "BWL":
                px[x, y] = {"B": (12, 11, 14, 255), "W": (243, 245, 248, 255), "L": (200, 206, 215, 255)}[ch]
            px[x + 32, y] = (0, 0, 0, 0)  # nothing of the hat layer over the eyes


def preview(rows, path):
    s = 8
    w = 16 * s
    sheet = Image.new("RGBA", (len(rows) * (4 * w + 100) + 40, 32 * s + 70), (236, 239, 244, 255))
    d = ImageDraw.Draw(sheet)
    for i, (label, src, out, slim) in enumerate(rows):
        x = 30 + i * (4 * w + 100)
        d.text((x, 15), label + ": Eilon's skin | ours", fill=(30, 36, 56, 255))
        sheet.alpha_composite(flat(src, s, slim), (x, 45))
        sheet.alpha_composite(flat(src, s, slim, True), (x + w + 10, 45))
        sheet.alpha_composite(flat(out, s, slim), (x + 2 * w + 40, 45))
        sheet.alpha_composite(flat(out, s, slim, True), (x + 3 * w + 50, 45))
    sheet.save(path)


def main():
    rows = []
    for label, name, slim, suit in LOOKS:
        src = Image.open(os.path.join(SRC, name + ".png")).convert("RGBA")
        out = make(name, src)
        if name == "spider":
            spider_eyes(out)
        if name == "magneto":
            # (3.27.3, Yuval) his head is old Magneto's (both layers), and he wears his own helmet item over it again
            out.paste(Image.open(os.path.join(OUT, "magneto.png")).convert("RGBA").crop((0, 0, 64, 16)), (0, 0))
        out.save(os.path.join(OUT, suit + ".png"))
        rows.append((label, src, out, slim))
    # Spider-Man's Black Eyes on the Doomsday mask: its dark lenses (BlackEyesLayer)
    eyes = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    for xy in [(8, 11), (9, 11), (14, 11), (15, 11), (9, 12), (10, 12), (13, 12), (14, 12)]:
        eyes.putpixel(xy, (8, 8, 10, 255))
    eyes.save("src/main/resources/assets/enhanced/textures/entity/spider_eyes_black_doomsday.png")
    if len(sys.argv) > 1:
        preview(rows, sys.argv[1])


if __name__ == "__main__":
    main()
