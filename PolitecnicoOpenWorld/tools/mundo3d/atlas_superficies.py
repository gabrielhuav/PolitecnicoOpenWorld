# Hoja "superficies": 16 materiales que empalman por los cuatro lados.
import numpy as np
from atlas_base import *


def hiladas(l, nx, ny, junta=1.0, desfase=.5, espiga=False, bisel=1.0):
    """Mapa de piezas: (tono por pieza -1..1, id, borde 0..1, u, v). nx, ny = piezas por celda."""
    x, y = l.coords()
    if espiga:                       # espiga 2:1; nx = módulos por celda (múltiplo de 4)
        u = l.w / nx
        i, j = np.floor(x / u).astype(int), np.floor(y / u).astype(int)
        m = (i - j) % 4
        ho = m < 2
        i0, j0 = np.where(ho, i - m, i), np.where(ho, j, j - np.where(m == 3, 0, 1))
        lx, ly = x - i0 * u, y - j0 * u
        W, H = np.where(ho, 2 * u, u), np.where(ho, u, 2 * u)
        ident = (i0 % nx) * 997 + (j0 % nx) * 31 + ho
    else:
        W, H = np.full_like(x, l.w / nx), np.full_like(x, l.h / ny)
        j = np.floor(y / H).astype(int)
        xs = x + (j % 2) * desfase * W
        i = np.floor(xs / W).astype(int)
        lx, ly = xs - i * W, y - j * H
        ident = (i % nx) * 997 + (j % ny) * 31
    d = np.minimum(np.minimum(lx, W - lx), np.minimum(ly, H - ly))
    tabla = l.rng.standard_normal(200003).astype(np.float32)
    tono = tabla[(ident * 7919) % 200003]
    borde = np.clip((d - junta / 2) / max(bisel, 1e-3), 0, 1)
    return tono, ident, borde, lx / W, ly / H


def tonos(l, ident, paleta):
    """Color por pieza tomado de una paleta."""
    p = np.array([rgb(c) for c in paleta])
    r = l.rng.integers(0, len(p), 200003)
    return p[r[(ident * 104729) % 200003]]


def fisura(l, x, y, ang, largo, ancho=.5, col='#48453f', op=.6, ramas=2):
    """Grieta con rumbo fijo: quebrada, sin rizos de garabato."""
    r, pts, lado = l.rng, [(x, y)], 0.0
    n = max(2, int(largo / 3))
    for k in range(1, n + 1):
        lado = lado * .72 + r.normal(0, 1.25)
        t = k * largo / n
        pts.append((x + np.cos(ang) * t - np.sin(ang) * lado, y + np.sin(ang) * t + np.cos(ang) * lado))
    l.linea(pts, ancho, col, op=op, dz=-1)
    for _ in range(ramas):
        k = int(r.integers(1, n))
        fisura(l, *pts[k], ang + r.choice([-1, 1]) * r.uniform(.5, 1.1), largo * r.uniform(.22, .4), ancho * .8, col, op * .85, 0)


@celda('asfalto', tile=True, enfoque=.75, grano=.008)
def asfalto():
    """x = todo el ancho del arroyo, y = 8 m de calle. Un texel mide casi 10 cm: el detalle va en manchas, bacheo y grietas, no en grano."""
    l = Lienzo('#82807b', semilla('asfalto'), tile=True)
    x, y = l.coords()
    l.tono(1 + .030 * l.ruido(3, oct=3) + .026 * l.ruido(11, oct=2) + .020 * l.ruido(44, oct=1) + .020 * l.ruido(80, oct=1))
    for c0 in (32, 96):                                              # huellas de llanta y goteo de aceite por carril
        d = np.abs(x - c0 + l.ruido(2, 2, oct=2) * 1.4)
        l.tono(1 - .045 * np.exp(-((d - 12) / 5.5) ** 2) * (1 + .4 * l.ruido(6, 3, oct=2)))
        l.tinte('#55524f', np.exp(-(d / 4.5) ** 2) * suave(l.ruido(5, 9, oct=2), -.4, 1.8) * .30)
    orilla = np.minimum(x, 128 - x)
    l.tinte('#9b9384', suave(8 - orilla + l.ruido(5, 9, oct=3) * 2.4, 0, 9) * .34)      # polvo junto a la guarnicion
    f1, f2, _ = _voronoi(l, 25, 1.0)                                    # piel de cocodrilo donde mas pisan: menuda y rota, sin gajos grandes que parezcan caparazón
    red = np.clip(1.0 - (f2 - f1), 0, 1) * suave(l.ruido(4, 5, oct=2) + .5 * np.exp(-((np.abs(x - 64) - 32) / 15) ** 2), .8, 1.7) * suave(l.ruido(17, oct=2), -1.0, .5)
    l.tinte('#4d4a46', red * .42)
    for cx, cy, a, b, col, op in ((87, 38, 10, 15, '#6a6865', .6), (25, 103, 13, 7, '#716f6c', .55)):
        d = np.maximum(np.abs(x - cx + (y - cy) * .06) - a, np.abs(y - cy - (x - cx) * .05) - b) + l.ruido(7, oct=3) * 1.1
        l.tinte(col, suave(-d, -.6, .9) * op)                        # bacheo viejo con su orilla de chapopote
        l.tinte('#4c4a47', np.clip(1.0 - np.abs(d), 0, 1) * suave(l.ruido(9, oct=2), -1.2, .6) * .42)
    yy = np.linspace(0, 128, 43)
    for x0, fase, op in ((64, .4, .46), (13, 2.2, .26)):             # juntas largas selladas
        q = l.rng.normal(0, .55, 43)
        q[-1] = q[0]
        l.linea([(x0 + 1.5 * np.sin(v * 2 * np.pi / 128 * 2 + fase) + e, v) for v, e in zip(yy, q)], .75, '#45433f', op=op)
    fisura(l, 66, 62, .16, 58, .5, op=.55)
    fisura(l, 10, 46, -.12, 48, .5, op=.5)
    fisura(l, 100, 88, 1.25, 34, .45, op=.5, ramas=1)
    fisura(l, 44, 6, 1.75, 40, .45, op=.45, ramas=1)
    l.luz(.35, .12, .2, largo=5)
    return l


@celda('banqueta', tile=True, enfoque=.75, grano=.008)
def banqueta():
    """Losas de concreto de 1 m. Gris casi neutro: el juego la tine de crema y con la luz de la tarde un cafe parecia duela."""
    l = Lienzo('#a9a8a5', semilla('banqueta'), tile=True)
    t, idn, b, u, v = hiladas(l, 4, 4, .75, 0, bisel=.7)
    l.tono(1 + .030 * t + .026 * l.ruido(4, oct=3) + .020 * l.ruido(18, oct=2) + .018 * l.ruido(70, oct=1))
    l.tinte('#8b8983', suave(l.ruido(7, oct=3), .8, 2.4) * .38)
    l.tinte('#bfbdb8', suave(l.ruido(6, oct=3), .9, 2.3) * .38)
    k = (idn * 7919) % 17
    l.tinte('#94959a', (k == 3) * .45)                                  # losa repuesta y losa mas nueva
    l.tinte('#b9b6ae', (k == 9) * .5)
    fisura(l, 5, 14, .5, 26, .45, '#6c6a65', .6, 1)
    fisura(l, 70, 76, -.75, 28, .45, '#6c6a65', .55, 1)
    fisura(l, 104, 4, 1.9, 22, .4, '#6c6a65', .5, 0)
    r = l.rng
    for _ in range(15):                                                 # chicles
        l.elipse(r.uniform(2, 126), r.uniform(2, 126), r.uniform(.5, .8), None, '#6f6d69', op=.4)
    for cx, cy, s1, s2 in ((64, 64, -1, 1), (96, 32, 1, 1), (32, 96, 1, -1)):   # esquinas despostilladas
        q = r.uniform(3.5, 6)
        l.poli([(cx, cy), (cx + s1 * q, cy), (cx + s1 * q * .4, cy + s2 * q * .5), (cx, cy + s2 * q * .8)], '#8b867d', op=.7, dz=-1.5)
    l.z += b * 1.6
    l.tinte('#74716a', (1 - b) * (.5 + .12 * l.ruido(6, oct=2)))
    l.tinte('#75794f', (1 - b) * suave(l.ruido(4, oct=3), .7, 1.9) * .55)     # pasto en las juntas
    l.luz(.7, .25, .3, largo=6)
    return l


@celda('adoquin_rojo', tile=True, enfoque=1.0, grano=.012)
def adoquin_rojo():
    l = Lienzo('#a5523c', semilla('adoquin_rojo'), tile=True)
    t, idn, b, u, v = hiladas(l, 16, 16, 1.0, espiga=True, bisel=1.2)
    l.c[:] = tonos(l, idn, ['#a9543c', '#b3603f', '#97493a', '#b86c4a', '#9f5745', '#8c4437'])
    l.tono(1 + .06 * t + .05 * l.ruido(60, oct=2) + .05 * l.ruido(3, oct=3))
    l.tinte('#c79a78', suave(l.ruido(22, oct=3), 1.2, 2.4) * .55)
    l.tinte('#5d3a2e', suave(l.ruido(5, oct=3), .9, 2.4) * .5)
    l.tinte('#7d6a58', (1 - b) * .85)
    l.tinte('#6d7046', (1 - b) * suave(l.ruido(4, oct=3), .2, 1.5) * .7)
    l.z += b * 6 + l.ruido(50, oct=2) * .4
    l.ondula(.7, 14)
    l.luz(.8, .35, .35, largo=8)
    return l


@celda('adoquin_gris', tile=True, enfoque=1.0, grano=.013)
def adoquin_gris():
    l = Lienzo('#8f8c86', semilla('adoquin_gris'), tile=True)
    t, idn, b, u, v = hiladas(l, 8, 16, 1.1, .5, bisel=1.3)
    l.c[:] = tonos(l, idn, ['#949088', '#a29d93', '#86837e', '#9a9183', '#8b8d8c'])
    l.tono(1 + .07 * t + .06 * l.ruido(70, oct=2) + .05 * l.ruido(3, oct=3))
    l.tinte('#6b665e', suave(l.ruido(7, oct=3), 1, 2.4) * .5)
    l.tinte('#6a6255', (1 - b) * .8)
    l.tinte('#6f7a49', (1 - b) * suave(l.ruido(5, oct=3), .1, 1.4) * .75)
    l.z += b * 6 + l.ruido(50, oct=2) * .4
    l.ondula(.8, 14)
    l.luz(.8, .35, .35, largo=8)
    return l


@celda('pasto', tile=True, enfoque=.6, grano=.006)
def pasto():
    """Pasto a medio regar. La celda cubre 8 m: cada pincelada es una mata, no una hoja."""
    l = Lienzo('#78854a', semilla('pasto'), tile=True)
    seco = .7 * l.ruido(4, oct=3) + .45 * l.ruido(15, oct=2)
    l.tono(1 + .05 * l.ruido(5, oct=4))
    l.tinte('#9c9656', suave(seco, .3, 1.9) * .55)
    l.tinte('#94825a', suave(seco, 1.5, 2.5) * .6)
    l.tinte('#5f7440', suave(-seco, .6, 2.0) * .5)
    r = l.rng
    verdes, secas = ['#6b7c41', '#82904f', '#8c9853', '#617340'], ['#a39b58', '#94904f', '#aca060']
    for _ in range(1500):
        x, y = r.uniform(0, 128, 2)
        q = seco[int(y * S) % l.H, int(x * S) % l.W]
        c = secas[r.integers(0, 3)] if q > r.normal(1.0, .6) else verdes[r.integers(0, 4)]
        h, dx = r.uniform(2.0, 4.2), r.normal(0, 1.2)
        l.linea([(x, y), (x + dx * .4, y - h * .6), (x + dx, y - h)], r.uniform(.7, 1.3), rgb(c) * r.uniform(.94, 1.07), dz=.5, op=.8)
    for _ in range(9):                                               # trebol y hojas secas
        l.elipse(r.uniform(0, 128), r.uniform(0, 128), 1.0, .7, ['#8f7044', '#d9d29a'][r.integers(0, 2)], op=.65)
    l.luz(.5, .18, .3, largo=6)
    return l


@celda('tierra', tile=True, enfoque=.65, grano=.006)
def tierra():
    l = Lienzo('#a08763', semilla('tierra'), tile=True)
    l.tono(1 + .055 * l.ruido(4, oct=4) + .022 * l.ruido(24, oct=2))
    l.tinte('#816849', suave(l.ruido(4, oct=4), .5, 2.2) * .5)
    l.tinte('#b9a37d', suave(l.ruido(5, oct=4), .7, 2.2) * .5)
    l.tinte('#7d8050', suave(l.ruido(6, oct=3), 1.3, 2.5) * .5)      # hierba rala
    r = l.rng
    for k in range(210):                                             # piedritas; pocas grandes y del tono del suelo
        x, y, q = r.uniform(0, 128), r.uniform(0, 128), min(1.7, r.gamma(2, .27) + .3)
        l.elipse(x, y, q * 1.2, q, mez('#8d7a60', '#b8a88c', r.random()), var=.05, bola=True, dz=q * 2.2, rot=r.uniform(0, 180))
    l.z += l.ruido(16, oct=3) * .9
    l.luz(.8, .3, .3, largo=7)
    return l


def _voronoi(l, n, jit=.8):
    """F1, F2 e id de un mosaico irregular periódico de n x n piedras."""
    r = l.rng
    gx, gy = np.meshgrid(np.arange(n), np.arange(n))
    P = np.stack([(gx + .5 + .5 * (gy % 2) + r.uniform(-.5, .5, gx.shape) * jit), (gy + .5 + r.uniform(-.5, .5, gx.shape) * jit)], -1).reshape(-1, 2) * l.w / n
    x, y = l.coords()
    x = x + l.ruido(10, oct=2) * .7
    y = y + l.ruido(10, oct=2) * .7
    f1 = np.full(x.shape, 1e9, np.float32)
    f2, ident = f1.copy(), np.zeros(x.shape, int)
    for k, (a, b) in enumerate(P):
        for ox in (-l.w, 0, l.w):
            for oy in (-l.h, 0, l.h):
                if not (-30 < a + ox < l.w + 30 and -30 < b + oy < l.h + 30):
                    continue
                d = np.hypot((x - a - ox) * .86, y - b - oy).astype(np.float32)
                g = d < f1
                f2 = np.where(g, f1, np.minimum(f2, d))
                f1 = np.where(g, d, f1)
                ident = np.where(g, k, ident)
    return f1, f2, ident


@celda('piedra_volcanica', tile=True, enfoque=1.0, grano=.013)
def piedra_volcanica():
    l = Lienzo('#5c5753', semilla('piedra_volcanica'), tile=True)
    f1, f2, idn = _voronoi(l, 8)
    b = np.clip((f2 - f1 - 1.7) / 2.2, 0, 1)
    l.c[:] = tonos(l, idn, ['#5f5a57', '#6e6762', '#4f4b4b', '#776a5e', '#5a5558', '#685f58'])
    l.tono(1 + .1 * l.ruido(26, oct=3) + .07 * l.ruido(4, oct=2))
    l.tinte('#2e2a29', suave(l.ruido(44, oct=2), 1.1, 1.9) * b * .75)      # poros
    l.tinte('#8d8378', suave(l.ruido(30, oct=2), 1.3, 2.2) * b * .5)
    junta = 1 - suave(b, .05, .3)
    l.tinte(mez('#b8aa92', '#94866f', .3), junta * .95)
    l.tono(1 + .09 * l.ruido(40, oct=2), junta)
    l.tinte('#6e7448', suave(l.ruido(4, oct=3), 1.0, 2.2) * .3)
    l.z += np.sqrt(b) * 9 + l.ruido(28, oct=3) * .8 * b
    l.luz(.85, .4, .35, largo=12)
    return l


@celda('concreto', tile=True, enfoque=.75, grano=.007)
def concreto():
    """Concreto aparente: huella tenue de la cimbra de tablas y escurrimientos. Con vetas fuertes parecia madera."""
    l = Lienzo('#a6a29a', semilla('concreto'), tile=True)
    x, y = l.coords()
    fila = np.floor(y / 16).astype(int) % 8
    corte = l.rng.uniform(0, 128, 8)[fila]                               # cada tabla se corta en otro lugar
    pieza = (((x - corte) % 128) > 64) * 8 + fila
    l.tono(1 + .020 * l.rng.standard_normal(16).astype(np.float32)[pieza] + .030 * l.ruido(3, oct=4) + .016 * l.ruido(12, 40, oct=1) + .018 * l.ruido(70, oct=1))
    l.tinte('#827d73', suave(l.ruido(30, 3, oct=2), .8, 2.8) * suave(l.ruido(3, oct=2), -.6, 1.2) * .42)   # escurrimientos, a tramos
    l.tinte('#bcb7ac', suave(l.ruido(5, oct=4), 1.0, 2.4) * .4)
    jy = np.abs((y + 8 + .35 * l.ruido(5, 8, oct=2)) % 16 - 8)
    marca = np.clip(1.0 - jy, 0, 1) * np.clip(.5 + .5 * l.ruido(5, 8, oct=2), 0, 1)
    l.tinte('#857f74', marca * .5)
    l.z += marca * 1.0
    r = l.rng
    for i in range(6):                                                   # poros, parejos
        for j in range(6):
            l.elipse((i + r.random()) * 21.3, (j + r.random()) * 21.3, r.uniform(.3, .7), None, '#7f7a70', op=.55, dz=-.7)
    l.luz(.65, .25, .3, largo=6)
    return l


@celda('tabique', tile=True, enfoque=1.0, grano=.013)
def tabique():
    l = Lienzo('#a9563d', semilla('tabique'), tile=True)
    t, idn, b, u, v = hiladas(l, 10, 20, 1.15, .5, bisel=.7)
    l.c[:] = tonos(l, idn, ['#ab573d', '#b9654a', '#9b4c38', '#c07450', '#a4503f', '#8a4436', '#b35c3c'])
    l.tono(1 + .07 * t + .07 * l.ruido(50, oct=2) + .05 * l.ruido(3, oct=3))
    l.tinte('#5a352b', suave(l.ruido(9, oct=3), 1.2, 2.4) * b * .5)
    l.tinte('#a99b86', (1 - suave(b, 0, .6)) * .9)
    l.tono(1 + .08 * l.ruido(60, oct=2), 1 - b)
    l.tinte('#cdbda6', suave(l.ruido(8, oct=4), 1.5, 2.6) * .5)              # salitre
    l.z += b * 5 + l.ruido(60, oct=2) * .5
    l.ondula(.45, 16)
    l.luz(.85, .35, .3, largo=7)
    return l


@celda('block', tile=True, enfoque=1.0, grano=.014)
def block():
    l = Lienzo('#a19c92', semilla('block'), tile=True)
    muro_de_block(l)
    return l


def muro_de_block(l):
    """Block de cemento con junta clara; lo comparten la celda y los pisos sin aplanar."""
    t, idn, b, u, v = hiladas(l, 8, 16, 1.25, .5, bisel=.6)
    l.c[:] = tonos(l, idn, ['#a39e93', '#aca69a', '#979186', '#a6a199', '#9c9588', '#b1aa9c'])
    l.tono(1 + .035 * t + .045 * l.ruido(75, oct=2) + .035 * l.ruido(4, oct=3))
    l.tinte('#7a756b', suave(l.ruido(70, oct=1), 1.7, 2.4) * b * .5)
    l.tinte('#c6bfb0', (1 - suave(b, 0, .7)) * .9)
    pegote = suave(l.ruido(22, 44, oct=2), 1.2, 1.9) * (1 - suave(np.minimum(v, 1 - v), .05, .3))
    l.tinte('#c6bfb0', pegote * .5)
    l.tinte('#7d766a', suave(l.ruido(8, 3, oct=4), 1.0, 2.4) * .42)
    l.z += b * 3.4 + pegote * 2.6 + l.ruido(70, oct=1) * .25
    l.ondula(.35, 16)
    l.luz(.85, .35, .3, largo=7)


def descarapela(l, m, fondo='#b7ab98', borde='#8c8069', prof=2.5):
    """Pintura caída: m = mapa continuo; >0 = ya no hay pintura."""
    q = suave(m, 0, .12)
    l.tinte(fondo, q * .95)
    l.tono(1 + .07 * l.ruido(60, oct=2), q)
    l.tinte(borde, np.clip(1 - abs(m - .02) * 9, 0, 1) * .5)
    l.z -= q * prof


@celda('muro_blanco', tile=True, enfoque=.7, grano=.006)
def muro_blanco():
    """Aplanado pintado. El juego lo tine y lo repite en muros enormes: desgaste chico, parejo y sin manchas que se reconozcan."""
    l = Lienzo('#dfd8c9', semilla('muro_blanco'), tile=True)
    l.tono(1 + .016 * l.ruido(5, oct=3) + .014 * l.ruido(30, oct=2) + .010 * l.ruido(64, oct=1))
    l.tinte('#c4baa8', suave(l.ruido(30, 3, oct=2), .8, 2.8) * suave(l.ruido(4, oct=2), -.6, 1.2) * .4)    # escurrimientos finos, a tramos
    l.tinte('#ede7da', suave(l.ruido(7, 5, oct=2), .7, 2.0) * .4)         # brochazos de retoque
    n = l.ruido(9, oct=4) + .55 * l.ruido(4, oct=1)                       # escamas de pintura saltada: orilla rota, casi del mismo tono
    m = (n - 2.15) * .5
    q = suave(m, 0, .10)
    l.tinte('#cabfac', q * .9)
    l.tinte('#a89d8a', np.clip(1 - np.abs(m - .02) * 14, 0, 1) * .38)
    l.z -= q * 1.3
    r = l.rng
    for i in range(6):                                                  # grietas de aplanado, finas
        fisura(l, (i + r.random()) * 21.3, ((i * 5) % 6 + r.random()) * 21.3, r.uniform(0, 6.3), r.uniform(9, 18), .3, '#b3a896', .5, 0)
    l.z += l.ruido(30, oct=2) * .25
    l.luz(.8, .25, .2, largo=4)
    return l


@celda('lamina', tile=True, enfoque=.9, grano=.010)
def lamina():
    """Lámina acanalada de bodega: canales cada 50 cm, traslape con pijas y óxido que escurre hacia abajo (nunca en manchas redondas)."""
    l = Lienzo('#b3b8b8', semilla('lamina'), tile=True)
    x, y = l.coords()
    hoja = np.floor(x / 32).astype(int) % 4                          # hojas de un metro y pico, cada una con su tono
    l.tono(np.array([1.0, .955, 1.02, .975])[hoja])
    l.tono(1 + .028 * l.ruido(3, oct=2) + .030 * l.ruido(34, 3, oct=2) + .022 * l.ruido(110, 5, oct=1))
    abajo = ((y - 72) % 128) / 128                                   # 0 bajo el traslape, 1 al llegar al siguiente
    l.tinte('#80868a', suave(l.ruido(30, 2, oct=3) + abajo * .9, .7, 2.4) * .42)      # escurrimiento de lluvia
    ox = suave(l.ruido(26, 2, oct=3) + 2.0 * suave(abajo, .80, 1.0), 1.75, 3.3)
    l.tinte('#9a6e50', ox * .55)
    l.tinte('#754a33', suave(l.ruido(40, 3, oct=3) + 2.3 * suave(abajo, .90, 1.0), 2.5, 3.8) * .6)
    tr = abs((y - 70 + 64) % 128 - 64)
    l.tinte('#5c6062', np.clip(1.4 - tr, 0, 1) * .75)
    l.tinte('#d3d8d7', np.clip(1 - abs(y - 72.2), 0, 1) * .5)
    for k in range(0, 128, 16):
        l.elipse(k + 2, 66, .9, None, '#565351', dz=2)
        if l.rng.random() < .55:
            l.poli([(k + 1.5, 67), (k + 2.5, 67), (k + 2.3, 67 + l.rng.uniform(9, 24)), (k + 1.8, 76)], '#8a5a3c', op=.42)
    for k in range(4):                                               # junta vertical entre hojas
        l.tinte('#5f6466', np.clip(1.1 - abs(x - k * 32 - .5), 0, 1) * .45)
    l.z += np.sin(x * 2 * np.pi / 8) * 5.0 + 1.2 * (1 - ((y - 71) % 128) / 128)
    l.luz(1.0, .28, .3, largo=8)
    return l


@celda('azotea_roja', tile=True, enfoque=.7, grano=.006)
def azotea_roja():
    """Impermeabilizante terracota: rollos traslapados, polvo y charcos secos."""
    l = Lienzo('#b2593e', semilla('azotea_roja'), tile=True)
    x, y = l.coords()
    rollo = np.floor(y / 32).astype(int) % 4
    l.tono(1 + .022 * np.array([1, -.6, .5, -1], np.float32)[rollo] + .04 * l.ruido(3, oct=4) + .014 * l.ruido(6, 40, oct=2) + .012 * l.ruido(50, oct=1))
    l.tinte('#c17d61', suave(l.ruido(6, oct=4), .4, 2.4) * .34)      # deslavado
    l.tinte('#8b4a34', suave(l.ruido(6, oct=4), .8, 2.4) * .42)
    l.tinte('#b07f66', suave(l.ruido(9, oct=3), 1.3, 2.8) * .4)      # polvo
    for c0 in (0, 32, 64, 96):                                       # traslapes de los rollos
        d = (y - c0 + 64) % 128 - 64 + l.ruido(7, 2, oct=2) * .35
        l.tinte('#874633', np.clip(1.0 - np.abs(d), 0, 1) * .6)
        l.tinte('#c98468', np.clip(1.0 - np.abs(d - 1.3), 0, 1) * .3)
    n = l.ruido(5, oct=3)
    l.tinte('#cfa089', np.exp(-((n - .5) / .05) ** 2) * suave(l.ruido(5, oct=2), .2, 1.4) * .3)   # orillas de charco seco
    l.luz(.5, .2, .25, largo=5)
    return l


@celda('azulejo', tile=True, enfoque=.9, grano=.012)
def azulejo():
    l = Lienzo('#3f79a8', semilla('azulejo'), tile=True)
    t, idn, b, u, v = hiladas(l, 16, 16, 1.0, 0, bisel=.8)
    l.c[:] = tonos(l, idn, ['#3d78a9', '#4a88b6', '#356c9d', '#5a97bf', '#3f7fae', '#2f6292'])
    l.tono(1 + .05 * t + .03 * l.ruido(40, oct=2) + .03 * l.ruido(3, oct=3))
    l.tinte('#cfe4ec', np.clip(1 - abs(u + v - .62) * 5, 0, 1) * b * .17)     # brillo de esmalte
    roto = l.rng.random(200003)[(idn * 31337) % 200003] > .975
    l.tinte('#b9ab95', roto * b * .9)
    l.tinte('#c9c5b8', (1 - suave(b, .0, .5)) * .85)
    l.tinte('#6e685c', (1 - b) * suave(l.ruido(5, oct=3), .2, 1.8) * .7)
    l.tinte('#5f5a4c', suave(l.ruido(6, 3, oct=3), 1.2, 2.6) * .3)
    l.z += b * 3
    l.luz(.7, .2, .2, largo=4)
    return l


@celda('madera', tile=True, enfoque=1.0, grano=.011)
def madera():
    l = Lienzo('#8f6b48', semilla('madera'), tile=True)
    x, y = l.coords()
    w = 16
    i = np.floor(x / w).astype(int)
    pal = np.array([rgb(c) for c in ['#91694a', '#a57a50', '#7f5d42', '#9a7656', '#87674e', '#a88560', '#77563d', '#957049']])
    l.c[:] = pal[i % 8]
    corr = l.rng.uniform(0, 128, 8)[i % 8]
    veta = np.sin((x % w + 1.6 * l.ruido(8, 3, oct=3)) * 2.1 + corr)
    l.tono(1 + .07 * veta + .06 * l.ruido(90, 5, oct=2) + .05 * l.ruido(4, oct=3))
    l.tinte('#c3ab8c', suave(l.ruido(64, 4, oct=2), 1.2, 2.4) * .45)
    for _ in range(9):
        k, cy = l.rng.integers(0, 8), l.rng.uniform(0, 128)
        cx = k * w + l.rng.uniform(4, 12)
        l.elipse(cx, cy, 1.7, 2.8, '#4d3524', op=.8)
        l.elipse(cx, cy, .8, 1.5, '#2f2017', op=.9)
    d = np.minimum(x % w, w - x % w)
    for k in range(8):                                 # cabezas de tabla y clavos
        cy = (corr.min() + 37 * k + 11) % 128
        l.rect(k * w, cy, k * w + w, cy + .9, '#2b1f17', dz=-4)
        for q in (3.4, 12.6):
            l.elipse(k * w + q, cy + 4, .7, None, '#3a3532')
            l.elipse(k * w + q, cy - 3, .7, None, '#3a3532')
    b = np.clip((d - .5) / .8, 0, 1)
    l.tinte('#231a14', (1 - b) * .9)
    l.z += b * 5 + veta * .5
    l.luz(.8, .35, .3, largo=7)
    return l


@celda('persiana', tile=True, enfoque=1.0, grano=.010)
def persiana():
    l = Lienzo('#9b9d9b', semilla('persiana'), tile=True)
    x, y = l.coords()
    p = 8                                                            # potencia de 2: a lo lejos las duelas se funden parejo, sin rayas dobles
    f = ((y - 2) % p) / p                                            # y con esta fase las dos mitades de la duela pesan igual
    l.tono(1 + .035 * l.ruido(4, oct=4) + .03 * l.ruido(3, 60, oct=2))
    l.tinte('#6f6d68', suave(l.ruido(14, 3, oct=4), .8, 2.4) * .5)
    l.tinte('#87664f', suave(l.ruido(20, 8, oct=4), 1.7, 2.7) * .5)
    l.z += np.where(f < .82, np.sin(np.clip(f / .82, 0, 1) * np.pi) * 5, -2) + l.ruido(4, 3, oct=2) * 1.2
    l.tinte('#33312f', (f > .84) * .7)
    l.tinte('#cfd1cd', np.clip(1 - abs(f - .22) * 7, 0, 1) * .35)
    l.luz(1.0, .35, .35, largo=6)
    return l
