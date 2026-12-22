"""Mystique's three looks (Eilon's skins): the Avengers: Doomsday and the X-Men comics ones as they are (in RGBA), and the
Days of Future Past one drawn again. The skin he sent for it (tools/mystique_dofp_src.png, an old 64x32 one) has eyes two
pixels tall that run into the nose, hair cut off in a straight line, and blotches for scales, with one arm and one leg
mirrored for both. The new one keeps its colours and is a 64x64 skin with slim arms like the other two: slicked-back red
hair, yellow eyes, and the film's rows of scales on the brow, the shoulders, the outer arms, the flanks and the legs.

    python3 tools/gen_mystique.py [doomsday.png xmen.png]     (without the two only the film look is drawn)
"""
import sys
from pathlib import Path

from PIL import Image

SUITS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/enhanced/textures/entity/suit"

# the source's own blues, dark to light, and its hair
BLUES = ["#20285c", "#2d3777", "#384a8c", "#445ca0", "#587fbb", "#649ac1", "#99c3d8"]
HAIR = ["#74210f", "#a0311b", "#bb4c29", "#da7543", "#f49843"]
YELLOW, PUPIL, LIPS = "#f6e04a", "#1a1433", "#33306b"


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


# The front of the head: h is hair (its shade by the comb's lines), y the yellow of the eyes, p their pupils, l the lips.
FACE = """
hhhhhhhh
hh5hh5hh
h564465h
r401104r
2yp44py2
34455443
234ll432
12344321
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
    named = {"y": YELLOW, "p": PUPIL, "l": LIPS, "r": HAIR[1]}
    return hair(x, 0, y) if c == "h" else rgb(named[c]) if c in named else int(c)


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


def main():
    if len(sys.argv) > 2:
        for name, path in (("doomsday", sys.argv[1]), ("classic", sys.argv[2])):
            skin = Image.open(path).convert("RGBA")
            assert skin.size == (64, 64)
            skin.save(SUITS / f"mystique_{name}.png")
    film().save(SUITS / "mystique_film.png")


if __name__ == "__main__":
    main()
