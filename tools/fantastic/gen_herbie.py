"""H.E.R.B.I.E.'s skin (3.26.3): Eilon's First Steps HERBIE skin (herbie_src.png), changed a little as he asked:
its blue turned a touch toward teal and made brighter, the white body a shade warmer, and the eyes' yellow brighter."""
import colorsys
import os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "../../src/main/resources/assets/enhanced/textures/entity/fantastic/herbie.png")

im = Image.open(os.path.join(HERE, "..", "redrawn", "herbie.png")).convert("RGBA")
px = im.load()
for y in range(im.height):
    for x in range(im.width):
        r, g, b, a = px[x, y]
        if a == 0:
            continue
        h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
        if s > 0.35 and 0.5 < h < 0.7:          # the blue
            h -= 0.04
            v = min(1.0, v * 1.12)
        elif s > 0.35 and 0.1 < h < 0.2:        # the eyes' yellow
            v = min(1.0, v * 1.15)
            s = min(1.0, s * 1.1)
        elif s < 0.12 and v > 0.7:              # the white shell
            r2, g2, b2 = colorsys.hsv_to_rgb(0.1, 0.05, v)
            px[x, y] = (int(r2 * 255), int(g2 * 255), int(b2 * 255), a)
            continue
        r2, g2, b2 = colorsys.hsv_to_rgb(h % 1.0, s, v)
        px[x, y] = (int(r2 * 255), int(g2 * 255), int(b2 * 255), a)
im.save(OUT)
print("wrote", OUT)
