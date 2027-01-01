# Hoja "letreros": señales, placas y carteles de la calle. Textos genéricos, sin marcas.
import math
import numpy as np
from atlas_base import *
from atlas_piezas import *

LUZ = dict(fuerza=.8, sombra=.3, ao=.25, largo=12, env=False)


def lamina_pintada(l, sucio=1.0):
    """Lámina con tierra y óxido que entra por las orillas (no se come las letras)."""
    en = (l.a > .5).astype(np.float32)
    x, y = l.coords()
    l.tono(1 + .030 * l.ruido(5, oct=4) + .018 * l.ruido(60, oct=2))
    d = np.clip(np.minimum.reduce([x, y, 128 - x, 128 - y]) / 12, 0, 1)
    if en.min() < 1:                                                 # recorte: la orilla es la del alfa
        d = np.minimum(d, np.clip((desenfoque(l.a, 9 * S, False) - .5) * 2.1, 0, 1))
    ox = l.ruido(9, oct=5) - d * 2.3
    l.tinte('#8a5030', suave(ox, .35, .95) * .85 * sucio * en)
    l.tinte('#4e2c1c', suave(ox, 1.1, 1.7) * .7 * sucio * en)
    l.tinte('#6b5f4d', suave(l.ruido(12, 3, oct=4), 1.0, 2.6) * .28 * sucio * en)
    l.tinte('#ffffff', suave(l.ruido(7, 2, oct=3), 1.3, 2.6) * .10 * en)     # pintura asoleada
    l.z += l.ruido(4, oct=3) * .8


def tornillos(l, pts):
    for a, b in pts:
        l.elipse(a, b, 1.7, None, '#8b8f8e', dz=4, bola=True)
        l.poli([(a - 1, b + 1.6), (a + 1, b + 1.6), (a + .5, b + 10), (a - .4, b + 8)], '#7d4a2c', op=.45)


@celda('letrero_uam')
def letrero_uam():
    l = Lienzo('#8e2430', semilla('letrero_uam'))
    l.rect(0, 0, 128, 128, '#8a2230', z=0, bisel=1.6)
    l.rect(4, 4, 124, 124, '#f2ebdd', z=1)
    l.rect(6, 6, 122, 122, '#8a2230', z=1)
    l.texto(64, 48, 'UAM', 48, '#f6f1e6', 100, 'negra', sombra=('#4a0f18', 1.6, 1.6))
    l.rect(14, 81, 114, 83.6, '#f2ebdd')
    l.texto(64, 99, 'AZCAPOTZALCO', 13.5, '#f6f1e6', 104, 'recta')
    lamina_pintada(l, .7)
    tornillos(l, ((11, 12), (117, 12), (11, 114), (117, 114)))
    l.luz(**LUZ)
    return l


@celda('alto')
def alto():
    l = Lienzo('#c01f22', semilla('alto'), hueco=True)
    oc = lambda r: [(64 + math.cos((k + .5) * math.pi / 4) * r, 64 + math.sin((k + .5) * math.pi / 4) * r) for k in range(8)]
    l.poli(oc(68.6), '#efeadc', z=4)
    l.poli(oc(64), '#bf2024', z=4)
    l.texto(64, 64, 'ALTO', 38, '#f5f1e6', 98, 'recta', z=4)
    lamina_pintada(l, .8)
    tornillos(l, ((64, 12), (64, 114)))
    l.luz(**LUZ)
    return l


@celda('no_estacionar')
def no_estacionar():
    l = Lienzo('#f0ece0', semilla('no_estacionar'), hueco=True)
    l.rect(6, 1, 122, 127, '#efeadc', z=4, bisel=.8)
    l.rect(9, 4, 119, 124, '#22242a', z=4)
    l.rect(10.6, 5.6, 117.4, 122.4, '#efeadc', z=4)
    l.elipse(64, 55, 47, None, '#c2232a', z=4)
    l.elipse(64, 55, 37, None, '#efeadc', z=4)
    l.texto(64, 55.5, 'E', 47, '#1f2126', 34, 'recta', z=4)
    l.linea([(38, 29), (90, 81)], 8.6, '#c2232a', z=4)
    l.texto(64, 112, 'NO PARAR', 8.6, '#1f2126', 74, 'recta', z=4)
    lamina_pintada(l, .8)
    tornillos(l, ((64, 6.4), (64, 121)))
    l.luz(**LUZ)
    return l


@celda('flecha')
def flecha():
    l = Lienzo('#1f2126', semilla('flecha'), hueco=True)
    l.rect(0, 36, 128, 92, '#1d1f24', z=4, bisel=.8)
    l.poli([(6, 57), (84, 57), (84, 43), (122, 64), (84, 85), (84, 71), (6, 71)], '#f2ede0', z=4)
    l.texto(42, 64, 'TRANSITO', 7, '#1d1f24', 56, 'recta', z=4)
    lamina_pintada(l, .8)
    tornillos(l, ((5, 42), (5, 86)))
    l.luz(**LUZ)
    return l


@celda('placa_calle')
def placa_calle():
    """Placa de 0.92 x 0.24 m: todo va estirado casi 4 veces a lo alto."""
    l = Lienzo('#256048', semilla('placa_calle'))
    l.rect(0, 0, 128, 128, '#efe9da', z=2, bisel=1)
    l.rect(2, 7, 126, 121, '#1f6a4c', z=2)
    l.texto(64, 46, 'CALLE', 62, '#f6f2e6', 72, 'recta', z=2)
    l.rect(4, 86, 124, 88.6, '#efe9da', z=2)
    l.texto(64, 104.6, 'COLONIA', 20, '#e4efe6', 44, 'recta', z=2)
    for a in (9, 119):
        l.elipse(a, 46, 1.6, 6, '#a9adab', dz=3, bola=True)
    l.tono(1 + .03 * l.ruido(5, oct=4))
    x, y = l.coords()
    ox = l.ruido(9, 5, oct=5) - np.clip(np.minimum.reduce([x / 5, (128 - x) / 5, y / 14, (128 - y) / 14]), 0, 1) * 2.4
    l.tinte('#8a5030', suave(ox, .3, .9) * .8)
    l.tinte('#6b5f4d', suave(l.ruido(20, 2, oct=4), 1.0, 2.6) * .25)
    l.luz(.7, .2, .2, largo=6, env=False)
    return l


@celda('semaforo')
def semaforo():
    """Cabeza de 0.36 x 1.0 m: las luces son elipses anchas para verse redondas ya montadas."""
    l = Lienzo('#26282b', semilla('semaforo'))
    x, y = l.coords()
    l.rect(0, 0, 128, 128, '#2b2e2c', z=0, bisel=1.6)
    for q in (42.6, 85.3):                                           # uniones entre las tres cajas
        l.rect(0, q - .7, 128, q + .7, '#0e0f10', z=-3)
    for q, c, on in ((22, '#ff3a2e', 1), (64, '#ffb01c', .82), (106, '#35e07a', .9)):
        d = np.hypot((x - 64) / 48, (y - q) / 17.2)
        l.elipse(64, q, 56, 19.6, '#101113', z=6)
        l.elipse(64, q, 48, 17.2, rgb(c) * on, z=1)
        m = (d < 1).astype(np.float32)
        l.tono(1.0 - .30 * suave(d, .45, 1.0), m)                    # lente: claro al centro, oscuro en la orilla
        l.tinte(mez(c, '#ffffff', .55), m * np.exp(-(np.hypot((x - 56) / 22, (y - q + 2.4) / 8)) ** 2) * .75)
        l.tono(np.where((np.abs((x / 2.8 + y) % 4 - 2) < .5) | (np.abs((x / 2.8 - y) % 4 - 2) < .5), .84, 1.0), m)
        l.elipse(40, q - 8, 9, 2.6, '#ffffff', op=.55, rot=-10)
        l.tono(1 - .62 * m * suave(-(y - q + 9.5 + 5 * (np.abs(x - 64) / 48) ** 2), 0, 3))      # sombra de la visera
    l.tono(1 + .05 * l.ruido(6, oct=4))
    l.tinte('#8d8a7c', suave(l.ruido(18, 4, oct=4), 1.2, 2.6) * .3 * (np.abs(x - 64) > 50))
    l.luz(.8, .3, .25, largo=10, env=False)
    return l


@celda('parabus')
def parabus():
    l = Lienzo('#e8e2d2', semilla('parabus'))
    l.rect(0, 0, 128, 128, '#6a6f72', z=3, bisel=1.6)
    l.rect(5, 5, 123, 123, '#e98a2c', z=-2)
    x, y = l.coords()
    m = ((x > 5) & (x < 123) & (y > 5) & (y < 123)).astype(np.float32)
    l.c += ((rgb('#f6c63a') + (rgb('#d8384a') - rgb('#f6c63a')) * suave(y, 20, 116)[..., None]) - l.c) * m[..., None]
    for k in range(9):
        a = k * .36 - .3
        l.poli([(64, 60), (64 + math.cos(a) * 120, 60 + math.sin(a) * 120), (64 + math.cos(a + .17) * 120, 60 + math.sin(a + .17) * 120)], '#fbe08a', op=.35)
    l.poli([(40, 100), (48, 52), (80, 52), (88, 100)], '#e9f3f4', z=-2)     # vaso de agua fresca, sin marca
    l.poli([(42.4, 97), (47.6, 62), (80.4, 62), (85.6, 97)], '#e0457f', z=-2)
    for k in range(5):
        l.rect(50 + k * 6, 66 + (k % 2) * 8, 56 + k * 6, 72 + (k % 2) * 8, '#f6b9cf', op=.8, z=-2)
    l.elipse(64, 52, 16, 3.4, '#f7f4ea', z=-2)
    l.linea([(70, 53), (80, 32)], 2.2, '#2f8fd0', z=-1)
    l.elipse(47, 55, 9, None, '#8cc03c', z=-1)
    l.elipse(47, 55, 6.6, None, '#d6ec94', z=-1)
    l.texto(64, 20, 'AGUA FRESCA', 12.6, '#8a1f3a', 104, 'impact', z=-2)
    l.texto(64, 111, 'BIEN FRIA', 10, '#fff6da', 70, 'libroi', z=-2)
    l.tinte('#ffffff', np.exp(-((x + y * .7 - 60) / 7) ** 2) * .22 * m + np.exp(-((x + y * .7 - 84) / 2.4) ** 2) * .2 * m)
    mugre(l, .3, 10)
    l.luz(**LUZ)
    return l


@celda('letrero_metro')
def letrero_metro():
    l = Lienzo('#e8702a', semilla('letrero_metro'))
    l.rect(0, 0, 128, 128, '#e8702a', z=2, bisel=2)
    l.rect(8, 10, 120, 64, '#f4efe4', z=2, bisel=.6)
    l.rect(40, 14, 88, 60, '#e8702a', z=3, bisel=2)                  # vagón de frente, genérico
    l.rect(45, 19, 83, 38, '#26313a', z=1, bisel=1)
    l.rect(63, 19, 65, 38, '#e8702a', z=3)
    l.poli([(46, 37), (56, 20), (61, 20), (51, 37)], '#8fa5b2', op=.6)
    for a in (48, 74):
        l.rect(a, 45, a + 6, 51, '#fff3c0', z=4, bisel=.8)
    l.rect(58, 44, 70, 52, '#f4efe4', z=3)
    l.rect(38, 58, 90, 61, '#4a4d50', z=4)
    l.texto(64, 88, 'METRO', 28, '#ffffff', 106, 'negra', sombra=('#9a3c10', 1.2, 1.2))
    l.rect(10, 109, 118, 119, '#f4efe4', z=2)
    l.texto(64, 114, 'ENTRADA', 6.6, '#c4501a', 50, 'recta', z=2)
    for a in (20, 100):
        l.poli([(a, 111), (a + 8, 111), (a + 4, 117.4)], '#c4501a')
    lamina_pintada(l, .5)
    l.luz(**LUZ)
    return l


@celda('anuncio_sonidero')
def anuncio_sonidero():
    l = Lienzo('#1a1030', semilla('anuncio_sonidero'))
    x, y = l.coords()
    l.c[:] = rgb('#ffd23a') + (rgb('#e8246a') - rgb('#ffd23a')) * suave(y, 4, 70)[..., None]
    l.c += (rgb('#3a1f9a') - l.c) * suave(y, 62, 128)[..., None]
    a = np.arctan2(y - 132, x - 64)
    l.tinte('#ffffff', (np.sin(a * 22) > .55) * .22)
    l.tono(1 + .04 * l.ruido(6, oct=4))
    l.texto(64, 17, 'GRAN BAILE', 17, '#1a1030', 112, 'impact', borde=('#fff0b0', 1.0))
    l.texto(64, 43, 'SONIDO', 15, '#ffffff', 74, 'libroi', borde=('#1a1030', 1.1), rot=4)
    l.texto(64, 63, 'LA CUMBIA', 17, '#ffe04a', 108, 'negra', borde=('#1a1030', 1.2), sombra=('#1a1030', 2, 2))
    for q in (20, 108):                                              # bocinas
        l.rect(q - 13, 76, q + 13, 108, '#1b1a20', z=2, bisel=1)
        l.elipse(q, 98, 8, None, '#8a8d94', z=3)
        l.elipse(q, 98, 6.6, None, '#2b2a31', z=3)
        l.elipse(q, 98, 2.4, None, '#ff5aa8', z=3)
        l.elipse(q, 83, 4.4, None, '#8a8d94', z=3)
        l.elipse(q, 83, 3.4, None, '#2b2a31', z=3)
    for bx, c1, c2, s_ in ((55, '#f0e8da', '#24365e', 1), (73, '#ff3f7f', '#ff3f7f', -1)):   # pareja bailando
        l.elipse(bx, 80, 3.4, 3.8, '#a86a44', z=2)
        l.elipse(bx, 78, 3.6, 2.6, '#1c120e', z=2)
        l.poli([(bx - 4, 84), (bx + 4, 84), (bx + 3.4, 95), (bx - 3.4, 95)], c1, z=2)
        if s_ > 0:
            l.poli([(bx - 3.6, 95), (bx + 3.6, 95), (bx + 5, 109), (bx + 1.8, 109), (bx, 99), (bx - 3, 109), (bx - 6, 109)], c2, z=2)
        else:
            l.poli([(bx - 3, 94), (bx + 3, 94), (bx + 9, 104), (bx - 7, 104)], c2, z=2)
            l.linea([(bx - 2, 104), (bx - 4, 109)], 1.5, '#a86a44')
            l.linea([(bx + 3, 104), (bx + 6, 108)], 1.5, '#a86a44')
        l.linea([(bx + s_ * 3, 86), (64, 82 - s_ * 2)], 1.7, '#a86a44', z=2)
    l.rect(0, 111, 128, 128, '#ffe04a', z=0)
    l.texto(64, 119.6, 'SABADO 9 PM  $50', 9.4, '#c0184e', 112, 'impact')
    for q in (42.6, 85.3):
        l.tono(1 - .14 * np.clip(1 - np.abs(y - q), 0, 1))
    l.tinte('#efe6cc', suave(l.ruido(26, oct=4), 1.8, 2.4) * .8)
    l.luz(.6, .2, .15, largo=6, env=False)
    return l


@celda('lona_menu')
def lona_menu():
    l = Lienzo('#f2ecdc', semilla('lona_menu'))
    x, y = l.coords()
    l.z += np.sin(x * 2 * np.pi / 42 + 1.4 * np.sin(y / 20)) * 2.4 + l.ruido(4, oct=3) * 1.6
    l.rect(0, 0, 128, 30, '#d0281f', dz=0)
    l.texto(64, 15.6, 'TACOS', 21, '#ffe04a', 88, 'negra', borde=('#5a100c', 1.1))
    fil = [('PASTOR', '$15'), ('BISTEC', '$18'), ('SUADERO', '$18'), ('LONGANIZA', '$18'), ('CAMPECHANO', '$20'), ('AGUA 1 LT', '$25')]
    for k, (a, b) in enumerate(fil):
        yy = 39 + k * 14.4
        l.rect(4, yy - 6.4, 124, yy + 6.6, ['#fbf5e4', '#f6dfa4'][k % 2], dz=0)
        l.texto(8, yy, a, 9, '#2a1a16', min(74, 8.2 * len(a)), 'angosta', ancla='i')
        l.texto(121, yy, b, 9.4, '#c0231c', 25, 'impact', ancla='d')
    l.rect(0, 121, 128, 128, '#2f7a3c', dz=0)
    for a, b in ((5, 5), (123, 5), (5, 123), (123, 123)):
        l.elipse(a, b, 2.2, None, '#c9ccc8', dz=2)
        l.elipse(a, b, 1.1, None, '#2a2422')
    l.tono(1 + .03 * l.ruido(6, oct=4))
    l.tinte('#8a7456', suave(l.ruido(8, 3, oct=4), 1.0, 2.6) * .35)
    l.luz(.9, .2, .2, largo=8, env=False)
    return l


@celda('letrero_hielo')
def letrero_hielo():
    l = Lienzo('#2f86c8', semilla('letrero_hielo'))
    x, y = l.coords()
    l.c[:] = rgb('#dff2f8') + (rgb('#5fb4e0') - rgb('#dff2f8')) * suave(y, 0, 128)[..., None]
    l.rect(0, 0, 128, 128, None, z=2, bisel=1.6)
    l.texto(63, 45, 'HIELO', 40, '#1f5fb0', 106, 'negra', borde=('#ffffff', 1.6), sombra=('#123a70', 2.4, 2.4))
    for k in range(9):                                               # nieve sobre las letras
        l.elipse(12 + k * 13, 25 + (k % 2) * 1.6, 6.4, 2.8, '#ffffff')
        l.poli([(9 + k * 13, 27), (14 + k * 13, 27), (11.6 + k * 13, 33 + (k * 5) % 7)], '#ffffff')
    for a, b, q in ((26, 98, 15), (58, 102, 14), (92, 97, 16)):      # cubos de hielo
        l.poli([(a - q, b - q * .4), (a, b - q), (a + q, b - q * .4), (a, b + q * .2)], '#f4fcff', z=3)
        l.poli([(a - q, b - q * .4), (a, b + q * .2), (a, b + q * 1.2), (a - q, b + q * .6)], '#a9dcf2', z=3)
        l.poli([(a + q, b - q * .4), (a, b + q * .2), (a, b + q * 1.2), (a + q, b + q * .6)], '#6fbce4', z=3)
        l.linea([(a - q * .7, b), (a - q * .3, b + q * .5)], 1, '#ffffff', op=.9)
    lamina_pintada(l, .8)
    l.luz(**LUZ)
    return l


@celda('letrero_grua')
def letrero_grua():
    l = Lienzo('#f0eadb', semilla('letrero_grua'))
    l.rect(0, 0, 128, 128, '#c4241f', z=2, bisel=1.4)
    l.rect(5, 5, 123, 123, '#f2ecdd', z=2)
    l.texto(64, 18, 'NO ESTACIONARSE', 15, '#c4241f', 110, 'impact', z=2)
    l.linea([(12, 32), (116, 32)], 1.6, '#c4241f')
    # silueta de grúa con coche
    l.rect(18, 62, 62, 72, '#1f2126', z=2)
    l.poli([(18, 62), (18, 50), (31, 50), (37, 62)], '#1f2126', z=2)
    l.poli([(20.4, 60), (20.4, 52.6), (29.4, 52.6), (33.4, 60)], '#f2ecdd', z=2)
    l.linea([(54, 63), (74, 42), (78, 46)], 3, '#1f2126', z=2)
    l.linea([(76, 45), (76, 55)], 1, '#1f2126', z=2)
    l.poli([(72, 58), (80, 50), (98, 53), (106, 63), (114, 66), (113, 75), (72, 68)], '#c4241f', z=2)
    l.poli([(82, 58.6), (84, 53.6), (95, 55.6), (100, 62)], '#f2ecdd', z=2)
    for a, b in ((28, 73), (52, 73), (81, 71.6), (105, 76)):
        l.elipse(a, b, 5, None, '#1f2126', z=2)
        l.elipse(a, b, 2, None, '#f2ecdd', z=2)
    l.texto(64, 92, 'SE USARA', 13.4, '#1f2126', 74, 'impact', z=2)
    l.texto(64, 111, 'GRUA', 19, '#c4241f', 78, 'negra', z=2)
    lamina_pintada(l, .9)
    tornillos(l, ((9.4, 9.4), (118.6, 9.4), (9.4, 116), (118.6, 116)))
    l.luz(**LUZ)
    return l


@celda('letrero_tienda')
def letrero_tienda():
    l = Lienzo('#f2c12e', semilla('letrero_tienda'))
    l.rect(0, 0, 128, 128, '#d0281f', z=2, bisel=1.6)
    l.rect(6, 6, 122, 122, '#f6c832', z=2)
    x, y = l.coords()
    a = np.arctan2(y - 64, x - 64)
    l.tinte('#fbe07a', (np.sin(a * 12) > 0) * ((x > 6) & (x < 122) & (y > 6) & (y < 122)) * .55)
    l.texto(64, 50, 'TIENDA', 36, '#d0281f', 112, 'impact', borde=('#ffffff', 1.4), sombra=('#7a1410', 2.4, 2.4))
    for k, (q, c) in enumerate(((24, '#e07b22'), (44, '#3f9a4a'), (64, '#a8281e'), (84, '#3f7fb5'), (104, '#8a3f94'))):
        if k % 2:
            l.rect(q - 6.6, 84, q + 6.6, 108, c, z=5, bisel=1)
            l.rect(q - 5, 91, q + 5, 100, '#f6efdc', z=5)
        else:
            botella(l, q, 108, 29, c, z=5)
    l.rect(10, 108, 118, 112, '#8a5a30', z=7, bisel=.8)
    lamina_pintada(l, .8)
    l.luz(**LUZ)
    return l


@celda('bandera', enfoque=.7)
def bandera():
    l = Lienzo('#f2efe6', semilla('bandera'))
    x, y = l.coords()
    xx = x + 1.6 * np.sin(y / 16)
    l.tinte('#12704a', 1 - suave(xx, 42.2, 43))
    l.tinte('#c4242c', suave(xx, 85, 85.8))
    r = np.hypot(x - 64, (y - 62))
    l.tinte('#7a5a34', ((r < 12) & (y < 66)) * .9)                    # insinuación de emblema: silueta sin detalle
    l.poli([(54, 60), (62, 50), (72, 50), (75, 56), (69, 58), (73, 66), (62, 70), (56, 66)], '#5c4024')
    l.poli([(52, 74), (58, 69), (70, 69), (76, 74), (64, 78)], '#3f7a4a')
    for k in range(11):
        t = math.pi * (.08 + .84 * k / 10)
        l.elipse(64 + math.cos(t) * 15.6, 65 + math.sin(t) * 13.6, 2, 1.2, '#4f8a4a', rot=math.degrees(t) + 90)
    pl = np.sin(x * 2 * np.pi / 48 + y / 22) + .4 * np.sin(x * 2 * np.pi / 23 + 1.3)
    l.z += pl * 5
    l.tono(1 + .07 * pl + .03 * l.ruido(6, oct=3))
    l.luz(.8, .15, .2, largo=8, env=False)
    return l


@celda('pantalla', enfoque=.5, grano=.012)
def pantalla():
    l = Lienzo('#1f8f9a', semilla('pantalla'))
    x, y = l.coords()
    l.c[:] = rgb('#5ff0e0') + (rgb('#12607f') - rgb('#5ff0e0')) * suave(np.hypot(x - 60, y - 54), 0, 92)[..., None]
    l.rect(10, 12, 118, 26, '#0d3c55', op=.7)
    l.rect(14, 16, 62, 22, '#c8fff0', op=.95)
    for k in range(6):
        l.rect(12, 36 + k * 9, 12 + l.rng.uniform(26, 58), 40 + k * 9, '#c8fff0', op=.8)
    l.rect(78, 36, 116, 84, '#0d3c55', op=.65)
    for k in range(6):
        h = [18, 30, 24, 40, 33, 44][k]
        l.rect(81 + k * 5.8, 82 - h, 85 + k * 5.8, 82, ['#ffe27a', '#8affb0'][k % 2], op=.95)
    l.rect(12, 98, 116, 114, '#0d3c55', op=.55)
    l.linea([(14 + k * 5, 106 + 5 * math.sin(k * .9) * math.cos(k * .37)) for k in range(21)], 1.4, '#c8fff0')
    l.tono(np.where(np.floor(y) % 2 > 0, .86, 1.06))
    l.tinte('#ffffff', np.exp(-((x + y * .8 - 58) / 9) ** 2) * .16)
    d = np.minimum(np.minimum(x, 128 - x), np.minimum(y, 128 - y))
    l.tono(.55 + .45 * suave(d, 0, 10))
    return l


@celda('letrero_taxi')
def letrero_taxi():
    l = Lienzo('#f6f0dc', semilla('letrero_taxi'))
    x, y = l.coords()
    l.c[:] = rgb('#fff7d8') + (rgb('#f0cf7a') - rgb('#fff7d8')) * suave(y, 20, 128)[..., None]
    l.rect(0, 0, 128, 128, None, z=2, bisel=3)
    l.texto(64, 62, 'TAXI', 56, '#22232a', 108, 'negra')
    for k in range(16):
        for q in range(2):
            if (k + q) % 2:
                l.rect(k * 8, 4 + q * 7, k * 8 + 8, 11 + q * 7, '#8e2430')
                l.rect(k * 8, 110 + q * 7, k * 8 + 8, 117 + q * 7, '#8e2430')
    l.tono(1 + .03 * l.ruido(5, oct=4))
    l.tinte('#8a7a5c', suave(l.ruido(9, 3, oct=4), 1.0, 2.6) * .35)
    l.luz(**LUZ)
    return l
