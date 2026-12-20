#!/usr/bin/env python3
"""Nightcrawler's looks (3.24): Kurt Wagner of the X-Men, Eilon's ask.

All three share the head of the NameMC skin Eilon sent (tools/nightcrawler_src.png: black hair, the blue face, the yellow
eyes); the skin itself is the classic 1975 suit (black with the red sides, white gloves and feet), used as it is.
- classic: the 1975 comic suit (the skin as it is);
- film:    X2 (2003): the long tan coat open over a dark maroon leather waistcoat with its zip, dark trousers and boots,
           the blue three-fingered hands; the coat's skirt hangs over the legs (the overlay layer);
- apocalypse: X-Men: Apocalypse (2016): the black and grey leather combat suit, the shoulder and knee plates, the light
           piping down the chest, the strap across it and the belt, grey gauntlets and the blue hands.
The blue demon tail is not painted: the mod draws it on every look (NightcrawlerLayer), "your own skin" too.
Also writes nightcrawler_eyes.png, the mask of his glowing yellow eyes (seen in the dark, when the rest of him is not).

Run from the repository root: python3 tools/gen_nightcrawler.py [preview.png]
"""
import os
import random
import sys

from PIL import Image, ImageDraw

OUT = "src/main/resources/assets/enhanced/textures/entity/suit"
EYES_OUT = "src/main/resources/assets/enhanced/textures/entity/nightcrawler_eyes.png"
TAIL_OUT = "src/main/resources/assets/enhanced/textures/entity/nightcrawler_tail.png"
SRC = "tools/redrawn/nightcrawler.png"

# his blue (the face of the skin)
BLUE = [0x093951, 0x00465E, 0x005670, 0x0A6584]
CLAW = 0x0B0E14

# X2: the coat, its dark green lining, the maroon waistcoat
COAT = [0xA38E66, 0xB29D74, 0xC2AD84, 0xD1BD94]
COAT_DARK = 0x8C7854
LINING = 0x34433C
VEST = [0x3A1F22, 0x45262A, 0x502C2F, 0x5E3634]
VEST_SHINE = 0x7A4A42
ZIP = 0x9C8C80
TROUSERS = [0x1E1C1B, 0x262321, 0x2E2A27]
BOOTS = [0x121010, 0x191616, 0x201C1B]

# Apocalypse: the combat suit
SUIT = [0x16181D, 0x1C1F25, 0x23272E, 0x2B3038]
PLATE = [0x3C434F, 0x4A5361, 0x5A6474]
PIPING = 0x9AA3B0
STRAP = 0x30353E
BUCKLE = 0xA9B1BC
GAUNTLET = [0x40464F, 0x4E5560, 0x5C6470]
SBOOTS = [0x14161A, 0x1A1D22, 0x22262C]


def rgb(h, a=255):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)


def box(im, x0, y0, x1, y1, pal, seed=0, mid=1.4, spread=0.42):
    rnd = random.Random(seed)
    for y in range(y0, y1):
        for x in range(x0, x1):
            k = int(round(rnd.gauss(mid, spread)))
            im.putpixel((x, y), rgb(pal[min(len(pal) - 1, max(0, k))]))


def clear(im, x0, y0, x1, y1):
    for y in range(y0, y1):
        for x in range(x0, x1):
            im.putpixel((x, y), (0, 0, 0, 0))


def px(im, pts, color):
    for (x, y) in pts:
        im.putpixel((x, y), rgb(color))


def blank_with_head(src):
    """The skin's head (both layers), everything else cleared."""
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    im.paste(src.crop((0, 0, 64, 16)), (0, 0))
    return im


# ---- the parts of a slim skin: (base rect, overlay rect) per face group ----
# right arm: top 44-46, bottom 47-49 (y 16-19); sides y 20-31: outer 40-43, front 44-46, inner 47-50, back 51-53
# left arm:  top 36-38, bottom 39-41 (y 48-51); sides y 52-63: outer(inner) 32-35, front 36-38, 39-42, back 43-45
RARM = (40, 16)
LARM = (32, 48)
RARM_O = (40, 32)
LARM_O = (48, 48)
RLEG = (0, 16)
LLEG = (16, 48)
RLEG_O = (0, 32)
LLEG_O = (0, 48)


def arm(im, o, sleeve, cuff, hand, seed, sleeve_rows=10):
    """A slim arm at origin o: the sleeve down to sleeve_rows, a cuff row, the hand below; top and bottom faces too."""
    x0, y0 = o
    box(im, x0 + 4, y0, x0 + 7, y0 + 4, sleeve, seed)          # the shoulder's top
    box(im, x0 + 7, y0, x0 + 10, y0 + 4, hand, seed + 1)       # the palm's bottom
    box(im, x0, y0 + 4, x0 + 14, y0 + 4 + sleeve_rows, sleeve, seed + 2)
    for x in range(x0, x0 + 14):
        im.putpixel((x, y0 + 4 + sleeve_rows - 1), rgb(cuff))
    box(im, x0, y0 + 4 + sleeve_rows, x0 + 14, y0 + 16, hand, seed + 3)
    # three fingers: dark lines between them, and the claws at the tips (front face)
    fy = y0 + 15
    for x in (x0 + 4, x0 + 5, x0 + 6):
        im.putpixel((x, fy), rgb(CLAW if x != x0 + 5 else BLUE[0]))


def leg(im, o, trousers, boots, seed, boot_rows=4):
    x0, y0 = o
    box(im, x0 + 4, y0, x0 + 8, y0 + 4, trousers, seed)
    box(im, x0 + 8, y0, x0 + 12, y0 + 4, boots, seed + 1)
    box(im, x0, y0 + 4, x0 + 16, y0 + 16 - boot_rows, trousers, seed + 2)
    box(im, x0, y0 + 16 - boot_rows, x0 + 16, y0 + 16, boots, seed + 3)


def film(src):
    im = blank_with_head(src)
    # ---- the body: the coat all round, open in front over the waistcoat ----
    box(im, 16, 20, 40, 32, COAT, seed=11)                     # sides, front, back
    box(im, 20, 16, 28, 20, COAT, seed=12)                     # shoulders (top)
    box(im, 28, 16, 36, 20, VEST, seed=13)                     # bottom
    box(im, 22, 20, 26, 32, VEST, seed=14)                     # the waistcoat between the lapels
    for y in range(20, 32):
        im.putpixel((21, y), rgb(LINING))                      # the lapels' dark green edge
        im.putpixel((26, y), rgb(LINING))
        im.putpixel((24, y), rgb(ZIP if y % 2 else VEST[0]))   # the zip
    px(im, [(23, 22), (25, 25), (22, 27)], VEST_SHINE)        # the leather's worn shine
    px(im, [(23, 20), (24, 20)], BLUE[1])                      # the blue throat at the collar
    for x in range(32, 40):
        im.putpixel((x, 31), rgb(COAT_DARK))
    for y in range(22, 32):
        im.putpixel((36, y), rgb(COAT_DARK))                   # the back seam
    for (x, y0_) in [(33, 25), (38, 24), (17, 23), (30, 26)]:  # the folds of the coat
        for y in range(y0_, 32):
            im.putpixel((x, y), rgb(COAT[0]))
    # the overlay: the coat stands out from the body (collar, lapels, sides, back)
    for (x0, x1) in [(16, 22), (26, 32), (32, 40)]:
        box(im, x0, 36, x1, 48, COAT, seed=x0 + 20)
    for y in range(36, 48):
        im.putpixel((21, y), rgb(LINING))
        im.putpixel((26, y), rgb(LINING))
    for x in range(20, 28):                                    # the turned-up collar (top of the overlay)
        if x < 22 or x > 25:
            im.putpixel((x, 35), rgb(COAT[3]))
    # ---- the arms: tan sleeves, blue hands ----
    arm(im, RARM, COAT, COAT_DARK, BLUE, 30)
    arm(im, LARM, COAT, COAT_DARK, BLUE, 40)
    for o in (RARM_O, LARM_O):                                 # the sleeves' thickness
        box(im, o[0], o[1] + 4, o[0] + 14, o[1] + 13, COAT, seed=o[0] + 50)
        box(im, o[0] + 4, o[1], o[0] + 7, o[1] + 4, COAT, seed=o[0] + 51)
        for x in range(o[0], o[0] + 14):
            im.putpixel((x, o[1] + 12), rgb(COAT_DARK))
    # ---- the legs: dark trousers and boots; the coat's skirt over the thighs and down the back ----
    leg(im, RLEG, TROUSERS, BOOTS, 60)
    leg(im, LLEG, TROUSERS, BOOTS, 70)
    # right leg overlay: outer side 0-3, front 4-7 (outer edge x 4), back 12-15
    box(im, 0, 36, 4, 45, COAT, seed=80)
    box(im, 12, 36, 16, 45, COAT, seed=81)
    for y in range(36, 45):
        im.putpixel((4, y), rgb(LINING if y > 36 else COAT[2]))
    # left leg overlay (0-15, 48-63): its outer side is 8-11, its front's outer edge x 7, back 12-15
    box(im, 8, 52, 12, 61, COAT, seed=82)
    box(im, 12, 52, 16, 61, COAT, seed=83)
    for y in range(52, 61):
        im.putpixel((7, y), rgb(LINING if y > 52 else COAT[2]))
    for (x0, y) in [(0, 44), (12, 44), (8, 60), (12, 60)]:     # the hem
        for x in range(x0, x0 + 4):
            im.putpixel((x, y), rgb(COAT_DARK))
    return im


def apocalypse(src):
    im = blank_with_head(src)
    # ---- the body: the black suit, plates on the shoulders, the piping, the strap and the belt ----
    box(im, 16, 20, 40, 32, SUIT, seed=111)
    box(im, 20, 16, 28, 20, PLATE, seed=112)
    box(im, 28, 16, 36, 20, SUIT, seed=113)
    for y in range(20, 29):
        im.putpixel((22, y), rgb(PIPING if y < 27 else SUIT[2]))   # the light line down the chest
    for i in range(8):                                             # the strap from the left shoulder to the right hip
        x, y = 26 - i, 20 + i
        for dx in (0, 1):
            if 20 <= x + dx <= 27:
                im.putpixel((x + dx, y), rgb(PLATE[0] if dx else STRAP))
        if i in (2, 5) and 20 <= x <= 27:
            im.putpixel((x, y), rgb(BUCKLE))
    for x in range(16, 40):
        im.putpixel((x, 29), rgb(STRAP))                           # the belt
    px(im, [(23, 29), (24, 29)], BUCKLE)
    for i in range(8):                                             # the strap across the back
        x, y = 33 + i, 20 + i
        if x < 40:
            im.putpixel((x, y), rgb(STRAP))
    px(im, [(23, 20), (24, 20)], BLUE[1])
    # the overlay: the shoulder plates stand out
    box(im, 20, 32, 28, 36, PLATE, seed=115)
    for (x0, x1) in [(16, 20), (28, 32)]:
        box(im, x0, 36, x1, 38, PLATE, seed=x0 + 116)
    # ---- the arms: black sleeves, grey gauntlets, blue hands ----
    for o, seed in ((RARM, 130), (LARM, 140)):
        arm(im, o, SUIT, GAUNTLET[0], BLUE, seed, sleeve_rows=10)
        box(im, o[0], o[1] + 10, o[0] + 14, o[1] + 14, GAUNTLET, seed=seed + 5)
        box(im, o[0] + 4, o[1] + 4, o[0] + 7, o[1] + 6, PLATE, seed=seed + 6)   # the shoulder plate's front
    for o in (RARM_O, LARM_O):
        box(im, o[0] + 4, o[1], o[0] + 7, o[1] + 4, PLATE, seed=o[0] + 150)
        box(im, o[0], o[1] + 4, o[0] + 14, o[1] + 6, PLATE, seed=o[0] + 151)
        box(im, o[0], o[1] + 10, o[0] + 14, o[1] + 13, GAUNTLET, seed=o[0] + 152)
    # ---- the legs: the suit, the knee plates, the boots ----
    leg(im, RLEG, SUIT, SBOOTS, 160, boot_rows=5)
    leg(im, LLEG, SUIT, SBOOTS, 170, boot_rows=5)
    for (x0, y0) in [(0, 16), (16, 48)]:
        box(im, x0 + 4, y0 + 8, x0 + 8, y0 + 10, PLATE, seed=x0 + 180)        # the knee plate
        for y in range(y0 + 4, y0 + 11):
            im.putpixel((x0 + 1, y), rgb(PIPING if y % 3 else SUIT[3]))       # the seam down the outside
    for (x0, y0) in [(0, 32), (0, 48)]:
        box(im, x0 + 4, y0 + 8, x0 + 8, y0 + 10, PLATE, seed=y0 + 190)        # the knee plate stands out
    return im


def eyes(src):
    """The glowing eyes: the skin's bright yellow eye pixels full, their dimmer neighbours half."""
    m = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    for y in range(8, 16):
        for x in range(8, 16):
            r, g, b, a = src.getpixel((x, y))
            if a and r > 200 and g > 120 and b < 120:
                m.putpixel((x, y), (255, 228, 80, 255))
    return m


def tail_texture():
    """The tail: 16x16, the blue of his face along it (u: round the tail, v: base to tip), the spade at v 12-15."""
    t = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    rnd = random.Random(7)
    for y in range(16):
        for x in range(16):
            shade = [BLUE[0], BLUE[1], BLUE[2], BLUE[3]][(x // 4 + (1 if rnd.random() < 0.25 else 0)) % 4]
            t.putpixel((x, y), rgb(shade))
    for x in range(16):
        t.putpixel((x, 15), rgb(BLUE[0]))
    return t


def flat(skin, scale, back=False):
    """A flat front (or back) view of a slim skin with its overlays."""
    v = Image.new("RGBA", (16 * scale, 32 * scale), (0, 0, 0, 0))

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


def draw_tail(d, x, y, s, flip):
    """The tail as the mod draws it (from the small of the back, down, then up in an S to the spade)."""
    import math
    pts = []
    px_, py_ = x, y
    ang = math.radians(95)
    for i in range(16):
        u = i / 15
        ang -= math.radians(4 + 14 * u) * (1 if not flip else -1)
        px_ += math.cos(ang) * s * 1.05
        py_ += math.sin(ang) * s * 1.05
        pts.append((px_, py_, u))
    prev = (x, y)
    for (a, b, u) in pts:
        w = max(2, int(s * (1.4 - 0.9 * u)))
        d.line([prev, (a, b)], fill=rgb(BLUE[1 if u < 0.5 else 2]), width=w)
        prev = (a, b)
    a, b, _ = pts[-1]
    d.polygon([(a, b - s * 2.0), (a + s * 1.4, b + s * 0.4), (a, b + s * 0.1), (a - s * 1.4, b + s * 0.4)], fill=rgb(BLUE[1]))


def preview(looks, path):
    s = 10
    w = 16 * s
    sheet = Image.new("RGBA", (len(looks) * (2 * w + 130) + 40, 32 * s + 90), (236, 239, 244, 255))
    d = ImageDraw.Draw(sheet)
    for i, (name, skin) in enumerate(looks):
        x = 30 + i * (2 * w + 130)
        d.text((x, 15), name, fill=(30, 36, 56, 255))
        sheet.alpha_composite(flat(skin, s), (x, 45))
        bx = x + w + 30
        sheet.alpha_composite(flat(skin, s, back=True), (bx, 45))
        draw_tail(d, bx + 8 * s, 45 + 19 * s, s, False)
    sheet.save(path)


def main():
    src = Image.open(SRC).convert("RGBA")
    classic = src.copy()
    f = film(src)
    a = apocalypse(src)
    os.makedirs(OUT, exist_ok=True)
    classic.save(os.path.join(OUT, "nightcrawler_classic.png"))
    f.save(os.path.join(OUT, "nightcrawler_film.png"))
    a.save(os.path.join(OUT, "nightcrawler_apocalypse.png"))
    eyes(src).save(EYES_OUT)
    tail_texture().save(TAIL_OUT)
    if len(sys.argv) > 1:
        preview([("Classic (1975)", classic), ("X2 (2003)", f), ("Apocalypse (2016)", a)], sys.argv[1])


if __name__ == "__main__":
    main()
