"""The Gambit quest (3.34): the art, models, buildings and data of the thieves' temple and of the two guilds.

    pip install nbtlib pillow
    python3 tools/gen_guilds.py

Writes the item, block and guard textures, the item and block models (and their copies for 1.21.4+), the three structure
templates and their worldgen data (with the 26.3 copies of the processor lists), the loot and the recipe.
"""
import json
import random
import re
from pathlib import Path

import nbtlib
from nbtlib import Byte, Compound, Double, Float, Int, List, String
from PIL import Image, ImageDraw

RES = Path(__file__).resolve().parent.parent / "src/main/resources"
ASSETS = RES / "assets/enhanced"
DATA = RES / "data/enhanced"
NEW_ITEMS = RES / "overlay_1_21_4_assets/assets/enhanced/items"
DATA_1_21_4 = RES / "overlay_1_21_4_data/data/enhanced"
DATA_26_3 = RES / "overlay_26_3_data/data/enhanced"


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


# ---------------------------------------------------------------------------------------------------------------------
# Item art

CLEAR = (0, 0, 0, 0)


def art(rows, colors, name, folder="item"):
    lines = rows.strip().split("\n")
    img = Image.new("RGBA", (16, 16), CLEAR)
    for y, line in enumerate(lines):
        assert len(line) == 16, (name, y, line)
        for x, c in enumerate(line):
            if c != ".":
                img.putpixel((x, y), colors[c] + (255,))
    assert len(lines) == 16, name
    path = ASSETS / f"textures/{folder}/{name}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)
    return img


def item_art():
    # the prophecy: a black book, a white face with red eyes and horns on its cover
    art("""
................
..kkkkkkkkkkk...
.kbbbbbbbbbbbk..
.ksbbbbbbbbbbkp.
.ksbwbbbbbwbbkp.
.ksbwwbbbwwbbkp.
.ksbbwwwwwbbbkp.
.ksbbwwwwwbbbkp.
.ksbbrrwrrbbbkp.
.ksbbwwwwwbbbkp.
.ksbbbwwwbbbbkp.
.ksbbbbwbbbbbkp.
.ksbbbbbbbbbbkp.
.kggggggggggggp.
..kppppppppppp..
................""", {"k": (18, 10, 24), "b": (52, 26, 66), "s": (92, 46, 112), "w": (236, 232, 240), "r": (226, 22, 30),
                      "g": (120, 84, 40), "p": (206, 194, 166)}, "white_devil_prophecy")
    # the emblems: a medal of each guild
    medal = """
................
.....oooooo.....
...oorrrrrroo...
..orriiiiiirro..
..oriiiiiiiiro..
.oriiiiiiiiiiro.
.oriiiiiiiiiiro.
.oriiiiiiiiiiro.
.oriiiiiiiiiiro.
.oriiiiiiiiiiro.
.oriiiiiiiiiiro.
..oriiiiiiiiro..
..orriiiiiirro..
...oorrrrrroo...
.....oooooo.....
................"""
    key = {(6, 3), (7, 3), (8, 3), (9, 3), (6, 4), (9, 4), (6, 5), (9, 5), (6, 6), (7, 6), (8, 6), (9, 6), (7, 7), (8, 7),
           (7, 8), (8, 8), (7, 9), (8, 9), (9, 9), (10, 9), (7, 10), (8, 10), (7, 11), (8, 11), (9, 11), (10, 11), (7, 12), (8, 12)}
    for name, ring, ink, edge, mark, shade in (
            ("thieves_guild_emblem", (196, 160, 226), (84, 34, 124), (44, 16, 66), (255, 214, 92), (196, 140, 40)),
            ("assassins_guild_emblem", (150, 154, 166), (112, 12, 20), (24, 10, 14), (226, 230, 238), (136, 142, 156))):
        img = art(medal, {"o": edge, "r": ring, "i": ink}, name)
        if name.startswith("thieves"):
            for x, y in key:
                img.putpixel((x, y), (mark if x in (6, 7) else shade) + (255,))
        else:  # a dagger, point down
            for y in range(3, 13):
                if y <= 5:
                    img.putpixel((7, y), (90, 58, 34, 255))
                    img.putpixel((8, y), (62, 38, 22, 255))
                elif y == 6:
                    for x in range(4, 12):
                        img.putpixel((x, y), shade + (255,))
                elif y < 12:
                    img.putpixel((7, y), mark + (255,))
                    img.putpixel((8, y), shade + (255,))
                else:
                    img.putpixel((7, y), mark + (255,))
        img.save(ASSETS / f"textures/item/{name}.png")
    # the Amulet of Union: Gambit's eye, red with a black dot in its middle, in a gold setting on a chain
    art("""
...c........c...
..c..........c..
..c..........c..
...c........c...
....cc....cc....
......cggc......
....gggggggg....
...gkkrrrrkkg...
..gkrrrddrrrkg..
.gkrrrdddddrrkg.
.gkrwrdddddrrkg.
..gkrrrddrrrkg..
...gkkrrrrkkg...
....gggggggg....
......dggd......
................""", {"c": (196, 160, 72), "g": (228, 184, 74), "k": (24, 6, 10), "r": (226, 20, 28), "d": (8, 2, 4),
                      "w": (255, 150, 150)}, "union_amulet")
    # the compasses: the finders' disc in each guild's colours (the needle's 32 frames are the Stone Locator's)
    disc = Image.open(ASSETS / "textures/item/stone_locator.png").convert("RGBA")
    for guild, tint in (("thieves", (176, 96, 240)), ("assassins", (226, 44, 48))):
        img = Image.new("RGBA", (16, 16), CLEAR)
        for y in range(16):
            for x in range(16):
                r, g, b, a = disc.getpixel((x, y))
                if a:
                    light = (r * 3 + g * 5 + b * 2) / 2550
                    k = min(1.0, light * 1.25 + 0.06)
                    img.putpixel((x, y), tuple(int(c * k + 255 * max(0, light - 0.72)) if c * k < 255 else 255 for c in tint) + (a,))
        for y in range(16):
            for x in range(16):
                r, g, b, a = img.getpixel((x, y))
                img.putpixel((x, y), (min(r, 255), min(g, 255), min(b, 255), a))
        img.save(ASSETS / f"textures/item/{guild}_guild_compass.png")


def item_models():
    for name in ("white_devil_prophecy", "thieves_guild_emblem", "assassins_guild_emblem", "union_amulet"):
        write(ASSETS / f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"enhanced:item/{name}"}})
        write(NEW_ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"enhanced:item/{name}"}})
    for guild in ("thieves", "assassins"):
        name = f"{guild}_guild_compass"

        def layers(frame):
            return {"layer0": f"enhanced:item/{name}", "layer1": f"enhanced:item/stone_locator_needle_{frame:02d}"}

        steps = [(0.0, 0)] + [((2 * i - 1) / 64, i) for i in range(1, 32)] + [(63 / 64, 0)]
        for frame in range(32):
            write(ASSETS / f"models/item/{name}_{frame:02d}.json", {"parent": "minecraft:item/generated", "textures": layers(frame)})
        write(ASSETS / f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": layers(0), "overrides": [
            {"predicate": {"enhanced:angle": at}, "model": f"enhanced:item/{name}_{frame:02d}"} for at, frame in steps]})
        write(NEW_ITEMS / f"{name}.json", {"model": {"type": "minecraft:range_dispatch", "property": "enhanced:legacy", "name": "enhanced:angle",
              "entries": [{"threshold": at, "model": {"type": "minecraft:model", "model": f"enhanced:item/{name}_{frame:02d}"}} for at, frame in steps],
              "fallback": {"type": "minecraft:model", "model": f"enhanced:item/{name}_00"}}})


# ---------------------------------------------------------------------------------------------------------------------
# The vaults

def vault_art():
    rnd = random.Random(5)
    for guild, metal, mark, glow in (("thieves", (120, 110, 140), (232, 188, 78), (190, 110, 250)),
                                     ("assassins", (74, 74, 84), (200, 26, 34), (255, 60, 60))):
        def plate():
            img = Image.new("RGBA", (16, 16))
            for y in range(16):
                for x in range(16):
                    k = 1.0 + rnd.uniform(-0.06, 0.06)
                    if x in (0, 15) or y in (0, 15):
                        k *= 0.55
                    elif x == 1 or y == 1:
                        k *= 1.25
                    img.putpixel((x, y), tuple(min(255, int(c * k)) for c in metal) + (255,))
            for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
                img.putpixel((x, y), tuple(min(255, int(c * 1.6)) for c in metal) + (255,))
            return img

        side = plate()
        front = plate()
        d = ImageDraw.Draw(front)
        d.ellipse((3, 3, 12, 12), fill=tuple(int(c * 0.7) for c in metal) + (255,), outline=(20, 18, 26, 255))
        for x, y in ((7, 4), (8, 4), (7, 11), (8, 11), (4, 7), (4, 8), (11, 7), (11, 8), (5, 5), (10, 5), (5, 10), (10, 10)):
            front.putpixel((x, y), (206, 208, 220, 255))
        d.rectangle((6, 6, 9, 9), fill=mark + (255,))
        d.rectangle((7, 7, 8, 8), fill=(24, 12, 20, 255))
        opened = plate()
        d = ImageDraw.Draw(opened)
        d.rectangle((3, 2, 12, 13), fill=(14, 10, 18, 255))
        d.rectangle((3, 10, 12, 10), fill=tuple(int(c * 0.8) for c in metal) + (255,))
        d.rectangle((6, 5, 9, 9), fill=glow + (255,))
        d.rectangle((7, 6, 8, 8), fill=(255, 240, 250, 255))
        name = f"{guild}_guild_vault"
        for suffix, img in (("side", side), ("front", front), ("open", opened)):
            img.save(ASSETS / f"textures/block/{name}_{suffix}.png")
        for model, face in ((name, "front"), (name + "_open", "open")):
            write(ASSETS / f"models/block/{model}.json", {"parent": "minecraft:block/orientable", "textures": {
                "front": f"enhanced:block/{name}_{face}", "side": f"enhanced:block/{name}_side", "top": f"enhanced:block/{name}_side"}})
        write(ASSETS / f"models/item/{name}.json", {"parent": f"enhanced:block/{name}"})
        write(NEW_ITEMS / f"{name}.json", {"model": {"type": "minecraft:model", "model": f"enhanced:item/{name}"}})
        variants = {}
        for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            for is_open in ("false", "true"):
                variant = {"model": f"enhanced:block/{name}" + ("_open" if is_open == "true" else "")}
                if y:
                    variant["y"] = y
                variants[f"facing={facing},open={is_open}"] = variant
        write(ASSETS / f"blockstates/{name}.json", {"variants": variants})


# ---------------------------------------------------------------------------------------------------------------------
# The guards' skins (64 x 64, wide arms)

def guard_skin(path, look, seed):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (64, 64), CLEAR)

    def box(u, v, w, h, depth, color, faces="udlrfb"):
        """Paints a cube of the skin's layout, each face lit from above, a little uneven like cloth."""
        rects = {"u": (u + depth, v, w, depth, 1.18), "d": (u + depth + w, v, w, depth, 0.6), "r": (u, v + depth, depth, h, 0.84),
                 "f": (u + depth, v + depth, w, h, 1.0), "l": (u + depth + w, v + depth, depth, h, 0.84),
                 "b": (u + 2 * depth + w, v + depth, w, h, 0.9)}
        for face in faces:
            x0, y0, fw, fh, light = rects[face]
            for y in range(fh):
                for x in range(fw):
                    c = color(face, x, y, fw, fh)
                    if c is None:
                        continue
                    k = light * (1.06 - 0.16 * y / max(1, fh)) * rnd.uniform(0.93, 1.07)
                    img.putpixel((x0 + x, y0 + y), tuple(max(0, min(255, int(v * k))) for v in c) + (255,))

    coat, dark, trim, skin, eye, metal, boots = (look[k] for k in ("coat", "dark", "trim", "skin", "eye", "metal", "boots"))

    def head(face, x, y, w, h):
        if face == "f":
            if y == 4 and x in (1, 2, 5, 6):
                return (240, 240, 240) if x in (1, 6) else eye
            if 3 <= y <= 4:
                return skin
            return look["mask"] if y >= 5 else dark
        return dark

    def hood(face, x, y, w, h):
        if face == "f":
            return coat if y <= 1 or x in (0, 7) and y < 7 or y == 2 and x in (1, 6) else None
        if face == "d":
            return None
        return trim if y == h - 1 and face in "lrb" else coat

    def body(face, x, y, w, h):
        if face in "fb" and y == 9 or face in "lr" and y == 9:
            return metal if face == "f" and x in (3, 4) else look["belt"]
        if face == "f":
            if x - y in (-1, 0) and y < 9:
                return look["belt"]  # the strap across the chest
            if x in (0, 7) or y == 0:
                return coat
            return dark
        return coat

    def coat_layer(face, x, y, w, h):
        if face == "f":
            return trim if x in (1, 6) else coat if x in (0, 7) else None
        if face in "ud":
            return None
        return trim if y == h - 1 else coat

    def arm(face, x, y, w, h):
        if face == "d" or y >= 10:
            return look["glove"]
        if y in (7, 8):
            return look["belt"]
        return coat if y < 7 else dark

    def shoulder(face, x, y, w, h):
        return trim if y == 3 and face not in "ud" else coat if (y < 3 or face == "u") and face != "d" else None

    def leg(face, x, y, w, h):
        if face == "d" or y >= 8:
            return boots
        if y == 7:
            return look["belt"]
        if face == "f" and y == 3:
            return look["belt"]
        return dark

    def skirt(face, x, y, w, h):
        return None if face in "ud" or face == "f" and w == 4 and x in (1, 2) else trim if y == 5 else coat if y < 5 else None

    box(0, 0, 8, 8, 8, head)
    box(32, 0, 8, 8, 8, hood)
    box(16, 16, 8, 12, 4, body)
    box(16, 32, 8, 12, 4, coat_layer)
    for u, v in ((40, 16), (32, 48)):
        box(u, v, 4, 12, 4, arm)
    for u, v in ((40, 32), (48, 48)):
        box(u, v, 4, 12, 4, shoulder)
    for u, v in ((0, 16), (16, 48)):
        box(u, v, 4, 12, 4, leg)
    for u, v in ((0, 32), (0, 48)):
        box(u, v, 4, 12, 4, skirt)
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


def guard_skins():
    thief = dict(coat=(96, 62, 40), dark=(48, 38, 54), trim=(150, 84, 196), skin=(214, 168, 134), eye=(74, 44, 24), metal=(214, 178, 84),
                 boots=(44, 30, 24), mask=(88, 44, 122), belt=(62, 40, 28), glove=(56, 38, 30))
    assassin = dict(coat=(34, 32, 40), dark=(22, 20, 26), trim=(168, 18, 28), skin=(206, 172, 148), eye=(150, 20, 24), metal=(190, 194, 206),
                    boots=(16, 14, 18), mask=(142, 16, 26), belt=(84, 14, 20), glove=(20, 18, 22))
    folder = ASSETS / "textures/entity/gambit"
    guard_skin(folder / "thieves_guard_0.png", thief, 1)
    guard_skin(folder / "thieves_guard_1.png", {**thief, "coat": (70, 48, 92), "trim": (206, 170, 92), "skin": (134, 92, 66), "mask": (44, 34, 50)}, 2)
    guard_skin(folder / "assassins_guard_0.png", assassin, 3)
    guard_skin(folder / "assassins_guard_1.png", {**assassin, "coat": (112, 14, 22), "trim": (196, 198, 208), "skin": (150, 106, 80), "mask": (18, 16, 20)}, 4)


# ---------------------------------------------------------------------------------------------------------------------
# The buildings

class Build:
    """A structure template being built: blocks by position, written as the game's own template file."""

    def __init__(self, w, h, d):
        self.size = (w, h, d)
        self.blocks = {}
        self.nbt = {}
        self.entities = []

    def set(self, x, y, z, state, nbt=None):
        w, h, d = self.size
        assert 0 <= x < w and 0 <= y < h and 0 <= z < d, (x, y, z, state)
        self.blocks[x, y, z] = state if ":" in state else "minecraft:" + state
        self.nbt.pop((x, y, z), None)
        if nbt:
            self.nbt[x, y, z] = nbt

    def fill(self, x0, y0, z0, x1, y1, z1, state):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, state)

    def room(self, x0, y0, z0, x1, y1, z1, walls):
        """Four walls round an empty room (no floor, no ceiling)."""
        self.fill(x0, y0, z0, x1, y1, z1, walls)
        self.fill(x0 + 1, y0, z0 + 1, x1 - 1, y1, z1 - 1, "air")

    def door(self, x, y, z, kind, facing, hinge="left"):
        for half, up in (("lower", 0), ("upper", 1)):
            self.set(x, y + up, z, f"{kind}_door[facing={facing},half={half},hinge={hinge},open=false,powered=false]")

    def chest(self, x, y, z, facing, table):
        self.set(x, y, z, f"chest[facing={facing},type=single,waterlogged=false]",
                 Compound({"id": String("minecraft:chest"), "LootTable": String("enhanced:chests/gambit/" + table)}))

    def banner(self, x, y, z, color, facing):
        self.set(x, y, z, f"{color}_wall_banner[facing={facing}]", Compound({"id": String("minecraft:banner")}))

    def guard(self, x, y, z, guild, yaw=180.0):
        feet, head = (self.blocks.get((x, y + up, z), "minecraft:air") for up in (0, 1))
        assert head == "minecraft:air" and (feet == "minecraft:air" or feet.endswith("_carpet")), (x, y, z, feet, head)
        at = [x + 0.5, y + (0.0625 if feet != "minecraft:air" else 0.0), z + 0.5]
        self.entities.append(Compound({
            "pos": List[Double]([Double(v) for v in at]), "blockPos": List[Int]([Int(x), Int(y), Int(z)]),
            "nbt": Compound({"id": String(f"enhanced:{guild}_guild_guard"), "PersistenceRequired": Byte(1),
                             "Pos": List[Double]([Double(v) for v in at]), "Rotation": List[Float]([Float(yaw), Float(0.0)])})}))

    def save(self, name):
        palette, index, blocks = [], {}, []
        for (x, y, z), state in sorted(self.blocks.items(), key=lambda e: (e[0][1], e[0][2], e[0][0])):
            if state not in index:
                index[state] = len(palette)
                block, _, props = state.partition("[")
                entry = Compound({"Name": String(block)})
                if props:
                    entry["Properties"] = Compound({k: String(v) for k, v in (p.split("=") for p in props[:-1].split(","))})
                palette.append(entry)
            block = Compound({"pos": List[Int]([Int(x), Int(y), Int(z)]), "state": Int(index[state])})
            if (x, y, z) in self.nbt:
                block["nbt"] = self.nbt[x, y, z]
            blocks.append(block)
        root = Compound({"DataVersion": Int(3955), "size": List[Int]([Int(v) for v in self.size]), "palette": List[Compound](palette),
                         "blocks": List[Compound](blocks), "entities": List[Compound](self.entities)})
        path = DATA / f"structure/gambit/{name}.nbt"
        path.parent.mkdir(parents=True, exist_ok=True)
        nbtlib.File(root).save(path, gzipped=True)


def stairs(kind, facing, half="bottom"):
    return f"{kind}_stairs[facing={facing},half={half},shape=straight,waterlogged=false]"


def slab(kind, half="bottom"):
    return f"{kind}_slab[type={half},waterlogged=false]"


def thieves_temple():
    """The abandoned temple: a colonnade of mossy stone, its roof fallen in, webs and vines, and the altar with its chest."""
    rnd = random.Random(1789)
    w, h, d = 21, 17, 31
    b = Build(w, h, d)
    ground = 3
    b.fill(0, ground + 1, 0, w - 1, h - 1, d - 1, "air")
    b.fill(0, ground - 1, 0, w - 1, ground, d - 1, "stone_bricks")
    b.fill(1, ground + 1, 3, w - 2, ground + 1, d - 2, "stone_bricks")       # two steps up to its floor
    b.fill(2, ground + 2, 4, w - 3, ground + 2, d - 3, "polished_andesite")
    for x in range(1, w - 1):
        b.set(x, ground + 1, 3, stairs("stone_brick", "south"))
    for x in range(2, w - 2):
        b.set(x, ground + 2, 4, stairs("stone_brick", "south"))
    floor = ground + 3
    top = floor + 7
    # the inner hall
    b.room(5, floor, 8, 15, top - 1, 27, "stone_bricks")
    for x in range(6, 15):
        for z in range(9, 27):
            b.set(x, floor - 1, z, "polished_andesite" if (x + z) % 2 else "polished_deepslate")
    for z in range(8, 26):
        b.set(10, floor, z, "purple_carpet") if rnd.random() < 0.72 else None
    b.fill(9, floor, 8, 11, floor + 3, 8, "air")                               # its gate, the doors long gone
    b.set(8, floor + 4, 8, "chiseled_stone_bricks")
    b.set(12, floor + 4, 8, "chiseled_stone_bricks")
    b.set(9, floor + 3, 8, stairs("stone_brick", "west", "top"))
    b.set(11, floor + 3, 8, stairs("stone_brick", "east", "top"))
    for z in (12, 16, 20, 24):                                                 # narrow windows, some still glazed
        for x in (5, 15):
            for y in (floor + 2, floor + 3, floor + 4):
                b.set(x, y, z, "purple_stained_glass" if rnd.random() < 0.45 else "air")
    # the columns round it; some are broken off
    columns = [(3, z) for z in range(6, 28, 4)] + [(17, z) for z in range(6, 28, 4)] + [(7, 6), (13, 6)]
    for x, z in columns:
        height = 7 if rnd.random() < 0.7 else rnd.randint(1, 4)
        b.set(x, floor, z, "chiseled_stone_bricks")
        for y in range(1, height):
            b.set(x, floor + y, z, "quartz_pillar[axis=y]")
    # the roof, fallen in over the middle
    for z in range(5, 29):
        for x in range(2, 19):
            hole = ((x - 10) / 4.6) ** 2 + ((z - 17) / 6.0) ** 2 < rnd.uniform(0.75, 1.2)
            if not hole and rnd.random() < 0.95:
                b.set(x, top, z, "stone_bricks")
            if not hole and 4 <= x <= 16 and rnd.random() < 0.9:
                b.set(x, top + 1, z, "deepslate_tiles" if 5 <= x <= 15 else slab("deepslate_tile"))
            if not hole and 7 <= x <= 13 and rnd.random() < 0.85:
                b.set(x, top + 2, z, "deepslate_tiles" if 8 <= x <= 12 else slab("deepslate_tile"))
    for x in range(4, 17):                                                     # the gable over the gate, the guild's mark on it
        for y in range(top, top + 3):
            if abs(x - 10) <= 6 - 2 * (y - top):
                b.set(x, y, 5, "stone_bricks")
    b.set(10, top + 1, 5, "chiseled_stone_bricks")
    b.set(10, top + 2, 5, "purple_terracotta")
    for x, z in ((8, 15), (9, 16), (11, 17), (12, 18), (10, 19), (7, 18), (13, 14), (9, 19)):  # what fell lies under the hole
        b.set(x, floor, z, rnd.choice(["cobblestone", "mossy_cobblestone", slab("stone_brick"), slab("deepslate_tile"), "stone_bricks"]))
    for x, z in ((6, 12), (14, 16)):                                           # old benches
        b.set(x, floor, z, stairs("dark_oak", "west" if x == 6 else "east"))
        b.set(x, floor, z + 1, stairs("dark_oak", "west" if x == 6 else "east"))
    # the altar, between two purple flames
    b.fill(8, floor, 23, 12, floor, 26, "polished_blackstone")
    for x in range(8, 13):
        b.set(x, floor, 22, stairs("polished_blackstone", "south"))
    b.fill(9, floor + 1, 25, 11, floor + 1, 25, "chiseled_polished_blackstone")
    b.chest(10, floor + 2, 25, "north", "thieves_temple")
    for x in (9, 11):
        b.set(x, floor + 2, 25, "purple_candle[candles=3,lit=true,waterlogged=false]")
        b.set(x, floor + 1, 24, "air")
    for x in (7, 13):
        b.set(x, floor, 25, "polished_blackstone_wall")
        b.set(x, floor + 1, 25, "soul_lantern[hanging=false,waterlogged=false]")
        b.banner(x, floor + 4, 26, "purple", "north")
    b.banner(10, floor + 5, 26, "black", "north")
    # webs in the corners, vines on the walls, moss and grass come in
    for x, z in ((6, 9), (14, 9), (6, 26), (14, 26), (6, 19), (14, 21), (7, 10)):
        b.set(x, top - 1, z, "cobweb")
    b.set(6, floor, 26, "cobweb")
    b.set(14, floor, 13, "cobweb")
    for z in range(9, 27):
        for x, side in ((4, "east"), (16, "west")):
            if rnd.random() < 0.4:
                props = ",".join(f"{s}={'true' if s == side else 'false'}" for s in ("east", "north", "south", "up", "west"))
                start = rnd.randint(floor + 3, top - 1)
                for y in range(rnd.randint(floor, floor + 2), start + 1):
                    b.set(x, y, z, f"vine[{props}]")
    for _ in range(26):
        x, z = rnd.randint(6, 14), rnd.randint(9, 21)
        if b.blocks[x, floor, z] == "minecraft:air":
            b.set(x, floor, z, "moss_carpet")
    b.save("thieves_temple")
    return b


def thieves_guild():
    """The Thieves' Guild: a New Orleans town house of brick with iron galleries, a card room, and the vault in its cellar."""
    w, h, d = 25, 24, 25
    b = Build(w, h, d)
    ground = 6
    b.fill(0, ground + 1, 0, w - 1, h - 1, d - 1, "air")
    b.fill(0, ground, 0, w - 1, ground, d - 1, "stone_bricks")
    for x in range(w):
        for z in range(d):
            if x in (0, w - 1) or z in (0, d - 1):
                b.set(x, ground, z, "polished_andesite")
    f1, f2, roof = ground + 1, ground + 7, ground + 13                         # 7, 13, 19
    # the house
    b.room(2, f1, 5, 22, roof - 1, 22, "bricks")
    b.fill(3, ground, 6, 21, ground, 21, "dark_oak_planks")
    b.fill(3, f2 - 1, 6, 21, f2 - 1, 21, "dark_oak_planks")
    b.fill(2, roof, 5, 22, roof, 22, "dark_oak_planks")
    for x in (2, 22):
        for z in (5, 22):
            b.fill(x, f1, z, x, roof, z, "polished_andesite")
    for x in range(2, 23):                                                     # a band between the floors, a cornice on top
        for z in (5, 22):
            b.set(x, f2 - 1, z, "polished_andesite")
            b.set(x, roof, z, "polished_andesite")
    for z in range(5, 23):
        for x in (2, 22):
            b.set(x, f2 - 1, z, "polished_andesite")
            b.set(x, roof, z, "polished_andesite")
    for i in range(4):                                                         # the roof
        for x in range(2 + i, 23 - i):
            b.set(x, roof + 1 + i, 5 + i, stairs("deepslate_tile", "south"))
            b.set(x, roof + 1 + i, 22 - i, stairs("deepslate_tile", "north"))
        for z in range(6 + i, 22 - i):
            b.set(2 + i, roof + 1 + i, z, stairs("deepslate_tile", "east"))
            b.set(22 - i, roof + 1 + i, z, stairs("deepslate_tile", "west"))
        b.fill(3 + i, roof + 1 + i, 6 + i, 21 - i, roof + 1 + i, 21 - i, "deepslate_tiles")
    # windows with shutters
    for y in (f1 + 1, f2 + 1):
        for x in (5, 8, 16, 19):
            for z, out in ((5, 4), (22, 23)):
                b.fill(x, y, z, x, y + 2, z, "purple_stained_glass_pane")
                for side in (x - 1, x + 1):
                    facing = "north" if z == 5 else "south"
                    b.fill(side, y, out, side, y + 2, out, f"dark_oak_trapdoor[facing={facing},half=bottom,open=true,powered=false,waterlogged=false]")
        for z in (9, 13, 17):
            for x in (2, 22):
                b.fill(x, y, z, x, y + 2, z, "purple_stained_glass_pane")
    # the galleries over the street
    b.fill(2, f2 - 1, 2, 22, f2 - 1, 4, "dark_oak_planks")
    b.fill(2, roof, 2, 22, roof, 4, slab("deepslate_tile", "top"))
    for x in range(2, 23):
        b.set(x, f2, 2, "iron_bars")
        b.set(x, roof - 1, 2, "iron_bars")
        b.set(x, f2 - 2, 2, "iron_bars")
    for z in (3, 4):
        for x in (2, 22):
            b.set(x, f2, z, "iron_bars")
    for x in (2, 7, 12, 17, 22):
        b.fill(x, f1, 2, x, f2 - 2, 2, "polished_blackstone_wall")
        b.fill(x, f2, 2, x, roof - 1, 2, "polished_blackstone_wall")
    for x in (4, 9, 15, 20):
        b.set(x, f2 - 2, 3, "lantern[hanging=true,waterlogged=false]")
        b.set(x, roof - 1, 3, "lantern[hanging=true,waterlogged=false]")
    for x in (5, 19):
        b.set(x, f2, 3, "flowering_azalea")
    # doors: the street door, and the one to the gallery
    b.door(12, f1, 5, "dark_oak", "south")
    b.door(11, f2, 5, "dark_oak", "south")
    b.set(12, f1 + 2, 5, "purple_stained_glass")
    b.set(11, f2 + 2, 5, "purple_stained_glass")
    b.banner(10, f1 + 2, 4, "purple", "north")
    b.banner(14, f1 + 2, 4, "purple", "north")
    # the card room
    b.fill(9, f1, 6, 15, f1, 18, "purple_carpet")
    for x, z in ((8, 8), (8, 13), (15, 8)):
        b.set(x, f1, z, "dark_oak_fence")
        b.set(x, f1 + 1, z, "green_carpet")
        b.set(x - 1, f1, z, stairs("dark_oak", "west"))
        b.set(x + 1, f1, z, stairs("dark_oak", "east"))
    b.fill(9, f1, 21, 15, f1 + 3, 21, "bookshelf")
    b.set(12, f1 + 1, 21, "barrel[facing=north,open=false]", Compound({"id": String("minecraft:barrel"), "LootTable": String("enhanced:chests/gambit/thieves_guild")}))
    b.banner(12, f1 + 3, 20, "purple", "north")
    for x in (7, 17):
        for z in (9, 18):
            b.set(x, f2 - 2, z, "lantern[hanging=true,waterlogged=false]")
    b.set(12, f2 - 2, 12, "lantern[hanging=true,waterlogged=false]")
    # up to the first floor, along the west wall
    b.fill(3, f2 - 1, 12, 4, f2 - 1, 15, "air")
    for i in range(6):
        for x in (3, 4):
            b.set(x, f1 + i, 10 + i, stairs("dark_oak", "south"))
            if i:
                b.fill(x, f1, 10 + i, x, f1 + i - 1, 10 + i, "dark_oak_planks")
    for z in range(11, 16):
        b.set(5, f2, z, "dark_oak_fence")
    b.fill(3, f2, 11, 4, f2, 11, "dark_oak_fence")
    # the first floor: beds of the band, a study with their spoils
    b.fill(12, f2, 6, 12, roof - 1, 21, "dark_oak_planks")
    b.fill(12, f2, 13, 12, f2 + 1, 13, "air")
    for z in (17, 19):
        for x in (6, 9):
            b.set(x, f2, z + 1, "purple_bed[facing=south,occupied=false,part=head]", Compound({"id": String("minecraft:bed")}))
            b.set(x, f2, z, "purple_bed[facing=south,occupied=false,part=foot]", Compound({"id": String("minecraft:bed")}))
    b.fill(14, f2, 8, 20, f2, 19, "purple_carpet")
    b.fill(21, f2, 7, 21, f2 + 2, 8, "bookshelf")
    b.fill(16, f2, 14, 18, f2, 14, slab("dark_oak", "top"))
    b.set(17, f2 + 1, 14, "purple_candle[candles=2,lit=true,waterlogged=false]")
    b.set(17, f2, 15, stairs("dark_oak", "south"))
    b.chest(20, f2, 20, "west", "thieves_guild")
    for x, z in ((14, 20), (15, 20)):
        b.set(x, f2, z, "gold_block" if x == 14 else "emerald_block")
    for x, z in ((8, 12), (17, 11), (17, 17)):
        b.set(x, roof - 1, z, "lantern[hanging=true,waterlogged=false]")
    # the cellar: down along the east wall, a long room, and the vault in its end wall
    b.fill(5, 0, 8, 22, ground - 1, 22, "stone_bricks")
    b.fill(6, 1, 9, 21, ground - 1, 21, "air")
    b.fill(20, ground, 11, 21, ground, 15, "air")
    for i in range(6):
        for x in (20, 21):
            b.set(x, ground - i, 11 + i, stairs("dark_oak", "north"))
            if ground - i - 1 >= 1:
                b.fill(x, 1, 11 + i, x, ground - i - 1, 11 + i, "stone_bricks")
    b.fill(20, 1, 9, 21, ground - 1, 10, "stone_bricks")
    b.fill(19, f1, 11, 19, f1, 16, "dark_oak_fence")
    b.fill(20, f1, 16, 21, f1, 16, "dark_oak_fence")
    for x in (9, 15):
        for z in (12, 17):
            b.fill(x, 1, z, x, ground - 1, z, "polished_andesite")
            b.set(x, 3, z - 1, "wall_torch[facing=north]")
    b.fill(11, 0, 9, 13, 0, 21, "purple_terracotta")
    for x, y, z in ((6, 1, 9), (6, 1, 10), (7, 1, 9), (6, 2, 9), (6, 1, 21), (18, 1, 9), (19, 1, 9), (19, 2, 9)):
        b.set(x, y, z, "barrel[facing=up,open=false]", Compound({"id": String("minecraft:barrel")}))
    vault(b, 12, 2, 21, "thieves")
    for x, y, z in ((9, 1, 21), (15, 1, 21), (15, 2, 21), (8, 1, 21)):
        b.set(x, y, z, "gold_block" if y == 1 else "raw_gold_block")
    # its people (ten: Gambit's mission asks for as many)
    for x, y, z in ((12, f1, 1), (5, f1, 1), (10, f1, 11), (16, f1, 14), (8, f2, 9), (17, f2, 17), (12, 1, 13), (10, 1, 18), (14, 1, 18), (13, f1, 16)):
        b.guard(x, y, z, "thieves")
    b.save("thieves_guild")
    return b


def vault(b, x, y, z, guild):
    """The vault's door in the middle of a steel wall three blocks wide, facing north, two lamps beside it."""
    trim = "purple_terracotta" if guild == "thieves" else "red_nether_bricks"
    b.fill(x - 2, 1, z, x + 2, y + 2, z, "polished_deepslate")
    b.fill(x - 1, y - 1, z, x + 1, y + 1, z, "iron_block")
    b.fill(x - 2, y + 2, z, x + 2, y + 2, z, trim)
    b.set(x, y, z, f"enhanced:{guild}_guild_vault[facing=north,open=false]")
    for side in (x - 2, x + 2):
        b.set(side, y, z - 1, "redstone_wall_torch[facing=north,lit=true]" if guild == "assassins" else "soul_wall_torch[facing=north]")


def assassins_guild():
    """The Assassins' Guild: a black keep behind a wall with four towers, a yard to train in, and a crypt with the vault."""
    w, h, d = 29, 27, 37
    b = Build(w, h, d)
    ground = 6
    b.fill(0, ground + 1, 0, w - 1, h - 1, d - 1, "air")
    b.fill(0, ground, 0, w - 1, ground, d - 1, "deepslate_tiles")
    f1 = ground + 1
    # the curtain wall and its towers
    for x in range(2, w - 2):
        for z in (2, d - 3):
            b.fill(x, f1, z, x, f1 + 4, z, "polished_blackstone_bricks")
            if x % 2:
                b.set(x, f1 + 5, z, "polished_blackstone_brick_wall")
    for z in range(2, d - 2):
        for x in (2, w - 3):
            b.fill(x, f1, z, x, f1 + 4, z, "polished_blackstone_bricks")
            if z % 2:
                b.set(x, f1 + 5, z, "polished_blackstone_brick_wall")
    for cx in (2, w - 3):
        for cz in (2, d - 3):
            for x in range(cx - 2, cx + 3):
                for z in range(cz - 2, cz + 3):
                    if abs(x - cx) == 2 and abs(z - cz) == 2:
                        continue
                    b.fill(x, f1, z, x, f1 + 8, z, "deepslate_bricks")
                    ring = max(abs(x - cx), abs(z - cz))
                    if ring == 2:
                        b.set(x, f1 + 9, z, stairs("deepslate_tile", "east" if x < cx - 1 else "west" if x > cx + 1 else "south" if z < cz else "north"))
                    else:
                        b.fill(x, f1 + 9, z, x, f1 + 10 + (1 - ring), z, "deepslate_tiles")
            b.set(cx, f1 + 12, cz, "lightning_rod[facing=up,powered=false,waterlogged=false]")
    # the gate
    b.fill(12, f1, 2, 16, f1 + 6, 2, "polished_blackstone_bricks")
    b.fill(13, f1, 2, 15, f1 + 3, 2, "air")
    b.set(13, f1 + 3, 2, stairs("polished_blackstone_brick", "west", "top"))
    b.set(15, f1 + 3, 2, stairs("polished_blackstone_brick", "east", "top"))
    b.fill(12, f1 + 7, 2, 16, f1 + 7, 2, "red_nether_brick_wall")
    b.banner(12, f1 + 4, 1, "red", "north")
    b.banner(16, f1 + 4, 1, "red", "north")
    for x in (11, 17):
        b.set(x, f1, 1, "polished_blackstone_wall")
        b.set(x, f1 + 1, 1, "lantern[hanging=false,waterlogged=false]")
    # the yard: a path, targets, dummies
    b.fill(13, ground, 0, 15, ground, 13, "red_nether_bricks")
    for x in (5, 8):
        b.set(x, f1, 5, "hay_block[axis=y]")
        b.set(x, f1 + 1, 5, "target[power=0]")
    for x, z in ((20, 6), (23, 9), (20, 11)):
        b.set(x, f1, z, "dark_oak_fence")
        b.set(x, f1 + 1, z, "hay_block[axis=y]")
        b.set(x, f1 + 2, z, "carved_pumpkin[facing=west]")
    b.fill(4, ground, 7, 9, ground, 12, "coarse_dirt")
    for x, z in ((4, 14), (24, 14)):
        b.set(x, f1, z, "polished_blackstone_wall")
        b.set(x, f1 + 1, z, "lantern[hanging=false,waterlogged=false]")
    # the keep
    k0, k1, z0, z1 = 5, w - 6, 15, d - 6                                       # x 5..23, z 15..31
    top = f1 + 10
    b.room(k0, f1, z0, k1, top, z1, "polished_blackstone_bricks")
    b.fill(k0 + 1, ground, z0 + 1, k1 - 1, ground, z1 - 1, "polished_deepslate")
    b.fill(k0, top + 1, z0, k1, top + 1, z1, "deepslate_tiles")
    for x in range(k0, k1 + 1):
        for z in range(z0, z1 + 1):
            edge = x in (k0, k1) or z in (z0, z1)
            if edge and (x + z) % 2 == 0:
                b.set(x, top + 2, z, "deepslate_tiles")
            if edge:
                b.set(x, f1 + 6, z, "red_nether_bricks")
    for x in range(k0, k1 + 1, 3):                                            # buttresses and thin red windows
        for z in (z0 - 1, z1 + 1):
            b.fill(x, f1, z, x, f1 + 7, z, "deepslate_bricks")
            b.set(x, f1 + 8, z, slab("deepslate_brick"))
    for z in range(z0 + 2, z1, 4):
        for x in (k0, k1):
            b.fill(x, f1 + 2, z, x, f1 + 4, z, "red_stained_glass_pane")
            b.fill(x, f1 + 8, z, x, f1 + 9, z, "red_stained_glass_pane")
    for x in (9, 19):
        for z in (z0, z1):
            b.fill(x, f1 + 2, z, x, f1 + 4, z, "red_stained_glass_pane")
    for i in range(5):                                                         # the spire
        b.fill(10 + i, top + 2 + i, 19 + i, 18 - i, top + 2 + i, 27 - i, "deepslate_tiles")
    b.set(14, top + 7, 23, "lightning_rod[facing=up,powered=false,waterlogged=false]")
    # its door
    b.fill(13, f1, z0, 15, f1 + 3, z0, "polished_blackstone")
    b.fill(14, f1 + 2, z0, 14, f1 + 2, z0, "red_stained_glass")
    b.door(14, f1, z0, "dark_oak", "south")
    b.fill(13, f1, z0 - 1, 15, f1 + 7, z0 - 1, "air")
    b.banner(12, f1 + 3, z0 - 1, "red", "north")
    b.banner(16, f1 + 3, z0 - 1, "red", "north")
    # the hall: a red carpet between pillars to the master's seat
    b.fill(13, f1, z0 + 1, 15, f1, z1 - 4, "red_carpet")
    for x in (9, 19):
        for z in (19, 23, 27):
            b.fill(x, f1, z, x, top, z, "polished_basalt[axis=y]")
            b.set(x, f1, z, "chiseled_polished_blackstone")
            b.banner(x, f1 + 5, z - 1, "red", "north")
            b.set(x + (1 if x == 9 else -1), f1 + 3, z, f"wall_torch[facing={'east' if x == 9 else 'west'}]")
    b.fill(12, f1, z1 - 3, 16, f1, z1 - 1, "polished_blackstone")
    for x in range(12, 17):
        b.set(x, f1, z1 - 4, stairs("polished_blackstone", "south"))
    b.set(14, f1 + 1, z1 - 2, stairs("red_nether_brick", "south"))
    b.fill(14, f1 + 1, z1 - 1, 14, f1 + 3, z1 - 1, "red_nether_bricks")
    b.fill(13, f1 + 1, z1 - 2, 13, f1 + 1, z1 - 2, "red_nether_brick_wall")
    b.fill(15, f1 + 1, z1 - 2, 15, f1 + 1, z1 - 2, "red_nether_brick_wall")
    b.banner(12, f1 + 4, z1 - 1, "black", "north")
    b.banner(16, f1 + 4, z1 - 1, "black", "north")
    for z in (18, 24):
        for y in range(top - 3, top + 1):
            b.set(14, y, z, "chain[axis=y,waterlogged=false]")
        b.set(14, top - 4, z, "lantern[hanging=true,waterlogged=false]")
    b.chest(6, f1, z1 - 1, "north", "assassins_guild")
    b.set(7, f1, z1 - 1, "smithing_table")
    b.set(6, f1, z1 - 3, "grindstone[face=floor,facing=east]")
    b.set(6, f1, 20, "brewing_stand[has_bottle_0=false,has_bottle_1=false,has_bottle_2=false]", Compound({"id": String("minecraft:brewing_stand")}))
    # the crypt under it: down along the east wall, coffins, and the vault at its end
    b.fill(6, 0, 16, 23, ground - 1, 32, "deepslate_bricks")
    b.fill(7, 1, 17, 22, ground - 1, 31, "air")
    b.fill(21, ground, 17, 22, ground, 21, "air")
    for i in range(6):
        for x in (21, 22):
            b.set(x, ground - i, 17 + i, stairs("polished_blackstone_brick", "north"))
            if ground - i - 1 >= 1:
                b.fill(x, 1, 17 + i, x, ground - i - 1, 17 + i, "deepslate_bricks")
    b.fill(20, f1, 17, 20, f1, 22, "polished_blackstone_brick_wall")
    b.fill(21, f1, 22, 22, f1, 22, "polished_blackstone_brick_wall")
    b.fill(13, 0, 17, 15, 0, 31, "red_nether_bricks")
    for x in (11, 17):
        for z in (20, 24, 28):
            b.fill(x, 1, z, x, ground - 1, z, "polished_basalt[axis=y]")
            b.set(x + (1 if x == 11 else -1), 3, z, f"redstone_wall_torch[facing={'east' if x == 11 else 'west'},lit=true]")
    for z in (19, 23, 27):                                                     # the coffins
        b.fill(8, 1, z, 9, 1, z, "chiseled_polished_blackstone")
        b.fill(8, 2, z, 9, 2, z, slab("polished_blackstone"))
        b.set(8, 3, z, "skeleton_skull[powered=false,rotation=4]", Compound({"id": String("minecraft:skull")}))
    b.set(18, ground - 1, 30, "cobweb")
    b.set(7, ground - 1, 17, "cobweb")
    vault(b, 14, 2, 31, "assassins")
    for x, y, z in ((12, f1, 0), (16, f1, 0), (7, f1, 9), (21, f1, 9), (14, f1, 12), (11, f1, 21), (17, f1, 25), (14, f1 + 1, 28), (14, 1, 20), (12, 1, 27), (16, 1, 27)):
        b.guard(x, y, z, "assassins")
    b.save("assassins_guild")
    return b


# ---------------------------------------------------------------------------------------------------------------------
# The data

def rule(block, probability, to):
    return block, probability, to


def processors(name, rules, foundation):
    def build(new):
        def state(block):
            return block if new else {"Name": block}

        return {"processors": [{"processor_type": "minecraft:rule", "rules": [
            {"input_predicate": {"predicate_type": "minecraft:random_block_match", "block": "minecraft:" + b, "probability": p},
             "location_predicate": {"predicate_type": "minecraft:always_true"}, "output_state": state("minecraft:" + to)} for b, p, to in rules]},
            {"processor_type": "enhanced:foundation", "block": state("minecraft:" + foundation), "max_depth": 16}]}

    write(DATA / f"worldgen/processor_list/{name}.json", build(False))
    write(DATA_26_3 / f"worldgen/processor_list/{name}.json", build(True))


def loot_item(name, weight=None, low=None, high=None):
    entry = {"type": "minecraft:item", "name": name}
    if weight:
        entry["weight"] = weight
    if low is not None:
        entry["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}]
    return entry


def data():
    land = ["#minecraft:is_forest", "#minecraft:is_taiga", "#minecraft:is_savanna", "#minecraft:is_badlands", "#minecraft:is_jungle",
            "minecraft:plains", "minecraft:sunflower_plains", "minecraft:snowy_plains", "minecraft:meadow", "minecraft:cherry_grove",
            "minecraft:desert", "minecraft:swamp", "minecraft:windswept_hills", "minecraft:windswept_forest", "minecraft:grove"]
    sites = {  # name: ground layer, structure set, spacing, separation, salt
        "thieves_temple": (3, "thieves_temples", 24, 8, 334001),
        "thieves_guild": (6, "thieves_guilds", 30, 12, 334002),
        "assassins_guild": (6, "assassins_guilds", 30, 12, 334003),
    }
    write(DATA / "tags/worldgen/biome/has_structure/gambit_quest.json", {"values": land})
    for name, (floor, group, spacing, separation, salt) in sites.items():
        write(DATA / f"worldgen/structure/{name}.json", {
            "type": "enhanced:template_site", "biomes": "#enhanced:has_structure/gambit_quest", "step": "top_layer_modification",
            "terrain_adaptation": "none", "spawn_overrides": {"monster": {"bounding_box": "piece", "spawns": []}},
            "template": f"enhanced:gambit/{name}", "floor": floor, "max_slope": 9, "processors": f"enhanced:{name}"})
        write(DATA / f"worldgen/structure_set/{group}.json", {"structures": [{"structure": f"enhanced:{name}", "weight": 1}],
              "placement": {"type": "minecraft:random_spread", "spacing": spacing, "separation": separation, "salt": salt}})
        write(DATA / f"tags/worldgen/structure/{name}.json", {"values": [f"enhanced:{name}"]})
    processors("thieves_temple", [rule("stone_bricks", 0.35, "mossy_stone_bricks"), rule("stone_bricks", 0.3, "cracked_stone_bricks"),
               rule("polished_andesite", 0.18, "mossy_cobblestone"), rule("deepslate_tiles", 0.35, "cracked_deepslate_tiles")], "stone_bricks")
    processors("thieves_guild", [rule("stone_bricks", 0.12, "cracked_stone_bricks"), rule("stone_bricks", 0.08, "mossy_stone_bricks")], "stone_bricks")
    processors("assassins_guild", [rule("polished_blackstone_bricks", 0.12, "cracked_polished_blackstone_bricks"),
               rule("deepslate_tiles", 0.12, "cracked_deepslate_tiles"), rule("deepslate_bricks", 0.12, "cracked_deepslate_bricks")], "deepslate_tiles")

    def sure(item):
        return {"rolls": 1, "bonus_rolls": 0.0, "entries": [loot_item(item)]}

    def some(low, high, entries):
        return {"rolls": {"type": "minecraft:uniform", "min": low, "max": high}, "bonus_rolls": 0.0, "entries": entries}

    chests = DATA / "loot_table/chests/gambit"
    write(chests / "thieves_temple.json", {"type": "minecraft:chest", "pools": [
        sure("enhanced:white_devil_prophecy"), sure("enhanced:thieves_guild_compass"), sure("enhanced:assassins_guild_compass"),
        some(2, 4, [loot_item("minecraft:gold_nugget", 4, 3, 9), loot_item("minecraft:string", 3, 1, 4), loot_item("minecraft:amethyst_shard", 2, 1, 3),
                    loot_item("enhanced:playing_card", 2, 4, 12), loot_item("minecraft:bone", 3, 1, 3)])]})
    write(chests / "thieves_guild.json", {"type": "minecraft:chest", "pools": [
        some(4, 7, [loot_item("minecraft:gold_ingot", 4, 1, 5), loot_item("minecraft:emerald", 3, 1, 4), loot_item("enhanced:playing_card", 3, 8, 24),
                    loot_item("minecraft:ender_pearl", 2, 1, 2), loot_item("minecraft:diamond", 1, 1, 2), loot_item("minecraft:bread", 3, 1, 4)])]})
    write(chests / "assassins_guild.json", {"type": "minecraft:chest", "pools": [
        some(4, 7, [loot_item("minecraft:iron_ingot", 4, 2, 6), loot_item("minecraft:arrow", 3, 6, 16), loot_item("minecraft:spider_eye", 3, 1, 3),
                    loot_item("minecraft:gunpowder", 2, 1, 4), loot_item("minecraft:diamond", 1, 1, 2), loot_item("minecraft:cooked_beef", 3, 1, 4)])]})
    for guild, item in (("thieves", "minecraft:gold_nugget"), ("assassins", "minecraft:iron_nugget")):
        write(DATA / f"loot_table/entities/{guild}_guild_guard.json", {"type": "minecraft:entity", "pools": [
            {"rolls": 1.0, "bonus_rolls": 0.0, "entries": [loot_item(item, None, 0, 3)]}],
            "random_sequence": f"enhanced:entities/{guild}_guild_guard"})
    # the recipe: an emblem on each side, the prophecy between them
    parts = {"T": "enhanced:thieves_guild_emblem", "P": "enhanced:white_devil_prophecy", "A": "enhanced:assassins_guild_emblem"}
    for folder, key in ((DATA, {k: {"item": v} for k, v in parts.items()}), (DATA_1_21_4, parts)):
        write(folder / "recipe/union_amulet.json", {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["TPA"], "key": key,
                                                    "result": {"id": "enhanced:union_amulet", "count": 1}})
    for folder, word in ((DATA, "recipe"), (DATA_26_3, "recipes")):
        write(folder / "advancement/recipes/misc/union_amulet.json", {"parent": "minecraft:recipes/root", "criteria": {
            "has_item": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": "enhanced:white_devil_prophecy"}]}},
            "has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {word: "enhanced:union_amulet"}}},
            "requirements": [["has_the_recipe", "has_item"]], "rewards": {"recipes": ["enhanced:union_amulet"]}})


if __name__ == "__main__":
    item_art()
    item_models()
    vault_art()
    guard_skins()
    for made in (thieves_temple(), thieves_guild(), assassins_guild()):
        print(made.size, len(made.blocks), "blocks,", len(made.entities), "guards,", sum(1 for s in made.blocks.values() if re.search("chest\\[|vault", s)), "chests and vaults")
    data()
