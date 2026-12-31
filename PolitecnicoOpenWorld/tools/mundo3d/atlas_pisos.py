# Hoja "fachadas_arriba": 16 módulos de piso alto (4 m x 3 m) que empalman a los lados y se apilan.
import numpy as np
from atlas_base import *
from atlas_piezas import *
from atlas_superficies import hiladas, tonos, fisura, muro_de_block

LUZ = dict(fuerza=.85, sombra=.42, ao=.38, largo=26, env=True)


def nuevo(n, col, cae=1.8, **k):
    l = Lienzo(col, semilla(n))
    muro(l, col, cae=cae, piso=False, **k)
    return l


def losa(l, col='#a59c8b', y=0, alto=5):
    """Canto de la losa de cada piso, arriba del módulo."""
    l.rect(-1, y, 129, y + alto, col, z=4)
    l.tono(1 + .06 * l.ruido(40, oct=2), suave(l.coords()[1], y, y + .1) * (1 - suave(l.coords()[1], y + alto - .1, y + alto)))
    escurre(l, 2, 126, y + alto, 9, n=12)


def muro_tabique(l, nx=10, ny=20):
    t, idn, b, u, v = hiladas(l, nx, ny, 1.15, .5, bisel=.7)
    l.c[:] = tonos(l, idn, ['#ab573d', '#b9654a', '#9b4c38', '#c07450', '#a4503f', '#8a4436', '#b35c3c'])
    l.tono(1 + .07 * t + .07 * l.ruido(50, oct=2) + .05 * l.ruido(3, oct=3))
    l.tinte('#a99b86', (1 - suave(b, 0, .6)) * .9)
    l.tinte('#cdbda6', suave(l.ruido(8, oct=4), 1.5, 2.6) * .45)
    l.z += b * 5


@celda('piso_mamey')
def piso_mamey():
    l = nuevo('piso_mamey', '#e9a566')
    losa(l, '#c98a52')
    for a in (15, 75):
        ventana(l, a, 34, a + 38, 90, '#efe6d2', 2, 0, 1.5, cortina=['#e8dcc0', '#c9d8dc'][a > 40])
        reja(l, a - 2, 31, a + 40, 93, '#2b2529', 5.2, .9, z=12, tr=(0, .5, 1), rombos=.25)
    l.linea([(0, 108), (60, 110), (128, 108)], .6, '#2a2622', z=4)
    l.luz(**LUZ)
    return l


def ropa(l, x0, x1, y, cols, z=16):
    """Tendedero con ropa colgada."""
    l.linea([(x0, y), ((x0 + x1) / 2, y + 1.6), (x1, y)], .5, '#e8e2d0', z=z)
    x, k = x0 + 2, 0
    while x < x1 - 7:
        c = cols[k % len(cols)]
        t = k % 4
        yy = y + 1.2
        if t == 0:                                      # playera
            l.poli([(x + 1.6, yy), (x + 7, yy), (x + 9, yy + 3.4), (x + 7.4, yy + 4.6), (x + 7, yy + 3.8), (x + 7, yy + 13), (x + 1.6, yy + 13), (x + 1.6, yy + 3.8), (x + 1.2, yy + 4.6), (x - .4, yy + 3.4)], c, z=z + 2)
            x += 10
        elif t == 1:                                    # pantalón
            l.poli([(x, yy), (x + 6.4, yy), (x + 6.8, yy + 17), (x + 3.9, yy + 17), (x + 3.2, yy + 6), (x + 2.6, yy + 17), (x - .3, yy + 17)], c, z=z + 2)
            x += 8
        elif t == 2:                                    # toalla
            l.poli([(x, yy), (x + 9, yy + .3), (x + 8.7, yy + 12), (x + .2, yy + 11.4)], c, z=z + 2)
            l.rect(x + .4, yy + 8.4, x + 8.6, yy + 9.4, mez(c, '#ffffff', .6), z=z + 2)
            x += 10.4
        else:                                           # calcetines
            for q in range(2):
                l.poli([(x, yy), (x + 1.8, yy), (x + 1.9, yy + 5.2), (x + 3.4, yy + 6.6), (x + .2, yy + 6.6)], c, z=z + 2)
                x += 3.8
            x += .8
        k += 1


@celda('piso_azul')
def piso_azul():
    l = nuevo('piso_azul', '#2f62b8', fondo='#a99c88')
    losa(l, '#d9d2bf')
    ventana(l, 34, 22, 94, 100, '#f0ebdc', 2, 0, 1.8, repisa=None, cortina='#efe4c8')
    ropa(l, 26, 104, 52, ['#e84a3f', '#3b4d78', '#f2d14a', '#f1ede0', '#4fb08a', '#7a3f8e'], z=10)
    l.rect(20, 100, 108, 106, '#cfc6b2', z=22, bisel=1)
    reja(l, 22, 74, 106, 100, '#f0ebdc', 5.2, 1.1, z=18, tr=(0, .92), rombos=.5)
    maceta(l, 29, 100, 8, 6, flor='#e0356a', z=20)
    maceta(l, 99, 100, 8, 6, flor='#f2b52c', z=20)
    l.luz(**LUZ)
    return l


@celda('piso_tabique')
def piso_tabique():
    l = Lienzo('#a9563d', semilla('piso_tabique'))
    muro_tabique(l)
    for a, b, c, d in ((0, 0, 128, 8), (0, 0, 7, 128), (121, 0, 128, 128)):   # castillo y dala de concreto
        l.rect(a, b, c, d, '#a39b8c', z=6, bisel=.4)
    x, y = l.coords()
    m = ((y < 8) | (x < 7) | (x > 121)).astype(np.float32)
    l.tono(1 + .09 * l.ruido(50, oct=3) + .05 * l.ruido(4, 9, oct=3), m)
    ventana(l, 38, 36, 90, 86, '#c3c8c9', 2, 0, 1.5, cortina='#d9c8e0', jamba='#a99f8e')
    l.rect(35, 30, 93, 34.4, '#a39b8c', z=5, bisel=.5)
    escurre(l, 10, 118, 8, 20, n=10)
    l.luz(**LUZ)
    return l


@celda('piso_block')
def piso_block():
    l = Lienzo('#989389', semilla('piso_block'))
    muro_de_block(l)
    l.z[:] = 0
    for a, b, c, d in ((0, 0, 128, 9), (0, 0, 8, 128), (120, 0, 128, 128)):
        l.rect(a, b, c, d, '#aba394', z=6, bisel=.4)
    x, y = l.coords()
    m = ((y < 9) | (x < 8) | (x > 120)).astype(np.float32)
    l.tono(1 + .09 * l.ruido(50, oct=3) + .05 * l.ruido(4, 9, oct=3), m)
    for q in (2, 4.6, 122.4, 125):                                   # varillas
        l.linea([(q, 0), (q + .5, 8), (q - .3, 17)], .7, '#8a4524', z=9)
        for k in range(6):
            l.rect(q - .5, k * 2.7, q + 1, k * 2.7 + .5, '#5e2f1a', z=9)
    ventana(l, 42, 38, 92, 88, '#8c5236', 2, 1, 1.4, jamba='#b7afa0')
    l.poli([(70, 40), (90, 40), (90, 62), (70, 62)], '#c9b48a', op=.92, z=-3, vidrio=0)     # cartón en un vidrio
    l.linea([(70, 40), (90, 62)], .5, '#9a8460')
    l.rect(39, 31, 95, 36, '#aba394', z=5, bisel=.5)
    l.rect(12, 60, 22, 64, '#d8d2c2', z=3)
    l.luz(**LUZ)
    return l


@celda('piso_unidad')
def piso_unidad():
    l = Lienzo('#e4ddcd', semilla('piso_unidad'))
    muro(l, '#e4ddcd', cae=2.1, piso=False)
    x, y = l.coords()
    l2 = Lienzo('#a9563d', semilla('piso_unidad') + 1)
    muro_tabique(l2, 12, 24)
    m = (y > 88).astype(np.float32)
    l.c += (l2.c - l.c) * m[..., None]
    l.z = np.where(m > 0, l2.z * .8, l.z)
    l.rect(0, 0, 128, 5, '#b9b09e', z=8, bisel=.5)
    l.rect(0, 84, 128, 89, '#c8bfac', z=8, bisel=.6)
    for a, c in ((6, '#efe6cf'), (48, None), (90, '#d6b9b0')):
        ventana(l, a, 28, a + 32, 80, '#d5d8d6', 2, 0, 1.4, repisa=None, cortina=c, jamba='#d9d1c0')
    l.rect(0, 6, 128, 22, '#c5473a', z=2)
    l.tono(1 + .05 * l.ruido(4, oct=4) + .04 * l.ruido(50, oct=2), ((y > 6) & (y < 22)).astype(np.float32))
    for a in (40, 82, 124.5):
        l.rect(a + 1, 5, a + 5, 88, '#d2c9b6', z=6, bisel=.5)
    escurre(l, 2, 126, 89, 20, n=14)
    l.luz(**LUZ)
    return l


@celda('piso_setentas')
def piso_setentas():
    l = Lienzo('#b4ab99', semilla('piso_setentas'))
    muro(l, '#b4ab99', cae=2.4, piso=False, fondo='#8f8778')
    l.rect(0, 0, 128, 9, '#a69c89', z=12, bisel=1)
    for k in range(4):
        a = k * 32
        l.rect(a + 1, 26, a + 31, 84, '#24282c', z=-8)
        vidrio(l, a + 2, 27, a + 30, 83, -8, 1.05, ['#e3d4ae', None, None, '#b9c4b0'][k])
        for q in (1, 15.3, 29.6):
            l.rect(a + q, 26, a + q + 1.4, 84, '#c5c2b4', z=-2, bisel=.4)
        l.rect(a + 1, 26, a + 31, 27.6, '#c5c2b4', z=-2)
        l.rect(a + 1, 82.6, a + 31, 84, '#c5c2b4', z=-2)
        l.rect(a + 1, 44, a + 31, 45.4, '#c5c2b4', z=-2, bisel=.4)
    l.rect(0, 84, 128, 89, '#cfc6b3', z=12, bisel=1)
    for k in range(16):                                              # antepecho precolado con costillas
        l.rect(k * 8 + 1, 91, k * 8 + 7, 124, '#a99f8c', z=5, bisel=1.2, var=.03)
    escurre(l, 2, 126, 89, 22, n=16)
    l.luz(**LUZ)
    return l


@celda('piso_menta')
def piso_menta():
    l = nuevo('piso_menta', '#a5d6bb', cae=3.0)
    losa(l, '#7fb79b')
    ventana(l, 36, 34, 92, 86, '#f1ece0', 2, 1, 1.6, cortina='#f0cfc0')
    for x, f in ((44, '#e0356a'), (84, '#f0a82c')):
        maceta(l, x, 87.6, 9, 6.4, flor=f, alto=9, z=14)
    l.poli([(30, 24), (98, 24), (102, 33), (26, 33)], '#b0563a', z=16)   # tejadillo
    for k in range(13):
        l.linea([(31.5 + k * 5.2, 24), (28 + k * 5.9, 33)], .7, '#7c3525', z=17)
    l.rect(10, 60, 16, 64, '#dcd6c6', z=4)
    l.luz(**LUZ)
    return l


@celda('piso_amarillo')
def piso_amarillo():
    l = nuevo('piso_amarillo', '#f0c64f')
    losa(l, '#d9a93a')
    ventana(l, 14, 34, 66, 88, '#5f4630', 2, 0, 1.8, cortina='#eadfc4')
    reja(l, 12, 32, 68, 90, '#e9e2d0', 6, .9, z=10, tr=(0, .33, .66, 1))
    l.rect(84, 54, 114, 76, '#dfdbcd', z=18, bisel=1.4)             # aire acondicionado
    l.elipse(96, 65, 8.6, None, '#4a4c4b', z=15)
    for q in range(4):
        l.elipse(96, 65, 8 - q * 2, None, ['#6c6f6d', '#4a4c4b'][q % 2], z=16)
    for k in range(6):
        l.rect(107, 57 + k * 3, 112, 58.2 + k * 3, '#7c7a70', z=17)
    l.rect(82, 76, 116, 79, '#5d5a54', z=20, bisel=.6)
    l.linea([(110, 79), (111, 96), (114, 110), (113, 128)], .8, '#e6e0d0', z=5)
    escurre(l, 86, 112, 79, 30, col='#8a6a34', n=8)
    l.luz(**LUZ)
    return l


@celda('piso_oficina')
def piso_oficina():
    l = Lienzo('#4a5055', semilla('piso_oficina'))
    r = l.rng
    for j in range(3):
        for i in range(4):
            a, b = i * 32, j * 42.667
            vidrio(l, a, b, a + 32, b + 42.667, -4, r.uniform(.72, 1.02), ['#8d9a8c', None, None, None, '#b9b19a'][r.integers(0, 5)])
            if j == 2:
                l.rect(a, b + 22, a + 32, b + 42.667, '#39464f', z=-3, vidrio=0)
    # oficina detrás del vidrio: tubos de luz y, en silueta que no enciende, escritorios con monitor, archivero y planta
    luz_, negro = dict(z=-4, vidrio=1.0), dict(z=-4, vidrio=0.0)
    for a in (6, 38, 102):
        l.rect(a, 5, a + 19, 7.4, '#ffffff', op=.8, **luz_)
    for a in (5, 69):
        l.rect(a, 98, a + 24, 100, '#12171c', op=.9, **negro)
        l.rect(a + 6, 87, a + 16, 95, '#12171c', op=.9, **negro)
        l.rect(a + 10, 95, a + 12, 98, '#12171c', op=.9, **negro)
        l.rect(a + 1, 100, a + 3, 107, '#12171c', op=.9, **negro)
        l.rect(a + 21, 100, a + 23, 107, '#12171c', op=.9, **negro)
    l.rect(39, 74, 50, 107, '#161c22', op=.9, **negro)
    l.rect(108, 98, 118, 107, '#12171c', op=.9, **negro)
    for k in range(7):
        l.linea([(113, 99), (113 + (k - 3) * 2.2, 90 - 4 * (k % 2)), (113 + (k - 3) * 3.6, 84 + abs(k - 3) * 2.2)], 1.5, '#14201a', op=.9, **negro)
    d = (l.coords()[0] + l.coords()[1] * .8) % 128
    l.tinte('#a9bfcc', (np.exp(-((d - 40) / 9) ** 2) * .26 + np.exp(-((d - 62) / 3) ** 2) * .22) * l.v)
    for i in range(5):
        l.rect(i * 32 - .9, 0, i * 32 + .9, 128, '#9ba1a2', z=6, bisel=.6)
    for j in range(4):
        l.rect(0, j * 42.667 - .9, 128, j * 42.667 + .9, '#8b9192', z=6, bisel=.6)
    l.rect(0, 106, 128, 107.4, '#8b9192', z=5, bisel=.4)
    l.luz(**LUZ)
    return l


@celda('piso_aula')
def piso_aula():
    l = Lienzo('#a9a59a', semilla('piso_aula'))
    muro(l, '#a9a59a', cae=2.6, piso=False, fondo='#8c877b')
    x, y = l.coords()
    l.tono(1 + .035 * l.ruido(4, 50, oct=2))
    l.rect(0, 0, 128, 14, '#b5b0a4', z=14, bisel=1)
    l.rect(0, 30, 128, 88, '#26292c', z=-8)
    for k in range(4):
        a = k * 32
        vidrio(l, a + 1, 31, a + 31, 87, -8, 1.1, ['#cfd2c0', None, None, None][k])
        l.rect(a, 30, a + 1.6, 88, '#9c2f2a', z=0, bisel=.4)
        l.rect(a + 15.4, 30, a + 16.8, 88, '#9c2f2a', z=0, bisel=.4)
        l.rect(a + 30.6, 30, a + 32, 88, '#9c2f2a', z=0, bisel=.4)
    for q in (30, 47, 86.4):
        l.rect(0, q, 128, q + 1.7, '#9c2f2a', z=0, bisel=.4)
    l.rect(0, 88, 128, 92, '#c2bdb0', z=10, bisel=.8)
    for k in (0, 64):
        l.rect(k - 1, 92, k + 1, 128, '#7e7a70', z=-2)
    for cx in (16, 48, 80, 112):
        l.elipse(cx, 100, 1, None, '#5f5b52', z=-2)
        l.elipse(cx, 120, 1, None, '#5f5b52', z=-2)
    escurre(l, 2, 126, 92, 22, n=14)
    l.luz(**LUZ)
    return l


@celda('piso_blanco')
def piso_blanco():
    l = nuevo('piso_blanco', '#e6e1d2', cae=2.3)
    losa(l, '#cdc5b3')
    for a in (14, 74):
        ventana(l, a, 32, a + 40, 90, '#2f63a8', 2, 1, 1.8, cortina=['#f0e6d0', None][a > 40], jamba='#d8d1c0')
    l.linea([(0, 22), (128, 22)], .7, '#6d675c', z=4)
    l.rect(62, 5, 65, 128, '#c5bda9', z=5, bisel=.8)
    l.luz(**LUZ)
    return l


@celda('piso_rosa')
def piso_rosa():
    l = nuevo('piso_rosa', '#e0397e', cae=3.0, fondo='#c9b49a')
    losa(l, '#f0e6cf')
    ventana(l, 42, 26, 86, 90, '#8a5a34', 2, 1, 2.2, repisa='#f0e6cf', cortina='#f4ecd8', jamba='#f0e6cf')
    for a, b in ((25, 38.5), (89.5, 103)):                           # postigos de madera
        l.rect(a, 25, b, 91, '#8a5a34', z=7, bisel=.8)
        for k in range(13):
            l.rect(a + 2, 28 + k * 4.8, b - 2, 31.4 + k * 4.8, '#a06c40', z=8, bisel=.7)
    l.rect(22, 98, 106, 101, '#f0e6cf', z=6, bisel=.6)
    for x, f in ((50, '#f2ede0'), (64, '#f0b52c'), (78, '#f2ede0')):
        maceta(l, x, 91.6, 9, 5.6, flor=f, alto=8, z=13)
    l.luz(**LUZ)
    return l


@celda('ciego_gris', enfoque=.75, grano=.007)
def ciego_gris():
    """Costado sin pintar de las casas: aplanado de cemento con lluvia de años. Se repite a lo alto y a lo ancho, nada debe reconocerse."""
    l = Lienzo('#a49e92', semilla('ciego_gris'))
    x, y = l.coords()
    l.tono(1 + .026 * l.ruido(4, oct=4) + .020 * l.ruido(26, oct=2) + .016 * l.ruido(70, oct=1))
    baja = 1 - .55 * suave(y, 20, 128)                                  # los escurrimientos nacen en la losa y se pierden
    l.tinte('#79746a', suave(l.ruido(26, 2, oct=3), .1, 2.4) * .55 * baja)
    l.tinte('#6f725c', suave(l.ruido(14, 2, oct=3), 1.0, 2.6) * .40 * baja)
    l.tinte('#bab4a7', suave(l.ruido(9, 5, oct=3), .8, 2.4) * .42)      # resanes
    q = suave(l.ruido(11, oct=4) + .5 * l.ruido(4, oct=1), 2.3, 2.55)   # aplanado caído, en escamas
    l.tinte('#8d8576', q * .8)
    l.z -= q * 1.4
    l.rect(0, 0, 128, 3, '#948e81', z=3, bisel=.5)
    l.tono(1 - .16 * np.clip(1 - np.abs(y - 3.6) / 1.2, 0, 1))
    r = l.rng
    for i in range(5):
        fisura(l, (i + r.random()) * 25.6, ((i * 3) % 5 + .3 + .6 * r.random()) * 24, r.uniform(1.0, 2.1), r.uniform(14, 26), .4, '#6d675c', .5, 1)
    l.luz(**{**LUZ, 'largo': 8})
    return l


@celda('ciego_anuncio')
def ciego_anuncio():
    l = Lienzo('#a9563d', semilla('ciego_anuncio'))
    muro_tabique(l)
    x, y = l.coords()
    zz = l.z.copy()
    gasto = suave(l.ruido(6, oct=5) + .5 * l.ruido(50, oct=2), -.4, 1.5)      # cuánto se ha caído la pintura
    p = Lienzo('#e8d9b0', 5)
    p.rect(9, 12, 119, 114, '#f1e3b8')
    p.elipse(64, 62, 47, 45, '#c23a2a')                              # medallón de rayos con una botella de refresco, sin letras
    p.elipse(64, 62, 41, 39, '#f0b93c')
    for k in range(12):
        t = k / 12 * 2 * np.pi + .1
        p.poli([(64, 62), (64 + 41 * np.cos(t), 62 + 39 * np.sin(t)), (64 + 41 * np.cos(t + .27), 62 + 39 * np.sin(t + .27))], '#fbe08c')
    bot = [(54, 102), (52, 99), (52, 68), (54, 61), (59, 54), (60, 32), (68, 32), (69, 54), (74, 61), (76, 68), (76, 99), (74, 102)]   # botella lisa de cuello largo
    p.poli([(64 + (a - 64) * 1.17, 67 + (b - 67) * 1.05) for a, b in bot], '#f6ead0')
    p.poli(bot, '#1f5f6e')
    p.poli([(55.6, 100), (54, 97), (54, 69), (56, 62.6), (61, 55), (61.8, 38), (63.4, 38), (63, 56), (59, 63), (57.4, 69), (57.4, 98)], '#7cc0bd')
    p.rect(58.6, 25.6, 69.4, 32, '#d8d2c0')
    p.rect(52, 74, 76, 92, '#f4e6c2')
    p.poli([(54, 90), (60, 78), (64, 84), (68, 76), (74, 90)], '#3f8a55')                # etiqueta con cerritos y sol
    p.elipse(69.5, 79, 2.4, 2.2, '#e8862a')
    for a, b in ((21, 25), (107, 25), (21, 101), (107, 101)):         # estrellas de las esquinas
        for q in range(5):
            w = q / 5 * 2 * np.pi - np.pi / 2
            p.poli([(a + np.cos(w - .63) * 2.3, b + np.sin(w - .63) * 2.3), (a + np.cos(w) * 6, b + np.sin(w) * 6), (a + np.cos(w + .63) * 2.3, b + np.sin(w + .63) * 2.3), (a, b)], '#2f6a9a')
    en = ((x > 9) & (x < 119) & (y > 12) & (y < 114)).astype(np.float32)
    junta = suave(zz, 1, 3)
    l.c += (p.c * .95 * (1 + .05 * l.ruido(40, oct=2))[..., None] - l.c) * (en * (1 - gasto * .62) * (.62 + .36 * junta) * .92)[..., None]
    escurre(l, 10, 118, 0, 40, n=14)
    l.luz(**LUZ)
    return l


@celda('piso_noche')
def piso_noche():
    l = Lienzo('#4b4a5c', semilla('piso_noche'))
    muro(l, '#565468', cae=2.0, piso=False, fondo='#45434f')
    losa(l, '#3f3d4c')
    for a, c in ((12, '#ffd98a'), (50, '#ffc766'), (88, '#ffe2a6')):
        l.rect(a - 1.3, 32.7, a + 29.3, 89.3, '#3c3a48', z=2)
        l.rect(a, 34, a + 28, 88, c, z=-6, vidrio=1)
        X0, Y0, X1, Y1 = [int(v * S) for v in (a, 34, a + 28, 88)]
        h, w = Y1 - Y0, X1 - X0
        v = np.linspace(1.08, .72, h)[:, None] * (1 + .06 * ruido(l.rng, 4, oct=3, w=w, h=h))
        l.c[Y0:Y1, X0:X1] *= v[..., None]
        l.poli([(a, 34), (a + 8, 34), (a + 5, 88), (a, 88)], rgb(c) * .74, z=-6, vidrio=1)
        l.poli([(a + 28, 34), (a + 20, 34), (a + 23, 88), (a + 28, 88)], rgb(c) * .74, z=-6, vidrio=1)
        for q in (0, 13.2, 26.6):
            l.rect(a + q, 34, a + q + 1.4, 88, '#34323e', z=-2)
        for q in (34, 86.6):
            l.rect(a, q, a + 28, q + 1.4, '#34323e', z=-2)
        l.rect(a - 2, 89, a + 30, 92, '#6a6878', z=8, bisel=.6)
    l.luz(**LUZ)
    return l


@celda('celosia')
def celosia():
    l = Lienzo('#bdb3a0', semilla('celosia'))
    x, y = l.coords()
    n, p = 8, 16
    u, v = (x % p) - p / 2, (y % p) - p / 2
    r = np.maximum(abs(u), abs(v))
    aro = (np.hypot(u, v) > 5.6) & (r < 7.1)
    cruz = (np.minimum(abs(u), abs(v)) < 1.15) & (r < 7.1)
    lleno = (r >= 7.1) | aro | cruz
    m = lleno.astype(np.float32)
    idn = (np.floor(x / p) * 8 + np.floor(y / p)).astype(int)
    t = l.rng.normal(0, 1, 64)[idn % 64]
    l.tono(1 + .05 * t + .05 * l.ruido(50, oct=2) + .05 * l.ruido(3, oct=3))
    l.tinte('#2b2824', (1 - m) * .92)
    l.tinte('#8f8674', (r > 7.6) * .7)
    l.tinte('#756b5a', suave(l.ruido(9, 3, oct=4), .8, 2.4) * .45 * m)
    l.z += m * 14 + (r > 7.6) * -1.5
    l.luz(.7, .55, .35, largo=22, pend=.8)
    return l
