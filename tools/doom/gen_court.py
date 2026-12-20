"""The textures of Doctor Doom's court (3.29): the boss's cape and the glow of the magic in his hands, the Book of Doom and
Doom's Mask. Run from the repo root: python3 tools/doom/gen_court.py  (writes into src/main/resources/assets/enhanced/textures
and a 10x preview of each into build/court_preview/).

Doom's own skin is NOT drawn here: the user's skin (refs/doom_skin_doomsday_64.png) is used as it is, copied to
textures/entity/asgardian/doctor_doom.png. The glow is made from it (the pixels of his hands), and the cape matches its greens.
"""
import os
import random
from PIL import Image

OUT = "src/main/resources/assets/enhanced/textures"
PREVIEW = "build/court_preview"
SKIN = os.path.join(OUT, "entity/asgardian/doctor_doom.png")
random.seed(329)


def rgb(h, a=255):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (c[3] if len(c) > 3 else 255,)


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


def save(im, path, scale=10):
    full = os.path.join(OUT, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    im.save(full)
    os.makedirs(PREVIEW, exist_ok=True)
    big = im.resize((im.width * scale, im.height * scale), Image.NEAREST)
    bg = Image.new("RGBA", big.size, (70, 70, 78, 255))
    bg.alpha_composite(big)
    bg.save(os.path.join(PREVIEW, os.path.basename(path)))


# ---------------------------------------------------------------------------------------------------------------------
# The cape (the game's cloak layout, 64x32: the cloak box is 10x16x1 at texture (0,0)).
# Deep forest green like the poster's: long vertical folds, light on the ridges, near-black in the valleys, a thin darker
# hem and a darker lining on the inside face.

CAPE_MID = rgb(0x1E4A2A)
CAPE_HI = rgb(0x3A7A48)
CAPE_LO = rgb(0x0C2212)
LINING = rgb(0x10261A)


def fold(x, w):
    """The light across the cape at column x of w: three soft folds."""
    import math
    t = x / max(1, w - 1)
    return 0.5 + 0.5 * math.sin(t * math.pi * 3.0 + 0.6)


def cape():
    im = Image.new("RGBA", (64, 32), (0, 0, 0, 0))

    def face(x0, y0, w, h, lining=False):
        for j in range(h):
            for i in range(w):
                f = fold(i, w)
                if lining:
                    c = shade(LINING, 0.85 + 0.3 * f)
                else:
                    c = mix(CAPE_LO, CAPE_HI, f * 0.85) if f > 0.5 else mix(CAPE_LO, CAPE_MID, f * 2.0)
                # the weave: a little noise, a touch darker toward the hem, lighter at the shoulders
                c = shade(c, 1.0 + random.uniform(-0.05, 0.05) + (0.08 if j < 2 else 0.0) - 0.12 * (j / h))
                if j == h - 1:
                    c = shade(c, 0.6)  # the hem
                im.putpixel((x0 + i, y0 + j), c)

    face(1, 1, 10, 16)              # outside (seen from behind)
    face(12, 1, 10, 16, lining=True)  # inside (towards his back)
    face(0, 1, 1, 16)               # edges
    face(11, 1, 1, 16)
    face(1, 0, 10, 1)               # top (the shoulders)
    face(11, 0, 10, 1, lining=True)  # bottom edge
    save(im, "entity/court/doctor_doom_boss_cape.png")


# ---------------------------------------------------------------------------------------------------------------------
# The glow of his hands: from his skin, the lowest rows of both arms (and their sleeves) and their bottom faces, in Doom's
# green, brightest at the fingertips. Drawn with the "eyes" render type, so black is nothing and colour is light.

GLOW = rgb(0x2BD957)
GLOW_CORE = rgb(0xD8FFE0)


def glow():
    skin = Image.open(SKIN).convert("RGBA")
    im = Image.new("RGBA", (64, 64), (0, 0, 0, 0))

    def hand(side_x, side_y, bottom_x, bottom_y):
        # the four sides: 16 wide, rows 9..11 of the arm's 12 (the hand), faded up the wrist
        for row, f in ((9, 0.35), (10, 0.7), (11, 1.0)):
            for i in range(16):
                x, y = side_x + i, side_y + row
                if skin.getpixel((x, y))[3] > 0:
                    im.putpixel((x, y), shade(mix(GLOW, GLOW_CORE, 0.35 * f), f))
        for j in range(4):
            for i in range(4):
                if skin.getpixel((bottom_x + i, bottom_y + j))[3] == 0:
                    continue
                im.putpixel((bottom_x + i, bottom_y + j), mix(GLOW, GLOW_CORE, 0.5 if 0 < i < 3 and 0 < j < 3 else 0.15))

    hand(40, 20, 48, 16)   # right arm
    hand(32, 52, 40, 48)   # left arm
    hand(40, 36, 48, 32)   # right sleeve (the gauntlet's outer layer)
    hand(48, 52, 56, 48)   # left sleeve
    save(im, "entity/court/doctor_doom_boss_glow.png")


# ---------------------------------------------------------------------------------------------------------------------
# The items (16x16), drawn from character maps so every pixel is placed by hand.

def from_map(rows, palette):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                im.putpixel((x, y), palette[ch])
    return im


# Doom's Mask: the film's silver mask seen from the front, a little from above: the domed brow, the heavy brow ridge over
# two narrow dark eye slits, the straight nose ridge, the cheek plates with their rivets, the grille of the mouth, and a
# crack from his defeat running down from the left brow. Rimmed in the dark green of his hood.
MASK = [
    "....hHHHHHHh....",
    "...hHsSSSSsHh...",
    "..hHsSWWWScsHh..",
    "..HsSWWSSSScsH..",
    ".hHsSSSSSSScsHh.",
    ".HdddddSSdddddH.",
    ".HkkkkdSSdkkkkH.",
    ".HdkkdsWSsdkkdH.",
    ".HrsSSsWSsScsrH.",
    ".HsSSSSWSsSSScH.",
    ".hHsSSSSSsSSsHh.",
    "..HrsdmmmmdsrH..",
    "..hHsmgmgmgsHh..",
    "...hHsdmmdsHh...",
    "....hHsSSsHh....",
    ".....hhHHhh.....",
]
MASK_PAL = {
    "h": rgb(0x0F2416),   # the hood's green, deep
    "H": rgb(0x1E4A2A),   # the hood's green
    "s": rgb(0x7D848C),   # steel in shadow
    "S": rgb(0xAEB6BE),   # steel
    "W": rgb(0xE8EEF2),   # the light on the dome
    "d": rgb(0x4A5057),   # the brow ridge's underside, the deep edges
    "k": rgb(0x0A0C0D),   # the eye slits
    "r": rgb(0xD9DEE2),   # the rivets
    "c": rgb(0x2A2E33),   # the crack
    "m": rgb(0x2C3136),   # the mouth grille's dark
    "g": rgb(0x8A929A),   # the grille's bars
}


# The Book of Doom: a heavy black leather book standing a little turned, the spine down its left side with raised bands,
# the pages' pale edge along the right and the bottom, two iron clasps holding it shut, and on the cover the glowing green
# sigil of Doom's mask (its outline, its eye slits, its mouth) with a faint green halo.
BOOK = [
    "..LLLLLLLLLLLL..",
    ".BlLLLLLLLLLLLp.",
    ".BlLLLgggggLLLpi",
    ".BlLLgOOOOOgLLpI",
    ".BbLgOoGGGoOgLpi",
    ".BlLgOGGGGGOgLp.",
    ".BlLgOkkGkkOgLp.",
    ".BbLgOGGOGGOgLpi",
    ".BlLgOGmmmGOgLpI",
    ".BlLLgOGGGOgLLpi",
    ".BbLLLgOOOgLLLp.",
    ".BlLLLLgggLLLLp.",
    ".BlLLLLLLLLLLLp.",
    ".BbLLLLLLLLLLLpp",
    ".BBPPPPPPPPPPPP.",
    "..bbbbbbbbbbbb..",
]
BOOK_PAL = {
    "L": rgb(0x17191A),   # the black leather
    "l": rgb(0x26292B),   # the leather's sheen along the spine's edge
    "B": rgb(0x0B0C0D),   # the spine
    "b": rgb(0x34383B),   # the spine's raised bands, the bottom edge
    "p": rgb(0xCFC6A8),   # the pages
    "P": rgb(0xB4AA8A),   # the pages' bottom
    "i": rgb(0x5E6469),   # the clasps' iron
    "I": rgb(0x9AA1A6),   # the clasps' iron in the light
    "g": rgb(0x12301B),   # the sigil's halo on the leather
    "G": rgb(0x0E3A1A),   # the mask of the sigil, in shadow inside its glowing outline
    "O": rgb(0x2BD957),   # the sigil (Doom's green)
    "o": rgb(0xB8FFC8),   # its brightest
    "k": rgb(0x7CF59A),   # the sigil's eye slits, burning
    "m": rgb(0x2BD957),   # the sigil's mouth
}


def items():
    save(from_map(MASK, MASK_PAL), "item/doom_mask.png")
    save(from_map(BOOK, BOOK_PAL), "item/dark_book.png")


if __name__ == "__main__":
    for rows in (MASK, BOOK):
        assert len(rows) == 16 and all(len(r) == 16 for r in rows), [len(r) for r in rows]
    cape()
    glow()
    items()
    print("court textures written")
