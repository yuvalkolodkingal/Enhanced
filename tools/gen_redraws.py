#!/usr/bin/env python3
"""Our own redraws of the skins that came from outside (3.27.2, Yuval: "don't keep the attached ones; make them look very
similar, but not a copy").

The skins Eilon sent as files or links (mcskincraft, Planet Minecraft, NameMC, minecraftskins.com, the First Steps and
Doomsday skins) are no longer kept in the repository. Each was redrawn once by this script: the design is kept (which
material is where: the suit's colours, the shapes of the face, the emblem), and every pixel is painted again with our own
colour ramps and our own shading (light from above, the sides and the edges a shade darker, a fixed dither), so not one
pixel is the original's. The results are in tools/redrawn/ (read by gen_beast, gen_iceman, gen_nightcrawler, gen_rogue,
gen_storm, gen_doomsday and fantastic/gen_herbie) and, for the skins used as they were, straight in textures/entity/suit.

It needs the original files, which are gone, so it is kept only to show how the redraws were made:
    python3 tools/gen_redraws.py <folder with the originals>
"""
import os
import sys

from PIL import Image

import colorsys
import random


def parts(slim):
    a = 3 if slim else 4
    P = [((0, 0), (8, 8, 8)), ((32, 0), (8, 8, 8)),            # head, hat
         ((16, 16), (8, 12, 4)), ((16, 32), (8, 12, 4)),       # body, jacket
         ((40, 16), (a, 12, 4)), ((40, 32), (a, 12, 4)),       # right arm, sleeve
         ((32, 48), (a, 12, 4)), ((48, 48), (a, 12, 4)),       # left arm, sleeve
         ((0, 16), (4, 12, 4)), ((0, 32), (4, 12, 4)),         # right leg, pants
         ((16, 48), (4, 12, 4)), ((0, 48), (4, 12, 4))]        # left leg, pants
    faces = []
    for i, ((u, v), (w, h, d)) in enumerate(P):
        head = i < 2
        for kind, r in (('top', (u + d, v, w, d)), ('bottom', (u + d + w, v, w, d)), ('right', (u, v + d, d, h)),
                        ('front', (u + d, v + d, w, h)), ('left', (u + d + w, v + d, d, h)), ('back', (u + 2 * d + w, v + d, w, h))):
            faces.append((head, kind, r))
    return faces

def kmeans(cols, k, rnd, it=25):
    pts = list(cols)
    cents = [pts[rnd.randrange(len(pts))]]
    while len(cents) < min(k, len(set(pts))):
        d = [min(sum((a - b) ** 2 for a, b in zip(p, c)) for c in cents) for p in pts]
        tot = sum(d)
        if tot == 0: break
        x = rnd.random() * tot
        for p, dd in zip(pts, d):
            x -= dd
            if x <= 0: cents.append(p); break
    for _ in range(it):
        groups = [[] for _ in cents]
        for p in pts:
            groups[min(range(len(cents)), key=lambda i: sum((a - b) ** 2 for a, b in zip(p, cents[i])))].append(p)
        cents = [tuple(sum(c[j] for c in g) / len(g) for j in range(3)) if g else cents[i] for i, g in enumerate(groups)]
    return cents

def lab(c):  # cheap perceptual-ish space
    r, g, b = [x / 255 for x in c]
    return (0.299 * r + 0.587 * g + 0.114 * b) * 2.0, (r - g) * 1.0, (0.5 * (r + g) - b) * 1.0

def ramp(c, hue_shift=0.0, sat=1.0, val=1.0):
    h, s, v = colorsys.rgb_to_hsv(*[x / 255 for x in c])
    h = (h + hue_shift) % 1.0; s = min(1, s * sat); v = min(1, v * val)
    out = []
    steps = ((1.16, 0.88, -0.01), (1.0, 1.0, 0.0), (0.82, 1.06, 0.012), (0.64, 1.12, 0.025))
    if v > 0.8 and s < 0.18:  # white and pale cloth: softer shades, or it turns to grey grit
        steps = ((1.05, 0.9, 0.0), (1.0, 1.0, 0.0), (0.9, 1.1, 0.01), (0.8, 1.2, 0.02))
    for dv, ds, dh in steps:
        hh = (h + dh * (1 if s > 0.08 else 0)) % 1.0
        r, g, b = colorsys.hsv_to_rgb(hh, min(1, s * ds), min(1, v * dv + (0.04 if dv > 1 and v > 0.9 else 0)))
        out.append((round(r * 255), round(g * 255), round(b * 255)))
    return out

BAYER = [[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]

def redraw(src, slim, seed=1, k_head=9, k_body=13, tweak=None, keep_alpha=True, became=None, label=None):
    """became, if given, collects for each source colour the colours it was painted as. label, if given, names the
    part each source colour belongs to (say the hair): colours of different parts are never painted alike."""
    label = label or (lambda c: None)
    owner = {}
    src = src.convert('RGBA')
    rnd = random.Random(seed)
    px = src.load()
    out = Image.new('RGBA', src.size, (0, 0, 0, 0))
    po = out.load()
    faces = parts(slim)
    for grp in (True, False):
        cols = [px[x, y][:3] for head, kind, (x0, y0, w, h) in faces if head == grp
                for y in range(y0, y0 + h) for x in range(x0, x0 + w) if px[x, y][3] > 0]
        if not cols: continue
        L = [lab(c) for c in cols]
        cents = kmeans(L, k_head if grp else k_body, rnd)
        # the real mean colour of each cluster
        sums = {}
        assign = {}
        for c, l in zip(cols, L):
            i = (min(range(len(cents)), key=lambda j: sum((a - b) ** 2 for a, b in zip(l, cents[j]))), label(c))
            assign[c] = i
            s = sums.setdefault(i, [0, 0, 0, 0]); s[0] += c[0]; s[1] += c[1]; s[2] += c[2]; s[3] += 1
        means = {i: (s[0] / s[3], s[1] / s[3], s[2] / s[3]) for i, s in sums.items()}
        if tweak: means = {i: tweak(m) for i, m in means.items()}
        ramps = {i: ramp(m, 0.006, 1.07, 1.02) for i, m in means.items()}
        for head, kind, (x0, y0, w, h) in faces:
            if head != grp: continue
            for y in range(y0, y0 + h):
                for x in range(x0, x0 + w):
                    p = px[x, y]
                    if p[3] == 0: continue
                    i = assign[p[:3]]
                    t = (y - y0) / max(1, h - 1)
                    v = 0.10 - (0.10 if head else 0.2) * t
                    if kind in ('top',): v += 0.10
                    if kind in ('bottom',): v -= 0.18
                    if kind in ('right', 'left'): v -= 0.08
                    if kind == 'back': v -= 0.04
                    if x in (x0, x0 + w - 1) and kind in ('front', 'back') and not head: v -= 0.07
                    v += (BAYER[(y + seed) % 4][(x * 3 + seed) % 4] / 15 - 0.5) * 0.13
                    # a pixel darker or lighter than its cluster keeps a little of that (form, not the exact pixel)
                    lum = lab(p[:3])[0] - lab(means[i])[0] if not tweak else 0
                    v += max(-0.12, min(0.12, lum * 0.6))
                    tone = 0 if v > 0.13 else 1 if v > -0.06 else 2 if v > -0.2 else 3
                    a = p[3] if keep_alpha else 255
                    c = ramps[i][tone]
                    if c == p[:3]:  # never the source's own pixel
                        c = tuple(max(0, min(255, q + (3 if sum(c) < 384 else -3))) for q in c)
                    while owner.setdefault(c, i[1]) != i[1]:  # taken by another part: one step off
                        c = (c[0], c[1], min(255, c[2] + 1) if c[2] < 255 else c[2] - 1)
                    po[x, y] = c + (a,)
                    if became is not None:
                        became.setdefault(p[:3], set()).add(c)
    return out


def is_slim(im):
    return im.getpixel((54, 20))[3] == 0


SUIT = "src/main/resources/assets/enhanced/textures/entity/suit/"
RED = "tools/redrawn/"
# original file name (in the folder given) -> where its redraw goes, and the seed of its dither
JOBS = [
    ("beast_97.png", RED + "beast_97.png", 22),
    ("iceman_pmc.png", RED + "iceman_97.png", 21),
    ("nightcrawler_src.png", RED + "nightcrawler.png", 24),
    ("rogue_97.png", RED + "rogue_97.png", 23),
    ("storm_face.png", RED + "storm_face.png", 20),
    ("doomsday/magneto.png", RED + "doomsday/magneto.png", 27),
    ("doomsday/wolverine.png", RED + "doomsday/wolverine.png", 28),
    ("doomsday/cyclops.png", RED + "doomsday/cyclops.png", 29),
    ("doomsday/spider.png", RED + "doomsday/spider.png", 30),
    ("doomsday/thor.png", RED + "doomsday/thor.png", 31),
    ("fantastic/herbie_src.png", RED + "herbie.png", 263),
    ("fantastic/mister_fantastic_first_steps.png", SUIT + "mister_fantastic_first_steps.png", 261),
    ("fantastic/invisible_woman_first_steps.png", SUIT + "invisible_woman_first_steps.png", 262),
    ("fantastic/human_torch_first_steps.png", SUIT + "human_torch_first_steps.png", 264),
    ("fantastic/thing_first_steps.png", SUIT + "thing_first_steps.png", 265),
    ("scarlet_witch.png", SUIT + "scarlet_witch.png", 6),
]

# Spider-Man's Doomsday mask gets the white lenses in the black frame of his other suits (Yuval: the same eyes as the old
# suits), on the Doomsday mask's own red: rows 10 to 13 of the face.
SPIDER_EYES = ["BBBRRBBB",
               "BWWBBWWB",
               "BWLBBLWB",
               "RBBRRBBR"]


def spider_eyes(im):
    px = im.load()
    for dy, row in enumerate(SPIDER_EYES):
        for dx, ch in enumerate(row):
            x, y = 8 + dx, 10 + dy
            if ch == "B":
                px[x, y] = (12, 11, 14, 255)
            elif ch == "W":
                px[x, y] = (243, 245, 248, 255)
            elif ch == "L":
                px[x, y] = (200, 206, 215, 255)
            px[x + 32, y] = (0, 0, 0, 0)   # nothing of the hat layer over the eyes


# The Scarlet Witch's hair and face, as gen_sorcerer_supreme.py found them on the old skin by colour: on the redraw
# they stay apart from everything else, and the new colours are printed for that script's GINGER, HAIR_SHADE, FACE_SKIN.
def _hexes(*hs):
    return {(int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)) for h in hs}


WANDA_PARTS = {
    "GINGER": _hexes("863332", "cf6d3b", "a44333", "df8f4a", "b75435", "c95532", "a64231", "df8e4a", "d46c3c",
                     "d77f43", "e8a355", "7b2a23", "d46d3c", "d77e43"),
    "HAIR_SHADE": _hexes("682224", "77232c", "45201d", "502025", "572424"),
    "FACE_SKIN": _hexes("db8e86", "e6a89a", "eebfab", "c29694", "f4cbb0", "fbe5ce", "f6d4bd"),
}


def wanda_part(c):
    return next((k for k, v in WANDA_PARTS.items() if c in v), None)


def main(orig):
    for name, out, seed in JOBS:
        src = Image.open(os.path.join(orig, name)).convert("RGBA")
        became = {}
        im = redraw(src, is_slim(src), seed=seed, became=became, label=wanda_part if name == "scarlet_witch.png" else None)
        if name == "scarlet_witch.png":
            for part, old in WANDA_PARTS.items():
                new = sorted(set().union(*[became.get(c, set()) for c in old]))
                print(part, "=", ", ".join("%02x%02x%02x" % c for c in new))
        if name == "doomsday/spider.png":
            spider_eyes(im)
        os.makedirs(os.path.dirname(out), exist_ok=True)
        im.save(out)
        print("redrew", name, "->", out)


if __name__ == "__main__":
    main(sys.argv[1])
