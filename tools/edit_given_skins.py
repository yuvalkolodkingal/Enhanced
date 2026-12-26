"""The small changes Yuval asked for (3.38.2) in the skin files he gave: colours only, the drawings stay as they are.

    python3 tools/edit_given_skins.py <apocalypse film.png> <quicksilver comics.png> <doom comics.png>
"""
import colorsys
import os
import sys

from PIL import Image

SUIT = os.path.join(os.path.dirname(__file__), "..", "src/main/resources/assets/enhanced/textures/entity/suit")
# x, y, w, h of the legs and their overlays
LEGS = [(0, 16, 16, 32), (0, 48, 16, 16), (16, 48, 16, 16)]


def in_legs(x, y):
    return any(a <= x < a + w and b <= y < b + h for a, b, w, h in LEGS)


def shift(rgb, hue=0.0, sat=1.0, val=1.0):
    h, s, v = colorsys.rgb_to_hsv(*(c / 255 for c in rgb))
    return tuple(round(c * 255) for c in colorsys.hsv_to_rgb((h + hue) % 1, min(1, s * sat), min(1, v * val)))


def edit(src, name, change):
    im = Image.open(src).convert("RGBA")
    for y in range(64):
        for x in range(64):
            r, g, b, a = im.getpixel((x, y))
            im.putpixel((x, y), (*change(x, y, (r, g, b)), 255) if a else (0, 0, 0, 0))
    im.save(os.path.join(SUIT, name + ".png"))


def film(x, y, c):
    r, g, b = c
    if y < 16 or b <= r + 8:
        return c  # the head and the hands
    if in_legs(x, y):
        # the trousers: the light panels a darker steel, the rest nearer to black
        return shift(c, 0, 0.75, 0.68) if max(c) > 120 else shift(c, 0, 0.9, 0.85)
    return shift(c, 0, 0.88, 0.96)


def comics(x, y, c):
    r, g, b = c
    return shift(c, 0.012, 0.95, 0.86) if y >= 16 and b > r + 40 else c


def doom(x, y, c):
    r, g, b = c
    if g > r + 5 and g > b + 5:
        return shift(c, -0.015, 0.95, 1.14)  # the cloth a little lighter and warmer
    if max(c) - min(c) < 8 and max(c) > 100:
        return round(r * 0.93), round(g * 0.95), min(255, round(b * 0.99))  # the iron a little darker and colder
    return c


if __name__ == "__main__":
    edit(sys.argv[1], "quicksilver_apocalypse", film)
    edit(sys.argv[2], "quicksilver_comics", comics)
    edit(sys.argv[3], "doctor_doom_comics", doom)
