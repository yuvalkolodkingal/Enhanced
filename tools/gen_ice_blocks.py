"""Iceman's ice to build with (3.21.1): the crystal ice block, the spiked ice wall, and the ice arrow. Our own 16x16 pixel art.

Writes textures/block/ice_crystal.png, textures/item/ice_arrow.png, their block and item models, the blockstates, the
1.21.4+ item definitions (overlay_1_21_4_assets/.../items) and the blocks' loot tables. Run from the repository root:
python3 tools/gen_ice_blocks.py
"""
import json
import math
import random
from PIL import Image

A = 'src/main/resources/assets/enhanced/'
ITEMS = 'src/main/resources/overlay_1_21_4_assets/assets/enhanced/items/'
LOOT = 'src/main/resources/data/enhanced/loot_table/blocks/'

EDGE = (0x3E, 0x86, 0xC6)
DEEP = (0x66, 0xA9, 0xDE)
MID = (0x9C, 0xCF, 0xEC)
LIGHT = (0xCE, 0xEA, 0xF6)
SHINE = (0xF6, 0xFC, 0xFF)
FEATHER = (0xE4, 0xF4, 0xFF)
COL = {'E': EDGE, 'D': DEEP, 'M': MID, 'L': LIGHT, 'S': SHINE, 'F': FEATHER}

ARROW = [
    "................",
    "...........EEEE.",
    "...........ESSE.",
    "............ELE.",
    "...........EML.E",
    "..........EME..E",
    ".........EME....",
    "........EME.....",
    ".......EME......",
    "......EME.......",
    ".F...EME........",
    ".FF.EME.........",
    "..FFME..........",
    "..FFF...........",
    ".F..FF..........",
    "................",
]


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def crystal_texture():
    """Clear blue ice in facets, like the Ice Eruption's crystals: darker at the foot, bright edges and a glint."""
    rnd = random.Random(21)
    im = Image.new('RGBA', (16, 16))
    # three long facets running up and across, each its own shade
    for y in range(16):
        for x in range(16):
            u = (x + y * 0.55) / 16.0
            facet = int(u * 3) % 3
            base = [DEEP, MID, LIGHT][facet]
            t = 1.0 - y / 15.0
            c = mix(base, SHINE, 0.25 * t + 0.08 * rnd.random())
            im.putpixel((x, y), c + (205,))
    # the facets' edges: thin bright lines
    for y in range(16):
        for x in range(16):
            u = (x + y * 0.55) / 16.0 * 3
            if abs(u - round(u)) < 0.09:
                im.putpixel((x, y), SHINE + (225,))
    # a few deep cracks
    for x0, y0, dx, dy, n in [(3, 12, 1, -1, 4), (11, 14, 1, -2, 3), (6, 4, 2, 1, 3)]:
        x, y = x0, y0
        for _ in range(n):
            if 0 <= x < 16 and 0 <= y < 16:
                im.putpixel((x, y), EDGE + (220,))
            x += dx
            y += dy
    # a glint
    for (x, y) in [(12, 2), (13, 3), (12, 3), (4, 9)]:
        im.putpixel((x, y), (255, 255, 255, 240))
    # the glowing rim
    for i in range(16):
        for (x, y) in [(i, 0), (i, 15), (0, i), (15, i)]:
            im.putpixel((x, y), mix(LIGHT, SHINE, 0.6) + (235,))
    return im


def arrow_texture():
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(ARROW):
        for x, ch in enumerate(row):
            if ch in COL:
                im.putpixel((x, y), COL[ch] + (255,))
    return im


def box(fr, to):
    faces = {d: {"texture": "#ice"} for d in ("north", "south", "east", "west", "up", "down")}
    return {"from": fr, "to": to, "faces": faces}


def spikes_model():
    els = [box([0, 0, 7], [16, 16, 16])]
    for cx, cy in [(4, 4), (12, 4), (8, 8), (4, 12), (12, 12)]:
        for half, z0, z1 in [(2.5, 4, 7), (1.5, 1.5, 4), (0.5, 0, 1.5)]:
            els.append(box([cx - half, cy - half, z0], [cx + half, cy + half, z1]))
    return {"parent": "minecraft:block/block", "render_type": "minecraft:translucent",
            "textures": {"ice": "enhanced:block/ice_crystal", "particle": "enhanced:block/ice_crystal"}, "elements": els}


def dump(obj, path):
    with open(path, 'w') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def loot(name):
    return {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "enhanced:" + name}],
                                                   "conditions": [{"condition": "minecraft:survives_explosion"}]}],
            "random_sequence": "enhanced:blocks/" + name}


def main():
    crystal_texture().save(A + 'textures/block/ice_crystal.png')
    arrow_texture().save(A + 'textures/item/ice_arrow.png')
    dump({"parent": "minecraft:block/cube_all", "render_type": "minecraft:translucent",
          "textures": {"all": "enhanced:block/ice_crystal"}}, A + 'models/block/ice_crystal.json')
    dump(spikes_model(), A + 'models/block/ice_spikes.json')
    dump({"variants": {"": {"model": "enhanced:block/ice_crystal"}}}, A + 'blockstates/ice_crystal.json')
    dump({"variants": {"facing=%s" % f: dict({"model": "enhanced:block/ice_spikes"}, **({"y": y} if y else {}))
                       for f, y in [("north", 0), ("east", 90), ("south", 180), ("west", 270)]}}, A + 'blockstates/ice_spikes.json')
    for name in ('ice_crystal', 'ice_spikes'):
        dump({"parent": "enhanced:block/" + name}, A + 'models/item/' + name + '.json')
        dump({"model": {"type": "minecraft:model", "model": "enhanced:item/" + name}}, ITEMS + name + '.json')
        dump(loot(name), LOOT + name + '.json')
    dump({"parent": "minecraft:item/generated", "textures": {"layer0": "enhanced:item/ice_arrow"}}, A + 'models/item/ice_arrow.json')
    dump({"model": {"type": "minecraft:model", "model": "enhanced:item/ice_arrow"}}, ITEMS + 'ice_arrow.json')


if __name__ == '__main__':
    main()
