#!/usr/bin/env python
# Arma las dos texturas del juego (4096×2048, celdas de 256 px): WORLD3D/atlas.webp, con el arte de GPT encima de las celdas pintadas
# de siempre, y WORLD3D/fachadas.webp, con las fachadas nuevas de la ciudad.
# Uso:  python atlas_gpt.py                       arma el atlas con lo que hay en celdas_gpt/
#       python atlas_gpt.py --importar            antes pasa a celdas_gpt/ los originales de fuentes_gpt/ (la entrega 02 no está en git)
#       … --hoja salida/ad.jpg                    antes y después de cada celda, para mirarlas todas juntas
# Necesita salida/atlas.png: si falta, `python -B atlas_ps1.py --sin-cielo` lo pinta en un minuto.
# Las piezas entran solas si conservan el encuadre de su celda; las demás se listan para revisarlas a ojo (--aceptar).
# Las coordenadas de los paquetes son proporcionales: cambiar el tamaño del atlas no obliga a hornear nada otra vez.
import argparse
import json
import os
import numpy as np
from PIL import Image, ImageFilter

AQUI = os.path.dirname(os.path.abspath(__file__))
T, VIDRIO = 256, 191          # alfa 191 = vidrio: el juego lo refleja de día y lo prende de noche
FUENTES = os.path.join(AQUI, 'fuentes_gpt')
CELDAS = json.load(open(os.path.join(AQUI, 'celdas.json'), encoding='utf8'))
POS = {n: ((s % 4) * 4 * T + (c % 4) * T, (s // 4) * 4 * T + (c // 4) * T) for s, h in enumerate(CELDAS['hojas']) for c, n in enumerate(h['celdas'])}
GUINDA = np.array([122, 30, 40], np.float32)
LISTAS = os.path.join(AQUI, 'celdas_gpt')      # ya reducidas y con su vidrio: esto sí va en git
JUEGO = os.path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D', 'atlas.webp')
T01 = os.path.join(FUENTES, '02', 'T01')     # las piezas del pedido 02 con el nombre de su celda
PARECIDO = .35                                # menos que esto: la pieza cambió de encuadre y no entra sola


def fuente(n):
    return Image.open(os.path.join(FUENTES, n + '.png')).convert('RGBA')


def chica(im, w=T, h=T):
    q = im.resize((w, h), Image.LANCZOS)
    return q.filter(ImageFilter.UnsharpMask(1, 50, 0))


def rgb(im):
    return np.asarray(im.convert('RGB'), np.float32)


def como(nuevo, viejo, fuerza=1.0):
    """Iguala la claridad media con la celda de siempre: los mapas ya traen sus tintes calculados con ella."""
    lum = lambda a: float((a[..., :3].reshape(-1, 3).mean(0) * (.299, .587, .114)).sum())
    return np.clip(nuevo * ((lum(viejo) / lum(nuevo)) ** fuerza), 0, 255)


def opaca(a, vidrio=None):
    al = np.full(a.shape[:2], 255, np.uint8)
    if vidrio is not None:
        al[vidrio] = VIDRIO
    return np.dstack([a.round().astype(np.uint8), al])


def piso(n, veces=1, fuerza=1.0):
    def f(vieja):
        q = rgb(chica(fuente(n), T // veces, T // veces))
        return opaca(como(np.tile(q, (veces, veces, 1)), vieja.astype(np.float32), fuerza))
    return f


def ventana_uam(vieja):
    """La ventana de la UAM ocupa del 17 al 64 % de la celda y sus marcos son guinda; la fuente los trae oscuros y más abajo."""
    im = fuente('uam_ventana_corrida').convert('RGB')
    H = im.height
    a, b = round(H * .333), round(H * .667)                      # filas de la ventana en la fuente
    y0, y1 = round(T * 22 / 128), round(T * 83 / 128)            # y en la celda
    out = np.vstack([rgb(im.crop((0, 0, H, a)).resize((T, y0), Image.LANCZOS)), rgb(im.crop((0, a, H, b)).resize((T, y1 - y0), Image.LANCZOS)), rgb(im.crop((0, b, H, H)).resize((T, T - y1), Image.LANCZOS))])
    luz = out @ np.array([.299, .587, .114], np.float32)
    banda = np.zeros((T, T), bool)
    banda[y0:y1] = True
    m = np.zeros((T, T), bool)                                   # marcos: 4 hojas, el travesaño y las orillas
    g = 4
    for k in range(5):
        c = min(T, max(0, k * T // 4))
        m[y0:y1, max(0, c - g // 2):min(T, c + g // 2)] = True
    alto = y1 - y0
    for y in (y0, y0 + round(alto * .19), y1 - g):
        m[y:y + g] = True
    m &= banda
    out[m] = GUINDA * (0.75 + 0.5 * np.clip(luz[m] / 90, 0, 1))[:, None]
    vid = banda & ~m
    out[vid] = np.clip(out[vid] * 1.25, 0, 255)
    return opaca(out, vid)


def casa(vieja):
    im = chica(fuente('casa_ventana'))
    a = rgb(im)
    luz = a @ np.array([.299, .587, .114], np.float32)
    v = np.zeros((T, T), bool)
    v[round(T * .245):round(T * .63), round(T * .2):round(T * .8)] = True
    return opaca(a, v & (luz < 118) & (a.max(-1) - a.min(-1) < 60))


def fresno(vieja):
    """Copa nueva sobre el tronco encalado de siempre: los mapas ponen el árbol con el tronco al pie de la celda."""
    im = fuente('fresno')
    al = np.asarray(im)[..., 3]
    ys, xs = np.where(al > 128)
    w, h = T - 6, round(T * .77)
    c = im.crop((xs.min(), ys.min(), xs.max() + 1, ys.max() + 1))
    prem = np.asarray(c, np.float32)
    prem[..., :3] *= prem[..., 3:] / 255
    cap = [np.asarray(Image.fromarray(prem[..., k]).resize((w, h), Image.LANCZOS)) for k in range(4)]
    A = np.clip(cap[3], 0, 255)
    col = np.dstack(cap[:3]) / np.maximum(A, 1)[..., None] * 255
    col = np.clip(col * 1.22, 0, 255)
    out = vieja.copy()
    out[:round(T * .62)] = (*(int(x) for x in col[A > 128].mean(0)), 0)
    quien = A > 118
    zona = out[2:2 + h, 3:3 + w]
    zona[quien] = np.dstack([col, np.full(A.shape, 255)]).round().astype(np.uint8)[quien]
    out[round(T * .62):, :round(T * .43)] = 0                    # hojas viejas que asomaban a los lados del tronco
    out[round(T * .62):, round(T * .57):] = 0
    zona[quien] = np.dstack([col, np.full(A.shape, 255)]).round().astype(np.uint8)[quien]
    # Lo transparente guarda el verde de junto: así los mipmaps no hacen halo.
    vacio = out[..., 3] == 0
    out[vacio, :3] = col[A > 128].mean(0).astype(np.uint8)
    return out


RECETAS = {'adoquin_rojo': piso('adoquin_rojo', 2), 'asfalto': piso('asfalto', 1, .8), 'pasto': piso('pasto', 1, .85), 'uam_ventana_corrida': ventana_uam, 'casa_ventana': casa, 'fresno': fresno}


def parecido(nueva, vieja):
    """Correlación a 16×16: las puertas, ventanas y letreros tienen que seguir donde los mapas los esperan."""
    def f(a):
        q = a[..., :3].astype(np.float32) * (a[..., 3:] > 100) + 128 * (a[..., 3:] <= 100)
        q = np.asarray(Image.fromarray(q.astype(np.uint8)).resize((16, 16), Image.BOX), np.float32)
        return (q - q.mean((0, 1))).ravel()
    x, y = f(nueva), f(vieja)
    return float((x * y).sum() / (np.linalg.norm(x) * np.linalg.norm(y) + 1e-6))


def pieza(n, hoja, vieja):
    """Una celda del pedido 02 con la transparencia y el vidrio que el juego espera de la de siempre."""
    im = Image.open(os.path.join(T01, n + '.png')).convert('RGBA')
    al = np.asarray(im.getchannel('A').resize((T, T), Image.LANCZOS))
    va = vieja[..., 3]
    hueca = (va == 0).mean() > .01
    if hueca:
        a = np.asarray(im, np.float32)
        a[..., :3] *= a[..., 3:] / 255
        q = np.dstack([np.asarray(Image.fromarray(a[..., k]).resize((T, T), Image.LANCZOS)) for k in range(3)])
        col = np.clip(q / np.maximum(al, 1)[..., None] * 255, 0, 255)
        lleno = al > 118
        if not lleno.any() or lleno.mean() > .985:
            raise ValueError('sin transparencia')
    else:
        col = rgb(chica(im)); lleno = np.ones((T, T), bool)
    ref = vieja[va > 100][:, :3].astype(np.float32).mean(0)
    # Los mapas ya traen tintes calculados con el color medio de cada celda: los materiales lo conservan y lo demás solo la claridad.
    med = col[lleno].mean(0)
    k = ref / np.maximum(med, 1) if hoja == 'superficies' else np.full(3, ref @ (.299, .587, .114) / max(1., med @ (.299, .587, .114)))
    col = np.clip(col * np.clip(1 + (k - 1) * .85, .55, 1.8), 0, 255)
    out = np.zeros((T, T, 4), np.uint8)
    out[..., :3] = np.where(lleno[..., None], col, col[lleno].mean(0)).round()
    out[..., 3] = np.where(lleno, 255, 0)
    if (va == VIDRIO).mean() > .005:
        luz = os.path.join(T01, n + '_luz.png')
        m = np.asarray(Image.open(luz).convert('L').resize((T, T), Image.BOX)) > 127 if os.path.exists(luz) else va == VIDRIO
        out[m & lleno, 3] = VIDRIO
    return out


# ── Segunda textura: fachadas de la ciudad ──
FACHADAS = [c for h in CELDAS['fachadas'] for c in h['celdas']]
JUEGO_FACHADAS = os.path.join(os.path.dirname(JUEGO), 'fachadas.webp')
TANDA = {'local': 'T02', 'casa': 'T03', 'alto': 'T03', 'muro': 'T03'}
# Mientras GPT no entrega una pieza, su lugar lo ocupa una celda parecida de la primera textura.
SUPLENTES = {'local': 'abarrotes tortilleria taqueria farmacia papeleria conveniencia estetica vulcanizadora fonda panaderia'.split(), 'casa': ['zaguan', 'casa_ventana'],
             'alto': 'piso_mamey piso_azul piso_menta piso_amarillo piso_blanco piso_rosa piso_oficina piso_unidad'.split(), 'muro': ['barda_sonidero', 'mural_maguey', 'cortina_grafiti']}

# Donde el parecido importa (una escuela con cortina de taller no es una escuela) se dice cuál.
SUPLENTE_DE = {n: c for c, ns in {
    'puerta_doble': 'muro_escuela_primaria_publica', 'piso_unidad': 'muro_unidad_habitacional_piso_tipo', 'zaguan': 'muro_entrada_vecindad',
    'entrada_deptos': 'muro_clinica muro_hotel muro_unidad_habitacional_planta_baja', 'persiana': 'muro_mercado muro_plaza_comercial muro_cine muro_nave', 'block': 'muro_bodega muro_fabrica',
    'piso_setentas': 'muro_edificio_aulas concreto_setenta', 'piso_oficina': 'muro_biblioteca oficina_vidrio', 'piso_blanco': 'blanco crema lila beige edificio_vivienda_blanco',
    'piso_amarillo': 'amarillo mostaza edificio_vivienda_ocre', 'piso_azul': 'azul mosaico_veneciano_azul', 'piso_menta': 'verde_menta turquesa mosaico_veneciano_verde',
    'piso_rosa': 'rosa_mexicano', 'piso_mamey': 'terracota naranja durazno', 'piso_tabique': 'tabique ladrillo', 'piso_block': 'block gris_moderno'}.items() for n in ns.split()}


def suplente(n, i):
    q = n.removeprefix('alto_piso_alto_')
    p = next((s for k, s in SUPLENTE_DE.items() if (q + '_').startswith(k + '_')), None)
    s = SUPLENTES[n.split('_')[0]]
    return p or s[i % len(s)]


def original(n):
    return os.path.join(FUENTES, '02', TANDA[n.split('_')[0]], n + '.png')


def fachada(n):
    """Una fachada nueva: opaca, con su claridad y con el vidrio de su máscara."""
    im = Image.open(original(n)).convert('RGB')
    luz = original(n)[:-4] + '_luz.png'
    m = np.asarray(Image.open(luz).convert('L').resize((T, T), Image.BOX)) > 127 if os.path.exists(luz) else None
    # Una máscara casi vacía o casi llena está mal hecha: mejor sin ventanas encendidas que con el muro entero brillando.
    return opaca(rgb(chica(im)), m if m is not None and .004 < m.mean() < .75 else None)


def pagina2(at):
    out = np.zeros((8 * T, 16 * T, 4), np.uint8)
    listas = 0
    for i, n in enumerate(FACHADAS):
        x, y = (i // 16 % 4) * 4 * T + (i % 4) * T, (i // 64) * 4 * T + (i % 16 // 4) * T
        r = os.path.join(LISTAS, n + '.webp')
        if os.path.exists(r):
            out[y:y + T, x:x + T] = np.asarray(Image.open(r).convert('RGBA')); listas += 1
        else:
            a, b = POS[suplente(n, i)]
            out[y:y + T, x:x + T] = at[b:b + T, a:a + T]
    return out, listas


def importar(base, aceptar):
    """De los originales de 1024 px a celdas_gpt/<celda>.webp."""
    hojas = {c: h['hoja'] for h in CELDAS['hojas'] for c in h['celdas']}
    os.makedirs(LISTAS, exist_ok=True)
    entran, fuera = 0, []
    for n, (x, y) in POS.items():
        vieja = base[y:y + T, x:x + T].copy()
        if os.path.exists(os.path.join(T01, n + '.png')):
            try:
                nueva = pieza(n, hojas[n], vieja)
            except (ValueError, OSError) as e:      # a medio guardar o sin transparencia: se queda la que había
                fuera.append(f'{n} ({e})'); continue
            r = parecido(nueva, vieja)
            if hojas[n] != 'superficies' and r < PARECIDO and n not in aceptar:
                fuera.append(f'{n} ({r:.2f})'); continue
        elif n in RECETAS and os.path.exists(os.path.join(FUENTES, n + '.png')):
            nueva = RECETAS[n](vieja)
        else:
            continue
        Image.fromarray(nueva).save(os.path.join(LISTAS, n + '.webp'), 'WEBP', quality=94, method=4, exact=True)
        entran += 1
    for n in FACHADAS:
        if os.path.exists(original(n)):
            try:
                nueva = fachada(n)
            except OSError as e:
                fuera.append(f'{n} ({e})'); continue
            Image.fromarray(nueva).save(os.path.join(LISTAS, n + '.webp'), 'WEBP', quality=94, method=4, exact=True)
            entran += 1
    print(entran, 'celdas importadas; fuera:', ', '.join(fuera) or 'ninguna')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--salida', default=JUEGO)
    ap.add_argument('--calidad', type=int, default=85, help='del WebP; 0 = sin pérdida')
    ap.add_argument('--importar', action='store_true')
    ap.add_argument('--aceptar', nargs='*', default=[], help='celdas revisadas a ojo que entran aunque hayan cambiado de encuadre')
    ap.add_argument('--hoja', help='jpg con el antes y el después de cada celda nueva')
    o = ap.parse_args()
    base = Image.open(os.path.join(AQUI, 'salida', 'atlas.png')).convert('RGBA')
    base = np.array(base.resize((base.width * 2, base.height * 2), Image.NEAREST))
    if o.importar:
        importar(base, o.aceptar)
    at = base.copy()
    nuevas = [n for n in POS if os.path.exists(os.path.join(LISTAS, n + '.webp'))]
    for n in nuevas:
        x, y = POS[n]
        at[y:y + T, x:x + T] = np.asarray(Image.open(os.path.join(LISTAS, n + '.webp')).convert('RGBA'))
    if o.hoja and nuevas:
        cols = 8; w = 2 * T + 8
        h = Image.new('RGB', (cols * w, -(-len(nuevas) // cols) * (T + 8)), (120, 170, 220))
        for i, n in enumerate(nuevas):
            x, y = POS[n]
            for k, a in enumerate((base, at)):
                q = Image.fromarray(a[y:y + T, x:x + T])
                h.paste(q.convert('RGB'), (i % cols * w + k * T, i // cols * (T + 8)), q.getchannel('A').point(lambda v: 255 if v > 100 else 0))
        h.save(o.hoja, quality=90)
    im = Image.fromarray(at)
    im.save(o.salida, 'WEBP', **({'quality': o.calidad, 'method': 4, 'exact': True} if o.calidad else {'lossless': True, 'exact': True, 'quality': 100, 'method': 4}))
    print(len(nuevas), 'celdas nuevas en', os.path.normpath(o.salida), im.size, os.path.getsize(o.salida) // 1024, 'KB')
    out, listas = pagina2(at)
    s2 = JUEGO_FACHADAS if o.salida == JUEGO else o.salida[:-5] + '_fachadas.webp'
    Image.fromarray(out).save(s2, 'WEBP', quality=o.calidad or 90, method=4, exact=True)
    print(listas, 'de', len(FACHADAS), 'fachadas en', os.path.normpath(s2), os.path.getsize(s2) // 1024, 'KB')
    return im


if __name__ == '__main__':
    main()
