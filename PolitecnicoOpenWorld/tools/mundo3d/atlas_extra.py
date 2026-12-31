# Hoja "extra": pintura y caras de coche, marcas de la calle, brillo y sombra.
import numpy as np
from atlas_base import *


@celda('liso', tile=True, enfoque=0, grano=.006, colores=8)
def liso():
    l = Lienzo('#fbfbfb', semilla('liso'), tile=True)
    l.tono(1 + .008 * l.ruido(6, oct=3))
    return l


@celda('pintura', enfoque=0, grano=.004, colores=24)
def pintura():
    l = Lienzo('#f4f4f4', semilla('pintura'))
    x, y = l.coords()
    v = y / 128
    b = 1.0 - .20 * suave(v, .45, 1) + .02 * suave(v, .3, 0)
    b += .05 * np.exp(-((v - .22) / .05) ** 2) - .10 * np.exp(-((v - .34) / .045) ** 2) + .03 * np.exp(-((v - .42) / .03) ** 2)
    l.c[:] = np.clip(.93 * b, 0, 1)[..., None]
    l.tono(1 + .008 * l.ruido(8, 3, oct=3))
    return l


@celda('vidrio_auto', enfoque=.4, grano=.01)
def vidrio_auto():
    l = Lienzo('#33424f', semilla('vidrio_auto'))
    x, y = l.coords()
    l.c[:] = rgb('#4f6675') + (rgb('#222d38') - rgb('#4f6675')) * suave(y / 128, 0, 1)[..., None]
    d = x * .8 + y * .6
    l.tinte('#c4d6de', np.exp(-((d - 52) / 12) ** 2) * .5 + np.exp(-((d - 78) / 4) ** 2) * .4 + np.exp(-((d - 122) / 7) ** 2) * .22)
    l.tono(1 + .04 * l.ruido(6, oct=3))
    l.rect(0, 0, 128, 3, '#1b2128')
    l.rect(0, 125, 128, 128, '#14181d')
    return l


@celda('llanta', enfoque=.9, grano=.015)
def llanta_():
    l = Lienzo('#2c2b2a', semilla('llanta'), hueco=True)
    l.elipse(64, 64, 63.4, None, '#33322f', z=6)
    x, y = l.coords()
    r, a = np.hypot(x - 64, y - 64), np.arctan2(y - 64, x - 64)
    l.tono(np.where((r > 58) & (np.sin(a * 46) > .1), .72, 1.0))
    l.tinte('#4b4945', np.clip(1 - abs(r - 55) / 1.4, 0, 1) * .8)
    l.tinte('#4b4945', np.clip(1 - abs(r - 45) / 1.2, 0, 1) * .6)
    l.tono(1 + .06 * l.ruido(12, oct=3))
    l.elipse(64, 64, 40, None, '#1c1b1a', z=0)
    l.elipse(64, 64, 38, None, '#b8bcbb', z=8, bola=True)
    l.elipse(64, 64, 33, None, '#a4a9a8', z=9)
    for k in range(10):
        t = k / 10 * 2 * np.pi
        l.poli([(64 + np.cos(t - .13) * 16, 64 + np.sin(t - .13) * 16), (64 + np.cos(t - .15) * 30, 64 + np.sin(t - .15) * 30),
                (64 + np.cos(t + .15) * 30, 64 + np.sin(t + .15) * 30), (64 + np.cos(t + .13) * 16, 64 + np.sin(t + .13) * 16)], '#3a3b3b', z=2)
    l.elipse(64, 64, 13, None, '#c9cdcc', z=13, bola=True)
    l.elipse(64, 64, 5, None, '#7f8483', z=12)
    for k in range(5):
        t = k / 5 * 2 * np.pi - np.pi / 2
        l.elipse(64 + np.cos(t) * 9.5, 64 + np.sin(t) * 9.5, 1.5, None, '#5a5d5c', z=10)
    l.tinte('#5a4a38', suave(l.ruido(6, oct=4), .7, 2.3) * .4)
    l.luz(.8, .4, .3, largo=12, env=False)
    return l


def _carroceria(n):
    l = Lienzo('#efefee', semilla(n))
    y = l.coords()[1]
    l.c[:] = (.97 - .12 * suave(y, 0, 128))[..., None]
    l.tono(1 + .012 * l.ruido(5, oct=4))
    return l


@celda('auto_frente', enfoque=.9, grano=.01)
def auto_frente():
    l = _carroceria('auto_frente')
    l.rect(0, 0, 128, 14, '#f6f6f5', z=6, bisel=2)
    for q in (30, 98):
        l.linea([(q, 0), (q + (4 if q < 64 else -4), 14)], .8, '#a8a8a8', dz=-2)
    l.rect(4, 18, 124, 52, '#d9d9d8', z=-1, bisel=1)
    l.rect(36, 21, 92, 48, '#25272a', z=-7, bisel=.8)                # parrilla
    for k in range(6):
        l.rect(37, 23.4 + k * 4.2, 91, 25.2 + k * 4.2, '#8f9494', z=-2, bisel=.4)
    l.rect(62.6, 21, 65.4, 48, '#b9bdbd', z=0, bisel=.5)
    for a, b in ((6, 34), (94, 122)):                                # faros
        l.rect(a, 20, b, 49, '#5d6163', z=0, bisel=.8)
        l.rect(a + 1.4, 21.4, b - 1.4, 47.6, '#e9eef0', z=-1, bisel=1)
        for k in range(6):
            l.rect(a + 3 + k * 4, 22, a + 3.7 + k * 4, 47, '#b4bfc6', z=-1)
        l.elipse((a + b) / 2, 34.5, 8, 9, '#fbfcf4', z=3, bola=True)
        l.elipse((a + b) / 2, 34.5, 3, None, '#f6e9b8')
    l.rect(0, 20, 6, 49, '#e08a2c', z=-1, bisel=.6)
    l.rect(122, 20, 128, 49, '#e08a2c', z=-1, bisel=.6)
    l.rect(0, 56, 128, 92, '#57595a', z=10, bisel=2.4)               # defensa
    l.rect(0, 62, 128, 65, '#7b7e7f', z=12, bisel=.6)
    l.rect(44, 70, 84, 90, '#e9e6d8', z=12, bisel=.7)                # placa
    l.rect(45, 71, 83, 74.4, '#2f7a55', z=12)
    l.texto(64, 82, 'POW-98', 9.6, '#1d2a4a', 33, 'angosta', z=12)
    for a in (12, 98):
        l.rect(a, 74, a + 18, 84, '#e9e2c4', z=8, bisel=.8)
    l.rect(0, 94, 128, 128, '#2b2c2d', z=-3)
    for k in range(5):
        l.rect(20, 98 + k * 5, 108, 100.4 + k * 5, '#45474a', z=0)
    l.tinte('#6f5f4a', suave(l.coords()[1] + 5 * l.ruido(8, 2, oct=3), 86, 132) * .55)
    l.luz(.8, .4, .35, largo=14, env=False)
    return l


@celda('auto_atras', enfoque=.9, grano=.01)
def auto_atras():
    l = _carroceria('auto_atras')
    l.rect(8, 4, 120, 58, '#f1f1f0', z=3, bisel=1.6)                 # tapa de la cajuela
    l.linea([(8, 6), (8, 58), (120, 58), (120, 6)], .9, '#777777', dz=-3)
    for a, b in ((2, 38), (90, 126)):
        l.rect(a, 22, b, 50, '#4a1d1a', z=0, bisel=.7)
        l.rect(a + 1.2, 23.2, b - 1.2, 48.8, '#c3231d', z=1, bisel=1)
        q = b - 12 if a < 64 else a + 1.2
        l.rect(q, 37, q + 10.8, 48.8, '#ece6dc', z=1.5, bisel=.6)
        l.rect(a + 1.2 if a < 64 else b - 12, 37, (a + 12) if a < 64 else b - 1.2, 48.8, '#e08a2c', z=1.5, bisel=.6)
        for k in range(8):
            l.rect(a + 3 + k * 4.2, 23.4, a + 3.6 + k * 4.2, 48.6, '#7d1512', op=.5, z=1)
    l.rect(40, 24, 88, 50, '#d6d6d5', z=-2, bisel=1)
    l.rect(45, 27, 83, 46, '#e9e6d8', z=2, bisel=.7)
    l.rect(46, 28, 82, 31.2, '#2f7a55', z=2)
    l.texto(64, 38.8, 'POW-98', 9.2, '#1d2a4a', 32, 'angosta', z=2)
    l.elipse(64, 17, 2.4, None, '#8a8d8d', z=6, bola=True)
    l.rect(0, 62, 128, 94, '#57595a', z=10, bisel=2.4)
    l.rect(0, 68, 128, 71, '#7b7e7f', z=12, bisel=.6)
    for a in (8, 104):
        l.rect(a, 76, a + 16, 83, '#a81f1a', z=12, bisel=.6)
    l.rect(0, 96, 128, 128, '#2b2c2d', z=-3)
    l.elipse(100, 106, 7, 5, '#8f8f8c', z=6)
    l.elipse(100, 106, 4.8, 3.2, '#141414', z=-4)
    l.tinte('#6f5f4a', suave(l.coords()[1] + 5 * l.ruido(8, 2, oct=3), 88, 132) * .55)
    l.luz(.8, .4, .35, largo=14, env=False)
    return l


@celda('metal', tile=True, enfoque=.8, grano=.010)
def metal():
    l = Lienzo('#6b6f73', semilla('metal'), tile=True)
    l.tono(1 + .05 * l.ruido(4, 40, oct=3) + .05 * l.ruido(5, oct=4))
    l.tinte('#9aa0a4', suave(l.ruido(3, 50, oct=2), 1.0, 2.2) * .4)
    l.tinte('#7c4a2c', suave(l.ruido(12, oct=4), 1.7, 2.6) * .7)
    l.z += l.ruido(10, oct=3) * .5
    l.luz(.7, 0, .2)
    return l


@celda('negro', tile=True, enfoque=.6, grano=.014)
def negro():
    l = Lienzo('#26262a', semilla('negro'), tile=True)
    l.tono(1 + .08 * l.ruido(5, oct=4) + .08 * l.ruido(60, oct=2))
    l.tinte('#3c3b3e', suave(l.ruido(9, oct=3), 1.0, 2.4) * .5)
    return l


def _pintura_calle(n, col, m, fx, fy, hueco=2.3):
    """Pintura de tránsito gastada. fx, fy = ciclos por celda: la celda se estira en el piso y el desgaste debe verse parejo ahí, no aquí."""
    l = Lienzo(col, semilla(n), hueco=True)
    des = l.ruido(fx, fy, oct=3) + .45 * l.ruido(fx * 3, fy * 3, oct=1)
    l.a[:] = (m > 0) & (des < hueco)
    l.tono(1 + .035 * l.ruido(fx, fy, oct=3) + .02 * l.ruido(60, oct=1))
    gris = rgb(col) * .45 + rgb('#8f8b83') * .55                       # se adelgaza y deja ver el asfalto: casi todo es tono, no agujero (las mordidas grandes parecían letras)
    l.tinte(gris, suave(des, .3, 1.5) * .72)
    l.tinte('#8a867e', suave(des, hueco - .9, hueco) * .8)
    return l


@celda('raya_blanca', enfoque=.6, grano=.006)
def raya_blanca():
    l = Lienzo('#ffffff', 3)
    x, y = l.coords()
    return _pintura_calle('raya_blanca', '#e6e3d8', np.minimum(x, 128 - x) - 3 - .7 * l.ruido(6, 20, oct=3), 9, 18)


@celda('raya_amarilla', enfoque=.6, grano=.006)
def raya_amarilla():
    l = Lienzo('#ffffff', 4)
    x, y = l.coords()
    return _pintura_calle('raya_amarilla', '#e8b42e', np.minimum(x, 128 - x) - 3 - .7 * l.ruido(6, 20, oct=3), 9, 18)


@celda('cebra', enfoque=.6, grano=.006)
def cebra():
    """Ocho franjas de 10 px en paso de 16: de lejos se juntan en una banda clara en vez de borrarse. A lo ancho un texel mide 4 veces más que a lo largo."""
    l = Lienzo('#ffffff', 5)
    x, y = l.coords()
    u = x % 16
    m = np.minimum(np.minimum(u + .01, 10 - u), (np.minimum(y, 128 - y) - 1.2 - 1.2 * l.ruido(9, 2, oct=2)) * .5)
    return _pintura_calle('cebra', '#e8e4d8', m, 22, 6, 3)


@celda('tope', tile=True, enfoque=.8, grano=.012)
def tope():
    l = Lienzo('#e6b226', semilla('tope'), tile=True)
    x, y = l.coords()
    d = (x + y + 1.0 * l.ruido(16, oct=2)) % 64
    m = suave(d, 0, .6) * (1 - suave(d, 32, 32.6))
    l.tinte('#29282a', m * .95)
    l.tono(1 + .06 * l.ruido(5, oct=4) + .05 * l.ruido(60, oct=2))
    l.tinte('#807b72', suave(l.ruido(14, oct=5), 1.1, 1.7) * .85)
    l.tinte('#4a4743', suave(l.ruido(7, oct=4), 1.0, 2.4) * .4)
    l.z += l.ruido(30, oct=2) * .4
    l.luz(.6, 0, .2)
    return l


@celda('guarnicion', enfoque=.9, grano=.012)
def guarnicion():
    l = Lienzo('#e0ac2c', semilla('guarnicion'))
    x, y = l.coords()
    l.tono(1 + .05 * l.ruido(6, oct=4) + .05 * l.ruido(60, oct=2))
    m = l.ruido(12, 8, oct=5)
    l.tinte('#a39a8a', suave(m, .9, 1.15) * .95)
    l.tinte('#4a4540', suave(l.ruido(16, 3, oct=4), .8, 2.2) * .5 * suave(y, 10, 60))
    l.tinte('#a89e8d', suave(y + 1.0 * l.ruido(12, 2, oct=3), 63, 64.4))
    l.tono(1 + .06 * l.ruido(70, oct=2) * (y > 64))
    l.tinte('#3e3a35', np.clip(1 - abs(y - 63.6) / 1.6, 0, 1) * .5)
    l.tinte('#fbe08a', np.clip(1 - abs(y - 3) / 3, 0, 1) * .45)
    l.rect(0, 0, .9, 64, '#6a5526', op=.8)
    l.z += -suave(m, .9, 1.1) * 1.5
    l.luz(.8, .2, .2, largo=4)
    return l


@celda('coladera', enfoque=1.0, grano=.012)
def coladera():
    l = Lienzo('#6d6963', semilla('coladera'), hueco=True)
    x, y = l.coords()
    r, a = np.hypot(x - 64, y - 64), np.arctan2(y - 64, x - 64)
    l.elipse(64, 64, 62.6, None, '#8b857b', z=2)
    l.elipse(64, 64, 55, None, '#2f2d2b', z=-4)
    l.elipse(64, 64, 53, None, '#77716a', z=2)
    dentro = r < 46
    cuad = ((np.abs((x + y) % 11 - 5.5) > 1.5) & (np.abs((x - y) % 11 - 5.5) > 1.5) & dentro)
    l.z += cuad * 3.5
    l.tono(np.where(cuad, 1.12, np.where(dentro, .72, 1.0)))
    l.tinte('#3a3734', np.clip(1 - abs(r - 47) / 1.2, 0, 1) * .8)
    l.rect(48, 57, 80, 71, '#77716a', z=4, bisel=1)
    l.texto(64, 64, 'DRENAJE', 6.4, '#4a4640', 27, 'recta', dz=-1.5)
    for q in (22, 106):
        l.elipse(q, 64, 3, 2.4, '#15110f', z=-5)
    l.tono(1 + .07 * l.ruido(8, oct=4) + .05 * l.ruido(60, oct=2))
    l.tinte('#7a4a2c', suave(l.ruido(7, oct=4), .8, 2.2) * .5)
    l.luz(.9, .35, .3, largo=8, env=False)
    return l


@celda('halo', enfoque=0, grano=0, alfa_suave=True)
def halo():
    l = Lienzo('#ffdf9c', semilla('halo'), hueco=True)
    x, y = l.coords()
    r = np.hypot(x - 64, y - 64) / 63
    q = np.clip(1 - r, 0, 1)
    l.a[:] = np.clip(.62 * q ** 2 + .38 * q ** 6, 0, 1)
    l.c[:] = rgb('#ffcf7a') + (rgb('#fff6dc') - rgb('#ffcf7a')) * np.clip(q ** 2 * 1.2, 0, 1)[..., None]
    return l


@celda('sombra', enfoque=0, grano=0, alfa_suave=True)
def sombra():
    l = Lienzo('#000000', semilla('sombra'), hueco=True)
    x, y = l.coords()
    r = np.hypot(x - 64, y - 64) / 63
    l.a[:] = (1 - suave(r, .35, 1)) * 150 / 255
    l.c[:] = 0
    return l
