#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Empaqueta la hoja de texturas de paredes y techos (4 x 4 celdas, grises) en UNA hoja WebP para el juego.

Cada celda se vuelve repetible (se recorta a un número entero de periodos del patron o se mezcla con su
version desplazada), se reduce a CELL x CELL y se convierte en una capa RGBA de relieve: negro translucido donde la textura es mas oscura que su media y blanco
translucido donde es mas clara. Se dibuja con la mezcla normal (SrcOver) sobre el color de cada edificio, asi
respeta el desvanecido del techo (una mezcla Modulate dejaba el edificio negro al entrar; ver IsoTextureArt.kt).

USO:
  pip install pillow numpy
  python tools/pack_iso_textures.py tools/iso_art_sources/texturas_paredes_techos.png \
      app/src/main/assets/SPRITES/TEXTURES/paredes_techos_sheet.webp

Orden de celdas (fila a fila): 0 ladrillo, 1 concreto, 2 aplanado, 3 paneles, 4 lamina, 5 bloque, 6 escuela,
7 departamentos, 8 gravilla, 9 concreto con juntas, 10 lamina de techo, 11 teja, 12-15 detalles de fachada.
"""
import os
import sys

import numpy as np
from PIL import Image

CELL = 48
GRID = 4
GAIN = 1.35
DARK_ALPHA = 2.2
LIGHT_ALPHA = 1.1
# celdas con patron regular: se recortan a periodos enteros; celdas sin estructura: se mezclan con su version desplazada
PERIODIC = {0: "xy", 5: "xy", 4: "x", 10: "y", 11: "xy", 3: "x", 1: "xy", 9: "xy"}
BLEND = {2, 8}


def best_period(gray, axis, lo=24, hi=170):
    a = gray if axis == "x" else gray.T
    n = a.shape[1]
    best, best_err = None, 1e18
    for p in range(lo, min(hi, n // 2)):
        err = np.abs(a[:, : n - p] - a[:, p:]).mean()
        if err < best_err:
            best, best_err = p, err
    return best


def crop_periods(img, mode):
    arr = np.array(img.convert("L"), dtype=float)
    w, h = img.size
    box = [0, 0, w, h]
    if "x" in mode:
        p = best_period(arr, "x")
        if p:
            box[2] = (w // p) * p
    if "y" in mode:
        p = best_period(arr, "y")
        if p:
            box[3] = (h // p) * p
    return img.crop(tuple(box))


def blend_seamless(img):
    a = np.array(img.convert("L"), dtype=float)
    h, w = a.shape
    rolled = np.roll(np.roll(a, w // 2, axis=1), h // 2, axis=0)
    wx = 1 - np.abs(np.linspace(-1, 1, w))
    wy = 1 - np.abs(np.linspace(-1, 1, h))
    mask = np.outer(wy, wx)
    return Image.fromarray(np.clip(a * mask + rolled * (1 - mask), 0, 255).astype("uint8"))


def relief(img):
    a = np.array(img.convert("L").resize((CELL, CELL), Image.LANCZOS), dtype=float)
    d = (a - a.mean()) * GAIN
    alpha = np.where(d < 0, -d / 255.0 * DARK_ALPHA, d / 255.0 * LIGHT_ALPHA)
    rgb = np.where(d < 0, 0, 255)
    out = np.stack([rgb, rgb, rgb, np.clip(alpha, 0, 1) * 255], axis=-1)
    return Image.fromarray(out.astype("uint8"), "RGBA")


def main(src, out):
    sheet = Image.open(src).convert("L")
    w, h = sheet.size
    cw, ch = w / GRID, h / GRID
    atlas = Image.new("RGBA", (CELL * GRID, CELL * GRID), (0, 0, 0, 0))
    for k in range(GRID * GRID):
        r, c = divmod(k, GRID)
        cell = sheet.crop((round(c * cw), round(r * ch), round((c + 1) * cw), round((r + 1) * ch)))
        if k in PERIODIC:
            cell = crop_periods(cell, PERIODIC[k])
        elif k in BLEND:
            cell = blend_seamless(cell)
        atlas.paste(relief(cell), (c * CELL, r * CELL))
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    atlas.save(out, "WEBP", lossless=True)
    print(f"OK {out} {atlas.size}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print(__doc__)
        sys.exit(1)
    main(sys.argv[1], sys.argv[2])
