#!/usr/bin/env python
# Arma la quinta textura del juego, WORLD3D/barrio.webp (2048×2048), con el arte de la tanda 04: casas y pisos altos que se pintan de
# cualquier color, medianeras, plantas bajas, murales enteros, bardas, banquetas, naves, azoteas y calcas.
# Uso:  python atlas_barrio.py                       arma la textura con lo que hay en celdas_gpt/barrio/
#       python atlas_barrio.py --importar            antes pasa ahí los originales de fuentes_gpt/04/ (no están en git)
#       … --hoja salida/barrio.jpg                   una copia para mirarla
# El orden y las medidas salen de celdas_barrio.json. Alfa 191 = lo que se prende de noche (la máscara `_luz` de cada pieza).
import argparse
import json
import os
import numpy as np
from PIL import Image, ImageFilter

AQUI = os.path.dirname(os.path.abspath(__file__))
C = json.load(open(os.path.join(AQUI, 'celdas_barrio.json'), encoding='utf8'))
LADO, T, M = C['lado'], C['celda'], C['margen']
VIDRIO = 191
FUENTES, LISTAS = os.path.join(AQUI, 'fuentes_gpt', '04'), os.path.join(AQUI, 'celdas_gpt', 'barrio')
JUEGO = os.path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D', 'barrio.webp')
ENTERAS = [n for h in C['enteras'] for n in h['celdas']]
CALCAS = [n for h in C['calcas'] for n in h['celdas']]
SE_PINTAN = {n for n in ENTERAS if '_n_' in n}
BLANCO = np.array([236, 234, 229], np.float32)      # a esto se lleva el muro de lo que se pinta: así el tinte del juego sale vivo


def lugar(n):
    """Esquina y lado de la celda, con su margen."""
    if n in ENTERAS:
        k = ENTERAS.index(n)
        return k % 8 * T, k // 8 * T, T, M
    q = CALCAS.index(n)
    k = len(ENTERAS) + q // 4
    return k % 8 * T + q % 2 * T // 2, k // 8 * T + q % 4 // 2 * T // 2, T // 2, M // 2


def reduce(im, lado):
    """Reduce con el color pesado por su alfa: una orilla transparente no mete negro."""
    a = np.asarray(im.convert('RGBA'), np.float32)
    al = a[..., 3] / 255
    f = lambda c: np.asarray(Image.fromarray(c).resize((lado, lado), Image.LANCZOS))
    A = np.clip(f(al), 0, 1)
    col = np.dstack([f(a[..., k] * al) for k in range(3)]) / np.maximum(A, .02)[..., None]
    q = Image.fromarray(np.clip(col, 0, 255).round().astype(np.uint8)).filter(ImageFilter.UnsharpMask(1, 55, 0))
    return np.asarray(q, np.float32).copy(), A


def pieza(n):
    d = next(os.path.join(FUENTES, v) for v in sorted(os.listdir(FUENTES)) if os.path.exists(os.path.join(FUENTES, v, n + '.png')))
    _, _, t, m = lugar(n)
    lado = t - 2 * m
    col, A = reduce(Image.open(os.path.join(d, n + '.png')), lado)
    if n in SE_PINTAN:
        # El muro queda casi blanco. En los pisos altos el guardapolvo se aclara hasta ser muro: repetido en cada piso se leía a rayas.
        base = round(lado * .75)
        muro = np.median(col[:round(lado * .1)].reshape(-1, 3), 0)
        if n.startswith('alto'):
            pie = np.median(col[base + 3:].reshape(-1, 3), 0)
            col[base:] *= muro / pie
        col *= BLANCO / muro
    lleno = A > .5
    # El aceite traía la orilla casi blanca: en el asfalto parecía papel roto.
    if n == 'mancha_aceite':
        brillo = col.mean(-1)
        lleno &= brillo < 105
        col *= np.minimum(1, 52 / np.maximum(brillo, 1))[..., None]
    out = np.zeros((lado, lado, 4), np.uint8)
    # Lo transparente guarda el color de junto, para que los mipmaps no hagan halo.
    medio = col[lleno].mean(0)
    out[..., :3] = np.clip(np.where(lleno[..., None], col, medio), 0, 255).round()
    out[..., 3] = np.where(lleno, 255, 0)
    luz = os.path.join(d, n + '_luz.png')
    if os.path.exists(luz):
        prende = np.asarray(Image.open(luz).convert('L').resize((lado, lado), Image.BOX)) > 127
        out[prende & lleno, 3] = VIDRIO
    return out


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--importar', action='store_true')
    p.add_argument('--hoja')
    o = p.parse_args()
    os.makedirs(LISTAS, exist_ok=True)
    at = np.zeros((LADO, LADO, 4), np.uint8)
    for n in ENTERAS + CALCAS:
        r = os.path.join(LISTAS, n + '.webp')
        if o.importar:
            Image.fromarray(pieza(n)).save(r, 'WEBP', quality=94, method=4, exact=True)
        x, y, t, m = lugar(n)
        a = np.asarray(Image.open(r).convert('RGBA'))
        # El margen repite la orilla: de lejos nunca sangra la vecina.
        at[y:y + t, x:x + t] = np.pad(a, ((m, m), (m, m), (0, 0)), 'edge')
    Image.fromarray(at).save(JUEGO, 'WEBP', quality=85, method=6, exact=True, alpha_quality=100)
    if o.hoja:
        h = Image.new('RGB', (LADO, LADO), '#ff00ff')
        im = Image.fromarray(at)
        h.paste(im, mask=im.getchannel('A').point(lambda v: 255 if v > 100 else 0))
        h.save(o.hoja, quality=88)
    print(f'{len(ENTERAS)} celdas y {len(CALCAS)} calcas; barrio.webp pesa {os.path.getsize(JUEGO) // 1024} KB')


if __name__ == '__main__':
    main()
