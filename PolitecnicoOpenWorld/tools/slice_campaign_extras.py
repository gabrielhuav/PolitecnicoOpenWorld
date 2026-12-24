#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Corta las hojas de PROMPT_GPT_ASSETS_EXTRA.md que no son personajes isometricos (esos van con
slice_iso_actor.py character). Detecta cada figura por silueta y descarta las motas sueltas.

  objetos  -> assets/SPRITES/OBJECTS/<nombre>.webp      256x256, el lado mayor ocupa 240 px, centrado
  muebles  -> assets/SPRITES/FURNITURE/<nombre>.webp    recorte justo, ancho = 2 px por pixel de InteriorIso
                                                        (160 px los de 1 baldosa, 240 px los de 2)
  prankedy -> assets/SPRITES/ZOMBIE/PRANKEDY/z_walk_N.webp  512x512, pies en y=496, mirando a la DERECHA
                                                        (el juego espejea cuando !facingRight)

USO (desde PolitecnicoOpenWorld/):
  pip install pillow numpy scipy
  python tools/slice_campaign_extras.py <carpeta con las hojas> [app/src/main/assets]
"""
import os
import sys

import numpy as np
from PIL import Image
from scipy import ndimage as ndi

ALPHA_MIN = 25
MIN_BLOB = 1500

OBJECTS = {
    "objetos_comida_sheet.png": ["pizza", "refresco", "agua", "suero", "venda", "botiquin"],
    "objetos_materiales_sheet.png": ["tablones", "ramas", "gasolina", "municion", "arma_blanca", "arma_fuego"],
    "objetos_campamento_sheet.png": ["contenedor", "fogata", "trampa", "barril", "huerto", "valla"],
}
FURNITURE = {
    "muebles_dobles_iso_sheet.png": (240, ["cama", "mesa", "mostrador", "camilla"]),
    "muebles_sencillos_iso_sheet.png": (160, ["estante", "cocina", "grifo", "inodoro", "armario", "banco", "generador"]),
}
WALK_H, WALK_FEET, WALK_CANVAS = 379, 496, 512


def pieces(path, expected):
    """Figuras en orden de lectura (por filas, de izquierda a derecha), sin motas."""
    arr = np.array(Image.open(path).convert("RGBA"))
    lab, n = ndi.label(arr[:, :, 3] > ALPHA_MIN, np.ones((3, 3)))
    boxes = ndi.find_objects(lab)
    sizes = ndi.sum(lab > 0, lab, range(1, n + 1))
    big = [(boxes[i], i + 1) for i in range(n) if sizes[i] >= MIN_BLOB]
    if len(big) != expected:
        raise SystemExit(f"{os.path.basename(path)}: se esperaban {expected} figuras y hay {len(big)}")
    big.sort(key=lambda b: (b[0][0].start + b[0][0].stop) / 2)
    rows, prev = [], None
    for b in big:
        mid = (b[0][0].start + b[0][0].stop) / 2
        if prev is None or mid - prev > arr.shape[0] * 0.15:
            rows.append([])
        rows[-1].append(b)
        prev = mid
    out = []
    for row in rows:
        for box, label in sorted(row, key=lambda b: b[0][1].start):
            crop = arr[box].copy()
            # El borde suavizado (alfa bajo) pegado a la figura se conserva; lo demas es mota.
            crop[~ndi.binary_dilation(lab[box] == label, iterations=2)] = 0
            out.append(Image.fromarray(crop, "RGBA"))
    return out


def fit(im, factor):
    return im.resize((max(1, round(im.width * factor)), max(1, round(im.height * factor))), Image.LANCZOS)


def save(im, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    im.save(path, "WEBP", quality=90, method=6)


def main(src, assets):
    for sheet, names in OBJECTS.items():
        for name, im in zip(names, pieces(os.path.join(src, sheet), len(names))):
            im = fit(im, 240 / max(im.size))
            cv = Image.new("RGBA", (256, 256))
            cv.alpha_composite(im, ((256 - im.width) // 2, (256 - im.height) // 2))
            save(cv, os.path.join(assets, "SPRITES/OBJECTS", name + ".webp"))
    for sheet, (width, names) in FURNITURE.items():
        for name, im in zip(names, pieces(os.path.join(src, sheet), len(names))):
            save(fit(im, width / im.width), os.path.join(assets, "SPRITES/FURNITURE", name + ".webp"))
    walk = pieces(os.path.join(src, "prankedy_zombi_2d_sheet.png"), 9)
    factor = WALK_H / float(np.median([im.height for im in walk]))
    for n, im in enumerate(walk, 1):
        im = fit(im, factor)
        # Centrado por la cabeza y el torso (mitad de arriba sin el brazo): asi el cuerpo no salta entre cuadros.
        head = np.array(im)[: int(im.height * 0.22), :, 3] > 128
        cols = np.where(head.any(0))[0]
        x = WALK_CANVAS // 2 - 20 - int((cols[0] + cols[-1]) / 2)
        cv = Image.new("RGBA", (WALK_CANVAS, WALK_CANVAS))
        cv.alpha_composite(im, (min(max(x, 0), WALK_CANVAS - im.width), WALK_FEET - im.height))
        save(cv, os.path.join(assets, "SPRITES/ZOMBIE/PRANKEDY", f"z_walk_{n}.webp"))
    print("OK")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else "app/src/main/assets")
