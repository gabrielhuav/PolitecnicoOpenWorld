#!/usr/bin/env python
# Textura única de los interiores: WORLD3D/interiores/interiores_base.webp (2048×2048) y celdas_base.json (dónde quedó cada recorte).
# La arma con el arte de GPT que YA está entregado (fuentes_gpt/02: T04 pisos y muros, T05 letreros, T06 y T09 objetos, T07 plantas), que
# hoy no vive en ningún atlas del juego. Mientras se está dentro, toma el lugar de fachadas.webp y objetos.webp (Capa 7 a 10).
# Uso:  python atlas_base.py [--png salida.png]
# Cuando llegue el pedido 05 basta con poner cada pieza en fuentes_gpt/05/<tanda>/<nombre>.png y volver a correr esto: si existe una con el
# mismo nombre que el recorte, manda sobre la receta de aquí. Los recortes no se mueven, así que no hay que hornear ningún paquete otra vez.
# Los nombres terminados en _n son neutros: claros y casi sin color, porque el vértice los tiñe (ver materiales.json).
import argparse
import glob
import json
import os
import random
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

AQUI = os.path.dirname(os.path.abspath(__file__))
F = os.path.join(AQUI, '..', 'fuentes_gpt')
SALIDA = os.path.join(AQUI, '..', '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D', 'interiores', 'interiores_base.webp')
LADO, U = 2048, 128
random.seed(7)
azar = np.random.default_rng(7)


# ── Fuentes y cuentas ────────────────────────────────────────────────────────
def fuente(n):
    for t in ('T04', 'T05', 'T06', 'T09', 'T07', 'T01'):
        r = os.path.join(F, '02', t, n + '.png')
        if os.path.exists(r):
            return Image.open(r).convert('RGBA')
    raise FileNotFoundError(n)


def mide(im, w, h):
    """Reduce sin halo: el color se promedia pesado por su alfa y lo transparente se queda con el color de junto."""
    a = np.asarray(im.convert('RGBA'), np.float32)
    al = a[..., 3:] / 255
    capas = [np.asarray(Image.fromarray(x).resize((w, h), Image.LANCZOS)) for x in (*[a[..., k] * al[..., 0] for k in range(3)], a[..., 3])]
    A = np.clip(capas[3], 0, 255)
    col = np.dstack(capas[:3]) / np.maximum(A, 1)[..., None] * 255
    solido = A > 110
    if (~solido).any() and solido.any():
        col[~solido] = col[solido].mean(0)
        A = np.where(solido, 255, 0)
    else:
        A = np.full(A.shape, 255)
    q = Image.fromarray(np.dstack([np.clip(col, 0, 255), A]).astype(np.uint8), 'RGBA')
    s = q.convert('RGB').filter(ImageFilter.UnsharpMask(1, 45, 0))
    s.putalpha(q.getchannel('A'))
    return s


def rgb(im):
    return np.asarray(im.convert('RGB'), np.float32)


def img(a, al=None):
    a = np.clip(a, 0, 255).astype(np.uint8)
    al = np.full(a.shape[:2], 255, np.uint8) if al is None else al.astype(np.uint8)
    return Image.fromarray(np.dstack([a, al]), 'RGBA')


def lum(a):
    return a @ np.array([.299, .587, .114], np.float32)


def neutro(a, claro=226, color=.12, contraste=1.0):
    """Quita el tinte y sube la claridad para que el vértice lo tiña sin ensuciarse. [color] = cuánto del color original se queda."""
    l = lum(a)[..., None]
    g = l + (a - l) * color
    m = g.mean((0, 1))
    return np.clip((g - m) * contraste + m * (claro / lum(m[None])[0]), 0, 255)


def mosaico(im, w, h, veces=1):
    q = rgb(mide(im, w // veces, h // veces))
    return np.tile(q, (veces, veces, 1))


def ruido(w, h, celda, fuerza):
    """Manchas suaves que empalman en las orillas."""
    n = azar.standard_normal((max(1, h // celda), max(1, w // celda))).astype(np.float32)
    n = np.pad(n, 2, mode='wrap')
    g = np.asarray(Image.fromarray(n).resize((n.shape[1] * celda, n.shape[0] * celda), Image.BICUBIC))
    return g[2 * celda:2 * celda + h, 2 * celda:2 * celda + w, None] * fuerza


def teñir(im, tono, desde=None, mezcla=1.0):
    """Cambia el color conservando luces y mugre. [desde] = (matiz mínimo, máximo) en grados: solo lo que cae ahí."""
    a = rgb(im)
    l = lum(a)
    t = np.array(tono, np.float32)
    nuevo = np.clip(l[..., None] / 118 * t, 0, 255)
    quien = np.ones(l.shape, bool)
    if desde:
        h = np.asarray(im.convert('RGB').convert('HSV'), np.float32)
        quien = (h[..., 0] * 360 / 255 > desde[0]) & (h[..., 0] * 360 / 255 < desde[1]) & (h[..., 1] > 62)
    a[quien] = a[quien] * (1 - mezcla) + nuevo[quien] * mezcla
    return img(a, np.asarray(im.getchannel('A')))


TURQUESA = (140, 205)


# ── Recetas ──────────────────────────────────────────────────────────────────
def loseta(base, lado, n, claro, tonos=5, junta=.80, ancho=1, contraste=.9):
    """Piso de n × n piezas: la textura de GPT, cada pieza con su tono y la junta remetida."""
    def f(w, h):
        a = neutro(mosaico(fuente(base), w, h, lado), claro, .18, contraste)
        p = w // n
        for j in range(n):
            for i in range(n):
                z = a[j * p:(j + 1) * p, i * p:(i + 1) * p]
                z *= 1 + azar.normal(0, tonos) / 255
                if azar.random() < .5:
                    z[:] = z[:, ::-1]
                z[:ancho] *= junta
                z[:, :ancho] *= junta
                z[ancho:ancho + 1] *= 1.02
        return img(a + ruido(w, h, 64, 2.2))
    return f


def muro(usado):
    """Panel de 3 m de ancho y de piso a techo: pintura con rodillo, roce de respaldos y zoclo."""
    def f(w, h):
        a = neutro(mosaico(fuente('piso_muro_tablarroca_blanco'), w, h), 236, .10, .8)
        g = neutro(mosaico(fuente('piso_aplanado_rugoso_blanco'), w, h), 236, .05, .30)
        a = a * .55 + g * .45 + ruido(w, h, 32, 1.8) + ruido(w, h, 64, 1.8)
        y = np.arange(h)[:, None, None] / h
        a *= 1 - .10 * np.exp(-((y - .735) / .035) ** 2) * (.55 + .45 * np.abs(ruido(w, h, 16, 1)).clip(0, 1))    # respaldos, a 0.8 m
        a *= 1 - .09 * np.clip((y - .86) / .10, 0, 1)                                                              # mugre junto al zoclo
        q = img(a)
        d = ImageDraw.Draw(q)
        for _ in range(7 if usado else 3):
            x, yy, l = random.randrange(w), int(h * random.uniform(.66, .93)), random.randrange(4, 20)
            t = random.randrange(150, 196)
            d.line([x, yy, x + l, yy + random.randrange(-1, 2)], fill=(t, t - 3, t - 8, 255))
        if usado:
            x, yy = int(w * .2), int(h * .33)
            s = q.crop((x, yy, x + 46, yy + 32))
            q.paste(img(rgb(s) * 1.035), (x, yy))                        # hueco claro donde hubo un cartel
            x = int(w * .72)
            for k in range(9):
                n = x + random.randrange(-4, 5)
                d.line([x, int(h * (.05 + k * .035)), n, int(h * (.05 + (k + 1) * .035))], fill=(186, 183, 176, 255))
                x = n
        a = rgb(q)
        z = h - round(h * .036)                                          # zoclo de 11 cm
        a[z:] = a[z:] * np.array([.42, .41, .42])
        a[z:z + 1] = 176
        a[z + 1:z + 2] *= .8
        return img(a)
    return f


def panel_corredor(w, h):
    """Dos tableros de 1.2 m pintados con esmalte, con su junta vertical y su zoclo."""
    a = neutro(mosaico(fuente('piso_muro_tablarroca_blanco'), w, h), 228, .05, .9) + ruido(w, h, 32, 2.4) + ruido(w, h, 64, 3)
    x = np.abs(((np.arange(w) / w * 2) % 1) - .5)[None, :, None]
    a *= 1.03 - .07 * x
    y = np.arange(h)[:, None, None] / h
    a *= 1 - .10 * np.exp(-((y - .62) / .05) ** 2) * np.abs(ruido(w, h, 16, 1)).clip(0, 1)
    a *= 1 - .12 * np.clip((y - .82) / .14, 0, 1)
    for c in (0, w // 2):
        a[:, c:c + 2] *= .58
        a[:, c + 2:c + 3] = np.minimum(255, a[:, c + 2:c + 3] * 1.08)
    z = h - round(h * .05)
    a[z:] *= .40
    a[z - 1:z] = np.minimum(255, a[z - 1:z] * 1.1)
    return img(a)


def losa(w, h):
    """Losa pintada vista desde abajo: huella de la cimbra en tableros y un tubo ahogado."""
    a = neutro(mosaico(fuente('piso_concreto_aparente_cimbra'), w, h), 232, .06, .55) + ruido(w, h, 64, 2.5)
    for c in (0, w // 2):
        a[c:c + 1] *= .86
        a[:, c:c + 1] *= .86
    return img(a)


def plafon(w, h):
    a = neutro(rgb(mide(fuente('piso_plafon_oficina'), w, h)), 234, .10, 1.0)
    return img(a)


def concreto(w, h):
    a = neutro(mosaico(fuente('piso_concreto_aparente_cimbra'), w, h), 216, .10, 1.15) * .6 + neutro(mosaico(fuente('piso_cemento_pulido'), w, h), 216, .1, 1.5) * .4
    return img(a + ruido(w, h, 64, 3))


def corredor(w, h):
    """Firme de concreto pulido en cuatro losas de 1.2 m."""
    a = neutro(mosaico(fuente('piso_cemento_pulido'), w, h), 206, .18, 1.9) * .7 + neutro(mosaico(fuente('piso_azotea_concreto_grietas'), w, h), 206, .2, 1.0) * .3
    a += ruido(w, h, 32, 2.5) + ruido(w, h, 64, 3)
    p = w // 2
    for c in (0, p):
        a[c:c + 2] *= .62
        a[:, c:c + 2] *= .62
        a[c + 2:c + 3] *= 1.07
        a[:, c + 2:c + 3] *= 1.07
    return img(a)


def azulejo(w, h):
    a = rgb(mide(fuente('interior_muro_bano_escolar_rayado'), w, h))
    return img(np.clip(a * 1.06, 0, 255))


def piso_bano(w, h):
    a = neutro(mosaico(fuente('piso_loseta_blanca_bano'), w, h, 2), 206, .2, 2.0) + ruido(w, h, 32, 4)
    return img(a)


def escalon(w, h):
    """Mitad de arriba: huella con franja antiderrapante en la nariz (abajo). Mitad de abajo: peralte."""
    a = neutro(mosaico(fuente('piso_cemento_pulido'), w, w), 212, .12, 2.0)[:h] + ruido(w, h, 32, 3)
    m = h // 2
    a[m - 15:m - 5] = np.array([58, 56, 58]) + ruido(w, 10, 2, 9)
    a[m - 5:m - 1] = np.array([214, 168, 48]) + ruido(w, 4, 4, 9)
    a[m:] *= .80
    a[m:m + 3] *= .7
    a[h - 5:] *= .78
    return img(a)


def madera_n(w, h):
    return img(neutro(rgb(mide(fuente('piso_tarima_madera'), w, h)), 196, .42, 1.1))


def melamina(w, h):
    """Cubierta de mesa escolar: chapa clara con rayones."""
    a = rgb(mide(fuente('piso_duela_gimnasio').crop((0, 0, 1024, 250)), w, h))
    a = neutro(a, 200, .55, .55)
    q = img(a)
    d = ImageDraw.Draw(q)
    for _ in range(26):
        x, y = random.randrange(w), random.randrange(h)
        d.line([x, y, x + random.randrange(-14, 15), y + random.randrange(-5, 6)], fill=(random.choice([150, 226, 120]),) * 3 + (255,))
    return q


def metal(w, h):
    return img(neutro(rgb(mide(fuente('interior_refrigerador_cocina').crop((60, 60, 470, 700)), w, h)), 206, .1, 1.1))


def liso(w, h):
    a = neutro(mosaico(fuente('piso_impermeabilizante_blanco'), w, h), 240, .04, .5) + ruido(w, h, 32, 1.4)
    return img(a)


def pizarron_verde(w, h):
    """El pizarrón de las fórmulas, a lo ancho: marco y fórmulas del de GPT, tablero verde liso a los lados con gis mal borrado y unos ejes."""
    f = fuente('interior_pizarron_verde_formulas')
    H = f.height
    m = round(H * .055)
    k = h / H
    verde = rgb(mide(fuente('piso_pizarron_verde'), h, h))
    dentro = rgb(f.crop((m, m, H - m, H - m)))
    tono = np.median(dentro.reshape(-1, 3), 0)
    verde = np.clip(verde * (tono / verde.mean((0, 1))), 0, 255)
    a = np.tile(verde, (1, w // h + 1, 1))[:, :w]
    b = Image.fromarray(a.astype(np.uint8))
    nube = Image.new('L', (w, h), 0)
    d = ImageDraw.Draw(nube)
    for _ in range(26):
        x, y, r = random.randrange(w), random.randrange(h), random.randrange(18, 70)
        d.ellipse([x - r * 1.9, y - r * .35, x + r * 1.9, y + r * .35], fill=random.randrange(6, 26))
    nube = nube.filter(ImageFilter.GaussianBlur(9))
    b.paste((216, 226, 214), (0, 0), nube)
    g = mide(f.crop((m, m, H - m, H - m)), round((H - 2 * m) * k), round((H - 2 * m) * k))
    gis = np.clip((lum(rgb(g)) - lum(tono[None])[0] - 26) / 70, 0, 1) * 255
    px = round(w * .50)
    b.paste((232, 238, 228), (px, m and round(m * k)), Image.fromarray(gis.astype(np.uint8)))
    t = Image.new('L', (w * 2, h * 2), 0)                                # lo escrito a mano, al doble y reducido
    d = ImageDraw.Draw(t)
    trazo = lambda p, g=4: d.line([(x + random.uniform(-1.4, 1.4), y + random.uniform(-1.4, 1.4)) for x, y in p], fill=random.randrange(200, 250), width=g)
    ox, oy = 150, 360
    trazo([(ox, 70), (ox, oy + 50)]); trazo([(ox - 50, oy), (ox + 330, oy)])
    trazo([(ox - 8, 84), (ox, 68), (ox + 8, 84)]); trazo([(ox + 316, oy - 9), (ox + 332, oy), (ox + 316, oy + 9)])
    trazo([(ox + 6 * i, oy - 150 * np.sin(i / 50 * 2 * np.pi * 1.25) * np.exp(-i / 60)) for i in range(51)], 5)
    for i in range(1, 6):
        trazo([(ox + 55 * i, oy - 8), (ox + 55 * i, oy + 8)], 3)
    letra = ImageFont.truetype('segoepr.ttf', 36)
    d.text((ox + 30, 44), 'f(t) = e    sen ωt', font=letra, fill=236)
    d.text((ox + 148, 34), '-at', font=ImageFont.truetype('segoepr.ttf', 24), fill=230)
    d.text((ox + 40, oy + 40), '∫ f(t) dt  = ?', font=ImageFont.truetype('segoeui.ttf', 46), fill=224)
    t = t.resize((w, h), Image.LANCZOS)
    b.paste((234, 240, 230), (0, 0), t)
    a = np.asarray(b, np.float32).copy()
    marco = rgb(mide(f, h, h))                                            # marco de madera de la fuente, en sus cuatro lados
    g = max(4, round(m * k * .85))
    sup = np.tile(marco[:, h // 4:3 * h // 4], (1, w // (h // 2) + 1, 1))[:, :w]
    a[:g] = sup[:g]
    a[-g:] = sup[-g:]
    a[:, :g] = marco[:, :g]
    a[:, -g:] = marco[:, -g:]
    return img(a)


def pizarron_blanco(w, h):
    """Pizarrón blanco con un diagrama de flujo a plumón, sin palabras."""
    f = fuente('interior_pizarron_blanco')
    k = h / f.height
    a = rgb(mide(f, h, h))
    c = h // 2
    a = np.concatenate([a[:, :c], np.tile(a[:, c - 30:c + 30], (1, (w - h) // 60 + 1, 1))[:, :w - h], a[:, c:]], 1)
    b = Image.fromarray(a.astype(np.uint8)).resize((w * 2, h * 2), Image.BICUBIC)
    d = ImageDraw.Draw(b)
    Z, R, N = (34, 62, 150), (186, 42, 44), (40, 44, 52)
    j = lambda: random.uniform(-2, 2)
    linea = lambda p, t, g=5: d.line([(x + j(), y + j()) for x, y in p], fill=t, width=g, joint='curve')
    caja = lambda x, y, u, v, t: linea([(x, y), (x + u, y), (x + u, y + v), (x, y + v), (x, y)], t)
    rombo = lambda x, y, r, t: linea([(x, y - r * .7), (x + r, y), (x, y + r * .7), (x - r, y), (x, y - r * .7)], t)
    def flecha(x0, y0, x1, y1, t):
        linea([(x0, y0), (x1, y1)], t, 4)
        n = np.hypot(x1 - x0, y1 - y0); ux, uy = (x1 - x0) / n, (y1 - y0) / n
        linea([(x1 - ux * 16 - uy * 9, y1 - uy * 16 + ux * 9), (x1, y1), (x1 - ux * 16 + uy * 9, y1 - uy * 16 - ux * 9)], t, 4)
    d.ellipse([100, 52, 220, 108], outline=Z, width=5); flecha(160, 110, 160, 150, N); caja(92, 152, 136, 62, Z); flecha(160, 216, 160, 250, N)
    rombo(160, 306, 74, R); flecha(236, 306, 330, 306, N); caja(332, 274, 138, 62, Z); flecha(160, 360, 160, 412, N); d.ellipse([100, 414, 220, 470], outline=Z, width=5)
    for y in (172, 190):
        linea([(108 + 6 * i, y + 5 * np.sin(i * 1.7)) for i in range(16)], (80, 84, 92), 3)
    linea([(348 + 6 * i, 304 + 5 * np.sin(i * 1.9)) for i in range(17)], (80, 84, 92), 3)
    # circuito: fuente, resistencia, capacitor y tierra
    x, y = 590, 130
    linea([(x, y + 110), (x, y), (x + 70, y)], N); linea([(x + 70 + i * 12, y + (0 if i in (0, 9) else 15 * (-1) ** i)) for i in range(10)], N)
    linea([(x + 178, y), (x + 300, y), (x + 300, y + 92)], N); linea([(x + 268, y + 92), (x + 332, y + 92)], N); linea([(x + 268, y + 108), (x + 332, y + 108)], N)
    linea([(x + 300, y + 108), (x + 300, y + 220), (x, y + 220), (x, y + 172)], N); d.ellipse([x - 31, y + 110, x + 31, y + 172], outline=R, width=5)
    linea([(x - 14, y + 141), (x - 5, y + 130), (x + 5, y + 152), (x + 14, y + 141)], R, 4)
    for i, q in enumerate((46, 30, 14)):
        linea([(x + 150 - q / 2, y + 222 + 12 * (i + 1)), (x + 150 + q / 2, y + 222 + 12 * (i + 1))], N, 4)
    linea([(x + 20 + i * 5, y - 60 + 26 * np.sin(i / 4.2)) for i in range(60)], (30, 110, 70), 4)
    return b.resize((w, h), Image.LANCZOS).convert('RGBA')


def puerta_ocre(w, h):
    """Hoja de lámina ocre de los salones de la ESCOM."""
    q = mide(fuente('obj_puerta_salon').crop((26, 14, 1000, 1010)), w, h)
    return teñir(q, (196, 138, 40), None, .78)


def puerta_lamina(w, h):
    q = mide(fuente('interior_puerta_salon_por_dentro').crop((36, 30, 990, 1000)), w, h)
    return img(neutro(rgb(q), 208, .25, .9))


def mampara(w, h):
    a = neutro(rgb(mide(fuente('interior_locker_gris').crop((40, 420, 700, 1000)), w, h)), 212, .15, .55)
    q = img(a)
    d = ImageDraw.Draw(q)
    d.rectangle([0, 0, w - 1, h - 1], outline=(150, 152, 154, 255), width=3)
    d.rectangle([w - 24, h * .48, w - 10, h * .52], fill=(120, 122, 126, 255)); d.rectangle([w - 22, h * .485, w - 12, h * .50], fill=(226, 228, 230, 255))
    for y in (.1, .86):
        d.rectangle([3, h * y, 10, h * (y + .05)], fill=(128, 130, 134, 255))
    return q


def afuera(w, h, semilla=3):
    """Lo que se adivina detrás de un vidrio esmerilado: cielo, copas y un edificio, muy borrosos."""
    r = np.random.default_rng(semilla)
    y = np.linspace(0, 1, h)[:, None, None]
    a = (np.array([214, 228, 238]) * (1 - y) + np.array([236, 236, 226]) * y) * np.ones((h, w, 1))
    b = Image.fromarray(a.astype(np.uint8))
    d = ImageDraw.Draw(b)
    d.rectangle([w * .52, h * .30, w, h], fill=(206, 200, 190))
    for i in range(5):
        d.rectangle([w * (.56 + i * .09), h * .40, w * (.61 + i * .09), h * .62], fill=(150, 164, 172))
    for _ in range(26):
        x, yy, q = r.uniform(-.1, .62) * w, r.uniform(.42, .95) * h, r.uniform(.07, .17) * w
        t = r.integers(-16, 16)
        d.ellipse([x - q, yy - q * .8, x + q, yy + q * .8], fill=(120 + int(t), 146 + int(t), 96 + int(t)))
    return b.filter(ImageFilter.GaussianBlur(w * .028))


def ventana(w, h):
    """Ventana corrida de aluminio por dentro: dos hojas, vidrio translúcido y una persiana recogida arriba."""
    b = afuera(w, h)
    a = np.asarray(b, np.float32) * .96 + ruido(w, h, 8, 1.5) + 4
    lam = np.zeros((h, w), bool)
    b = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))
    d = ImageDraw.Draw(b)
    CL, OS = (206, 210, 210), (128, 134, 136)
    def marco(x0, y0, x1, y1, g):
        d.rectangle([x0, y0, x1, y1], outline=CL, width=g)
        d.rectangle([x0 + g, y0 + g, x1 - g, y1 - g], outline=OS, width=1)
    marco(0, 0, w - 1, h - 1, 7)
    marco(6, 6, w // 2 + 5, h - 7, 6)
    marco(w // 2 - 5, 6, w - 7, h - 7, 6)
    d.rectangle([w // 2 + 6, h * .52, w // 2 + 10, h * .60], fill=(70, 74, 76))
    d.line([(w * .12, h * .86), (w * .36, h * .16)], fill=(246, 250, 250), width=3)
    d.line([(w * .17, h * .86), (w * .41, h * .16)], fill=(240, 246, 246), width=1)
    d.line([(w * .62, h * .80), (w * .82, h * .22)], fill=(244, 248, 248), width=2)
    return b.convert('RGBA')


def ventana_corredor(w, h):
    """Ventana alta que da al corredor, vista de afuera: vidrio oscuro con el reflejo del patio."""
    y = np.linspace(0, 1, h)[:, None, None]
    a = (np.array([96, 120, 132]) * (1 - y) + np.array([44, 62, 72]) * y) * np.ones((h, w, 1))
    r = rgb(afuera(w, h, 5))
    a = a * .78 + r * .22 + ruido(w, h, 16, 3)
    q = img(a)
    d = ImageDraw.Draw(q)
    for x in (0, w // 2):
        d.rectangle([x, 0, x + w // 2 - 1, h - 1], outline=(196, 200, 198, 255), width=5)
        d.rectangle([x + 5, 5, x + w // 2 - 6, h - 6], outline=(104, 110, 112, 255), width=1)
        d.line([(x + w * .1, h * .88), (x + w * .24, h * .12)], fill=(146, 168, 176, 255), width=3)
    return q


def tubos(w, h):
    """Luminaria de dos tubos vista desde abajo."""
    a = np.zeros((h, w, 3), np.float32) + np.array([232, 234, 228])
    x = (np.arange(h) / h)[:, None, None]
    a *= .90 + .10 * np.cos((x - .5) * 2 * np.pi)
    for c in (.30, .70):
        g = np.exp(-((x - c) / .085) ** 2)
        a = a * (1 - g) + np.array([255, 255, 248]) * g
        a *= 1 - .16 * np.exp(-((np.abs(x - c) - .17) / .03) ** 2)
    q = img(a)
    d = ImageDraw.Draw(q)
    d.rectangle([0, 0, w - 1, h - 1], outline=(176, 180, 178, 255), width=3)
    for i in range(1, 12):
        d.line([(w * i // 12, 3), (w * i // 12, h - 4)], fill=(206, 210, 204, 255), width=1)
    for c in (.30, .70):
        for e in (4, w - 12):
            d.rectangle([e, h * c - 8, e + 8, h * c + 8], fill=(150, 152, 150, 255))
    return q


def gabinete(w, h):
    a = np.zeros((h, w, 3), np.float32) + np.array([255, 253, 244])
    y, x = np.mgrid[0:h, 0:w] / w
    a *= (1 - .10 * (np.hypot(x - .5, y - .5) / .7) ** 2)[..., None]
    q = img(a)
    d = ImageDraw.Draw(q)
    for i in range(0, w, 16):
        d.line([(i, 0), (i, h)], fill=(232, 232, 222, 255)); d.line([(0, i), (w, i)], fill=(232, 232, 222, 255))
    d.rectangle([0, 0, w - 1, h - 1], outline=(206, 208, 204, 255), width=7)
    return q


def lomos(w, h):
    """Cuatro hileras de lomos sin el mueble: el estante se arma en 3D y cada repisa toma un tramo distinto."""
    f = fuente('interior_librero_lleno').convert('RGB')
    a = np.asarray(f, np.float32)
    H = f.height
    # Las cinco repisas del librero de GPT; se recortan solo los libros.
    filas = [(.045, .190), (.240, .392), (.435, .585), (.625, .772), (.815, .962)]
    q = Image.new('RGB', (w, h))
    p = h // 4
    for k, n in enumerate((0, 1, 3, 4)):
        y0, y1 = filas[n]
        r = f.crop((int(H * .055), int(H * y0), int(H * .945), int(H * y1)))
        q.paste(r.resize((w, p), Image.LANCZOS), (0, k * p))
    b = np.asarray(q, np.float32).copy()
    l = lum(b)[..., None]
    b = l + (b - l) * .88
    for k in range(4):
        b[k * p:k * p + 5] *= np.linspace(.45, 1, 5)[:, None, None]       # sombra de la repisa de arriba
    return img(b)


def mostrador(w, h):
    return mide(fuente('interior_mostrador_biblioteca'), w, h)


def escritorio(w, h):
    f = fuente('interior_escritorio_profesor')
    a = np.asarray(f.getchannel('A'))
    ys = np.where((a > 128).mean(1) > .5)[0]
    return teñir(mide(f.crop((0, ys.min(), f.width, ys.max())), w, h), (150, 104, 66), None, .35)


def pantalla(w, h):
    """Monitor plano con la consulta del catálogo: renglones sin letras."""
    q = Image.new('RGBA', (w * 2, h * 2), (22, 23, 26, 255))
    d = ImageDraw.Draw(q)
    d.rectangle([12, 12, w * 2 - 13, h * 2 - 24], fill=(226, 232, 238, 255))
    d.rectangle([12, 12, w * 2 - 13, 46], fill=(150, 34, 40, 255))
    d.rectangle([24, 58, 92, h * 2 - 36], fill=(198, 210, 222, 255))
    for i in range(9):
        d.rectangle([106, 62 + i * 18, 106 + random.randrange(60, 130), 68 + i * 18], fill=(70, 90, 120, 255) if i % 3 == 0 else (136, 146, 158, 255))
    for i in range(6):
        d.rectangle([32, 66 + i * 22, 32 + random.randrange(28, 52), 72 + i * 22], fill=(96, 116, 146, 255))
    return q.resize((w, h), Image.LANCZOS)


def garrafon(w, h):
    return teñir(mide(fuente('interior_garrafon_despachador'), w, h), (196, 196, 188), TURQUESA, .85)


def bote(w, h):
    f = fuente('interior_bote_basura_interior')
    return mide(f.crop((250, 20, 780, 1000)), w, h)


def locker(w, h):
    return mide(fuente('interior_locker_gris').crop((30, 20, 1000, 1000)), w, h)


def de(n, tono=None, desde=None, mezcla=.85, corte=None):
    def f(w, h):
        im = fuente(n)
        if corte:
            im = im.crop(tuple(int(im.width * c) for c in corte))
        q = mide(im, w, h)
        return teñir(q, tono, desde, mezcla) if tono else q
    return f


def planta_maceta(w, h):
    """Planta grande de interior: el follaje del hule con una maceta de barro debajo."""
    q = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    hoja = fuente('planta_helecho')
    al = np.asarray(hoja.getchannel('A')); ys, xs = np.where(al > 128)
    c = mide(hoja.crop((xs.min(), ys.min(), xs.max(), ys.max())), w, int(h * .66))
    m = fuente('planta_maceta_barro_geranio')
    al = np.asarray(m.getchannel('A')); ys, xs = np.where(al > 128)
    base = m.crop((xs.min(), int(ys.min() + (ys.max() - ys.min()) * .56), xs.max(), ys.max()))
    b = mide(base, int(w * .56), int(h * .36))
    q.paste(b, ((w - b.width) // 2, h - b.height), b)
    q.paste(c, (0, 0), c)
    a = np.asarray(q).copy()
    a[a[..., 3] < 128] = (70, 104, 44, 0)
    return Image.fromarray(a)


def arbol(n):
    def f(w, h):
        im = fuente(n)
        al = np.asarray(im.getchannel('A')); ys, xs = np.where(al > 128)
        return mide(im.crop((xs.min(), ys.min(), xs.max() + 1, ys.max() + 1)), w, h)
    return f


def fachada_escom(w, h):
    """Un módulo de 4.8 m por un piso del edificio de enfrente: antepecho, corredor en sombra con muro malva, puerta ocre y ventanas."""
    c = rgb(mide(fuente('piso_concreto_aparente_cimbra'), w, h)) * np.array([1.04, 1.02, .98])
    a = np.zeros((h, w, 3), np.float32)
    y = lambda m: int(h * (1 - m / 3.4))
    a[:] = np.array([104, 72, 104]) * .62
    a[y(3.0):y(2.2)] = np.array([48, 62, 70])
    a += ruido(w, h, 16, 3)
    q = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))
    d = ImageDraw.Draw(q)
    for i in range(5):
        x = i * w // 4
        d.rectangle([x - 1, y(3.0), x + 1, y(2.2)], fill=(132, 136, 136))
    d.rectangle([w * .18, y(2.15), w * .34, y(0)], fill=(150, 104, 34))
    d.rectangle([w * .20, y(2.08), w * .32, y(0)], fill=(104, 74, 30))
    d.rectangle([w * .56, y(1.9), w * .72, y(1.1)], fill=(140, 96, 56))
    a = np.asarray(q, np.float32).copy()
    a[y(3.4):y(3.0)] = c[y(3.4):y(3.0)] * .98
    a[y(3.0):y(3.0) + 10] *= np.linspace(.45, 1, 10)[:, None, None]
    a[y(1.05):] = c[y(1.05):] * 1.02
    a[y(1.05):y(1.05) + 2] *= 1.1
    a[y(.55):y(.55) + 2] *= .7
    g = int(w * .045)
    a[:, :g] = c[:, :g] * .96
    a[:, g:g + 5] *= .7
    return img(a)


def lamina(w, h):
    """Todo el fondo del patio en una sola lámina, para BAJA: enfrente, tres pisos con su azotea y copas de árbol. Arriba, transparente."""
    f = fachada_escom(128, 91)
    q = Image.new('RGBA', (w, h), (170, 190, 200, 0))
    p = int(h * .22)
    for j in range(3):
        for i in range(w // 73 + 1):
            q.paste(f.resize((73, p)), (i * 73, h - p * (j + 1) - int(h * .07)))
    d = ImageDraw.Draw(q)
    d.rectangle([0, h - int(h * .07), w, h], fill=(112, 128, 82, 255))
    d.rectangle([0, h - p * 3 - int(h * .07) - 7, w, h - p * 3 - int(h * .07)], fill=(188, 184, 174, 255))
    for x, n, t in ((.10, 'planta_ficus_podado_redondo', .62), (.34, 'planta_jacaranda_flor', .80), (.60, 'planta_ficus_podado_redondo', .55), (.84, 'planta_fresno_joven', .86)):
        im = arbol(n)(int(h * t * .92), int(h * t))
        q.paste(im, (int(w * x - im.width / 2), h - im.height - int(h * .02)), im)
    a = np.asarray(q).copy()
    a[a[..., 3] < 128] = (150, 160, 130, 0)
    return Image.fromarray(a)


LETRAS = '0123456789ABCDEFGHIJKLMNÑOPQRSTUVWXYZ·-.ÁÉÍÓÚ:/()&+'


def letras(w, h):
    """Letras y números blancos sobre transparente, uno por cuadro de 32 × 64, para armar los letreros de cada puerta."""
    q = Image.new('L', (w * 2, h * 2), 0)
    d = ImageDraw.Draw(q)
    for i, c in enumerate(LETRAS):
        x, y = (i % 16) * 64, (i // 16) * 128
        t = 104
        while True:
            f = ImageFont.truetype('arialbd.ttf', t)
            b = d.textbbox((0, 0), c, font=f)
            if b[2] - b[0] <= 56:
                break
            t -= 4
        f = ImageFont.truetype('arialbd.ttf', 104)
        g = Image.new('L', (160, 160), 0)
        ImageDraw.Draw(g).text((20, 10), c, font=f, fill=255)
        b = g.getbbox()
        g = g.crop((b[0], 10 + 4, b[2], 10 + 126))
        an = min(56, g.width)
        g = g.resize((an, 122), Image.LANCZOS)
        q.paste(g, (x + (64 - an) // 2, y + 3))
    a = np.asarray(q.resize((w, h), Image.LANCZOS))
    return img(np.full((h, w, 3), 255.), np.where(a > 110, 255, 0))


def pasto(w, h):
    return img(rgb(mide(Image.open(os.path.join(F, 'pasto.png')).convert('RGBA'), w, h)) * .95)


def cancel(w, h):
    """Puerta doble de vidrio de la UAM."""
    return mide(fuente('obj_puerta_cristal'), w, h)


# nombre: (ancho, alto en cuadros de 128 px, receta)
R = {
    'piso_salon_n': (2, 2, loseta('piso_piso_terrazo', 1, 8, 214, 4, .84)), 'piso_corredor_n': (2, 2, corredor),
    'piso_loseta_grande_n': (2, 2, loseta('piso_marmol_blanco', 1, 4, 222, 3, .74, 2, .8)), 'plafon_losa_n': (2, 2, losa), 'plafon_oficina_n': (2, 2, plafon),
    'muro_salon_n': (2, 2, muro(False)), 'muro_salon_usado_n': (2, 2, muro(True)), 'muro_corredor_n': (2, 2, panel_corredor),
    'muro_bano': (2, 2, azulejo), 'piso_bano_n': (2, 2, piso_bano), 'concreto_n': (2, 2, concreto), 'madera_n': (2, 2, madera_n),
    'pizarron_verde': (4, 2, pizarron_verde), 'pizarron_blanco': (4, 2, pizarron_blanco), 'lamina_patio': (4, 2, lamina), 'letras': (4, 2, letras),
    'ventana_salon': (2, 2, ventana), 'ventilador': (2, 2, de('interior_ventilador_techo', (206, 206, 198), TURQUESA)), 'tablero_avisos': (2, 2, de('interior_tablero_avisos')),
    'libros_lomos': (2, 2, lomos), 'mostrador': (2, 2, mostrador), 'escritorio': (2, 2, escritorio), 'puerta_cristal': (2, 2, cancel),
    'arbol_ficus': (2, 2, arbol('planta_ficus_podado_redondo')), 'arbol_jacaranda': (2, 2, arbol('planta_jacaranda_flor')), 'fachada_escom': (2, 2, fachada_escom),
    'cuadro_paisaje': (2, 2, de('interior_cuadro_paisaje')), 'vitrina': (2, 2, de('interior_vitrina_trofeos')), 'mapa_red': (2, 2, de('interior_mapa_red_inventado')),
    'puerta_ocre': (1, 2, puerta_ocre), 'puerta_lamina_n': (1, 2, puerta_lamina), 'mampara_n': (1, 2, mampara), 'maquina_refrescos': (1, 2, de('obj_maquina_refrescos')), 'maquina_botanas': (1, 2, de('obj_maquina_botanas')),
    'planta_maceta': (1, 2, planta_maceta), 'melamina_n': (2, 1, melamina), 'escalon_n': (2, 1, escalon), 'ventana_corredor': (2, 1, ventana_corredor), 'luz_tubos': (2, 1, tubos),
    'luz_gabinete': (1, 1, gabinete), 'metal_n': (1, 1, metal), 'liso_n': (1, 1, liso), 'reloj': (1, 1, de('interior_reloj_pared')), 'extintor': (1, 1, de('interior_extintor_nicho')),
    'espejo': (1, 1, de('interior_espejo')), 'locker': (1, 1, locker), 'garrafon': (1, 1, garrafon), 'bote': (1, 1, bote), 'pantalla': (1, 1, pantalla), 'caja_carton': (1, 1, de('obj_cajas_carton')),
    'archivero': (1, 1, de('interior_archivero_metalico', (150, 152, 150), TURQUESA)), 'pasto': (1, 1, pasto), 'arbusto': (1, 1, arbol('planta_arrayan_recortado')), 'maceton': (1, 1, arbol('planta_maceton_concreto')),
    **{n: (1, 1, de('letrero_' + n)) for n in ('salida', 'ruta_evacuacion', 'extintor', 'caso_sismo', 'punto_reunion', 'banos_hombres', 'banos_mujeres', 'biblioteca', 'silencio', 'no_fumar', 'no_correr', 'no_tirar_basura',
                                               'solo_personal_autorizado', 'casilleros', 'feria_libro', 'asamblea_estudiantil', 'torneo_futbol', 'clases_matematicas', 'tesis_urgentes', 'toquin_explanada') if n != 'extintor'},
    'letrero_extintor': (1, 1, de('letrero_extintor')),
}


def nueva05(n):
    r = glob.glob(os.path.join(F, '05', '*', n + '.png'))
    return Image.open(r[0]).convert('RGBA') if r else None


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--png')
    o = p.parse_args()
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
        im = nueva05(n)
        im = mide(im, w, h) if im else f(w, h)
        assert im.size == (w, h), n
        hoja.paste(im, (i * U, j * U))
        celdas[n] = [i * U, j * U, w, h]
    os.makedirs(os.path.dirname(SALIDA), exist_ok=True)
    hoja.save(SALIDA, 'WEBP', quality=88, method=4, exact=True, alpha_quality=100)
    json.dump({'nota': 'Lo escribe atlas_base.py: x, y, ancho y alto en pixeles de cada recorte.', 'archivo': 'interiores/interiores_base.webp', 'ancho': LADO, 'alto': LADO, 'letras': LETRAS, 'celdas': celdas},
              open(os.path.join(AQUI, 'celdas_base.json'), 'w', encoding='utf8', newline='\n'), ensure_ascii=False, indent=1)
    if o.png:
        hoja.save(o.png, compress_level=1)
    print(len(celdas), 'recortes,', int(lleno.sum()), 'de', lleno.size, 'cuadros;', os.path.getsize(SALIDA) // 1024, 'KB')


if __name__ == '__main__':
    main()
