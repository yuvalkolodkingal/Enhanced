"""Shang-Chi's small art (3.36): the gold of the Ten Rings, the HUD's two ring marks and the icon of Bound by the Rings.
(His skins are the ones Eilon sent.)

    python3 tools/gen_shang_chi.py
"""
from pathlib import Path

from PIL import Image

TEXTURES = Path(__file__).resolve().parent.parent / "src/main/resources/assets/enhanced/textures"

PALETTE = {
    ".": (0, 0, 0, 0),
    "k": (62, 34, 6, 255),
    "d": (128, 76, 14, 255),
    "m": (196, 126, 28, 255),
    "g": (236, 172, 52, 255),
    "l": (255, 216, 108, 255),
    "w": (255, 246, 200, 255),
    "x": (30, 26, 24, 200),
    "y": (74, 64, 54, 200),
}

# the band outside (the upper half: an engraved bright rim) and its sides and inside (the lower half: plain and darker)
RING = [
    "dmggggllllggggmd",
    "mglllwwwwwwlllgm",
    "glllgmmggmmglllg",
    "gllgmdkmmkdmgllg",
    "gllgmdkmmkdmgllg",
    "glllgmmggmmglllg",
    "mglllllllllllllm",
    "dmgggggggggggggd",
    "dmmmggggggggmmmd",
    "mmgggllllllgggmm",
    "mmgggggggggggggm",
    "dmmgggggggggggmd",
    "dmmmmmmmmmmmmmmd",
    "ddmmmmmmmmmmmmdd",
    "dddddmmmmmmddddd",
    "kddddddddddddddk",
]

HUD_ON = [
    "..kkkkk..",
    ".kglwlgk.",
    "kglkkkmgk",
    "klk...kmk",
    "kwk...kmk",
    "klk...kmk",
    "kgmkkkmdk",
    ".kmmmmdk.",
    "..kkkkk..",
]

EFFECT = [
    "..................",
    "....kkkkkkkkkk....",
    "...kgllwwllggmk...",
    "...kmdddddddddk...",
    "....kkkkkkkkkk....",
    "......kyyyyk......",
    "...kkkkkkkkkkkk...",
    "..kglllwwwlllgmk..",
    "..kmddddddddddmk..",
    "...kkkkkkkkkkkk...",
    "......kyyyyk......",
    "...kkkkkkkkkkkk...",
    "..kglllwwwlllgmk..",
    "..kmddddddddddmk..",
    "...kkkkkkkkkkkk...",
    "......kyyyyk......",
    ".......kkkk.......",
    "..................",
]


def draw(rows, path):
    width = len(rows[0])
    assert all(len(r) == width for r in rows), [len(r) for r in rows]
    img = Image.new("RGBA", (width, len(rows)))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            img.putpixel((x, y), PALETTE[c])
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


draw(RING, TEXTURES / "entity/shang_chi/ring.png")
draw(HUD_ON, TEXTURES / "gui/shang_chi/ring_on.png")
draw(["".join({"k": "x", ".": "."}.get(c, "y") for c in r) for r in HUD_ON], TEXTURES / "gui/shang_chi/ring_away.png")
draw(EFFECT, TEXTURES / "mob_effect/ring_bound.png")
