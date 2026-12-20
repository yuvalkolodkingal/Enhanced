"""Latveria's blocks of Doom (3.29): the Doom Statue (hooded, caped, masked, his right hand raised), the family tapestry
(Doom's mother holding the boy Victor up over the world in the clouds, after the film's poster), Doom's green banner
with his mask, the trophies (Kang the Conqueror's helmet, the Cosmic Cube in its case, a broken Fantastic Four
device, a captured hero's helmet, a shattered blade, a chained book of dark arts) and the market's baskets.
Run from the repository root:  python3 tools/doom/gen_latveria_doom.py"""
import math
import os
import random
import sys

from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, os.path.dirname(__file__))
from gen_latveria_blocks import (ASSETS, MODELS, STATES, TEX, Model, clamp, dump, facing_states, item_files, loot,  # noqa: E402
                                 mix, shade)


def noise_fill(px, box, base, amount, rnd, fn=None):
    x0, y0, w, h = box
    for y in range(h):
        for x in range(w):
            n = rnd.randint(-amount, amount)
            c = (base[0] + n, base[1] + n, base[2] + n)
            if fn:
                c = fn(x, y, c)
            px[x0 + x, y0 + y] = tuple(clamp(v) for v in c[:3]) + (255,)


# ================================================================ the Doom Statue

PLINTH = (0, 0, 32, 16)
TRIM = (32, 0, 32, 8)
PLAQUE = (32, 8, 16, 8)
ARMOR = (0, 16, 16, 16)
CAPE = (16, 16, 16, 32)
TUNIC = (32, 16, 16, 16)
MASK = (48, 16, 8, 10)
BELT = (56, 16, 8, 8)
GOLD = (56, 24, 8, 8)
HOOD = (0, 32, 16, 16)
BOOT = (32, 32, 16, 8)
MAIL = (32, 40, 16, 8)
FACE_HOOD = (48, 32, 16, 16)


def statue_texture():
    rnd = random.Random(29)
    im = Image.new('RGBA', (64, 64), (0, 0, 0, 255))
    px = im.load()

    # the plinth: dark granite in courses, mortar lines, a little frost
    def granite(x, y, c):
        if y % 8 == 7 or (x + (y // 8) * 5) % 12 == 0:
            return shade(c, 0.6)
        if rnd.random() < 0.06:
            return shade(c, 1.35)
        return c
    noise_fill(px, PLINTH, (70, 72, 76), 8, rnd, granite)

    # the trim: polished black stone, a row of dentils, a green line
    def trim(x, y, c):
        if y == 0:
            return shade(c, 1.5)
        if y in (3, 4) and x % 3 == 0:
            return shade(c, 0.5)
        if y == 6:
            return (40, 120, 70)
        return c
    noise_fill(px, TRIM, (44, 46, 50), 4, rnd, trim)

    # the plaque: Doom's mask in green bronze on black
    mask_small = ["..gggg..",
                  ".gggggg.",
                  ".g.gg.g.",
                  ".gggggg.",
                  ".gg..gg.",
                  "..g..g..",
                  "..gggg..",
                  "........"]
    for y in range(8):
        for x in range(16):
            c = (30, 32, 36)
            if x in (0, 15) or y in (0, 7):
                c = (120, 104, 60)
            cx = x - 4
            if 0 <= cx < 8 and mask_small[y][cx] == 'g':
                c = (74, 170, 104)
            px[PLAQUE[0] + x, PLAQUE[1] + y] = c + (255,)

    # the armour: dark gunmetal stone, plates and rivets, worn light on the edges
    def armor(x, y, c):
        if y % 5 == 4:
            return shade(c, 0.62)
        if y % 5 == 0:
            return shade(c, 1.28)
        if (x % 6 == 2 and y % 5 == 2):
            return shade(c, 1.6)
        return shade(c, 0.92 + 0.12 * math.sin(x * 0.6))
    noise_fill(px, ARMOR, (92, 98, 104), 6, rnd, armor)

    # the cape: deep green, long folds running down it
    def cape(x, y, c):
        fold = 0.72 + 0.42 * (0.5 + 0.5 * math.sin(x * 1.25 + math.sin(y * 0.15) * 0.8))
        c = shade(c, fold)
        if rnd.random() < 0.03:
            c = shade(c, 1.25)
        return c
    noise_fill(px, CAPE, (44, 92, 62), 5, rnd, cape)
    noise_fill(px, HOOD, (40, 84, 58), 5, rnd, lambda x, y, c: shade(c, 0.78 + 0.32 * (0.5 + 0.5 * math.sin(x * 1.1))))

    # the tunic: green, a darker border, a seam
    def tunic(x, y, c):
        if y >= 13 or x in (0, 15):
            return shade(c, 0.65)
        if x == 8:
            return shade(c, 0.8)
        return shade(c, 0.9 + 0.15 * math.sin(x * 0.9))
    noise_fill(px, TUNIC, (58, 112, 74), 5, rnd, tunic)

    # the mask: pale silver; the brow, the eye slits, the nose's ridge, the grille of the mouth, rivets
    mask = ["SSSSSSSS",
            "SBBBBBBS",
            "SSSSSSSS",
            "S..SS..S",
            "SSSRSSSS",
            "SSSRSSSS",
            "SS.SS.SS",
            "SS.SS.SS",
            "SSSSSSSS",
            "rSSSSSSr"]
    for y in range(10):
        for x in range(8):
            ch = mask[y][x]
            base = {'S': (182, 188, 192), 'B': (140, 146, 150), '.': (16, 20, 18), 'R': (210, 216, 220), 'r': (110, 114, 118)}[ch]
            n = rnd.randint(-5, 5)
            c = (base[0] + n, base[1] + n, base[2] + n)
            if ch == 'S':
                c = shade(c, 0.9 + 0.1 * (x in (3, 4)))
            px[MASK[0] + x, MASK[1] + y] = tuple(clamp(v) for v in c[:3]) + (255,)

    # the belt: dark leather, a gold buckle
    def belt(x, y, c):
        if 2 <= x <= 5 and 1 <= y <= 6:
            return (196, 160, 74) if (x in (2, 5) or y in (1, 6)) else (60, 50, 30)
        return c
    noise_fill(px, BELT, (40, 34, 30), 4, rnd, belt)
    noise_fill(px, GOLD, (190, 152, 66), 10, rnd, lambda x, y, c: shade(c, 1.2 if (x + y) % 3 == 0 else 0.95))
    noise_fill(px, BOOT, (46, 48, 52), 5, rnd, lambda x, y, c: shade(c, 0.7 if y == 7 else 1.0 + 0.2 * (y == 0)))

    # the mail under the plates: rings
    def mail(x, y, c):
        return shade(c, 1.25 if (x + (y % 2)) % 2 == 0 else 0.7)
    noise_fill(px, MAIL, (84, 88, 92), 4, rnd, mail)

    # the hood seen from the front: dark green round the mask's place, shadow inside
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) / 8.0
            c = shade((40, 84, 58), 0.85 + 0.2 * math.sin(x * 1.1))
            if 3 <= x <= 12 and y >= 3:
                c = (14, 20, 16)
            px[FACE_HOOD[0] + x, FACE_HOOD[1] + y] = tuple(clamp(v) for v in c[:3]) + (255,)
    im.save(TEX + 'sovereign_statue.png')
    im.resize((512, 512), Image.NEAREST).save('/tmp/statue_tex.png')


def statue_boxes():
    """Every box of the statue in its own units (16 to a block): 64 tall, facing north (-z); Doom stands on a plinth,
    his hood up and his mask on, his long cape falling to the plinth behind him, his left hand holding its edge and his
    right raised before him, the palm out, as he greets his people."""
    b = []
    add = lambda *a, **k: b.append((a, k))
    # the plinth: a base, a body with the plaque of the mask, a cornice
    add(-5, 0, -5, 21, 3, 21, PLINTH)
    add(-3, 3, -3, 19, 11, 19, PLINTH)
    add(-4, 11, -4, 20, 13, 20, TRIM, faces={'up': (0, 0, 24, 24), 'down': (0, 0, 24, 24)})
    add(3, 4, -3.6, 13, 10, -3, PLAQUE, faces={'north': PLAQUE})
    # the boots, the legs (armoured)
    add(2, 13, 4, 7.6, 17, 11, BOOT)
    add(8.4, 13, 4, 14, 17, 11, BOOT)
    add(2.5, 17, 5, 7.3, 30, 10.5, ARMOR)
    add(8.7, 17, 5, 13.5, 30, 10.5, ARMOR)
    add(2.2, 22, 4.6, 7.6, 24, 10.8, MAIL)
    add(8.4, 22, 4.6, 13.8, 24, 10.8, MAIL)
    # the tunic, hanging in front and behind to the knees
    add(1.6, 25, 4.2, 14.4, 37, 11.8, TUNIC)
    add(5.5, 23, 3.8, 10.5, 30, 4.4, TUNIC)
    # the belt and its buckle
    add(1.2, 35, 3.8, 14.8, 37.5, 12.2, BELT)
    add(6.5, 34.6, 3.4, 9.5, 38, 3.9, GOLD)
    # the body: the armoured chest, plates over it
    add(1, 37.5, 4.5, 15, 50, 11.5, ARMOR)
    add(3, 40, 3.9, 13, 48.5, 4.5, ARMOR)
    add(4.5, 42, 3.4, 11.5, 47.5, 3.9, MAIL)
    # the pauldrons
    add(-2.4, 45.5, 3.6, 2.6, 50.5, 12.4, ARMOR)
    add(13.4, 45.5, 3.6, 18.4, 50.5, 12.4, ARMOR)
    add(-2.8, 49.5, 4, 2, 51.5, 12, ARMOR)
    add(14, 49.5, 4, 18.8, 51.5, 12, ARMOR)
    # the cape: from the shoulders to the plinth behind him, wider and folded at the hem; its edges drape at his sides
    add(-2.5, 20, 11.2, 18.5, 51, 14, CAPE)
    add(-4.5, 13, 11.5, 20.5, 22, 15.5, CAPE)
    add(-6, 13, 13, 22, 16, 17.5, CAPE)
    add(-3.2, 22, 7, -1.2, 47, 12.5, CAPE)
    add(17.2, 22, 7, 19.2, 47, 12.5, CAPE)
    add(-4, 13, 8, -1, 22, 13, CAPE)
    add(17, 13, 8, 20, 22, 13, CAPE)
    # the clasps of the cape at the collar
    add(1.5, 47, 3.4, 4, 49.5, 4.6, GOLD)
    add(12, 47, 3.4, 14.5, 49.5, 4.6, GOLD)
    # his left arm (to the west): down at his side, the hand holding the cape's edge
    add(-2, 32, 5, 1.6, 46, 10, ARMOR)
    add(-2.6, 28, 4.4, 2, 33, 10.4, ARMOR)
    add(-3.4, 25, 6.5, -0.6, 29, 11.5, BOOT)
    # his right arm (to the east): the upper arm down, the forearm forward, the hand raised, the palm out
    add(14.4, 38, 5, 18, 46, 10, ARMOR)
    add(14.2, 37.5, -1, 18.2, 41.5, 7, ARMOR)
    add(14, 37, -2.6, 18.4, 42, 1, MAIL)
    add(14.4, 41, -3, 18, 49, -0.4, BOOT)
    add(14.4, 48.5, -2.8, 15.4, 51.5, -0.8, BOOT)
    add(15.6, 48.5, -2.8, 16.6, 52, -0.8, BOOT)
    add(16.8, 48.5, -2.8, 17.8, 51.5, -0.8, BOOT)
    add(18, 42, -2.4, 19.4, 45, -0.8, BOOT)
    # the neck, the head with the mask, the hood over it
    add(5.5, 50, 6, 10.5, 52, 10.5, MAIL)
    add(4.5, 51, 4.6, 11.5, 60, 11.5, MASK, faces={'north': MASK, 'up': (48, 16, 8, 1)})
    add(3, 50.5, 4, 4.5, 61.5, 13, HOOD)
    add(11.5, 50.5, 4, 13, 61.5, 13, HOOD)
    add(3, 60, 4, 13, 63, 13, HOOD)
    add(4, 63, 5, 12, 64, 12, HOOD)
    add(4.5, 51, 11.5, 11.5, 60, 13.5, HOOD)
    add(2, 49.5, 3.6, 14, 52, 13.6, HOOD)
    add(4.4, 60, 3.4, 11.6, 61.4, 4.6, HOOD)
    return b


def statue():
    statue_texture()
    tex = 'enhanced:block/latveria/sovereign_statue'
    low, high, mini = Model(tex, 64), Model(tex, 64), Model(tex, 64)
    for (x0, y0, z0, x1, y1, z1, region), kw in statue_boxes():
        if y0 < 32:
            low.box(x0, y0, z0, x1, min(y1, 32), z1, region, **kw)
        if y1 > 32:
            high.box(x0, max(y0, 32) - 32, z0, x1, y1 - 32, z1, region, **kw)
        s = 0.25
        mini.box((x0 - 8) * s + 8, y0 * s, (z0 - 8) * s + 8, (x1 - 8) * s + 8, y1 * s, (z1 - 8) * s + 8, region, **kw)
        big = Model(tex, 64)
        big.box(x0, y0, z0, x1, y1, z1, region, **kw)
        mini.elements[-1]['faces'] = big.elements[0]['faces']
    dump(MODELS + 'sovereign_statue_low.json', low.json())
    dump(MODELS + 'sovereign_statue_high.json', high.json())
    dump(MODELS + 'sovereign_statue_room.json', {'textures': {'particle': tex}})
    mj = mini.json()
    mj['display'] = {'gui': {'rotation': [30, 225, 0], 'translation': [0, -1, 0], 'scale': [0.9, 0.9, 0.9]},
                     'ground': {'translation': [0, 3, 0], 'scale': [0.5, 0.5, 0.5]},
                     'fixed': {'scale': [0.9, 0.9, 0.9]},
                     'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.5, 0.5, 0.5]},
                     'firstperson_righthand': {'rotation': [0, 45, 0], 'scale': [0.6, 0.6, 0.6]}}
    dump(MODELS + 'sovereign_statue_mini.json', mj)
    m = 'enhanced:block/latveria/sovereign_statue_'
    dump(STATES + 'sovereign_statue.json', facing_states({'part=0': m + 'low', 'part=1': m + 'room', 'part=2': m + 'high',
                                                         'part=3': m + 'room'}))
    item_files('sovereign_statue', parent='enhanced:block/latveria/sovereign_statue_mini')
    loot('sovereign_statue')


# ================================================================ the tapestry

def tapestry_picture():
    """The family picture of the film's poster, woven in gold and brown: Doom's mother, veiled, holding the boy Victor
    close, high over a great globe; clouds swirling round the world, light pouring down from above, angels on the right,
    a robed elder with a staff and the mountains of Latveria below; a dark border of golden flowers. 192 x 256 (32 pixels
    to a block), drawn at four times that and woven down."""
    W, H = 192, 256
    S = 4
    im = Image.new('RGB', (W * S, H * S), (60, 40, 22))
    d = ImageDraw.Draw(im)
    rnd = random.Random(1818)
    B = 13 * S   # the border's width
    # ---- the field: warm sepia, brighter towards the top middle where the light comes from
    field = Image.new('RGB', (W * S, H * S))
    fp = field.load()
    for y in range(0, H * S, 2):
        for x in range(0, W * S, 2):
            dx = (x - W * S * 0.5) / (W * S)
            dy = (y - H * S * 0.05) / (H * S)
            r = math.hypot(dx * 1.3, dy)
            t = max(0.0, 1.0 - r * 1.25)
            c = mix((92, 64, 34), (246, 214, 140), t ** 1.4)
            for a in range(2):
                for b2 in range(2):
                    fp[x + a, y + b2] = c[:3]
    im.paste(field.crop((B, B, W * S - B, H * S - B)), (B, B))
    # ---- light rays from the top
    rays = Image.new('L', (W * S, H * S), 0)
    rd = ImageDraw.Draw(rays)
    cx, cy = W * S // 2, -20 * S
    for i in range(16):
        a = math.radians(55 + i * 4.6 + rnd.uniform(-1.2, 1.2))
        w = math.radians(rnd.uniform(0.6, 1.6))
        L = H * S * 1.3
        rd.polygon([(cx, cy), (cx + L * math.cos(a - w), cy + L * math.sin(a - w)), (cx + L * math.cos(a + w), cy + L * math.sin(a + w))],
                   fill=rnd.randint(26, 46))
    rays = rays.filter(ImageFilter.GaussianBlur(6 * S))
    im = Image.composite(Image.new('RGB', im.size, (255, 236, 180)), im, rays)
    d = ImageDraw.Draw(im)

    def ellipse(cx0, cy0, rx, ry, fill, outline=None, width=1):
        d.ellipse([(cx0 - rx) * S, (cy0 - ry) * S, (cx0 + rx) * S, (cy0 + ry) * S], fill=fill, outline=outline, width=width * S)

    def poly(points, fill, outline=None):
        d.polygon([(x * S, y * S) for x, y in points], fill=fill, outline=outline)

    def line(points, fill, width):
        d.line([(x * S, y * S) for x, y in points], fill=fill, width=int(width * S), joint='curve')

    # ---- the mountains of the old country, bottom right; a castle on a crag at the left
    poly([(100, 236), (122, 196), (134, 206), (150, 176), (166, 200), (179, 188), (179, 243), (100, 243)], (110, 78, 44))
    poly([(122, 196), (128, 203), (134, 206), (140, 194), (150, 176), (156, 190), (150, 188), (142, 200)], (168, 128, 74))
    poly([(13, 243), (13, 214), (30, 222), (44, 244)], (100, 70, 40))
    # ---- the globe: a great sphere, lit from above left, its seas and lands faint, a ring of meridians
    gx, gy, gr = 98, 150, 56
    for i in range(gr, 0, -1):
        t = i / gr
        c = mix((236, 200, 128), (104, 72, 38), t ** 1.6)
        ellipse(gx - (1 - t) * 14, gy - (1 - t) * 16, i, i, c[:3])
    ellipse(gx, gy, gr, gr, None, (90, 60, 30), 1)
    for _ in range(5):
        a = rnd.uniform(0, math.tau)
        rr = rnd.uniform(0, gr * 0.75)
        lx, ly = gx + rr * math.cos(a), gy + rr * math.sin(a)
        ellipse(lx, ly, rnd.uniform(5, 12), rnd.uniform(3, 7), (176, 132, 76) if ly < gy else (128, 92, 50))
    # ---- the clouds: soft billows round the globe's lower half and up its left side (drawn apart, then blurred in)
    clouds = Image.new('RGBA', im.size, (0, 0, 0, 0))
    cd = ImageDraw.Draw(clouds)

    def puff(cx1, cy1, rad, c):
        cd.ellipse([(cx1 - rad) * S, (cy1 - rad * 0.8) * S, (cx1 + rad) * S, (cy1 + rad * 0.8) * S], fill=c + (255,))

    spots = []
    for _ in range(80):
        a = rnd.uniform(math.radians(-25), math.radians(215))
        rr = gr * rnd.uniform(0.8, 1.3)
        cx1, cy1 = gx + rr * math.cos(a), gy + rr * math.sin(a) * 0.85 + 12
        if cy1 < gy - 6 and cx1 > gx - 10:
            continue
        spots.append((cx1, cy1, rnd.uniform(6, 13)))
    for _ in range(20):
        spots.append((rnd.uniform(16, 66), rnd.uniform(78, 132), rnd.uniform(5, 10)))
    spots.sort(key=lambda t: t[1])
    for cx1, cy1, rad in spots:
        puff(cx1 + 1.5, cy1 + 2.5, rad, (132, 94, 52))
        puff(cx1, cy1, rad, mix((240, 214, 156), (190, 146, 88), rnd.random() * 0.6)[:3])
        puff(cx1 - rad * 0.35, cy1 - rad * 0.35, rad * 0.55, (252, 238, 200))
    clouds = clouds.filter(ImageFilter.GaussianBlur(S * 1.3))
    im.paste(clouds, (0, 0), clouds)
    d = ImageDraw.Draw(im)
    # a halo of light round them
    halo = Image.new('L', im.size, 0)
    ImageDraw.Draw(halo).ellipse([(100 - 44) * S, (70 - 60) * S, (100 + 40) * S, (70 + 26) * S], fill=80)
    halo = halo.filter(ImageFilter.GaussianBlur(10 * S))
    im = Image.composite(Image.new('RGB', im.size, (255, 244, 206)), im, halo)
    d = ImageDraw.Draw(im)
    # ---- the mother and the boy, high over the world: her veil and robe, the boy held close against her
    mx, my = 100, 70
    K = 1.35

    def tp(points):
        return [(mx + (x - mx) * K, my + (y - my) * K) for x, y in points]

    def fpoly(points, fill):
        poly(tp(points), fill)

    def fline(points, fill, width):
        line(tp(points), fill, width * K)

    def fell(x, y, rx, ry, fill):
        (x1, y1), = tp([(x, y)])
        ellipse(x1, y1, rx * K, ry * K, fill)
    # her robe, falling to the globe's top
    fpoly([(mx - 20, my + 34), (mx - 12, my - 6), (mx + 12, my - 8), (mx + 22, my + 36), (mx + 10, my + 40), (mx - 10, my + 40)], (214, 176, 112))
    for i in range(6):
        fline([(mx - 14 + i * 6, my), (mx - 16 + i * 7, my + 38)], (168, 126, 70), 0.8)
    # her veil over her head and shoulders
    fpoly([(mx - 5, my - 31), (mx + 10, my - 32), (mx + 16, my - 18), (mx + 17, my + 5), (mx + 5, my + 7), (mx - 3, my - 10)], (104, 70, 38))
    fpoly([(mx - 4, my - 30), (mx + 9, my - 31), (mx + 15, my - 18), (mx + 16, my + 4), (mx + 6, my + 6), (mx - 2, my - 10)], (196, 152, 92))
    fline([(mx + 9, my - 30), (mx + 15, my - 10), (mx + 14, my + 4)], (176, 134, 80), 1)
    # her face, turned to the boy
    fell(mx + 4, my - 21, 5.8, 6.8, (122, 86, 50))
    fell(mx + 4, my - 21, 5, 6, (246, 224, 182))
    fline([(mx + 1, my - 22), (mx + 3, my - 22)], (120, 84, 50), 0.6)
    # the boy: his hair, his face against her cheek, his tunic, his arms round her neck
    fell(mx - 9, my - 16, 6, 6, (110, 72, 40))
    fell(mx - 8, my - 13, 5.7, 5.7, (122, 86, 50))
    fell(mx - 8, my - 13, 5, 5, (246, 220, 176))
    fpoly([(mx - 17, my - 8), (mx - 2, my - 9), (mx + 2, my + 14), (mx - 4, my + 24), (mx - 16, my + 22), (mx - 20, my + 6)], (196, 154, 96))
    fline([(mx - 3, my - 6), (mx + 4, my - 13)], (238, 208, 162), 2.4)
    # her arms holding him up
    fline([(mx + 10, my - 2), (mx - 4, my + 6), (mx - 16, my + 10)], (226, 192, 132), 3.2)
    fline([(mx + 8, my + 10), (mx - 6, my + 18)], (226, 192, 132), 3)
    # ---- the angels on the right: wings and robes
    for (ax, ay, sc) in ((160, 34, 1.0), (152, 74, 0.9), (164, 108, 0.8)):
        poly([(ax, ay), (ax + 18 * sc, ay - 16 * sc), (ax + 14 * sc, ay - 4 * sc), (ax + 20 * sc, ay - 2 * sc), (ax + 8 * sc, ay + 6 * sc)],
             (230, 204, 150))
        for k in range(4):
            line([(ax + 4 * sc + k * 3 * sc, ay - 2 * sc - k * 3 * sc), (ax + 10 * sc + k * 3 * sc, ay - 6 * sc - k * 3 * sc)], (176, 136, 82), 0.6)
        ellipse(ax - 5 * sc, ay - 3 * sc, 3.6 * sc, 3.6 * sc, (238, 208, 162))
        poly([(ax - 10 * sc, ay + 2 * sc), (ax, ay + 1 * sc), (ax + 2 * sc, ay + 18 * sc), (ax - 12 * sc, ay + 18 * sc)], (210, 172, 110))
    # a dove on the left
    poly([(30, 34), (44, 28), (52, 36), (44, 38), (36, 44)], (236, 214, 162))
    poly([(40, 30), (34, 18), (48, 26)], (226, 200, 146))
    # ---- the elder with his staff, bottom left
    poly([(26, 236), (34, 198), (44, 196), (52, 236)], (150, 110, 64))
    ellipse(39, 192, 5, 6, (200, 160, 110))
    poly([(32, 192), (39, 180), (47, 192), (46, 202), (33, 202)], (128, 92, 52))
    line([(26, 240), (24, 172)], (96, 66, 38), 1.4)
    ellipse(24, 170, 3, 3, (214, 176, 100))
    # ---- weave it down: blur a touch, shrink to the cloth's size
    im = im.filter(ImageFilter.GaussianBlur(S * 0.4)).resize((W, H), Image.LANCZOS)
    px = im.load()
    # ---- the border: dark brown, golden flowers and leaves on a vine, an inner and outer gold line
    b = 13
    for y in range(H):
        for x in range(W):
            inb = x < b or y < b or x >= W - b or y >= H - b
            if inb:
                c = (54, 34, 20)
                e = min(x, y, W - 1 - x, H - 1 - y)
                if e in (1, b - 2):
                    c = (176, 136, 64)
                if e == 0 or e == b - 1:
                    c = (34, 22, 14)
                px[x, y] = c
    flowers = []
    for t in range(0, W, 16):
        flowers += [(t + 6, 6), (t + 6, H - 7)]
    for t in range(0, H, 16):
        flowers += [(6, t + 6), (W - 7, t + 6)]
    for (fx, fy) in flowers:
        if not (3 <= fx < W - 3 and 3 <= fy < H - 3):
            continue
        for (ox, oy) in ((-4, 2), (4, -2), (2, 4), (-2, -4)):
            lx, ly = fx + ox, fy + oy
            if 2 <= lx < W - 2 and 2 <= ly < H - 2:
                px[lx, ly] = (98, 92, 40)
                px[(lx + fx) // 2, (ly + fy) // 2] = (82, 74, 34)
        for (ox, oy) in ((0, -2), (2, 0), (0, 2), (-2, 0), (1, -1), (1, 1), (-1, 1), (-1, -1)):
            px[fx + ox, fy + oy] = (214, 168, 76) if abs(ox) + abs(oy) == 2 else (190, 132, 58)
        px[fx, fy] = (244, 210, 120)
    # ---- the weave: threads across and down, a light grain of wool
    for y in range(H):
        for x in range(W):
            c = px[x, y]
            k = 1.0 + (0.05 if (x + y) % 2 == 0 else -0.05) + (0.04 if y % 2 == 0 else 0) + rnd.uniform(-0.04, 0.04)
            px[x, y] = tuple(clamp(v * k) for v in c)
    # the fringe at the bottom
    out = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    out.paste(im, (0, 0))
    # the back of the cloth (192..224, 0..32): plain brown weave
    for y in range(32):
        for x in range(32):
            out.putpixel((208 + x % 32, y), (70, 48, 28, 255) if (x + y) % 2 else (62, 42, 24, 255))
    out.save(TEX + 'tapestry.png')
    im.resize((W * 2, H * 2), Image.NEAREST).save('/tmp/tapestry_preview.png')
    icon = im.resize((12, 16), Image.LANCZOS)
    it = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    it.paste(icon, (2, 0))
    it.save(ASSETS + 'textures/item/latveria_tapestry.png')


def tapestry():
    tapestry_picture()
    tex = 'enhanced:block/latveria/tapestry'
    variants = {}
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    k = 16.0 / 256
    back = [208 * k, 0, 240 * k, 32 * k]
    for column in range(6):
        for row in range(8):
            u0, v0 = column * 32 * k, (7 - row) * 32 * k
            edge = {'uv': [back[0], 0, back[0] + 0.125, back[3]], 'texture': '#t'}
            faces = {'north': {'uv': [u0, v0, u0 + 32 * k, v0 + 32 * k], 'texture': '#t'},
                     'south': {'uv': back, 'texture': '#t'},
                     'east': edge, 'west': edge, 'up': {'uv': [back[0], 0, back[2], 0.125], 'texture': '#t'},
                     'down': {'uv': [back[0], 0, back[2], 0.125], 'texture': '#t'}}
            name = 'tapestry_%d_%d' % (column, row)
            dump(MODELS + name + '.json', {'ambientocclusion': False, 'textures': {'t': tex, 'particle': tex},
                                           'elements': [{'from': [0, 0, 15], 'to': [16, 16, 16], 'faces': faces}]})
            for facing, y in rot.items():
                v = {'model': 'enhanced:block/latveria/' + name}
                if y:
                    v['y'] = y
                variants['column=%d,facing=%s,row=%d' % (column, facing, row)] = v
    dump(STATES + 'latveria_tapestry.json', {'variants': variants})
    item_files('latveria_tapestry', model_json={'parent': 'minecraft:item/generated',
                                               'textures': {'layer0': 'enhanced:item/latveria_tapestry'}})
    loot('latveria_tapestry')


# ================================================================ the banner

def banner():
    """Doom's banner: a long green cloth on a black rod, a border of gold, his mask in silver in a ring of gold, a dark
    band at the foot and a swallow-tailed hem. The cloth is 24 x 60 pixels (two to a unit)."""
    rnd = random.Random(3)
    im = Image.new('RGBA', (64, 64), (0, 0, 0, 0))
    px = im.load()
    W, H = 24, 60
    mask = ["....SSSSSSSS....",
            "...SSSSSSSSSS...",
            "..SSBBBBBBBBSS..",
            "..SSSSSSSSSSSS..",
            "..S..SSSSSS..S..",
            "..S...SSSS...S..",
            "..SSSSSRRSSSSS..",
            "..SSSSSRRSSSSS..",
            "..SSSSSRRSSSSS..",
            "..SSS.SSSS.SSS..",
            "..SSS.SSSS.SSS..",
            "..SSS.SSSS.SSS..",
            "...SSSSSSSSSS...",
            "....SSSSSSSS....",
            ".....rSSSSr....."]
    for y in range(H):
        for x in range(W):
            fold = 0.82 + 0.22 * (0.5 + 0.5 * math.sin(x * math.pi / 5 + 0.4))
            n = rnd.randint(-4, 4)
            c = shade((28 + n, 110 + n, 62 + n), fold)
            if x in (0, 1, W - 2, W - 1) or y in (0, 1):
                c = shade((206, 170, 70), fold)
            elif x in (2, W - 3):
                c = shade((16, 64, 36), fold)
            # the ring of gold round the mask, the mask in silver inside it
            r = math.hypot(x - 11.5, y - 20)
            if 9.0 <= r < 10.4:
                c = shade((222, 184, 78), fold)
            elif r < 9.0:
                c = shade((20, 70, 40), fold)
                mx, my = x - 4, y - 13
                if 0 <= mx < 16 and 0 <= my < 15:
                    ch = mask[my][mx]
                    if ch == 'S':
                        c = shade((204, 210, 214), fold * (1.05 if mx in (7, 8) else 0.96))
                    elif ch == 'B':
                        c = shade((150, 156, 160), fold)
                    elif ch == 'R':
                        c = shade((232, 236, 240), fold)
                    elif ch == 'r':
                        c = shade((120, 124, 128), fold)
            # the dark band near the foot, with its gold lines
            if 38 <= y <= 44:
                c = shade((14, 40, 24), fold)
                if y in (38, 44):
                    c = shade((206, 170, 70), fold)
                if y == 41 and x % 4 == 1:
                    c = shade((206, 170, 70), fold)
            # the swallow-tailed hem
            if y >= 52 and abs(x - 11.5) < (y - 51) * 1.4:
                continue
            if y >= 57 and c[1] > 60:
                c = shade((206, 170, 70), fold)
            px[x, y] = tuple(c[:3]) + (255,)
    # the rod: dark iron with gold ends (32..64, 0..4)
    for y in range(4):
        for x in range(30):
            c = (52, 54, 60) if 3 <= x <= 26 else (206, 170, 70)
            c = shade(c, 1.2 if y == 0 else 0.8 if y == 3 else 1.0)
            px[32 + x, y] = tuple(c[:3]) + (255,)
    im.save(TEX + 'banner.png')
    tex = 'enhanced:block/latveria/banner'
    k = 16.0 / 64
    cloth_front = {'uv': [0, 0, W * k, H * k], 'texture': '#t'}
    cloth_back = {'uv': [W * k, 0, 0, H * k], 'texture': '#t'}
    side = {'uv': [0, 0, 1 * k, H * k], 'texture': '#t'}
    top = {'uv': [0, 0, W * k, 1 * k], 'texture': '#t'}
    rod = lambda w, h: {'uv': [32 * k, 0, (32 + w) * k, h * k], 'texture': '#t'}
    elements = [
        {'from': [2, -15, 12.5], 'to': [14, 15, 13], 'faces': {'north': cloth_front, 'south': cloth_back, 'east': side,
                                                             'west': side, 'up': top, 'down': top}},
        {'from': [0.5, 14, 12], 'to': [15.5, 15.5, 13.5], 'faces': {f: rod(30, 3) for f in ('north', 'south', 'up', 'down')}
            | {f: rod(3, 3) for f in ('east', 'west')}},
        {'from': [3, 14.4, 13.5], 'to': [4, 15.1, 16], 'faces': {f: rod(5, 1.4) for f in ('east', 'west', 'up', 'down')}},
        {'from': [12, 14.4, 13.5], 'to': [13, 15.1, 16], 'faces': {f: rod(5, 1.4) for f in ('east', 'west', 'up', 'down')}}]
    dump(MODELS + 'banner.json', {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'render_type': 'minecraft:cutout',
                                  'textures': {'t': tex, 'particle': tex}, 'elements': elements})
    dump(STATES + 'latveria_banner.json', facing_states({'': 'enhanced:block/latveria/banner'}))
    icon = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    icon.paste(im.crop((0, 0, W, H)).resize((6, 15), Image.LANCZOS), (5, 1))
    for x in range(3, 13):
        icon.putpixel((x, 0), (52, 54, 60, 255))
    icon.save(ASSETS + 'textures/item/latveria_banner.png')
    item_files('latveria_banner', model_json={'parent': 'minecraft:item/generated',
                                             'textures': {'layer0': 'enhanced:item/latveria_banner'}})
    loot('latveria_banner')
    im.crop((0, 0, W, H)).resize((W * 8, H * 8), Image.NEAREST).save('/tmp/banner_preview.png')


# ================================================================ the trophies

MATS = ['kang_purple', 'kang_blue', 'gold', 'silver', 'glass', 'cube', 'iron', 'steel', 'black', 'f4_blue', 'white',
        'red', 'velvet', 'leather', 'parchment', 'chain', 'emerald', 'wood', 'glow', 'crimson', 'copper', 'dial', 'face_kang',
        'hero_face', 'f4_logo']
MAT = {name: ((i % 5) * 16, (i // 5) * 16, 16, 16) for i, name in enumerate(MATS)}


def relic_texture():
    rnd = random.Random(7)
    im = Image.new('RGBA', (80, 80), (0, 0, 0, 255))
    px = im.load()
    base = {'kang_purple': (104, 52, 150), 'kang_blue': (52, 86, 176), 'gold': (222, 176, 64), 'silver': (188, 194, 200),
            'glass': (200, 232, 240), 'cube': (90, 200, 255), 'iron': (58, 60, 68), 'steel': (160, 166, 172),
            'black': (20, 20, 24), 'f4_blue': (40, 96, 200), 'white': (230, 232, 236), 'red': (176, 34, 40),
            'velvet': (96, 30, 40), 'leather': (96, 52, 34), 'parchment': (214, 196, 150), 'chain': (112, 116, 122),
            'emerald': (40, 190, 100), 'wood': (70, 44, 28), 'glow': (120, 255, 150), 'crimson': (150, 30, 38),
            'copper': (190, 110, 60), 'dial': (224, 214, 180), 'face_kang': (52, 86, 176), 'hero_face': (176, 34, 40),
            'f4_logo': (40, 96, 200)}
    for name, (ox, oy, w, h) in MAT.items():
        c0 = base[name]
        for y in range(h):
            for x in range(w):
                n = rnd.randint(-8, 8)
                c = (c0[0] + n, c0[1] + n, c0[2] + n)
                if name in ('gold', 'silver', 'steel', 'iron', 'copper', 'kang_purple', 'kang_blue', 'f4_blue', 'red'):
                    c = shade(c, 0.84 + 0.3 * (0.5 + 0.5 * math.sin((x + y) * 0.8)))
                    if rnd.random() < 0.05:
                        c = shade(c, 1.35)
                if name in ('kang_purple', 'kang_blue') and (x in (0, 15) or y in (0, 15)):
                    c = shade(c, 0.7)
                if name == 'glass':
                    c = (210, 236, 246) if (x + y) % 7 else (255, 255, 255)
                if name == 'cube':
                    d = max(abs(x - 7.5), abs(y - 7.5))
                    c = mix((240, 255, 255), (30, 120, 230), min(1, d / 8.0))
                    if d > 6.5:
                        c = (20, 80, 180)
                if name == 'glow':
                    c = mix((230, 255, 230), (60, 220, 110), math.hypot(x - 7.5, y - 7.5) / 10)
                if name == 'emerald':
                    c = shade(c, 0.7 + 0.6 * ((x + y) % 4 == 0))
                if name == 'chain':
                    link = (x % 4 in (0, 1)) != (y % 4 in (0, 1))
                    c = shade(c, 1.15 if link else 0.5)
                if name == 'wood':
                    c = shade(c, 0.85 + 0.2 * ((y * 3 + int(2 * math.sin(x * 0.7))) % 4 == 0))
                if name == 'velvet':
                    c = shade(c, 0.8 + 0.35 * (0.5 + 0.5 * math.sin(x * 0.8) * math.cos(y * 0.8)))
                if name == 'parchment':
                    c = shade(c, 0.92 if y % 2 else 1.0)
                if name == 'leather':
                    c = shade(c, 0.85 + 0.25 * rnd.random())
                    if x in (1, 14) or y in (1, 14):
                        c = (170, 132, 60)
                if name == 'dial':
                    dd = math.hypot(x - 7.5, y - 7.5)
                    c = (224, 214, 180) if dd < 7 else (120, 92, 48)
                    if abs((x - 2) - (y * 0.8)) < 0.7 and dd < 7:
                        c = (30, 26, 24)
                if name == 'face_kang':
                    # Kang's face plate: blue, the dark eye slits, the gold rim
                    c = (60, 96, 190)
                    if y in (5, 6) and (3 <= x <= 6 or 9 <= x <= 12):
                        c = (14, 16, 30)
                    if x in (0, 15) or y in (0, 15):
                        c = (222, 176, 64)
                    if 7 <= x <= 8 and 7 <= y <= 12:
                        c = (46, 74, 160)
                if name == 'hero_face':
                    # a captured hero's helmet: red, a gold face plate with glowing white eyes
                    c = (176, 34, 40)
                    if 3 <= x <= 12 and 3 <= y <= 14:
                        c = (214, 172, 64)
                        if y == 6 and (4 <= x <= 6 or 9 <= x <= 11):
                            c = (240, 250, 255)
                        if y == 12 and 6 <= x <= 9:
                            c = (120, 90, 40)
                if name == 'f4_logo':
                    c = (40, 96, 200)
                    dd = math.hypot(x - 7.5, y - 7.5)
                    if 5.5 <= dd < 7:
                        c = (236, 238, 240)
                    if (x == 6 and 3 <= y <= 11) or (y == 9 and 3 <= x <= 10) or (x + y == 9 and 3 <= x <= 6):
                        c = (236, 238, 240)
                    if abs(x - y) <= 0 and dd < 7:
                        c = (20, 20, 24)
                alpha = 255
                if name == 'glass':
                    alpha = 150 if (x + y) % 7 == 0 or x in (0, 15) else 56
                px[ox + x, oy + y] = tuple(clamp(v) for v in c[:3]) + (alpha,)
    im.save(TEX + 'relics.png')
    im.resize((640, 640), Image.NEAREST).save('/tmp/relics_tex.png')


def relics():
    relic_texture()
    tex = 'enhanced:block/latveria/relics'
    M = MAT
    A = 80
    models = {}

    # Kang the Conqueror's helmet, on a stand: the purple dome, the great flared fins of blue and gold at its sides, the
    # blue face plate with its dark eyes, a gold crest down the middle and the high collar behind
    m = Model(tex, A)
    m.box(5, 0, 5, 11, 1, 11, M['black']); m.box(7, 1, 7, 9, 2.5, 9, M['gold'])
    m.box(4.5, 2.5, 4.5, 11.5, 11, 11.5, M['kang_purple'])
    m.box(5.5, 11, 5.5, 10.5, 12.5, 10.5, M['kang_purple'])
    m.box(5, 3, 4, 11, 9.5, 4.6, M['face_kang'], faces={'north': M['face_kang']})
    m.box(7.3, 9.5, 3.8, 8.7, 13.2, 11.8, M['gold'])
    m.box(4.2, 9, 4.2, 11.8, 10, 11.8, M['gold'])
    for s in (-1, 1):
        x0 = 4.5 if s < 0 else 11.5
        # the fins: three plates rising and flaring out, blue edged in gold
        m.box(x0 - (2.5 if s < 0 else 0), 6, 6, x0 + (0 if s < 0 else 2.5), 9, 10, M['kang_blue'])
        m.box(x0 - (4.5 if s < 0 else -2.5), 8, 6.5, x0 + (-2.5 if s < 0 else 4.5), 13, 9.5, M['kang_blue'])
        m.box(x0 - (5.5 if s < 0 else -4.5), 11, 7, x0 + (-4.5 if s < 0 else 5.5), 15.5, 9, M['gold'])
        m.box(x0 - (1 if s < 0 else 0), 3, 5, x0 + (0 if s < 0 else 1), 7, 9, M['gold'])
    m.box(4, 2.5, 10.6, 12, 8, 12.6, M['kang_blue'])
    models['conqueror_helm'] = m

    # the Cosmic Cube in a case of glass on a black and gold stand: it glows blue
    m = Model(tex, A)
    m.box(3, 0, 3, 13, 2, 13, M['black']); m.box(3.5, 2, 3.5, 12.5, 2.6, 12.5, M['gold'])
    m.box(6, 5, 6, 10, 9, 10, M['cube'])
    m.box(7.2, 2.6, 7.2, 8.8, 5, 8.8, M['silver'])
    for cx, cz in ((3.5, 3.5), (11.7, 3.5), (3.5, 11.7), (11.7, 11.7)):
        m.box(cx, 2.6, cz, cx + 0.8, 12, cz + 0.8, M['gold'])
    m.box(3.5, 12, 3.5, 12.5, 12.8, 12.5, M['gold'])
    m.box(4.3, 2.6, 3.6, 11.7, 12, 3.7, M['glass'], faces={'up': None, 'down': None, 'east': None, 'west': None})
    m.box(4.3, 2.6, 12.3, 11.7, 12, 12.4, M['glass'], faces={'up': None, 'down': None, 'east': None, 'west': None})
    models['caged_star'] = m

    # a broken Fantastic Four device: a blue and white machine with the 4 on it, cracked open, a dial smashed, wires out
    m = Model(tex, A)
    m.box(2.5, 0, 4, 13.5, 7, 12, M['f4_blue']); m.box(3, 7, 4.5, 13, 8, 11.5, M['white'])
    m.box(4, 1.5, 3.4, 9, 6.5, 4.05, M['f4_logo'], faces={'north': M['f4_logo']})
    m.box(10, 2, 3.5, 12.6, 4.6, 4.05, M['dial'], faces={'north': M['dial']})
    m.box(5, 8, 6, 8.5, 8.7, 9.5, M['steel']); m.box(9.5, 8, 6.5, 12, 12.5, 8, M['white'])
    m.box(9, 12, 6, 12.6, 13, 8.5, M['f4_blue'])
    m.box(1, 0, 1.2, 6, 1.4, 2.6, M['copper']); m.box(6.4, 8, 9.6, 7.1, 12, 10.3, M['copper'])
    m.box(6.4, 11.6, 9.6, 8.6, 12.3, 10.3, M['red'])
    m.box(12.6, 0, 12.6, 14.6, 0.8, 14.6, M['white'])
    m.box(2, 2, 6, 2.6, 5, 10, M['steel']); m.box(13.4, 2, 6, 14, 5, 10, M['steel'])
    models['broken_engine'] = m

    # a captured hero's helmet on a stand: red with a gold face plate, white eyes gone dark (a hero who came for Doom)
    m = Model(tex, A)
    m.box(5, 0, 5, 11, 1, 11, M['black']); m.box(7, 1, 7, 9, 2.5, 9, M['steel'])
    m.box(4.5, 2.5, 4.5, 11.5, 11, 11.5, M['red'])
    m.box(5.5, 11, 5.5, 10.5, 12, 10.5, M['red'])
    m.box(5, 3, 4, 11, 10, 4.6, M['hero_face'], faces={'north': M['hero_face']})
    m.box(4.2, 5, 5, 4.6, 8, 9, M['gold']); m.box(11.4, 5, 5, 11.8, 8, 9, M['gold'])
    m.box(9.5, 8, 3.8, 10.2, 11.2, 4.2, M['black'])
    models['fallen_crown'] = m

    # a hero's blade, shattered, on a rack: the hilt and half the blade, the point before it
    m = Model(tex, A)
    m.box(1, 0, 6, 15, 1, 10, M['wood']); m.box(2, 1, 7, 4, 5, 9, M['wood']); m.box(11, 1, 7, 13, 5, 9, M['wood'])
    m.box(0.8, 4.8, 7.2, 2, 6.4, 8.8, M['gold']); m.box(2, 5.1, 7.5, 5.4, 6.1, 8.5, M['leather'])
    m.box(5.4, 3.6, 6.6, 6.5, 7.6, 9.4, M['gold']); m.box(5.7, 5.2, 6.2, 6.2, 6, 6.6, M['emerald'])
    m.box(6.5, 5, 7.55, 11.2, 6.2, 8.45, M['steel']); m.box(11.2, 5.2, 7.55, 12.4, 6, 8.45, M['steel'])
    m.box(7, 1, 3, 13.4, 1.6, 4.2, M['steel']); m.box(13.4, 1, 3.3, 14.6, 1.6, 3.9, M['steel'])
    m.box(4.6, 1, 4.4, 5.8, 1.5, 5.2, M['steel']); m.box(9.6, 0, 11.2, 10.6, 0.5, 12, M['steel'])
    models['shattered_blade'] = m

    # a book of dark arts under chains and a lock, a green stone glowing on its cover
    m = Model(tex, A)
    m.box(4, 0, 4, 12, 2, 12, M['wood']); m.box(3, 0, 3, 13, 0.8, 13, M['iron'])
    m.box(3.5, 2, 4, 12.5, 2.8, 12, M['leather']); m.box(3.5, 5.2, 4, 12.5, 6, 12, M['leather'])
    m.box(11.7, 2.8, 4, 12.5, 5.2, 12, M['leather']); m.box(3.8, 2.8, 4.3, 11.7, 5.2, 11.7, M['parchment'])
    m.box(3.1, 1.8, 7.3, 12.9, 6.3, 8.7, M['chain']); m.box(7.3, 1.8, 3.6, 8.7, 6.3, 12.4, M['chain'])
    m.box(7, 3, 3.1, 9, 5.2, 3.7, M['gold']); m.box(7.6, 5.2, 3.2, 8.4, 5.9, 3.6, M['iron'])
    m.box(6.5, 6, 6.5, 9.5, 6.5, 9.5, M['glow']); m.box(7.2, 6.5, 7.2, 8.8, 6.9, 8.8, M['gold'])
    models['chained_tome'] = m

    for name, model in models.items():
        mj = model.json()
        if name == 'caged_star':
            # the case's glass shows the cube inside
            mj['render_type'] = 'minecraft:translucent'
        dump(MODELS + 'relic_' + name + '.json', mj)
        dump(STATES + 'relic_' + name + '.json', facing_states({'': 'enhanced:block/latveria/relic_' + name}))
        item_files('relic_' + name, parent='enhanced:block/latveria/relic_' + name)
        loot('relic_' + name)


# ================================================================ the baskets

BASKET_MATS = ['wicker', 'wicker_rim', 'apple', 'pear', 'bread', 'cabbage', 'cheese', 'cloth']
BMAT = {name: ((i % 4) * 16, (i // 4) * 16, 16, 16) for i, name in enumerate(BASKET_MATS)}


def basket_texture():
    rnd = random.Random(11)
    im = Image.new('RGBA', (64, 64), (0, 0, 0, 255))
    px = im.load()
    for name, (ox, oy, w, h) in BMAT.items():
        for y in range(h):
            for x in range(w):
                n = rnd.randint(-8, 8)
                if name == 'wicker':
                    weave = ((x // 2 + y // 2) % 2 == 0)
                    c = shade((160, 116, 62), (1.15 if weave else 0.78) + n / 100)
                    if y % 4 == 3:
                        c = shade(c, 0.7)
                elif name == 'wicker_rim':
                    c = shade((130, 92, 48), 1.0 + 0.25 * (x % 3 == 0) + n / 100)
                elif name == 'apple':
                    dd = math.hypot((x % 8) - 3.5, (y % 8) - 3.5)
                    c = shade((196, 30, 34), 1.3 - dd / 6 + n / 100)
                    if (x % 8, y % 8) in ((2, 2), (3, 2)):
                        c = (255, 140, 130)
                    if dd > 3.8:
                        c = (110, 16, 20)
                elif name == 'pear':
                    dd = math.hypot((x % 8) - 3.5, (y % 8) - 3.5)
                    c = shade((170, 196, 70), 1.3 - dd / 6 + n / 100)
                    if dd > 3.8:
                        c = (90, 110, 30)
                elif name == 'bread':
                    c = shade((196, 134, 60), 1.0 + n / 100)
                    if (x + y * 2) % 6 == 0:
                        c = (238, 196, 120)
                    if y % 8 in (0, 7):
                        c = shade(c, 0.75)
                elif name == 'cabbage':
                    dd = math.hypot((x % 8) - 3.5, (y % 8) - 3.5)
                    c = shade((96, 160, 70), 1.2 - dd / 8 + n / 100)
                    if int(dd) % 2 == 0:
                        c = shade(c, 0.8)
                elif name == 'cheese':
                    c = shade((240, 200, 80), 1.0 + n / 100)
                    if rnd.random() < 0.05:
                        c = (200, 160, 50)
                    if y < 2:
                        c = (214, 160, 60)
                else:
                    c = shade((214, 206, 186), 1.0 + 0.1 * ((x + y) % 2) + n / 100)
                    if x % 4 == 0:
                        c = (170, 40, 40)
                px[ox + x, oy + y] = tuple(clamp(v) for v in c[:3]) + (255,)
    im.save(TEX + 'basket.png')


def baskets():
    basket_texture()
    tex = 'enhanced:block/latveria/basket'
    goods = ['apples', 'pears', 'bread', 'cabbages', 'cheese']
    for g, name in enumerate(goods):
        m = Model(tex, 64)
        # the basket: wicker walls, a rim, a cloth tucked in
        m.box(2, 0, 2, 14, 7, 14, BMAT['wicker'])
        m.box(1.6, 7, 1.6, 14.4, 8, 14.4, BMAT['wicker_rim'])
        m.box(3, 6, 3, 13, 7.5, 13, BMAT['cloth'])
        rnd = random.Random(g * 7 + 1)
        if name in ('apples', 'pears'):
            mat = BMAT['apple' if name == 'apples' else 'pear']
            spots = [(3.5, 3.5), (7, 3.5), (10.5, 3.5), (3.5, 7), (7, 7), (10.5, 7), (3.5, 10.5), (7, 10.5), (10.5, 10.5)]
            for (x, z) in spots:
                h = 7 + rnd.uniform(0, 0.8)
                m.box(x, h, z, x + 3, h + 3, z + 3, mat)
                if name == 'pears':
                    m.box(x + 0.7, h + 3, z + 0.7, x + 2.3, h + 4.2, z + 2.3, mat)
            for (x, z) in ((5, 5), (8.5, 6), (6.5, 8.5)):
                m.box(x, 10, z, x + 3, 13, z + 3, mat)
                m.box(x + 1.3, 13, z + 1.3, x + 1.7, 14, z + 1.7, BMAT['wicker_rim'])
        elif name == 'bread':
            for i, (x, z, along) in enumerate(((3, 3.5, True), (3, 8.5, True), (4, 6, False))):
                y = 7 if i < 2 else 10
                if along:
                    m.box(x, y, z, x + 10, y + 3.5, z + 4, BMAT['bread'])
                else:
                    m.box(x + 1.5, y, z - 2.5, x + 5.5, y + 3.5, z + 7.5, BMAT['bread'])
            m.box(9, 10, 9, 12.5, 13, 12.5, BMAT['bread'])
        elif name == 'cabbages':
            for (x, z, s) in ((3, 3, 5), (8, 3, 5), (3, 8, 5), (8, 8, 5), (5.5, 5.5, 5)):
                y = 7 if s == 5 and (x, z) != (5.5, 5.5) else 10.5
                m.box(x, y, z, x + s, y + 4, z + s, BMAT['cabbage'])
        else:
            m.box(3, 7, 3, 13, 10, 13, BMAT['cheese'])
            m.box(4, 10, 4, 12, 12.5, 12, BMAT['cheese'])
            m.box(8, 12.5, 4, 12, 13.2, 8, BMAT['wicker_rim'])
        dump(MODELS + 'basket_' + name + '.json', m.json())
    dump(STATES + 'latveria_basket.json', {'variants': {'goods=%d' % g: {'model': 'enhanced:block/latveria/basket_' + name}
                                                        for g, name in enumerate(goods)}})
    item_files('latveria_basket', parent='enhanced:block/latveria/basket_apples')
    loot('latveria_basket')


if __name__ == '__main__':
    statue()
    tapestry()
    banner()
    relics()
    baskets()
    print('ok')
