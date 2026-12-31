#!/usr/bin/env python
# Pinta las celdas PS1 del mundo 3D (salida/atlas.png, base de atlas_gpt.py) y la franja del horizonte (WORLD3D/cielo.webp).
# Uso: python atlas_ps1.py [--solo hoja|celda,...] [--arte carpeta [--arte-celdas hoja|celda,...]] [--sin-cielo] [--solo-cielo] [--ver carpeta]
#   --solo   repinta solo esas celdas u hojas sobre el último salida/atlas.png
#   --arte   carpeta con hojas hechas a mano (superficies.png ... vegetacion.png, cuadrícula 4x4) que sustituyen a las pintadas
#   --arte-celdas  de esa carpeta toma solo esas hojas o celdas (sin la opción, todas las que haya)
#   --ver    guarda además recortes ampliados al 200 % de cada hoja en esa carpeta
import argparse
import json
import multiprocessing as mp
import os
import sys
import time
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI)
from atlas_base import PINTORES, T, VIDRIO, acaba, paletiza, rellena  # noqa: E402

MODULOS = ['atlas_superficies', 'atlas_fachadas', 'atlas_pisos', 'atlas_objetos', 'atlas_vegetacion', 'atlas_extra', 'atlas_campus', 'atlas_letreros']
SALIDA = os.path.join(AQUI, 'salida')
JUEGO = os.path.normpath(os.path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D'))
CELDAS = json.load(open(os.path.join(AQUI, 'celdas.json'), encoding='utf8'))
TOPE_ATLAS, TOPE_CIELO = 1_400_000, 120 * 1024


def carga_modulos():
    import importlib
    for m in MODULOS:
        if os.path.exists(os.path.join(AQUI, m + '.py')):
            importlib.import_module(m)


def lugar(s, c):
    return (s % 4) * 4 * T + (c % 4) * T, (s // 4) * 4 * T + (c // 4) * T


def pinta(nombre):
    carga_modulos()
    if nombre not in PINTORES:
        return nombre, None, 0
    t = time.time()
    fn, ops = PINTORES[nombre]
    try:
        return nombre, acaba(nombre, fn(), ops), time.time() - t
    except Exception:
        import traceback
        print(f'ERROR en {nombre}:\n{traceback.format_exc()}', flush=True)
        return nombre, None, 0


def provisional(nombre):
    """Celda de respaldo: solo si falta su pintor (nunca debe quedar en la entrega)."""
    q = np.zeros((T, T, 4), np.uint8)
    q[...] = (150, 140, 128, 255)
    return q


# ── Arte hecho a mano ────────────────────────────────────────────────────────
CORTE_ARTE = {'malla': .30, 'palmera': .40, 'pasto_alto': .42, 'globos': .40, 'eucalipto': .42, 'pirul': .42}   # lo delgado pide menos cobertura


def celda_de_arte(img, c, magenta, nombre=''):
    """Recorta la celda c de una hoja 4x4, la baja a 128, la enfoca, la cuantiza y le quita el magenta sin halo."""
    from PIL import ImageFilter
    L = img.width / 4
    m = L * .006                                          # recorte mínimo contra costuras del generador
    x, y = (c % 4) * L, (c // 4) * L
    q = img.crop((round(x + m), round(y + m), round(x + L - m), round(y + L - m)))
    a = np.asarray(q, np.float32) / 255
    if magenta:
        r, g, b = a[..., 0], a[..., 1], a[..., 2]
        fuera = (r > .55) & (b > .55) & (np.minimum(r, b) - g > .36) & (np.abs(r - b) < .35)
        baja = lambda z: np.asarray(Image.fromarray(z.astype(np.float32), 'F').resize((T, T), Image.BOX))
        cubre = baja((~fuera).astype(np.float32))
        al = np.where(cubre >= CORTE_ARTE.get(nombre, .5), 255, 0).astype(np.uint8)
        lejos = lambda n: np.asarray(Image.fromarray((~fuera * 255).astype(np.uint8)).filter(ImageFilter.MinFilter(n))) > 0
        limpio, medio = lejos(7), lejos(3)                # interior sin contaminar; y casi interior, para lo delgado
        rgb, hecho = np.zeros((T, T, 3), np.float32), np.zeros((T, T), bool)
        spill = np.clip(np.minimum(r, b) - g, 0, 1)
        for peso, quita in ((limpio, 0), (medio, .55), (~fuera, 1)):
            den = baja(peso.astype(np.float32))
            z = a - (spill * quita)[..., None] * np.array([1, 0, 1], np.float32)
            v = np.dstack([baja(z[..., i] * peso) for i in range(3)]) / np.maximum(den, 1e-4)[..., None]
            n = (den > .06) & ~hecho
            rgb[n] = v[n]
            hecho |= n
            if peso is limpio:                            # la orilla copia el color limpio de junto
                cerca = rellena(rgb, np.where(hecho, 255, 0).astype(np.uint8), 2) if hecho.any() else rgb
                vec = np.asarray(Image.fromarray((hecho * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(3))) > 0
                n = vec & ~hecho & (al > 0)
                rgb[n] = cerca[n]
                hecho |= n
    else:
        rgb = np.asarray(q.resize((T, T), Image.LANCZOS), np.float32) / 255
        al = np.full((T, T), 255, np.uint8)
    rgb = rellena(rgb, al)
    im = Image.fromarray((np.clip(rgb, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.UnsharpMask(1, 60, 0))
    return np.dstack([paletiza(np.asarray(im, np.float32) / 255, al), al])


def aplica_arte(atlas, carpeta, solo=''):
    quiero = {q for q in solo.split(',') if q}
    usadas = []
    for s, h in enumerate(CELDAS['hojas']):
        ruta = os.path.join(carpeta, h['hoja'] + '.png')
        if not os.path.exists(ruta):
            continue
        img = Image.open(ruta).convert('RGB')
        for c, n in enumerate(h['celdas']):
            if quiero and h['hoja'] not in quiero and n not in quiero:
                continue
            x, y = lugar(s, c)
            atlas[y:y + T, x:x + T] = celda_de_arte(img, c, h['hoja'] == 'vegetacion', n)
            usadas.append(n)
    return usadas


# ── Guardar ──────────────────────────────────────────────────────────────────
def guarda(img, ruta, **k):
    """Escribe a un nombre temporal y renombra: los demás nunca ven un archivo a medias."""
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    tmp = ruta + '.tmp' + os.path.splitext(ruta)[1]
    img.save(tmp, **k)
    os.replace(tmp, ruta)
    return os.path.getsize(ruta)


def guarda_webp(rgba, ruta, tope):
    n = guarda(Image.fromarray(rgba), ruta, format='WEBP', lossless=True, exact=True, quality=100, method=6)
    vuelta = np.asarray(Image.open(ruta).convert('RGBA'))
    if not np.array_equal(vuelta, rgba):
        raise SystemExit(f'{ruta}: el WebP no conserva los pixeles exactos')
    print(f'{os.path.basename(ruta)}: {n} bytes (tope {tope}){"  <<< PASA DEL TOPE" if n > tope else ""}')
    return n


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--solo', default='')
    ap.add_argument('--arte', default='')
    ap.add_argument('--arte-celdas', default='')
    ap.add_argument('--sin-cielo', action='store_true')
    ap.add_argument('--solo-cielo', action='store_true')
    ap.add_argument('--ver', default='')
    o = ap.parse_args()
    t0 = time.time()
    if not o.solo_cielo:
        carga_modulos()
        hojas = {h['hoja']: h['celdas'] for h in CELDAS['hojas']}
        pos = {n: lugar(s, c) for s, h in enumerate(CELDAS['hojas']) for c, n in enumerate(h['celdas'])}
        previo = os.path.join(SALIDA, 'atlas.png')
        atlas = np.zeros((CELDAS['alto'], CELDAS['ancho'], 4), np.uint8)
        pedidas = list(pos)
        if o.solo:
            pedidas = [n for q in o.solo.split(',') for n in hojas.get(q, [q])]
            if os.path.exists(previo):
                atlas = np.array(Image.open(previo).convert('RGBA'))
        with mp.Pool(min(10, max(1, (os.cpu_count() or 4) - 2), len(pedidas))) as p:
            for n, q, seg in p.imap_unordered(pinta, pedidas):
                x, y = pos[n]
                if q is None:
                    print('SIN PINTOR:', n)
                    q = provisional(n)
                atlas[y:y + T, x:x + T] = q
                if seg > 6:
                    print(f'  {n}: {seg:.1f} s')
        if o.arte:
            print('arte a mano:', aplica_arte(atlas, o.arte, o.arte_celdas))
        guarda(Image.fromarray(atlas), previo)
        print('Celdas en salida/atlas.png. El atlas del juego lo arma atlas_gpt.py encima de estas.')
        vals = np.unique(atlas[..., 3])
        print('alfas distintas:', len(vals), '| pixeles de vidrio (191):', int((atlas[..., 3] == VIDRIO).sum()))
        if o.ver:
            os.makedirs(o.ver, exist_ok=True)
            for s, h in enumerate(CELDAS['hojas']):
                x, y = lugar(s, 0)
                im = Image.fromarray(atlas[y:y + 512, x:x + 512])
                fondo = Image.new('RGBA', im.size, (96, 120, 150, 255))
                Image.alpha_composite(fondo, im).resize((1024, 1024), Image.NEAREST).convert('RGB').save(os.path.join(o.ver, h['hoja'] + '.png'))
    if not o.sin_cielo and os.path.exists(os.path.join(AQUI, 'atlas_cielo.py')):
        import atlas_cielo
        c = atlas_cielo.pinta_cielo(o.arte)
        guarda(Image.fromarray(c), os.path.join(SALIDA, 'cielo.png'))
        guarda_webp(c, os.path.join(JUEGO, 'cielo.webp'), TOPE_CIELO)
    print(f'{time.time() - t0:.1f} s')


if __name__ == '__main__':
    main()
