# Hoja "objetos": caras de cosas de la calle vistas de frente, llenando la celda.
import math
import numpy as np
from atlas_base import *
from atlas_piezas import *

LUZ = dict(fuerza=.85, sombra=.42, ao=.38, largo=24, env=False)


def cuadros(l, x0, y0, x1, y1, a, b, p=5.0, z=2):
    """Mantel de hule a cuadros."""
    n, m = int(round((x1 - x0) / p)), int(round((y1 - y0) / p))
    l.rect(x0, y0, x1, y1, a, z=z)
    for j in range(m):
        for i in range(n):
            if (i + j) % 2:
                l.rect(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * j / m, x0 + (x1 - x0) * (i + 1) / n, y0 + (y1 - y0) * (j + 1) / m, b, z=z, var=.05)


@celda('puesto_tacos')
def puesto_tacos():
    l = Lienzo('#4a3526', semilla('puesto_tacos'))
    interior(l, 0, 0, 128, 70, '#7d5436', '#3b2719', z=-14)
    toldo(l, 0, 128, 0, 13, ('#d23a2e', '#f0e6cf'), 12, 3.4, 10, 22)
    foco(l, 58, 14, 26)
    foco(l, 104, 14, 25)
    l.rect(25, 20, 27, 66, '#a09c92', z=-4)                          # trompo
    for _ in range(300):
        q = l.rng.uniform(0, 1)
        w = 14.5 - q * 9 + 1.5 * math.sin(q * 20)
        l.elipse(26 + l.rng.uniform(-w, w), 27 + q * 34, l.rng.uniform(1.4, 3), 1, ['#cf5a22', '#ad3e19', '#e5822e', '#80301a', '#dd6c2a', '#f09a3c'][l.rng.integers(0, 6)], z=-2 + l.rng.uniform(0, 4))
    l.elipse(26, 23.5, 8.4, 4.2, '#f0c43c', bola=True, z=4)
    for k in range(5):
        l.poli([(24 + k, 21), (26 + k, 21), (18 + k * 4, 13.6)], '#4f8a3c', z=4)
    l.rect(43, 26, 49, 64, '#4b4742', z=-6, bisel=.6)                # quemador
    for k in range(5):
        l.rect(44, 28.6 + k * 7, 48, 33.6 + k * 7, '#ff8f2e', z=-5)
        l.rect(45, 30 + k * 7, 47, 32.4 + k * 7, '#ffd873', z=-5)
    l.rect(56, 50, 124, 66, '#b9bfbf', z=-6, bisel=1)                # vaporera y comal
    for k in range(3):
        l.elipse(68 + k * 22, 50, 9.4, 3.4, ['#9b5a34', '#7a3c26', '#c98a4a'][k], z=-3)
        for _ in range(24):
            l.elipse(68 + k * 22 + l.rng.uniform(-7, 7), 49.6 + l.rng.uniform(-1.8, 1.8), 1, .7, [['#c97a4a', '#6e3a22'], ['#a8512e', '#5a2818'], ['#e6b06a', '#a56a34']][k][l.rng.integers(0, 2)], z=-2)
    l.rect(62, 32, 118, 40, '#8a7355', z=-12)
    for k in range(9):
        botella(l, 66 + k * 6, 32.5, 11, ['#c33a2c', '#3f8d47', '#e0a83a'][k % 3], z=-10)
    l.rect(0, 64, 128, 75, '#c7ccca', z=8, bisel=1.6)                # barra de lámina
    for k, c in enumerate(['#4b9a3f', '#b8281e', '#ece4cc', '#8fbf4a', '#d9662a']):   # molcajetes
        x = 12 + k * 15.4
        l.elipse(x, 66, 6.6, 3.8, '#5b4a40', z=11)
        l.elipse(x, 64.8, 5.4, 2.4, c, z=12)
        for _ in range(9):
            l.elipse(x + l.rng.uniform(-4, 4), 64.8 + l.rng.uniform(-1.4, 1.4), .6, .5, mez(c, '#ffffff', .35), z=12)
    for k in range(9):
        l.elipse(92 + (k % 5) * 6.4 + (k // 5) * 3, 67 - (k // 5) * 4, 3.4, 3.1, '#8cc03c', bola=True, z=12, dz=3, var=.06)
        l.elipse(91 + (k % 5) * 6.4 + (k // 5) * 3, 66 - (k // 5) * 4, .9, None, '#d6ec94')
    cuadros(l, 0, 75, 128, 119, '#f0e8d6', '#d2332a', 5.33)
    x, y = l.coords()
    pl = np.sin(x * 2 * np.pi / 16 + 1.2 * np.sin(y / 12)) * suave(y, 74, 116)
    l.z += pl * 3.2 * ((y > 75) & (y < 119))
    l.tinte('#f8f4ea', suave(pl, .7, 1) * .16 * ((y > 75) & (y < 119)))
    l.rect(0, 119, 128, 128, '#2c241d', z=-8)
    for a in (6, 112):
        l.rect(a, 119, a + 7, 128, '#4b4e4e', z=0, bisel=.6)
    mugre(l, .5, 20)
    l.luz(**LUZ)
    return l


@celda('lona_rosa', tile=True)
def lona_rosa():
    l = Lienzo('#ee5fa6', semilla('lona_rosa'), tile=True)
    x, y = l.coords()
    d = x + 6 * np.sin(y * 2 * np.pi / 128) + 2 * l.ruido(4, 3, oct=2)
    pl = np.sin(d * 2 * np.pi / 32) + .5 * np.sin(d * 2 * np.pi / 128 * 7 + 1.4)
    l.z += pl * 6 + l.ruido(5, 3, oct=4) * 1.4
    l.tono(1 + .06 * pl + .03 * l.ruido(6, oct=3))
    l.tinte('#ffb5d6', suave(pl, .8, 1.5) * .45)
    l.tinte('#b03a78', suave(-pl, .8, 1.5) * .45)
    l.tono(np.where((np.floor(x * 1.5) + np.floor(y * 1.5)) % 2 > 0, 1.03, .97))
    l.tinte('#a56b74', suave(l.ruido(5, oct=5), 1.3, 2.8) * .35)
    for a in (0, 64):
        l.tinte('#c64a8a', np.clip(1.1 - abs((y - a - 2 + 64) % 128 - 64), 0, 1) * .6)
    l.luz(.8, .25, .3, largo=10)
    return l


@celda('arcade')
def arcade():
    l = Lienzo('#b3221f', semilla('arcade'))
    l.rect(0, 0, 128, 128, '#b8241f', z=0, bisel=2)
    l.tono(1 + .04 * l.ruido(5, oct=4))
    l.rect(6, 4, 122, 25, '#2a1650', z=8, bisel=1.4)                 # marquesina iluminada
    X = np.linspace(0, 1, int(112 * S))[None, :, None]
    c = np.where(X < .5, mez('#ff5a2a', '#ffd23a', 0) + (rgb('#ffd23a') - rgb('#ff5a2a')) * X * 2, rgb('#ffd23a') + (rgb('#3ad0ff') - rgb('#ffd23a')) * (X - .5) * 2)
    h = int(17 * S)
    l.sello(np.ones((h, c.shape[1]), np.float32), 8 * S, 6 * S, np.broadcast_to(c, (h, c.shape[1], 3)).astype(np.float32) * .95, z=9)
    for k in range(7):
        l.poli([(18 + k * 14, 23), (24 + k * 14, 8), (30 + k * 14, 23)], ['#2a1650', '#c9245f'][k % 2], op=.75)
    l.elipse(64, 14.6, 6.4, None, '#fff3c0', z=9)
    l.poli([(64, 9.4), (65.6, 13), (69.6, 13.4), (66.6, 16), (67.4, 20), (64, 17.8), (60.6, 20), (61.4, 16), (58.4, 13.4), (62.4, 13)], '#d8302a')
    l.rect(12, 30, 116, 80, '#141217', z=-4, bisel=2)                # pantalla
    l.rect(20, 35, 108, 76, '#0f1a3a', z=-8)
    x, y = l.coords()
    m = ((x > 20) & (x < 108) & (y > 35) & (y < 76)).astype(np.float32)
    l.tinte('#2b59b8', m * suave(y, 34, 60) * .8)
    l.rect(20, 67, 108, 76, '#2e8a44', z=-8)
    for k in range(9):
        l.rect(22 + k * 9.6, 67, 28 + k * 9.6, 69, '#7ad04a', z=-8)
    for a, c1, c2 in ((40, '#e0352c', '#f4d9b0'), (86, '#3f7fe0', '#e6b98a')):   # dos peleadores de pixeles
        l.rect(a - 4, 52, a + 4, 61, c1, z=-8)
        l.rect(a - 3, 46, a + 3, 52, c2, z=-8)
        l.rect(a - 4, 61, a - 1, 68, '#f0ece0', z=-8)
        l.rect(a + 1, 61, a + 5, 68, '#f0ece0', z=-8)
        l.rect(a + (4 if a < 64 else -11), 53, a + (11 if a < 64 else -4), 56, c2, z=-8)
    l.rect(24, 38, 58, 41, '#f0c83a', z=-8)
    l.rect(70, 38, 104, 41, '#f0c83a', z=-8)
    l.rect(86, 38, 104, 41, '#c8281e', z=-8)
    l.tono(np.where(np.floor(y * 1.0) % 2 > 0, .86, 1.06), m)
    l.tinte('#bcd6ff', m * np.exp(-((x + y * .8 - 82) / 7) ** 2) * .22)
    l.poli([(4, 82), (124, 82), (128, 98), (0, 98)], '#2a272e', z=12)  # tablero de mandos
    l.rect(4, 81, 124, 83, '#d9b13a', z=14, bisel=.5)
    for a, c1 in ((22, '#e23a34'), (76, '#3f86e0')):
        l.elipse(a, 91, 4.6, 2.6, '#111014', z=11)
        l.linea([(a, 91), (a, 85)], 1.5, '#c9c9c4', z=17)
        l.elipse(a, 84, 2.9, None, c1, bola=True, z=18, dz=5)
        for k in range(6):
            l.elipse(a + 10 + (k % 3) * 7, 87.4 + (k // 3) * 5.6, 2.3, 1.9, ['#f2c93a', '#48c060', '#ef6fae', '#3aa0e0', '#f0853a', '#efe8da'][k], bola=True, z=16, dz=4)
    l.rect(34, 102, 94, 124, '#26242a', z=4, bisel=1)                # monederos
    for a in (40, 68):
        l.rect(a, 105, a + 20, 121, '#6d7072', z=7, bisel=1)
        l.rect(a + 5, 108, a + 8, 113, '#e8622a', z=8, vidrio=0)
        l.rect(a + 12, 108, a + 15, 113, '#e8622a', z=8)
        l.rect(a + 6, 115.6, a + 14, 118.6, '#1c1b1e', z=4)
    for q in (14, 104):
        l.poli([(q, 102), (q + 10, 102), (q + 10, 124), (q, 124)], '#f2c93a', op=.9)
        l.poli([(q + 2, 104), (q + 8, 113), (q + 2, 122)], '#b8241f')
    mugre(l, .4, 14)
    l.luz(**LUZ)
    return l


@celda('telefono')
def telefono():
    l = Lienzo('#2b62ad', semilla('telefono'))
    l.rect(0, 0, 128, 128, '#2c64b0', z=0, bisel=4)
    l.tono(1 + .05 * l.ruido(5, oct=4))
    l.rect(8, 6, 120, 24, '#f0ede2', z=5, bisel=1)
    l.texto(64, 15, 'TELEFONO', 11.5, '#1f4f96', 98, 'recta', z=5.6)
    l.rect(8, 30, 120, 122, '#23508f', z=-3, bisel=2)
    l.rect(14, 34, 44, 114, '#1b1c20', z=6, bisel=3)                 # auricular
    l.rect(20, 48, 38, 98, '#26272c', z=2, bisel=2)
    l.elipse(29, 43, 12, 7, '#50535c', z=12, bola=True)
    l.elipse(29, 104, 12, 7, '#50535c', z=12, bola=True)
    l.rect(23.6, 44, 34.4, 103, '#5a5d67', z=14, bisel=3)
    l.rect(25.4, 47, 27, 100, '#8d919c', op=.7)
    for k in range(7):
        l.elipse(24 + (k % 4) * 3.4, 41.6 + (k // 4) * 3, .7, None, '#0c0c0e')
    cu = [(33, 111)] + [(40 + k * 1.6, 114 + 3.4 * math.sin(k * 1.5)) for k in range(18)]
    l.linea(cu, 1.5, '#9a9ea0', z=8)
    l.rect(50, 34, 114, 54, '#c4c9c9', z=3, bisel=1)                 # pantallita y ranura
    l.rect(54, 38, 88, 49, '#7f9a6a', z=0, bisel=.6)
    for k in range(5):
        l.rect(57 + k * 5.6, 41, 60.4 + k * 5.6, 46, '#3d4d32', op=.85)
    l.rect(94, 39, 109, 41.6, '#15161a', z=-2)
    l.rect(94, 45, 109, 48, '#e0a82c', z=4, bisel=.4)
    for j in range(4):                                               # teclado
        for i in range(3):
            a, b = 53 + i * 13, 58 + j * 8.4
            l.rect(a, b, a + 11, b + 6.8, '#d9dcda', z=6, bisel=1, var=.03)
            l.letra(a + 5.5, b + 3.4, '123456789-0:'[j * 3 + i], '#24272b')
    for j, c in enumerate(['#d8402f', '#e8b52c', '#4f9a4e']):
        l.rect(95, 58 + j * 11.2, 112, 66.6 + j * 11.2, c, z=6, bisel=1.2)
    l.rect(53, 95, 91, 104, '#f1ecd8', z=4, bisel=.6)                # instrucciones
    for k in range(3):
        l.rect(56, 96.8 + k * 2.3, 56 + l.rng.uniform(20, 32), 97.9 + k * 2.3, '#4a5a78')
    l.rect(53, 108, 91, 119, '#17181c', z=-6, bisel=1)
    l.rect(96, 95, 112, 118, '#c4c9c9', z=4, bisel=1)
    l.elipse(104, 105, 3.4, 2.2, '#6d7274', z=6)
    l.rect(103.4, 105, 104.6, 111, '#4b4f51', z=5)
    papel(l, 11, 26, 15, 8, '#f3d13a', 2)
    l.tinte('#8a5a34', suave(l.ruido(16, oct=4), 1.8, 2.8) * .6)
    l.luz(**LUZ)
    return l


def _vueltas(l, k, col='#ffffff', fondo='#000000', f=.3):
    """Brillos verticales que se repiten al dar la vuelta (la celda envuelve un cilindro)."""
    x = l.coords()[0]
    q = np.cos(x * 2 * np.pi * k / 128)
    l.tinte(col, suave(q, .72, 1) * f)
    l.tinte(fondo, suave(-q, .3, 1) * f * .55)


@celda('tinaco', tile=True)
def tinaco():
    l = Lienzo('#37373c', semilla('tinaco'), tile=True)
    y = l.coords()[1]
    p = 128 / 7
    f = (y % p) / p
    l.tono(1 + .05 * l.ruido(4, oct=4))
    onda = np.sin(np.clip(f / .74, 0, 1) * np.pi)
    l.z += onda * 7 * (f < .74)
    l.tinte('#85868c', suave(np.sin(np.clip(f / .74, 0, 1) * np.pi * .9 + .5), .75, 1) * (f < .4) * .6)
    l.tinte('#0f0f12', suave(f, .5, .84) * .62)
    _vueltas(l, 4, '#77787e', '#141417', .38)
    l.tinte('#a29b8e', suave(l.ruido(16, 3, oct=4), .9, 2.6) * .42)   # polvo y agua escurrida
    l.tinte('#1c1c1f', suave(l.ruido(10, 2, oct=4), 1.1, 2.4) * .4)
    for x in (32, 96):                                               # placa con gota
        l.rect(x - 14, 50, x + 14, 79, '#e6e0cf', z=6, bisel=.5)
        l.rect(x - 13, 51.4, x + 13, 77.6, '#2f7fc0', z=6.4)
        l.texto(x, 64.6, 'AGUA', 20, '#f4f1e6', 23.4, 'negra', z=6.4)
    l.tinte('#2a2a2d', suave(l.ruido(30, oct=3), 1.5, 2.3) * .6)
    l.luz(.9, .34, .34, largo=12)
    return l


@celda('tambo', tile=True)
def tambo():
    l = Lienzo('#e0702a', semilla('tambo'), tile=True)
    y = l.coords()[1]
    l.tono(1 + .05 * l.ruido(4, oct=4))
    for c0 in (3, 42, 85, 125):                                      # cinchos
        l.z += np.exp(-((y - c0) / 3.0) ** 2) * 9
        l.tinte('#f7b07c', np.exp(-((y - c0 + 1) / 1.5) ** 2) * .5)
        l.tinte('#7a3414', np.exp(-((y - c0 - 4) / 1.7) ** 2) * .55)
    ab = l.ruido(4, oct=2)
    l.z += np.minimum(0, -suave(ab, .9, 2.0)) * 11
    l.tinte('#8f3f18', suave(ab, .9, 2.2) * .4)
    _vueltas(l, 3, '#f7ae78', '#6e3114', .34)
    for x in (32, 96):
        l.texto(x, 63.6, 'BASURA', 23, '#f4ecda', 38, 'impact', op=.94)
    l.tinte('#d0692c', suave(l.ruido(26, oct=3), .9, 1.5) * .6 * ((y > 50) & (y < 78)))
    ox = l.ruido(9, oct=5)
    orilla = np.clip(np.minimum.reduce([np.abs(y - q) for q in (0, 42, 85, 128)]) / 15, 0, 1)
    q = suave(ox - orilla * .9, .5, 1.1)
    l.tinte('#7a3e22', q * .85)
    l.tinte('#4b2617', suave(ox - orilla * .9, 1.2, 1.9) * .7)
    escurre(l, 2, 126, 4, 34, '#3f3024', .4, 14)
    escurre(l, 2, 126, 87, 26, '#3f3024', .35, 9)
    mugre(l, .9, 26)
    l.luz(.9, .36, .34, largo=12)
    return l


@celda('carrito_elotes')
def carrito_elotes():
    l = Lienzo('#6d5a48', semilla('carrito_elotes'))
    interior(l, 0, 0, 128, 60, '#7a6248', '#4a3828', z=-12)
    toldo(l, 0, 128, 0, 15, ('#2f8fc4', '#f2ead6'), 10, 3.6, 10, 20)
    l.rect(2, 18, 5, 66, '#b9bdbb', z=6, bisel=.6)
    l.rect(123, 18, 126, 66, '#b9bdbb', z=6, bisel=.6)
    l.rect(4, 26, 124, 66, '#5c6f74', z=-9)
    for k in range(11):                                              # elotes parados
        x, h = 13 + k * 10, 56 - (k % 3) * 3
        l.poli([(x - 4.6, 66), (x + 4.6, 66), (x + 5.6, h - 2), (x + 2, h - 9), (x - 2, h - 9), (x - 5.6, h - 2)], '#7fa648', z=-6, var=.08)
        l.rect(x - 3, h - 25, x + 3, h - 1, '#f0c63e', z=-3, bisel=1.6, var=.05)
        l.elipse(x, h - 25, 3, 3, '#f0c63e', z=-3)
        for j in range(8):
            for i in range(3):
                l.elipse(x - 2 + i * 2, h - 24 + j * 3, .8, 1.1, ['#fbe384', '#d9a126'][(i + j) % 2])
        l.poli([(x - 5.4, h + 3), (x - 1, h - 10), (x - 2.4, 66)], '#a5c45e', z=-2)
        l.poli([(x + 5.4, h + 3), (x + 1.6, h - 8), (x + 2.4, 66)], '#6d9440', z=-2)
    A, B, C, D = [int(v * S) for v in (5, 26, 123, 66)]
    l.sello(np.ones((D - B, C - A), np.float32), A, B, luna(C - A, D - B, l.rng, 1.5), op=.18)
    l.rect(0, 64, 128, 71, '#ccd1cf', z=9, bisel=1.4)
    for x, c, t in ((17.5, '#f3efe2', 'MAYO'), (48.5, '#c9281e', 'CHILE'), (79.5, '#f1e3b0', 'QUESO'), (110.5, '#8fbf3f', 'LIMON')):
        l.rect(x - 11, 52, x + 11, 68, c, z=12, bisel=1.6)
        l.rect(x - 11.6, 48.6, x + 11.6, 52.6, '#d9473a' if t != 'LIMON' else '#4f8a3c', z=14, bisel=.7)
        l.rect(x - 10.4, 56, x + 10.4, 64.4, '#f7f3e6', z=12.5)
        l.letra(x, 60.2, t, '#2b2522')
    l.rect(0, 71, 128, 128, '#e8e2d0', z=2)
    l.tono(1 + .04 * l.ruido(5, oct=4) * (l.coords()[1] > 71))
    l.rect(3, 74, 125, 114, '#2f8fc4', z=4, bisel=1)
    l.texto(64, 87, 'ELOTES', 15, '#ffe04a', 88, 'negra', borde=('#8a1f1a', 1.0), sombra=('#173a56', 1.4, 1.4))
    l.texto(64, 104.6, 'Y ESQUITES', 8, '#ffffff', 76, 'mano', sombra=('#173a56', .8, .8))
    for x in (24, 104):
        l.elipse(x, 124, 12, None, '#2a2827', z=8)
        l.elipse(x, 124, 7, None, '#b9bdbb', z=9)
    mugre(l, .5, 16)
    l.luz(**LUZ)
    return l


@celda('huacal')
def huacal_():
    l = Lienzo('#3a2817', semilla('huacal'))
    r = l.rng
    l.z[:] = -10
    p = 15.2
    pts = []
    for j in range(8):
        for i in range(8):
            pts.append((12 + i * p + (j % 2) * p / 2 + r.normal(0, .9), 14 + j * p * .88 + r.normal(0, .9)))
    for x, y in pts:
        R = r.uniform(8, 9)
        c = rgb(['#f0881f', '#e87a18', '#f59a2c', '#ee8a26'][r.integers(0, 4)]) * r.uniform(.94, 1.05)
        l.elipse(x, y, R, None, c, z=-2)
        l.elipse(x, y, R, None, None, bola=True, dz=13)
        l.elipse(x + R * .2, y + R * .25, R * .74, None, mez(c, '#a84a0c', .45), op=.25)
        l.elipse(x - R * .32, y - R * .36, R * .26, None, '#ffe2a8', op=.75)
        l.elipse(x + r.uniform(-3, 3), y + r.uniform(-3, 3), 1.2, .9, '#6d7a2a')
    for a, b, c, d in ((0, 0, 128, 9), (0, 119, 128, 128), (0, 0, 9, 128), (119, 0, 128, 128)):
        l.rect(a, b, c, d, '#c19a66', z=16, bisel=1)
    for q in (0, 119):
        l.rect(q, 0, q + 9, 128, '#b58c58', z=18, bisel=1)
    x, y = l.coords()
    m = ((x < 9) | (x > 119) | (y < 9) | (y > 119)).astype(np.float32)
    l.tono(1 + .09 * np.where((x < 9) | (x > 119), l.ruido(50, 4, oct=3), l.ruido(4, 50, oct=3)), m)
    for q in (4.5, 123.5):
        for w in (4.5, 123.5, 64):
            l.elipse(q, w, 1.1, None, '#5a5450', z=17)
    l.luz(.75, .45, .35, largo=22, env=False)
    return l


@celda('bote_tamales', tile=True)
def bote_tamales():
    l = Lienzo('#c2c7c7', semilla('bote_tamales'), tile=True)
    y = l.coords()[1]
    l.tono(1 + .025 * l.ruido(3, 60, oct=2) + .04 * l.ruido(6, oct=4))
    _vueltas(l, 4, '#ffffff', '#5d6466', .5)
    for c0 in (40, 46, 112):
        l.z += np.exp(-((y - c0) / 1.7) ** 2) * 6
        l.tinte('#7c8284', np.exp(-((y - c0 - 2.4) / 1.2) ** 2) * .5)
    l.tono(np.where(y < 28, .80 + .2 * suave(y, 0, 28), 1.0))        # tapa
    l.rect(-2, 28, 130, 33, '#dde1e0', z=9, bisel=1.4)
    l.rect(-2, 33, 130, 35, '#5f6668', z=2)
    for x in (0, 64):                                                # asas
        l.rect(x - 5, 52, x + 5, 74, '#55524d', z=9, bisel=2)
        l.rect(x - 2.6, 56, x + 2.6, 70, '#8a8f90', z=3, bisel=1)
    for _ in range(34):
        l.elipse(l.rng.uniform(0, 128), l.rng.uniform(50, 124), l.rng.uniform(1, 3), l.rng.uniform(1, 3.4), None, dz=-l.rng.uniform(1, 3), bola=True)
    for x in (32, 96):
        l.rect(x - 24, 56, x + 24, 96, '#c0261d', z=7, bisel=.6)
        l.rect(x - 22.6, 57.6, x + 22.6, 94.4, '#f2cb36', z=8)
        l.texto(x, 70.4, 'TAMALES', 20, '#b8241c', 42, 'impact', z=8)
        l.letra(x, 87, 'CALIENTES', '#1f4a7a')
    l.tinte('#5e4a34', suave(y + 6 * l.ruido(8, 2, oct=4), 106, 132) * .6)
    l.tinte('#6d5a44', suave(l.ruido(14, 3, oct=4), 1.1, 2.4) * .35)
    l.luz(.9, .36, .34, largo=12)
    return l


@celda('periodicos')
def periodicos():
    l = Lienzo('#3f6a4c', semilla('periodicos'))
    r = l.rng
    l.rect(0, 0, 128, 128, '#3d6b4d', z=0, bisel=1.4)
    l.rect(4, 14, 124, 122, '#2b2620', z=-8)
    l.rect(0, 0, 128, 14, '#3d6b4d', z=8, bisel=1)
    l.texto(64, 7.4, 'PERIODICOS Y REVISTAS', 6.2, '#f4ecd2', 110, 'angosta', z=8.6)
    fondos = ['#d8322b', '#f2c12e', '#2f7fc0', '#ea5f9e', '#4aa85a', '#f0ebdf', '#7a43a0', '#f0852c', '#25272f', '#48b8c0']
    for j in range(4):
        for i in range(7):
            a, b = 6.5 + i * 16.8 + r.uniform(-.5, .5), 17 + j * 21.6 + r.uniform(-.5, .5)
            c = fondos[r.integers(0, 10)]
            l.rect(a, b, a + 14.6, b + 19.4, c, z=2 + r.uniform(0, 2), var=.04)
            l.rect(a + 1, b + 1.2, a + 13.4, b + 4.8, fondos[r.integers(0, 10)], op=.95)
            t = r.integers(0, 4)
            if t < 2:                                                # retrato genérico
                p = ['#e0a878', '#c98a5a', '#f0c8a0'][r.integers(0, 3)]
                l.elipse(a + 7.3, b + 16, 5, 4.4, fondos[r.integers(0, 10)])
                l.elipse(a + 7.3, b + 9.6, 3.6, 4, ['#2a1c14', '#7a4a24', '#1c1c24'][r.integers(0, 3)])
                l.elipse(a + 7.3, b + 10.4, 2.6, 3.1, p)
            elif t == 2:
                l.rect(a + 1.4, b + 6.4, a + 13, b + 13, fondos[r.integers(0, 10)])
                l.elipse(a + 7, b + 9.8, 2.4, None, '#f6efdc')
            else:
                l.poli([(a + 2, b + 14), (a + 7, b + 6), (a + 12.6, b + 14)], fondos[r.integers(0, 10)])
            for q in range(2):
                l.rect(a + 1.4, b + 15.4 + q * 1.9, a + r.uniform(6, 13), b + 16.4 + q * 1.9, ['#ffffff', '#1d1d22'][r.integers(0, 2)], op=.85)
        l.rect(4, 37.2 + j * 21.6, 124, 38.6 + j * 21.6, '#a9ada9', z=5, bisel=.4)
    for i in range(5):                                               # periódicos doblados abajo
        a = 6 + i * 23.6
        l.rect(a, 105, a + 21.6, 121, '#ded8c8', z=6, bisel=.7, var=.03)
        l.rect(a + 1.6, 106.6, a + 20, 109.6, '#2a2a2e', op=.85)
        l.rect(a + 1.6, 111, a + 10, 119, ['#8f8a80', '#b5493c', '#5a7f9a'][i % 3])
        for q in range(4):
            l.rect(a + 11.4, 111.4 + q * 2, a + 20, 112.2 + q * 2, '#77736a')
    l.rect(0, 122, 128, 128, '#2f5540', z=6, bisel=.8)
    l.luz(**LUZ)
    return l


@celda('refrigerador')
def refrigerador():
    l = Lienzo('#e6e1d4', semilla('refrigerador'))
    l.rect(0, 0, 128, 128, '#e8e3d6', z=0, bisel=2)
    l.tono(1 + .02 * l.ruido(5, oct=4))
    l.rect(4, 3, 124, 24, '#cf2f29', z=5, bisel=1)
    x, y = l.coords()
    o = 13 + 4.6 * np.sin(x / 128 * 2 * np.pi * 1.2 + .6)
    l.tinte('#f6efdf', (np.abs(y - o) < 2.2) * ((x > 6) & (x < 122)) * .95)
    l.tinte('#f2b52c', (np.abs(y - o - 4) < .9) * ((x > 6) & (x < 122)) * .95)
    l.rect(6, 28, 122, 112, '#b9bdbb', z=3, bisel=1.4)
    a, b, c, d = 10, 32, 118, 108
    l.rect(a, b, c, d, '#53707f', z=-6, vidrio=1)
    l.tinte('#a9c4cf', (np.exp(-((y - 33) / 9) ** 2) * .6) * ((x > a) & (x < c) & (y > b) & (y < d)))
    pal = ['#8f2a20', '#e0781f', '#3f9a4a', '#e8c23a', '#5a2018', '#d8487a', '#d9e2df', '#3f8fd0']
    for k in range(4):
        yb = 50 + k * 19
        for i in range(12):
            q = pal[(i // 2 + k * 3) % 8]
            botella(l, 14.8 + i * 9, yb, 15.6, q, z=-2)
            l.v[int((yb - 16) * S):int(yb * S), int((11 + i * 9) * S):int((19 + i * 9) * S)] = 1
        l.rect(a, yb, c, yb + 1.5, '#dfe4e2', z=0, vidrio=1)
    A, B, C, D = [int(v * S) for v in (a, b, c, d)]
    l.sello(np.ones((D - B, C - A), np.float32), A, B, luna(C - A, D - B, l.rng, 1.6), op=.2)
    l.v[:] = 0
    l.v[B:D, A:C] = 1
    l.rect(63, 28, 65, 112, '#b9bdbb', z=4, bisel=.5)
    l.rect(58.6, 58, 61.4, 82, '#6d7274', z=8, bisel=.8)
    l.rect(66.6, 58, 69.4, 82, '#6d7274', z=8, bisel=.8)
    l.rect(6, 115, 122, 124, '#3b3d3f', z=1)
    for k in range(14):
        l.rect(9 + k * 8, 116.6, 14 + k * 8, 122.6, '#5c5f61', z=2)
    mugre(l, .4, 14)
    l.luz(**LUZ)
    return l


@celda('nicho')
def nicho():
    l = Lienzo('#5fa8c8', semilla('nicho'))
    muro(l, '#4f9ac0', cae=2.0)
    r = l.rng
    l.poli([(64, 3), (118, 34), (118, 124), (10, 124), (10, 34)], '#f0ede2', z=8)
    l.poli([(64, 10), (112, 38), (112, 118), (16, 118), (16, 38)], '#e8c24a', z=9)
    l.elipse(64, 54, 40, 40, '#1f3f6e', z=-10)                        # hueco con arco
    l.rect(24, 54, 104, 106, '#1f3f6e', z=-10)
    for k in range(26):
        a = r.uniform(26, 102)
        l.elipse(a, r.uniform(20, 70), .7, None, '#f6e7a8', z=-10)
    for q, c in ((30, '#f6d04a'), (24, '#f08a3a'), (18, '#fbe8a0')):  # resplandor sin figura
        for i in range(18):
            t = i / 18 * 2 * math.pi
            l.poli([(64 + math.cos(t - .09) * 8, 60 + math.sin(t - .09) * 8), (64 + math.cos(t) * q, 60 + math.sin(t) * q), (64 + math.cos(t + .09) * 8, 60 + math.sin(t + .09) * 8)], c, z=-8)
    Q = lambda pts: [(64 + (a - 64) * .92, 43 + (b - 38) * .98) for a, b in pts]
    l.poli(Q([(64, 38), (71, 43), (74, 55), (78, 76), (74, 90), (54, 90), (50, 76), (54, 55), (57, 43)]), '#1f7a6c', z=-6)   # manto
    l.poli(Q([(64, 46), (69, 54), (71, 74), (69, 90), (59, 90), (57, 74), (59, 54)]), '#e07a92', z=-4)
    l.elipse(64, 53, 4.4, 5.2, '#c98a5c', z=-3)
    l.poli(Q([(58.4, 46), (64, 39.6), (69.6, 46), (68.6, 51), (66.8, 45), (61.2, 45), (59.4, 51)]), '#1f7a6c', z=-2.6)
    l.poli(Q([(61, 64), (64, 57), (67, 64), (64, 66)]), '#c98a5c', z=-2)
    for a, b in Q([(55, 60), (53.6, 72), (56, 83), (73, 62), (74.6, 74), (72, 84)]):
        l.elipse(a, b, .8, None, '#f6e7a8', z=-5)
    l.elipse(64, 95, 9, 2.4, '#f0ede2', z=-4)
    l.rect(20, 100, 108, 108, '#f0ede2', z=8, bisel=1)
    for x, c in ((32, '#d8302a'), (44, '#f3ead6'), (84, '#3f9a5a'), (96, '#d8302a')):   # veladoras
        l.rect(x - 4, 84, x + 4, 101, c, z=6, bisel=1.2)
        l.rect(x - 3, 88, x + 3, 95, mez(c, '#ffffff', .5), z=6.5)
        resplandor(l, x, 80, 9, '#ffb04a', .75)
        l.elipse(x, 80.4, 1.8, 3.6, '#ffd166', z=6)
        l.elipse(x, 81.6, .9, 1.9, '#fff8e0', z=6)
    for x0, cs in ((22, ['#e0356a', '#f0852c', '#f6d04a']), (106, ['#f0852c', '#e0356a', '#f3ead6']), (64, ['#f0852c', '#f6b52c', '#e0356a'])):
        yb = 100 if x0 != 64 else 104
        for _ in range(60):
            t, q = r.uniform(math.pi, 2 * math.pi), r.uniform(.1, 1)
            l.elipse(x0 + math.cos(t) * 13 * q, yb + math.sin(t) * 17 * q, 1.7, 1.1, ['#3f7a3a', '#5c9a48', '#2f5c2e'][r.integers(0, 3)], rot=r.uniform(0, 180), z=10)
        for _ in range(26):
            t, q = r.uniform(math.pi, 2 * math.pi), r.uniform(.2, 1)
            l.elipse(x0 + math.cos(t) * 12 * q, yb + math.sin(t) * 16 * q, 2.2, 2, cs[r.integers(0, 3)], z=12, bola=True, dz=3)
    for k in range(8):                                               # papel picado colgado del arco
        a = 30 + k * 8.5
        yb = 25 + 5 * math.sin((k + .5) / 8 * math.pi)
        c = ['#e0357a', '#f2b52a', '#2f9ad0', '#3fae5a', '#8a45b0'][k % 5]
        l.poli([(a, yb), (a + 7.8, yb), (a + 7.8, yb + 7), (a + 3.9, yb + 10.4), (a, yb + 7)], c, z=11)
        l.elipse(a + 3.9, yb + 4.4, 1.3, None, '#1f3f6e', z=9)
    l.linea([(29 + q * 8.7, 24.6 + 5 * math.sin(q / 8 * math.pi)) for q in range(9)], .7, '#f3ead6', z=12)
    for k in range(12):
        l.rect(18 + k * 8, 109.6, 24.4 + k * 8, 116.4, ['#2f6db0', '#f0ede2'][k % 2], z=9, bisel=.5)
    l.rect(6, 120, 122, 128, '#c9bfa8', z=12, bisel=1)
    l.luz(**LUZ)
    return l


@celda('transformador', tile=True)
def transformador():
    l = Lienzo('#a9afae', semilla('transformador'), tile=True)
    y = l.coords()[1]
    l.tono(1 + .04 * l.ruido(6, oct=4))
    _vueltas(l, 3, '#d3d8d6', '#5d6463', .4)
    l.rect(-2, 4, 130, 14, '#8c9291', z=8, bisel=2)
    for k in range(4):                                               # aisladores
        q = 16 + k * 32
        l.rect(q - 3, 0, q + 3, 13, '#7a4630', z=15, bisel=1.6)
        for b in (2.4, 7.4):
            l.rect(q - 4.6, b, q + 4.6, b + 3, '#96593c', z=18, bisel=1)
    for k in range(16):                                              # aletas
        l.rect(2.4 + k * 8, 34, 5.4 + k * 8, 112, '#bcc2c0', z=9, bisel=1)
    l.rect(-2, 22, 130, 28, '#8f9594', z=7, bisel=1.4)
    l.rect(-2, 116, 130, 123, '#8f9594', z=7, bisel=1.4)
    for x in (32, 96):
        l.rect(x - 13, 46, x + 13, 94, '#f0c42c', z=11, bisel=.8)
        l.poli([(x, 48.6), (x + 11.4, 80), (x - 11.4, 80)], '#1d1d20', z=11)
        l.poli([(x, 55), (x + 8, 77), (x - 8, 77)], '#f0c42c', z=11)
        l.poli([(x + 1.6, 58), (x - 4, 69), (x - .4, 69), (x - 1.8, 76.4), (x + 4, 66), (x + .5, 66)], '#1d1d20', z=11)
        l.letra(x, 87, 'ALTA', '#1d1d20')
    ox = l.ruido(10, 5, oct=5)
    l.tinte('#8a4f2c', suave(ox, 1.2, 2.0) * .7)
    escurre(l, 2, 126, 28, 46, '#6d4a30', .45, 14)
    l.luz(.9, .36, .34, largo=12)
    return l


def mascara_lucha(l, cx, cy, k, c1, c2, c3, estilo):
    """Luchador inventado de busto: capa, hombros, pecho y máscara."""
    P = lambda pts: [(cx + a * k, cy + b * k) for a, b in pts]
    piel, osc, cla = '#c98a5c', '#8f5a38', '#e8b283'
    l.poli(P([(-26, 46), (-27, 27), (-15, 12), (15, 12), (27, 27), (26, 46)]), mez(c1, '#000000', .3), z=1)     # capa
    l.poli(P([(-27, 27), (-15, 12), (-11, 15), (-21, 30)]), c2, z=1)
    l.poli(P([(27, 27), (15, 12), (11, 15), (21, 30)]), c2, z=1)
    l.poli(P([(-12, 46), (-20, 26), (-9, 18), (9, 18), (20, 26), (12, 46)]), piel, z=2)
    for s_ in (-1, 1):
        l.elipse(cx + s_ * 17 * k, cy + 31 * k, 8 * k, 9.4 * k, osc, z=2)
        l.elipse(cx + s_ * 16.6 * k - .8, cy + 30.4 * k - .8, 7 * k, 8.4 * k, piel, z=2)
        l.elipse(cx + s_ * 16.6 * k - 2, cy + 27 * k, 3.4 * k, 3 * k, cla, op=.7)
        l.elipse(cx + s_ * 6 * k, cy + 34 * k, 7.6 * k, 6 * k, osc, z=2)
        l.elipse(cx + s_ * 6 * k - .5, cy + 33 * k, 7 * k, 5.6 * k, piel, z=2)
        l.elipse(cx + s_ * 6 * k - 1.4, cy + 31 * k, 3.4 * k, 1.8 * k, cla, op=.7)
    l.poli(P([(-7, 10), (7, 10), (9, 25), (0, 28), (-9, 25)]), mez(piel, osc, .75), z=2)
    l.elipse(cx, cy, 14 * k, 18 * k, mez(c1, '#000000', .45), z=4)
    l.elipse(cx - .6, cy - .4, 13 * k, 17 * k, c1, z=5)
    if estilo == 0:                                                  # rayo y picos
        l.poli(P([(0, -17), (5, -6), (13, -10), (8, 0), (0, -3), (-8, 0), (-13, -10), (-5, -6)]), c2, z=6)
    else:                                                            # alas y franja
        l.rect(cx - 2.4 * k, cy - 17 * k, cx + 2.4 * k, cy - 2 * k, c2, z=6)
        for s_ in (-1, 1):
            l.poli(P([(s_ * 3, -3), (s_ * 13, -12), (s_ * 12, -2), (s_ * 13, 6), (s_ * 5, 4)]), c2, z=6)
    for s_ in (-1, 1):                                               # ojos y boca
        l.elipse(cx + s_ * 5.6 * k, cy - .6 * k, 4.4 * k, 3.3 * k, c3, z=7, rot=-s_ * 14)
        l.elipse(cx + s_ * 5.6 * k, cy - .6 * k, 3.0 * k, 2.0 * k, '#f3ead8', z=7, rot=-s_ * 14)
        l.elipse(cx + s_ * 5.2 * k, cy - .4 * k, 1.2 * k, None, '#1b130f', z=7)
    l.elipse(cx, cy + 9 * k, 5.6 * k, 3.6 * k, c3, z=7)
    l.elipse(cx, cy + 9 * k, 4.0 * k, 2.2 * k, '#a05a48', z=7)
    l.linea(P([(-3.4, 9), (3.4, 9)]), .7, '#3a1a14')
    l.poli(P([(-1.6, 3), (1.6, 3), (2.2, 6), (-2.2, 6)]), mez(c1, '#000000', .35), z=6)
    l.elipse(cx - 6 * k, cy - 10 * k, 2 * k, 3.4 * k, mez(c1, '#ffffff', .5), op=.6, rot=20)


@celda('cartel_lucha')
def cartel_lucha():
    l = Lienzo('#f0cf3a', semilla('cartel_lucha'))
    x, y = l.coords()
    l.c[:] = rgb('#f6d63c') + (rgb('#e2542a') - rgb('#f6d63c')) * suave(y, 24, 110)[..., None]
    a = np.arctan2(y - 66, x - 64)
    l.tinte('#fbe98a', ((np.sin(a * 14) > 0) * .5))
    l.tono(1 + .035 * l.ruido(6, oct=4))
    l.rect(0, 0, 128, 27, '#c4201c', z=0)
    l.texto(64, 13.8, 'LUCHA LIBRE', 20, '#ffe65a', 118, 'impact', borde=('#2a0f0c', 1.0), sombra=('#2a0f0c', 1.6, 1.6))
    mascara_lucha(l, 35, 58, 1.18, '#2a8a4a', '#f0c42c', '#f2ead6', 0)
    mascara_lucha(l, 94, 58, 1.18, '#7a2fa0', '#f2f0ea', '#e23a34', 1)
    l.elipse(64.5, 74, 9.4, None, '#1a1416', z=8)
    l.elipse(64.5, 74, 8, None, '#c4201c', z=9)
    l.texto(64.5, 74, 'VS', 9, '#ffffff', 11.6, 'impact', z=9)
    l.rect(0, 101, 128, 128, '#18345e', z=0)
    l.texto(64, 107.6, 'MASCARA vs MASCARA', 5.8, '#ffe65a', 104, 'recta')
    l.texto(64, 119.4, 'DOMINGO 5 PM', 8.6, '#ffffff', 92, 'impact', esp=.05)
    l.tinte('#efe6cc', suave(l.ruido(26, oct=4), 1.7, 2.3) * .8)      # papel gastado
    for q in (42.6, 85.3):
        l.tono(1 - .16 * np.clip(1 - np.abs(y - q), 0, 1))
        l.tono(1 + .10 * np.clip(1 - np.abs(y - q - 1.2), 0, 1))
    l.z += l.ruido(5, oct=4) * 1.2
    l.luz(.7, .2, .15, largo=6, env=False)
    return l


@celda('se_renta')
def se_renta():
    l = Lienzo('#efe9d8', semilla('se_renta'))
    l.tono(1 + .03 * l.ruido(5, oct=4))
    l.rect(3, 3, 125, 125, '#c62822', z=1)
    l.rect(8, 8, 120, 120, '#f2ecdc', z=1)
    l.tono(1 + .035 * l.ruido(6, oct=4))
    l.texto(64, 33, 'SE', 27, '#1f3f86', 42, 'negra')
    l.texto(64, 66, 'RENTA', 29, '#c62822', 102, 'impact', sombra=('#1f3f86', 1.2, 1.2))
    l.texto(64, 92, 'INFORMES AQUI', 7.6, '#2a2a30', 90, 'mano')
    l.texto(64, 107, 'TEL. 55-00-00', 8, '#2a2a30', 84, 'recta')
    for a, b in ((7, 7), (121, 7), (7, 121), (121, 121)):
        l.elipse(a, b, 2, None, '#4a4642', z=5, bola=True)
        l.poli([(a - 1.4, b + 2), (a + 1.4, b + 2), (a + .6, min(127, b + 18)), (a - .4, min(127, b + 14))], '#8a4a26', op=.5)
    x, y = l.coords()
    ox = l.ruido(8, oct=5) - np.clip(np.minimum.reduce([x, y, 128 - x, 128 - y]) / 13, 0, 1) * 2.4
    l.tinte('#9a5a34', suave(ox, .3, .9) * .85)
    l.tinte('#5e3420', suave(ox, 1.0, 1.6) * .7)
    escurre(l, 6, 122, 4, 40, n=10)
    l.z += l.ruido(4, oct=3) * 1.6
    l.luz(.9, .2, .2, largo=6, env=False)
    return l


@celda('bocina')
def bocina():
    l = Lienzo('#2b2a30', semilla('bocina'))
    l.rect(0, 0, 128, 128, '#2f2e35', z=0, bisel=2)
    l.tono(1 + .07 * l.ruido(60, oct=2))
    luces = ['#ff3a5a', '#ffd23a', '#3ad0ff', '#6aff6a', '#c86aff']
    for k in range(18):                                              # tira de focos alrededor
        for a, b in ((6 + k * 6.8, 5), (6 + k * 6.8, 123)):
            c = luces[k % 5]
            l.elipse(a, b, 3.2, None, c, op=.35)
            l.elipse(a, b, 1.9, None, mez(c, '#ffffff', .45), z=5, bola=True)
        for a, b in ((5, 6 + k * 6.8), (123, 6 + k * 6.8)):
            c = luces[(k + 2) % 5]
            l.elipse(a, b, 3.2, None, c, op=.35)
            l.elipse(a, b, 1.9, None, mez(c, '#ffffff', .45), z=5, bola=True)

    def cono(cx, cy, R):
        x, y = l.coords()
        l.elipse(cx, cy, R, None, '#b9bcc2', z=8)
        l.elipse(cx, cy, R * .93, None, '#17171b', z=6)
        l.elipse(cx, cy, R * .84, None, '#3a3940', z=3)
        r = np.hypot(x - cx, y - cy)
        m = r < R * .84
        l.z += np.where(m, -9 * (1 - r / (R * .84)), 0)
        l.tono(np.where(m & (np.sin(r * 2.4) > .3), .84, 1.0))
        l.elipse(cx, cy, R * .30, None, '#8d3fb0', z=0, bola=True, dz=5)
        l.elipse(cx - R * .1, cy - R * .12, R * .08, None, '#f0d8ff', op=.8)
        for i in range(8):
            t = i / 8 * 2 * math.pi
            l.elipse(cx + math.cos(t) * R * .965, cy + math.sin(t) * R * .965, .9, None, '#4a4b50')
    cono(64, 84, 33)
    cono(38, 31, 17)
    l.rect(62, 14, 114, 47, '#111114', z=-4, bisel=1)                # corneta de agudos
    for k in range(6):
        l.rect(64, 17 + k * 5, 112, 19 + k * 5, '#4c4b54', z=2, bisel=.6)
    l.poli([(80, 22), (96, 22), (108, 42), (68, 42)], '#8d3fb0', op=.35)
    for a, b in ((15, 64), (113, 64), (15, 112), (113, 112)):
        c = luces[(a * 3 + b) % 5]
        resplandor(l, a, b, 10, c, .5)
        l.elipse(a, b, 5, None, '#17171b', z=3)
        l.elipse(a, b, 4, None, c, z=5, bola=True)
        l.elipse(a - 1.2, b - 1.4, 1.3, None, '#ffffff', op=.8)
    l.luz(**LUZ)
    return l
