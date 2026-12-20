#!/usr/bin/env python3
"""Doctor Doom's long cape (Enhanced 3.29): the deep forest green of the film's cloak, heavy wool with long folds.

The texture is laid out as the Cloak of Levitation's (client/render/CloakLayer draws it): the outside x 0-31, y 0-47,
the lining x 32-63; the collar's strip (y 48-55) is left empty, so no collar is drawn: Doom's hood is his skin's.
Colours are taken from the skin Yuval chose (doom_skin_doomsday_64.png): its cape greens and its darkest shadow.

Run: python3 tools/doom/gen_doom_cape.py
"""
import math
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "..", "src", "main", "resources", "assets", "enhanced", "textures", "entity", "suit")

# the skin's greens: (30, 63, 37) the cloth in light, (29, 51, 33) its body, (24, 38, 30) its shadow
LIGHT = (40, 78, 47)
BODY = (29, 56, 35)
SHADOW = (21, 37, 27)
DEEP = (12, 22, 16)
LINING = (16, 26, 20)
LINING_D = (9, 15, 12)
HEM = (58, 66, 62)  # the dull grey-silver thread of the hem, as the armour's


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def main():
    rnd = random.Random(29)
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    px = im.load()
    for y in range(48):
        for x in range(32):
            # long folds running down: a light ridge and a dark valley every five or six pixels, widening to the hem
            v = y / 47.0
            phase = x / (5.0 + 1.5 * v) * 2 * math.pi
            fold = 0.5 + 0.5 * math.sin(phase + 0.6 * math.sin(y * 0.13))
            c = mix(SHADOW, LIGHT, 0.15 + 0.7 * fold)
            # the cloth darkens toward the edges and the hem, and at the shoulders where it is gathered
            edge = min(x, 31 - x) / 16.0
            c = mix(DEEP, c, 0.55 + 0.45 * min(1.0, edge * 2.0))
            if y < 3:
                c = mix(c, SHADOW, 0.5)
            if y >= 44:
                c = mix(c, DEEP, 0.4)
            if y == 45:
                c = HEM if x % 3 else mix(HEM, DEEP, 0.4)
            # the wool's grain
            f = 1.0 + (rnd.random() - 0.5) * 0.08
            c = tuple(max(0, min(255, int(c[i] * f))) for i in range(3))
            px[x, y] = c + (255,)
            # the lining: darker, almost black, the folds faint
            l = mix(LINING_D, LINING, 0.3 + 0.5 * fold)
            if y >= 45:
                l = mix(l, HEM, 0.25)
            g = 1.0 + (rnd.random() - 0.5) * 0.06
            px[32 + x, y] = tuple(max(0, min(255, int(l[i] * g))) for i in range(3)) + (255,)
    im.save(os.path.join(OUT, "doctor_doom_cape.png"))
    im.resize((512, 512), Image.NEAREST).save(os.path.join(HERE, "doom_cape_preview.png"))


if __name__ == "__main__":
    main()
