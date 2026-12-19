"""Earth-828's citizens (3.26): the Hydra citizens' faces, in the retro-future clothes of the Fantastic Four's city.
Clothes (the grey, low-saturation pixels below the head) take a colour of the 1960s future, by their brightness."""
import colorsys, sys
from PIL import Image
SRC = 'src/main/resources/assets/enhanced/textures/entity/asgardian/hydra_citizen_%d.png'
OUT = 'src/main/resources/assets/enhanced/textures/entity/asgardian/future_citizen_%d.png'
PALETTE = [(0x2FA7A0, 0xF2E8D0), (0xE0A83A, 0x3A3A48), (0xE7745E, 0xF4EEE0), (0xEDEDEA, 0x3B8FD9),
           (0x8CC8EA, 0xFFFFFF), (0x8D9A45, 0x7E8A3D), (0xF1E4C3, 0xD9603B), (0x24406E, 0xF0C24A)]
def rgb(c): return ((c >> 16) & 255, (c >> 8) & 255, c & 255)
for i in range(8):
    im = Image.open(SRC % i).convert('RGBA'); px = im.load()
    main, accent = rgb(PALETTE[i][0]), rgb(PALETTE[i][1])
    for y in range(16, 64):
        for x in range(64):
            r, g, b, a = px[x, y]
            if a == 0: continue
            h, l, s = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
            red = r > 140 and g < 80 and b < 80
            reddish = (h < 0.025 or h > 0.93) and s > 0.2
            if s < 0.22 or red or reddish or (r > 120 and g < 90):
                col = accent if red else main
                k = 0.65 + 0.7 * l
                px[x, y] = tuple(min(255, int(c * k)) for c in col) + (a,)
    im.save(OUT % i)
print('ok')
