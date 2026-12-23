#!/usr/bin/env python3
"""Draws the four healing-item pictures that Gielinor Go shows: small_salve, large_salve, revive and antidote.

Run from the repository root (needs Pillow):

    python3 scripts/gen-items.py

It writes one 32x32 PNG per item to src/main/resources/com/oveduumnakal/gielinorgo/items/<name>.png. The jar
pictures are not drawn here; cut-jar-icons.py makes them.

Everything is drawn here from polygons and rounded rectangles, at 4x size and averaged down (box filter, so nothing
leaks into the margin). The output is the same every run (no dates or random values), so the committed files only
change when this script does. The PNGs may be replaced by hand-made art of the same size (32x32, RGBA, a fully
transparent 1 px margin) with no code change.
"""
import os

from PIL import Image, ImageDraw

SIZE = 32
SCALE = 4
WHITE = (255, 255, 255, 255)
CLEAR_GLASS = (205, 228, 238, 190)

def px(*values):
    """Turns 32-unit drawing coordinates into 4x pixel coordinates."""
    return [v * SCALE for v in values]


def polygon(draw, points, fill):
    draw.polygon([(x * SCALE, y * SCALE) for x, y in points], fill=fill)


def shade(color, factor):
    """Makes a colour darker (below 1) or lighter (above 1)."""
    return tuple(max(0, min(255, int(c * factor))) for c in color[:3]) + (255,)


ITEMS_DIR = os.path.join(
    os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "com", "oveduumnakal",
    "gielinorgo", "items")


def draw_pot(body, liquid, cork):
    """Draws a round-bellied pot with a cork; a bigger body makes the Large salve."""
    big = Image.new("RGBA", (SIZE * SCALE, SIZE * SCALE), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)
    outline = shade(body, 0.45)
    d.rounded_rectangle(px(11.5, 3.5, 20.5, 9), radius=1 * SCALE, fill=outline)
    d.rounded_rectangle(px(5.5, 9.5, 26.5, 29.5), radius=8 * SCALE, fill=outline)
    d.rounded_rectangle(px(12.5, 4.5, 19.5, 9), radius=1 * SCALE, fill=cork)
    d.rounded_rectangle(px(6.5, 10.5, 25.5, 28.5), radius=7 * SCALE, fill=body)
    d.rounded_rectangle(px(8.5, 15, 23.5, 27), radius=5 * SCALE, fill=liquid)
    d.rectangle(px(8.5, 15, 23.5, 16), fill=shade(liquid, 1.3))
    shine = Image.new("RGBA", big.size, (0, 0, 0, 0))
    ImageDraw.Draw(shine).rounded_rectangle(px(8, 17, 10, 25), radius=1 * SCALE, fill=(255, 255, 255, 90))
    return Image.alpha_composite(big, shine)


def draw_vial(liquid, symbol):
    """Draws a tall thin vial with a cork and a coloured liquid; symbol draws on top, or is None."""
    big = Image.new("RGBA", (SIZE * SCALE, SIZE * SCALE), (0, 0, 0, 0))
    d = ImageDraw.Draw(big)
    outline = shade(liquid, 0.45)
    d.rounded_rectangle(px(13, 2.5, 19, 9), radius=1 * SCALE, fill=outline)
    d.rounded_rectangle(px(8.5, 8.5, 23.5, 30), radius=6 * SCALE, fill=outline)
    d.rounded_rectangle(px(13.5, 3, 18.5, 8.5), radius=1 * SCALE, fill=(150, 110, 70, 255))
    d.rounded_rectangle(px(9.5, 9.5, 22.5, 29), radius=5 * SCALE, fill=CLEAR_GLASS)
    d.rounded_rectangle(px(9.5, 15, 22.5, 29), radius=5 * SCALE, fill=liquid)
    d.rectangle(px(9.5, 15, 22.5, 16), fill=shade(liquid, 1.3))
    shine = Image.new("RGBA", big.size, (0, 0, 0, 0))
    ImageDraw.Draw(shine).rounded_rectangle(px(11, 12, 12.5, 26), radius=0.7 * SCALE, fill=(255, 255, 255, 110))
    big = Image.alpha_composite(big, shine)
    if symbol is not None:
        top = Image.new("RGBA", big.size, (0, 0, 0, 0))
        symbol(ImageDraw.Draw(top))
        big = Image.alpha_composite(big, top)

    return big


def vial_wing(d):
    polygon(d, [(22, 17), (29, 10), (30, 16), (27, 15), (29, 20), (25, 19), (26, 24), (22, 22)], WHITE)


def vial_cross(d):
    d.rectangle(px(14.5, 17.5, 17.5, 26.5), fill=WHITE)
    d.rectangle(px(11.5, 20.5, 20.5, 23.5), fill=WHITE)


ITEMS = [
    ("small_salve", lambda: draw_pot((176, 138, 96, 255), (96, 190, 90, 255), (150, 110, 70, 255))),
    ("large_salve", lambda: draw_pot((120, 96, 140, 255), (70, 140, 220, 255), (150, 110, 70, 255))),
    ("revive", lambda: draw_vial((226, 70, 96, 255), vial_wing)),
    ("antidote", lambda: draw_vial((70, 190, 170, 255), vial_cross)),
]


def write_items():
    """Writes the four healing-item pictures to the items folder."""
    os.makedirs(ITEMS_DIR, exist_ok=True)
    for name, make_item in ITEMS:
        make_item().resize((SIZE, SIZE), Image.BOX).save(os.path.join(ITEMS_DIR, name + ".png"), optimize=False)


def main():
    write_items()


if __name__ == "__main__":
    main()
