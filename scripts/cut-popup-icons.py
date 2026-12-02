#!/usr/bin/env python3
"""Cuts scripts/popup-icons-source.png (ten icons on a flat magenta background, five across and two down) into
popup/<name>.png: a transparent 128 x 128 square for each, the icon fitted to the square with an eight pixel margin.

Order, row by row: Info, Switch, Item, Run, Start Combat / Bag, Collection, Tasks, Storage, Battle page. The magenta is
keyed out, and the fringe where an antialiased dark outline met it is turned back into the outline's colour, so no pink
halo is left. The game scales each square to the exact pixel size when it draws it (see CrispImages), so it stays sharp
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
KEY = np.array([255, 0, 255], dtype=float)
CLEAR_BELOW = 110.0
OUTLINE = np.array([20, 20, 20], dtype=np.uint8)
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


def fitted(image, box):
    """Crops one icon and fits it, keeping its shape, into a transparent square with a margin."""
    crop = image.crop(box)
    room = SIZE - 2 * MARGIN
    scale = room / max(crop.width, crop.height)
    size = (max(1, round(crop.width * scale)), max(1, round(crop.height * scale)))
    small = crop.convert("RGBa").resize(size, Image.LANCZOS).convert("RGBA")
    square = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    square.paste(small, ((SIZE - size[0]) // 2, (SIZE - size[1]) // 2))
    return square


def main():
    image = keyed(Image.open(SOURCE))
    os.makedirs(OUT, exist_ok=True)
    for name, box in zip(ORDER, find_icons(image)):
        fitted(image, box).save(os.path.join(OUT, name + ".png"))
        print("wrote", name)


if __name__ == "__main__":
    main()
