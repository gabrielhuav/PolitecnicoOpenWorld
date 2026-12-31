# Hoja "fachadas_abajo": 16 frentes completos de planta baja (4 m x 3 m; 32 px/m a lo ancho, 43 px/m a lo alto).
import numpy as np
from PIL import Image, ImageFilter
from atlas_base import *
from atlas_piezas import *

LUZ = dict(fuerza=.85, sombra=.42, ao=.38, largo=30, env=False)


def nuevo(n, col='#d9cdb4', **k):
    l = Lienzo(col, semilla(n))
    muro(l, col, **k)
    return l


@celda('abarrotes')
def abarrotes():
    l = nuevo('abarrotes', '#dcc89c')
    guardapolvo(l, 96, '#a3392c')
    mugre(l, .8)
    interior(l, 8, 36, 120, 122)
    repisas(l, 12, 42, 84, 92, 4)
    l.rect(8, 92, 84, 122, '#b98a56', z=-6, bisel=.6)
    l.rect(8, 90, 86, 93.5, '#d9b47c', z=0, bisel=.6)
    papel(l, 58, 97, 8, 10, '#f2d64c')
    papel(l, 69, 96, 8, 11, '#f0ebdc')
    refri(l, 88, 44, 118, 122)
    for x, c in ((8, '#e07b22'), (30, '#c9352b'), (52, '#7fa23a')):
        huacal(l, x, 98, x + 20, 122, c, r=2.0)
    toldo(l, 4, 124, 26, 41)
    tablero(l, 5, 3, 123, 27, '#f2c832', '#b03024')
    l.texto(64, 11.6, 'ABARROTES', 12.2, '#c22a22', 104, 'impact', sombra=('#6b1a14', .8, .8), esp=.04)
    l.texto(64, 22, 'LUPITA', 6.2, '#1f4e92', 46, 'impact', esp=.08)
    for x in (15, 113):
        l.elipse(x, 21.6, 3, None, '#e2762a', bola=True, dz=5)
        l.elipse(x + 2, 19, 1.5, .8, '#4f8a3c')
    alumbra(l, 8, 40, 86, 91)
    banqueta_pie(l, 123)
    l.luz(**LUZ)
    return l


@celda('tortilleria')
def tortilleria():
    l = nuevo('tortilleria', '#e6d7ad')
    guardapolvo(l, 92, '#c98a2f')
    interior(l, 8, 34, 120, 122, '#7a6a55', '#3a3028')
    l.rect(8, 34, 120, 92, '#c9c4b4', z=-16)
    for k in range(12):
        l.rect(8, 34 + k * 5, 120, 34.7 + k * 5, '#9a9585', z=-17)
    for k in range(23):
        l.rect(8 + k * 5, 34, 8.7 + k * 5, 92, '#9a9585', z=-17)
    # máquina tortilladora: tolva con masa, tres bandas con tortillas y lumbre, chimenea
    l.rect(66, 34, 73, 56, '#9aa1a1', z=-9, bisel=1.2)
    l.rect(64.6, 44, 74.4, 46, '#b9c0bf', z=-7, bisel=.5)
    l.rect(14, 55, 98, 92, '#a3abab', z=-8, bisel=1.6)
    l.poli([(17, 40), (43, 40), (37, 56), (23, 56)], '#c0c7c6', z=-5)
    l.poli([(18.6, 41), (41.4, 41), (40, 45), (20, 45)], '#efe3bd', z=-4)
    for q in range(3):
        y = 60 + q * 9.4
        l.rect(36, y, 95, y + 6.6, '#2f2a26', z=-12)
        l.rect(36, y + 4.6, 95, y + 6.6, '#e8702a', z=-12)
        for k in range(12):
            l.poli([(37 + k * 4.9, y + 6.6), (39 + k * 4.9, y + 3.6), (41 + k * 4.9, y + 6.6)], '#ffc24a', z=-12)
        l.rect(36, y + 2.6, 95, y + 3.5, '#8d9594', z=-9)
        for k in range(7):
            l.elipse(41 + k * 8.4 + (q % 2) * 3, y + 2.2, 3.3, 1.25, ['#f1dfae', '#e6cd92', '#d9b878'][q], z=-7)
    for k, c in enumerate(['#d8322b', '#3f9a4a', '#e8c23a']):
        l.elipse(20 + k * 5, 64, 1.5, None, c, z=-6, bola=True)
    l.rect(18, 70, 32, 86, '#8b9392', z=-7, bisel=.8)
    l.rect(20, 73, 30, 77, '#e9e4d2', z=-6.5)
    l.linea([(25, 76.6), (27.6, 73.8)], .5, '#a02020')
    foco(l, 32, 34, 44)
    foco(l, 102, 34, 42)
    # mostrador
    l.rect(6, 92, 122, 122, '#d9d2c0', z=2)
    for k in range(20):
        l.rect(6 + k * 6, 95, 6.7 + k * 6, 122, '#a89f8b', z=1)
    for k in range(5):
        l.rect(6, 95 + k * 6, 122, 95.7 + k * 6, '#a89f8b', z=1)
    l.rect(5, 89, 123, 95, '#8f5a34', z=8, bisel=1)
    for x, n in ((20, 7), (34, 5), (100, 6)):
        for k in range(n):
            l.elipse(x, 88.4 - k * 1.1, 5.4, 1.5, mez('#ecd9a0', '#c9a764', (k % 2) * .5), z=9 + k)
    l.rect(58, 78, 74, 89, '#dcdcd4', z=10, bisel=.8)
    l.elipse(66, 76, 6, None, '#f1efe6', z=11)
    l.linea([(66, 76), (69, 72.6)], .7, '#a02020', z=12)
    l.rect(56, 88, 76, 89.6, '#8b8f8e', z=12)
    tablero(l, 6, 4, 122, 27, '#f4ecd6', '#c0651f')
    l.texto(64, 15.6, 'TORTILLERIA', 12.5, '#b3441c', 88, 'impact', sombra=('#e7b23c', 1, 1), esp=.03)
    for x in (13.5, 114.5):
        l.elipse(x, 15.6, 5.2, None, '#e8cf86', z=10, bola=True)
        for q in ((-1.6, -1), (1.4, .6), (0, 2.2), (1.8, -2.2)):
            l.elipse(x + q[0], 15.6 + q[1], .7, None, '#b98a4a')
    l.rect(6, 27, 122, 33, '#cc9a3f', z=5, bisel=.6)
    papel(l, 96, 99, 21, 17, '#f3e04a', 0)
    l.letra(106.5, 104, 'KILO', '#a02020')
    l.letra(106.5, 111, '$14', '#2a2622')
    alumbra(l, 8, 33, 120, 90, -8.5)
    banqueta_pie(l, 123)
    l.luz(**LUZ)
    return l


@celda('taqueria')
def taqueria():
    l = nuevo('taqueria', '#e2683a')
    interior(l, 6, 32, 122, 122, '#8a4a30', '#3a2018')
    l.rect(61, 55, 118, 57, '#a87c4c', z=-6, bisel=.5)               # repisa con refrescos y salsas
    for k in range(13):
        botella(l, 64 + k * 4.2, 55, 13 + (k % 3 == 1) * -2, ['#c23a2c', '#e0912c', '#3f8d47', '#f0ead8', '#7b2c22'][(k * 2) % 5], z=-8)
    l.rect(62, 62, 100, 80, '#2f4a35', z=-5, bisel=.6)               # pizarrón de precios
    for k in range(4):
        l.rect(65, 65 + k * 3.7, 65 + l.rng.uniform(14, 20), 66 + k * 3.7, '#e8e4cf', op=.85)
        l.rect(90, 65 + k * 3.7, 96, 66 + k * 3.7, '#f0c94c', op=.9)
    # trompo de pastor
    l.rect(29, 40, 30.6, 88, '#8d8a82', z=-6)
    l.poli([(20, 50), (40, 50), (34, 84), (26, 84)], '#b8481f', z=-3)
    for _ in range(170):
        q = l.rng.uniform(0, 1)
        w = 10 - q * 6
        l.elipse(30 + l.rng.uniform(-w, w), 50 + q * 34, l.rng.uniform(1, 2.4), .8, ['#c9531f', '#a83a18', '#e07b2c', '#7d2a14', '#d9652a'][l.rng.integers(0, 5)], z=-2 + l.rng.uniform(0, 3))
    l.elipse(30, 47.5, 6, 3.2, '#efc23a', bola=True, z=2)
    for k in range(3):
        l.poli([(28 + k * 2, 45), (30 + k * 2, 45), (26 + k * 4, 39.5)], '#4f8a3c', z=2)
    l.rect(43, 50, 47, 86, '#55504a', z=-7)
    for k in range(5):
        l.rect(43.5, 52 + k * 7, 46.5, 56.5 + k * 7, '#ff9a3a', z=-6)
    resplandor(l, 45, 68, 15, '#ff9a3a', .45)
    foco(l, 54, 32, 42)
    foco(l, 110, 32, 41)
    # barra de azulejo a cuadros
    l.rect(5, 88, 123, 122, '#efe6d2', z=4)
    for j in range(5):
        for i in range(20):
            if (i + j) % 2:
                l.rect(5 + i * 5.9, 94 + j * 5.7, 10.9 + i * 5.9, 99.7 + j * 5.7, '#c23a2c', z=4, var=.06)
    l.rect(4, 86, 124, 94, '#c9ccc9', z=10, bisel=1.4)
    for x, c in ((56, '#3f8a3c'), (66, '#b5281e'), (76, '#e8e0c8'), (86, '#8fb84a')):
        l.elipse(x, 86, 4.2, 2.2, '#6a4a38', z=12)
        l.elipse(x, 85.4, 3.4, 1.5, c, z=13)
    for k in range(5):
        l.elipse(100 + k * 3.6, 85.5 - (k % 2) * 1.4, 2, None, '#8fbf3f', bola=True, z=12)
    tablero(l, 5, 3, 123, 29, '#f4cf3a', '#b5281e')
    l.texto(64, 16.2, 'TACOS', 17.5, '#c4231c', 74, 'negra', borde=('#ffffff', .9), sombra=('#7a1712', 1.3, 1.3))
    for x in (15, 113):
        l.elipse(x, 18, 7, 4.6, '#eec86a', bola=True, dz=6)
        l.elipse(x, 14.6, 5.6, 2.6, '#8c3c1e', z=10)
        for q in range(5):
            l.elipse(x - 4 + q * 2, 13.4, .9, None, ['#5fa03c', '#f3efe0'][q % 2], z=12)
    alumbra(l, 6, 30, 122, 87, -6.5)
    banqueta_pie(l, 123)
    l.luz(**LUZ)
    return l


@celda('farmacia')
def farmacia():
    l = nuevo('farmacia', '#e9ebe6')
    guardapolvo(l, 98, '#2f6db0')
    ventana(l, 9, 42, 50, 94, '#c9d0d3', 2, 0, 1.6, claro=1.15, repisa=None)
    ventana(l, 80, 42, 120, 94, '#c9d0d3', 2, 0, 1.6, claro=1.15, repisa=None)
    r = l.rng
    for a, b in ((11, 28), (31, 48), (82, 98), (102, 118)):          # cajas y frascos detrás del vidrio
        for yb in (60, 76, 92):
            x = a + r.uniform(0, 1)
            while x < b - 2.4:
                w, h = r.uniform(2.2, 4.4), r.uniform(5, 9)
                c = rgb(['#f2efe6', '#5fa8d8', '#e8574a', '#8fd0b0', '#f2efe6', '#e8c23a'][r.integers(0, 6)])
                l.rect(x, yb - h, min(b, x + w), yb, c, op=.8, z=-8.5, vidrio=1.0)
                l.rect(x + .4, yb - h * .62, min(b, x + w) - .4, yb - h * .4, ['#2f6db0', '#d8402f', '#3f9a5a'][r.integers(0, 3)], op=.8, z=-8.5, vidrio=1.0)
                x += w + .4
            l.rect(a - 1, yb, b + 1, yb + .9, '#d5dcde', op=.85, z=-8, vidrio=1.0)
    papel(l, 83, 62, 15, 16, '#f7f3ea', 0, z=-3)
    l.texto(90.5, 70, '2x1', 8, '#d02a2a', 12, 'impact', z=-3)
    papel(l, 104, 46, 13, 13, '#f0d43c', 3, z=-3)
    l.rect(53, 38, 77, 123, '#c9d0d3', z=2, bisel=.6)
    vidrio(l, 55, 40, 64.2, 118, -9, 1.2)
    vidrio(l, 65.8, 40, 75, 118, -9, 1.2)
    l.rect(62, 76, 63.4, 88, '#e8ebea', z=0)
    l.rect(66.6, 76, 68, 88, '#e8ebea', z=0)
    tablero(l, 4, 5, 124, 33, '#2a63ad', '#e9ebe6')
    l.texto(72, 19, 'FARMACIA', 14.5, '#ffffff', 84, 'recta', sombra=('#173a6b', 1, 1))
    l.rect(11, 16, 25, 22, '#5fc06a', z=11)
    l.rect(15, 12, 21, 26, '#5fc06a', z=11)
    l.rect(0, 33, 128, 36.5, '#cfd4d2', z=12, bisel=.8)
    banqueta_pie(l, 122)
    l.luz(**LUZ)
    return l


@celda('papeleria')
def papeleria():
    l = nuevo('papeleria', '#9ccbd6')
    guardapolvo(l, 100, '#e58a2e')
    interior(l, 8, 36, 120, 122, '#6b6250', '#332c25')
    repisas(l, 11, 40, 117, 88, 4, col='#c6b28c', pal=VIVOS + ['#f2ead8', '#f2ead8', '#ef8fb0'], tipos='cbc', luz_=1.05)
    for x, c in ((24, '#3a69b0'), (40, '#c33a5e'), (104, '#53a04c')):
        l.linea([(x - 1.6, 42), (x, 37.4), (x + 1.6, 42)], .7, '#2a2623', z=-2)
        l.poli([(x - 4, 41.4), (x + 4, 41.4), (x + 6, 45), (x + 6.2, 58), (x - 6.2, 58), (x - 6, 45)], rgb(c) * .72, z=0)
        l.poli([(x - 3.4, 42), (x + 3.4, 42), (x + 5.2, 45.4), (x + 5.2, 57.2), (x - 5.2, 57.2), (x - 5.2, 45.4)], c, z=4)
        l.rect(x - 4.2, 50, x + 4.2, 56.4, mez(c, '#ffffff', .22), z=6, bisel=.7)
        l.rect(x - 3.4, 51, x + 3.4, 51.7, '#2a2623', z=6)
        l.linea([(x - 4.2, 46.6), (x, 45.4), (x + 4.2, 46.6)], .6, '#f0ead8', z=5)
        l.rect(x - .6, 50.8, x + .6, 53, '#e8d9a0', z=6.4)
    l.rect(6, 90, 122, 122, '#d8d2c4', z=2)
    vidrio(l, 9, 95, 119, 118, 0, 1.5, enciende=False)
    for k in range(14):
        x = 12 + k * 7.6
        l.rect(x, 100 + (k % 3) * 2, x + 5.4, 114, VIVOS[(k * 5) % 12], z=1, bisel=.4)
    l.rect(5, 88, 123, 93, '#b98a56', z=8, bisel=1)
    l.rect(84, 74, 108, 88, '#dedbd0', z=9, bisel=1)                 # copiadora
    l.rect(86, 71.5, 106, 75, '#6d6f70', z=10, bisel=.6)
    papel(l, 96, 79, 14, 5, '#ffffff', 0, z=11)
    papel(l, 11, 96, 23, 15, '#f6e13e', 0, z=4)
    l.letra(22.5, 100, 'COPIA', '#c02020')
    l.letra(22.5, 106, '$1.00', '#2a2622')
    tablero(l, 4, 4, 124, 34, '#f7f1df', '#d8402f')
    pal = ['#d8402f', '#2f6db0', '#3f9a4a', '#e58a2e', '#8a3f94']
    x = 13
    for i, ch in enumerate('PAPELERIA'):
        w = 6 if ch == 'I' else 11.2
        l.texto(x + w / 2, 13.6 + (i % 2) * .8, ch, 11.6, pal[i % 5], None if ch != 'I' else 4, 'mano', sombra=('#3a3a3a', .6, .6))
        x += w + .8
    l.texto(64, 27, 'Y COPIAS', 7.6, '#24509a', 62, 'mano')
    alumbra(l, 8, 36, 120, 89)
    banqueta_pie(l, 123)
    l.luz(**LUZ)
    return l


@celda('conveniencia')
def conveniencia():
    l = nuevo('conveniencia', '#e8e2d2', cae=9)
    guardapolvo(l, 106, '#c9302a')
    l.rect(6, 38, 122, 122, '#b9bfc0', z=1, bisel=.8)
    for a, b in ((8, 36), (38, 63.2), (64.8, 90), (92, 120)):
        vidrio(l, a, 40, b, 120, -9, 1.35)
        # anaqueles detrás del vidrio
        for k in range(4):
            yb = 62 + k * 14
            x = a + 1.5
            while x < b - 4:
                w = l.rng.uniform(2.4, 4.2)
                l.rect(x, yb - 8, x + w, yb, rgb(VIVOS[l.rng.integers(0, 12)]) * .82, op=.62, z=-9, vidrio=1.0)
                x += w + .4
            l.rect(a + .6, yb, b - .6, yb + .8, '#c9cfcf', op=.6, z=-9, vidrio=1.0)
    d = (l.coords()[0] * .9 + l.coords()[1] * .7) % 46
    l.tinte('#dbe6ea', np.exp(-((d - 14) / 3.6) ** 2) * .4 * l.v)
    for x in (61, 66):
        l.rect(x, 74, x + 1.3, 92, '#eef0ee', z=1)
    papel(l, 12, 94, 20, 20, '#f2ce30', 0, z=-7)
    l.texto(22, 104, 'CAFE', 6.6, '#c02020', 16.5, 'impact', z=-6)
    papel(l, 96, 92, 20, 24, '#d8322b', 0, z=-7)
    l.texto(106, 104, '24H', 7.5, '#fff0b0', 15, 'impact', z=-6)
    l.rect(3, 4, 125, 36, '#d32f27', z=12, bisel=1)
    l.rect(3, 10, 125, 30, '#f6c62b', z=13)
    l.rect(3, 34, 125, 37, '#f4efe2', z=13, bisel=.6)
    l.texto(48, 20, 'LA ESQUINA', 12, '#c3241d', 76, 'negra', inclina=.0)
    l.elipse(107, 20, 13.5, 11, '#ffffff', z=15)
    l.elipse(107, 20, 12.4, 10, '#c3241d', z=15.5)
    l.texto(107, 20, '24H', 9, '#ffffff', 18, 'negra')
    banqueta_pie(l, 122)
    l.luz(**LUZ)
    return l


@celda('estetica')
def estetica():
    l = nuevo('estetica', '#e7a4bd')
    guardapolvo(l, 98, '#7d3f86')
    ventana(l, 10, 42, 72, 92, '#f0ebe4', 2, 0, 1.8, claro=1.15, cortina='#f3dbe4')
    for x, c, f, e in ((25, '#5a2f1c', '#f3d9b0', 0), (56, '#d09a3c', '#c9e2e6', 1)):   # carteles de peinados
        l.rect(x - 9, 47, x + 9, 78, f, z=-4)
        cl = mez(c, '#ffffff', .32)
        l.poli([(x - 7.4, 78), (x - 5, 72.6), (x + 5, 72.6), (x + 7.4, 78)], ['#c8325a', '#2f6db0'][e], z=-3.6)
        l.elipse(x, 60, 7.2, 8.4, c, z=-3.5)                         # melena
        if e:
            l.poli([(x - 7.4, 60), (x - 3.6, 60), (x - 4.4, 75), (x - 8.4, 73)], c, z=-3.4)
            l.poli([(x + 7.4, 60), (x + 3.6, 60), (x + 4.4, 75), (x + 8.4, 73)], c, z=-3.4)
        else:
            for q in (-6.4, 6.4):
                l.elipse(x + q, 66, 2.8, 3.4, c, z=-3.4)
        l.rect(x - 1.8, 67, x + 1.8, 74, '#d59a74', z=-3.2)
        l.elipse(x, 62.4, 4.4, 6.2, '#ecbc94', z=-3)
        l.poli([(x - 4.8, 60.4), (x - 4, 54.6), (x + 1.4, 53.4), (x + 4.8, 57), (x + 4.6, 60), (x + .6, 57.2)], c, z=-2.8)
        l.linea([(x - 5.4, 58), (x - 1, 52.8), (x + 4, 54)], .8, cl, z=-2.8)
        for q in (-1.9, 1.9):
            l.elipse(x + q, 62.2, .75, .6, '#2a1a14', z=-2.8)
        l.rect(x - 1.3, 66, x + 1.3, 66.9, '#b52a3a', z=-2.8)
    puerta(l, 84, 40, 112, 122, '#7d3f86', 2)
    vidrio(l, 88, 46, 108, 82, -4, 1.2, '#f3dbe4')
    papel(l, 85.4, 84.6, 25.4, 9.4, '#f7f1df', 0, z=-1)
    l.letra(98.2, 89.4, 'PASE', '#b52a3a')
    for k in range(8):                                               # poste de barbero
        y = 48 + k * 4.4
        l.poli([(118, y + 3), (123, y), (123, y + 2.2), (118, y + 5.2)], ['#c8322b', '#2f5fae'][k % 2], z=9)
    l.rect(117.4, 45, 123.6, 48, '#cfd4d2', z=11, bisel=.6)
    l.rect(117.4, 86, 123.6, 89, '#cfd4d2', z=11, bisel=.6)
    tablero(l, 6, 5, 122, 34, '#fbf3ea', '#b23a72')
    l.texto(64, 19, 'ESTETICA', 14, '#b1276a', 92, 'libroi', sombra=('#e9a9c4', 1.1, 1.1))
    l.linea([(22, 30), (50, 28.6), (78, 30), (106, 28.4)], .8, '#7d3f86', z=9)
    banqueta_pie(l, 122)
    l.luz(**LUZ)
    return l


@celda('vulcanizadora')
def vulcanizadora():
    l = nuevo('vulcanizadora', '#c9c1ae', cae=1.4)
    guardapolvo(l, 86, '#2d5f97')
    mugre(l, 1.2, 40)
    interior(l, 32, 38, 98, 122, '#4a423a', '#1d1916')
    l.rect(32, 36, 98, 40, '#77736c', z=6, bisel=1)
    l.rect(32, 111, 98, 122, '#4c463f', z=-6, var=.04)               # piso manchado de aceite
    l.rect(32, 111, 98, 112, '#2a2622', z=-8)
    for q in range(5):
        l.elipse(40 + q * 12, 114.5 + (q * 5) % 6, 5 - q % 3, 1.5, '#28241f', op=.6)
    l.rect(38, 74, 66, 78, '#8a6a42', z=-10, bisel=.6)               # banco de trabajo
    l.rect(40, 78, 42, 113, '#5e4629', z=-9)
    l.rect(62, 78, 64, 113, '#5e4629', z=-9)
    for k, c in enumerate(['#c33a2c', '#8f9696', '#d9a02c', '#8f9696']):
        l.rect(41 + k * 6, 67, 44.5 + k * 6, 74, c, z=-9, bisel=.4)
    for k in range(4):
        l.linea([(42 + k * 7, 48), (42 + k * 7, 58)], 1.2, '#9a9c9a', z=-9)
        l.elipse(42 + k * 7, 47, 1.7, None, '#9a9c9a', z=-9)
    l.rect(70, 100, 94, 111, '#7c1f18', z=1)                         # compresor: tanque acostado con ruedas, motor y reloj
    for q in (71, 93):
        l.elipse(q, 105.5, 3.6, 5.5, '#a82e22', z=2)
    l.rect(71, 100, 93, 111, '#c23a2a', z=3, bisel=2.6)
    l.rect(72, 101.6, 92, 103.2, '#ef8a72', op=.85)
    l.rect(75, 91, 84, 100, '#4a4c4e', z=4, bisel=1)
    for k in range(3):
        l.rect(76, 92.6 + k * 2.4, 83, 93.8 + k * 2.4, '#2a2b2d', z=3)
    l.rect(85, 93, 91, 100, '#8f9696', z=4, bisel=.8)
    l.elipse(88, 90.6, 2.4, None, '#e9e4d4', z=5)
    l.linea([(88, 90.6), (89.4, 89.4)], .5, '#c0261d')
    for q in (74, 90):
        l.elipse(q, 113.6, 4, None, '#1a1917', z=5)
        l.elipse(q, 113.6, 1.7, None, '#9a9c9a', z=6)
    l.linea([(72, 98), (67, 106), (66, 116), (56, 119.6), (47, 118)], 1, '#d9a02c', z=-4)
    foco(l, 72, 40, 50)
    for x, n in ((17, 6), (111, 5)):                                 # llantas apiladas
        for k in range(n):
            y = 118 - k * 8
            dx = l.rng.uniform(-1.2, 1.2)
            l.elipse(x + dx, y, 12.5, 5.4, '#2c2a28', z=8 + k, bola=True, dz=5)
            l.elipse(x + dx, y - 1.6, 11, 3.8, '#403d39', z=11 + k)
        l.elipse(x + dx, y - 2, 6, 2, '#161412', z=4)
    llanta(l, 113, 56, 10)
    tablero(l, 4, 5, 124, 31, '#f2ecdc', '#b3281f')
    l.texto(64, 17.6, 'VULCANIZADORA', 12.6, '#c0261d', 108, 'impact', sombra=('#1f3f73', .9, .9), esp=.02)
    l.texto(17, 44.4, 'AIRE', 8, '#c0261d', 22, 'impact')
    l.linea([(10, 52), (24, 52)], 1.2, '#c0261d')
    l.poli([(22, 49.6), (22, 54.4), (27, 52)], '#c0261d')
    escurre(l, 6, 122, 31, 14, n=14)
    alumbra(l, 32, 40, 98, 121, -11)
    banqueta_pie(l, 123, '#8f8577')
    l.luz(**LUZ)
    return l


def _grafiti(l, x0, y0, x1, y1):
    """Bomba de grafiti del barrio: "AZCA", como le dicen a Azcapotzalco. Letras infladas, torcidas y encimadas."""
    r, x, y = l.rng, *l.coords()
    n, paso = 4, (x1 - x0) / 4
    pal = [('#ff7ab8', '#a03ccf'), ('#ffe04a', '#f0682a'), ('#6ff0dc', '#2478dc'), ('#d8f45c', '#2fa455')]
    capas = []
    for k, (ch, giro) in enumerate((('A', 8), ('Z', -6), ('C', 7), ('A', -8))):
        m = masc_texto(ch, y1 - y0 + 3 * (k % 2), paso * 1.10, 'negra', rot=giro)
        q = np.zeros((l.H, l.W), np.float32)
        cx, cy = (x0 + paso * (k + .5)) * S, ((y0 + y1) / 2 + (-1) ** k * 1.8) * S
        a, b = int(cy - m.shape[0] / 2), int(cx - m.shape[1] / 2)
        q[a:a + m.shape[0], b:b + m.shape[1]] = m
        dx, dy = 4 * np.sin(y / 9.5 + k * 1.7), 3.5 * np.sin(x / 8.5 + k * 2.1)
        capas.append(np.clip(remapa(q, dx, dy), 0, 1))
    gordo = lambda m, q: np.asarray(Image.fromarray((np.clip(m, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(2 * int(q * S) + 1)).filter(ImageFilter.GaussianBlur(1.4)), np.float32) / 255
    todo = np.max(capas, 0)
    l.tinte('#2fb6d8', suave(gordo(todo, 5.6), .4, .6) * .9)          # nube de fondo
    l.tinte('#f6f2e8', suave(gordo(todo, 4.0), .4, .6))
    for k in (0, 2, 1, 3):
        m = capas[k]
        l.tinte('#17131f', suave(gordo(m, 2.6), .4, .6))
        f = suave(gordo(m, 1.2), .4, .6)
        t = suave(y, y0, y1)[..., None]
        c = rgb(pal[k][0]) * (1 - t) + rgb(pal[k][1]) * t
        l.c += (c - l.c) * f[..., None]
        luz_ = np.clip(f - np.roll(f, (6, 6), (0, 1)), 0, 1)          # brillo arriba a la izquierda y sombra abajo
        l.tinte('#ffffff', luz_ * .7)
        l.tinte('#2a1240', np.clip(f - np.roll(f, (-7, -7), (0, 1)), 0, 1) * .42)
    for k in range(4):
        a, b = x0 + paso * (k + .3), y0 + 4 + r.uniform(0, 3)
        l.elipse(a, b, 1.5, 1, '#ffffff', rot=-35)
    cx, cy = (x0 + x1) / 2, y0 - 10.5                                  # corona sobre las letras
    co = [(-9, 3.4), (-10.5, -4), (-5, -.4), (0, -6), (5, -.4), (10.5, -4), (9, 3.4)]
    l.poli([(cx + a * 1.16, cy + b * 1.22) for a, b in co], '#17131f')
    l.poli([(cx + a * .9, cy + b * .8) for a, b in co], '#ffdc3c')
    for _ in range(20):
        l.elipse(r.uniform(x0, x1), r.uniform(y0 - 9, y1 + 10), r.uniform(.3, 1.0), None, ['#ff6ab0', '#ffdc3c', '#5fe8d8', '#17131f'][r.integers(0, 4)], op=.85)
    for _ in range(11):                                              # escurrimientos
        a, b = r.uniform(x0 + 4, x1 - 4), y1 - 1
        l.rect(a, b, a + .8, b + r.uniform(5, 15), ['#a03ccf', '#f0682a', '#2478dc', '#17131f'][r.integers(0, 4)], op=.85)


@celda('cortina_grafiti')
def cortina_grafiti():
    l = nuevo('cortina_grafiti', '#c7b89a', cae=1.3)
    guardapolvo(l, 100, '#7c3b30')
    l.rect(7, 18, 121, 122, '#6d675e', z=2, bisel=.6)
    cortina(l, 10, 30, 118, 122, '#a3a49f')
    l.rect(8, 18, 120, 31, '#8d8f8b', z=12, bisel=2)
    _grafiti(l, 19, 55, 109, 92)
    y = l.coords()[1]
    m = (l.coords()[0] > 10) & (l.coords()[0] < 118) & (y > 31) & (y < 122)
    l.tono(np.where(((y - 30) % 5.2) / 5.2 > .84, .66, 1.0), m.astype(np.float32))
    for x in (30, 98):
        l.rect(x, 117, x + 5, 120, '#55524c', z=4, bisel=.5)
    l.linea([(14, 113), (18, 104), (20, 113), (25, 103), (27, 112), (31, 107), (35, 112), (44, 109), (15, 116)], .9, '#23222b')
    mugre(l, .7, 18)
    l.elipse(64, 9, 3.4, 2.2, '#e9e2cd', z=9, bola=True, vidrio=1.0)  # arbotante: prende de noche
    banqueta_pie(l, 123)
    l.luz(**LUZ)
    return l


@celda('zaguan')
def zaguan():
    l = nuevo('zaguan', '#e8a05f')
    guardapolvo(l, 102, '#8c3a2a')
    mugre(l, .9)
    l.rect(16, 17, 112, 123, '#cfc0a2', z=5, bisel=1)
    l.rect(20, 21, 108, 123, '#17161a', z=-10)
    for a, b in ((21, 63.4), (64.6, 107)):
        l.rect(a, 22, b, 122, '#2b2a2f', z=-6, bisel=.8)
        l.rect(a + 2, 78, b - 2, 119, '#35343a', z=-3, bisel=1.4)    # lámina de abajo
        l.rect(a + 6, 83, b - 6, 114, '#2c2b30', z=-1, bisel=1.4)
        vidrio(l, a + 2, 42, b - 2, 75, -8, .95)                     # de noche se ve la luz del patio
        reja(l, a + 2, 42, b - 2, 75, '#1b1a1d', 5.2, 1.1, z=2, rombos=.5)
        reja(l, a + 2, 25, b - 2, 38.5, '#1b1a1d', 5.2, 1.1, z=2)
        l.elipse((a + b) / 2, 98, 5.4, 7, '#46454c', bola=True, z=2, dz=2)
    for k in range(17):
        x = 22 + k * 5.25
        l.poli([(x - 1.3, 22), (x + 1.3, 22), (x, 16.6)], '#1b1a1d', z=8)
    l.rect(60, 80, 62.4, 86, '#c9ab4c', z=3, bisel=.4)
    l.rect(4.5, 60, 12.5, 66.5, '#2a5a94', z=5, bisel=.5)
    l.letra(8.5, 63.4, '27', '#f2efe2')
    l.rect(114.6, 72, 119, 78, '#d5d2c6', z=5, bisel=.5)
    l.elipse(116.8, 74, .8, None, '#3a3a3a', z=6)
    l.rect(114.4, 88, 124, 94, '#4b6a4f', z=5, bisel=.6)              # buzón
    l.rect(115.6, 89.4, 122.6, 90.2, '#15201a', z=5)
    l.elipse(64, 10, 3, 2.4, '#efe5c4', z=9, bola=True, vidrio=1.0)
    banqueta_pie(l, 123)
    l.luz(**LUZ)
    return l


@celda('casa_ventana')
def casa_ventana():
    l = nuevo('casa_ventana', '#7cc4b4')
    guardapolvo(l, 90, '#8e2f2b')
    mugre(l, .9)
    ventana(l, 34, 28, 94, 78, '#ece5d4', 2, 1, 1.6, cortina='#e9dfc6')
    reja(l, 30, 24, 98, 82, '#26232a', 5.6, .95, z=13, tr=(0, .5, 1), rombos=.25)
    l.rect(28, 82, 100, 85, '#2a272d', z=17, bisel=.5)
    for x, f in ((36, '#e0356a'), (50, '#f2b52c'), (64, '#d8302c'), (78, '#e86fa8'), (92, '#f2ede0')):
        maceta(l, x, 83, 8, 6.4, flor=f, alto=8, z=18)
    escurre(l, 32, 96, 86, 18, n=16)
    l.rect(8, 40, 20, 49, '#e9e2cf', z=5, bisel=.6)
    l.letra(14, 44.6, '11', '#1f3f73', 5)
    l.rect(108, 10, 110, 128, '#c9bfa8', z=6, bisel=.6)              # bajada de agua
    for y in (26, 66, 106):
        l.rect(107, y, 111, y + 1.4, '#8d8370', z=7)
    l.linea([(0, 14), (40, 15), (90, 13.4), (128, 14)], .6, '#2d2a28', z=4)
    l.rect(112, 60, 121, 74, '#a9ada9', z=6, bisel=.8)               # medidor de luz
    l.elipse(116.5, 65.4, 3.2, None, '#dfe6e6', z=9, bola=True)
    banqueta_pie(l, 124)
    l.luz(**LUZ)
    return l


@celda('fonda')
def fonda():
    l = nuevo('fonda', '#f0c04a')
    guardapolvo(l, 92, '#3c7a4e')
    interior(l, 40, 36, 122, 122, '#8a6a48', '#382a1f')
    repisas(l, 78, 42, 119, 64, 2, pal=['#3f7fb5', '#d8d2c0', '#b5553a', '#e0b93a'], tipos='l')
    l.rect(40, 113, 122, 122, '#7a5a42', z=-6)                       # piso de mosaico
    for k in range(14):
        l.rect(40 + k * 6, 113 + (k % 2) * 4.5, 46 + k * 6, 117.5 + (k % 2) * 4.5, '#a07a58', z=-6)
    l.rect(40, 112.4, 122, 113.2, '#3a2a20', z=-7)
    for k in range(9):                                               # papel picado
        x = 43 + k * 8.8
        c = ['#e0356a', '#2f9a8a', '#f0b52c', '#7a3f9a', '#e8662a'][k % 5]
        l.rect(x, 38, x + 7.6, 45, c, z=-3)
        for q in range(3):
            l.elipse(x + 1.8 + q * 2, 41.4, .7, None, '#4a3626', z=-3)
    for x in (62, 100):                                              # mesas con mantel de hule
        l.rect(x - 15, 88, x + 15, 104, '#e23b34', z=0, bisel=.8)
        for i in range(8):
            for j in range(4):
                if (i + j) % 2:
                    l.rect(x - 15 + i * 3.75, 88 + j * 4, x - 11.25 + i * 3.75, 92 + j * 4, '#f3ead6', z=.5)
        l.rect(x - 1.4, 104, x + 1.4, 122, '#4b3a2c', z=-4)
        l.elipse(x - 6, 87.6, 4, 1.4, '#e9e4d4', z=3)
        botella(l, x + 4, 88, 9, '#a8281e', z=2)
        for q in (-19, 16):
            l.rect(x + q, 92, x + q + 3, 122, '#3f7a94', z=-3, bisel=.5)
            l.rect(x + q, 80, x + q + 3, 93, '#3f7a94', z=-3, bisel=.5)
    l.rect(40, 70, 122, 90, '#4f8a7c', z=-14)                        # azulejo al fondo
    for q in range(17):
        l.rect(40 + q * 5, 70, 40.5 + q * 5, 90, '#2f5c52', z=-14.5)
    for q in range(4):
        l.rect(40, 70 + q * 5, 122, 70.5 + q * 5, '#2f5c52', z=-14.5)
    l.rect(44, 50, 58, 64, '#8a5c34', z=-10, bisel=.6)               # paisaje enmarcado
    l.rect(45.4, 51.4, 56.6, 62.6, '#8fc4dc', z=-11)
    l.poli([(45.4, 62.6), (49, 55), (52, 59), (54, 56.6), (56.6, 62.6)], '#4f7a58', z=-11)
    l.elipse(54, 54, 1.3, None, '#f6d04a', z=-11)
    l.rect(62, 49, 72, 64, '#f1ead8', z=-11, bisel=.3)               # calendario
    l.rect(62, 49, 72, 56, '#c8325a', z=-10.6)
    for q in range(12):
        l.rect(63.2 + (q % 4) * 2.1, 57.4 + (q // 4) * 2.1, 64.4 + (q % 4) * 2.1, 58.6 + (q // 4) * 2.1, '#5a5a62', z=-10.6)
    for x in (62, 100):                                              # mesas otra vez al frente del azulejo
        l.elipse(x - 6, 87.6, 4, 1.4, '#e9e4d4', z=3)
        l.elipse(x - 6, 87, 2.8, .9, '#c9662a', z=3.4)
        botella(l, x + 4, 88, 9, '#a8281e', z=2)
        l.rect(x + 7.6, 84.6, x + 10, 88, '#e8c23a', z=2, bisel=.4)
        for q in (-19, 16):
            l.rect(x + q, 80, x + q + 3, 93, '#3f7a94', z=-3, bisel=.5)
    foco(l, 81, 36, 50)
    resplandor(l, 81, 56, 26, '#ffd98a', .22)
    l.rect(8, 44, 34, 88, '#2f3b34', z=4)                 # pizarrón del menú
    l.rect(6.6, 42.6, 35.4, 45, '#8a5c34', z=7, bisel=.5)
    l.rect(6.6, 86, 35.4, 88.6, '#8a5c34', z=7, bisel=.5)
    l.rect(6.6, 42.6, 9, 88.6, '#8a5c34', z=7, bisel=.5)
    l.rect(33, 42.6, 35.4, 88.6, '#8a5c34', z=7, bisel=.5)
    l.letra(21.5, 50, 'MENU', '#f4e9c8')
    for k in range(5):
        l.rect(12, 56 + k * 4.2, 12 + l.rng.uniform(11, 18), 57.1 + k * 4.2, ['#f1ecd9', '#f3cf55', '#f3a5b5'][k % 3], op=.9)
    l.letra(21.5, 81, '$45', '#f3cf55', 3, True)
    maceta(l, 24, 122, 13, 10, flor='#e0356a', alto=14, z=6)
    tablero(l, 4, 4, 124, 33, '#fbf0d2', '#2f7a4a')
    l.texto(64, 12.6, 'COMIDA', 11, '#c0301f', 62, 'libro', sombra=('#f0b52c', .9, .9))
    l.texto(64, 25, 'CORRIDA', 9.6, '#1f6a3c', 74, 'libro')
    alumbra(l, 40, 36, 122, 121, -9)
    banqueta_pie(l, 123)
    l.luz(**LUZ)
    return l


@celda('mural_maguey')
def mural_maguey():
    l = Lienzo('#e9a64a', semilla('mural_maguey'))
    x, y = l.coords()
    n1 = l.ruido(5, oct=3)
    t = suave(y, 0, 70)
    l.c[:] = rgb('#3f8fb5') + (rgb('#f2b65a') - rgb('#3f8fb5')) * t[..., None]
    for k, (r0, c) in enumerate(((26, '#f0913a'), (20, '#f6c23c'), (14, '#fbe27a'))):   # sol con rayos
        if k == 0:
            for i in range(16):
                a = i / 16 * 2 * np.pi
                q = 38 if i % 2 else 32
                l.poli([(96 + np.cos(a - .12) * 20, 32 + np.sin(a - .12) * 20), (96 + np.cos(a) * q, 32 + np.sin(a) * q), (96 + np.cos(a + .12) * 20, 32 + np.sin(a + .12) * 20)], '#e8662a')
        l.elipse(96, 32, r0 * .88, None, c)
    l.poli([(4, 78), (34, 30), (44, 26), (54, 31), (88, 78)], '#6a5a8c')          # volcán
    l.poli([(47, 27.4), (54, 31), (88, 78), (60, 78)], '#54467a')
    l.poli([(24.6, 45), (34, 30), (44, 26), (54, 31), (64.6, 46), (59, 44), (55, 50), (50, 43), (45, 52), (39.6, 43), (34.6, 50), (31, 43)], '#f4efe6')
    l.poli([(48, 28), (54, 31), (64.6, 46), (59, 44), (55, 50), (51, 43)], '#c9c3dc')
    l.elipse(47.6, 28.2, 6, 1.8, '#4a3f6a')
    for k in range(4):
        l.elipse(46 + k * 5, 20 - k * 4.6, 4 + k * 1.2, 3, '#e6ddd6', op=.85)
    yo = y - 74 - 5 * np.sin(x / 15) - 1.2 * n1
    l.tinte('#c8552e', suave(yo, 0, .5))
    yo = y - 88 - 4 * np.sin(x / 11 + 2) - 1.2 * n1
    l.tinte('#8f3a2c', suave(yo, 0, .5))
    for k in range(8):
        l.linea([(k * 18 - 8, 128), (30 + k * 10, 92)], 1.3, '#b85a35', op=.8)
    l.elipse(62, 110, 17, 9, '#2a6a4e')
    for i in range(15):                                              # maguey
        a = np.pi * (1.04 - i / 14 * 1.08)
        L = 40 + 8 * np.sin(i * 2.1)
        bx, by = 62 + (i - 7) * 1.5, 112
        tx, ty = bx + np.cos(a) * L, by - abs(np.sin(a)) * L - 4
        nx, ny = -np.sin(a), -np.cos(a)
        mx, my = bx + (tx - bx) * .45, by + (ty - by) * .5
        c = ['#2f7a5a', '#3f9a6a', '#58b07a'][i % 3]
        l.poli([(bx - nx * 3, by), (mx + nx * 5, my + ny * 5), (tx, ty), (mx - nx * 5, my - ny * 5), (bx + nx * 3, by)], c)
        l.linea([(bx, by), (mx, my), (tx, ty)], .8, '#1f5a44')
        l.linea([(mx + nx * 4.6, my + ny * 4.6), (tx, ty)], .7, '#a8d8a0')
        l.elipse(tx, ty, .9, None, '#5a2a1c')
    l.rect(0, 116, 128, 128, '#3a3f74')
    for k in range(9):
        q = k * 14.4 - 1
        l.poli([(q, 126), (q + 7, 118), (q + 14, 126)], '#e8a02c')
        l.elipse(q + 7, 124, 1.5, None, '#e0356a')
    # la pared debajo de la pintura
    l.tono(1 + .05 * l.ruido(50, oct=3) + .05 * l.ruido(4, oct=3))
    hy = np.abs((y % 10.7) - 5.35) > 5.0
    hx = np.abs(((x + (np.floor(y / 10.7) % 2) * 10.7) % 21.4) - 10.7) > 10.4
    l.tono(np.where(hx | hy, .86, 1.0))
    m = l.ruido(7, oct=5) - 2.0
    l.tinte('#b7ab98', suave(m, 0, .15) * .85)
    mugre(l, .6, 16)
    l.luz(.5, 0, .2, env=False)
    return l


@celda('barda_sonidero')
def barda_sonidero():
    l = nuevo('barda_sonidero', '#ece6d6', cae=1.9)
    y = l.coords()[1]
    l.tinte('#e0357a', suave(y, 100, 101) * .95)
    l.tinte('#f4c52c', suave(y, 96.4, 97) * (1 - suave(y, 100, 100.6)) * .95)
    pal = ['#e02a5a', '#1f62b8', '#e8871f', '#2a9a50', '#8a2fa0']
    x = 12
    for i, (ch, w) in enumerate(zip('BAILE', (25, 25, 10, 22, 22))):
        l.texto(x + w / 2, 27, ch, 30, pal[i], w - 2.4, 'negra', borde=('#1d1a22', 1.1), sombra=('#1d1a22', 1.9, 1.9))
        x += w
    m = masc_texto('SONIDERO', 27, 112, 'impact', .03)
    g, r = engorda(m, 1.1 * S)
    X, Y = 64 * S - m.shape[1] / 2, 70 * S - m.shape[0] / 2
    l.sello(g, X - r + 2 * S, Y - r + 2 * S, '#1d1a22')
    l.sello(g, X - r, Y - r, '#1d1a22')
    t = np.linspace(0, 1, m.shape[0])[:, None, None]
    c = np.where(t < .5, rgb('#ffd83a') + (rgb('#ff7a2a') - rgb('#ffd83a')) * t * 2, rgb('#ff7a2a') + (rgb('#d81f5a') - rgb('#ff7a2a')) * (t - .5) * 2)
    l.sello(m, X, Y, np.broadcast_to(c, m.shape + (3,)).astype(np.float32))
    for a, b, q in ((10, 49, 3), (116, 49, 3), (64, 49, 2.2), (30, 49, 1.6), (96, 49, 1.6)):
        for k in range(5):
            w = k / 5 * 2 * np.pi - np.pi / 2
            l.poli([(a + np.cos(w - .6) * q * .45, b + np.sin(w - .6) * q * .45), (a + np.cos(w) * q * 1.3, b + np.sin(w) * q * 1.3), (a + np.cos(w + .6) * q * .45, b + np.sin(w + .6) * q * .45), (a, b)], '#f0a81f')
    l.texto(64, 91, 'SABADO 8 PM', 5.4, '#1d1a22', 60, 'recta')
    m = l.ruido(9, oct=5) - 1.9
    l.tinte('#b9ab95', suave(m, 0, .15) * .85)
    escurre(l, 4, 124, 0, 24, n=16)
    mugre(l, .9)
    banqueta_pie(l, 125)
    l.luz(**LUZ)
    return l


@celda('panaderia')
def panaderia():
    l = nuevo('panaderia', '#f0dcb4')
    guardapolvo(l, 96, '#8a4a28')
    interior(l, 8, 36, 84, 122, '#a8794a', '#4a3020')
    pan = ['#c9813a', '#b5672a', '#dba45c', '#e8c78a', '#a8562a', '#e79ab0', '#f2e2bc']
    for k in range(3):
        yb = 55 + k * 15
        l.rect(8, yb, 84, yb + 1.8, '#d0a064', z=-8, bisel=.5)
        x, q0 = 13, l.rng.integers(0, 3)
        while x < 81:
            c, t = pan[l.rng.integers(0, 7)], (q0 + int(x / 26)) % 3
            if t == 0:                                               # concha: costra rayada
                l.elipse(x, yb - 2.9, 4.4, 3.5, mez(c, '#8a4a1c', .35), z=-9)
                l.elipse(x, yb - 3.3, 4, 3.1, c, bola=True, z=-8, dz=5)
                for q in (-2.4, -.8, .8, 2.4):
                    l.linea([(x + q * .45, yb - 6), (x + q, yb - 3), (x + q * 1.2, yb - 1.2)], .5, rgb(c) * .68)
                x += 8.8
            elif t == 1:                                             # cuernito
                l.linea([(x - 3.6, yb - 1.4), (x - 1.8, yb - 4), (x + 1.6, yb - 4), (x + 3.6, yb - 1.4)], 2.9, '#c8853c', z=-6)
                for q in (-2.2, 0, 2.2):
                    l.linea([(x + q, yb - 5.4), (x + q * .8, yb - 2.4)], .5, '#8a5220')
                x += 9.6
            else:                                                    # dona y oreja
                l.elipse(x, yb - 3.2, 3.7, 3.2, '#a8622a', bola=True, z=-8, dz=4)
                l.elipse(x, yb - 3.8, 3.2, 2.3, pan[4 + l.rng.integers(0, 3)], z=-5)
                l.elipse(x, yb - 3.4, 1.1, .8, '#4a3020', z=-9)
                x += 8
    foco(l, 26, 36, 42)
    foco(l, 66, 36, 42)
    l.rect(6, 94, 86, 122, '#b9793f', z=2, bisel=1)
    vidrio(l, 9, 98, 83, 117, 0, 1.5)
    for k in range(9):
        l.elipse(14 + k * 8, 112, 3.7, 2.7, pan[(k * 3) % 7], bola=True, z=1, dz=4)
    l.rect(8, 113.6, 84, 115, '#e4d2a8', z=2)
    l.rect(5, 91.6, 87, 95.4, '#8f5a30', z=8, bisel=.8)
    for k in range(9):                                               # canasto de bolillos
        l.elipse(15 + (k % 5) * 4 + (k // 5) * 2, 84.6 - (k // 5) * 2.8, 2.9, 1.9, ['#d99a4c', '#c98438', '#e2ae68'][k % 3], rot=-20 + 12 * (k % 4), z=9 + k * .3, bola=True, dz=4)
    l.poli([(9, 85), (37, 85), (34, 92), (12, 92)], '#a8743c', z=11)
    for k in range(9):
        l.linea([(10 + k * 3.2, 85.6), (12.4 + k * 2.7, 91.4)], .5, '#6e4620', z=11)
    l.rect(8.4, 84.2, 37.6, 85.8, '#c99654', z=13, bisel=.4)
    puerta(l, 94, 40, 118, 122, '#7a4224', 2)
    vidrio(l, 97.5, 45, 114.5, 80, -4, 1.2, '#f0dfb8')
    papel(l, 97.6, 59, 18, 9, '#fbf1d4', 0, z=-1)
    l.letra(106.5, 63.6, 'PASE', '#a83a1c')
    toldo(l, 4, 124, 28, 37, ('#d98a2e', '#f4e6c4'), 13, 2.6)
    tablero(l, 5, 4, 123, 29, '#7a3a1c', '#e8b45a')
    l.texto(64, 16.6, 'PAN CALIENTE', 13, '#fbe3a4', 104, 'libro', sombra=('#2f140a', 1, 1))
    alumbra(l, 8, 36, 84, 92, 3)
    banqueta_pie(l, 123)
    l.luz(**LUZ)
    return l


@celda('entrada_deptos')
def entrada_deptos():
    l = nuevo('entrada_deptos', '#cdbb9a')
    x, y = l.coords()
    ta = suave(y, 74, 74.4)                                          # lambrín de azulejito
    l.tinte('#5f7f78', ta * .95)
    l.tono(np.where((np.abs(x % 5.33 - 2.66) > 2.3) | (np.abs(y % 5.33 - 2.66) > 2.3), .74, 1 + .06 * l.ruido(24, oct=1)), ta)
    l.rect(38, 22, 98, 123, '#8d8a80', z=3, bisel=1)
    l.rect(41, 26, 95, 123, '#1f2326', z=-10)
    vidrio(l, 42, 26, 67.2, 41, -8, 1.1)
    vidrio(l, 68.8, 26, 94, 41, -8, 1.1)
    vidrio(l, 44, 46, 66, 117, -8, 1.15)
    vidrio(l, 70, 46, 92, 117, -8, 1.15)
    for a, b, c, d in ((41, 41.4, 95, 45), (41, 117, 95, 123), (41, 26, 43.6, 123), (92.4, 26, 95, 123), (66.4, 26, 69.6, 123)):
        l.rect(a, b, c, d, '#b7b2a2', z=-3, bisel=.5)
    l.rect(63.6, 78, 65, 92, '#e6dfc4', z=1)
    l.rect(71, 78, 72.4, 92, '#e6dfc4', z=1)
    l.rect(29, 9, 107, 21, '#2f4a44', z=20, bisel=1)                 # marquesina rotulada
    l.rect(29, 9, 107, 10.2, '#cfc3a2', z=21)
    l.rect(29, 19.8, 107, 21, '#cfc3a2', z=21)
    l.letra(68, 15, 'EDIFICIO 5', '#f4e8c6', 5)
    l.rect(6, 50, 32, 82, '#5f6366', z=5, bisel=1)                   # buzones
    for i in range(3):
        for j in range(4):
            a, b = 7.6 + i * 8, 51.6 + j * 7.4
            l.rect(a, b, a + 7, b + 6.4, '#b0a184', z=7, bisel=.6, var=.05)
            l.rect(a + 1.2, b + 1.3, a + 5.8, b + 2.1, '#26211a', z=6)
            l.elipse(a + 5.4, b + 4.4, .6, None, '#5c4a2a', z=8)
    l.rect(104, 56, 120, 82, '#c6c9c6', z=6, bisel=1)                # interfón
    for k in range(3):
        l.rect(107, 59 + k * 1.8, 117, 59.9 + k * 1.8, '#4a4d4d', z=6)
    for j in range(5):
        for i in range(2):
            l.rect(106.4 + i * 7, 66 + j * 3, 109 + i * 7, 67.8 + j * 3, '#f4efdd', z=8, bisel=.3)
            l.rect(109.8 + i * 7, 66.4 + j * 3, 112.2 + i * 7, 67.4 + j * 3, '#6a6d6c', z=6.5)
    foco(l, 68, 21, 25)
    maceta(l, 109, 122, 14, 12, flor=None, alto=20, z=8, col='#8d8a80')
    mugre(l, .7)
    banqueta_pie(l, 123)
    l.luz(**LUZ)
    return l
