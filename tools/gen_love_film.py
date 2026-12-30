"""Love (3.43): her look from Thor: Love and Thunder, drawn after the two pictures Yuval sent (our own pixel art).

Dark hair parted in the middle and tied back, war paint through her eyes, a torn purple denim vest over a green zipped
hoodie, a striped shirt with a green pendant, dark dotted leggings and brown boots with fur. Slim arms, no cape. The eyes
stand where textures/entity/love_eyes.png glows. Run from the repository root: python3 tools/gen_love_film.py
"""
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_storm as s  # noqa: E402  (the boxes of a slim skin, fill, px)

OUT = 'src/main/resources/assets/enhanced/textures/entity/suit/love_film.png'
s.rnd = random.Random(43)

SKIN = [(0xE2, 0xB4, 0x96), (0xD6, 0xA5, 0x87), (0xEC, 0xC2, 0xA6), (0xC2, 0x8E, 0x72)]
HAIR = [(0x33, 0x23, 0x1C), (0x27, 0x1A, 0x15), (0x45, 0x30, 0x26), (0x1C, 0x12, 0x0F)]
GREEN = [(0x1F, 0x96, 0x78), (0x19, 0x85, 0x6A), (0x2C, 0xAE, 0x8D), (0x12, 0x68, 0x53)]
PURPLE = [(0x5C, 0x2C, 0x6E), (0x4C, 0x23, 0x5D), (0x74, 0x3D, 0x86), (0x38, 0x18, 0x47)]
FRAY = (0x9A, 0x62, 0xA8)
NAVY = [(0x25, 0x28, 0x3C), (0x1E, 0x21, 0x33), (0x2E, 0x32, 0x49), (0x17, 0x19, 0x28)]
DOT = (0x9C, 0xA2, 0xBC)
BOOT = [(0x6E, 0x47, 0x33), (0x5F, 0x3B, 0x2A), (0x83, 0x58, 0x40), (0x3E, 0x26, 0x1B)]
LACE = (0xA2, 0x34, 0x34)
FUR = [(0xE6, 0xDA, 0xC4), (0xCF, 0xBE, 0xA2), (0xF4, 0xEC, 0xDC), (0xB4, 0xA0, 0x82)]
WHITE, ORANGE, YELLOW, BLUE, TAN = (0xF2, 0xEC, 0xE2), (0xE0, 0x7A, 0x58), (0xF0, 0xC4, 0x58), (0x9C, 0xB8, 0xC4), (0xD8, 0xB4, 0x90)
METAL, GEM = (0xC8, 0xC8, 0xCE), (0x36, 0xC2, 0x4A)
PAINT, BROW, LIPS = (0xA8, 0x5A, 0x48), (0x4A, 0x32, 0x28), (0xBE, 0x72, 0x68)
EYE_WHITE, IRIS = (0xF6, 0xF4, 0xF2), (0x5A, 0x70, 0x78)


def rows(im, box, colors, first):
    x0, y0, x1, _ = box
    for i, c in enumerate(colors):
        for x in range(x0, x1):
            s.px(im, x, y0 + first + i, c)


def head(im):
    f = s.head_faces()
    s.all_faces(f, im, HAIR, 0.3)
    s.fill(im, f['bottom'], SKIN, 0.1)
    s.fill(im, f['front'], SKIN, 0.08)
    x, y = f['front'][0], f['front'][1]
    for dx in range(8):  # the hairline, parted in the middle
        s.px(im, x + dx, y, HAIR[dx % 2])
    for dx in (0, 7):
        for dy in range(1, 4):
            s.px(im, x + dx, y + dy, HAIR[dy % 2])
    s.px(im, x + 1, y + 1, HAIR[0])
    s.px(im, x + 6, y + 1, HAIR[1])
    for dy in range(8):
        s.px(im, f['top'][0] + 3, dy, HAIR[2] if dy < 3 else (0x8A, 0x66, 0x54))
    s.px(im, x + 3, y, (0xA8, 0x80, 0x6A))
    for dx in (2, 5):
        for dy in (2, 5):
            s.px(im, x + dx, y + dy, PAINT)  # the paint above and below each eye
        s.px(im, x + dx, y + 3, BROW)
        s.px(im, x + dx, y + 4, IRIS)
    s.px(im, x + 1, y + 3, BROW)
    s.px(im, x + 6, y + 3, BROW)
    s.px(im, x + 1, y + 4, EYE_WHITE)
    s.px(im, x + 6, y + 4, EYE_WHITE)
    s.px(im, x + 3, y + 5, SKIN[1])
    s.px(im, x + 4, y + 5, SKIN[3])
    s.px(im, x + 3, y + 6, LIPS)
    s.px(im, x + 4, y + 6, LIPS)
    for side, near in ((f['right'], 7), (f['left'], 0)):  # the cheek, the ear, the hair pulled back over it
        step = -1 if near else 1
        for dy in range(3, 8):
            for i in range(3 if dy > 3 else 2):
                s.px(im, side[0] + near + step * i, side[1] + dy, SKIN[1] if (i, dy) != (2, 5) else SKIN[3])
    for dx in range(2, 6):  # what is tied at the back
        s.px(im, f['back'][0] + dx, f['back'][1] + 3, HAIR[3])


def body(im):
    f = s.body_faces()
    s.all_faces(f, im, GREEN, 0.2)
    s.fill(im, f['bottom'], NAVY, 0.1)
    for box in s.side_boxes(f):
        rows(im, box, [GREEN[3], WHITE, ORANGE, TAN, YELLOW], 7)
    x, y = f['front'][0], f['front'][1]
    for dy in range(7):  # the zip, open at the neck: the shirt and the pendant
        s.px(im, x + 4, y + dy, GREEN[3])
    for dx, c in ((2, GREEN[2]), (3, SKIN[1]), (4, SKIN[0]), (5, GREEN[2])):
        s.px(im, x + dx, y, c)
    for dx, c in ((2, GREEN[2]), (3, GEM), (4, METAL), (5, GREEN[2])):
        s.px(im, x + dx, y + 1, c)
    s.px(im, x + 3, y + 2, YELLOW)
    s.px(im, x + 4, y + 2, ORANGE)
    s.px(im, x + 4, y + 3, METAL)
    # the vest hangs open over it (the jacket layer)
    v = s.body_faces(16)
    for name in ('right', 'left', 'back'):
        x0, y0, x1, _ = v[name]
        s.fill(im, (x0, y0, x1, y0 + 9), PURPLE, 0.3)
        for i in range(x0, x1):
            if i % 2:
                s.px(im, i, y0 + 9, FRAY if i % 3 else PURPLE[3])
            s.px(im, i, y0 + 7, PURPLE[3])
    s.fill(im, (v['top'][0], v['top'][1], v['top'][0] + 2, v['top'][3]), PURPLE, 0.2)
    s.fill(im, (v['top'][2] - 2, v['top'][1], v['top'][2], v['top'][3]), PURPLE, 0.2)
    x, y = v['front'][0], v['front'][1]
    for dy in range(9):
        for dx in (0, 1, 6, 7):
            if dy < 7 or dx in (0, 7):
                s.px(im, x + dx, y + dy, PURPLE[2] if dx in (1, 6) else PURPLE[dy % 3 == 1])
    s.px(im, x + 1, y + 3, METAL)
    s.px(im, x + 6, y + 3, METAL)
    x, y = v['back'][0], v['back'][1]
    for dy, (a, b) in enumerate(((1, 7), (1, 7), (2, 7), (2, 6), (2, 6), (3, 6), (3, 5))):  # her long hair
        for dx in range(a, b):
            s.px(im, x + dx, y + dy, HAIR[(dx + dy) % 3])


def arms(im):
    for base, over in ((s.rarm_faces(), s.rarm_faces(16)), (s.larm_faces(), s.larm_faces(16))):
        s.all_faces(base, im, GREEN, 0.22)
        s.fill(im, base['bottom'], SKIN, 0.1)
        for i, box in enumerate(s.side_boxes(base)):
            rows(im, box, [GREEN[3], SKIN[0], SKIN[1]], 9)
        s.fill(im, over['top'], PURPLE, 0.2)
        for box in s.side_boxes(over):
            s.fill(im, (box[0], box[1], box[2], box[1] + 2), PURPLE, 0.2)
            for x in range(box[0], box[2]):
                if x % 2:
                    s.px(im, x, box[1] + 2, FRAY)


def legs(im):
    for base, over in ((s.rleg_faces(), s.rleg_faces(16)), (s.lleg_faces(), s.lleg_faces(-16))):
        s.all_faces(base, im, NAVY, 0.2)
        s.fill(im, base['bottom'], [BOOT[3]], 0)
        for box in s.side_boxes(base):
            x0, y0, x1, y1 = box
            for y in range(y0, y0 + 7):
                for x in range(x0, x1):
                    if (x * 3 + y * 5) % 11 == 0:
                        s.px(im, x, y, DOT)
            s.fill(im, (x0, y0 + 7, x1, y1), BOOT, 0.25)
            rows(im, box, [BOOT[3]], 11)
            for x in range(x0, x1):  # the fur round the top of the boot
                s.px(im, x, y0 + 7, FUR[x % 2])
        for box in s.side_boxes(over):
            for x in range(box[0], box[2]):
                s.px(im, x, box[1] + 7, FUR[(x + 1) % 3])
                if x % 2:
                    s.px(im, x, box[1] + (6 if x % 4 == 1 else 8), FUR[3 if x % 4 == 3 else 2])
        x0, y0 = base['front'][0], base['front'][1]
        for dy in (8, 10):
            s.px(im, x0 + 1, y0 + dy, LACE)
            s.px(im, x0 + 2, y0 + dy, LACE)


if __name__ == '__main__':
    im = s.new()
    head(im)
    body(im)
    arms(im)
    legs(im)
    im.save(OUT)
