#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Genera POR CODIGO la hoja B de texturas (calles y suelo, a color): 4 x 4 celdas repetibles de 256 px (1024 x 1024),
vista cenital plana. Sustituye al arte de IA mientras no exista; el orden de celdas es el de PROMPT_iso_texturas.md:
  1 asfalto  2 asfalto agrietado  3 asfalto mojado  4 adoquin
  5 banqueta de concreto  6 banqueta de losetas  7 bordillo  8 cruce peatonal
  9 pasto corto  10 pasto alto  11 tierra seca  12 lodo
  13 estacionamiento  14 gravilla  15 cancha  16 banqueta con pasto en las juntas
Todas son periodicas (ruido con borde envolvente), asi que encajan sin costuras.

USO:
  pip install pillow numpy scipy
  python tools/gen_iso_ground_textures.py tools/iso_art_sources/texturas_calles_suelo.png
"""
import sys

import numpy as np
from PIL import Image
from scipy import ndimage as ndi

N = 256
RNG = np.random.default_rng(20261128)


def noise(sigma, amp=1.0):
    """Ruido periodico 0 +- amp: el filtro envuelve los bordes."""
    a = RNG.standard_normal((N, N))
    a = ndi.gaussian_filter(a, sigma, mode="wrap")
    a /= max(1e-6, np.abs(a).max())
    return a * amp


def grain(amp):
    return RNG.standard_normal((N, N)) * amp


def rgb(base, *layers):
    out = np.zeros((N, N, 3)) + np.array(base, dtype=float)
    for layer in layers:
        out += layer[..., None]
    return out


def periodic_lines(mask_fn):
    y, x = np.mgrid[0:N, 0:N]
    return mask_fn(x, y)


def asphalt(base=(58, 60, 63)):
    return rgb(base, noise(1.2, 9), noise(8, 5), grain(4))


def asphalt_cracked():
    img = asphalt()
    crack = np.zeros((N, N))
    for _ in range(3):
        x, y = RNG.integers(0, N), RNG.integers(0, N)
        for _ in range(140):
            crack[y % N, x % N] = 1
            x += RNG.integers(-1, 2) + 1
            y += RNG.integers(-1, 2)
    crack = ndi.maximum_filter(crack, 2)
    img -= crack[..., None] * 30
    patch = ndi.gaussian_filter((noise(40) > 0.35).astype(float), 1.2, mode="wrap")
    img -= patch[..., None] * 14
    return img


def asphalt_wet():
    return asphalt((40, 43, 48)) + noise(14, 7)[..., None] + np.array([0, 0, 4])


def cobble():
    img = np.zeros((N, N, 3)) + np.array([112, 112, 108], dtype=float)
    size = 16
    for row in range(N // size):
        off = (row % 2) * (size // 2)
        for col in range(N // size):
            x0 = (col * size + off) % N
            shade = RNG.normal(0, 9)
            img[row * size:(row + 1) * size, :, :] += 0  # fila base
            xs = [(x0 + i) % N for i in range(size)]
            for dy in range(size):
                img[row * size + dy, xs, :] += shade
            for dy in range(size):
                img[row * size + dy, xs[0], :] -= 40
            img[row * size, xs, :] -= 40
    return img + grain(5)[..., None] + noise(6, 5)[..., None]


def sidewalk(joint=64):
    img = rgb((150, 148, 142), noise(2, 6), noise(18, 5), grain(3))
    for k in range(0, N, joint):
        img[k, :, :] -= 34
        img[:, k, :] -= 34
    return img


def tiles():
    img = rgb((140, 137, 130), noise(3, 6), grain(4))
    t = 32
    for r in range(N // t):
        for c in range(N // t):
            img[r * t:(r + 1) * t, c * t:(c + 1) * t, :] += RNG.normal(0, 7)
    for k in range(0, N, t):
        img[k, :, :] -= 30
        img[:, k, :] -= 30
    stain = ndi.gaussian_filter((noise(30) > 0.4).astype(float), 3, mode="wrap")
    return img - stain[..., None] * 18


def curb():
    img = asphalt()
    img[96:136, :, :] = rgb((178, 176, 170), noise(2, 6), grain(3))[96:136]
    img[96:99, :, :] -= 40
    img[133:136, :, :] -= 45
    return img


def crosswalk():
    img = asphalt()
    for k in range(0, N, 64):
        img[k + 16:k + 48, :, :] = rgb((205, 205, 198), noise(2, 8), grain(5))[k + 16:k + 48]
    return img


def grass(short=True):
    base = (82, 108, 58) if short else (96, 118, 62)
    img = rgb(base, noise(1.0, 12 if short else 20), noise(7, 9), grain(7 if short else 10))
    if short:
        dirt = (noise(2) > 0.62).astype(float)
        img = img * (1 - dirt[..., None] * 0.5) + np.array([110, 90, 62]) * dirt[..., None] * 0.5
    else:
        blades = (noise(0.8) > 0.55).astype(float)
        img += blades[..., None] * np.array([12, 14, 4])
    return img


def dirt():
    img = rgb((140, 118, 88), noise(1.5, 8), noise(10, 8), grain(5))
    peb = (grain(1) > 2.6).astype(float)
    peb = ndi.maximum_filter(peb, 3)
    return img + peb[..., None] * np.array([20, 20, 22])


def mud():
    return rgb((92, 72, 52), noise(6, 8), noise(1.5, 5), grain(3)) + (noise(14) > 0.3)[..., None] * 8


def parking():
    img = sidewalk(N // 2) + noise(10, 4)[..., None]
    img[:, 8:20, :] = rgb((205, 205, 198), noise(2, 8))[:, 8:20]
    return img


def gravel():
    img = rgb((128, 126, 122), noise(1.0, 14), grain(12))
    peb = (grain(1) > 2.3).astype(float)
    peb = ndi.maximum_filter(peb, 3)
    return img + peb[..., None] * 22 - (ndi.maximum_filter(peb, 5) - peb)[..., None] * 18


def court():
    img = rgb((74, 116, 88), noise(2, 5), noise(14, 5), grain(5))
    img[:, 120:128, :] = np.array([205, 205, 198]) + grain(5)[:, 120:128, None]
    return img


def sidewalk_grass():
    img = sidewalk()
    for k in range(0, N, 64):
        for line in (img[k - 1:k + 2, :, :], img[:, k - 1:k + 2, :]):
            pass
    g = grass()
    mask = np.zeros((N, N))
    for k in range(0, N, 64):
        mask[k - 2:k + 3, :] = 1
        mask[:, k - 2:k + 3] = 1
    mask = ndi.gaussian_filter(mask, 1.0, mode="wrap") * (noise(3) > -0.1)
    return img * (1 - mask[..., None]) + g * mask[..., None]


CELLS = [asphalt, asphalt_cracked, asphalt_wet, cobble, sidewalk, tiles, curb, crosswalk,
         grass, lambda: grass(False), dirt, mud, parking, gravel, court, sidewalk_grass]


def main(out):
    sheet = Image.new("RGB", (N * 4, N * 4))
    for k, fn in enumerate(CELLS):
        cell = np.clip(fn(), 0, 255).astype("uint8")
        sheet.paste(Image.fromarray(cell, "RGB"), ((k % 4) * N, (k // 4) * N))
    sheet.save(out)
    print(f"OK {out} {sheet.size}")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        print(__doc__)
        sys.exit(1)
    main(sys.argv[1])
