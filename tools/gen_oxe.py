"""O.X.E.'s laboratory (3.45): the golden serum's icon (the blue one's, its liquid turned to gold) and the hologram projector."""
from PIL import Image
import colorsys, math
A = 'src/main/resources/assets/enhanced/textures/'
im = Image.open(A + 'item/special_soldier_serum.png').convert('RGBA')
for y in range(16):
    for x in range(16):
        r, g, b, a = im.getpixel((x, y))
        h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
        if a and s > 0.3 and 0.45 < h < 0.72:
            # from amber in the shadow to pale gold in the light
            v = min(1.0, 0.55 + 0.5 * v)
            r, g, b = colorsys.hsv_to_rgb(0.105 + 0.045 * (1 - s), min(1.0, s * 1.05), v)
            im.putpixel((x, y), (round(r * 255), round(g * 255), round(b * 255), a))
im.save(A + 'item/sentry_serum.png')
top = Image.new('RGBA', (16, 16)); side = Image.new('RGBA', (16, 16))
for y in range(16):
    for x in range(16):
        d = math.hypot(x - 7.5, y - 7.5)
        n = (x * 7 + y * 13) % 3 * 3
        c = (255, 246, 196) if d < 1.6 else (242, 183, 5) if 4.4 < d < 5.6 else (120, 84, 16) if d < 4.4 and (x + y) % 2 == 0 else (30 + n, 32 + n, 38 + n)
        top.putpixel((x, y), c + (255,))
        side.putpixel((x, y), ((242, 183, 5) if y == 14 and x % 4 else (44 + n, 46 + n, 54 + n)) + (255,))
top.save(A + 'block/sentry_hologram_top.png'); side.save(A + 'block/sentry_hologram_side.png')
