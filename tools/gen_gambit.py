"""Gambit's art (3.31): his skins (the ones Eilon sent, as they are, in RGBA), the playing card and the two staffs.

    python3 tools/gen_gambit.py [classic.png [comics.png]]     (without a skin only the items are drawn)
"""
import json
import random
import sys
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/enhanced"
ITEMS = ASSETS / "textures/item"
MODELS = ASSETS / "models/item"

CARD = """
................
...oooooooooo...
..owwwwwwwwwwo..
..owpwwwwwwwwo..
..owpwwppwwwwo..
..owwwppppwwwo..
..owwppppppwwo..
..owppppppppwo..
..owppppppppwo..
..owpppddpppwo..
..owwpwddwpwwo..
..owwwwddwwpwo..
..owwwddddwpwo..
..owwwwwwwwwwo..
...oooooooooo...
................
"""
CARD_COLORS = {".": (0, 0, 0, 0), "o": (122, 40, 168, 255), "w": (255, 246, 255, 255), "p": (224, 62, 200, 255),
               "d": (150, 34, 160, 255)}


def card():
    img = Image.new("RGBA", (16, 16))
    for y, line in enumerate(CARD.strip().split("\n")):
        for x, c in enumerate(line):
            img.putpixel((x, y), CARD_COLORS[c])
    return img


def staff_texture(charged):
    """32x32: the shaft in columns 0-7, the caps in 8-15, the grip in 16-23, the crackle of the charge in 24-31."""
    rnd = random.Random(31)
    img = Image.new("RGBA", (32, 32))
    ramps = {
        False: {"shaft": [(98, 104, 116), (150, 158, 172), (206, 214, 226), (150, 158, 172)],
                "cap": [(70, 74, 86), (112, 118, 132), (240, 244, 250), (112, 118, 132)],
                "grip": [(52, 30, 50), (84, 44, 78), (112, 60, 102), (84, 44, 78)]},
        True: {"shaft": [(196, 50, 190), (240, 110, 226), (255, 226, 255), (240, 110, 226)],
               "cap": [(150, 50, 220), (214, 110, 250), (255, 255, 255), (214, 110, 250)],
               "grip": [(120, 26, 140), (176, 48, 180), (224, 90, 214), (176, 48, 180)]},
    }[charged]
    for part, left in (("shaft", 0), ("cap", 8), ("grip", 16)):
        for y in range(32):
            for x in range(8):
                r, g, b = ramps[part][x % 4]
                n = rnd.randint(-7, 7) - (22 if part == "grip" and (y + x // 2) % 4 == 0 else 0)
                img.putpixel((left + x, y), tuple(max(0, min(255, v + n)) for v in (r, g, b)) + (255,))
    x = 27
    for y in range(32):
        x = max(24, min(31, x + rnd.choice((-1, 0, 1))))
        img.putpixel((x, y), (255, 240, 255, 255))
        if rnd.random() < 0.6:
            img.putpixel((24 + (x - 24 + rnd.choice((2, 3, 5))) % 8, y), (255, 120, 235, 255))
    return img


def box(half, y0, y1, u):
    """A square bar round the staff's axis (x = z = 8); its faces take four pixels of the texture's column at u."""
    h = min(16, (y1 - y0) / 2.75)
    side = {"uv": [u / 2, 0, u / 2 + 2, round(h, 2)], "texture": "#0"}
    end = {"uv": [u / 2, 0, u / 2 + 2, 2], "texture": "#0"}
    faces = {f: dict(side) for f in ("north", "south", "east", "west")}
    faces.update(up=dict(end), down=dict(end))
    return {"from": [8 - half, y0, 8 - half], "to": [8 + half, y1, 8 + half], "faces": faces}


def staff_model(name, charged):
    elements = [box(0.55, -13, 29, 0), box(0.85, -14, -10, 8), box(0.85, 26, 30, 8), box(0.75, -4, -3, 8),
                box(0.75, 19, 20, 8), box(0.7, 3, 13, 16)]
    if charged:
        shell = box(1.05, -14.5, 30.5, 24)
        for f in ("north", "south", "east", "west"):
            shell["faces"][f]["uv"] = [12, 0, 16, 16]
        del shell["faces"]["up"], shell["faces"]["down"]
        elements.append(shell)
    hand = {"rotation": [30, 0, 0], "translation": [0, 1.5, 0], "scale": [0.8, 0.8, 0.8]}
    first = {"rotation": [-25, 0, 25], "translation": [0, 3, -1], "scale": [0.6, 0.6, 0.6]}
    model = {
        "credit": "Enhanced: Gambit's staff (tools/gen_gambit.py)",
        "textures": {"0": f"enhanced:item/{name}", "particle": f"enhanced:item/{name}"},
        "elements": elements,
        "display": {
            "thirdperson_righthand": hand,
            "thirdperson_lefthand": hand,
            "firstperson_righthand": first,
            "firstperson_lefthand": {**first, "rotation": [-25, 0, -25]},
            "gui": {"rotation": [0, 0, -45], "translation": [0, 0, 0], "scale": [0.46, 0.46, 0.46]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
            "fixed": {"rotation": [0, 0, -45], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
        },
    }
    (MODELS / f"{name}.json").write_text(json.dumps(model, indent=2) + "\n")


def main():
    for path, look in zip(sys.argv[1:], ("classic", "comics")):
        skin = Image.open(path).convert("RGBA")
        assert skin.size == (64, 64)
        skin.save(ASSETS / f"textures/entity/suit/gambit_{look}.png")
    card().save(ITEMS / "playing_card.png")
    (MODELS / "playing_card.json").write_text(json.dumps(
        {"parent": "minecraft:item/generated", "textures": {"layer0": "enhanced:item/playing_card"}}, indent=2) + "\n")
    for name, charged in (("gambit_staff", False), ("gambit_staff_charged", True)):
        staff_texture(charged).save(ITEMS / f"{name}.png")
        staff_model(name, charged)


if __name__ == "__main__":
    main()
