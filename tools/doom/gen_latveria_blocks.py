"""Latveria's decorative blocks (3.29): textures, models, blockstates, item models and loot tables of the Statue of the
Sovereign, the trophy hall's relics, the family tapestry, the green wall banner and the green lantern. All original
designs. Run from the repository root:  python3 tools/doom/gen_latveria_blocks.py"""
import json, math, os, random
from PIL import Image, ImageDraw, ImageFilter

RES = 'src/main/resources/'
ASSETS = RES + 'assets/enhanced/'
TEX = ASSETS + 'textures/block/latveria/'
MODELS = ASSETS + 'models/block/latveria/'
ITEM_MODELS = ASSETS + 'models/item/'
STATES = ASSETS + 'blockstates/'
ITEMS_OVERLAY = RES + 'overlay_1_21_4_assets/assets/enhanced/items/'
LOOT = RES + 'data/enhanced/loot_table/blocks/'
for d in (TEX, MODELS, ITEM_MODELS, STATES, ITEMS_OVERLAY, LOOT, ASSETS + 'textures/item/'):
    os.makedirs(d, exist_ok=True)


def dump(path, data):
    with open(path, 'w', encoding='utf8') as f:
        json.dump(data, f, indent=2)
        f.write('\n')


def clamp(v):
    return max(0, min(255, int(round(v))))


def shade(c, k):
    return tuple(clamp(v * k) for v in c[:3]) + (255,)


def mix(a, b, t):
    return tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(3)) + (255,)


# ---------------------------------------------------------------- models

class Model:
    """A block model of boxes; every face carries its own uv (26.3 does not guess them)."""

    def __init__(self, texture, atlas, particle=None):
        self.texture = texture
        self.atlas = atlas
        self.elements = []
        self.particle = particle or texture

    def box(self, x0, y0, z0, x1, y1, z1, region, faces=None, seed=0):
        """region: (px, py, pw, ph) of the atlas; faces: {face: (px, py, pw, ph)} exact overrides."""
        faces = faces or {}
        out = {}
        dims = {'north': (x1 - x0, y1 - y0), 'south': (x1 - x0, y1 - y0), 'east': (z1 - z0, y1 - y0),
                'west': (z1 - z0, y1 - y0), 'up': (x1 - x0, z1 - z0), 'down': (x1 - x0, z1 - z0)}
        rnd = random.Random(hash((round(x0 * 8), round(y0 * 8), round(z0 * 8), seed)) & 0xFFFFFF)
        for face, (fw, fh) in dims.items():
            if face in faces:
                if faces[face] is None:
                    continue
                px, py, pw, ph = faces[face]
            else:
                rx, ry, rw, rh = region
                pw = min(rw, max(0.5, fw))
                ph = min(rh, max(0.5, fh))
                px = rx + rnd.randint(0, int(rw - pw)) if rw - pw >= 1 else rx
                # walls keep their rows level with the world (the stone's courses run on), tops take any place
                if face in ('up', 'down'):
                    py = ry + rnd.randint(0, int(rh - ph)) if rh - ph >= 1 else ry
                else:
                    py = ry + (int(rh - ph - y0) % int(rh - ph + 1) if rh - ph >= 1 else 0)
            k = 16.0 / self.atlas
            out[face] = {'uv': [round(px * k, 4), round(py * k, 4), round((px + pw) * k, 4), round((py + ph) * k, 4)],
                         'texture': '#t'}
        self.elements.append({'from': [x0, y0, z0], 'to': [x1, y1, z1], 'faces': out})

    def json(self, elements=None):
        return {'parent': 'minecraft:block/block', 'ambientocclusion': False,
                'textures': {'t': self.texture, 'particle': self.particle},
                'elements': self.elements if elements is None else elements}


def facing_states(model_of):
    """Blockstate variants over facing (models are drawn facing north)."""
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    variants = {}
    for facing, y in rot.items():
        for key, model in model_of.items():
            v = {'model': model}
            if y:
                v['y'] = y
            variants[(key + ',' if key else '') + 'facing=' + facing] = v
    return {'variants': variants}


def item_files(name, model_json=None, parent=None):
    dump(ITEM_MODELS + name + '.json', model_json if model_json else {'parent': parent})
    dump(ITEMS_OVERLAY + name + '.json', {'model': {'type': 'minecraft:model', 'model': 'enhanced:item/' + name}})


def loot(name):
    dump(LOOT + name + '.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [
        {'type': 'minecraft:item', 'name': 'enhanced:' + name}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}],
        'random_sequence': 'enhanced:blocks/' + name})


# ---------------------------------------------------------------- the statue

def statue_texture():
    rnd = random.Random(29)
    im = Image.new('RGBA', (64, 64), (0, 0, 0, 255))
    px = im.load()
    # granite (0,0)-(32,32): grey, speckled, in courses of big blocks
    for y in range(32):
        for x in range(32):
            base = 118 + rnd.randint(-10, 10)
            c = (base, base + 2, base + 6)
            if rnd.random() < 0.08:
                c = shade(c, 0.78)
            if rnd.random() < 0.05:
                c = shade(c, 1.18)
            if y % 8 == 7 or (x + (y // 8) * 9) % 16 == 15:
                c = shade(c, 0.62)
            elif y % 8 == 0:
                c = shade(c, 1.12)
            px[x, y] = c[:3] + (255,)
    # weathered bronze (32,0)-(64,32): dark brown metal, lighter where it is rubbed, green where the rain ran
    streaks = [rnd.random() for _ in range(32)]
    starts = [rnd.randint(0, 20) for _ in range(32)]
    for y in range(32):
        for x in range(32):
            n = rnd.randint(-4, 4)
            c = (92 + n, 72 + n, 46 + n)
            # cast in soft vertical planes, rubbed bright on the edges
            c = shade(c, 0.9 + 0.16 * (0.5 + 0.5 * math.sin(x * math.pi / 4.0)))
            if streaks[x] > 0.62 and y >= starts[x]:
                c = mix(c, (72, 138, 112), min(0.7, 0.25 + (y - starts[x]) / 30.0))
            if rnd.random() < 0.03:
                c = shade(c, 1.25)
            px[32 + x, y] = tuple(c[:3]) + (255,)
    # a carved band (0,32)-(32,40): the plinth's cornice, a row of small arches
    for y in range(8):
        for x in range(32):
            c = (132, 134, 140)
            if y in (0, 7):
                c = (92, 94, 100)
            elif y == 1:
                c = (160, 162, 168)
            elif (x % 4 in (1, 2)) and 3 <= y <= 5:
                c = (84, 86, 92)
            elif x % 4 == 0 and y == 2:
                c = (150, 152, 158)
            n = rnd.randint(-5, 5)
            px[x, 32 + y] = (c[0] + n, c[1] + n, c[2] + n, 255)
    # the face (0,40)-(8,48): stern, bearded, of the same bronze
    face = ["bbbbbbbb",
            "bhhhhhhb",
            "bddhhddb",
            "bekhhkeb",
            "bhhnnhhb",
            "bhhnnhhb",
            "bmmddmmb",
            "bmmmmmmb"]
    key = {'b': (70, 56, 38), 'h': (118, 96, 62), 'd': (58, 46, 30), 'e': (150, 190, 150), 'k': (40, 32, 22),
           'n': (136, 112, 74), 'm': (84, 70, 50)}
    for y, row in enumerate(face):
        for x, ch in enumerate(row):
            px[x, 40 + y] = key[ch] + (255,)
    # the crown's gold bronze (8,40)-(24,48), with set stones
    for y in range(8):
        for x in range(16):
            n = rnd.randint(-8, 8)
            c = (168 + n, 134 + n, 58 + n)
            if y in (0, 7):
                c = shade(c, 0.7)
            if x % 4 == 2 and 3 <= y <= 4:
                c = (60, 168, 110)
            px[8 + x, 40 + y] = tuple(c[:3]) + (255,)
    # the sword's steel (24,40)-(32,64): pale, a fuller down its middle
    for y in range(24):
        for x in range(8):
            n = rnd.randint(-6, 6)
            c = (150 + n, 156 + n, 160 + n)
            if x in (3, 4):
                c = shade(c, 0.78)
            if x in (0, 7):
                c = shade(c, 1.15)
            px[24 + x, 40 + y] = tuple(c[:3]) + (255,)
    # the robe and the cloak (32,32)-(64,64): bronze cast in deep folds
    for y in range(32):
        for x in range(32):
            fold = 0.72 + 0.34 * (0.5 + 0.5 * math.sin(x * math.pi / 3.0 + 0.5 * math.sin(y * 0.3)))
            n = rnd.randint(-5, 5)
            c = shade((92 + n, 74 + n, 48 + n), fold)
            if streaks[x] > 0.8 and y > 8:
                c = mix(c, (70, 126, 104), 0.45)
            if y >= 29:
                c = mix(c, (150, 120, 60), 0.5) if (x + y) % 3 else c
            px[32 + x, 32 + y] = tuple(c[:3]) + (255,)
    # a plaque (0,48)-(16,56): a tablet with lines of letters and the keep
    for y in range(8):
        for x in range(16):
            c = (104, 84, 54)
            if x in (0, 15) or y in (0, 7):
                c = (150, 122, 70)
            elif y in (2, 4) and 2 <= x <= 13 and (x * 7 + y) % 5:
                c = (56, 44, 28)
            elif y == 6 and 5 <= x <= 10:
                c = (56, 44, 28)
            px[x, 48 + y] = c + (255,)
    # dark recesses (16,48)-(24,56) and the fur of the mantle (0,56)-(24,64)
    for y in range(8):
        for x in range(8):
            n = rnd.randint(-4, 4)
            px[16 + x, 48 + y] = (40 + n, 32 + n, 22 + n, 255)
    for y in range(8):
        for x in range(24):
            n = rnd.randint(-5, 5)
            c = (116 + n, 94 + n, 60 + n)
            if (x + y * 2) % 4 == 0:
                c = shade(c, 0.8)
            elif (x + y * 2) % 4 == 2:
                c = shade(c, 1.1)
            px[x, 56 + y] = tuple(c[:3]) + (255,)
    im.save(TEX + 'sovereign_statue.png')
    return im


GRANITE = (0, 0, 32, 32)
BRONZE = (32, 0, 32, 32)
BAND = (0, 32, 32, 8)
FACE = (0, 40, 8, 8)
CROWN = (8, 40, 16, 8)
STEEL = (24, 40, 8, 24)
ROBE = (32, 32, 32, 32)
PLAQUE = (0, 48, 16, 8)
DARK = (16, 48, 8, 8)
FUR = (0, 56, 24, 8)


def statue_boxes():
    """Every box of the statue in its own units (16 to a block): 64 tall, facing north (-z)."""
    b = []
    add = lambda *a, **k: b.append((a, k))
    # the plinth
    add(-6, 0, -6, 22, 3, 22, GRANITE)
    add(-4, 3, -4, 20, 11, 20, GRANITE)
    add(-5, 11, -5, 21, 14, 21, BAND, faces={'up': (0, 0, 26, 26), 'down': (0, 0, 26, 26)})
    add(2, 4.5, -4.6, 14, 10.5, -4, PLAQUE, faces={'north': PLAQUE})
    # the robe: wide at the hem, falling in folds
    add(0, 14, 2, 16, 20, 14, ROBE)
    add(1, 20, 3, 15, 34, 13, ROBE)
    add(-1, 14, 4, 17, 17, 13, ROBE)
    # the cloak behind, to the ground
    add(-1, 14, 13, 17, 30, 15.5, ROBE)
    add(0, 30, 13, 16, 50, 15, ROBE)
    # the belt and its clasp
    add(0.5, 33.5, 2.5, 15.5, 36, 13.5, CROWN)
    add(6.5, 33, 2, 9.5, 36.5, 2.6, DARK)
    # the body
    add(1, 36, 3.5, 15, 50, 12.5, BRONZE)
    add(3, 40, 3, 13, 48, 3.6, ROBE)
    # the mantle of fur over the shoulders
    add(-2.5, 46, 2.5, 18.5, 51, 13.8, FUR)
    add(-1, 51, 4, 17, 52, 13, FUR)
    # the arms, the hands on the pommel
    add(-2.5, 38, 4.5, 1, 46, 10.5, BRONZE)
    add(15, 38, 4.5, 18.5, 46, 10.5, BRONZE)
    add(-2, 37, 0.5, 2, 41, 6, BRONZE)
    add(14, 37, 0.5, 18, 41, 6, BRONZE)
    add(1.5, 38, 0, 6.5, 41, 3.5, BRONZE)
    add(9.5, 38, 0, 14.5, 41, 3.5, BRONZE)
    add(5.5, 38.5, -0.6, 10.5, 42.5, 3, FUR)
    # the great sword, point on the plinth
    add(6.75, 14, 0.4, 9.25, 34, 1.6, STEEL, faces={'north': (24, 40, 3, 20), 'south': (29, 40, 3, 20)})
    add(3, 34, 0, 13, 36, 2, CROWN)
    add(7.2, 36, 0.3, 8.8, 39, 1.7, DARK)
    add(6.5, 42.5, -0.3, 9.5, 45, 2.3, CROWN)
    # the neck, the head, the beard
    add(5.5, 50, 5.5, 10.5, 52.5, 10.5, BRONZE)
    add(4, 52, 4, 12, 60, 12, BRONZE, faces={'north': FACE})
    add(5, 50.5, 3.2, 11, 54, 4.2, FUR)
    add(3.4, 53, 5, 4.2, 59, 12.4, FUR)
    add(11.8, 53, 5, 12.6, 59, 12.4, FUR)
    add(3.6, 53, 11.8, 12.4, 59.5, 12.8, FUR)
    # the crown: a band and its points
    add(3.4, 59, 3.4, 12.6, 61, 12.6, CROWN)
    for cx, cz in ((3.4, 3.4), (10.6, 3.4), (3.4, 10.6), (10.6, 10.6)):
        add(cx, 61, cz, cx + 2, 63, cz + 2, CROWN)
    for cx, cz in ((7, 3.4), (7, 10.6), (3.4, 7), (10.6, 7)):
        add(cx, 61, cz, cx + 2, 64, cz + 2, CROWN)
    return b


def statue():
    statue_texture()
    tex = 'enhanced:block/latveria/sovereign_statue'
    low, high, mini = Model(tex, 64), Model(tex, 64), Model(tex, 64)
    for (x0, y0, z0, x1, y1, z1, region), kw in statue_boxes():
        if y0 < 32:
            low.box(x0, y0, z0, x1, min(y1, 32), z1, region, **kw)
        if y1 > 32:
            high.box(x0, max(y0, 32) - 32, z0, x1, y1 - 32, z1, region, **kw)
        s = 0.25
        mini.box((x0 - 8) * s + 8, y0 * s, (z0 - 8) * s + 8, (x1 - 8) * s + 8, y1 * s, (z1 - 8) * s + 8, region, **kw)
        # the miniature keeps the statue's own pixels: its uv is the big one's
        big = Model(tex, 64)
        big.box(x0, y0, z0, x1, y1, z1, region, **kw)
        mini.elements[-1]['faces'] = big.elements[0]['faces']
    dump(MODELS + 'sovereign_statue_low.json', low.json())
    dump(MODELS + 'sovereign_statue_high.json', high.json())
    dump(MODELS + 'sovereign_statue_room.json', {'textures': {'particle': tex}})
    dump(MODELS + 'sovereign_statue_mini.json', mini.json())
    m = 'enhanced:block/latveria/sovereign_statue_'
    dump(STATES + 'sovereign_statue.json', facing_states({'part=0': m + 'low', 'part=1': m + 'room', 'part=2': m + 'high',
                                                         'part=3': m + 'room'}))
    item_files('sovereign_statue', parent='enhanced:block/latveria/sovereign_statue_mini')
    loot('sovereign_statue')


# ---------------------------------------------------------------- the relics

MATS = ['gold', 'iron', 'steel', 'crimson', 'brass', 'amber', 'wood', 'leather', 'parchment', 'velvet', 'ruby', 'emerald',
        'chain', 'black', 'copper', 'dial']
MAT = {name: ((i % 4) * 16, (i // 4) * 16, 16, 16) for i, name in enumerate(MATS)}


def relic_texture():
    rnd = random.Random(7)
    im = Image.new('RGBA', (64, 64), (0, 0, 0, 255))
    px = im.load()
    base = {'gold': (214, 170, 62), 'iron': (58, 60, 68), 'steel': (160, 166, 172), 'crimson': (150, 30, 38),
            'brass': (164, 126, 62), 'amber': (255, 190, 70), 'wood': (92, 62, 38), 'leather': (96, 52, 34),
            'parchment': (214, 196, 150), 'velvet': (86, 34, 96), 'ruby': (200, 36, 52), 'emerald': (40, 170, 96),
            'chain': (112, 116, 122), 'black': (18, 18, 22), 'copper': (70, 140, 122), 'dial': (224, 214, 180)}
    for name, (ox, oy, w, h) in MAT.items():
        c0 = base[name]
        for y in range(h):
            for x in range(w):
                n = rnd.randint(-9, 9)
                c = (c0[0] + n, c0[1] + n, c0[2] + n)
                if name in ('gold', 'brass', 'steel', 'iron', 'copper'):
                    c = shade(c, 0.86 + 0.28 * (0.5 + 0.5 * math.sin((x + y) * 0.9)))
                    if rnd.random() < 0.05:
                        c = shade(c, 1.3)
                if name == 'wood':
                    c = shade(c, 0.85 + 0.2 * ((y * 3 + int(2 * math.sin(x * 0.7))) % 4 == 0))
                if name == 'crimson':
                    c = shade(c, 0.75 + 0.4 * (x % 3 == 0))
                if name == 'velvet':
                    c = shade(c, 0.8 + 0.35 * (0.5 + 0.5 * math.sin(x * 0.8) * math.cos(y * 0.8)))
                if name == 'amber':
                    d = math.hypot(x - 7.5, y - 7.5) / 10.0
                    c = mix((255, 250, 200), (240, 130, 30), min(1, d * 1.3))
                if name in ('ruby', 'emerald'):
                    c = shade(c, 0.7 + 0.6 * ((x + y) % 4 == 0) + 0.2 * (x % 4 == 1))
                if name == 'chain':
                    link = (x % 4 in (0, 1)) != (y % 4 in (0, 1))
                    c = shade(c, 1.15 if link else 0.5)
                if name == 'parchment':
                    c = shade(c, 0.92 if y % 2 else 1.0)
                    if x == 0 or x == 15:
                        c = shade(c, 0.8)
                if name == 'leather':
                    c = shade(c, 0.85 + 0.25 * rnd.random())
                    if x in (1, 14) or y in (1, 14):
                        c = (170, 132, 60)
                if name == 'dial':
                    d = math.hypot(x - 7.5, y - 7.5)
                    c = (224, 214, 180) if d < 7 else (120, 92, 48)
                    if 6 <= d < 7:
                        c = (90, 70, 40)
                    if d < 6 and int(d) == 5 and (x + y) % 3 == 0:
                        c = (60, 50, 40)
                    if abs(x - 7.5) < 0.8 and 3 <= y <= 8 or (y == 8 and 7 <= x <= 11):
                        c = (40, 30, 26)
                    # the crack across it
                    if abs((x - 2) - (y * 0.8)) < 0.7 and d < 7:
                        c = (30, 26, 24)
                px[ox + x, oy + y] = tuple(clamp(v) for v in c[:3]) + (255,)
    im.save(TEX + 'relics.png')


def relics():
    relic_texture()
    tex = 'enhanced:block/latveria/relics'
    M = MAT
    models = {}

    m = Model(tex, 64)   # the helm of a conqueror: dark iron, a gold brow, a tall red crest from brow to nape
    m.box(5, 0, 5, 11, 1, 11, M['wood']); m.box(7, 1, 7, 9, 3, 9, M['wood'])
    m.box(4, 3, 4, 12, 10, 12, M['iron']); m.box(5, 10, 5, 11, 11.5, 11, M['iron'])
    m.box(3.5, 7, 3.5, 12.5, 8.5, 12.5, M['gold'])
    m.box(5.5, 3.5, 3.7, 10.5, 7, 4.05, M['black'])
    m.box(7.4, 3.2, 3.4, 8.6, 8.6, 4.1, M['gold'])
    m.box(3.5, 2.5, 3.6, 5.6, 7, 6.5, M['iron']); m.box(10.4, 2.5, 3.6, 12.5, 7, 6.5, M['iron'])
    m.box(7, 11.5, 3, 9, 15, 13, M['crimson']); m.box(7, 9.5, 2.6, 9, 12, 4, M['crimson'])
    m.box(7.2, 6, 12, 8.8, 12, 13.6, M['crimson'])
    m.box(4, 2, 11.4, 12, 5, 12.8, M['iron'])
    m.box(3.2, 8.5, 5, 4, 9.5, 7, M['gold']); m.box(12, 8.5, 5, 12.8, 9.5, 7, M['gold'])
    models['conqueror_helm'] = m

    m = Model(tex, 64)   # the crown of a fallen king, on its cushion, one point struck off
    m.box(3, 0, 3, 13, 2.5, 13, M['velvet']); m.box(3.5, 2.5, 3.5, 12.5, 3, 12.5, M['velvet'])
    for cx, cz in ((2.6, 2.6), (12.4, 2.6), (2.6, 12.4), (12.4, 12.4)):
        m.box(cx, 0.5, cz, cx + 1, 1.5, cz + 1, M['gold'])
    m.box(5, 3, 5, 11, 6, 6, M['gold']); m.box(5, 3, 10, 11, 6, 11, M['gold'])
    m.box(5, 3, 6, 6, 6, 10, M['gold']); m.box(10, 3, 6, 11, 6, 10, M['gold'])
    m.box(6, 3, 6, 10, 3.6, 10, M['crimson'])
    for i, (cx, cz) in enumerate(((5, 5), (7.5, 5), (10, 5), (5, 7.5), (10, 7.5), (5, 10), (7.5, 10), (10, 10))):
        if i == 2:
            continue
        m.box(cx, 6, cz, cx + 1, 8.5 if i % 2 else 7.6, cz + 1, M['gold'])
    m.box(7.5, 4, 4.7, 8.5, 5, 5.1, M['ruby']); m.box(5.4, 4, 4.7, 6.2, 5, 5.1, M['emerald'])
    m.box(9.8, 4, 4.7, 10.6, 5, 5.1, M['emerald'])
    m.box(11.6, 3, 8, 12.6, 3.8, 9.6, M['gold'])
    models['fallen_crown'] = m

    m = Model(tex, 64)   # a star caught in a brass cage: it lights the hall
    m.box(3, 0, 3, 13, 2, 13, M['brass']); m.box(3, 12, 3, 13, 13, 13, M['brass'])
    for cx, cz in ((3.2, 3.2), (11.8, 3.2), (3.2, 11.8), (11.8, 11.8)):
        m.box(cx, 2, cz, cx + 1, 12, cz + 1, M['brass'])
    for cx, cz in ((7.6, 3.3), (7.6, 12), (3.3, 7.6), (12, 7.6)):
        m.box(cx, 2, cz, cx + 0.7, 12, cz + 0.7, M['iron'])
    m.box(6.5, 13, 6.5, 9.5, 14, 9.5, M['brass']); m.box(7.3, 14, 7.3, 8.7, 15.5, 8.7, M['gold'])
    m.box(6, 5, 6, 10, 9, 10, M['amber']); m.box(7, 3, 7, 9, 11, 9, M['amber'])
    m.box(5, 6, 7, 11, 8, 9, M['amber']); m.box(7, 6, 5, 9, 8, 11, M['amber'])
    models['caged_star'] = m

    m = Model(tex, 64)   # a rival's engine, broken: a cracked dial, a snapped pipe, cogs fallen out
    m.box(3, 0, 4, 13, 7, 12, M['brass']); m.box(4, 7, 5, 12, 8, 11, M['iron'])
    m.box(4.5, 1.5, 3.6, 9.5, 6.5, 4.05, M['dial'], faces={'north': M['dial']})
    m.box(10.2, 2, 3.5, 12.6, 4.4, 4.05, M['iron']); m.box(10.8, 2.6, 3.2, 12, 3.8, 3.6, M['gold'])
    m.box(5, 8, 6, 8.5, 8.7, 9.5, M['gold']); m.box(6.2, 8.7, 7.2, 7.3, 9.4, 8.3, M['iron'])
    m.box(10.4, 8, 6.8, 12, 12, 8.4, M['copper']); m.box(10.1, 11.4, 6.5, 12.3, 12.2, 8.7, M['brass'])
    m.box(1.5, 0, 1.2, 7, 1.6, 2.8, M['copper']); m.box(0.8, 0, 1, 1.6, 1.9, 3, M['brass'])
    m.box(5.2, 8, 9.6, 5.9, 13.5, 10.3, M['steel']); m.box(5.2, 13, 9.6, 8, 13.6, 10.3, M['steel'])
    m.box(8.4, 8, 8.8, 10, 9.6, 10.4, M['amber']); m.box(12.4, 0, 12.4, 14.6, 0.7, 14.6, M['gold'])
    m.box(2.6, 2, 6, 3.05, 5, 10, M['iron']); m.box(12.95, 2, 6, 13.4, 5, 10, M['iron'])
    models['broken_engine'] = m

    m = Model(tex, 64)   # a hero's sword, shattered: the hilt on a rack, the point lying before it
    m.box(1, 0, 6, 15, 1, 10, M['wood']); m.box(2, 1, 7, 4, 5, 9, M['wood']); m.box(11, 1, 7, 13, 5, 9, M['wood'])
    m.box(0.8, 4.8, 7.2, 2, 6.4, 8.8, M['gold']); m.box(2, 5.1, 7.5, 5.4, 6.1, 8.5, M['leather'])
    m.box(5.4, 3.6, 6.6, 6.5, 7.6, 9.4, M['gold']); m.box(5.7, 5.2, 6.2, 6.2, 6, 6.6, M['ruby'])
    m.box(6.5, 5, 7.55, 11.2, 6.2, 8.45, M['steel']); m.box(11.2, 5.2, 7.55, 12.4, 6, 8.45, M['steel'])
    m.box(7, 1, 3, 13.4, 1.6, 4.2, M['steel']); m.box(13.4, 1, 3.3, 14.6, 1.6, 3.9, M['steel'])
    m.box(4.6, 1, 4.4, 5.8, 1.5, 5.2, M['steel']); m.box(9.6, 0, 11.2, 10.6, 0.5, 12, M['steel'])
    models['shattered_blade'] = m

    m = Model(tex, 64)   # a book of dark arts under chains and a lock
    m.box(4, 0, 4, 12, 2, 12, M['wood']); m.box(3, 0, 3, 13, 0.8, 13, M['iron'])
    m.box(3.5, 2, 4, 12.5, 2.8, 12, M['leather']); m.box(3.5, 5.2, 4, 12.5, 6, 12, M['leather'])
    m.box(11.7, 2.8, 4, 12.5, 5.2, 12, M['leather']); m.box(3.8, 2.8, 4.3, 11.7, 5.2, 11.7, M['parchment'])
    m.box(3.1, 1.8, 7.3, 12.9, 6.3, 8.7, M['chain']); m.box(7.3, 1.8, 3.6, 8.7, 6.3, 12.4, M['chain'])
    m.box(7, 3, 3.1, 9, 5.2, 3.7, M['gold']); m.box(7.6, 5.2, 3.2, 8.4, 5.9, 3.6, M['iron'])
    m.box(6.5, 6, 6.5, 9.5, 6.5, 9.5, M['emerald']); m.box(7.2, 6.5, 7.2, 8.8, 6.9, 8.8, M['gold'])
    models['chained_tome'] = m

    for name, model in models.items():
        dump(MODELS + 'relic_' + name + '.json', model.json())
        dump(STATES + 'relic_' + name + '.json', facing_states({'': 'enhanced:block/latveria/relic_' + name}))
        item_files('relic_' + name, parent='enhanced:block/latveria/relic_' + name)
        loot('relic_' + name)


# ---------------------------------------------------------------- the tapestry

def tapestry_picture():
    """The family picture, woven: a mother and her son hand in hand under a great tree, their wagon, the mountains
    of the old country, a sun and birds; a border of flowers and vines. 192 x 256 (32 pixels to a block)."""
    W, H = 192, 256
    S = 4
    im = Image.new('RGB', (W * S, H * S), (150, 112, 58))
    d = ImageDraw.Draw(im)
    sc = lambda *v: [int(round(x * S)) for x in v]
    # the field: a sky of old gold, paler to the horizon
    for y in range(18, 238):
        t = (y - 18) / 220.0
        col = mix((176, 138, 70), (226, 196, 128), min(1.0, t * 1.5)) if t < 0.66 else mix((150, 118, 60), (120, 92, 46), (t - 0.66) * 3)
        d.rectangle(sc(18, y, 174, y + 1), fill=col[:3])
    # the sun and its rays
    d.ellipse(sc(126, 34, 158, 66), fill=(244, 222, 150))
    d.ellipse(sc(131, 39, 153, 61), fill=(252, 238, 186))
    for a in range(0, 360, 30):
        x0, y0 = 142 + math.cos(math.radians(a)) * 19, 50 + math.sin(math.radians(a)) * 19
        x1, y1 = 142 + math.cos(math.radians(a)) * 27, 50 + math.sin(math.radians(a)) * 27
        d.line(sc(x0, y0, x1, y1), fill=(244, 222, 150), width=S * 2)
    # far mountains, then nearer ones
    d.polygon(sc(18, 150, 44, 96, 62, 124, 86, 84, 112, 132, 134, 100, 158, 136, 174, 118, 174, 170, 18, 170), fill=(168, 136, 84))
    for (mx, my) in ((44, 96), (86, 84), (134, 100)):
        d.polygon(sc(mx, my, mx - 7, my + 14, mx - 2, my + 11, mx + 2, my + 15, mx + 7, my + 13), fill=(238, 224, 188))
    d.polygon(sc(18, 172, 36, 138, 60, 160, 78, 146, 104, 168, 130, 150, 174, 174, 174, 190, 18, 190), fill=(134, 104, 58))
    # the ground with its rows
    d.rectangle(sc(18, 184, 174, 238), fill=(112, 86, 44))
    for i in range(7):
        d.arc(sc(-20 + i * 30, 182 + i % 2 * 6, 80 + i * 30, 214 + i % 2 * 6), 200, 340, fill=(92, 70, 36), width=S)
    # the tree: a trunk with two arms and a round crown of leaves
    d.polygon(sc(88, 196, 92, 150, 86, 120, 96, 118, 98, 148, 104, 120, 110, 122, 104, 152, 108, 196), fill=(84, 58, 30))
    d.line(sc(95, 190, 96, 150), fill=(110, 80, 42), width=S * 2)
    for (cx, cy, r) in ((96, 96, 30), (70, 106, 20), (122, 106, 20), (82, 78, 20), (112, 78, 20), (96, 66, 18)):
        d.ellipse(sc(cx - r, cy - r, cx + r, cy + r), fill=(104, 96, 44))
    rnd = random.Random(5)
    for _ in range(260):
        a, r = rnd.random() * math.tau, rnd.random() ** 0.5
        cx, cy = 96 + math.cos(a) * r * 46, 90 + math.sin(a) * r * 34
        col = rnd.choice(((132, 122, 52), (86, 82, 38), (150, 138, 60), (176, 150, 62)))
        d.ellipse(sc(cx - 3, cy - 2, cx + 3, cy + 2), fill=col)
    for _ in range(14):
        a, r = rnd.random() * math.tau, rnd.random() ** 0.5
        cx, cy = 96 + math.cos(a) * r * 40, 90 + math.sin(a) * r * 28
        d.ellipse(sc(cx - 3, cy - 3, cx + 3, cy + 3), fill=(196, 92, 50))
        d.ellipse(sc(cx - 1, cy - 2, cx + 1, cy), fill=(232, 150, 96))
    # birds
    for (bx, by) in ((40, 52), (56, 40), (30, 70), (160, 84)):
        d.arc(sc(bx - 6, by - 3, bx, by + 5), 200, 340, fill=(84, 58, 30), width=S)
        d.arc(sc(bx, by - 3, bx + 6, by + 5), 200, 340, fill=(84, 58, 30), width=S)
    # the family's wagon, small, at the left
    d.rectangle(sc(26, 176, 58, 194), fill=(150, 78, 44))
    d.pieslice(sc(26, 160, 58, 192), 180, 360, fill=(214, 190, 136))
    for x in (34, 42, 50):
        d.line(sc(x, 162, x, 176), fill=(170, 144, 96), width=S)
    d.rectangle(sc(38, 180, 46, 190), fill=(96, 60, 34))
    for wx in (32, 52):
        d.ellipse(sc(wx - 6, 190, wx + 6, 202), fill=(72, 50, 28))
        d.ellipse(sc(wx - 3, 193, wx + 3, 199), fill=(170, 138, 80))
    # the mother: a long dress, a shawl over her head and shoulders, one hand on her son's
    mx = 118
    d.polygon(sc(mx - 4, 152, mx + 6, 152, mx + 16, 222, mx - 14, 222), fill=(122, 44, 40))
    d.polygon(sc(mx - 2, 170, mx + 4, 170, mx + 9, 222, mx - 7, 222), fill=(150, 62, 50))
    for i in range(5):
        d.line(sc(mx - 12 + i * 6, 216, mx - 8 + i * 5, 178), fill=(98, 34, 34), width=S)
    d.rectangle(sc(mx - 14, 218, mx + 16, 222), fill=(206, 170, 86))
    d.polygon(sc(mx - 8, 140, mx + 10, 140, mx + 12, 170, mx - 10, 170), fill=(70, 96, 78))
    d.ellipse(sc(mx - 7, 120, mx + 9, 140), fill=(70, 96, 78))
    d.ellipse(sc(mx - 4, 124, mx + 6, 138), fill=(226, 184, 140))
    d.polygon(sc(mx - 7, 128, mx - 4, 122, mx + 6, 122, mx + 9, 128, mx + 6, 126, mx - 4, 126), fill=(52, 76, 60))
    d.point(sc(mx - 1, 130), fill=(60, 40, 30)); d.point(sc(mx + 3, 130), fill=(60, 40, 30))
    d.rectangle(sc(mx - 2, 129, mx - 1, 131), fill=(60, 40, 30)); d.rectangle(sc(mx + 3, 129, mx + 4, 131), fill=(60, 40, 30))
    d.line(sc(mx - 1, 135, mx + 3, 135), fill=(150, 80, 70), width=S)
    d.line(sc(mx - 9, 146, mx - 20, 168), fill=(70, 96, 78), width=S * 5)
    d.ellipse(sc(mx - 24, 165, mx - 17, 172), fill=(226, 184, 140))
    for i in range(4):
        d.line(sc(mx - 8 + i * 5, 168, mx - 9 + i * 5, 174), fill=(206, 170, 86), width=S)
    # the boy: a tunic and a small cloak, looking up at her
    bx = 86
    d.polygon(sc(bx - 7, 178, bx + 7, 178, bx + 9, 206, bx - 9, 206), fill=(54, 92, 70))
    d.rectangle(sc(bx - 8, 196, bx + 8, 199), fill=(206, 170, 86))
    d.rectangle(sc(bx - 6, 206, bx - 1, 222), fill=(84, 58, 30)); d.rectangle(sc(bx + 1, 206, bx + 6, 222), fill=(84, 58, 30))
    d.rectangle(sc(bx - 7, 219, bx - 1, 223), fill=(52, 36, 22)); d.rectangle(sc(bx + 1, 219, bx + 7, 223), fill=(52, 36, 22))
    d.ellipse(sc(bx - 7, 162, bx + 7, 178), fill=(226, 184, 140))
    d.pieslice(sc(bx - 8, 160, bx + 8, 176), 180, 360, fill=(70, 46, 26))
    d.rectangle(sc(bx + 1, 169, bx + 2, 171), fill=(60, 40, 30)); d.rectangle(sc(bx + 5, 169, bx + 6, 171), fill=(60, 40, 30))
    d.line(sc(bx + 7, 184, bx + 14, 170), fill=(54, 92, 70), width=S * 4)
    d.line(sc(bx - 7, 182, bx - 12, 198), fill=(54, 92, 70), width=S * 4)
    d.polygon(sc(bx - 9, 178, bx - 4, 178, bx - 12, 208, bx - 15, 204), fill=(122, 44, 40))
    # flowers in the grass
    for i in range(22):
        fx, fy = 22 + rnd.random() * 148, 204 + rnd.random() * 30
        if abs(fx - mx) < 18 or abs(fx - bx) < 12:
            continue
        d.line(sc(fx, fy, fx, fy + 6), fill=(86, 82, 38), width=S)
        col = rnd.choice(((232, 206, 120), (206, 104, 70), (240, 226, 190)))
        d.ellipse(sc(fx - 2.5, fy - 2.5, fx + 2.5, fy + 2.5), fill=col)
    # the border: a dark band, a gold line each side, a vine with flowers all round
    for (x0, y0, x1, y1) in ((0, 0, W, 18), (0, 238, W, H), (0, 0, 18, H), (174, 0, W, H)):
        d.rectangle(sc(x0, y0, x1, y1), fill=(86, 52, 30))
    d.rectangle(sc(2, 2, W - 3, H - 3), outline=(206, 170, 86), width=S)
    d.rectangle(sc(16, 16, W - 17, H - 17), outline=(206, 170, 86), width=S)

    def vine(points, flip):
        for i in range(len(points) - 1):
            (x0, y0), (x1, y1) = points[i], points[i + 1]
            d.line(sc(x0, y0, x1, y1), fill=(120, 124, 60), width=S)
        for i, (x, y) in enumerate(points):
            if i % 4 == 2:
                col = ((206, 104, 70), (232, 206, 120), (224, 150, 110))[(i // 4) % 3]
                for a in range(0, 360, 72):
                    px_, py_ = x + math.cos(math.radians(a)) * 3, y + math.sin(math.radians(a)) * 3
                    d.ellipse(sc(px_ - 2, py_ - 2, px_ + 2, py_ + 2), fill=col)
                d.ellipse(sc(x - 1.5, y - 1.5, x + 1.5, y + 1.5), fill=(250, 232, 160))
            elif i % 4 == 0:
                d.ellipse(sc(x - 3, y - 1.5 + flip, x + 3, y + 1.5 + flip), fill=(132, 140, 66))

    vine([(8 + i * 4, 9 + 3 * math.sin(i * 0.8)) for i in range(45)], -2)
    vine([(8 + i * 4, 247 + 3 * math.sin(i * 0.8)) for i in range(45)], 2)
    vine([(9 + 3 * math.sin(i * 0.8), 20 + i * 4) for i in range(55)], 0)
    vine([(183 + 3 * math.sin(i * 0.8), 20 + i * 4) for i in range(55)], 0)
    for (cx, cy) in ((9, 9), (183, 9), (9, 247), (183, 247)):
        d.rectangle(sc(cx - 6, cy - 6, cx + 6, cy + 6), fill=(122, 44, 40), outline=(206, 170, 86), width=S)
        d.ellipse(sc(cx - 3, cy - 3, cx + 3, cy + 3), fill=(232, 206, 120))
    small = im.resize((W, H), Image.LANCZOS).filter(ImageFilter.UnsharpMask(1, 60, 0))
    # the weave: warm the whole cloth, then the threads (each pixel a stitch, rows a little darker by turns)
    out = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    px, src = out.load(), small.load()
    rnd = random.Random(11)
    for y in range(H):
        for x in range(W):
            r, g, b = src[x, y]
            grey = (r * 0.5 + g * 0.4 + b * 0.1)
            r, g, b = r * 0.8 + grey * 0.24, g * 0.8 + grey * 0.17, b * 0.78 + grey * 0.08
            k = (0.93 if (x + y) % 2 else 1.03) * (0.96 if y % 4 == 3 else 1.0) + rnd.uniform(-0.035, 0.035)
            px[x, y] = (clamp(r * k), clamp(g * k), clamp(b * k), 255)
    # the hem's fringe on the last row
    for x in range(W):
        if x % 3 == 2:
            px[x, H - 1] = (60, 38, 24, 255)
    # the border's own colour beside the picture, for the cloth's edges
    for y in range(256):
        for x in range(192, 256):
            px[x, y] = (86 + rnd.randint(-6, 6), 54 + rnd.randint(-5, 5), 32 + rnd.randint(-4, 4), 255)
    out.save(TEX + 'tapestry.png')
    small.resize((W * 2, H * 2), Image.NEAREST).save('/tmp/tapestry_preview.png')
    out.crop((0, 0, W, H)).resize((W * 3, H * 3), Image.NEAREST).save('/tmp/tapestry_woven.png')
    icon = out.crop((0, 0, W, H)).resize((12, 16), Image.LANCZOS)
    it = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    it.paste(icon, (2, 0))
    it.save(ASSETS + 'textures/item/latveria_tapestry.png')


def tapestry():
    tapestry_picture()
    tex = 'enhanced:block/latveria/tapestry'
    variants = {}
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    for column in range(6):
        for row in range(8):
            u0, v0 = column * 2, (7 - row) * 2
            edge = {'uv': [13, 0, 13.125, 2], 'texture': '#t'}
            faces = {'north': {'uv': [u0, v0, u0 + 2, v0 + 2], 'texture': '#t'},
                     'south': {'uv': [13, 0, 15, 2], 'texture': '#t'},
                     'east': edge, 'west': edge, 'up': {'uv': [13, 0, 15, 0.125], 'texture': '#t'},
                     'down': {'uv': [13, 0, 15, 0.125], 'texture': '#t'}}
            name = 'tapestry_%d_%d' % (column, row)
            dump(MODELS + name + '.json', {'ambientocclusion': False, 'textures': {'t': tex, 'particle': tex},
                                           'elements': [{'from': [0, 0, 15], 'to': [16, 16, 16], 'faces': faces}]})
            for facing, y in rot.items():
                v = {'model': 'enhanced:block/latveria/' + name}
                if y:
                    v['y'] = y
                variants['column=%d,facing=%s,row=%d' % (column, facing, row)] = v
    dump(STATES + 'latveria_tapestry.json', {'variants': variants})
    item_files('latveria_tapestry', model_json={'parent': 'minecraft:item/generated',
                                               'textures': {'layer0': 'enhanced:item/latveria_tapestry'}})
    loot('latveria_tapestry')


# ---------------------------------------------------------------- the banner

def banner():
    rnd = random.Random(3)
    im = Image.new('RGBA', (32, 32), (0, 0, 0, 0))
    px = im.load()
    crest = ["............",
             ".....gg.....",
             "...gggggg...",
             ".....gg.....",
             "....g..g....",
             "............",
             "..s.ss.ss.s.",
             "..sssssssss.",
             "...sssssss..",
             "...sssdsss..",
             "...sssdsss..",
             "...sssssss..",
             "...sssssss..",
             "...ssdddss..",
             "...sdddds...",
             "..ssdddddss.",
             "..sssssssss.",
             "............",
             "..g......g..",
             "...gggggg...",
             "............",
             "............"]
    for y in range(30):
        for x in range(12):
            fold = 0.86 + 0.16 * (0.5 + 0.5 * math.sin(x * math.pi / 3 + 0.4))
            n = rnd.randint(-5, 5)
            c = shade((26 + n, 104 + n, 58 + n), fold)
            if x in (0, 11) or y == 0:
                c = shade((206, 170, 70), fold)
            elif x in (1, 10) and y % 2 == 0:
                c = shade((18, 76, 42), fold)
            if 4 <= y < 26:
                ch = crest[y - 4][x]
                if ch == 's':
                    c = shade((214, 220, 224), fold)
                elif ch == 'g':
                    c = shade((232, 196, 84), fold)
                elif ch == 'd':
                    c = shade((30, 60, 44), fold)
            # the swallow-tailed hem
            if y >= 26 and abs(x - 5.5) < (y - 25) * 1.2:
                continue
            if y >= 28 and c[0] < 100:
                c = shade((206, 170, 70), fold)
            px[x, y] = tuple(c[:3]) + (255,)
    # the rod: dark iron with gold ends (16..32, 0..4)
    for y in range(4):
        for x in range(16):
            c = (52, 54, 60) if 2 <= x <= 13 else (206, 170, 70)
            c = shade(c, 1.2 if y == 0 else 0.8 if y == 3 else 1.0)
            px[16 + x, y] = tuple(c[:3]) + (255,)
    im.save(TEX + 'banner.png')
    tex = 'enhanced:block/latveria/banner'
    k = 16.0 / 32
    cloth_front = {'uv': [0, 0, 12 * k, 30 * k], 'texture': '#t'}
    cloth_back = {'uv': [12 * k, 0, 0, 30 * k], 'texture': '#t'}
    side = {'uv': [0, 0, 0.5 * k, 30 * k], 'texture': '#t'}
    top = {'uv': [0, 0, 12 * k, 0.5 * k], 'texture': '#t'}
    rod = lambda w, h: {'uv': [16 * k, 0, (16 + w) * k, h * k], 'texture': '#t'}
    elements = [
        {'from': [2, -15, 12.5], 'to': [14, 15, 13], 'faces': {'north': cloth_front, 'south': cloth_back, 'east': side,
                                                             'west': side, 'up': top, 'down': top}},
        {'from': [0.5, 14, 12], 'to': [15.5, 15.5, 13.5], 'faces': {f: rod(15, 1.5) for f in ('north', 'south', 'up', 'down')}
            | {f: rod(1.5, 1.5) for f in ('east', 'west')}},
        {'from': [3, 14.4, 13.5], 'to': [4, 15.1, 16], 'faces': {f: rod(2.5, 0.7) for f in ('east', 'west', 'up', 'down')}},
        {'from': [12, 14.4, 13.5], 'to': [13, 15.1, 16], 'faces': {f: rod(2.5, 0.7) for f in ('east', 'west', 'up', 'down')}}]
    dump(MODELS + 'banner.json', {'parent': 'minecraft:block/block', 'ambientocclusion': False,
                                  'textures': {'t': tex, 'particle': tex}, 'elements': elements})
    dump(STATES + 'latveria_banner.json', facing_states({'': 'enhanced:block/latveria/banner'}))
    icon = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    icon.paste(im.crop((0, 0, 12, 30)).resize((6, 15), Image.LANCZOS), (5, 1))
    for x in range(3, 13):
        icon.putpixel((x, 0), (52, 54, 60, 255))
    icon.save(ASSETS + 'textures/item/latveria_banner.png')
    item_files('latveria_banner', model_json={'parent': 'minecraft:item/generated',
                                             'textures': {'layer0': 'enhanced:item/latveria_banner'}})
    loot('latveria_banner')
    im.resize((256, 256), Image.NEAREST).save('/tmp/banner_preview.png')


# ---------------------------------------------------------------- the lantern

def lantern():
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    px = im.load()
    iron, dark, glow, core = (58, 62, 70), (34, 36, 42), (70, 230, 120), (214, 255, 200)
    # the body's side (0,0)-(6,7)
    side = ["iiiiii",
            "dgggdi"[::-1],
            "igcgid",
            "igccgi",
            "igccgi",
            "igcgid",
            "iiiiii"]
    side[1] = "idgggi"
    key = {'i': iron, 'd': dark, 'g': glow, 'c': core}
    for y, row in enumerate(side):
        for x, ch in enumerate(row):
            px[x, y] = key[ch] + (255,)
    # the body's top and bottom (0,8)-(6,14)
    for y in range(6):
        for x in range(6):
            edge = x in (0, 5) or y in (0, 5)
            px[x, 8 + y] = (iron if edge else dark) + (255,)
    # the cap (8,0)-(12,2) and its top (8,8)-(12,12); the ring and the chain (13,0)-(16,8)
    for y in range(2):
        for x in range(4):
            px[8 + x, y] = (dark if y == 0 else iron) + (255,)
    for y in range(4):
        for x in range(4):
            px[8 + x, 8 + y] = (iron if (x in (0, 3) or y in (0, 3)) else dark) + (255,)
    for y in range(8):
        for x in range(3):
            px[13 + x, y] = ((iron if (x + y) % 2 == 0 else dark)) + (255,)
    im.save(TEX + 'lantern.png')
    tex = 'enhanced:block/latveria/lantern'
    f = lambda px0, py0, w, h: {'uv': [px0, py0, px0 + w, py0 + h], 'texture': '#t'}

    def model(dy, chain):
        els = [{'from': [5, dy, 5], 'to': [11, dy + 7, 11], 'faces': {**{s: f(0, 0, 6, 7) for s in ('north', 'south', 'east', 'west')},
                                                                      'up': f(0, 8, 6, 6), 'down': f(0, 8, 6, 6)}},
               {'from': [6, dy + 7, 6], 'to': [10, dy + 9, 10], 'faces': {**{s: f(8, 0, 4, 2) for s in ('north', 'south', 'east', 'west')},
                                                                         'up': f(8, 8, 4, 4)}},
               {'from': [7, dy + 9, 7], 'to': [9, dy + 10.5, 9], 'faces': {s: f(13, 0, 2, 1.5) for s in ('north', 'south', 'east', 'west', 'up')}}]
        if chain:
            els.append({'from': [7.5, dy + 10.5, 7.5], 'to': [8.5, 16, 8.5],
                        'faces': {s: f(13, 0, 1, 16 - dy - 10.5) for s in ('north', 'south', 'east', 'west')}})
        return {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'textures': {'t': tex, 'particle': tex},
                'elements': els}

    dump(MODELS + 'lantern.json', model(0, False))
    dump(MODELS + 'lantern_hanging.json', model(1, True))
    dump(STATES + 'latveria_lantern.json', {'variants': {
        'hanging=false': {'model': 'enhanced:block/latveria/lantern'},
        'hanging=true': {'model': 'enhanced:block/latveria/lantern_hanging'}}})
    item_files('latveria_lantern', parent='enhanced:block/latveria/lantern')
    loot('latveria_lantern')


if __name__ == '__main__':
    # (The statue, the relics, the tapestry and the banner are Doom's now: tools/doom/gen_latveria_doom.py draws them.)
    lantern()
    print('ok')
