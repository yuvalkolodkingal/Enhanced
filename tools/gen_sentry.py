"""The Sentry's small art (3.37): the masks of his glowing eyes. (His four skins are the ones Eilon sent.)

    python3 tools/gen_sentry.py
"""
from pathlib import Path

from PIL import Image

ENTITY = Path(__file__).resolve().parent.parent / "src/main/resources/assets/enhanced/textures/entity"

GOLD = (255, 200, 60, 255)
SUN = (255, 246, 200, 255)
RIM = (255, 170, 30, 130)
WHITE = (255, 255, 255, 255)
PALE = (200, 200, 214, 110)


def mask(name, size, pixels):
    img = Image.new("RGBA", (size, size))
    for (x, y), colour in pixels.items():
        img.putpixel((x, y), colour)
    img.save(ENTITY / (name + ".png"))


# his look: the eyes themselves, and their light on the lids
mask("sentry_eyes", 64, {
    (9, 11): RIM, (10, 11): RIM, (13, 11): RIM, (14, 11): RIM,
    (9, 12): GOLD, (10, 12): SUN, (13, 12): SUN, (14, 12): GOLD,
})
# the Void of the film: two points of white in the black (its skin is twice as fine)
mask("sentry_void_eyes_mcu", 128, {
    (20, 24): WHITE, (27, 24): WHITE,
    (19, 24): PALE, (21, 24): PALE, (26, 24): PALE, (28, 24): PALE,
    (20, 23): PALE, (27, 23): PALE, (20, 25): PALE, (27, 25): PALE,
})
# the Void of the comics: his eyes are painted on the hat layer
mask("sentry_void_eyes_comics", 64, {
    (41, 12): WHITE, (42, 12): WHITE, (45, 12): WHITE, (46, 12): WHITE,
})
