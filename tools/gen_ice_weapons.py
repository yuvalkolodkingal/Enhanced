"""Iceman's ice weapons (3.21): our own 16x16 pixel art of clear blue ice, and their item models.

Writes textures/item/ice_*.png (the bow with its three pulling frames), models/item/ice_*.json and the 1.21.4+ item
definitions (overlay_1_21_4_assets/.../items). Run from the repository root:  python3 tools/gen_ice_weapons.py
"""
import json
import os
from PIL import Image

TEX = 'src/main/resources/assets/enhanced/textures/item/'
MODELS = 'src/main/resources/assets/enhanced/models/item/'
ITEMS = 'src/main/resources/overlay_1_21_4_assets/assets/enhanced/items/'

EDGE = (0x3E, 0x86, 0xC6)
DEEP = (0x66, 0xA9, 0xDE)
MID = (0x9C, 0xCF, 0xEC)
LIGHT = (0xCE, 0xEA, 0xF6)
SHINE = (0xF6, 0xFC, 0xFF)
GRIP = (0x2E, 0x5E, 0x94)
GRIP2 = (0x22, 0x48, 0x76)
STRING = (0xE8, 0xF6, 0xFF)
COL = {'E': EDGE, 'D': DEEP, 'M': MID, 'L': LIGHT, 'S': SHINE, 'G': GRIP, 'g': GRIP2, 'w': STRING}

ART = {
    'ice_sword': [
        "..............EE",
        ".............ESE",
        "............ESLE",
        "...........ESLE.",
        "..........ESLE..",
        ".........ESLE...",
        "........ESLE....",
        ".......ESME.....",
        "..EE..ESME......",
        "..EDEESME.......",
        "...EDDME........",
        "....EGD.........",
        "...EGgDE........",
        "..EGgE.EE.......",
        ".EDgE...........",
        ".EE.............",
    ],
    'ice_spear': [
        "...........EEEEE",
        "..........ESSSLE",
        ".........ESSLLME",
        ".........ESLLMDE",
        "........EESLMDE.",
        ".......EGEEMDE..",
        "......EgE.EEE...",
        ".....EGE........",
        "....EgE.........",
        "...EGE..........",
        "..EgE...........",
        ".EGE............",
        "EgE.............",
        "EE..............",
        "................",
        "................",
    ],
    'ice_axe': [
        "........EEEE....",
        ".......ESSLLE...",
        "......ESLLMMDE..",
        "......ELLMEDDE..",
        "......EMMEGEE...",
        ".......EEgE.....",
        "........EGE.....",
        ".......EgE......",
        "......EGE.......",
        ".....EgE........",
        "....EGE.........",
        "...EgE..........",
        "..EGE...........",
        ".EgE............",
        ".EE.............",
        "................",
    ],
    'ice_dagger': [
        "................",
        "................",
        "................",
        "...........EE...",
        "..........ESE...",
        ".........ESLE...",
        "........ESLE....",
        ".......ESME.....",
        "...EE.ESME......",
        "...EDESME.......",
        "....EDME........",
        ".....EGD........",
        "....EGgE........",
        "...EgE..........",
        "...EE...........",
        "................",
    ],
    'ice_hammer': [
        "..EEEEEE........",
        ".ESSLLMDE.......",
        ".ESLLMMDE.......",
        ".ELLMMDDE.......",
        ".EMMDDDEE.......",
        "..EEEEgE........",
        "......EGE.......",
        ".......EgE......",
        "........EGE.....",
        ".........EgE....",
        "..........EGE...",
        "...........EgE..",
        "............EGE.",
        ".............EE.",
        "................",
        "................",
    ],
}

BOW = [
    "...........EEEE.",
    ".........EESLLw.",
    "........ESLE..w.",
    ".......ESE...w..",
    "......EME....w..",
    ".....EDE....w...",
    "....EGE.....w...",
    "...EgE.....w....",
    "....EGE....w....",
    ".....EDE..w.....",
    "......EME.w.....",
    ".......EME......",
    "........ESw.....",
    ".........Ew.....",
    "..........w.....",
    "................",
]


# (3.21.1, Yuval: held as Minecraft holds its tools: the grip at the bottom left, the head at the top right)
MIRRORED = {'ice_hammer'}


def draw(rows, mirror=False):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in COL:
                im.putpixel((15 - x if mirror else x, y), COL[ch] + (255 if ch != 'w' else 230,))
    return im


def bow_frame(pull):
    """The bow as Minecraft's bow lies: its tips at the top right and the bottom left, bending out towards the top left, the
    string between the tips; drawn back, the string is pulled towards the bottom right and an arrow of ice points out."""
    import math
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    # the limb: a quarter of a circle round (14, 14)
    for i in range(0, 181):
        t = math.radians(i * 90 / 180.0)
        for r, c in ((11.6, EDGE), (10.6, MID)):
            x = int(round(14.0 - r * math.cos(t)))
            y = int(round(14.0 - r * math.sin(t)))
            if 0 <= x < 16 and 0 <= y < 16:
                im.putpixel((x, y), c + (255,))
    for x, y in ((4, 8), (8, 4)):
        im.putpixel((x, y), SHINE + (255,))
    # the grip, in the middle of the limb
    for x, y in ((6, 6), (5, 6), (6, 5), (5, 5)):
        im.putpixel((x, y), GRIP + (255,))
    top, bottom = (14, 3), (3, 14)
    mid = (9 + pull, 9 + pull)
    for a, b in ((top, mid), (mid, bottom)):
        n = max(abs(b[0] - a[0]), abs(b[1] - a[1]))
        for i in range(n + 1):
            x = round(a[0] + (b[0] - a[0]) * i / n)
            y = round(a[1] + (b[1] - a[1]) * i / n)
            if im.getpixel((x, y))[3] == 0:
                im.putpixel((x, y), STRING + (230,))
    if pull > 0:
        # the arrow of ice, from the string out past the grip towards the top left
        x, y = mid
        for i in range(1, 7 + pull):
            ax, ay = x - i, y - i
            if 0 <= ax < 16 and 0 <= ay < 16:
                im.putpixel((ax, ay), (SHINE if i >= 5 + pull else MID) + (255,))
    return im


def main():
    os.makedirs(ITEMS, exist_ok=True)
    for name, rows in ART.items():
        draw(rows, name in MIRRORED).save(TEX + name + '.png')
        json.dump({"parent": "minecraft:item/handheld", "textures": {"layer0": "enhanced:item/" + name}},
                  open(MODELS + name + '.json', 'w'), indent=2)
        json.dump({"model": {"type": "minecraft:model", "model": "enhanced:item/" + name}}, open(ITEMS + name + '.json', 'w'), indent=2)
    bow_frame(0).save(TEX + 'ice_bow.png')
    for i, pull in enumerate((1, 2, 3)):
        bow_frame(pull).save(TEX + 'ice_bow_pulling_%d.png' % i)
        json.dump({"parent": "enhanced:item/ice_bow", "textures": {"layer0": "enhanced:item/ice_bow_pulling_%d" % i}},
                  open(MODELS + 'ice_bow_pulling_%d.json' % i, 'w'), indent=2)
    json.dump({"parent": "minecraft:item/bow", "textures": {"layer0": "enhanced:item/ice_bow"},
               "overrides": [
                   {"predicate": {"pulling": 1}, "model": "enhanced:item/ice_bow_pulling_0"},
                   {"predicate": {"pulling": 1, "pull": 0.65}, "model": "enhanced:item/ice_bow_pulling_1"},
                   {"predicate": {"pulling": 1, "pull": 0.9}, "model": "enhanced:item/ice_bow_pulling_2"}]},
              open(MODELS + 'ice_bow.json', 'w'), indent=2)
    json.dump({"model": {
        "type": "minecraft:condition", "property": "minecraft:using_item",
        "on_false": {"type": "minecraft:model", "model": "enhanced:item/ice_bow"},
        "on_true": {"type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05,
                    "fallback": {"type": "minecraft:model", "model": "enhanced:item/ice_bow_pulling_0"},
                    "entries": [{"threshold": 0.65, "model": {"type": "minecraft:model", "model": "enhanced:item/ice_bow_pulling_1"}},
                                {"threshold": 0.9, "model": {"type": "minecraft:model", "model": "enhanced:item/ice_bow_pulling_2"}}]}}},
        open(ITEMS + 'ice_bow.json', 'w'), indent=2)
    # a sheet to look at
    sheet = Image.new('RGBA', (16 * 9, 16), (60, 70, 90, 255))
    for i, n in enumerate(list(ART) + ['ice_bow', 'ice_bow_pulling_0', 'ice_bow_pulling_1', 'ice_bow_pulling_2']):
        sheet.alpha_composite(Image.open(TEX + n + '.png'), (i * 16, 0))
    sheet.resize((16 * 9 * 8, 128), Image.NEAREST).save(os.environ.get('SHEET', '/tmp/ice_weapons.png'))


if __name__ == '__main__':
    main()
