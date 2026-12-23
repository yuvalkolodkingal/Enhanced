"""Mystique's three looks (Eilon's skins): the Avengers: Doomsday and the X-Men comics ones as they are (in RGBA), and the
Days of Future Past one drawn again. The skin he sent for it (tools/mystique_dofp_src.png, an old 64x32 one) has eyes two
pixels tall that run into the nose, hair cut off in a straight line, and blotches for scales, with one arm and one leg
mirrored for both. The new one keeps its colours and is a 64x64 skin with slim arms like the other two: slicked-back red
hair, the face of the X-Men look, and the film's rows of scales on the shoulders, the outer arms, the flanks and the legs.
And the wings she grows (3.33), entity/mystique_wings.png.

    python3 tools/gen_mystique.py [doomsday.png xmen.png]     (without the two only the film look is drawn)
"""
import math
import sys
from functools import lru_cache
from pathlib import Path

from PIL import Image

SUITS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/enhanced/textures/entity/suit"

# the source's own blues, dark to light, and its hair
BLUES = ["#20285c", "#2d3777", "#384a8c", "#445ca0", "#587fbb", "#649ac1", "#99c3d8"]
HAIR = ["#74210f", "#a0311b", "#bb4c29", "#da7543", "#f49843"]


@lru_cache
def comics():
    return Image.open(SUITS / "mystique_classic.png").convert("RGBA")


def rgb(c):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def scale(x, y):
    """A field of scales: small dark ones set like bricks between blue ones, some of them catching the light."""
    if (x + y) % 2 == 0:
        return 1 if y % 4 < 2 else 2
    return 5 if (x + 3 * y) % 8 == 3 else 3


def blue(level):
    return rgb(BLUES[max(0, min(len(BLUES) - 1, level))])


def face(img, u, v, w, h, paint):
    for y in range(h):
        for x in range(w):
            c = paint(x, y)
            if c is not None:
                img.putpixel((u + x, v + y), blue(c) if isinstance(c, int) else c)


def box(img, u, v, w, h, d, paint):
    """The six faces of a cuboid of the skin; paint(side, x, y, width) gives each pixel."""
    for side, x, wide in (("right", u, d), ("front", u + d, w), ("left", u + d + w, d), ("back", u + 2 * d + w, w)):
        face(img, x, v + d, wide, h, lambda px, py, s=side, n=wide: paint(s, px, py, n))
    face(img, u + d, v, w, d, lambda px, py: paint("top", px, py, w))
    face(img, u + d + w, v, w, d, lambda px, py: paint("bottom", px, py, w))


# The front of the head: h is hair (its shade by the comb's lines), x the X-Men look's own pixel (3.33: Yuval asked for her
# comics face on this skin: orange eyes, dark red brows, red lips and the skull on her brow), and the film's scales beside it.
FACE = """
hhhhhhhh
hhhhhhhh
hxxxxxxh
xxxxxxxx
xxxxxxxx
4xxxxxx4
3xxxxxx3
2xxxxxx2
"""
# Where the skin is smooth it is light, with the scales at its edges: a mantle on the shoulders, the flanks, the hips.
CHEST = """
31344313
13244231
31455413
13444431
21344312
13244231
31355313
13444431
31344313
13244231
31322313
13133131
"""
BACK = """
31355313
13155131
31355313
13144131
31355313
13244231
21355312
13244231
31355313
13144131
31355313
13133131
"""
# (the first column is the outer side of the limb)
ARM = """
313
134
345
144
343
134
344
143
334
131
313
121
"""
LEG = """
3134
1344
3454
1454
3443
1343
3454
1444
3343
1313
3131
1212
"""


def rows(art):
    return art.strip().split("\n")


def hair(x, y, shade=0):
    """Combed straight back: strands along the comb, darker towards the nape."""
    strand = (0, 1, -1, 1, 2, 0, 1, -1)[x % 8] + (1 if (x * 3 + y) % 7 == 0 else 0)
    return rgb(HAIR[max(0, min(4, 2 + strand - shade))])


def head(side, x, y, w):
    if side == "top":
        return hair(x, y, 1 if x in (0, 7) or y > 6 else 0)
    if side == "bottom":
        return 1 if y > 1 else 2
    if side == "back":
        return hair(x, y, y // 3)
    if side in ("right", "left"):
        front = x if side == "left" else w - 1 - x  # 0 at the face, 7 at the back
        if front > (-1, -1, -1, 0, 2, 2, 3, 4)[y]:
            # (seen from the side the strands run back and down)
            return hair(y + front // 3, 0, (y + front) // 5)
        if front == 2 and y in (4, 5):
            return 2  # her ear, in shade
        return scale(front, y) if front or y > 4 else 4
    c = rows(FACE)[y][x]
    if c == "x":
        return comics().getpixel((8 + x, 8 + y))
    return hair(x, 0, y) if c == "h" else int(c)


def body(side, x, y, w):
    if side in ("right", "left", "top"):
        return scale(x, y)
    if side == "bottom":
        return 1
    return int(rows(CHEST if side == "front" else BACK)[y][x])


def limb(outer, art):
    def paint(side, x, y, w):
        if side == "bottom":
            return 1
        if side in ("top", outer):
            return scale(x, y)
        if side in ("front", "back"):
            near = x if (outer == "right") == (side == "front") else w - 1 - x
            return int(rows(art)[y][near])
        return scale(x, y) if y >= 9 else 3 if 0 < x < w - 1 else 2  # the inner side, in shade
    return paint


def film():
    img = Image.new("RGBA", (64, 64))
    box(img, 0, 0, 8, 8, 8, head)
    box(img, 16, 16, 8, 12, 4, body)
    box(img, 40, 16, 3, 12, 4, limb("right", ARM))
    box(img, 32, 48, 3, 12, 4, limb("left", ARM))
    box(img, 0, 16, 4, 12, 4, limb("right", LEG))
    box(img, 16, 48, 4, 12, 4, limb("left", LEG))
    return img


# ---- her wings (client.render.MystiqueWingsLayer: a picture of 32 by 32 pixels of her body, twice as fine) ----

WRIST = (11.0, -10.0)
TIPS = [(30.0, -11.0), (29.0, 5.0), (21.0, 14.0), (11.0, 16.0)]


def wings():
    """The skin of a wing: her blue, darker at the edges, a lighter vein along every finger, with rows of small scales."""
    img = Image.new("RGBA", (64, 64))
    veins = [(WRIST, tip) for tip in TIPS] + [((0.0, 0.0), WRIST)]
    for py in range(64):
        for px in range(64):
            x, y = px / 2 + 0.25, py / 2 - 14 + 0.25
            near = min(from_line(x, y, a, b) for a, b in veins)
            out = math.hypot(x - WRIST[0], y - WRIST[1])
            if near < 0.45:
                level = 5
            elif near < 1.0:
                level = 1
            else:
                row = int(out / 1.5)
                along = int(math.degrees(math.atan2(y - WRIST[1], x - WRIST[0])) / 7 + (row % 2) * 0.5)
                level = 2 + (row + along) % 2 + (1 if (3 * row + 5 * along) % 11 == 0 else 0)
                if out > 21 or near > 4.5:
                    level -= 1
            img.putpixel((px, py), blue(level))
    img.save(SUITS.parent / "mystique_wings.png")
    # (the arm and the fingers: Nightcrawler's tail in her blues)
    tail = Image.open(SUITS.parent / "nightcrawler_tail.png").convert("RGBA")
    light = tail.convert("L")
    low, high = light.getextrema()
    bone = Image.new("RGBA", tail.size)
    for y in range(tail.height):
        for x in range(tail.width):
            level = 1 + round(4 * (light.getpixel((x, y)) - low) / max(1, high - low))
            bone.putpixel((x, y), blue(level)[:3] + (tail.getpixel((x, y))[3],))
    bone.save(SUITS.parent / "mystique_wing_bone.png")


def from_line(x, y, a, b):
    dx, dy = b[0] - a[0], b[1] - a[1]
    t = max(0.0, min(1.0, ((x - a[0]) * dx + (y - a[1]) * dy) / (dx * dx + dy * dy)))
    return math.hypot(x - a[0] - t * dx, y - a[1] - t * dy)


def main():
    if len(sys.argv) > 2:
        for name, path in (("doomsday", sys.argv[1]), ("classic", sys.argv[2])):
            skin = Image.open(path).convert("RGBA")
            assert skin.size == (64, 64)
            skin.save(SUITS / f"mystique_{name}.png")
    film().save(SUITS / "mystique_film.png")
    wings()


if __name__ == "__main__":
    main()
