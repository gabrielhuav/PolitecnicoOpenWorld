# Hoja "campus": UAM Azcapotzalco, concreto de los setenta con acentos guinda.
import math
import numpy as np
from atlas_base import *
from atlas_piezas import *
from atlas_superficies import hiladas, tonos, fisura

LUZ = dict(fuerza=.85, sombra=.42, ao=.38, largo=26, env=True)
GUINDA = '#8e2430'


def cimbra(l, col='#aaa598', y0=0, y1=128, tabla=10.7):
    """Concreto aparente con marca de tablas de cimbra."""
    x, y = l.coords()
    m = suave(y, y0 - .1, y0 + .1) * (1 - suave(y, y1 - .1, y1 + .1))
    k = np.floor(y / tabla).astype(int) % 64
    t = l.rng.normal(0, 1, 64)[k]
    l.tinte(rgb(col), m)
    l.tono(1 + .035 * t + .035 * l.ruido(3, 60, oct=2) + .04 * l.ruido(5, oct=4) + .03 * l.ruido(70, oct=1), m)
    f = y % tabla
    l.tono(1 - .20 * np.clip(1 - f, 0, 1), m)
    l.tinte('#77726a', suave(l.ruido(12, 2, oct=4), .9, 2.4) * .45 * m)
    l.tinte('#cbc5b6', suave(l.ruido(5, oct=4), 1.1, 2.5) * .4 * m)
    l.z += (k % 2) * .8 * m


@celda('uam_ventana_corrida')
def uam_ventana_corrida():
    l = Lienzo('#aaa598', semilla('uam_ventana_corrida'))
    cimbra(l)
    l.rect(0, 0, 128, 11, '#b7b2a4', z=14, bisel=1)
    l.rect(0, 22, 128, 82, '#23262a', z=-9)
    for k in range(4):
        a = k * 32
        vidrio(l, a + 1, 23, a + 31, 81, -9, 1.1, [None, '#d8d4bd', None, None][k])
        for q in (0, 15.2, 30.2):
            l.rect(a + q, 22, a + q + 1.8, 82, GUINDA, z=0, bisel=.5)
    for q in (22, 38, 80.2):
        l.rect(0, q, 128, q + 1.8, GUINDA, z=0, bisel=.5)
    l.rect(0, 82, 128, 87, '#c1bcae', z=11, bisel=1)
    escurre(l, 2, 126, 87, 26, n=18)
    for cx in (16, 48, 80, 112):
        for cy in (97, 118):
            l.elipse(cx, cy, 1.1, None, '#5f5b52', z=-3)
    l.rect(63.4, 87, 64.6, 128, '#6f6b62', z=-2)
    l.luz(**LUZ)
    return l


@celda('uam_parteluz')
def uam_parteluz():
    l = Lienzo('#2b333b', semilla('uam_parteluz'))
    for k in range(4):
        vidrio(l, k * 32, 8, k * 32 + 32, 120, -10, .95)
    for q in (40, 80):
        l.rect(0, q, 128, q + 1.6, '#6f3036', z=-8)
    for k in range(8):                                               # lamas verticales
        a = k * 16 + 4.5
        l.rect(a, 4, a + 7, 124, GUINDA, z=14, bisel=1.4, var=.04)
        l.rect(a, 4, a + 1.4, 124, '#c04a50', z=14, op=.8)
    l.rect(0, 0, 128, 8, '#b1ac9e', z=18, bisel=1)
    l.rect(0, 120, 128, 128, '#b1ac9e', z=18, bisel=1)
    x, y = l.coords()
    l.tono(1 + .05 * l.ruido(20, 3, oct=3) * (1 - l.v))
    l.tinte('#5a4038', suave(l.ruido(14, 3, oct=4), 1.0, 2.4) * .4 * (1 - l.v))
    l.tinte('#d08a84', suave(l.ruido(22, 5, oct=4), 1.7, 2.6) * .4 * (1 - l.v))
    l.luz(**LUZ)
    return l


@celda('uam_cancel')
def uam_cancel():
    l = Lienzo('#8f9492', semilla('uam_cancel'))
    for k in range(4):
        a = k * 32
        vidrio(l, a, 0, a + 32, 34, -8, 1.05)
        vidrio(l, a, 34, a + 32, 124, -8, 1.2, ['#cfcab4', None, None, None][k] if k == 0 else None)
    # vestíbulo detrás del vidrio: de día apenas se adivina y de noche evita que el cancel sea una plancha amarilla
    dentro, silueta = dict(z=-8, vidrio=1.0), dict(z=-8, vidrio=0.0)   # la silueta no enciende: se recorta contra la luz
    l.rect(0, 93, 128, 124, '#161c24', op=.62, **dentro)             # piso y zoclo en sombra
    l.rect(0, 34, 128, 44, '#1b232c', op=.55, **dentro)              # plafón
    for q in (40, 72, 104):                                          # lámparas de tubo
        l.rect(q, 39, q + 17, 41.4, '#ffffff', op=.9, **dentro)
    l.rect(100, 50, 118, 63, '#e4dfc8', op=.7, **dentro)             # mampara con carteles
    l.rect(102, 52, 108, 61, '#a53a40', op=.7, **dentro)
    l.rect(110, 53, 116, 60, '#2f5f9e', op=.7, **dentro)
    for q in (74, 84, 100, 110):                                     # butacas
        l.rect(q, 86, q + 7, 97, '#0d1116', op=.85, **silueta)
        l.rect(q, 97, q + 9, 100, '#0d1116', op=.85, **silueta)
        l.rect(q + 1, 100, q + 2.2, 110, '#0d1116', op=.8, **silueta)
        l.rect(q + 7, 100, q + 8.2, 110, '#0d1116', op=.8, **silueta)
    l.poli([(41, 100), (55, 100), (53, 114), (43, 114)], '#0f1318', op=.88, **silueta)     # maceta con hojas
    for k in range(9):
        w = math.pi * (1.02 + k / 8 * .96)
        l.poli([(46.6, 101), (48 + math.cos(w) * 7 - math.sin(w) * 2.4, 99 + math.sin(w) * 13 + math.cos(w) * 2), (48 + math.cos(w) * 15, 99 + math.sin(w) * 25), (49.4, 101)], '#10211a', op=.88, **silueta)
    x, y = l.coords()
    d = (x + y * .7) % 128
    l.tinte('#c2d3db', (np.exp(-((d - 36) / 10) ** 2) * .28 + np.exp(-((d - 62) / 3) ** 2) * .26 + np.exp(-((d - 100) / 6) ** 2) * .16) * np.maximum(l.v, .6))
    for a in range(0, 160, 32):
        l.rect(a - 1.3, 0, a + 1.3, 128, '#c4c8c6', z=2, bisel=.6)
    for q, g in ((0, 3), (33, 3), (92, 2), (122, 6)):
        l.rect(0, q, 128, q + g, '#c4c8c6', z=2, bisel=.6)
    for k in range(4):                                               # franja guinda de seguridad
        l.rect(k * 32 + 2, 66, k * 32 + 30, 69, '#a53a40', op=.8, z=-7.5, vidrio=1)
    for a in (59, 66.6):
        l.rect(a, 72, a + 1.8, 90, '#e4e7e4', z=6, bisel=.4)
    mugre(l, .5, 14)
    l.luz(**LUZ)
    return l


@celda('uam_plaza', tile=True, enfoque=.8, grano=.006)
def uam_plaza():
    """Lo primero que pisa el jugador: loseta roja de 50 cm con entrecalle clara cada 2 m. Sin manchones, que desde arriba se vuelven cuadrícula."""
    l = Lienzo('#a8695a', semilla('uam_plaza'), tile=True)
    t, idn, b, u, v = hiladas(l, 8, 8, .9, 0, bisel=.8)
    l.c[:] = tonos(l, idn, ['#a96a5a', '#b07262', '#a06456', '#ac6e5e', '#a56d60'])
    l.tono(1 + .035 * t + .024 * l.ruido(4, oct=3) + .022 * l.ruido(26, oct=2) + .020 * l.ruido(80, oct=1))
    x, y = l.coords()
    g = (np.minimum(x % 64, 64 - x % 64) < 1.6) | (np.minimum(y % 64, 64 - y % 64) < 1.6)
    l.tinte('#b9b2a2', g * .85)
    l.tinte('#74524a', (1 - b) * .62 * ~g)
    l.tinte('#80594e', suave(l.ruido(9, oct=3), .7, 2.4) * .34)
    l.tinte('#c39685', suave(l.ruido(11, oct=3), 1.0, 2.6) * .26)
    fisura(l, 17, 40, .55, 34, .45, '#5f433c', .6, 1)
    fisura(l, 86, 92, -.6, 30, .45, '#5f433c', .55, 1)
    for _ in range(12):
        l.elipse(l.rng.uniform(0, 128), l.rng.uniform(0, 128), l.rng.uniform(.4, .8), None, '#5f4a44', op=.5)
    l.z += b * 2.2
    l.luz(.75, .25, .3, largo=6)
    return l


@celda('uam_azotea', tile=True, enfoque=.7, grano=.006)
def uam_azotea():
    """Losa de concreto con gravilla. También es el piso de los patios de la ciudad: el juego la estira a 8 m por celda."""
    l = Lienzo('#a19c93', semilla('uam_azotea'), tile=True)
    x, y = l.coords()
    losa_ = (np.floor(x / 64).astype(int) % 2) * 2 + np.floor(y / 64).astype(int) % 2
    l.tono(1 + .020 * np.array([1, -.7, -.3, .4], np.float32)[losa_] + .028 * l.ruido(4, oct=4) + .022 * l.ruido(20, oct=2) + .020 * l.ruido(80, oct=1))
    r = l.rng
    for _ in range(260):
        l.elipse(r.uniform(0, 128), r.uniform(0, 128), r.uniform(.4, .8), None, mez('#8d887f', '#b7b2a6', r.random()), op=.6)
    l.tinte('#7f796e', suave(l.ruido(9, oct=4), .7, 2.5) * .36)
    l.tinte('#b9b4a8', suave(l.ruido(7, oct=4), .9, 2.4) * .34)
    d = np.minimum(np.minimum(x % 64, 64 - x % 64), np.minimum(y % 64, 64 - y % 64)) + .3 * l.ruido(12, oct=2)
    l.tinte('#67625a', np.clip(1.4 - d, 0, 1) * .75)
    l.tinte('#78794f', np.clip(2.2 - d, 0, 1) * suave(l.ruido(6, oct=3), .8, 2.0) * .5)
    l.z -= np.clip(1.4 - d, 0, 1) * 2
    l.luz(.6, .25, .3, largo=5)
    return l


@celda('cancha', tile=True, enfoque=.7, grano=.006)
def cancha():
    """Concreto pintado de verde, gastado parejo: se repite cada 8 m en canchas enteras."""
    l = Lienzo('#4d906c', semilla('cancha'), tile=True)
    l.tono(1 + .03 * l.ruido(4, oct=3) + .022 * l.ruido(24, oct=2) + .018 * l.ruido(80, oct=1))
    l.tinte('#74a98a', suave(l.ruido(7, oct=4), .5, 2.4) * .42)
    l.tinte('#3c7657', suave(l.ruido(6, oct=4), .6, 2.5) * .42)
    q = suave(l.ruido(17, oct=3) + .5 * l.ruido(5, oct=1), 2.25, 2.6)   # pintura saltada, en escamas chicas
    l.tinte('#97a08d', q * .75)
    r = l.rng
    for _ in range(18):                                              # tallones de tenis
        x, y, a = r.uniform(0, 128), r.uniform(0, 128), r.uniform(0, 6.3)
        L = r.uniform(4, 9)
        l.linea([(x, y), (x + math.cos(a) * L * .5, y + math.sin(a) * L * .5 + 1), (x + math.cos(a) * L, y + math.sin(a) * L)], .7, '#35614b', op=.45)
    fisura(l, 10, 36, .35, 62, .45, '#2f5a45', .5, 2)
    fisura(l, 84, 108, -.9, 46, .45, '#2f5a45', .5, 1)
    x, y = l.coords()
    d = np.minimum(np.minimum(x, 128 - x), np.minimum(y, 128 - y))
    l.tinte('#356650', np.clip(1.0 - d, 0, 1) * .6)
    l.luz(.45, .15, .15, largo=4)
    return l


@celda('tartan', tile=True, enfoque=.7, grano=.008)
def tartan():
    l = Lienzo('#b0503c', semilla('tartan'), tile=True)
    l.tono(1 + .024 * l.ruido(5, oct=3) + .030 * l.ruido(90, oct=1) + .024 * l.ruido(40, oct=1))
    l.tinte('#c56c55', suave(l.ruido(7, 4, oct=3), .7, 2.5) * .36)
    l.tinte('#8a4537', suave(l.ruido(5, 9, oct=3), .7, 2.5) * .40)
    l.luz(.4, 0, .15)
    return l


@celda('gradas')
def gradas():
    l = Lienzo('#b0aa9c', semilla('gradas'))
    n, x, y = 4, *l.coords()
    p = 128 / n
    f = (y % p) / p
    k = np.floor(y / p).astype(int)
    huella = f < .34
    l.c[:] = np.where(huella[..., None], rgb('#cbc5b5'), rgb('#9a9485'))
    l.tono(1 + .04 * l.ruido(5, oct=4) + .05 * l.ruido(80, oct=2) + .025 * l.ruido(3, 60, oct=2))
    l.tono(1 - .30 * np.exp(-((f - .37) / .035) ** 2))
    l.tinte('#e0dacb', np.exp(-((f - .32) / .02) ** 2) * .7)
    l.tinte('#5f594e', suave(f + .04 * l.ruido(10, 4, oct=3), .84, 1.0) * .55)
    l.tinte('#6f695d', suave(l.ruido(14, 4, oct=4), .9, 2.4) * .45 * ~huella)
    del k
    for j in range(n):
        for i in range(2):                                           # juntas y números de asiento
            a = (i * 64 + (j % 2) * 32) % 128
            l.rect(a, j * p, a + .8, (j + 1) * p, '#645f55', z=-2)
        for i in range(4):
            l.rect(i * 32 + 12, j * p + p * .5, i * 32 + 20, j * p + p * .72, '#8e2430', op=.8, dz=0)
            l.rect(i * 32 + 14, j * p + p * .57, i * 32 + 18, j * p + p * .65, '#efe9d8', op=.8, dz=0)
    for _ in range(26):
        l.elipse(l.rng.uniform(0, 128), l.rng.uniform(0, 128), l.rng.uniform(.4, 1), None, '#6b6558', op=.6)
    l.luz(.7, .2, .2, largo=6)
    return l


@celda('uam_reja', tile=False, enfoque=.6, grano=.010)
def uam_reja():
    l = Lienzo(GUINDA, semilla('uam_reja'), hueco=True)
    for k in range(8):                                               # barrotes de 5 px pegados a la rejilla de 8: no se borran de lejos
        a = k * 16 + 8
        l.rect(a, 5, a + 5, 128, GUINDA, z=8, bisel=1.3)
    for q in (3, 107):
        l.rect(-1, q, 129, q + 5, '#80202b', z=12, bisel=1.4)
    l.tono(1 + .05 * l.ruido(8, oct=4))
    l.tinte('#5a3526', suave(l.ruido(14, oct=4), 1.3, 2.3) * .6)
    l.tinte('#c4666a', suave(l.ruido(10, oct=3), 1.3, 2.4) * .4)
    l.luz(1.0, .3, .2, largo=8, env=False)
    return l


@celda('uam_mural', enfoque=.9, grano=.011)
def uam_mural():
    l = Lienzo('#e9dcc0', semilla('uam_mural'))
    V, O, Y, B, C, G = '#8e2430', '#e2702c', '#f0b83a', '#25496e', '#eadfc6', '#3f7a6a'
    for i, c in enumerate([B, G, Y, O, V, C]):                       # arcos concéntricos setenteros
        l.elipse(0, 128, 122 - i * 17, None, c)
    for i, c in enumerate([V, O, Y, C, B]):
        l.elipse(128, 0, 78 - i * 14, None, c)
    for i, c in enumerate([B, C, O]):
        l.poli([(0, 0 + i * 10), (46 - i * 10, 0), (0, 0)] if i else [(0, 46), (46, 0), (0, 0)], c)
    for i in range(6):
        l.poli([(128, 128), (128, 58 + i * 12), (128 - 58 + i * 12, 128)], [G, C, V, Y, B, O][i])
    l.elipse(74, 58, 13, None, '#26232a')
    l.elipse(74, 58, 10.5, None, Y)
    l.elipse(74, 58, 5, None, V)
    x, y = l.coords()
    l.ondula(.5, 12)
    l.tono(1 + .05 * l.ruido(5, oct=4) + .06 * l.ruido(60, oct=2))
    p = 128 / 24
    j = (np.minimum(x % p, p - x % p) < .35) | (np.minimum(y % p, p - y % p) < .35)   # mosaico veneciano
    t = l.rng.normal(0, 1, 576)[(np.floor(x / p) * 24 + np.floor(y / p)).astype(int) % 576]
    l.tono(1 + .055 * t)
    l.tinte('#9b9484', j * .55)
    l.tinte('#aba291', suave(l.ruido(14, oct=5), 2.0, 2.5) * .9)
    escurre(l, 2, 126, 0, 50, n=12, op=.2)
    l.luz(.5, 0, .1)
    return l


@celda('puerta_doble')
def puerta_doble():
    l = Lienzo('#a5a093', semilla('puerta_doble'))
    cimbra(l)
    l.rect(8, 8, 120, 128, '#6e1c27', z=5, bisel=1.2)
    l.rect(13, 13, 115, 128, '#17171a', z=-8)
    for a, b in ((14, 63.4), (64.6, 114)):
        l.rect(a, 14, b, 127, GUINDA, z=-4, bisel=1)
        m = (a + b) / 2
        l.rect(m - 9, 26, m + 9, 58, '#5b1620', z=0, bisel=1)
        vidrio(l, m - 7, 28, m + 7, 56, -6, 1.15)
        for q in range(4):
            l.linea([(m - 7, 32 + q * 7), (m + 7, 32 + q * 7)], .35, '#8a99a3', op=.6, alfa=None, vidrio=None)
        l.rect(a + 5, 108, b - 5, 123, '#a9adab', z=-1, bisel=.8)
        for k in range(5):
            l.rect(a + 8, 68 + k * 5.6, b - 8, 70.6 + k * 5.6, '#761d28', z=-2, bisel=.6)
    l.rect(20, 98, 60, 101.6, '#c9cdca', z=6, bisel=1)
    l.rect(68, 98, 108, 101.6, '#c9cdca', z=6, bisel=1)
    x, y = l.coords()
    m = ((x > 13) & (x < 115) & (y > 13)).astype(np.float32) * (1 - l.v)
    l.tono(1 + .05 * l.ruido(6, oct=4), m)
    l.tinte('#c98a86', suave(l.ruido(20, oct=4), 1.8, 2.5) * .5 * m)
    mugre(l, .6, 18)
    l.luz(**{**LUZ, 'env': False})
    return l


@celda('ventana_sola')
def ventana_sola():
    l = Lienzo('#aaa598', semilla('ventana_sola'))
    cimbra(l)
    l.rect(16, 14, 112, 106, '#bdb8a9', z=5, bisel=1.4)
    l.rect(21, 19, 107, 101, '#202327', z=-9)
    vidrio(l, 22, 20, 63, 100, -9, 1.1)
    vidrio(l, 65, 20, 106, 100, -9, 1.1, '#d8d2ba')
    for a in (21, 62.6, 104):
        l.rect(a, 19, a + 3, 101, GUINDA, z=0, bisel=.6)
    for q in (19, 40, 98):
        l.rect(21, q, 107, q + 3, GUINDA, z=0, bisel=.6)
    l.rect(12, 106, 116, 112, '#c4bfb0', z=13, bisel=1.2)
    escurre(l, 14, 114, 112, 16, n=16)
    l.luz(**LUZ)
    return l


@celda('tablero_avisos')
def tablero_avisos():
    l = Lienzo('#a5a093', semilla('tablero_avisos'))
    r = l.rng
    l.rect(0, 0, 128, 128, '#6b4a30', z=4, bisel=1.6)
    l.rect(6, 6, 122, 122, '#b98d5a', z=-4)
    l.tono(1 + .07 * l.ruido(90, oct=2) * (l.z < 0))
    l.rect(8, 8, 120, 20, GUINDA, z=0, bisel=.6)
    l.texto(64, 14, 'AVISOS', 7.6, '#f4ecd8', 52, 'recta', z=.5)
    pal = ['#f4efe0', '#f0ead8', '#f6e27a', '#f5b8c8', '#a9d8e8', '#bfe3b0', '#f4efe0', '#f2a86a']
    for k in range(34):
        w, h = r.uniform(12, 24), r.uniform(12, 25)
        a, b = r.uniform(8, 120 - w), r.uniform(22, 121 - h)
        c = pal[r.integers(0, 8)]
        l.rect(a, b, a + w, b + h, c, z=k * .5, var=.02)
        t = r.integers(0, 5)
        if t == 0:
            l.rect(a + 2, b + 2, a + w - 2, b + h * .5, VIVOS[r.integers(0, 12)], z=k * .5)
        elif t == 1:
            l.elipse(a + w / 2, b + h * .35, w * .24, h * .2, VIVOS[r.integers(0, 12)], z=k * .5)
        else:
            l.rect(a + 2, b + 2, a + w - 2 - r.uniform(0, 4), b + 4.6, ['#20242c', '#a8242a', '#1f4f94'][r.integers(0, 3)], z=k * .5)
        q = b + h * (.58 if t < 2 else .32)
        while q < b + h - 2.4:
            l.rect(a + 2, q, a + w * r.uniform(.6, .9), q + .8, '#5a5c64', z=k * .5, op=.8)
            q += 2.2
        l.elipse(a + w / 2, b + 1.2, 1, None, ['#d8302a', '#2f7fd0', '#f0c02c'][r.integers(0, 3)], z=k * .5 + 4, bola=True)
    l.luz(**{**LUZ, 'env': False})
    return l


@celda('escalones', tile=True)
def escalones():
    """Ocho escalones de concreto vistos de frente: huella clara y gastada, peralte en sombra con escurrimientos."""
    l = Lienzo('#b3ad9f', semilla('escalones'), tile=True)
    x, y = l.coords()
    n, r = 8, l.rng
    p = 128 / n
    filo = .13 * l.ruido(9, 1, oct=4)[:1]                             # canto mellado, igual en toda la altura del escalón
    f = ((y + filo) % p) / p
    k = np.floor((y + filo) / p).astype(int) % n
    tono_ = np.array([1 + .05 * r.standard_normal() for _ in range(n)], np.float32)[k]
    l.c[:] = np.where((f < .34)[..., None], rgb('#cbc5b6'), rgb('#908a7a')) * tono_[..., None]
    l.tono(1 + .04 * l.ruido(5, oct=4) + .05 * l.ruido(80, oct=2))
    l.tono(1 - .12 * suave(f, .40, 1.0) * (f > .34))
    l.tinte('#ece6d6', np.exp(-((f - .30) / .045) ** 2) * .75)       # canto pulido por los pasos
    l.tono(1 - .42 * np.exp(-((f - .37) / .035) ** 2))
    l.tono(1 - .28 * np.exp(-((f - .985) / .03) ** 2))
    l.tinte('#6b6558', suave(l.ruido(26, 2, oct=4), .8, 2.3) * .45 * (f > .36))
    l.tinte('#f4efe2', np.exp(-((x - 64) / 30) ** 2) * .16 * (f < .34))      # gastado al centro
    for q in (31.5, 95.5):                                           # juntas de colado
        l.tono(1 - .35 * np.exp(-((x - q) / .55) ** 2))
    for _ in range(18):                                              # despostillados
        a, b = r.uniform(2, 126), (r.integers(0, n) + .31) * p
        l.elipse(a, b, r.uniform(.9, 2.4), r.uniform(.7, 1.3), '#8a8371', op=.9)
        l.elipse(a - .3, b + .5, r.uniform(.5, 1.4), .5, '#5f594b', op=.8)
    l.tinte('#8e2430', ((f > .10) & (f < .20) & (k % 4 == 0)) * suave(l.ruido(30, oct=3), -1.2, -.4) * .8)   # raya guinda gastada cada cuatro
    l.luz(.7, .2, .2, largo=5)
    return l


@celda('jardinera')
def jardinera():
    """Frente de una jardinera de 2.2 x 0.55 m: la celda se estira 4 veces a lo ancho, por eso las hojas van delgadas."""
    l = Lienzo('#20381c', semilla('jardinera'))
    r = l.rng
    pal = ['#2b4a22', '#42692b', '#648f37', '#95b94f']
    y = l.coords()[1]
    l.tinte('#16260f', suave(y, 30, 70) * .6)
    for j in range(6):                                               # matas de atrás hacia adelante
        for i in range(13):
            cx, cy = (i + .5 * (j % 2)) * 10.6 + r.normal(0, 1.6), 9 + j * 10.6 + r.normal(0, 1.6)
            hs = []
            for _ in range(46):
                t, q = r.uniform(0, 6.283), r.random() ** .55
                hs.append((math.cos(t) * q, math.sin(t) * q))
            for a, b in sorted(hs, key=lambda h: -h[1] * .8 - h[0] * .4):
                v = min(3, max(0, int((.56 - .3 * a * .55 - .5 * b + r.normal(0, .13)) * 4)))
                l.elipse(cx + a * 6.4, cy + b * 10, r.uniform(.45, .8), r.uniform(1.6, 3.2), rgb(pal[v]) * r.uniform(.88, 1.1), rot=r.uniform(-28, 28), z=4 + v)
    for _ in range(44):
        a, b = r.uniform(1, 127), r.uniform(6, 60)
        c = ['#d8302a', '#f0b42c', '#f2ede0', '#e0457f'][r.integers(0, 4)]
        l.elipse(a, b, 1.1, 3.4, rgb(c) * .8, z=9)
        l.elipse(a - .2, b - .6, .8, 2.4, c, z=10)
    l.rect(0, 66, 128, 128, '#aaa598', z=6)
    cimbra(l, '#aaa598', 66, 128, 12)
    l.rect(0, 64, 128, 72, '#bdb8a9', z=13, bisel=1.4)
    for q in (0, 126.6):
        l.rect(q, 72, q + 1.4, 128, '#7b766b', z=3)
    m = (y > 64).astype(np.float32)
    l.tinte('#5d4f3f', suave(y + 6 * l.ruido(9, 2, oct=4), 106, 132) * .55 * m)
    escurre(l, 2, 126, 72, 22, n=16)
    l.luz(**{**LUZ, 'env': False})
    return l


@celda('agua', tile=True, enfoque=.5, grano=.01)
def agua():
    l = Lienzo('#3f7f78', semilla('agua'), tile=True)
    x, y = l.coords()
    n1, n2 = l.ruido(4, oct=3), l.ruido(5, oct=3)
    w = np.sin((x * 2 + y) * 2 * np.pi / 64 + n1 * 1.6) + np.sin((x - y * 2) * 2 * np.pi / 64 + n2 * 1.6)
    l.tono(1 + .05 * n1 + .06 * w)
    l.tinte('#7fc0b0', suave(w + .3 * l.ruido(12, oct=2), 1.0, 2.0) * .55)
    l.tinte('#d5eee2', suave(w + .4 * l.ruido(18, oct=2), 1.85, 2.4) * .8)
    l.tinte('#285a58', suave(-w, .7, 2.0) * .5)
    l.tinte('#5d7f4a', suave(l.ruido(5, oct=4), 1.0, 2.5) * .35)
    return l
