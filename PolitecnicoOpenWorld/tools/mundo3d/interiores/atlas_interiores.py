#!/usr/bin/env python
# Textura final de los interiores: WORLD3D/interiores/interiores.webp (2048×2048, q85) y celdas_interiores.json.
# Parte de las recetas de atlas_base.py (arte 02) y les pone encima las 57 piezas del pedido 05 (fuentes_gpt/05). Cada recorte lleva 4 px de
# margen con su propia orilla repetida, para que de lejos (mipmaps) no se meta el color del vecino. En el JSON va el recorte SIN margen.
# Uso:  python atlas_interiores.py [--png salida.png]
import argparse
import json
import os
import sys
import numpy as np
from PIL import Image
import atlas_base as B

ARCHIVO = 'interiores/interiores.webp'
SALIDA = os.path.join(os.path.dirname(B.SALIDA), 'interiores.webp')
LADO, U, M = 2048, 128, 4


def gpt(n, caja=None):
    im = B.nueva05(n)
    if im is None:
        raise FileNotFoundError(n)
    return im.crop(caja) if caja else im


def neutra(im, meta=230, color=0.25):
    """Las piezas _n llegan color crema. Se llevan a casi blanco: el tono lo pone el vértice (materiales.json)."""
    a = np.asarray(im.convert('RGBA'), np.float32).copy()
    ok = a[..., 3] > 110
    med = a[..., :3][ok].mean(0)
    gris = a[..., :3].mean(2, keepdims=True)
    liso = a[..., :3] / med * med.mean()
    c = (liso * color + gris * (1 - color)) / med.mean() * meta
    a[..., :3] = np.clip(c, 0, 255)
    return Image.fromarray(a.astype(np.uint8), 'RGBA')


def contraste(im, k):
    """Sube el contraste alrededor de su promedio: a 256 px las juntas del piso casi se pierden."""
    a = np.asarray(im.convert('RGBA'), np.float32).copy()
    m = a[..., :3].mean((0, 1))
    a[..., :3] = np.clip(m + (a[..., :3] - m) * k, 0, 255)
    return Image.fromarray(a.astype(np.uint8), 'RGBA')


# nombre: (cuadros de ancho, cuadros de alto, función) — lo que cambia o se agrega sobre atlas_base.
N = {
    'puerta_ocre': (1, 2, lambda: gpt('puerta_salon_ocre')),
    'ventana_salon': (2, 2, lambda: gpt('ventana_salon_persiana')),
    'pizarron_verde_borrado': (4, 2, lambda: gpt('pizarron_verde_borrado')),
    'pizarron_blanco': (4, 2, lambda: gpt('pizarron_blanco_flujo')),
    'pizarron_circuito': (4, 2, lambda: gpt('pizarron_blanco_circuito')),
    'tablero_avisos': (2, 2, lambda: gpt('tablero_avisos_escom')),
    'tablero_avisos_uam': (2, 2, lambda: gpt('tablero_avisos_uam')),
    'luz_tubos': (2, 1, lambda: gpt('luces_lineales', (0, 258, 1024, 510))),
    'muro_salon_contactos_n': (2, 2, lambda: neutra(gpt('muro_salon_contactos_n'))),
    'piso_loseta_roja': (2, 2, lambda: gpt('piso_loseta_roja')),
    'panel_madera': (2, 2, lambda: gpt('panel_madera')),
    'muro_acustico_n': (2, 2, lambda: neutra(gpt('muro_acustico_n'))),
    'bloque_vidrio': (2, 2, lambda: gpt('bloque_vidrio')),
    'escalones_interior': (2, 2, lambda: gpt('escalones_interior')),
    'cartel_mapa': (2, 1, lambda: gpt('cartel_mapa')),
    'cartel_elementos': (2, 1, lambda: gpt('cartel_elementos')),
    'barandal_n': (2, 1, lambda: neutra(gpt('barandal_n'), 215)),
    **{k: (1, 2, lambda k=k: gpt(k)) for k in ('cartel_feria', 'cartel_sangre', 'cartel_cine', 'cartel_ajedrez', 'cartel_luz', 'cartel_alimentos', 'cancel_rojo')},
    **{k: (1, 1, lambda k=k: gpt(k)) for k in ('placa_escom_salon', 'placa_escom_laboratorio', 'colgante_uam', 'numero_piso', 'gabinete_hidrante', 'tablero_electrico', 'franja_seguridad', 'luz_redonda', 'difusor_aire', 'directorio_uam')},
}
# Sobran con el arte nuevo o no los usa ningún interior.
FUERA = {'mapa_red', 'fachada_escom', 'mampara_n', 'casilleros', 'no_tirar_basura', 'pasto', 'arbusto'}


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--png')
    o = p.parse_args()
    R = {n: (w, h, (lambda n=n, w=w, h=h, f=f: (lambda im: (neutra(im) if n.endswith('_n') else im) if im else f(w * U, h * U))(B.nueva05(n)))) for n, (w, h, f) in B.R.items() if n not in FUERA}
    R.update(N)
    lleno = np.zeros((LADO // U, LADO // U), bool)
    hoja = Image.new('RGBA', (LADO, LADO), (200, 198, 192, 255))
    celdas = {}
    for n, (cw, ch, f) in sorted(R.items(), key=lambda x: -x[1][0] * x[1][1] * 10 - x[1][1]):
        lugar = next(((i, j) for j in range(0, lleno.shape[0] - ch + 1, ch) for i in range(0, lleno.shape[1] - cw + 1, cw) if not lleno[j:j + ch, i:i + cw].any()), None)
        if lugar is None:
            sys.exit(f'No cabe {n}')
        i, j = lugar
        lleno[j:j + ch, i:i + cw] = True
        w, h = cw * U, ch * U
        m = 0 if n == 'letras' else M  # las letras van en su rejilla exacta y cada una ya trae aire
        im = f()
        if n in ('piso_salon_n', 'piso_corredor_n', 'plafon_losa_n'):
            im = contraste(im, 1.5)
        im = B.mide(im, w - 2 * m, h - 2 * m) if im.size != (w - 2 * m, h - 2 * m) else im
        a = np.asarray(im.convert('RGBA'))
        if m:
            a = np.pad(a, ((m, m), (m, m), (0, 0)), 'edge')
        hoja.paste(Image.fromarray(a, 'RGBA'), (i * U, j * U))
        celdas[n] = [i * U + m, j * U + m, w - 2 * m, h - 2 * m]
    hoja.save(SALIDA, 'WEBP', quality=85, method=4, exact=True, alpha_quality=100)
    json.dump({'nota': 'Lo escribe atlas_interiores.py: x, y, ancho y alto en pixeles de cada recorte, sin su margen de 4 px.', 'archivo': ARCHIVO, 'ancho': LADO, 'alto': LADO, 'letras': B.LETRAS, 'celdas': celdas},
              open(os.path.join(B.AQUI, 'celdas_interiores.json'), 'w', encoding='utf8', newline='\n'), ensure_ascii=False, indent=1)
    if o.png:
        hoja.save(o.png, compress_level=1)
    print(len(celdas), 'recortes,', int(lleno.sum()), 'de', lleno.size, 'cuadros;', os.path.getsize(SALIDA) // 1024, 'KB')


if __name__ == '__main__':
    main()
