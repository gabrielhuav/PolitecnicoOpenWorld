# Texturas de los personajes 3D estilo PS1.
# Toma los sprites de POW (frente, espalda y perfil), les quita el contorno negro, los DESENROLLA sobre el
# cuerpo articulado (cabeza, torso, brazo, mano, pierna, zapato, mochila...) y acomoda todo en personajes.webp.
# Uso:  python personajes.py      (escribe la textura y salida/personajes_uv.json)
#       node personajes.mjs       (escribe personajes.p3d y las vistas previas)
# Solo necesita Pillow y numpy.
import json
import os

import numpy as np
from PIL import Image, ImageDraw

AQUI = os.path.dirname(os.path.abspath(__file__))
SPR = os.path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'SPRITES')
SALIDA = os.path.join(AQUI, 'salida')
DESTINO = os.path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D', 'personajes.webp')
LADO = 1024


# ── Marcas por sprite ────────────────────────────────────────────────────────
# Todo en pixeles del sprite (193x249). F = frente, S = perfil mirando a la derecha, B = espalda.
# cab: F/S/B = (y de la coronilla, y de la barbilla); en B la "barbilla" es donde caeria, bajo la nuca.
#      r = 5 anillos de arriba abajo: (y en F, centro F, medio ancho F, atras S, adelante S, medio ancho B)
# tor / pie: filas (y, centro, medio ancho) y (y, orilla interior, orilla exterior).
# bra: filas del brazo en S (y, atras, adelante). Cajas = (x0, y0, x1, y1).
# melena: el pelo largo baja por detras de la quijada; dos filas (y en B, medio ancho B, atras S, adelante S).
# fal: filas F y B (y, centro, medio ancho) de la falda, bata o mandil. extra: parches sueltos {nombre: (vista, caja, ancho, alto)}.
MARCAS = {
    'escomboy': dict(ruta='PLAYER/escomboyIso', eje=101, pun=(139, 156),
        cab=dict(F=(26.7, 84), S=(31.7, 84.5), B=(45.5, 103.5), cB=95.7,
                 r=[(31, 96, 13, 92, 122, 14), (45, 95.5, 23.5, 80, 133, 23), (62, 96, 21, 83.5, 129, 22), (79.5, 97, 10.5, 93, 129, 13), (82.5, 97, 6, 114, 127, 8)]),
        torF=[(86, 96.5, 10), (93, 96, 22), (115, 96, 24), (140, 96, 24)], torB=[(93, 97, 12), (99, 97, 23), (125, 97, 25), (157, 97, 24)],
        pieF=[(143, 97, 121), (160, 98.5, 123.5), (185, 101, 125.5), (204, 101.5, 127)], pieB=[(160, 98, 124), (180, 100, 127), (205, 100.5, 127.5), (221, 101, 127.5)],
        pieS=[(184, 79.0, 107.0), (195, 79, 107), (213, 79.5, 104.5)], bra=[(94, 86, 104), (102, 82.5, 107), (120, 81.5, 108), (140, 85, 109), (153, 92, 109)],
        mano=(93, 154, 116, 175), zapF=(103, 206, 133, 237), zapS=(78, 211, 121, 238), zapB=(101, 222, 131, 238)),
    'escomgirl': dict(ruta='PLAYER/escomgirlIso', eje=106, hombroS=.12, extra=dict(cola=('B', (56, 44, 104, 125), 24, 44), colaL=('S', (48, 45, 88, 126), 24, 44)), pun=(153, 154),
        cab=dict(F=(47, 104), S=(48.5, 102.5), B=(47, 104.5), cB=100, espejoB=1,
                 r=[(51, 100, 13, 98, 126, 14), (63, 100, 21, 89, 138, 21), (86, 100, 20, 92, 132.5, 21), (99, 100.5, 10, 104, 132, 12), (103, 100.5, 5.5, 116, 128, 8)]),
        torF=[(106, 99.5, 9), (112, 99.5, 21), (130, 99.5, 21), (155, 99.5, 20)], torB=[(95, 97, 12), (108, 97, 22), (130, 97, 24), (158, 97, 23)], espejoTorB=1,
        pieF=[(157, 99, 121), (175, 100, 122.5), (195, 101, 123.5), (209, 101.5, 124)], pieB=[(162, 97, 122), (180, 98, 123), (195, 99, 123), (209, 99.5, 123)],
        pieS=[(192, 90.8, 114.8), (198, 91, 114.5), (208, 91.5, 113.5)], bra=[(112, 90, 107), (118, 87.5, 109.5), (133, 87, 110), (150, 88, 109.5), (165, 92, 109.5)],
        mano=(92, 166, 111, 183), zapF=(102, 211, 128, 237), zapS=(90, 212, 129, 238), zapB=(99.5, 213, 125.5, 238)),
    'estudiante': dict(ruta='PLAYER/EstudianteIso', eje=105, pun=(138, 139),
        cab=dict(F=(26.7, 71.5), S=(32.5, 76), B=(30.5, 79), cB=97,
                 r=[(30.5, 96.5, 11, 99, 122, 11), (42, 96.5, 18.5, 91, 129.5, 19), (56.5, 97, 15.5, 92.5, 126.5, 17), (65.5, 97, 10.5, 102, 126, 11), (70.5, 97, 5, 114, 123, 7)]),
        torF=[(73.5, 96.5, 9), (82, 96.5, 23), (110, 96.5, 24.5), (139, 96.5, 24)], torB=[(69, 95.5, 13), (80, 95.5, 24), (110, 95.5, 25), (145, 95.5, 25)],
        pieF=[(143, 97, 121.5), (165, 98.5, 122.5), (190, 101, 123.5), (214, 103, 123)], pieB=[(149, 96, 121), (170, 98.5, 123.5), (200, 101.5, 124.5), (222, 104, 125.5)],
        pieS=[(188, 86.5, 110.0), (195, 86, 109.5), (216, 85, 105.5)], bra=[(86, 93, 112), (95, 89.5, 114), (115, 90, 116), (135, 93, 116.5), (147, 99.5, 116)],
        mano=(100, 148, 117, 167), zapF=(105, 216, 130.5, 237), zapS=(85, 218, 121, 238), zapB=(107, 224, 131, 238)),
    'profesor': dict(ruta='NPC/Iso/professor', eje=104, pun=(143, 148),
        cab=dict(F=(35.5, 90.5), S=(39, 92), B=(43, 95.7), cB=94,
                 r=[(40, 100, 13, 94, 121, 13), (54, 99.5, 23, 79.5, 129.5, 24), (70, 102, 18.5, 86.5, 128.5, 22), (83, 102, 12.5, 97, 127, 13), (89.5, 102, 6, 112, 124, 8)]),
        torF=[(91.5, 102, 8.5), (98, 102, 24), (120, 102, 26), (153, 102, 25.5)], torB=[(84, 94, 10), (94, 94, 24), (120, 94, 24.5), (157, 94, 24)],
        pieF=[(156, 103, 127.5), (175, 104.5, 129), (195, 106, 129.5), (217, 107.5, 130)], pieB=[(160, 93, 117), (175, 93.5, 117), (195, 94, 117), (219, 95, 117)],
        bra=[(97, 74, 94), (107, 71.5, 96), (125, 71.5, 95), (140, 72.5, 93.5), (150, 76, 93)],
        mano=(76, 155, 99, 170), zapF=(109, 219, 136.5, 237), zapS=(75.5, 220, 112, 238), zapB=(95.5, 222, 119, 236)),
    'alumno_rojo': dict(ruta='NPC/Iso/student_red_jacket', eje=104, pun=(137, 138),
        cab=dict(F=(24, 72.5), S=(38, 84), B=(35, 82), cB=98,
                 r=[(28.5, 96, 12, 98, 121, 12), (41, 95.5, 19.5, 88, 129.5, 20.5), (56, 96.7, 16, 89, 126, 18), (67.5, 96.7, 10, 102, 124.5, 11), (71.5, 96.7, 5, 113, 122, 7)]),
        torF=[(74.5, 96.5, 9), (82, 96.5, 23), (108, 96.5, 25), (136.5, 96.5, 24.5)], torB=[(74, 96, 13), (83, 96, 24), (110, 96, 25), (145, 96, 25)],
        pieF=[(140, 96, 122), (165, 97.8, 123.5), (190, 99.7, 123), (211, 101.5, 123.7)], pieB=[(149, 96.5, 122), (175, 98.5, 124.5), (200, 100, 125.5), (217, 101.5, 127)],
        pieS=[(187, 85.6, 111.1), (195, 85, 110), (216, 85, 109)], bra=[(92, 93, 110), (100, 90, 112.5), (120, 90.5, 116), (138, 92.5, 116), (152, 101, 116)],
        mano=(101, 153, 118, 170), zapF=(102, 213, 128, 237), zapS=(85, 219, 121, 238), zapB=(104.5, 222, 128, 237)),
    'alumna_verde': dict(ruta='NPC/Iso/student_woman', eje=106, pun=(142, 145),
        cab=dict(F=(32.5, 82.5), S=(41, 87), B=(42.5, 91), cB=97, melena=[(82, 27, 72, 104), (104, 22, 76, 98)],
                 r=[(36.5, 97.7, 12, 100, 122, 13), (50, 97.7, 20.5, 88.5, 131.5, 22), (65, 98.5, 19, 88, 128, 24), (77, 98.5, 10.5, 92, 127.5, 24), (81.5, 98, 5.5, 116, 125, 20)]),
        torF=[(84, 98, 8), (90, 98, 22), (115, 98, 24), (142, 98, 23.5)], torB=[(96, 97, 13), (102, 97, 24), (120, 97, 25), (150, 97, 24)],
        pieF=[(146, 98, 124), (165, 99.7, 125.3), (190, 102, 126.5), (214, 103.7, 126)], pieB=[(153, 96.5, 122), (175, 98.5, 122.7), (200, 100.5, 125.7), (217, 103, 125.7)],
        pieS=[(196, 84.7, 112.6), (200, 84.5, 112), (218, 84, 110)], bra=[(94, 99, 116), (102, 95.7, 118), (120, 97, 118), (138, 97, 118), (150, 103, 118)],
        mano=(104.5, 152, 120, 170), zapF=(106, 219, 130.5, 237), zapS=(84, 221, 118.7, 238), zapB=(102.5, 223, 126, 237)),
    'vendedor': dict(ruta='NPC/Iso/vendor', mangaCorta=1, eje=97, nivel=(.62, 123, 137, 133), fal=([(142, 98.5, 25), (179, 97.5, 29)], [(142, 97, 25), (180, 96.5, 30)]), pun=(146, 148),
        cab=dict(F=(27.5, 80.5), S=(36, 84.5), B=(41.7, 91.5), cB=96,
                 r=[(32, 96, 13, 89, 115, 13), (46, 95.7, 21.5, 77.5, 122, 21.5), (60, 97, 17.5, 80.5, 119.5, 20), (74.5, 97.3, 11, 92, 118, 12), (79.5, 97.5, 6, 107, 116, 8)]),
        torF=[(82, 98.5, 9), (87, 98.5, 20), (110, 98.5, 22), (142, 98.5, 25)], torB=[(84, 97, 10), (93, 97, 22), (110, 97, 23), (142, 97, 25)],
        pieF=[(182, 100, 124), (190, 100.7, 124.5), (205, 101.5, 125), (216, 103, 125.5)], pieB=[(184, 99, 123), (195, 99, 123.5), (208, 99, 124), (217, 99.7, 124.5)],
        pieS=[(190, 77.0, 104.6), (200, 77, 104), (216, 75.5, 102)], bra=[(94, 78, 97), (101, 74.5, 99.5), (120, 74, 102), (136, 74, 101.5), (152, 85, 100.5)],
        mano=(84.5, 151, 106, 172), zapF=(103, 219, 131.5, 238), zapS=(76, 221, 114, 238), zapB=(101, 223, 126, 238)),
    'atleta': dict(ruta='NPC/Iso/woman_athlete', eje=102, pun=(140, 143),
        cab=dict(F=(32.5, 84.5), S=(40.5, 89.5), B=(41, 90), cB=96,
                 r=[(37, 96, 13, 94, 120, 13), (52, 96, 22.5, 82, 130.5, 22.5), (65, 97.5, 18.5, 83, 126, 22), (78.5, 97.5, 10.5, 90, 125, 14), (83.5, 97.5, 5.5, 111, 121, 8)]),
        torF=[(86, 96.7, 9), (93, 96.7, 21), (115, 96.7, 23.5), (138, 96.7, 23.5)], torB=[(85, 96, 11), (94, 96, 23), (115, 96, 24), (142, 96, 23)],
        pieF=[(142, 97, 120), (170, 100, 121), (190, 101, 121.5), (211, 102, 121.5)], pieB=[(147, 96, 120), (170, 99.5, 120.3), (190, 100, 120.5), (212, 100.7, 120.5)],
        pieS=[(184, 87.6, 112.3), (195, 87, 111), (214, 85.5, 107.5)], bra=[(100, 95, 111), (106, 92.5, 113.5), (120, 92, 114.5), (140, 93.5, 113), (153, 98, 113)],
        mano=(98, 154, 117, 175), zapF=(102.5, 213, 124, 236), zapS=(84, 220, 120.7, 236), zapB=(99.5, 215, 123, 235)),
    'trenzas': dict(ruta='NPC/Iso/woman_braids', volteaB=1, eje=99, pun=(140, 149),
        cab=dict(F=(25.5, 79.5), S=(35, 83), B=(42.5, 91.5), cB=97,
                 r=[(29.5, 97, 13, 93, 119, 13), (45, 97, 22, 80, 127, 22), (60, 97, 19.5, 82.5, 122, 22.5), (72.5, 97, 11.5, 92, 121, 16), (78.5, 96.7, 5.5, 107, 117, 12)]),
        torF=[(80, 97, 8), (88, 97, 21), (110, 97, 23.5), (133, 97, 23)], torB=[(88, 97, 13), (96, 97, 23), (115, 97, 24), (145, 97, 24)],
        pieF=[(136, 96.5, 121), (160, 98, 122.5), (185, 100.7, 126.5), (212, 102, 127)], pieB=[(152, 98, 121), (175, 99.5, 121.7), (200, 100.7, 125.5), (215, 102, 126.5)],
        pieS=[(190, 81.4, 107.8), (200, 80.5, 106.5), (216, 78.5, 104)], bra=[(92, 86, 103), (100, 83, 105.7), (120, 84.5, 107), (135, 86, 107), (149, 92, 106)],
        mano=(92.5, 150, 110, 167), zapF=(106, 215, 131, 238), zapS=(80, 221, 114.5, 238), zapB=(104.5, 222, 127.5, 237)),
    'lentes': dict(ruta='NPC/Iso/woman_glasses', eje=105, hombroS=.10, pun=(147, 149),
        cab=dict(F=(35.5, 88), S=(35.5, 89.5), B=(41.7, 96.7), cB=96,
                 melena=[(78, 29, 73, 104), (91, 23, 81, 104)], r=[(39.5, 97, 13, 94, 120, 13), (53, 97, 22, 79, 129.5, 23), (68, 97, 25, 73.5, 127.5, 29), (81.5, 97.5, 14, 80, 127, 28), (87, 97.5, 6, 112, 124, 22)]),
        torF=[(89, 97, 9), (98, 97, 20), (120, 97, 23.5), (143, 97, 24)], torB=[(93, 96, 12), (100, 96, 22), (120, 96, 24), (150, 96, 24)],
        pieF=[(147, 97, 121), (170, 99.7, 121.5), (195, 100.7, 122), (215, 101.7, 123)], pieB=[(155, 96, 120), (175, 98, 121.7), (200, 99.5, 122), (217, 100.7, 122.7)],
        pieS=[(190, 87.8, 114.4), (200, 86.5, 113.5), (217, 85.5, 112)], bra=[(98, 95, 111), (106, 92, 113), (125, 92.5, 114.5), (140, 93.5, 114.5), (154, 98.5, 114)],
        mano=(100, 155, 117, 172), zapF=(103, 219, 125.5, 238), zapS=(86, 220, 120.7, 238), zapB=(102, 221, 127, 238)),
    'bata': dict(ruta='NPC/Iso/woman_lab', volteaB=1, eje=102, fal=([(146, 97.5, 26), (165, 97.5, 31), (178, 97.5, 31)], [(146, 96.5, 26), (165, 96.5, 30), (181, 96.5, 30)]), pun=(143, 151),
        cab=dict(F=(33.5, 86.5), S=(36.7, 86.7), B=(38.5, 89.5), cB=96,
                 melena=[(82, 29, 69, 98), (99, 21, 74, 92)], r=[(38, 98, 13, 93, 119, 13), (52, 98, 21.5, 82, 128, 23), (67, 98.7, 19.5, 82, 125.7, 25), (80, 98.7, 12, 90, 124.5, 25), (85.5, 98.5, 5.5, 111, 122, 20)]),
        torF=[(88, 98.5, 9), (96, 98.5, 20), (118, 98.5, 22.5), (145, 97.5, 25)], torB=[(96, 97, 11), (102, 97, 21), (118, 97, 23), (145, 97, 26)],
        pieF=[(183, 100.7, 123), (192, 101, 124), (203, 101, 123.5), (215, 101, 122.7)], pieB=[(187, 98.5, 122.5), (195, 99, 122.7), (205, 100, 122.7), (216, 101, 122.7)],
        pieS=[(193, 80.3, 105.5), (200, 80, 105.5), (216, 80, 105.5)], bra=[(97, 85, 102), (105, 82, 104.5), (122, 81, 101.5), (138, 81, 99.5), (153, 83, 99.5)],
        mano=(81, 155, 100, 173), zapF=(102, 218, 124.5, 237), zapS=(80.5, 221, 114.5, 237), zapB=(102, 222, 125, 237)),
    'profesora': dict(ruta='NPC/Iso/woman_professor', volteaB=1, eje=105, pun=(140, 143),
        cab=dict(F=(28.5, 83.5), S=(33.5, 87), B=(38.5, 91.5), cB=96,
                 melena=[(80, 32, 68, 100), (95, 22, 76, 100)], r=[(33, 98.5, 13, 94, 121, 13), (46, 97.5, 23, 80, 131.5, 24), (62, 98.7, 20, 78, 129.5, 28), (75.5, 99.5, 12.5, 84, 127.7, 28), (82.5, 99.5, 5.5, 113, 124, 22)]),
        torF=[(85, 99, 9), (92, 99, 21), (115, 99, 23), (145, 99, 24)], torB=[(93, 96, 11), (98, 96, 22), (115, 96, 23), (152, 96, 24)],
        pieF=[(149, 98.5, 123), (170, 100, 125), (190, 101.3, 125.5), (215, 102.3, 126)], pieB=[(156, 99, 121), (180, 100.7, 122.7), (200, 101, 124.5), (217, 102.3, 126.5)],
        pieS=[(188, 84.3, 112.5), (200, 83, 110.5), (218, 82.5, 108.5)], bra=[(97, 90, 106), (105, 87, 108), (125, 88, 109.5), (140, 90, 109.5), (154, 96, 110)],
        mano=(95, 156, 117.5, 175), zapF=(103.5, 219, 129.5, 237), zapS=(82, 221, 118, 238), zapB=(104.5, 221, 128, 235)),
    'evacuado': dict(ruta='NPC/Iso/evacuado_sheet.webp', eje=99, pun=(138, 157), cadera=21,
        cab=dict(retoque=[(70, 44.5, 3, 4, .74)], F=(23.5, 79.5), S=(33.5, 83), B=(41.7, 87.5), cB=96,
                 r=[(28, 96.5, 13, 89, 115, 13), (42, 96, 22, 78.5, 124, 21.5), (58, 97, 18.5, 82, 121, 20), (72, 97, 11.5, 90, 119.5, 12), (78, 96.7, 6, 107, 117, 8)]),
        torF=[(81.5, 96.5, 8), (88, 96.5, 23), (110, 96.5, 25), (138, 96.5, 24.5)], torB=[(81, 96.5, 13), (92, 96.5, 24), (115, 96.5, 24.5), (156, 96.5, 24)],
        pieF=[(142, 96, 122), (165, 98, 124), (190, 100, 124.5), (211, 100.7, 124.5)], pieB=[(160, 97, 121), (180, 99.5, 121.7), (200, 99.7, 122), (221, 100, 124)],
        pieS=[(191, 78.0, 106.3), (200, 77.3, 105.3), (218, 76.5, 104.5)], bra=[(92, 81, 98), (100, 78, 100), (120, 78, 102), (140, 80, 103), (156, 86, 102.5)],
        mano=(86, 156, 107.5, 175), zapF=(102, 214, 131, 238), zapS=(76, 221, 120.7, 239), zapB=(100.5, 225, 126, 240)),
    'paramedica': dict(ruta='NPC/Iso/paramedica_jefa_sheet.webp', colMano=(228, 228, 226), eje=99, nivel=(.72, 122, 139.4, 138.4), hombroS=.24, tapaT=[(0, 7, 10, 24), (56, 6, 68, 31)], extra=dict(chongo=('B', (83, 65, 112, 90), 20, 20)), pun=(137, 151),
        cab=dict(F=(26, 79.5), S=(36.7, 88), B=(42.5, 94.5), cB=98.7,
                 r=[(30.5, 100, 12.5, 91, 117, 12), (45, 99.7, 19.5, 79.5, 125.5, 20.5), (58, 100.7, 17, 83.5, 123, 20), (71.5, 100.7, 11.5, 94.5, 122, 14), (78, 100.7, 6, 109, 118, 10)]),
        torF=[(81, 100.7, 9), (88, 100, 21), (108, 100, 22.5), (135, 99.5, 24.5)], torB=[(89, 98.5, 12), (95, 98.5, 22), (115, 98, 23), (146, 97.5, 25)],
        pieF=[(138, 98, 126), (165, 99.7, 129), (190, 101.5, 127.7), (211, 101, 128.5)], pieB=[(149, 97.5, 125), (175, 99.5, 126), (200, 100, 126), (221, 100, 126.5)],
        pieS=[(186, 77.2, 107.6), (195, 76, 105.5), (216, 73.5, 103)], bra=[(95, 84, 100), (105, 82, 107), (125, 83.5, 107), (140, 85, 106), (152, 86.5, 106.5)],
        mano=(91, 153, 113, 177), zapF=(103, 215, 136.5, 239), zapS=(75, 219, 117.5, 239), zapB=(100, 224, 127.5, 240)),
    'paramedico': dict(ruta='NPC/Iso/paramedico_sheet.webp', barba=1, eje=105, colMano=(224, 228, 220), pun=(135, 143),
        cab=dict(F=(26.7, 80.5), S=(36, 84), B=(41.7, 89.7), cB=97.7,
                 r=[(31, 97, 12, 98, 122, 12), (43, 96.7, 19.5, 88.5, 129, 20), (60, 97.3, 18, 91, 127.7, 19), (72.5, 97.5, 12, 102, 126, 13), (79, 97.5, 6, 115, 124, 8)]),
        torF=[(81.5, 96.7, 9), (87, 96.7, 22), (108, 96.7, 24.5), (134, 96.7, 24.5)], torB=[(82, 97, 11), (88, 97, 23), (112, 97, 24), (141, 97, 25)],
        pieF=[(138, 96.7, 122), (165, 99, 125), (190, 101, 125), (211, 102, 125)], pieB=[(144, 97, 71), (165, 95.7, 68.5), (190, 93, 67.5), (217, 90.7, 66.5)],
        pieS=[(189, 84.6, 111.9), (197, 84, 110.5), (216, 82.5, 107.5)], bra=[(89, 90, 107), (100, 85.5, 111.5), (120, 87.5, 111.5), (138, 91, 111), (149, 96, 110.5)],
        mano=(95.7, 151, 115.7, 172), zapF=(104.5, 215, 131, 239), zapS=(83, 221, 122.5, 240), zapB=(64.5, 221, 89, 240)),
    'prankedy': dict(ruta='NPC/Iso/prankedy_sheet.webp', barba=1, eje=97, luz=1.22, pun=(146, 155),
        cab=dict(F=(43, 91.5), S=(47, 91), B=(55, 104), cB=96,
                 melena=[(92, 30, 60, 98), (109, 20, 66, 90)], r=[(46, 97.5, 13, 90, 118, 13), (58, 97.5, 20, 77, 127, 23), (71, 97.5, 20, 74, 126.5, 27), (84, 97.5, 15, 78, 129, 27), (91, 97.5, 6, 112, 124, 22)]),
        torF=[(93, 98.5, 8), (100, 98.5, 21), (120, 98.5, 24), (146, 98.5, 24)], torB=[(102, 96, 12), (107, 96, 23), (125, 96, 24), (153, 96, 24)],
        pieF=[(149, 98, 122.5), (170, 99.7, 123.5), (190, 101, 124.5), (212, 102.5, 124.5)], pieB=[(157, 97, 120), (180, 98, 120.3), (200, 98.5, 120.7), (221, 99, 121.5)],
        pieS=[(186, 73.2, 102.5), (200, 71.5, 99), (216, 70, 95.5)], bra=[(98, 72.5, 90), (106, 70.5, 92), (125, 70, 90.5), (145, 70.5, 92), (157, 75, 91)],
        mano=(75.5, 158, 97.7, 177), zapF=(103.5, 218, 132, 240), zapS=(69.5, 221, 108, 240), zapB=(101, 219, 127, 239)),
    'policia': dict(ruta='POLICE/Iso/police_officer', eje=100, luz=1.24, pun=(138, 139),
        cab=dict(F=(29, 79), S=(37.5, 86), B=(35, 83), cB=98,
                 r=[(32.5, 97, 12, 89, 114, 12), (44, 96.7, 17.5, 79.5, 119.5, 20), (60, 97, 17, 82.5, 120, 20), (71.5, 97, 11, 92, 119, 12), (78, 97, 5.5, 107, 117, 8)]),
        torF=[(80, 97, 8), (86, 97, 21), (110, 97, 24), (141, 97, 25.5)], torB=[(75, 97.5, 12), (86, 97.5, 23), (110, 97.5, 24), (149, 97.5, 26)],
        pieF=[(145, 97, 124), (165, 99.3, 125), (190, 101.3, 126.5), (211, 102.7, 127)], pieB=[(153, 98.5, 126), (175, 100.5, 126.5), (200, 103, 128.5), (215, 104.7, 129.5)],
        pieS=[(190, 78.0, 107.6), (198, 77.3, 106.5), (215, 75, 103)], bra=[(92, 86, 103), (100, 83, 105.5), (120, 82.5, 105.5), (140, 84.5, 105.5), (151, 88, 105)],
        mano=(91, 152, 111.5, 170), zapF=(106, 214, 131, 237), zapS=(75.5, 221, 114, 238), zapB=(108, 220, 132, 238)),
    'granadero': dict(ruta='POLICE/Iso/granadero_hombre_sheet.webp', eje=93, luz=1.16, ladoF=-1, nivel=(.22, 102, 108.5, 114), pun=(153, 162),
        cab=dict(F=(37.5, 86), S=(41.7, 90.5), B=(53.5, 102), cB=99.5,
                 r=[(42, 96, 12, 82, 108, 13), (55, 95.7, 21, 70, 119, 22), (68, 96, 20, 70, 118, 23), (77.5, 96, 12, 80, 116, 20), (85, 96, 6.5, 100, 113, 14)]),
        torF=[(87, 96, 11), (95, 96, 24), (118, 96, 26), (151, 96, 26)], espejoTorF=-1, torB=[(93, 98, 12), (100, 98, 24), (125, 98, 25.5), (160, 98, 25.5)],
        pieF=[(154, 96, 68), (170, 95.5, 67), (190, 92, 68), (216, 90.5, 67)], pieB=[(165, 98.5, 127), (180, 100, 127.5), (200, 101.5, 128), (216, 103, 128.5)],
        pieS=[(198, 70.0, 95.5), (203, 70, 95), (217, 71, 94)], bra=[(98, 70, 90), (106, 66, 94), (125, 66, 93), (145, 72, 92.5), (162, 75, 92.5)],
        mano=(74.5, 164, 92, 179), zapF=(64, 220, 89.5, 239), zapS=(70, 222, 110.7, 239), zapB=(107.5, 221, 131.5, 239)),
    'zombi': dict(ruta='ZOMBIE/Iso/zombie_08_vendedor', barba=1, mangaCorta=1, eje=103, nivel=(.55, 118, 136, 131), fal=([(139, 98.7, 25), (173, 98.7, 27)], [(142, 96.5, 26), (174, 96.5, 28)]), pun=(147, 148),
        cab=dict(F=(25.5, 84), S=(34, 87), B=(39, 86.5), cB=96,
                 r=[(30, 97.5, 13, 98, 125, 12.5), (43, 97.5, 21, 87.5, 131.5, 21), (60, 98.5, 18.5, 91, 128, 20), (75, 99.5, 12.5, 99.5, 127, 12), (82.5, 99.5, 7, 114, 125, 8)]),
        torF=[(85, 98.7, 9), (91, 98.7, 20), (110, 98.7, 23), (142, 98.7, 25)], torB=[(75, 96.5, 11), (86, 96.5, 23), (105, 96.5, 24), (142, 96.5, 26)],
        pieF=[(178, 99.5, 124.5), (190, 100.5, 125), (202, 101, 125), (212, 101.3, 125)], pieB=[(179, 98.7, 124), (190, 98.7, 124), (203, 99, 123.5), (216, 99.5, 123)],
        pieS=[(192, 74.9, 103.3), (200, 74, 103), (215, 73.5, 101)], bra=[(88, 74, 92), (96, 70, 94.5), (112, 67, 95.5), (135, 67, 95), (152, 77.5, 95.5)],
        mano=(80, 153, 100, 176), zapF=(103.5, 214, 128, 235), zapS=(74, 221, 112, 238), zapB=(101.5, 221, 126.5, 235)),
    'zombi_alumno': dict(ruta='ZOMBIE/Iso/zombie_01_chamarra_roja', barba=1, eje=103, pun=(136, 142),
        cab=dict(F=(25.5, 79), S=(36.7, 86), B=(40, 92), cB=95.7,
                 r=[(30, 95.5, 12, 99, 125, 12), (44, 95.3, 20, 88, 133, 21.5), (59, 97, 17, 90, 129.5, 20), (72, 97.3, 10.5, 102, 128, 12), (77.5, 97.3, 6, 116, 125.5, 8)]),
        torF=[(80, 97, 8), (87, 97, 21.5), (110, 97, 24.5), (137, 97, 24)], torB=[(81, 96, 13), (89, 96, 24), (110, 96, 25), (147, 96, 25)],
        pieF=[(141, 96, 121), (165, 97.5, 122.5), (190, 99.7, 122.7), (211, 101, 122.5)], pieB=[(153, 96.5, 122), (175, 98.5, 125), (195, 99.7, 126.5), (213, 101, 127)],
        pieS=[(186, 81.4, 108.3), (195, 80.5, 106.5), (215, 79.5, 103)], bra=[(89, 86, 104), (100, 83, 107.5), (120, 83.5, 107.5), (137, 88, 107), (149, 92, 107)],
        mano=(95.7, 148, 112.5, 170), zapF=(102.5, 212, 128.5, 235), zapS=(78, 221, 113, 237), zapB=(105, 219, 129, 236)),
    # El robot no tiene piernas: casco, torso, brazos y una base que flota sobre un halo.
    'robot': dict(ruta='PLAYER/robotIso', barba=1, eje=101, lineas=0.3, extra=dict(disco=('S', (72, 71, 101, 99), 16, 16)),
        tapaS=(110, 67, 150, 108),
        cab=dict(F=(36, 112), S=(39.5, 114.5), B=(36, 112), cB=96.5, ancho=[1] * 5, caraF=.82, mezclaF=(62, 74),
                 r=[(42, 97, 25, 73, 124, 24.5), (55, 96, 37, 56.5, 142, 37), (75, 95.7, 38, 59, 145.5, 36.5), (95, 95.8, 33.5, 71, 140, 29.5), (108, 95.5, 22, 92, 131, 21)]),
        torF=[(112, 95.5, 15), (121, 95.5, 25), (147, 95.5, 26), (180, 95.5, 27)], torB=[(104, 96.5, 15), (113, 96.5, 24), (141, 96.5, 26), (178, 96.5, 27)],
        braF=[(110, 124, 140), (120, 122.5, 144), (135, 124, 146), (150, 127, 148), (165, 129, 149)], braB=[(107, 121, 137), (117, 121, 141), (133, 122, 144), (148, 125, 147), (162, 125, 148)],
        bra=[(110, 63, 88), (120, 58.5, 93), (135, 58, 85), (150, 57.5, 80), (165, 59, 86)], mano=(60, 167, 88, 192),
        falS=[(174, 96, 33), (191, 95.7, 47.5), (212, 95.7, 22)], fal=([(172, 95.5, 32), (195, 95.5, 46.5), (211, 95.5, 24)], [(172, 96.5, 33), (193, 96.5, 47), (209, 96.5, 26)])),
}


# ── Limpieza del sprite ──────────────────────────────────────────────────────
def vista(ruta, s):
    """Recorta la pose quieta: s = frente, e = perfil derecho, n = espalda."""
    p = os.path.join(SPR, *ruta.split('/'))
    if ruta.endswith('.webp'):
        f = {'s': 0, 'e': 2, 'n': 4}[s]
        return Image.open(p).convert('RGBA').crop((0, f * 250, 194, f * 250 + 250))
    return Image.open(os.path.join(p, 'Idle', f'iso_{s}_i_1.webp')).convert('RGBA')


def _vecinos(a):
    """Los 9 vecinos (3x3) de cada pixel, repitiendo la orilla."""
    b = np.pad(a, [(1, 1), (1, 1)] + [(0, 0)] * (a.ndim - 2), mode='edge')
    h, w = a.shape[:2]
    return [b[1 + j:1 + j + h, 1 + i:1 + i + w] for j in (-1, 0, 1) for i in (-1, 0, 1)]


def maximo(a, n=1):
    for _ in range(n):
        a = np.max(_vecinos(a), axis=0)
    return a


def minimo(a, n=1):
    for _ in range(n):
        a = np.min(_vecinos(a), axis=0)
    return a


def suave(a, n=1):
    """Desenfoque barato: n promedios de 3x3."""
    for _ in range(n):
        a = np.mean(_vecinos(a), axis=0)
    return a


def brillo(rgb):
    return rgb @ np.array([0.30, 0.59, 0.11])


def rellenar(rgb, bueno, vueltas=26):
    """Extiende los colores buenos hacia los huecos (promedio de vecinos), para que nunca se vea fondo ni contorno."""
    rgb, bueno = rgb.copy(), bueno.astype(float)
    rgb[bueno < 0.5] = 0
    for _ in range(vueltas):
        if bueno.min() > 0.5:
            break
        s = np.sum(_vecinos(rgb * bueno[..., None]), axis=0)
        n = np.sum(_vecinos(bueno), axis=0)
        nuevos = (bueno < 0.5) & (n > 0)
        rgb[nuevos] = s[nuevos] / n[nuevos][:, None]
        bueno[nuevos] = 1
    return rgb


def limpiar(im, lineas=0.45, protege=None):
    """Quita el contorno negro de la silueta y ablanda las lineas negras interiores. `protege` = caja (la cara) que no se toca."""
    a = np.asarray(im).astype(float)
    rgb, dentro = a[..., :3], a[..., 3] > 170
    lum = brillo(rgb)
    d, e = np.zeros(lum.shape), dentro.copy()
    for i in range(1, 6):
        d[e] = i
        e = minimo(e.astype(float)) > 0.5
    claro = maximo(np.where(dentro, lum, 0), 3)
    malo = ~dentro | (d <= 1) | ((d <= 4) & (lum < 0.62 * claro))
    rgb = rellenar(rgb, ~malo)
    if lineas:
        lum = brillo(rgb) + 1
        cierre = minimo(maximo(lum, 2), 2)
        k = np.full(lum.shape, lineas)
        if protege:
            x0, y0, x1, y1 = [int(round(q)) for q in protege]
            k[y0:y1, x0:x1] = 0
        rgb = rgb * (1 + k * np.clip(cierre / lum - 1, 0, 1.6))[..., None]
    return np.clip(rgb, 0, 255)


def muestra(img, x, y):
    """Lectura bilineal en coordenadas de pixel (el centro del pixel 0 esta en 0.5)."""
    h, w = img.shape[:2]
    x, y = np.clip(np.asarray(x, float) - 0.5, 0, w - 1.001), np.clip(np.asarray(y, float) - 0.5, 0, h - 1.001)
    x, y = np.broadcast_arrays(x, y)
    i, j = x.astype(int), y.astype(int)
    fx, fy = (x - i)[..., None], (y - j)[..., None]
    return (img[j, i] * (1 - fx) + img[j, i + 1] * fx) * (1 - fy) + (img[j + 1, i] * (1 - fx) + img[j + 1, i + 1] * fx) * fy


def paso(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def interp(filas, y, k):
    """Valor k de una lista de filas (y, ...) a la altura y."""
    return np.interp(y, [f[0] for f in filas], [f[k] for f in filas])


# ── Secciones (iguales a las de personajes.mjs) ──────────────────────────────
# Angulo 0 = frente (+z) y crece hacia la izquierda del personaje (+x): de afuera se lee de izquierda a derecha.
SEC_CABEZA = [(-157.5, -.46, -.97), (-112.5, -.95, -.42), (-67.5, -.95, .42), (-22.5, -.46, .97), (22.5, .46, .97),
              (67.5, .95, .42), (112.5, .95, -.42), (157.5, .46, -.97), (202.5, -.46, -.97)]
COL_CABEZA = [18, 20, 18, 26, 18, 20, 18, 26]
SEC_CUERPO = [(-90, -1, 0), (-35, -.6, 1), (35, .6, 1), (90, 1, 0), (145, .6, -1), (215, -.6, -1), (270, -1, 0)]
COL_TORSO = [13, 32, 13, 13, 32, 13]
COL_PIERNA = [7, 12, 9, 9, 12, 7]
COL_BRAZO = [5, 9, 8, 8, 9, 5]
COL_BASE = [14, 14, 14, 18, 14, 14, 14, 18]   # base del robot, con la seccion de la cabeza
# Todos los parches miden multiplos de 4 y se acomodan en multiplos de 4: el juego usa mipmaps y asi los dos primeros
# niveles nunca mezclan un parche con su vecino. Las uvs van metidas medio texel (0 y 1 = centro del texel de la orilla).
ALTO = dict(cabeza=60, torso=68, pierna=72, brazo=60)
VT = [0, 0.27, 0.56, 1]                  # fraccion de la tira del torso donde cae cada anillo (cuello, hombro, pecho, borde)
ALZA = {0: 0.046, 1: 0.036, -1: 0.068}   # metros que sube el anillo de los hombros: puntas, frente y espalda (el trapecio)
T_CABEZA = [.07, .28, .55, .83, 1.0]     # alturas de los anillos en una cabeza mas realista que la del sprite
MEZCLA_T = 0.6
MEL = [(.90, 0, 0, 8), (.74, 6, 1, 10)]   # la melena se mete hacia el cuello y termina en pico: en el sprite acaba cortada a tijera
ANCHO_CARA = [1, 1, 1, 1.15, 1.35]       # la quijada y la barbilla se ensanchan: en el sprite la camara las ve desde arriba
RHO_TORSO = [[.40] * 6, [1] * 6, [1] * 6, [1] * 6]


def columnas(sec, anchos):
    """(sx, sz, angulo) en el centro de cada columna de texels de la tira."""
    u = acumula(anchos)
    x = np.arange(sum(anchos)) / (sum(anchos) - 1)
    return [np.interp(x, u, [q[k] for q in sec]) for k in (1, 2, 0)]


def trapecios(cols, rho):
    """[izquierda, derecha] en u de cada faceta en cada anillo: el pedazo de textura es un trapecio centrado con el mismo
    estrechamiento que la malla, asi los texels salen parejos y no se ven dientes de sierra. rho[j][k] = ancho relativo."""
    u = acumula(cols)
    return [[((u[k] + u[k + 1]) / 2 - (u[k + 1] - u[k]) / 2 * r[k], (u[k] + u[k + 1]) / 2 + (u[k + 1] - u[k]) / 2 * r[k]) for k in range(len(cols))] for r in rho]


def hornear(w, h, us, vs, datos, e=1):
    """Hornea una tira triangulo por triangulo (la misma diagonal que usa la malla: abajo-izquierda a arriba-derecha),
    asi la proyeccion queda exacta. us[j][k] = (u izquierda, u derecha) de la faceta k en el anillo j; vs[j][k] = v de cada
    vertice; datos[j][k] = vector de valores a interpolar (posiciones en cada vista, angulo). e = muestras por texel."""
    n = len(datos[0][0])
    out, hecho = np.zeros((h * e, w * e, n)), np.zeros((h * e, w * e), bool)
    X, Y = np.meshgrid(np.arange(w * e) + 0.5, np.arange(h * e) + 0.5)
    for j in range(len(vs) - 1):
        for k in range(len(us[0])):
            q = [(j + 1, k, 0), (j + 1, k + 1, 1), (j, k + 1, 1), (j, k, 0)]
            for t in ((0, 1, 2), (0, 2, 3)):
                (ax, ay), (bx, by), (cx, cy) = [(e * (.5 + us[q[i][0]][k][q[i][2]] * (w - 1)), e * (.5 + vs[q[i][0]][q[i][1]] * (h - 1))) for i in t]
                d = [np.array(datos[q[i][0]][q[i][1]], float) for i in t]
                det = (bx - ax) * (cy - ay) - (cx - ax) * (by - ay)
                if abs(det) < 1e-9:
                    continue
                c = (slice(max(0, int(min(ay, by, cy))), int(max(ay, by, cy)) + 1), slice(max(0, int(min(ax, bx, cx))), int(max(ax, bx, cx)) + 1))
                l1 = ((X[c] - ax) * (cy - ay) - (cx - ax) * (Y[c] - ay)) / det
                l2 = ((bx - ax) * (Y[c] - ay) - (X[c] - ax) * (by - ay)) / det
                l0 = 1 - l1 - l2
                m = (l0 > -1e-6) & (l1 > -1e-6) & (l2 > -1e-6) & ~hecho[c]
                out[c][m] = l0[m][:, None] * d[0] + l1[m][:, None] * d[1] + l2[m][:, None] * d[2]
                hecho[c] |= m
    return out, hecho


def acumula(cols):
    return np.concatenate([[0], np.cumsum(cols)]) / sum(cols)


def alturas(c):
    """Altura (0 coronilla, 1 barbilla) de cada anillo de la cabeza en el modelo: entre la del sprite y la de una cabeza realista."""
    f0, f1 = c['F']
    return [(1 - MEZCLA_T) * (r[0] - f0) / (f1 - f0) + MEZCLA_T * T for r, T in zip(c['r'], T_CABEZA)]


def verticesCabeza(c, eje):
    """Los 5 anillos x 9 puntos de la cabeza. Por vertice: posicion (px respecto al eje del cuello y a la coronilla) y de donde
    se lee en cada vista. La quijada cierra atras en un punto, salvo que haya melena: entonces baja hasta los hombros."""
    r, tm = c['r'], alturas(c)
    (f0, f1), (s0, s1), (b0, b1) = c['F'], c['S'], c['B']
    alto = f1 - f0
    P, D = [], []
    for j, (q, t) in enumerate(zip(r, tm)):
        t0 = (q[0] - f0) / alto
        yS, yB = s0 + t0 * (s1 - s0), b0 + t0 * (b1 - b0)
        zm, zh = (q[3] + q[4]) / 2, (q[4] - q[3]) / 2
        fp, fd = [], []
        for k, (a, sx, sz) in enumerate(SEC_CABEZA):
            hB = q[5] * (abs(sx) if c.get('espejoB') else -sx)
            p = [sx * q[2] * c.get('ancho', ANCHO_CARA)[j], t * alto, zm + sz * zh - eje]
            d = [q[1] + sx * q[2] * c.get('caraF', 1), q[0], zm + sz * zh, yS, c['cB'] + hB, yB, a, zm + .60 * zh]
            if sz < 0 and j >= 3:
                if 'melena' in c:
                    y, h, x0, x1 = c['melena'][j - 3]
                    tb, x = (y - b0) / (b1 - b0), x0 if sz < -.9 else x0 + .42 * (x1 - x0)
                    kh, pico, lado, mete = c.get('mel', MEL)[j - 3]          # forma del mechon: ancho, baja atras, baja a los lados, hacia adelante
                    p = [sx * h * kh, tb * alto + (pico if sz < -.9 else lado), x + mete - eje]
                    d[2:6] = [x, s0 + tb * (s1 - s0), c['cB'] - sx * h, y]
                elif j == 4:
                    p = [0, t * alto, q[3] - eje]
                else:
                    p[0] *= c.get('nuca', 1.24)            # nuca ancha: si no, de espaldas la cabeza se ve como un globo amarrado
            fp.append(p)
            fd.append(d + [p[0] / alto * 60, p[1] / alto * 60])          # de frente en la malla, en sesentavos de cabeza
        P.append(fp)
        D.append(fd)
    return P, D


def anchosFaceta(P):
    """Ancho relativo de cada faceta en cada anillo (para los trapecios)."""
    a = np.array([[max(1.0, float(np.linalg.norm(np.subtract(f[k + 1], f[k])))) for k in range(len(f) - 1)] for f in P])
    return a / a.max(axis=0)


def nitido(T, n=2, k=.55):
    """Nitidez de la cara: de lejos los ojos y las cejas deben leerse."""
    return np.clip(T + (T - suave(T, n)) * k, 0, 255)


def grado(ang):
    return np.abs(np.where(ang > 180, ang - 360, ang))


def coronilla(tira, rho, n=24):
    """Pelo visto desde arriba: la orilla continua la primera fila de la tira y hacia el centro sigue el mismo pelo.
    rho = ancho relativo de cada faceta en el primer anillo."""
    g = np.arange(n) / (n - 1) * 2 - 1
    x, z = np.meshgrid(g, g)                             # x hacia la izquierda del personaje, z hacia el frente
    r = np.hypot(x, z) / .92
    ang = np.degrees(np.arctan2(x, z))
    u, a0 = acumula(COL_CABEZA), np.array([q[0] for q in SEC_CABEZA])
    t = np.interp(np.where(ang < a0[0], ang + 360, ang), a0, u)
    medio = (u[:-1] + u[1:]) / 2
    k = np.argmin(np.abs(t[..., None] - medio), axis=-1)  # se lee cerca del centro de cada faceta: ahi siempre hay pelo
    t = medio[k] + (t - medio[k]) * np.asarray(rho)[k]
    borde = muestra(tira, t * tira.shape[1], 1.5 + np.clip(1 - r, 0, 1) * 9)
    media = tira[2:9].reshape(-1, 3).mean(0)
    w = paso(r, .05, .75)[..., None]
    return borde * w + (media * .5 + borde * .5) * (1 - w)


CARA = (-24, 6, 24, 62)                  # u0, v0, u1, v1 del lienzo del rostro: sesentavos de cabeza, v = desde la coronilla
CARA_E = 4                               # pixeles del lienzo por unidad


def frenteAmpliado(img, c):
    """La vista de frente del sprite, ampliada y llevada a las medidas de la cabeza de la malla: ahi se pinta el rostro."""
    u0, v0, u1, v1 = CARA
    r, tm, an = c['r'], np.array(alturas(c)) * 60, c.get('ancho', ANCHO_CARA)
    alto = c['F'][1] - c['F'][0]
    u = u0 + (np.arange((u1 - u0) * CARA_E) + .5) / CARA_E
    v = (v0 + (np.arange((v1 - v0) * CARA_E) + .5) / CARA_E)[:, None]
    ley = lambda f: np.interp(v, tm, f) + np.where(v > tm[-1], (v - tm[-1]) * (f[-1] - f[-2]) / (tm[-1] - tm[-2]), 0)
    y = ley([q[0] for q in r])
    x = ley([q[1] for q in r]) + u * alto / 60 / np.interp(v, tm, an)
    x0, y0 = int(r[2][1]) - 40, max(0, int(c['F'][0]) - 4)
    pedazo = np.clip(img[y0:y0 + 80, x0:x0 + 80], 0, 255)
    k = 4
    g = np.dstack([np.asarray(Image.fromarray(pedazo[..., i].astype(np.float32), 'F').resize((pedazo.shape[1] * k, pedazo.shape[0] * k), Image.BICUBIC)) for i in range(3)])
    return np.clip(muestra(g, (x - x0) * k, (y - y0) * k), 0, 255)


class Fuente:
    """Un sprite de POW con sus tres vistas limpias y sus marcas."""

    def __init__(self, nombre):
        self.nombre = nombre
        m = self.m = MARCAS[nombre]
        c = m['cab']
        r = c['r']
        cara = (r[2][1] - 15, r[1][0] + 6, r[2][1] + 15, c['F'][1] + 1)
        l = m.get('lineas', 0.45)
        self.crudoF = vista(m['ruta'], 's')
        self.F = limpiar(self.crudoF, l, cara)
        self.crudoB = vista(m['ruta'], 'n')
        self.S = limpiar(vista(m['ruta'], 'e'), l)
        self.B = limpiar(self.crudoB, l)
        if 'luz' in m:                                     # ropa casi negra: se aclaran las sombras para que se lean los pliegues
            for v in 'FSB':
                im = getattr(self, v)
                setattr(self, v, im * (1 + (m['luz'] - 1) * (1 - paso(brillo(im), 90, 170)))[..., None])
        if 'tapaS' in m:                                   # borra una zona del perfil y la rellena con lo de alrededor
            x0, y0, x1, y1 = m['tapaS']
            b = np.ones(self.S.shape[:2], bool)
            b[y0:y1, x0:x1] = False
            self.S = suave(rellenar(self.S, b, 60), 1)

    def cabeza(self):
        c = self.m['cab']
        w, h = sum(COL_CABEZA), ALTO['cabeza']
        tm = alturas(c)
        P, D = verticesCabeza(c, self.m['eje'])
        vs = [[(t - tm[0]) / (tm[4] - tm[0])] * len(SEC_CABEZA) for t in tm]
        d, bien = hornear(w, h, trapecios(COL_CABEZA, anchosFaceta(P)), vs, D)
        a = grado(d[..., 6])
        # bajo los ojos el perfil entra antes: la mejilla de frente trae la linea negra de la quijada
        v = np.arange(h)[:, None] / (h - 1) * (tm[4] - tm[0]) + tm[0]
        baja = paso(v, tm[2] + .03, tm[2] + .12)
        xS = d[..., 2]
        F, S = muestra(self.F, d[..., 0], d[..., 1]), muestra(self.S, xS - (xS - np.minimum(xS, d[..., 7])) * baja, d[..., 3])
        zona = (a > 26) & (a < 50) & (v > tm[2] + .06) & (v < tm[3]) & bien
        piel_ = lambda I: (I[..., 0] - I[..., 2] > 30) & (brillo(I) > 105)
        pF, pS = F[zona & piel_(F)], S[zona & piel_(S)]
        g = np.clip(np.median(pF, 0) / np.maximum(np.median(pS, 0), 1), .72, 1.4) if min(len(pF), len(pS)) > 25 else 1
        esPiel = paso(S[..., 0] - S[..., 2], 28, 48) * paso(brillo(S), 84, 108)
        S = S * (1 + (esPiel * (1 - paso(a, 84, 118)))[..., None] * (g - 1) * .95)
        B = muestra(self.B, d[..., 4], d[..., 5])
        f0, f1 = c.get('mezclaF', (44, 62))                # hasta que angulo manda la vista de frente
        wF, wB = 1 - paso(a + 15 * baja * ('mezclaF' not in c), f0, f1), paso(a, 114, 134)
        T = F * wF[..., None] + S * (1 - wF - wB)[..., None] + B * wB[..., None]
        if not self.m.get('barba'):
            lum = brillo(T)
            bien &= ~((v > tm[4] - .10) & (a < 64) & (lum < .72 * maximo(lum, 4)))
        T = rellenar(np.clip(T, 0, 255), bien)
        q = (paso(v, tm[2] + .06, tm[2] + .13) * paso(a, 60, 70) * (1 - paso(a, 100, 114)))[..., None]
        T = T * (1 - q) + suave(T, 2) * q                    # esa faceta se estira mucho: con detalle fino salen dientes de sierra
        for x, y, rx, ry, k in c.get('retoque', ()):
            X, Y = np.meshgrid(np.arange(w) + .5, np.arange(h) + .5)
            T = T * (1 + (k - 1) * np.exp(-((X - x) / rx) ** 2 - ((Y - y) / ry) ** 2))[..., None]
        return np.clip(T, 0, 255)

    def rostro(self, o):
        """Lienzo del rostro pintado y su mascara. o = una entrada de ROSTROS."""
        L = Rostro(frenteAmpliado(self.F, self.m['cab']))
        U, V = L.U, L.V
        if 'fleco' not in o:                                # el rostro del sprite ya se lee bien: solo se calca ampliado
            if 'extra' in o:
                o['extra'](L, None)
            L.im = nitido(L.im, 5, .5)
            return L.im, np.ones(L.im.shape[:2]) * paso(V, 14, 17)
        tono, fl = np.asarray(o['piel'], float), o['fleco']
        orilla = np.interp(U, [p[0] for p in fl], [p[1] for p in fl])
        # peinado: arriba de la orilla solo queda pelo; lo que el sprite traiga de piel o de cejas se rellena con pelo de al lado
        lum = brillo(L.im)
        dudoso = (V < orilla) & (V > orilla - o.get('limpia', 9)) & (lum > o.get('umbral', 96))
        L.im = rellenar(L.im, ~(maximo(dudoso.astype(float), 2) > 0) & (V < orilla), 60)
        if 'arriba' in o:                                   # pelo nuevo donde el sprite trae otra cosa (el ala del sombrero)
            L.pon((V < orilla) * 1.0, np.asarray(o['arriba'], float) * (1 + .35 * ruido(L.h, L.w, 11, 17, 1.6) + .15 * ruido(L.h, L.w, 5, 18))[..., None])
        if 'pelo' in o:
            L.im = recolor(L.im, np.ones(lum.shape), o['pelo'], o.get('fuerzaPelo', 1.0), 20, o.get('limPelo', (.6, 1.45)))
        # piel lisa con sombras suaves
        (x0, _), (x1, _) = fl[0], fl[-1]
        cara = L.mPoli(list(fl) + [(x1, 41), (24, 45), (24, 62), (-24, 62), (-24, 45), (x0, 41)])
        k = (1 - .13 * paso(np.abs(U), 9, 19)) * (1 - .10 * paso(V, 53, 61)) * (1 + .05 * L.mSuave(0, 43, 9, 9))
        sombra = 1 - o.get('sombra', .30) * (1 - paso(V - orilla, 0, 3.6))
        L.pon(cara, tono * (k * sombra)[..., None] ** np.array([.92, 1.0, 1.06]))
        antes = L.im.copy()
        for s in (-1, 1):
            L.por(L.mSuave(s * 9.5, 45.5, 4.2, 3.2), o.get('rubor', (1.03, .95, .93)))
        if o.get('barba'):                                  # sombra de barba rasurada
            L.por(paso(V, 46.5, 50) * (1 - .55 * L.mSuave(0, 52.3, 5.5, 1.8)) * o['barba'], (.78, .79, .84))
        if 'nariz' in o or 'boca' in o:
            pintarNariz(L, tono, *o.get('nariz', ()))
        if 'boca' in o:
            pintarBoca(L, tono, **o['boca'])
        if 'antes' in o:
            o['antes'](L, tono)
        pintarOjos(L, tono, o)
        L.im = antes * (1 - cara[..., None]) + L.im * cara[..., None]        # nada se pinta encima del pelo
        L.linea(list(fl)[1:-1], o.get('filo', .9), o.get('negroPelo', (30, 24, 26)), .85)
        if 'extra' in o:
            o['extra'](L, tono)
        banda = np.clip((V - (orilla - o.get('banda', 7))) / 3, 0, 1)
        return L.im, np.maximum(cara, banda * (np.abs(U) < 17))

    def conRostro(self, T, o):
        """Pone el rostro pintado en la tira T de la cabeza."""
        c, e, (h, w) = self.m['cab'], 3, T.shape[:2]
        tm = alturas(c)
        P, D = verticesCabeza(c, self.m['eje'])
        vs, tr = [[(t - tm[0]) / (tm[4] - tm[0])] * len(SEC_CABEZA) for t in tm], trapecios(COL_CABEZA, anchosFaceta(P))
        d, bien = hornear(w, h, tr, vs, D, e)
        im, masc = self.rostro(o)
        x, y = (d[..., 8] - CARA[0]) * CARA_E, (d[..., 9] - CARA[1]) * CARA_E
        baja = 0 if 'fleco' in o else 15 * paso(d[..., 9], 37, 42)          # calcado: la quijada del sprite trae contorno negro
        m = muestra(masc[..., None], x, y)[..., 0] * (1 - paso(grado(d[..., 6]) + baja, *o.get('hasta', (46, 64)))) * bien * (np.abs(d[..., 8]) < 23)
        junta = lambda a: a.reshape(h, e, w, e, -1).mean((1, 3))
        a = junta(m[..., None])
        col = junta(muestra(im, x, y) * m[..., None]) / np.maximum(a, 1e-4)
        hay = junta(bien.astype(float)[..., None])
        lleno = np.clip(a / np.maximum(hay, 1e-4), 0, 1)
        T = T * (1 - lleno) + col * lleno
        if 'fleco' in o:                                    # debajo de la oreja el perfil trae la quijada y el cuello muy rojos
            d1, _ = hornear(w, h, tr, vs, D)
            an, v = grado(d1[..., 6]), np.arange(h)[:, None]
            q = paso(v, 43, 48) * paso(an, 56, 66) * (1 - paso(an, 112, 124)) * paso(T[..., 0] - T[..., 2], 20, 40) * paso(brillo(T), 60, 84)
            T = T * (1 - q[..., None]) + np.asarray(o['piel'], float) * (.90 - .12 * paso(v, 48, 59))[..., None] * q[..., None]
        return rellenar(np.clip(T, 0, 255), hay[..., 0] > .2)

    def torso(self):
        m = self.m
        w, h = sum(COL_TORSO), ALTO['torso']
        eF, eB = m.get('espejoTorF', 0), m.get('espejoTorB', 0)
        sB = 1 if 'volteaB' in m else -1               # hay sprites con la correa al reves de espaldas: se reflejan
        alto = m['torF'][3][0] - m['torF'][0][0]
        datos, vs = [], []
        for j in range(4):
            fila, fv = [], []
            (yf, cf, hf), (yb, cb, hb) = m['torF'][j], m['torB'][j]
            for a, sx, sz in SEC_CUERPO:
                dy = -ALZA[sz] / 0.55 * alto if j == 1 else 0      # en pixeles del sprite
                fila.append((cf, sx * hf * .96, yf + dy, cb, sB * sx * hb * .96, yb + dy, a))
                fv.append(VT[j] + dy / alto)
            datos.append(fila)
            vs.append(fv)
        d, bien = hornear(w, h, trapecios(COL_TORSO, RHO_TORSO), vs, datos)
        lado = lambda x, e: np.abs(x) * e if e else x                     # e = 1 o -1: las dos mitades salen de ese lado de la imagen
        F, B = muestra(self.F, d[..., 0] + lado(d[..., 1], eF), d[..., 2]), muestra(self.B, d[..., 3] + lado(d[..., 4], eB), d[..., 5])
        k = paso(grado(d[..., 6]), 72, 108)[..., None]
        for x0, y0, x1, y1 in m.get('tapaT', ()):                          # manchas de la axila o del brazo
            bien[y0:y1, x0:x1] = False
        T = F * (1 - k) + B * k
        # de espaldas la cabeza del sprite tapa el cuello de la ropa: ese pelo se cambia por la tela de abajo
        z = T[6:19, 72:102].reshape(-1, 3)
        lum = brillo(T)
        ref = np.percentile(brillo(z), 80)
        malo = np.zeros((h, w), bool)
        malo[:20, 66:108] = lum[:20, 66:108] < .60 * ref
        bien &= ~(maximo(malo.astype(float)) > 0)
        return rellenar(T, bien)

    def _miembro(self, cols, alto, filasF, filasB, S=None, orilla=1.6):
        """Tira de un brazo o pierna: frente y espalda de sus vistas y, por fuera, el perfil (S = funcion (v, sz) -> color)."""
        sx, sz, ang = columnas(SEC_CUERPO, cols)
        v = np.arange(alto) / (alto - 1)
        def lee(img, filas):
            y = self._altura(v, filas, 1 if img is self.F else 3) if alto == ALTO['brazo'] else filas[0][0] + v * (filas[-1][0] - filas[0][0])
            a, b = interp(filas, y, 1)[:, None], interp(filas, y, 2)[:, None]
            s = np.sign(b - a)
            a, b = a + s * orilla, b - s * orilla
            return muestra(img, (a + b) / 2 + sx * (b - a) / 2, y[:, None])
        k = paso(grado(ang), 72, 108)[None, :, None]
        T = lee(self.F, filasF) * (1 - k) + lee(self.B, filasB) * k
        if S is not None:
            w = (paso(ang, 38, 66) * (1 - paso(ang, 114, 142)))[None, :, None]
            T = T * (1 - w) + S(v, sz) * w
        return T

    def _altura(self, v, filas, k):
        """v de la tira del brazo -> y en la vista k (1 frente, 2 perfil, 3 espalda). `nivel` empata un punio o una franja que cada
        vista trae a distinta altura."""
        n = self.m.get('nivel')
        return np.interp(v, [0, n[0], 1], [filas[0][0], n[k], filas[-1][0]]) if n else filas[0][0] + v * (filas[-1][0] - filas[0][0])

    def pierna(self):
        m = self.m
        S = None
        if 'pieS' in m:
            # costado exterior: del perfil, solo por debajo de la mano; arriba se repite reflejado
            f, y0, y1 = m['pieS'], m['pieF'][0][0], m['pieF'][-1][0]
            def S(v, sz):
                y = f[-1][0] - (1 - v) * (y1 - y0)
                y = np.minimum(np.where(y < f[0][0], 2 * f[0][0] - y, y), f[-1][0])
                a, b = interp(f, y, 1)[:, None] + 1.6, interp(f, y, 2)[:, None] - 1.6
                return muestra(self.S, (a + b) / 2 + sz * (b - a) / 2, y[:, None])
        T = self._miembro(COL_PIERNA, ALTO['pierna'], m['pieF'], m['pieB'], S)
        if 'cadera' in m:
            n, x0, x1 = m['cadera'], 20, 36
            t = ((np.arange(x0, x1) - x0 + .5) / (x1 - x0))[None, :, None]
            liso = suave(T[:n + 3, x0 - 2:x0].mean(1, keepdims=True) * (1 - t) + T[:n + 3, x1:x1 + 2].mean(1, keepdims=True) * t, 1) * (1 + .05 * ruido(n + 3, x1 - x0, 3, 5))[..., None]
            q = (1 - paso(np.arange(n + 3), n - 2, n + 2))[:, None, None]
            T[:n + 3, x0:x1] = T[:n + 3, x0:x1] * (1 - q) + liso * q
        return T

    def _orillaBrazo(self, crudo, tor, y1, signo):
        """Filas del brazo en F o B: de la linea del torso a la silueta (signo = lado de la imagen)."""
        a = np.asarray(crudo)[..., 3] > 170
        filas, y0 = [], tor[1][0] + 3
        for y in np.linspace(y0, y1, 7):
            c, h = interp(tor, y, 1), interp(tor, y, 2)
            dentro = c + signo * (h + 2.5)
            f = a[int(round(y))]
            x = int(round(dentro))
            while 0 < x < f.size - 1 and f[x + signo]:
                x += signo
            filas.append([y, dentro, x + 0.5 - signo * 0.5])
        # silueta suavizada para que la tira no tiemble
        x = np.array([f[2] for f in filas])
        x[1:-1] = (x[:-2] + 2 * x[1:-1] + x[2:]) / 4
        return [(f[0], f[1], q) for f, q in zip(filas, x)]

    def brazo(self):
        m = self.m
        f = m['bra']
        sF, sB = m.get('ladoF', 1), m.get('ladoB', 1)
        F = m.get('braF') or self._orillaBrazo(self.crudoF, m['torF'], m['pun'][0], sF)
        B = m.get('braB') or self._orillaBrazo(self.crudoB, m['torB'], m['pun'][1], sB)
        def S(v, sz):
            y = self._altura(np.maximum(v, m.get('hombroS', 0)), f, 2)
            a, b = interp(f, y, 1)[:, None] + 1.8, interp(f, y, 2)[:, None] - 1.8
            return muestra(self.S, (a + b) / 2 + sz * (b - a) / 2, y[:, None])
        return self._miembro(COL_BRAZO, ALTO['brazo'], F, B, S, 2.6)

    def caja(self, vista_, c, w, h, orilla=1.5):
        img = {'F': self.F, 'S': self.S, 'B': self.B}[vista_]
        x = c[0] + orilla + np.arange(w) / (w - 1) * (c[2] - c[0] - 2 * orilla)
        y = c[1] + orilla + np.arange(h) / (h - 1) * (c[3] - c[1] - 2 * orilla)
        return muestra(img, x, y[:, None])

    def falda(self, col=COL_TORSO, alto=40, sec=SEC_CUERPO):
        """Falda, bata o mandil: tira como la del torso, de la cintura al borde. De lejos el centro lleva la abertura."""
        fF, fB = self.m['fal']
        sx, _, ang = columnas(sec, col)
        v = np.arange(alto) / (alto - 1)
        def lee(img, f, signo):
            y = f[0][0] + v * (f[-1][0] - 1.5 - f[0][0])
            return muestra(img, interp(f, y, 1)[:, None] + signo * sx * interp(f, y, 2)[:, None] * .95, y[:, None])
        k = paso(grado(ang), 78, 102)[None, :, None]
        T = lee(self.F, fF, 1) * (1 - k) + lee(self.B, fB, 1 if 'volteaB' in self.m else -1) * k
        if 'falS' in self.m:
            fS = self.m['falS']
            y = fS[0][0] + v * (fS[-1][0] - 1.5 - fS[0][0])
            S = muestra(self.S, interp(fS, y, 1)[:, None] + np.maximum(np.abs(np.cos(np.radians(ang))), .12) * interp(fS, y, 2)[:, None] * .95, y[:, None])
            w = (paso(grado(ang), 40, 58) * (1 - paso(grado(ang), 122, 140)))[None, :, None]
            T = T * (1 - w) + S * w
        return T

    def tonoMano(self, cab):
        """La mano lleva el tono del antebrazo si la manga es corta y, si no, el de la cara (la del sprite sale deslavada)."""
        m, o = self.m, ROSTROS.get(self.nombre, {})
        if 'colMano' in m:
            return m['colMano']
        if m.get('mangaCorta'):
            return np.median(self.brazo()[46:, 6:38].reshape(-1, 3), axis=0)
        return np.asarray(o['piel'], float) * .97 if 'piel' in o else np.median(np.concatenate([cab[38:47, 52:62], cab[38:47, 76:86]]).reshape(-1, 3), axis=0)

    def partes(self):
        m = self.m
        lisa = self.cabeza()
        cab = nitido(lisa)
        if self.nombre in ROSTROS:
            cab = self.conRostro(cab, ROSTROS[self.nombre])
        p = dict(cabeza=cab, lisa=lisa, torso=self.torso(), brazo=self.brazo(), coronilla=coronilla(cab, anchosFaceta(verticesCabeza(m['cab'], m['eje'])[0])[0]),
                 mano=self.caja('S', m['mano'], 16, 20, 2.5) if 'pieF' not in m else pintarMano(self.tonoMano(lisa)))
        if 'pieF' in m:
            p.update(pierna=self.pierna(), zap=self.caja('S', m['zapS'], 36, 20, 2), zapF=self.caja('F', m['zapF'], 20, 20, 2))
        else:
            p['base'] = self.falda(COL_BASE, 40, SEC_CABEZA)
        if 'fal' in m and 'pieF' in m:
            p['fal'] = self.falda()
        for n, (v, c, w, h) in m.get('extra', {}).items():
            p[n] = self.caja(v, c, w, h, 2)
        return p


# ── Pinceles para repintar tiras ─────────────────────────────────────────────
def ruido(h, w, celda, semilla, estira=1.0):
    """Ruido suave de -1 a 1; estira > 1 = manchas alargadas hacia abajo (pliegues)."""
    g = (np.random.default_rng(semilla).random((int(h / (celda * estira)) + 3, int(w / celda) + 3)) * 255).astype(np.uint8)
    im = Image.fromarray(g).resize((int(w + 3 * celda), int(h + 3 * celda * estira)), Image.BICUBIC)
    return np.asarray(im, float)[:h, :w] / 127.5 - 1


def tela(h, w, color, semilla, pliegue=0.10, celda=7):
    """Tela lisa con pliegues verticales suaves."""
    k = 1 + pliegue * ruido(h, w, celda, semilla, 3.5) + 0.03 * ruido(h, w, 2, semilla + 1)
    return np.asarray(color, float) * k[..., None]


def recolor(im, m, color, fuerza=1.0, n=7, lim=(.6, 1.45)):
    """Cambia el color de la zona m (0..1) conservando sus pliegues: brillo entre el promedio local de la misma zona."""
    lum = brillo(im) + 6
    dentro = paso(m, .6, .95)                                  # la orilla de la zona trae mezcla del color vecino: ahi va el promedio
    media = suave(lum * dentro, n) / np.maximum(suave(dentro, n), 1e-3)
    k = np.clip((lum / np.maximum(media, 1)) ** fuerza, *lim)
    k = 1 + (k - 1) * dentro
    return im * (1 - m[..., None]) + np.asarray(color, float) * k[..., None] * m[..., None]


def piel(im, m, de, a):
    """Lleva un tono de piel a otro (multiplica)."""
    return im * (1 + m[..., None] * (np.asarray(a, float) / np.asarray(de, float) - 1))


class Lienzo:
    """Pincel sobre un parche: figuras con orilla suave, en pixeles del parche."""
    K = 6

    def __init__(self, im):
        self.im = np.array(im, float)
        self.h, self.w = self.im.shape[:2]

    def mascara(self, fn):
        m = Image.new('L', (self.w * self.K, self.h * self.K))
        fn(ImageDraw.Draw(m))
        return np.asarray(m.resize((self.w, self.h), Image.BOX), float) / 255

    def pon(self, m, color, a=1.0):
        m = (m * a)[..., None]
        self.im = self.im * (1 - m) + np.asarray(color, float) * m
        return self

    def por(self, m, k):
        """Multiplica (sombra si k < 1, luz si k > 1)."""
        self.im = self.im * (1 + m[..., None] * (np.asarray(k, float) - 1))
        return self

    def _esc(self, pts):
        return [(x * self.K, y * self.K) for x, y in pts]

    def mPoli(self, pts):
        return self.mascara(lambda d: d.polygon(self._esc(pts), fill=255))

    def mLinea(self, pts, ancho):
        return self.mascara(lambda d: d.line(self._esc(pts), fill=255, width=max(1, int(ancho * self.K)), joint='curve'))

    def mElipse(self, x, y, rx, ry):
        return self.mascara(lambda d: d.ellipse(self._esc([(x - rx, y - ry), (x + rx, y + ry)])[0] + self._esc([(x - rx, y - ry), (x + rx, y + ry)])[1], fill=255))

    def poli(self, pts, color, a=1.0):
        return self.pon(self.mPoli(pts), color, a)

    def linea(self, pts, ancho, color, a=1.0):
        return self.pon(self.mLinea(pts, ancho), color, a)

    def elipse(self, x, y, rx, ry, color, a=1.0):
        return self.pon(self.mElipse(x, y, rx, ry), color, a)

    def caja(self, x0, y0, x1, y1, color, a=1.0):
        return self.poli([(x0, y0), (x1, y0), (x1, y1), (x0, y1)], color, a)

    def letras(self, x, y, texto, color):
        """Letrero con letras de 3x5 pixeles."""
        for c in texto:
            for j, f in enumerate(LETRAS[c]):
                for i in range(3):
                    if f >> (2 - i) & 1:
                        self.im[y + j, x + i] = color
            x += 4
        return self


LETRAS = dict(T=(7, 2, 2, 2, 2), A=(2, 5, 7, 5, 5), C=(7, 4, 4, 4, 7), O=(7, 5, 5, 5, 7), S=(7, 4, 7, 1, 7), P=(7, 5, 7, 4, 4), L=(4, 4, 4, 4, 7), I=(7, 2, 2, 2, 7))


def pintarMano(color):
    """Mano de miton: a la izquierda la cara ancha con nudillos y dedos, a la derecha el canto con el pulgar."""
    v = np.arange(20)[:, None]
    m = Lienzo(np.ones((20, 16, 1)) * np.asarray(color, float) * (1.04 - .18 * paso(v, 11, 20) - .10 * (1 - paso(v, 0, 2)))[..., None])
    for x in (3, 6, 9):
        m.por(m.mLinea([(x, 11.5), (x, 20)], 1), (.72, .64, .62))
    m.por(m.mLinea([(0, 10.4), (11, 10.4)], 1), .94)
    m.por(m.mElipse(13.4, 9, 2.2, 5.4), (.88, .82, .80))
    return m.por(m.mElipse(13.4, 8.2, 1.4, 4.6), (1.17, 1.23, 1.26)).im


# ── Rostros ──────────────────────────────────────────────────────────────────
# La cabeza del sprite mide 50 px: de cerca los ojos quedan como una mancha. Cada rostro se vuelve a pintar sobre la vista de
# frente ampliada (frenteAmpliado), con el peinado, el tono y el gesto del sprite. Unidades: sesentavos de cabeza; u desde el
# centro de la cara, v desde la coronilla (barbilla = 59.5).
class Rostro(Lienzo):
    K = 2

    def _esc(self, pts):
        k = CARA_E * self.K
        return [((u - CARA[0]) * k, (v - CARA[1]) * k) for u, v in pts]

    def mLinea(self, pts, ancho):
        k = ancho * CARA_E * self.K
        def trazo(d):
            q = self._esc(pts)
            d.line(q, fill=255, width=max(1, int(round(k))), joint='curve')
            for x, y in (q[0], q[-1]):
                d.ellipse((x - k / 2, y - k / 2, x + k / 2, y + k / 2), fill=255)
        return self.mascara(trazo)

    def mSuave(self, u, v, ru, rv):
        """Mancha difusa."""
        return np.exp(-((self.U - u) / ru) ** 2 - ((self.V - v) / rv) ** 2)

    @property
    def U(self):
        return (CARA[0] + (np.arange(self.w) + .5) / CARA_E)[None, :]

    @property
    def V(self):
        return (CARA[1] + (np.arange(self.h) + .5) / CARA_E)[:, None]


def curva(pts, n=6):
    """Suaviza una linea quebrada (Catmull-Rom)."""
    p = np.array(pts, float)
    q = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]])
    out = []
    for i in range(1, len(q) - 2):
        a, b, c, d = q[i - 1], q[i], q[i + 1], q[i + 2]
        for t in np.arange(n) / n:
            out.append(.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    return [tuple(x) for x in out] + [tuple(p[-1])]


def pintarOjos(L, tono, o):
    """Ojos: blanco, iris, linea de pestanias, parpado y ceja. ojo = (separacion, altura, medio ancho, alto)."""
    ex, ey, a, h = o['ojo']
    tono, negro = np.asarray(tono, float), o.get('linea', (36, 24, 22))
    abre, mira, sube = o.get('abre', 1.0), o.get('mira', 0), o.get('sube', .4)      # sube = la esquina de afuera mas alta
    for s in (-1, 1):
        P = lambda x, y: (s * (ex + x * a), ey + y * h)
        arriba = [P(-1, o.get('lagrimal', .20)), P(-.55, -.34 * abre), P(.05, -.52 * abre), P(.62, -.36 * abre), P(1.02, .04 - sube / h)]
        abajo = [P(1.02, .04 - sube / h), P(.60, .40), P(-.05, .50), P(-.62, .42), P(-1, o.get('lagrimal', .20))]
        L.por(L.mSuave(s * (ex - .1 * a), ey - .1 * h, a * 1.15, h * .95), o.get('cuenca', (.88, .84, .82)))
        blanco = L.mPoli(curva(arriba) + curva(abajo))
        L.pon(blanco, o.get('blanco', (240, 234, 226)))
        L.por(blanco * np.clip(1 - (L.V - (ey - .5 * h)) / (.45 * h), 0, 1), .72)
        ix, iy, r = s * ex + mira, ey + .02 * h, o.get('rIris', .47) * h
        iris = o.get('iris', (66, 42, 30))
        L.pon(blanco * L.mElipse(ix, iy, r, r * 1.12), np.asarray(iris) * .72)
        L.pon(blanco * L.mElipse(ix, iy + .28 * r, r * .74, r * .74), np.asarray(iris) * 1.45)
        L.pon(blanco * L.mElipse(ix, iy - .02 * r, r * .56, r * .64), (16, 12, 14))
        L.elipse(ix - .34 * r, iy - .42 * r, r * .30, r * .30, (255, 252, 246), .95)
        g = o.get('pestania', 1.15)
        L.linea(curva(abajo[:-1]), .55, tono * (.52, .40, .38), .75)
        L.linea(curva(arriba), g, negro)
        if o.get('ala'):                                                           # rabillo de maquillaje
            L.linea([arriba[-2], P(1.0, .0 - sube / h), P(1.0 + .16 * o['ala'], -.18 - .18 * o['ala'] - sube / h)], g * .85, negro)
        if o.get('pliegue', 1):
            L.linea(curva([(x + s * .1 * i, y - 1.35) for i, (x, y) in enumerate(arriba[1:])]), .55, tono * (.62, .50, .46), .65)
        if 'ceja' in o:                                                            # (altura, grueso, inclina, arco, color)
            y, gr, inc, arco, col = o['ceja']
            q = [(-1.12, y + inc, .85), (-.35, y + inc * .35 - arco * .7, 1), (.45, y - arco, .85), (1.22, y + .9 - inc * .2, .30)]
            up = curva([(s * (ex + x * a), yy - gr * k / 2) for x, yy, k in q])
            dn = curva([(s * (ex + x * a), yy + gr * k / 2) for x, yy, k in q])
            L.poli(up + dn[::-1], col, .94)
    return L


def pintarNariz(L, tono, v=46.6, a=3.0, k=1.0):
    L.por(L.mSuave(0, v - 7, 1.5, 5.5), 1 + .07 * k)
    for s in (-1, 1):
        L.por(L.mSuave(s * 2.6, v - 6.5, 1.1, 5.0), 1 - .09 * k)
        L.por(L.mSuave(s * (a + .2), v - .6, .9, 1.1), (1 - .24 * k, 1 - .30 * k, 1 - .32 * k))
        L.elipse(s * a * .46, v + .55, .85, .5, np.asarray(tono, float) * (.50, .34, .32), .85 * k)
    L.por(L.mSuave(0, v - 1.6, 1.7, 1.3), 1 + .10 * k)
    return L.por(L.mSuave(0, v + 1.9, 2.6, .9), 1 - .10 * k)


def pintarBoca(L, tono, v=52, a=4.6, labio=None, curvaB=.3, grueso=1.0, du=0):
    """Boca cerrada: linea, labio de arriba y de abajo. curvaB > 0 = sonrisa."""
    t = np.asarray(tono, float)
    if labio is None:                                       # hombre: labios del color de la piel
        grueso *= .78
    lab = np.asarray(labio, float) if labio is not None else t * (.92, .75, .70)
    linea = curva([(du - a, v - curvaB), (du - a * .4, v + .12), (du, v - .10), (du + a * .4, v + .12), (du + a, v - curvaB)])
    L.poli(linea + curva([(du + a, v - curvaB), (du + a * .38, v - 1.25 * grueso), (du, v - .85 * grueso), (du - a * .38, v - 1.25 * grueso), (du - a, v - curvaB)]), lab * .84, .9)
    L.poli(linea + curva([(du + a * .92, v - curvaB * .6), (du + a * .42, v + 1.55 * grueso), (du, v + 1.8 * grueso), (du - a * .42, v + 1.55 * grueso), (du - a * .92, v - curvaB * .6)]), np.minimum(lab * 1.06, 250), .9)
    L.linea(linea, .75, t * (.42, .24, .22), .95)
    L.por(L.mSuave(du, v + 3.2 + .5 * grueso, a * .62, .9), .87)
    return L.por(L.mSuave(du, v + 5.6, a * .7, 1.4), 1.04)


def arrugas(L, t, k=1.0, ex=8.6, ey=38):
    """Las lineas de la edad: de la nariz a la boca, bolsas y patas de gallo."""
    t = np.asarray(t, float)
    for s in (-1, 1):
        L.linea(curva([(s * 3.9, 46.4), (s * 5.7, 48.6), (s * 6.5, 52)]), .6, t * (.64, .50, .44), .62 * k)
        L.linea(curva([(s * (ex - 3.2), ey + 3.9), (s * ex, ey + 4.9), (s * (ex + 3), ey + 3.8)]), .55, t * (.70, .56, .50), .55 * k)
        for dy in (-.8, 1.0):
            L.linea([(s * (ex + 5.2), ey + .3 + dy * .4), (s * (ex + 7.4), ey + dy * 1.5)], .5, t * (.70, .56, .50), .5 * k)
    for y in (27.6, 29.8):
        L.linea(curva([(-6.5, y + .5), (0, y), (6.5, y + .5)]), .5, t * (.72, .58, .52), .4 * k)
    return L


def caraAbuelo(L, t):
    arrugas(L, t, 1.0, 8.3)
    bigote(L, 0, 50.0, 8.2, 4.0, (232, 228, 220), 1.8)


def caraTaquero(L, t):
    bigote(L, 0, 49.7, 7.8, 3.8, (36, 28, 28), 1.6)


def caraSenora(L, t):
    arrugas(L, t, .8)
    for p in ([(0, 9), (-8, 13), (-13.5, 21)], [(0, 9), (8, 13), (13.5, 21)], [(-1, 13), (-8.5, 19), (-13, 28)], [(1, 13), (8.5, 19), (13, 28)]):
        L.linea(curva(p), .8, (206, 202, 200), .5)                             # mechones blancos


def caraGranadero(L, t):
    """Visera transparente del casco: se ven los ojos, con brillo y orillas."""
    v = L.mPoli([(-24, 26), (24, 26), (24, 43.5), (12, 46.2), (0, 47), (-12, 46.2), (-24, 43.5)])
    L.pon(v, (170, 186, 204), .26)
    for x, a, k in ((-13.5, 3.4, .34), (-7.4, 1.3, .26), (12.5, 1.6, .20)):
        L.pon(L.mPoli([(x, 27), (x + a, 27), (x + a - 5, 46), (x - 5, 46)]) * v, (236, 242, 248), k)
    L.linea(curva([(-24, 43.5), (-12, 46.2), (0, 47), (12, 46.2), (24, 43.5)]), 1.1, (196, 206, 216), .85)
    L.linea([(-24, 26.4), (24, 26.4)], 2.2, (58, 62, 74))


def caraPrankedy(L, t):
    """Cubrebocas negro."""
    orilla = curva([(-24, 43.6), (-14, 42.4), (-7, 41.4), (-3, 39.6), (0, 39), (3, 39.6), (7, 41.4), (14, 42.4), (24, 43.6)])
    L.pon(L.mPoli(orilla + [(24, 62), (-24, 62)]), np.array((50., 49, 52)) * (1 + .30 * L.mSuave(0, 46, 5, 6) - .25 * paso(np.abs(L.U), 8, 17))[..., None])
    L.linea(orilla, .8, (28, 27, 29))
    for y, k in ((48, .5), (52, .55)):
        L.linea(curva([(-13, y - 1.5), (0, y), (13, y - 1.5)]), .6, (30, 29, 32), k)


def anteojos(L, sep, y, a, h, col, g=1.1, forma=.8, brillo=.45):
    """Lentes de armazon: dos aros (forma 1 = redondos, .5 = cuadrados), puente, patas y un reflejo."""
    t = np.linspace(0, 2 * np.pi, 33)
    aro = lambda s: [(s * sep + a * np.sign(np.cos(q)) * abs(np.cos(q)) ** forma, y + h * np.sign(np.sin(q)) * abs(np.sin(q)) ** forma) for q in t]
    for s in (-1, 1):
        L.pon(L.mPoli(aro(s)[:-1]), (240, 246, 250), .10)
        for d, k in ((0, 1.0), (2.1, .55)):
            L.linea([(s * sep - a * .55 + d, y + h * .30), (s * sep - a * .05 + d, y - h * .62)], .75, (255, 255, 255), brillo * k)
        L.linea([(s * (sep + a) - s * .3, y - h * .42), (s * 23.5, y - h * .55)], g, col)
        L.linea(aro(s), g, col)
    L.linea(curva([(-(sep - a), y - h * .22), (0, y - h * .5), (sep - a, y - h * .22)]), g * 1.1, col)
    return L


def caraProfesora(L, t):
    arrugas(L, t, .5, 8.6, 36.4)
    anteojos(L, 8.6, 36.4, 6.1, 5.4, (66, 40, 28), 1.0, .85)


def caraProfesor(L, t):
    arrugas(L, t, .8, 8.2, 37)
    bigote(L, 0, 50.0, 8.4, 4.4, (104, 94, 86), 1.8)
    anteojos(L, 8.3, 37.0, 6.2, 5.0, (36, 26, 26), 1.5, .62)


def caraParamedico(L, t):
    bigote(L, 0, 49.8, 7.6, 3.2, (58, 34, 26), 1.7)
    L.poli([(-1.7, 56.4), (1.7, 56.4), (1.1, 58.8), (-1.1, 58.8)], (74, 46, 34))
    anteojos(L, 8.3, 37.2, 6.0, 4.4, (70, 38, 28), 1.0, .55)


HOMBRE = dict(ojo=(8.5, 38.0, 4.3, 4.0), pestania=1.1, lagrimal=.06)
MUJER = dict(ojo=(8.7, 37.8, 4.7, 5.5), pestania=1.5, ala=1, sube=.8, rIris=.46, cuenca=(.93, .88, .87), rubor=(1.045, .93, .91), nariz=(46.6, 2.5, .75))
CAFE, NEGRO = (74, 44, 28), (44, 30, 26)
ROSTROS = {
    'escomboy': dict(HOMBRE, piel=(246, 188, 146), iris=NEGRO, ojo=(8.8, 38.7, 4.6, 4.3), ceja=(34.8, 2.5, 1.1, .4, (26, 22, 26)), boca=dict(a=4.4, curvaB=.2), negroPelo=(18, 18, 22),
        fleco=[(-17.5, 38), (-16.5, 34), (-14.5, 31), (-12, 32.6), (-9.5, 30), (-7, 32), (-4, 32.8), (-1.8, 30.4), (.8, 32.6), (3.6, 30.6), (6, 32.6), (8.6, 30.8), (11, 26.8), (12.8, 30), (15, 31), (16.6, 34), (17.5, 38)]),
    'estudiante': dict(HOMBRE, piel=(214, 158, 116), iris=CAFE, abre=.9, ceja=(33.9, 2.0, .2, .6, (38, 26, 24)), boca=dict(a=4.4),
        fleco=[(-15.8, 39), (-15, 34), (-12.5, 31.5), (-9, 30.6), (-6, 30.4), (-3.5, 31.2), (-1.6, 29.4), (0, 27), (2.4, 25), (5, 24.2), (8, 25), (10.5, 27.6), (12.4, 30.6), (14.6, 33.5), (15.6, 39)]),
    'alumno_rojo': dict(HOMBRE, piel=(230, 174, 122), iris=CAFE, ceja=(33.6, 2.0, .5, .8, (40, 28, 24)), boca=dict(a=4.7, curvaB=.7),
        fleco=[(-15.8, 39), (-14.8, 33.4), (-12, 31), (-9, 29.8), (-7, 28.4), (-5, 28), (-3, 29.6), (-1, 30.4), (.6, 28.4), (3, 26), (5.5, 24), (8, 22.6), (10.5, 24.6), (13, 28), (15, 31), (16, 39)]),
    'vendedor': dict(HOMBRE, piel=(208, 152, 106), iris=NEGRO, abre=.92, ceja=(33.7, 2.4, .4, .5, (36, 26, 22)), boca=dict(a=4.7, curvaB=.6), barba=.55,
        fleco=[(-15.4, 39), (-14.6, 33), (-12, 30.6), (-9.5, 29), (-7, 28), (-4.5, 26.4), (-2, 27.2), (-.4, 27.6), (1.2, 25.4), (3.5, 22.4), (6, 25.4), (8, 28.4), (11, 29.6), (13.6, 31), (15.2, 34), (15.8, 39)]),
    'evacuado': dict(HOMBRE, piel=(232, 188, 150), iris=(70, 58, 40), cuenca=(.78, .74, .76), ceja=(34, 1.9, .1, .6, (54, 40, 32)), boca=dict(a=4.6, curvaB=-.2),
        fleco=[(-15.8, 39), (-15, 34.4), (-12.6, 31.6), (-10, 30.2), (-8, 28), (-6.5, 26.4), (-5, 28.6), (-2.5, 30.2), (0, 30.4), (2.5, 29.8), (4.5, 28), (7, 25.4), (9.5, 21.6), (11.5, 25), (13.5, 29), (15.2, 33), (16.2, 39)]),
    'policia': dict(HOMBRE, piel=(224, 172, 126), iris=CAFE, ojo=(8.5, 37.4, 4.4, 3.9), ceja=(32.8, 2.3, .8, .4, (34, 26, 24)), boca=dict(a=4.9, curvaB=-.1), barba=.35, negroPelo=(34, 36, 52), umbral=110, sombra=.40,
        fleco=[(-17, 39), (-16.6, 31), (-14, 28), (-10, 26.4), (-5, 25.6), (0, 25.4), (5, 25.6), (10, 26.4), (14, 28), (16.6, 31), (17, 39)]),
    'granadero': dict(HOMBRE, piel=(206, 158, 120), iris=NEGRO, ojo=(8.5, 38, 4.4, 3.9), ceja=(33.6, 2.3, .8, .4, (38, 30, 28)), boca=dict(v=52.4, a=4.8, curvaB=-.3), barba=.5, sombra=.45, umbral=400, banda=3, negroPelo=(44, 47, 58), extra=caraGranadero,
        fleco=[(-17.6, 46), (-17.4, 36), (-17, 30), (-14, 27.6), (-7, 26.6), (0, 26.4), (7, 26.6), (14, 27.6), (17, 30), (17.4, 36), (17.6, 46)]),
    'prankedy': dict(HOMBRE, piel=(216, 158, 114), iris=(70, 46, 32), ojo=(8.6, 36, 4.6, 4.3), ceja=(31.6, 2.3, .9, .5, (26, 21, 21)), arriba=(40, 36, 34), negroPelo=(22, 20, 20), extra=caraPrankedy,
        fleco=[(-17, 44), (-16.4, 36), (-15, 31.5), (-12, 28.6), (-8, 27.4), (-5, 28.2), (-2, 26.8), (1, 27.8), (4, 26.6), (8, 27.6), (12, 28.8), (15, 31.5), (16.4, 36), (17, 44)]),
    'alumna_verde': dict(MUJER, piel=(228, 178, 130), iris=(84, 92, 48), ceja=(32.6, 1.3, .1, .9, (66, 46, 32)), boca=dict(a=3.7, labio=(206, 116, 100), curvaB=.5), negroPelo=(52, 38, 28),
        fleco=[(-17, 42), (-16.2, 36), (-13.6, 32.6), (-10, 31), (-7, 30.4), (-4.5, 29.4), (-2, 29.8), (0, 29.4), (2.5, 27.4), (5, 24.4), (7.5, 21), (10, 24), (12.5, 27.6), (15, 31.2), (16.6, 36), (17.2, 42)]),
    'atleta': dict(MUJER, piel=(238, 188, 142), iris=CAFE, ceja=(32.8, 1.5, .2, .8, (44, 32, 26)), boca=dict(a=3.9, labio=(210, 120, 100), curvaB=.6),
        fleco=[(-16, 40), (-15, 34.4), (-12, 31.6), (-9, 30.6), (-6.5, 29.6), (-4, 28.6), (-2, 29.2), (0, 29.6), (2, 28.6), (4.5, 27), (7, 24), (9, 21.4), (11, 24.6), (13, 28), (14.8, 32), (16, 40)]),
    'trenzas': dict(MUJER, piel=(232, 174, 120), iris=NEGRO, ceja=(32, 1.5, .4, .8, (40, 28, 24)), boca=dict(a=3.8, labio=(186, 84, 76), curvaB=.4), sombra=.2,
        fleco=[(-16.8, 43), (-16.2, 37), (-14.2, 32.4), (-11.5, 29.4), (-9, 27.6), (-7.5, 25), (-6, 22), (-4.4, 19.6), (-2, 18.4), (2, 18.4), (4.4, 19.6), (6, 22), (7.5, 25), (9, 27.6), (11.5, 29.4), (14.2, 32.4), (16.2, 37), (16.8, 43)]),
    'bata': dict(MUJER, piel=(240, 184, 134), iris=(92, 60, 34), ceja=(32.2, 1.3, .1, 1, (92, 44, 34)), boca=dict(a=3.9, labio=(196, 92, 80), curvaB=.4), negroPelo=(74, 30, 24), sombra=.22,
        fleco=[(-17, 42), (-16.2, 37), (-14, 33), (-11, 30.6), (-7.5, 29), (-5, 28.2), (-3, 27), (-1, 25.6), (1.5, 23), (3.5, 20.4), (5.5, 18.2), (8, 20), (10.5, 23), (13, 27), (15, 31.2), (16.6, 36.4), (17.2, 42)]),
    'paramedica': dict(MUJER, piel=(236, 176, 130), iris=CAFE, ceja=(32.4, 1.5, .3, .9, (52, 42, 40)), boca=dict(a=4.0, labio=(200, 104, 88), curvaB=.3), negroPelo=(58, 50, 50), umbral=400,
        fleco=[(-15.6, 40), (-14.8, 34), (-12.4, 31), (-8.5, 29), (-5, 27.4), (-2, 25.4), (1, 22.6), (4, 19.4), (7, 17.6), (10, 17.8), (12.8, 20), (14.8, 24), (15.8, 30), (16.2, 40)]),
    'escomgirl': dict(MUJER, piel=(250, 196, 156), iris=(64, 40, 32), ojo=(8.7, 38.2, 4.8, 6.0), rIris=.52, ceja=(31.6, 1.5, .2, .9, (76, 38, 26)), boca=dict(a=4.2, labio=(204, 98, 80), curvaB=.9), negroPelo=(70, 28, 18), umbral=400,
        fleco=[(-17, 42), (-16.2, 37.4), (-14.8, 34), (-11.6, 31.6), (-8.4, 28.8), (-5.4, 25.6), (-2.6, 23), (.6, 21.8), (4, 21.8), (7.4, 21.4), (9.6, 23.4), (12, 26), (14.2, 29.4), (15.8, 33), (16.8, 37.4), (17.4, 42)]),
    'lentes': dict(MUJER, piel=(248, 190, 148), iris=(70, 46, 36), ojo=(8.9, 38.2, 4.5, 5.0), ala=0, ceja=(30.0, 1.4, .1, .8, (52, 36, 32)), boca=dict(a=3.8, labio=(190, 92, 76), curvaB=.3), negroPelo=(30, 22, 24), extra=lambda L, t: anteojos(L, 8.9, 38.0, 7.3, 6.7, (54, 30, 26), 1.25, .95),
        fleco=[(-18, 43), (-17.4, 36), (-16.4, 31.4), (-13.4, 29.4), (-10, 28.6), (-7, 29.6), (-4, 28.4), (-1, 27.6), (1.6, 25.8), (4, 23), (6.4, 20), (8.6, 17.6), (10.4, 20.4), (12.6, 24), (14.8, 27.6), (16.6, 31.4), (17.6, 36), (18, 43)]),
    'profesora': dict(MUJER, piel=(224, 168, 116), iris=(74, 48, 34), ojo=(8.6, 36.6, 4.2, 4.4), ala=0, sube=.2, pestania=1.2, ceja=(29.6, 1.6, .2, .9, (92, 68, 54)), boca=dict(v=52.2, a=4.1, labio=(176, 88, 70), curvaB=.5), negroPelo=(84, 60, 48), sombra=.22, umbral=400, extra=caraProfesora,
        fleco=[(-17.4, 43), (-16.6, 37), (-15, 32.4), (-12.6, 30), (-10, 28.2), (-8.2, 25), (-6.8, 21.4), (-5, 18.8), (-2, 18), (2, 18.4), (6, 17.8), (9, 17.8), (10.8, 20), (12.2, 23.6), (13.8, 28), (15.4, 32.4), (16.6, 37), (17.4, 43)]),
    'profesor': dict(HOMBRE, piel=(230, 168, 120), iris=(64, 46, 36), ojo=(8.3, 37.4, 4.0, 3.6), ceja=(31.0, 2.6, .5, .5, (70, 62, 60)), boca=dict(v=53.8, a=4.0, curvaB=.1), negroPelo=(88, 78, 74), sombra=.24, umbral=400, extra=caraProfesor,
        fleco=[(-16.6, 40), (-15.8, 34), (-14.2, 30), (-11.6, 27), (-9, 24), (-6.8, 20.6), (-4, 18.8), (-1, 19.6), (2, 20.2), (5, 19.8), (8, 18.6), (11, 17.8), (13.4, 20), (14.8, 24.4), (15.6, 30), (16.2, 34), (16.6, 40)]),
    'paramedico': dict(HOMBRE, piel=(222, 162, 112), iris=CAFE, ojo=(8.3, 37.4, 4.1, 3.7), ceja=(31.4, 2.1, .7, .4, (44, 32, 30)), boca=dict(v=53.0, a=4.2, curvaB=.1), barba=.35, negroPelo=(34, 26, 28), extra=caraParamedico,
        fleco=[(-15.8, 40), (-15.2, 34.4), (-13.2, 30.8), (-10.6, 28.6), (-7.8, 26), (-5.6, 27), (-2.8, 28), (.2, 27.8), (2.8, 26.6), (5.2, 24.6), (7.4, 22.4), (9.4, 21.6), (11.2, 23.6), (13, 26.8), (14.6, 30.8), (15.6, 34.4), (16.2, 40)]),
    # calcados del sprite: de zombi ya se leen bien
    'zombi': dict(), 'zombi_alumno': dict(),
    # derivados
    'abuelo': dict(HOMBRE, piel=(190, 130, 88), iris=NEGRO, ojo=(8.3, 38.2, 4.1, 3.6), pestania=1.0, ceja=(33.9, 2.7, -.2, .8, (228, 224, 216)), boca=dict(v=53.6, a=3.8, curvaB=.4), pelo=(200, 196, 190), fuerzaPelo=.5, sombra=.42, banda=4, negroPelo=(150, 142, 134), umbral=150, extra=caraAbuelo,
        fleco=[(-17.5, 39), (-16.4, 33), (-15, 28), (-12.5, 25), (-8, 23), (-3, 22), (3, 22), (8, 23), (12.5, 25), (15, 28), (16.4, 33), (17.5, 39)]),
    'obrero': dict(HOMBRE, piel=(190, 128, 86), iris=NEGRO, abre=.9, ceja=(33.8, 2.5, .5, .5, (34, 24, 22)), boca=dict(a=4.9, curvaB=.6), barba=.95, sombra=.42, banda=5,
        fleco=[(-16.6, 39), (-15.8, 32), (-14, 27.6), (-10.5, 25), (-6, 24), (-3, 24.8), (0, 23.6), (3, 24.6), (6, 23.8), (10.5, 25), (14, 27.6), (15.8, 32), (16.6, 39)]),
    'taquero': dict(HOMBRE, piel=(202, 144, 102), iris=NEGRO, ojo=(8.5, 38, 4.3, 3.9), ceja=(33.6, 2.6, .2, .6, (32, 24, 24)), boca=dict(v=53.4, a=4.2, curvaB=.6), rubor=(1.07, .90, .86), sombra=.42, banda=.4, umbral=400, negroPelo=(104, 18, 20), extra=caraTaquero,
        fleco=[(-17, 39), (-16.4, 31), (-14.5, 27.8), (-9, 26.2), (0, 25.4), (9, 26.2), (14.5, 27.8), (16.4, 31), (17, 39)]),
    'senora': dict(MUJER, piel=(202, 144, 104), iris=CAFE, ojo=(8.6, 38, 4.3, 4.3), abre=.95, pestania=1.15, ala=0, sube=.1, ceja=(33.2, 1.4, -.2, 1.0, (120, 110, 108)), boca=dict(a=4.0, labio=(180, 86, 78), curvaB=.8), rubor=(1.07, .90, .87), sombra=.2,
        pelo=(150, 145, 146), fuerzaPelo=.8, limPelo=(.62, 1.25), negroPelo=(108, 102, 104), extra=caraSenora,
        fleco=[(-16.8, 43), (-16.2, 37), (-14.2, 32.4), (-11.5, 29.4), (-9, 27.6), (-7.5, 25.6), (-5.6, 23.4), (-3.4, 21.8), (0, 21), (3.4, 21.8), (5.6, 23.4), (7.5, 25.6), (9, 27.6), (11.5, 29.4), (14.2, 32.4), (16.2, 37), (16.8, 43)]),
    'darketa': dict(MUJER, piel=(236, 212, 204), iris=(104, 92, 140), pestania=1.8, ala=1.5, cuenca=(.62, .48, .66), ceja=(33.8, 1.1, .4, .8, (40, 30, 42)), boca=dict(a=3.7, labio=(110, 36, 82), curvaB=0), rubor=(1.01, .96, .98), nariz=(46.6, 2.4, .6), sombra=.24,
        pelo=(44, 38, 50), fuerzaPelo=1.3, negroPelo=(22, 18, 26), limpia=16, umbral=62,
        fleco=[(-17, 43), (-16.4, 37), (-15.4, 32.6), (-12, 31), (-8.5, 30.2), (-5, 31), (-1.5, 30.2), (2, 31), (5.5, 30.2), (9, 31), (12.4, 30.8), (15.4, 32.6), (16.4, 37), (17, 43)]),
}

def rgb(im):
    return im[..., 0], im[..., 1], im[..., 2]


# ── Personajes sin sprite de frente, perfil y espalda ────────────────────────
# Se arman con tiras de otros: la cara de uno, los pliegues de la ropa de otro, y lo demas pintado encima.
# Tira del torso: frente = columnas 13..45 (centro 29), espalda = 71..103 (centro 87). Cabeza: cara centrada en la columna 69.
ORILLA_CARA = (69, 41, 25, 20)            # elipse que protege ojos, cejas y boca al tenir el pelo


def mascaraPelo(im, umbral=88, banda=26, cara=ORILLA_CARA):
    """Pelo = lo oscuro de la tira fuera de la cara."""
    L = Lienzo(im)
    m = 1 - paso(brillo(im), umbral - banda / 2, umbral + banda / 2)
    m[:22] = np.maximum(m[:22], (1 - paso(im[:22, :, 0] - im[:22, :, 2], 60, 90)) * m[:22])
    return m * (1 - suave(L.mElipse(*cara), 1))


def bigote(L, x, y, a, h, color, cae=2.0):
    """Bigote tupido centrado en (x, y); a = medio ancho, h = grueso."""
    L.poli([(x, y - h * .55), (x - a * .45, y - h * .6), (x - a * .85, y), (x - a, y + cae), (x - a * .8, y + cae + h * .35), (x - a * .35, y + h * .5), (x, y + h * .35),
            (x + a * .35, y + h * .5), (x + a * .8, y + cae + h * .35), (x + a, y + cae), (x + a * .85, y), (x + a * .45, y - h * .6)], color)
    L.linea([(x - a * .8, y + cae + h * .2), (x - a * .3, y + h * .35), (x, y + h * .2), (x + a * .3, y + h * .35), (x + a * .8, y + cae + h * .2)], 1, np.asarray(color) * .62, .8)
    return L


def cuadros(h, w, a, b, c, lado=3):
    """Tela de cuadritos (mandil): a = cruce, b = raya, c = fondo."""
    y, x = np.mgrid[0:h, 0:w]
    i, j = (x // lado) % 2, (y // lado) % 2
    return np.where((i & j)[..., None] == 1, np.asarray(a, float), np.where((i | j)[..., None] == 1, np.asarray(b, float), np.asarray(c, float)))


def palma(h, w, claro, oscuro, semilla):
    """Tejido de palma."""
    y, x = np.mgrid[0:h, 0:w]
    k = .5 + .5 * np.where((x // 2 + y // 2) % 2 == 0, 1, -1) * .55 + .22 * ruido(h, w, 5, semilla)
    return np.asarray(oscuro, float) + (np.asarray(claro, float) - oscuro) * np.clip(k, 0, 1)[..., None]


def mangaCorta(im, tono, hasta=30, orilla=.72):
    """Brazo con manga hasta esa fila y piel lisa para abajo."""
    h, w = im.shape[:2]
    L = Lienzo(im)
    x = np.linspace(0, 1, w)[None, :]
    L.im[hasta:] = (np.asarray(tono, float) * (1.02 - .10 * np.abs(x - .45) * 2 + .03 * ruido(h, w, 6, 91))[..., None])[hasta:]
    L.por(L.mLinea([(0, hasta - 1), (w, hasta - 1)], 1.6), orilla)
    return L.por(L.mLinea([(0, hasta + 1.4), (w, hasta + 1.4)], 2.4), .80)


def ropaVendedor(im):
    """Zonas de una tira del vendedor: (mandil, piel, camisa)."""
    r, g, b = rgb(im)
    m = paso(g - r, -6, 12)
    if im.shape[1] == sum(COL_TORSO) and im.shape[0] == ALTO['torso']:
        m[:22, 58:] = 0                                       # el cuello de la camisa tira a verde pero no es mandil
    p = paso(r - g, 40, 54) * (1 - m)
    return m, p, 1 - m - p


def derivar(T, FU):
    """Partes de los personajes derivados y las marcas de su cabeza. T = partes, FU = fuentes."""
    R, M = {}, {}
    rostro = lambda n, cab: FU[BASES[n]].conRostro(np.clip(cab, 0, 255), ROSTROS[n])
    ven, eva, pol, par, bat, pro, pra, rojo, pfa = (T[n] for n in ('vendedor', 'evacuado', 'policia', 'paramedica', 'bata', 'profesor', 'prankedy', 'alumno_rojo', 'profesora'))
    todo = lambda im: np.ones(im.shape[:2])

    # Abuelo: guayabera, sombrero de palma y bigote blanco.
    cab = ven['lisa']
    m = mascaraPelo(cab, cara=(69, 44, 25, 15.5))
    cab = recolor(cab, m, (186, 182, 176), .55, 5, (.70, 1.14))
    atras = np.zeros(cab.shape[:2]); atras[46:, 124:] = 1; atras[46:, :12] = 1
    cab = recolor(cab, atras, (226, 218, 200))
    cab = piel(cab, (1 - m) * (1 - atras), (200, 140, 92), (184, 124, 82))
    cab = rostro('abuelo', suave(cab, 1))                                              # el pelo blanco queda suave: con nitidez se ribetea
    t = ven['torso'].copy()
    t[:, :58] = t[:, 58:]                                                              # el frente toma la espalda lisa de la camisa
    man, _, _ = ropaVendedor(t)
    t = recolor(t, todo(t) * 1.0, (232, 225, 206), .9)
    baja = paso(np.arange(68), 40, 54)[:, None, None]
    t = t * (1 - baja) + tela(68, 116, (232, 225, 206), 5, .07) * baja
    t = np.clip(t, 120, 250)
    t[:26, :58] = t[26:52, :58][::-1]                                                  # el frente no lleva el cuello de la espalda
    A = Lienzo(t)
    A.poli([(23.5, 0), (34.5, 0), (32, 11), (29, 19), (26, 11)], (176, 116, 76))
    for q in ([(23.5, 0), (26, 11), (28.7, 19), (19.5, 14), (14, 3), (17, 0)], [(34.5, 0), (32, 11), (29.3, 19), (38.5, 14), (44, 3), (41, 0)]):
        A.poli([(x, y + 1.4) for x, y in q], (188, 178, 156), .7); A.poli(q, (240, 234, 217)); A.linea(q + q[:1], .8, (192, 182, 160))      # solapas
    A.linea([(29, 19), (29, 68)], 1, (198, 188, 166)); [A.elipse(29, y, .9, .9, (150, 138, 116)) for y in (26, 36, 46, 56)]
    for x in (18, 20.5, 37.5, 40, 76, 78.5, 95.5, 98):
        A.linea([(x, 16), (x, 68)], 1.3, (194, 182, 156), .95)                           # alforzas
    for x0, y0 in ((14, 25), (34, 25), (14, 48), (34, 48)):                             # las cuatro bolsas
        A.caja(x0, y0, x0 + 10, y0 + 13, (229, 221, 201)); A.linea([(x0, y0), (x0 + 10, y0), (x0 + 10, y0 + 13), (x0, y0 + 13), (x0, y0)], 1, (176, 164, 138)); A.linea([(x0, y0 + 3.4), (x0 + 5, y0 + 5), (x0 + 10, y0 + 3.4)], 1, (186, 174, 148)); A.elipse(x0 + 5, y0 + 6.4, .9, .9, (136, 124, 104))
    A.linea([(71, 14), (103, 14)], 1, (200, 190, 168)); A.linea([(0, 66.5), (116, 66.5)], 1.2, (196, 186, 162))
    br = ven['brazo']; _, pi, ca = ropaVendedor(br)
    br = mangaCorta(recolor(np.concatenate([br[:22], br[4:42]]), todo(br), (232, 225, 206), .8), (184, 124, 82)).im
    sombra = np.hypot(*np.mgrid[-1:1:24j, -1:1:24j])
    ala = palma(24, 24, (232, 206, 142), (178, 140, 78), 3) * (1.05 - .18 * np.exp(-((sombra - .55) / .12) ** 2))[..., None]
    copa = Lienzo(palma(20, 64, (232, 206, 142), (178, 140, 78), 4)).caja(0, 14, 64, 20, (52, 38, 34))
    copa.linea([(0, 13.8), (64, 13.8)], .8, (120, 86, 50))
    R['abuelo'] = dict(ven, cabeza=cab, torso=A.im, brazo=br, pierna=recolor(pro['pierna'], todo(pro['pierna']), (128, 104, 82)), zap=pro['zap'], zapF=pro['zapF'],
                       mano=pintarMano((184, 124, 82)), ala=ala, copa=copa.im)
    M['abuelo'] = MARCAS['vendedor']

    # Obrero: casco amarillo, chaleco naranja con reflejantes, camisa de cuadros y paliacate.
    cab = nitido(rojo['lisa'])
    r, g, b = rgb(cab)
    L = Lienzo(piel(cab, paso(r - b, 60, 90), (205, 150, 100), (186, 124, 82)))
    rnd = np.random.default_rng(8)
    pan = paso(r - g, 60, 80) * (1 - paso(g, 80, 100)); pan[:44] = 0
    L.pon(pan, (170, 40, 40))
    L.im = rostro('obrero', L.im)
    t = Lienzo(recolor(pol['torso'], todo(pol['torso']), (228, 106, 34), .75))
    camisa = cuadros(68, 116, (52, 70, 104), (84, 106, 144), (150, 160, 178), 3)
    for x0, x1 in ((21, 37), (79, 95)):                                                 # escote
        t.poli([(x0, 0), (x1, 0), ((x0 + x1) / 2 + 1.5, 17), ((x0 + x1) / 2 - 1.5, 17)] if x0 < 50 else [(x0, 0), (x1, 0), (x1 - 3, 6), (x0 + 3, 6)], (40, 52, 80))
        t.pon(t.mPoli([(x0 + 1, 0), (x1 - 1, 0), ((x0 + x1) / 2, 15)] if x0 < 50 else [(x0 + 1, 0), (x1 - 1, 0), (x1 - 4, 5), (x0 + 4, 5)]), camisa)
    t.poli([(20, 0), (38, 0), (34, 7), (29, 12), (24, 7)], (172, 42, 42)); [t.elipse(x, y, .7, .7, (236, 226, 214)) for x, y in ((25, 3), (29, 5), (33, 3), (29, 9), (27, 1))]
    gris, borde = (222, 226, 206), (150, 120, 60)
    for x in (18, 40, 76, 98):
        t.linea([(x, 10), (x, 68)], 4.4, borde, .8); t.linea([(x, 10), (x, 68)], 3, gris)
    for x0, x1 in ((0, 116),):
        t.caja(x0, 41.3, x1, 47.7, borde, .8); t.caja(x0, 42.2, x1, 46.8, gris)
    t.linea([(29, 17), (29, 68)], 1.2, (120, 52, 24)); t.linea([(0, 67), (116, 67)], 1.4, (150, 66, 26))
    br = Lienzo(cuadros(60, 44, (52, 70, 104), (84, 106, 144), (150, 160, 178), 3))
    k = np.clip(brillo(eva['brazo']) / suave(brillo(eva['brazo']), 7), .7, 1.25)[..., None]
    br = Lienzo(br.im * k); br.caja(0, 54, 44, 60, (58, 76, 112))
    copa = Lienzo(tela(20, 64, (240, 186, 34), 11, .03)); [copa.linea([(x, 0), (x, 15)], 1.6, (252, 214, 84)) for x in (28, 36)]; copa.linea([(32, 0), (32, 15)], 1.4, (204, 148, 24)); copa.caja(0, 16, 64, 20, (214, 158, 26))
    je = Lienzo(T['escomboy']['pierna']); je.im = je.im * (1 - .28 * paso(np.arange(72), 40, 72))[:, None, None] + np.array([150, 132, 104.]) * (.28 * paso(np.arange(72), 40, 72))[:, None, None]
    bota = lambda im: recolor(im, todo(im), (172, 122, 66), .9)
    R['obrero'] = dict(rojo, cabeza=L.im, torso=t.im, brazo=br.im, pierna=je.im, zap=bota(pro['zap']), zapF=bota(pro['zapF']), copa=copa.im,
                       mano=pintarMano((186, 124, 82)))
    R['obrero'] = {k: v for k, v in R['obrero'].items() if k not in ('moc', 'mocL')}
    M['obrero'] = MARCAS['alumno_rojo']

    # Taquero: gorra y mandil rojos, filipina blanca, trapo al hombro y bigote negro.
    cab = eva['lisa']
    m = mascaraPelo(cab, 105, 30)
    cab = recolor(cab, m, (40, 32, 32), 1.2)
    atras = np.zeros(cab.shape[:2]); atras[47:, 124:] = 1; atras[47:, :12] = 1
    cab = recolor(piel(cab, (1 - m) * (1 - atras), (232, 190, 152), (198, 140, 98)), atras, (226, 224, 220))
    L = Lienzo(nitido(cab))
    gorra = tela(60, 164, (172, 34, 34), 21, .06)
    L.pon(L.mPoli([(0, 0), (164, 0), (164, 24), (138, 27), (118, 23), (100, 21), (69, 20.5), (38, 21), (20, 23), (0, 26)]), gorra)
    L.linea([(0, 26), (20, 23), (38, 21), (69, 20.5), (100, 21), (118, 23), (138, 27), (164, 24)], 1.4, (104, 18, 20))
    [L.linea([(x, 0), (x, 21)], .9, (128, 24, 26), .8) for x in (18, 47, 91, 120, 151)]
    L.elipse(69, 11, 7.5, 6, (240, 226, 200)); L.poli([(63.5, 12), (74.5, 12), (72, 15.5), (66, 15.5)], (214, 150, 56)); L.elipse(69, 9.6, 3.6, 1.8, (96, 150, 60))   # taco bordado
    L.im = rostro('taquero', L.im)
    def vestir(im):
        man, pi, ca = ropaVendedor(im)
        out = recolor(recolor(im, ca, (232, 230, 224), 1.0), man, (166, 34, 32), 1.0)
        return Lienzo(piel(out, pi, (200, 140, 92), (198, 140, 98)))
    t = vestir(ven['torso'])
    t.letras(20, 36, 'TACOS', (246, 204, 74)); [t.elipse(x, y, rx, ry, (96, 30, 24), .5) for x, y, rx, ry in ((17, 54, 3, 2), (39, 50, 2, 3), (28, 61, 2.4, 1.4))]
    for pts in ([(37, 6), (45, 8), (46, 36), (38, 35)], [(70, 8), (79, 6), (78, 32), (70, 33)]):
        t.poli(pts, (236, 231, 220)); t.por(t.mPoli(pts), 1 - .10 * np.abs(ruido(68, 116, 3, 27, 4))[..., None]); y = max(p[1] for p in pts); t.linea([(pts[0][0], y - 6), (pts[1][0], y - 6)], 1.6, (190, 46, 44)); t.linea([pts[0], pts[3]], 1, (180, 172, 158))
    fal = vestir(ven['fal']); [fal.elipse(x, y, rx, ry, (96, 30, 24), .5) for x, y, rx, ry in ((20, 10, 3, 2), (38, 20, 2.4, 3), (27, 29, 3, 1.6))]
    R['taquero'] = dict(ven, cabeza=L.im, coronilla=np.array(gorra[:24, :24]), torso=t.im, fal=fal.im, brazo=mangaCorta(recolor(np.concatenate([ven['brazo'][:22], ven['brazo'][4:42]]), todo(ven['brazo']), (232, 230, 224), .9), (198, 140, 98)).im, pierna=recolor(ven['pierna'], todo(ven['pierna']), (58, 58, 70)), mano=pintarMano((198, 140, 98)))
    M['taquero'] = MARCAS['evacuado']

    # Senora: mandil de cuadritos sobre blusa floreada, falda y chongo canoso.
    blusa, tono = (150, 86, 118), (196, 138, 98)
    flores = tela(68, 116, blusa, 31, .08)
    rnd = np.random.default_rng(4)
    FL = Lienzo(flores)
    for i, (x, y) in enumerate(rnd.random((64, 2)) * (116, 68)):
        FL.elipse(x, y, 1.7, 1.7, (238, 200, 208) if i % 3 else (236, 208, 120)); FL.elipse(x, y, .6, .6, (188, 92, 60))
    guinga = cuadros(68, 116, (52, 78, 134), (124, 146, 188), (224, 222, 216), 4)
    def vestirS(im):
        man, pi, ca = ropaVendedor(im)
        h, w = im.shape[:2]
        lum = brillo(im) + 6
        k = lambda z: np.clip(lum / np.maximum(suave(lum * z, 7) / np.maximum(suave(z, 7), 1e-3), 1), .7, 1.3)[..., None]
        out = im * pi[..., None] + FL.im[:h, :w] * k(ca) * ca[..., None] + guinga[:h, :w] * k(man) * man[..., None]
        return Lienzo(piel(out, pi, (200, 140, 92), tono))
    t = vestirS(ven['torso'])
    t.linea([(14, 28.5), (43, 28.5)], 1.8, (186, 46, 58))
    fal = Lienzo(tela(40, 116, (96, 62, 92), 33, .16, 5))
    fal.im[:, :58] = guinga[:40, :58] * (1 + .10 * ruido(40, 58, 6, 35, 4))[..., None]
    for x0 in (15, 34):
        fal.caja(x0, 6, x0 + 9, 17, (232, 234, 238), .35); fal.linea([(x0, 6), (x0 + 9, 6)], 1.6, (196, 48, 62)); fal.linea([(x0, 6), (x0, 17), (x0 + 9, 17), (x0 + 9, 6)], .8, (70, 92, 150))
    fal.linea([(0, 39), (58, 39)], 2, (196, 48, 62)); fal.linea([(0, 0), (0, 40)], 1.6, (196, 48, 62)); fal.linea([(57.5, 0), (57.5, 40)], 1.6, (196, 48, 62)); fal.linea([(58, 38.6), (116, 38.6)], 1.4, (66, 42, 66))
    tre = T['trenzas']
    cab = tre['lisa']
    m = mascaraPelo(cab, 100, 34, (69, 43, 25, 18))
    m[:, :9] = 1; m[:, 131:] = 1
    canas = (142, 136, 136)
    cab = recolor(cab, m, canas, .8, 5, (.62, 1.25))
    cab = piel(cab, 1 - m, (232, 172, 114), tono)
    cuello = np.zeros(cab.shape[:2]); cuello[50:, 126:] = 1; cuello[50:, :13] = 1
    L = Lienzo(cab * (1 - cuello[..., None]) + np.array(blusa, float) * cuello[..., None])
    for p in ([(66, 2), (48, 10), (36, 24)], [(72, 2), (90, 10), (102, 24)]):
        L.linea(p, 1.6, (206, 202, 200), .55)                                            # mechones blancos
    L.im = rostro('senora', L.im)
    for x in (24.5, 113.5):
        L.elipse(x, 45.5, 1.5, 2.2, (240, 194, 70))
    R['senora'] = dict(ven, cabeza=L.im, chongo=recolor(par['chongo'], todo(par['chongo']), canas, .8, 5, (.6, 1.3)), torso=t.im, fal=fal.im, brazo=mangaCorta(FL.im[:60, :44] * np.clip(brillo(eva['brazo']) / suave(brillo(eva['brazo']), 7), .75, 1.2)[..., None], tono, 26).im,
                       pierna=recolor(pfa['pierna'], todo(pfa['pierna']), (172, 122, 90), .35), zap=recolor(pfa['zap'], todo(pfa['zap']), (52, 40, 44)), zapF=recolor(pfa['zapF'], todo(pfa['zapF']), (52, 40, 44)),
                       mano=pintarMano(tono))
    M['senora'] = MARCAS['trenzas']

    # Darketa: pelo negro larguisimo con mechon morado, corse, falda, mallas a rayas y botas de plataforma.
    morado, negro = (122, 58, 150), (34, 30, 38)
    cab = bat['lisa']
    r, g, b = rgb(cab)
    caraM = Lienzo(cab).mElipse(69, 41, 24, 20)
    pi = np.clip(paso(brillo(cab), 128, 158) * paso(r - b, 40, 70), 0, 1)
    pelo = np.clip(1 - pi, 0, 1) * (1 - suave(caraM, 1))
    pelo[:26] = 1; pelo[:, :33] = 1; pelo[:, 106:] = 1            # lacio: tapa las orejas
    cab = recolor(piel(cab, pi, (240, 190, 126), (232, 206, 198)), pelo, (42, 37, 48), 1.4)
    L = Lienzo(nitido(cab))
    L.im = rostro('darketa', L.im)
    hebra = tela(60, 164, morado, 42, .34, 3)
    for x0, x1 in ((89, 105), (49, 33)):                                                 # mechones morados: del copete al pelo suelto, por fuera de la cara
        s = 1 if x1 > x0 else -1
        L.pon(L.mPoli([(x0, 0), (x0 + 5 * s, 0), (x0 + 11 * s, 24), (x1 + 6 * s, 34), (x1 + 8 * s, 60), (x1 + 1 * s, 60), (x1, 34), (x0 + 5 * s, 24)]), hebra, .9)
    t = Lienzo(tela(68, 116, (42, 37, 47), 43, .22, 6))
    t.poli([(18, 0), (40, 0), (41, 14), (35, 20), (29, 17.5), (23, 20), (17, 14)], (236, 206, 196)); t.linea([(17, 14), (23, 20), (29, 17.5), (35, 20), (41, 14)], 1.6, morado)
    t.caja(18, 3.5, 40, 6.5, (28, 24, 30)); t.elipse(29, 8.4, 1.3, 1.6, (206, 208, 216)); t.linea([(29, 17.5), (29, 22)], .8, (120, 80, 100), .4)
    t.caja(24.5, 26, 33.5, 66, (58, 42, 68)); [t.linea(p, 1.1, (170, 108, 196)) for y in range(27, 60, 7) for p in ([(25, y), (33, y + 6)], [(33, y), (25, y + 6)])]
    [t.linea([(x, 22), (x + dx, 66)], 1, (76, 64, 86), .8) for x, dx in ((20, 1), (38, -1), (76, 2), (87, 0), (98, -2))]; t.caja(0, 62, 116, 68, (26, 22, 28)); [t.elipse(x, 65, 1, 1, (190, 190, 200)) for x in range(3, 116, 6)]
    br = Lienzo(tela(60, 44, (46, 40, 52), 45, .2, 5)); br.caja(0, 50, 44, 60, morado); br.linea([(0, 50), (44, 50)], 1.2, (186, 128, 210)); [br.linea([(x, 0), (x + 3, 49)], .8, (74, 62, 84), .6) for x in range(4, 44, 9)]
    fal = Lienzo(tela(40, 116, (44, 38, 50), 47, .30, 4)); fal.caja(0, 33, 116, 40, morado, .9); [fal.linea([(x, 32), (x + 2.5, 35), (x + 5, 32)], 1.1, (26, 22, 28)) for x in range(0, 116, 5)]
    med = Lienzo(tela(72, 56, (40, 34, 46), 49, .10)); [med.caja(0, y, 56, y + 5, (112, 56, 138)) for y in range(2, 72, 10)]; med.por(np.tile(1 - np.sin(np.linspace(0, np.pi * 2, 56)) ** 2, (72, 1)), (.86, .86, .88))
    zap = lambda im: Lienzo(recolor(im, todo(im), (44, 40, 48), 1.2))
    z = zap(T['trenzas']['zap']); z.caja(0, 15, 36, 20, (24, 22, 26)); [z.linea([(8, y), (24, y)], 1.2, (170, 172, 182)) for y in (4, 9)]
    zf = zap(T['trenzas']['zapF']); zf.caja(0, 16, 20, 20, (24, 22, 26)); [zf.linea([(4, y), (16, y)], 1.2, (170, 172, 182)) for y in (3, 8)]
    R['darketa'] = dict(cabeza=L.im, torso=t.im, brazo=br.im, pierna=med.im, fal=fal.im, zap=z.im, zapF=zf.im, mano=pintarMano((234, 206, 197)))
    M['darketa'] = dict(MARCAS['bata'], cab=dict(MARCAS['bata']['cab'], mel=[(.86, 5, 5, 4), (.72, 27, 20, 7)]))

    # Luchador: mascara inventada verde y oro, torso desnudo, cinturon, mallas, botas y capa corta.
    verde, oro, tono = (22, 116, 70), (228, 180, 54), (188, 126, 84)
    L = Lienzo(pol['cabeza'])
    base = tela(60, 164, verde, 51, .07, 9)
    ojos = [[(x + s * -8.5, 28.5), (x + s * -3, 25.5), (x + s * 6, 26), (x + s * 9.5, 23.5), (x + s * 8.5, 30), (x + s * 5, 35), (x + s * -3, 35.5)] for x, s in ((60.5, -1), (81.5, 1))]
    boca = [(60, 48), (65, 45.5), (76, 45.5), (81, 48), (80, 54), (75, 57), (66, 57), (61, 54)]
    hueco = np.maximum.reduce([L.mPoli(p) for p in ojos + [boca]])
    cara0 = piel(L.im, todo(L.im), (206, 150, 108), tono)
    L.im = base * (1 - hueco[..., None]) + cara0 * hueco[..., None]
    for x, s in ((60.5, -1), (81.5, 1)):
        L.elipse(x + s * 1.2, 30.8, 5, 2.9, (238, 232, 222)); L.elipse(x + s * .6, 30.9, 2.2, 2.6, (46, 30, 26)); L.linea([(x - s * 4, 28.6), (x + s * 6.5, 27.8)], 1.4, (48, 32, 28))
    L.linea([(65, 51.6), (76, 51.6)], 1.3, (112, 54, 46)); L.linea([(66.5, 53.4), (74.5, 53.4)], 1.5, (206, 122, 98)); L.linea([(63.5, 48), (77.5, 48)], 1.6, (72, 48, 40))
    for p in ojos + [boca]:
        L.linea(p + p[:2], 2.2, oro)
    L.poli([(69.3, 17), (72.7, 17), (74.5, 41), (71, 44), (67.5, 41)], oro)                               # franja de la nariz
    def estrella(L, x, y, r, color):
        L.poli([(x + r * (1 if i % 2 == 0 else .42) * np.sin(i * np.pi / 5), y - r * (1 if i % 2 == 0 else .42) * np.cos(i * np.pi / 5)) for i in range(10)], color)
    estrella(L, 71, 11.5, 6.4, oro)
    for s in (-1, 1):                                                                                      # llamas de las sienes a la oreja
        x = 71 + s * 22
        L.poli([(x, 25), (x + s * 20, 16), (x + s * 13, 25), (x + s * 26, 27), (x + s * 13, 32), (x + s * 19, 41), (x, 34)], oro)
    L.poli([(147, 4), (155, 4), (155, 56), (147, 56)], (18, 84, 54)); L.linea([(151, 4), (151, 56)], 1.4, (10, 48, 34))   # agujetas atras
    for y in range(7, 54, 6):
        L.linea([(147, y), (155, y + 5)], 1.3, (236, 232, 220)); L.linea([(155, y), (147, y + 5)], 1.3, (236, 232, 220))
    L.linea([(0, 58.6), (164, 58.6)], 2.4, oro)
    t = Lienzo(np.ones((68, 116, 3)) * tono * (1 + .03 * ruido(68, 116, 9, 52))[..., None])
    luzS = lambda x, y, rx, ry, k: t.por(suave(t.mElipse(x, y, rx, ry), 2), k)
    raya = lambda pts, k, a=1.4: t.por(suave(t.mLinea(pts, a), 1), k)
    for s in (-1, 1):
        e = lambda x: 29 + s * x
        luzS(e(7), 26, 6.5, 6.5, 1.17); raya([(e(1), 33), (e(6), 36.5), (e(12), 34.5), (e(15), 29)], .55, 2); raya([(e(2), 13), (e(12), 10)], .74); luzS(e(3.4), 42.5, 2.3, 2.4, 1.13); luzS(e(3.4), 48.5, 2.3, 2.4, 1.12)
        raya([(e(14), 38), (e(10), 47), (e(8.5), 57)], .72); t.elipse(e(8.5), 31, 1.1, .9, (120, 70, 52))
        e = lambda x: 87 + s * x
        luzS(e(8), 24, 6, 7, 1.13); raya([(e(12), 17), (e(9), 28), (e(2.5), 33)], .66, 1.8); raya([(e(16), 32), (e(11), 45), (e(5), 57)], .70, 1.8); luzS(e(4), 47, 2.6, 8, 1.10)
    raya([(29, 19), (29, 56)], .66); raya([(24, 39.5), (34, 39.5)], .74); raya([(24, 45.5), (34, 45.5)], .76); raya([(24.5, 51.5), (33.5, 51.5)], .78); raya([(87, 12), (87, 58)], .62, 1.8)
    t.caja(0, 57, 116, 68, (34, 30, 32)); t.linea([(0, 57.6), (116, 57.6)], 1.2, oro); t.linea([(0, 67), (116, 67)], 1.4, oro)
    t.elipse(29, 62, 8.5, 6.4, oro); t.elipse(29, 62, 6.6, 4.8, (250, 222, 120)); estrella(t, 29, 62.4, 4.8, (170, 116, 24)); [t.poli([(x - 4, 59.4), (x + 4, 59.4), (x + 4, 65), (x - 4, 65)], oro) for x in (12.5, 45.5, 60, 114)]
    br = Lienzo(np.ones((60, 44, 3)) * tono * (1 + .03 * ruido(60, 44, 8, 53))[..., None])
    br.por(suave(br.mElipse(22, 13, 9, 9), 2), 1.13); br.por(suave(br.mLinea([(8, 24), (22, 27), (36, 24)], 2), 1), .78); br.por(suave(br.mElipse(12, 22, 4, 7), 2), 1.09); br.por(suave(br.mLinea([(14, 34), (30, 36)], 1.6), 1), .82)
    br.caja(0, 46, 44, 60, verde); br.linea([(0, 46.6), (44, 46.6)], 1.8, oro); br.linea([(0, 59), (44, 59)], 1.6, oro)
    ma = recolor(ven['pierna'], todo(ven['pierna']), verde, .6)
    ma = Lienzo(ma); ma.linea([(28, 0), (28, 44)], 5, oro); ma.linea([(28, 0), (28, 44)], 2, (246, 236, 208))
    ma.im[43:] = tela(29, 56, (236, 228, 208), 55, .07); ma.linea([(0, 43.5), (56, 43.5)], 3, oro); ma.linea([(28, 45), (28, 72)], 3, oro)
    [ma.linea(p, 1.1, (120, 40, 36)) for y in range(47, 70, 5) for p in ([(10.5, y), (15.5, y + 4)], [(15.5, y), (10.5, y + 4)])]
    bota = lambda im: recolor(im, todo(im), (232, 224, 204), .6)
    ca = Lienzo(tela(36, 36, (26, 128, 78), 56, .16, 4)); estrella(ca, 18, 18.5, 14, (14, 78, 48)); estrella(ca, 18, 18, 12, oro); estrella(ca, 18, 18, 6, (250, 222, 120)); ca.linea([(0, 0), (0, 36), (36, 36), (36, 0)], 5, oro)
    R['luchador'] = dict(cabeza=L.im, coronilla=np.array(base[:24, 60:84]), torso=t.im, brazo=br.im, pierna=ma.im, zap=bota(pro['zap']), zapF=bota(pro['zapF']), capa=ca.im, mano=pintarMano(tono))
    M['luchador'] = MARCAS['policia']

    # Lazaro: levita, chaleco, corbata y banda roja. La cara sale de su propio dibujo.
    negro = (70, 67, 76)
    md = T['paramedico']
    cab = rostroLazaro(md['cabeza'], MARCAS['paramedico'])
    t = Lienzo(recolor(pro['torso'], todo(pro['torso']), negro, .55, 7, (.72, 1.25)))
    t.poli([(20, 0), (38, 0), (39, 14), (34, 40), (36, 68), (22, 68), (24, 40), (19, 14)], (44, 42, 50))                      # chaleco
    t.poli([(20.5, 0), (37.5, 0), (34.5, 13), (29, 23), (23.5, 13)], (232, 230, 226)); t.poli([(27.2, 3), (30.8, 3), (31.6, 22), (29, 25), (26.4, 22)], (30, 28, 34))
    t.pon(t.mPoli([(18, 12), (24, 10), (39, 40), (37.5, 52), (31, 44)]) * (1 - t.mPoli([(27.2, 3), (30.8, 3), (31.6, 15), (26.4, 15)])), (184, 34, 40)); t.linea([(20.5, 13), (36.5, 48)], 1.1, (222, 80, 72), .7)
    for s in (-1, 1):
        t.linea([(29 + s * 9, 0), (29 + s * 10.5, 14), (29 + s * 5.5, 40), (29 + s * 7.5, 68)], 1.8, (100, 96, 108)); t.linea([(29 + s * 11.5, 10), (29 + s * 15, 17), (29 + s * 9.5, 25)], 1, (44, 42, 50), .9)   # solapas
    [t.elipse(29, y, .9, .9, (196, 170, 96)) for y in (50, 57, 64)]
    t.linea([(87, 6), (87, 68)], 1.2, (44, 42, 50)); t.linea([(71, 52), (103, 52)], 1.2, (46, 44, 52)); t.linea([(77, 4), (74, 30), (80, 52)], 1, (50, 48, 56), .8); t.linea([(97, 4), (100, 30), (94, 52)], 1, (50, 48, 56), .8); [t.elipse(x, 55.5, 1.2, 1.2, (150, 144, 156)) for x in (82, 92)]
    t.poli([(79, 0), (95, 0), (94, 5), (80, 5)], (58, 56, 64))
    fa = Lienzo(tela(40, 116, negro, 58, .20, 5)); fa.linea([(87, 0), (87, 40)], 1.6, (40, 38, 46)); fa.linea([(0, 38.8), (116, 38.8)], 1.4, (46, 44, 52)); [fa.linea([(x, 0), (x, 40)], 1.6, (98, 94, 106)) for x in (24, 34)]
    br = Lienzo(recolor(pro['brazo'], todo(pro['brazo']), negro, .7, 7, (.72, 1.25))); br.caja(0, 55.6, 44, 60, (232, 230, 226)); br.linea([(0, 55), (44, 55)], 1.2, (40, 38, 46))
    osc = lambda im: recolor(im, todo(im), (44, 41, 48), 1.1)
    pv = recolor(pro['pierna'], todo(pro['pierna']), (62, 59, 68), .7, 7, (.72, 1.25))
    R['lazaro'] = dict(cabeza=cab, torso=t.im, fal=fa.im, brazo=br.im, pierna=pv, zap=osc(pro['zap']), zapF=osc(pro['zapF']), mano=pintarMano((224, 160, 122)))
    M['lazaro'] = MARCAS['paramedico']
    for n, filas in (('abuelo', (44, 58)), ('taquero', (44, 58)), ('senora', (44, 58)), ('luchador', (31, 38))):     # manga corta: la mano sigue el tono del brazo
        R[n]['mano'] = pintarMano(np.median(R[n]['brazo'][slice(*filas), 6:38].reshape(-1, 3), axis=0))
    return R, M


def rostroLazaro(tira, m):
    """Cabeza de Lazaro de su unico dibujo, que esta de tres cuartos: se desenrolla el lado que se ve y se refleja al otro.
    `tira` y m = la cabeza (nuca y forma) en la que se pone."""
    x0, y0 = 100, 72
    im = Image.open(os.path.join(SPR, 'PLAYER', 'lazaroIdle', 'lazaro_i_1.webp')).convert('RGBA').crop((x0, y0, 232, 200))
    src = suave(limpiar(im, 0), 1)
    c = m['cab']
    P, D = verticesCabeza(c, m['eje'])
    tm = alturas(c)
    h, w = tira.shape[:2]
    d, bien = hornear(w, h, trapecios(COL_CABEZA, anchosFaceta(P)), [[(t - tm[0]) / (tm[4] - tm[0])] * len(SEC_CABEZA) for t in tm], D)
    a = grado(d[..., 6])
    t = np.arange(h)[:, None] / (h - 1) * (tm[4] - tm[0]) + tm[0]
    g = np.interp(a, [0, 17, 31, 45, 90, 125], [0, 26, 37, 47, 84, 118])                  # angulo en la malla -> angulo en el dibujo
    abajo = np.interp(a, [0, 25, 36, 47, 90, 125], [0, 27, 37, 47, 84, 118])              # el bigote se ensancha
    k = paso(np.broadcast_to(t, a.shape), .64, .72)
    x = 166.3 + 35 * np.sin(np.radians(33.5 - g * (1 - k) - abajo * k))
    y = 83 + 94 * np.interp(t, [0, .45, .60, .757, .92, 1], [0.02, .42, .556, .69, .85, .97])
    T = muestra(src, x - x0, y - y0)
    T = T + (T - suave(T, 2)) * .5
    pelo = recolor(tira, np.ones((h, w)), (50, 44, 48), .9, 7, (.6, 1.5))
    k = np.maximum(paso(a, 100, 122), np.broadcast_to(1 - paso(t, .10, .2), a.shape))[..., None]
    T = T * (1 - k) + pelo * k
    cuello = paso(a, 104, 116) * paso(t, .80, .84)
    T = T * (1 - cuello[..., None]) + np.array((66, 63, 72.)) * cuello[..., None]
    return rellenar(np.clip(T, 0, 255), bien)


def pintarGato():
    """Gato callejero gris atigrado, con panza y patas blancas, ojos amarillos y nariz rosa (los colores de su sprite)."""
    gris, raya, blanco = (124, 121, 128), (66, 63, 70), (232, 228, 222)
    pelaje = lambda h, w, sem: np.asarray(gris, float) * (1 + .10 * ruido(h, w, 5, sem) + .06 * ruido(h, w, 1.5, sem + 1))[..., None]
    lomo = Lienzo(pelaje(44, 48, 71))                                                      # u: panza - costado - lomo - costado - panza; v: pecho - cola
    lomo.linea([(24, 0), (24, 44)], 3.4, raya, .9)
    for y in (8, 15, 22, 29, 36):
        for s in (-1, 1):
            lomo.linea([(24, y), (24 + s * 7, y + 1.5), (24 + s * 14, y - 1)], 2.2, raya, .85)
    for x in (0, 48):
        lomo.pon(suave(lomo.mElipse(x, 20, 8, 30), 1), blanco)
    lomo.pon(suave(lomo.mElipse(0, 0, 12, 9), 1), blanco); lomo.pon(suave(lomo.mElipse(48, 0, 12, 9), 1), blanco)
    c = Lienzo(pelaje(28, 32, 73))
    for x, y in ((16, 7), (12, 7.5), (20, 7.5)):
        c.linea([(x, 0), (x + (x - 16) * .1, y)], 1.5, raya, .9)
    for s in (-1, 1):
        c.linea([(16 + s * 9, 16), (16 + s * 16, 14)], 1.4, raya, .8); c.linea([(16 + s * 9, 19), (16 + s * 16, 19.5)], 1.4, raya, .8)
    c.pon(suave(c.mElipse(16, 21.5, 6.5, 5), 1), blanco); c.pon(suave(c.mElipse(16, 28, 9, 5), 1), blanco)
    for s in (-1, 1):
        x = 16 + s * 6.4
        c.elipse(x, 13, 3.6, 3.1, (40, 36, 38)); c.elipse(x, 13, 2.8, 2.5, (240, 204, 52)); c.elipse(x, 13, .8, 2.3, (20, 18, 20))
    c.poli([(14, 17.2), (18, 17.2), (16, 19.6)], (226, 128, 138)); c.linea([(16, 19.6), (16, 21.4), (13.4, 22.6)], .9, (110, 90, 92)); c.linea([(16, 21.4), (18.6, 22.6)], .9, (110, 90, 92))
    o = Lienzo(pelaje(16, 12, 75)); o.poli([(2.5, 16), (6, 4), (9.5, 16)], (214, 142, 142))
    p = Lienzo(pelaje(28, 16, 76)); [p.linea([(0, y), (16, y + 1)], 1.8, raya, .8) for y in (4, 9, 14)]; p.pon(np.tile(paso(np.arange(28), 17, 20)[:, None], (1, 16)), blanco)
    q = Lienzo(pelaje(28, 12, 77)); [q.linea([(0, y), (12, y)], 2.4, raya, .9) for y in (5, 11, 17)]; q.pon(np.tile(paso(np.arange(28), 20, 22)[:, None], (1, 12)), (48, 45, 52))
    return dict(lomo=lomo.im, cara=c.im, oreja=o.im, pata=p.im, cola=q.im)


# ── Acomodo y escritura ──────────────────────────────────────────────────────
def acomodar(piezas, lado=LADO, r=4):
    """Acomodo por linea de horizonte en una rejilla de 4 px: piezas = [(clave, imagen)], de la mas alta a la mas baja."""
    n = lado // r
    hoja = np.zeros((lado, lado, 3))
    ocupado = np.zeros((lado, lado), bool)
    cielo = np.zeros(n, int)
    lugar = {}
    for k, im in sorted(piezas, key=lambda p: (-p[1].shape[0], -p[1].shape[1], str(p[0]))):
        assert im.shape[0] % r == 0 and im.shape[1] % r == 0, (k, im.shape)
        h, w = im.shape[0] // r, im.shape[1] // r
        ys = [int(cielo[x:x + w].max()) for x in range(n - w + 1)]
        x = int(np.argmin(ys))
        y = ys[x]
        if y + h > n:
            raise SystemExit(f'La hoja de {lado} no alcanza: {k}')
        cielo[x:x + w] = y + h
        x, y = x * r, y * r
        hoja[y:y + h * r, x:x + w * r] = im
        ocupado[y:y + h * r, x:x + w * r] = True
        lugar[k] = [x, y, w * r, h * r]
    return hoja, ocupado, lugar


def cuantizar(rgb):
    """15 bits como la PS1 (5 por canal)."""
    return np.round(np.clip(rgb, 0, 255) / 255 * 31) * 255 / 31


def guardar(ruta, im, **k):
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    t = ruta + '.tmp' + os.path.splitext(ruta)[1]
    im.save(t, **k)
    os.replace(t, ruta)


def geometria(m):
    """La cabeza para la malla, en alturas de cabeza: v y puntos [x, y hacia abajo, z] de cada anillo, y las u de cada faceta."""
    c = m['cab']
    P, _ = verticesCabeza(c, m['eje'])
    alto, tm = c['F'][1] - c['F'][0], alturas(c)
    corto = lambda x: round(float(x), 5)
    return dict(v=[corto((t - tm[0]) / (tm[4] - tm[0])) for t in tm], t=[corto(t) for t in tm], melena='melena' in c,
                p=[[[corto(x / alto) for x in p] for p in f] for f in P],
                u=[[[corto(x) for x in p] for p in f] for f in trapecios(COL_CABEZA, anchosFaceta(P))])


def pintarTrenza(pelo=(58, 42, 40), liga=(196, 58, 92)):
    """Trenza de tres cabos: gajos en V encontrados, con liga y mechon al final."""
    h, w = 40, 12
    y, x = np.mgrid[0:h, 0:w] + .5
    c = (x - w / 2) / (w / 2)
    f = ((y + np.abs(c) * 3.4) / 5.2 + (c > 0) * .5) % 1                                  # cada lado va medio gajo desfasado
    k = .62 + .85 * np.sin(np.pi * f) ** .8 - .30 * np.abs(c) ** 3 - .35 * np.exp(-(c / .13) ** 2)
    T = np.asarray(pelo, float) * k[..., None]
    T[33:36] = np.asarray(liga, float) * (1.1 - .4 * np.abs(c[33:36]))[..., None]
    T[36:] = np.asarray(pelo, float) * (.8 + .5 * (np.round(x[36:]) % 3 == 0))[..., None]
    return np.clip(T, 0, 255)


def pintarMochila(tono, tipo, metal=(196, 190, 180), sem=80, botella=False):
    """Mochila vuelta a dibujar con los colores del sprite (es lo que mas se ve del jugador): cara de atras 48x60 y costado
    20x60. tipo = cierre, tapa, placa, reflejante o chaleco. Las 7 filas de arriba son el canto de arriba."""
    h, w, t = 60, 48, np.asarray(tono, float)
    osc, cla = t * .50, np.clip(t * 1.32 + 10, 0, 255)
    y, x = np.mgrid[0:h, 0:w] + .5
    L = Lienzo(tela(h, w, t, sem, .07, 6) * (1.10 - .24 * paso(y, 6, h) - .20 * paso(np.abs(x - 24), 15, 24))[..., None])
    L.por((y < 7) * 1.0, 1.08)
    L.linea([(0, 7.3), (48, 7.3)], 1.2, osc, .8)
    L.linea([(2, 8.7), (46, 8.7)], .9, cla, .7)
    for s in (-1, 1):                                       # costuras de los lados
        L.linea([(24 + s * 20, 8), (24 + s * 21, 60)], 1.1, osc, .75)
        L.linea([(24 + s * 18.8, 9), (24 + s * 19.8, 60)], .8, cla, .45)

    def bolsillo(x0, y0, x1, y1):
        L.caja(x0 - 1, y0 + 1, x1 + 1, y1 + 2, osc, .6).caja(x0, y0, x1, y1, np.clip(t * 1.10, 0, 255))
        L.linea([(x0, y0), (x1, y0), (x1, y1), (x0, y1), (x0, y0)], 1, osc, .85)
        L.linea([(x0 + 1.5, y0 + 3.6), (x1 - 1.5, y0 + 3.6)], 1.5, osc)
        L.linea([(x0 + 1.5, y0 + 2.2), (x1 - 1.5, y0 + 2.2)], .8, cla, .9)
        L.caja(x1 - 5.4, y0 + 3, x1 - 3.4, y0 + 7, metal)

    if tipo == 'chaleco':
        for y0 in (28, 34, 40, 46):
            L.linea([(5, y0), (43, y0)], 2.2, t * .74)
            L.linea([(5, y0 - 1.5), (43, y0 - 1.5)], .7, cla, .6)
            for x0 in range(9, 44, 6):
                L.linea([(x0, y0 - 1), (x0, y0 + 1)], .8, osc, .8)
        L.caja(7, 12, 41, 23, (34, 36, 44))
        L.linea([(7, 12), (41, 12), (41, 23), (7, 23), (7, 12)], .8, cla, .5)
        L.letras(11, 15, 'POLICIA', (232, 234, 238))
        L.caja(4, 51, 44, 60, t * .72)
    elif tipo == 'tapa':
        bolsillo(9, 39, 39, 56)
        q = [(4, 7.5), (44, 7.5), (44, 25), (39, 30), (9, 30), (4, 25)]
        L.poli([(a, b + 2) for a, b in q], osc, .65).poli(q, np.clip(t * 1.14, 0, 255))
        L.linea(q[2:] + q[:1], 1.1, osc)
        L.linea([(6, 24.5), (10, 28.4), (38, 28.4), (42, 24.5)], .8, cla, .7)
        for x0 in (14, 34):
            L.linea([(x0, 8), (x0, 38)], 3.6, t * .66)
            L.caja(x0 - 2.6, 25, x0 + 2.6, 30, metal).caja(x0 - 1.1, 26.4, x0 + 1.1, 28.6, osc)
    else:
        arco = curva([(8, 34), (8, 19), (12, 13), (24, 11), (36, 13), (40, 19), (40, 34)])
        L.linea(arco, 2.4, osc).linea(arco, .7, cla, .8)
        L.caja(38.8, 31, 41.2, 36, metal)
        bolsillo(9, 39, 39, 56)
        if tipo == 'placa':
            L.caja(11, 24, 37, 33.5, t * .60).caja(12, 24.6, 36, 32.4, np.clip(t * 1.24, 0, 255))
            for x0 in (15.5, 32.5):
                L.elipse(x0, 28.5, 1.5, 1.5, metal)
        if tipo == 'reflejante':
            for x0 in (13, 35):
                L.caja(x0 - 1.6, 20, x0 + 1.6, 35, (224, 230, 228)).linea([(x0 - 1.6, 27), (x0 + 1.6, 27)], .7, (150, 160, 160))
    L.linea(curva([(17, 7), (18.5, 2.4), (24, 1.4), (29.5, 2.4), (31, 7)]), 2.2, osc)                  # asa
    # costado: a la izquierda lo de afuera, a la derecha lo pegado a la espalda
    C = Lienzo(tela(h, 20, t * .92, sem + 1, .07, 6) * (1.06 - .22 * paso(y[:, :20], 6, h) - .18 * paso(x[:, :20], 8, 20))[..., None])
    C.linea([(7, 0), (7, 60)], 1.1, osc, .8).linea([(8.3, 0), (8.3, 60)], .7, cla, .5)
    if tipo != 'chaleco':
        if botella:
            C.caja(6.5, 21, 14.5, 44, (168, 192, 204)).caja(8, 22, 10, 44, (222, 234, 240)).caja(8, 16.5, 13, 21.5, (62, 92, 132)).caja(6.5, 30, 14.5, 34, (238, 242, 244))
        C.caja(3, 38, 18, 57, t * 1.02).linea([(3, 38), (18, 38)], 1.8, osc).linea([(3, 36.8), (18, 36.8)], .7, cla, .7).linea([(3, 38), (3, 57), (18, 57), (18, 38)], .8, osc, .8)
    return np.clip(L.im, 0, 255), np.clip(C.im, 0, 255)


def pintarBolsa(tono, tipo='solapa', metal=(206, 172, 92), sem=90):
    """Bolsa al costado (32x28): de solapa con hebilla, portafolio o botiquin."""
    h, w, t = 28, 32, np.asarray(tono, float)
    osc, cla = t * .50, np.clip(t * 1.32 + 10, 0, 255)
    y, x = np.mgrid[0:h, 0:w] + .5
    L = Lienzo(tela(h, w, t, sem, .08, 6) * (1.06 - .28 * paso(y, 4, h) - .14 * paso(np.abs(x - 16), 11, 16))[..., None])
    if tipo == 'solapa':
        q = [(1, 1), (31, 1), (31, 14), (26.5, 18.5), (5.5, 18.5), (1, 14)]
        L.poli([(a, b + 1.8) for a, b in q], osc, .7).poli(q, np.clip(t * 1.13, 0, 255)).linea(q + q[:1], 1, osc)
        L.linea([(2.8, 3), (2.8, 13.4), (6.3, 16.8), (25.7, 16.8), (29.2, 13.4), (29.2, 3)], .7, cla, .8)      # pespunte
        L.linea([(16, 9), (16, 17)], 3.4, t * .70).caja(13.4, 15, 18.6, 20.6, metal).caja(15, 16.6, 17, 19, osc)
    elif tipo == 'portafolio':
        L.caja(0, 0, 32, 3, osc).linea(curva([(11, 3), (12, .8), (20, .8), (21, 3)]), 1.6, t * 1.2)
        L.linea([(0, 12), (32, 12)], 1.5, osc).linea([(0, 10.7), (32, 10.7)], .8, cla, .8)
        for x0 in (8, 24):
            L.caja(x0 - 2, 10, x0 + 2, 15, metal).caja(x0 - .8, 12, x0 + .8, 14, osc)
        L.linea([(.7, 3), (.7, 27.4), (31.3, 27.4), (31.3, 3)], 1.3, t * .66)
    else:
        L.caja(0, 13, 32, 18.5, (232, 232, 228)).linea([(0, 13), (32, 13)], .7, osc, .6).linea([(0, 18.7), (32, 18.7)], .8, osc, .7)
        L.linea([(0, 6), (32, 6)], 1.3, osc).linea([(0, 4.8), (32, 4.8)], .7, cla, .8).caja(21, 5, 23, 9, metal)
        L.linea(curva([(10, 4), (11, 1), (21, 1), (22, 4)]), 1.8, (54, 50, 52))
    return np.clip(L.im, 0, 255)


# mochila: (tono, tipo, herrajes, botella al costado); bolsa: (tono, tipo, herrajes)
MOCHILAS = {
    'escomboy': ((92, 76, 92), 'cierre', (206, 198, 176), False), 'escomgirl': ((82, 80, 74), 'placa', (212, 208, 196), False),
    'estudiante': ((134, 108, 74), 'tapa', (186, 178, 160), True), 'alumno_rojo': ((92, 88, 82), 'tapa', (188, 186, 180), False),
    'alumna_verde': ((166, 134, 92), 'tapa', (104, 78, 52), False), 'atleta': ((116, 98, 94), 'reflejante', (210, 206, 200), True),
    'lentes': ((104, 106, 118), 'tapa', (222, 142, 62), False), 'policia': ((72, 74, 82), 'chaleco', (120, 120, 126), False),
    'zombi_alumno': ((112, 104, 84), 'tapa', (150, 142, 122), False),
}
BOLSAS = {'profesor': ((112, 74, 54), 'portafolio', (216, 184, 96)), 'trenzas': ((182, 146, 98), 'solapa', (214, 190, 130)), 'bata': ((72, 64, 66), 'solapa', (178, 172, 166)),
          'profesora': ((128, 80, 50), 'solapa', (218, 184, 96)), 'paramedico': ((178, 46, 44), 'botiquin', (206, 204, 198))}


def capucha(L, tono, x=87, ancho=20.5, baja=30):
    """Capucha doblada sobre la espalda (tira del torso)."""
    t = np.asarray(tono, float)
    orilla = curva([(x - ancho, 0), (x - ancho * .82, baja * .46), (x - ancho * .46, baja * .84), (x, baja), (x + ancho * .46, baja * .84), (x + ancho * .82, baja * .46), (x + ancho, 0)])
    m = L.mPoli(orilla)
    L.por(suave(L.mPoli([(q[0], q[1] + 2.4) for q in orilla]), 2) * (1 - m), .72)          # sombra que echa sobre la espalda
    L.pon(m, t[None, None] * (1.10 - .16 * paso(np.arange(L.h), baja * .45, baja))[:, None, None])
    L.linea(orilla, 1.3, t * .55, .9)
    L.linea(curva([(x - ancho * .62, 2), (x - ancho * .40, baja * .44), (x, baja * .62), (x + ancho * .40, baja * .44), (x + ancho * .62, 2)]), 1.6, t * .68, .7)
    return L


def limpiarEspaldas(T):
    """Lo que en el sprite va pintado de espaldas y en 3D ya es malla (trenzas y bolsas) se borra de la ropa."""
    # trenzas: la capucha limpia, y la correa que cruza hasta la bolsa
    t = T['trenzas']['torso']
    tono = np.median(t[40:56, 96:112].reshape(-1, 3), axis=0)
    m = np.zeros(t.shape[:2]); m[:, 60:115] = 1
    L = Lienzo(t).pon(suave(m, 2), tela(68, 116, tono * 1.08, 71, .16))
    L.linea([(60, 10), (74, 36), (89, 62), (93, 70)], 5.4, (104, 74, 50)); L.linea([(60, 10), (74, 36), (89, 62), (93, 70)], 3.9, (184, 148, 102))
    capucha(L, tono * 1.10)
    L.por(paso(np.arange(68), 58, 67)[:, None] * m, .78)
    T['trenzas']['torso'] = L.im
    # bata: la bolsa va aparte; en la tela queda bata lisa
    f = T['bata']['fal']
    m = np.zeros(f.shape[:2]); m[:, :15] = 1; m[:, 93:] = 1
    f = rellenar(f, ~((maximo(((brillo(f) < 168) * m)[..., None], 2)[..., 0]) > 0), 60)
    f = Lienzo(f * (1 - m[..., None]) + suave(f, 2) * m[..., None])
    f.linea([(100, -7), (119, 10)], 6, (62, 56, 54))                                      # la correa sigue hasta la bolsa
    T['bata']['fal'] = f.im
    t = T['bata']['torso']
    m = np.zeros(t.shape[:2]); m[59:, 104:] = 1
    T['bata']['torso'] = rellenar(t, ~((maximo(((brillo(t) < 150) * m)[..., None], 1)[..., 0]) > 0), 60)
    # vendedor: cuello de la camisa doblado y, abajo, el tirante del mandil
    t = Lienzo(T['vendedor']['torso'])
    tono = np.median(t.im[26:40, 76:98].reshape(-1, 3), axis=0)
    m = np.zeros((68, 116)); m[:24, 60:114] = 1
    t.pon(suave(m, 1), tela(68, 116, tono, 73, .06))
    c = curva([(58, 3), (67, 5), (78, 7.4), (87, 8.6), (96, 7.4), (107, 5), (116, 3)])
    t.linea([(x, y + 2.2) for x, y in c], 4, tono * .80, .7); t.linea([(x, y + 1.2) for x, y in c], 2, (52, 88, 80))
    t.poli([(58, 0)] + c + [(116, 0)], np.clip(tono * 1.09, 0, 255)); t.linea(c, .9, tono * .70)
    T['vendedor']['torso'] = t.im


def pintarExtras(T):
    """Piezas que en el sprite salen de lado o a medias: sombrero de Prankedy y escudo del granadero."""
    limpiarEspaldas(T)
    for i, (n, (tono, tipo, metal, botella)) in enumerate(MOCHILAS.items()):
        T[n]['moc'], T[n]['mocL'] = pintarMochila(tono, tipo, metal, 80 + 3 * i, botella)
    for y, x, r in ((22, 31, 4.5), (46, 14, 3.6)):                                       # la del alumno zombi, rota y manchada
        L = Lienzo(T['zombi_alumno']['moc'])
        L.elipse(x, y, r * 1.5, r, (92, 38, 32), .55).elipse(x + 1, y + .5, r * .8, r * .5, (34, 28, 26))
        T['zombi_alumno']['moc'] = L.im
    for i, (n, (tono, tipo, metal)) in enumerate(BOLSAS.items()):
        T[n]['bol'] = pintarBolsa(tono, tipo, metal, 120 + 3 * i)
    r = np.hypot(*np.mgrid[-1:1:24j, -1:1:24j])
    T['prankedy']['ala'] = tela(24, 24, (62, 58, 56), 61, .05) * (1 + .35 * paso(r, .82, .98) - .25 * np.exp(-((r - .6) / .12) ** 2))[..., None]
    copa = Lienzo(tela(20, 64, (58, 54, 52), 62, .10, 9))
    y, x = np.mgrid[0:20, 0:64]
    copa.im[13:19] = np.where((((x // 2) + (y // 2)) % 2 == 0)[..., None], (228, 226, 218), (36, 33, 33))[13:19]
    copa.im[19] = (40, 37, 36)
    T['prankedy']['copa'] = copa.im
    e = Lienzo(np.ones((44, 32, 3)) * (150, 166, 178) * (1 + .10 * ruido(44, 32, 9, 63))[..., None])
    e.poli([(3, 26), (22, 2), (29, 2), (3, 34)], (206, 218, 226), .55); e.poli([(12, 42), (29, 20), (29, 26), (17, 42)], (206, 218, 226), .4)
    e.caja(1, 17, 31, 26, (34, 40, 58))
    atras = Lienzo(e.im * .92)                          # por detras: sin letras (saldrian al reves), con la almohadilla del brazo
    atras.caja(8, 13, 24, 30, (58, 62, 72)); atras.caja(10, 15, 22, 28, (40, 43, 52)); atras.caja(8, 20, 24, 23, (24, 26, 32))
    e.letras(2, 19, 'POLICIA', (238, 240, 244))
    for q, n in ((e, 'escudo'), (atras, 'escudoR')):
        q.linea([(0, 0), (32, 0), (32, 44), (0, 44), (0, 0)], 4, (44, 48, 56))
        T['granadero'][n] = q.im
    # halo azul en el que flota el robot
    v = (np.arange(16) / 15)[:, None, None]
    T['robot']['halo'] = np.ones((16, 8, 1)) * np.where(v < .45, np.array((210, 255, 255)) * (1 - v / .45) + np.array((30, 214, 250)) * (v / .45), np.array((30, 214, 250)) * (1 - (v - .45) / .55) + np.array((18, 92, 196)) * ((v - .45) / .55))
    T['trenzas']['trenza'] = pintarTrenza()
    T['gato'] = pintarGato()


def fuenteDe(n):
    """La fuente (sprite) de donde sale la cabeza de n."""
    return Fuente(n if n in MARCAS else BASES[n])


BASES = dict(abuelo='vendedor', obrero='alumno_rojo', taquero='evacuado', senora='trenzas', darketa='bata', luchador='policia', lazaro='paramedico')


def principal():
    FU = {n: Fuente(n) for n in MARCAS}
    todo = {n: f.partes() for n, f in FU.items()}
    pintarExtras(todo)
    nuevos, marcas = derivar(todo, FU)
    marcas = {**MARCAS, **marcas}
    for n, p in nuevos.items():
        p['coronilla'] = p['coronilla'] if n in ('luchador', 'taquero') else coronilla(p['cabeza'], anchosFaceta(verticesCabeza(marcas[n]['cab'], marcas[n]['eje'])[0])[0])
    todo.update(nuevos)
    for p in todo.values():
        p.pop('lisa', None)                             # solo servia para tenir
    # las piezas iguales (misma mano, mismo zapato...) se guardan una sola vez
    unicas, clave = {}, {}
    for n, p in todo.items():
        for k, im in p.items():
            h = cuantizar(im).astype(np.uint8).tobytes() + bytes(str(im.shape), 'ascii')
            clave[(n, k)] = unicas.setdefault(h, ((n, k), im))[0]
    hoja, ocupado, lugar = acomodar(list(unicas.values()))
    hoja[~ocupado] = hoja[ocupado].mean(axis=0)        # el hueco lleva el color medio, por si un mipmap lejano lo alcanza
    hoja = cuantizar(hoja)
    rgba = np.dstack([hoja, np.full(hoja.shape[:2], 255.0)]).round().astype(np.uint8)
    im = Image.fromarray(rgba, 'RGBA')
    guardar(os.path.join(SALIDA, 'personajes.png'), im)
    guardar(DESTINO, im, quality=92, method=6)  # con pérdida: 283 KB menos en la tienda y no se nota
    uv = {n: dict(p={k: lugar[clave[(n, k)]] for k in p}, cabeza=geometria(marcas[n]) if n in marcas else None) for n, p in todo.items()}
    with open(os.path.join(SALIDA, 'personajes_uv.json'), 'w', encoding='utf8') as f:
        json.dump(dict(lado=LADO, personajes=uv, vt=VT, alza=[ALZA[q[2]] for q in SEC_CUERPO], uTorso=[[[float(x) for x in p] for p in f] for f in trapecios(COL_TORSO, RHO_TORSO)], cols=dict(cabeza=COL_CABEZA, torso=COL_TORSO, pierna=COL_PIERNA, brazo=COL_BRAZO, base=COL_BASE)), f)
    print(f'personajes.webp: {os.path.getsize(DESTINO) / 1024:.0f} KB, ocupado {ocupado.mean() * 100:.0f} %')


if __name__ == '__main__':
    principal()
