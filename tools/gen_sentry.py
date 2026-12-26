"""The Sentry's small art (3.37): the masks of his glowing eyes; (3.40) the shadow the Void turns the world to, and the icon of
who is blinded by the Sun Beam. (His four skins are the ones Eilon sent.)

    python3 tools/gen_sentry.py
"""
import random
from pathlib import Path

from PIL import Image

ENTITY = Path(__file__).resolve().parent.parent / "src/main/resources/assets/enhanced/textures/entity"

GOLD = (255, 200, 60, 255)
SUN = (255, 246, 200, 255)
RIM = (255, 170, 30, 130)
WHITE = (255, 255, 255, 255)
PALE = (200, 200, 214, 110)


def mask(name, size, pixels):
    img = Image.new("RGBA", (size, size))
    for (x, y), colour in pixels.items():
        img.putpixel((x, y), colour)
    img.save(ENTITY / (name + ".png"))


# his look: the eyes themselves, and their light on the lids
mask("sentry_eyes", 64, {
    (9, 11): RIM, (10, 11): RIM, (13, 11): RIM, (14, 11): RIM,
    (9, 12): GOLD, (10, 12): SUN, (13, 12): SUN, (14, 12): GOLD,
})
# the Void of the film: two points of white in the black (its skin is twice as fine)
mask("sentry_void_eyes_mcu", 128, {
    (20, 24): WHITE, (27, 24): WHITE,
    (19, 24): PALE, (21, 24): PALE, (26, 24): PALE, (28, 24): PALE,
    (20, 23): PALE, (27, 23): PALE, (20, 25): PALE, (27, 25): PALE,
})
# the Void of the comics: his eyes are painted on the hat layer
mask("sentry_void_eyes_comics", 64, {
    (41, 12): WHITE, (42, 12): WHITE, (45, 12): WHITE, (46, 12): WHITE,
})


# ---- 3.40 ----
TEXTURES = ENTITY.parent

# the shadow: all but black, with a breath of violet that drifts through it (and joins at the edges)
random.seed(340)
shadow = Image.new("RGBA", (16, 16), (6, 5, 9, 255))
for _ in range(9):
    x, y = random.randrange(16), random.randrange(16)
    for i in range(random.randrange(3, 8)):
        shadow.putpixel(((x + i) % 16, (y + (i // 3)) % 16), random.choice([(10, 8, 15, 255), (13, 10, 20, 255), (3, 2, 4, 255)]))
shadow.save(TEXTURES / "block/shadow.png")

# what grows, in shadow
plant = Image.new("RGBA", (16, 16))
for x, top, lean in ((3, 8, -1), (5, 4, 0), (7, 6, 1), (9, 3, 0), (11, 7, 1), (13, 9, 1)):
    for y in range(top, 16):
        plant.putpixel((min(15, max(0, x + (lean if y < top + 3 else 0))), y), (12, 9, 18, 255) if y < top + 2 else (5, 4, 8, 255))
plant.save(TEXTURES / "block/shadow_plant.png")

# blinded: an eye full of light
BLIND = [
    "..................",
    "........r.........",
    "...r....r....r....",
    "....r.......r.....",
    "..................",
    "......kkkkkk......",
    "....kkyyyyyykk....",
    "...kyyywwwwyyyk...",
    "..kyyywwwwwwyyyk..",
    "..kyyywwwwwwyyyk..",
    "...kyyywwwwyyyk...",
    "....kkyyyyyykk....",
    "......kkkkkk......",
    "..................",
    "....r.......r.....",
    "...r....r....r....",
    "........r.........",
    "..................",
]
blind = Image.new("RGBA", (18, 18))
COLOURS = {"r": (255, 190, 50, 255), "k": (96, 60, 10, 255), "y": (255, 224, 110, 255), "w": (255, 255, 240, 255)}
for y, row in enumerate(BLIND):
    for x, c in enumerate(row):
        if c != ".":
            blind.putpixel((x, y), COLOURS[c])
blind.save(TEXTURES / "mob_effect/sun_blind.png")


# ---- his capes: the outside x 1-10, the lining x 12-21, y 1-16 (the elytra's half gets the same cloth) ----

def cape(name, folds, lining, trim=None, clasp=None, streaks=None, fade=0.0):
    """folds: the shades of the cloth from its shadow to its light; trim: a border; streaks: what runs up from the hem."""
    random.seed(name)
    img = Image.new("RGBA", (64, 32))
    # how the cloth falls: three folds across the ten columns
    shade = [2, 3, 1, 0, 2, 3, 2, 0, 1, 2]
    high = [random.randrange(3, 9) for _ in range(12)]

    def cloth(x, y, colours, h=16):
        c = colours[min(len(colours) - 1, shade[x % 10])]
        if random.random() < 0.10:
            c = colours[max(0, shade[x % 10] - 1)]
        k = 1.0 - fade * y / h
        return tuple(int(v * k) for v in c) + (255,)

    for x in range(0, 46):
        for y in range(0, 22):
            if y == 0 and (x in (0, 21, 22, 23)):
                continue
            if y >= 17 and x < 22:
                continue
            inside = 11 <= x <= 21
            img.putpixel((x, y), cloth(x - 1 if x else 0, y, lining if inside else folds, 22 if x >= 22 else 16))
    for x in range(1, 11):
        if streaks:
            for y in range(17 - high[x], 17):
                img.putpixel((x, y), streaks[(x + y) % len(streaks)] + (255,))
        if trim:
            img.putpixel((x, 16), trim[1] + (255,))
            img.putpixel((x, 15), trim[0] + (255,))
    if trim:
        for y in range(1, 17):
            img.putpixel((1, y), trim[0] + (255,))
            img.putpixel((10, y), trim[1] + (255,))
        for x in range(12, 22):
            img.putpixel((x, 16), trim[1] + (255,))
        for y in range(1, 17):
            img.putpixel((0, y), trim[1] + (255,))
            img.putpixel((11, y), trim[1] + (255,))
    if clasp:
        for x in (1, 2, 9, 10):
            img.putpixel((x, 1), clasp[0] + (255,))
            img.putpixel((x, 2), clasp[1] + (255,))
        for x in range(1, 11):
            img.putpixel((x, 0), clasp[1] + (255,))
    img.save(ENTITY / "suit" / (name + "_cape.png"))


# the film: midnight blue with a border of gold
cape("sentry_mcu", [(16, 18, 48), (22, 25, 64), (28, 32, 80), (36, 41, 98)], [(12, 13, 34), (16, 18, 46), (20, 23, 56), (24, 27, 64)],
     trim=((214, 166, 58), (160, 114, 32)), clasp=((246, 206, 104), (206, 154, 48)))
# the comics: a bright blue cape
cape("sentry_comics", [(10, 44, 92), (14, 58, 118), (20, 74, 146), (32, 94, 176)], [(8, 32, 68), (10, 40, 84), (13, 48, 98), (16, 56, 112)],
     clasp=((255, 214, 64), (222, 162, 20)))
# the Void of each: the same cloth turned to shadow, black to the hem; the comics' has its red under it
cape("sentry_mcu_void", [(9, 9, 12), (14, 14, 18), (19, 19, 24), (27, 26, 33)], [(4, 4, 6), (7, 7, 9), (9, 9, 12), (12, 12, 15)],
     streaks=[(3, 3, 4), (5, 4, 7), (2, 2, 3)], fade=0.5)
cape("sentry_comics_void", [(12, 11, 13), (18, 17, 20), (24, 23, 27), (33, 31, 36)], [(72, 10, 14), (96, 14, 18), (122, 18, 22), (146, 24, 28)],
     streaks=[(4, 3, 5), (9, 5, 7), (3, 2, 3)], fade=0.4)
