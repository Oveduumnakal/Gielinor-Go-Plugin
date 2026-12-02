#!/usr/bin/env python3
"""Cuts scripts/popup-icons-source.png (ten icons on a flat magenta background, five across and two down) into
popup/<name>.png: a transparent 128 x 128 square for each, the icon fitted to the square with an eight pixel margin.

Order, row by row: Info, Switch, Item, Run, Start Combat / Bag, Collection, Tasks, Storage, Battle page. The magenta is
keyed out, and the fringe where an antialiased dark outline met it is turned back into the outline's colour, so no pink
halo is left. The Info picture keeps only the navy "i" of its plaque, on a cream halo with a dark outline, because a
round plaque inside a round bubble looks like a circle in a circle. Every picture is scaled to fit a circle as well as
a square, so a picture with corners (the crossed swords) stays inside the bubble. The game scales each square to the exact pixel size when it draws it (see CrispImages), so it stays sharp
at any window size. Offline and repeatable:
    python3 scripts/cut-popup-icons.py
Needs Pillow, numpy and scipy.
"""
import os

import numpy as np
from PIL import Image
from scipy import ndimage

HERE = os.path.dirname(os.path.abspath(__file__))
SOURCE = os.path.join(HERE, "popup-icons-source.png")
OUT = os.path.join(HERE, "..", "src", "main", "resources", "com", "oveduumnakal", "gielinorgo", "popup")
SIZE = 128
MARGIN = 8
FIT_RADIUS = 58
KEY = np.array([255, 0, 255], dtype=float)
CLEAR_BELOW = 110.0
OUTLINE = np.array([20, 20, 20], dtype=np.uint8)
HALO = (244, 232, 196)
HALO_GROW = 7
OUTLINE_GROW = 4
ORDER = ["info", "switch", "item", "run", "combat", "bag", "collection", "tasks", "storage", "battle"]


def keyed(image):
    """Returns RGBA with the magenta made transparent and the pink fringe round the icons turned dark."""
    rgb = np.array(image.convert("RGB"))
    distance = np.sqrt(((rgb.astype(float) - KEY) ** 2).sum(axis=2))
    background = distance < CLEAR_BELOW
    background = ndimage.binary_opening(background, iterations=1) | (distance < CLEAR_BELOW / 2)
    near = ndimage.binary_dilation(background, iterations=3) & ~background
    pink = (rgb[:, :, 0].astype(int) - rgb[:, :, 1] > 45) & (rgb[:, :, 2].astype(int) - rgb[:, :, 1] > 45)
    rgb[near & pink] = OUTLINE
    alpha = np.where(background, 0, 255).astype(np.uint8)
    alpha = ndimage.gaussian_filter(alpha.astype(float), 0.6).astype(np.uint8)
    return Image.fromarray(np.dstack([rgb, alpha]), "RGBA")


def find_icons(image):
    """Finds the ten icons: each is one blob of painted pixels, taken row by row and left to right."""
    painted = np.array(image.getchannel("A")) > 128
    labels, count = ndimage.label(ndimage.binary_dilation(painted, iterations=8))
    boxes = []
    for index in range(1, count + 1):
        ys, xs = np.where((labels == index) & painted)
        if len(ys) > 4000:
            boxes.append((xs.min(), ys.min(), xs.max() + 1, ys.max() + 1))

    middle = image.height / 2
    boxes.sort(key=lambda box: ((box[1] + box[3]) / 2 > middle, box[0]))
    if len(boxes) != len(ORDER):
        raise SystemExit("expected %d icons, found %d" % (len(ORDER), len(boxes)))

    return boxes


def info_glyph(source, box):
    """Cuts the navy "i" out of the Info plaque and gives it a cream halo and a dark outline."""
    rgb = np.array(source.convert("RGB").crop(box)).astype(int)
    navy = (rgb[:, :, 2] - rgb[:, :, 0] > 18) & (rgb[:, :, 0] < 90) & (rgb[:, :, 2] < 150)
    labels, count = ndimage.label(ndimage.binary_dilation(navy, iterations=3))
    sizes = ndimage.sum(navy, labels, range(1, count + 1))
    keep = np.isin(labels, [i + 1 for i, size in enumerate(sizes) if size > 0.2 * max(sizes)])
    glyph = navy & keep
    halo = ndimage.binary_dilation(glyph, iterations=HALO_GROW)
    outline = ndimage.binary_dilation(halo, iterations=OUTLINE_GROW)
    out = np.zeros(glyph.shape + (4,), dtype=np.uint8)
    out[outline] = (*OUTLINE, 255)
    out[halo] = (*HALO, 255)
    out[glyph] = (24, 38, 70, 255)
    return Image.fromarray(out, "RGBA")


def reach(image):
    """Gives the farthest distance of any painted pixel from the middle of the picture, in pixels."""
    ys, xs = np.where(np.array(image.getchannel("A")) > 128)
    return float(np.hypot(xs - image.width / 2, ys - image.height / 2).max())


def fitted(crop):
    """Fits an icon, keeping its shape, into a transparent square with a margin, and inside a circle."""
    box = crop.getbbox()
    crop = crop.crop(box)
    room = SIZE - 2 * MARGIN
    scale = room / max(crop.width, crop.height)
    scale = min(scale, FIT_RADIUS / reach(crop))
    size = (max(1, round(crop.width * scale)), max(1, round(crop.height * scale)))
    small = crop.convert("RGBa").resize(size, Image.LANCZOS).convert("RGBA")
    square = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    square.paste(small, ((SIZE - size[0]) // 2, (SIZE - size[1]) // 2))
    return square


def main():
    source = Image.open(SOURCE)
    image = keyed(source)
    os.makedirs(OUT, exist_ok=True)
    for name, box in zip(ORDER, find_icons(image)):
        crop = info_glyph(source, box) if name == "info" else image.crop(box)
        fitted(crop).save(os.path.join(OUT, name + ".png"))
        print("wrote", name)


if __name__ == "__main__":
    main()
