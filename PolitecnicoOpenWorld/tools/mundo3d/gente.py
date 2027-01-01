# Gente del mundo 3D a partir de las hojas de GPT (fuentes_gpt/02/T08/gente_*.png: frente, perfil derecho y espalda).
# Mide cada hoja sola (barbilla, hombros, manos, cruz, costura del brazo...), arma un cuerpo que sigue la silueta y
# desenrolla las tres vistas sobre él. Mismo esqueleto de 10 huesos que personajes.py, de donde salen los pinceles.
# Uso:  python gente.py [--solo a,b] [--marcas]   (escribe gente.webp y salida/gente.json)
#       node gente.mjs [--hojas]                  (escribe gente.p3d y las vistas previas)
#       python gente.py --revisar [--solo a,b]    (pega las vistas previas junto a la hoja original)
# Una hoja nueva entra sola con volver a correrlo. Lo que no se puede medir va en FICHAS.
import glob
import json
import os
import re
import sys
from concurrent.futures import ProcessPoolExecutor

import numpy as np
from PIL import Image, ImageDraw

import personajes as P
from personajes import acumula, brillo, muestra, nitido, paso, suave

AQUI = os.path.dirname(os.path.abspath(__file__))
HOJAS = os.path.join(AQUI, 'fuentes_gpt', '02', 'T08')
SALIDA = os.path.join(AQUI, 'salida')
DESTINO = os.path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D', 'gente.webp')
LADO = 2048
CALIDAD = 88

# ── Fichas ───────────────────────────────────────────────────────────────────
# Reglas por palabra del nombre: (expresion, datos). Se aplican todas en orden y al final la ficha propia.
# alto = metros sin sombrero ni peinado; tela = 'falda' (tubo cerrado: falda, vestido, bata, abrigo) o 'mandil' (solo al frente).
REGLAS = [
    ('', dict(rol='peaton', alto=1.76, panel=9)),
    (r'mujer|profesora|taquera|tamalera|vendedora|barrendera|repartidora|paramedica|enfermera|secretaria|ejecutiva|senora|ama_casa|mama|cumbiera|luchadora|corredora|monja|artista', dict(alto=1.68)),
    (r'abuela', dict(alto=1.60)), (r'abuelo', dict(alto=1.68)), (r'^nin[oa]_', dict(alto=1.28, rol='nino')),
    (r'estudiante', dict(rol='estudiante')), (r'profesor', dict(rol='profesor')),
    (r'taquer|tamalera|vendedor|panadero|carnicero', dict(rol='vendedor')),
    (r'barrender|recolector|albanil|electricista|mecanico|plomero|taxista|chofer|repartidor|guardia|bombero', dict(rol='trabajador')),
    (r'policia', dict(rol='policia')), (r'paramedica|enfermera|doctor', dict(rol='medico')), (r'abuel|_mayor', dict(rol='mayor')),
    (r'oficinista|secretaria|ejecutiva', dict(rol='oficina')), (r'zombi', dict(rol='zombi')), (r'luchador', dict(rol='luchador')),
    (r'mariachi|organillero|danzante|cumbiera|sonidero|musico', dict(rol='artista')), (r'futbolista|basquetbolista|^ciclista|corredora', dict(rol='deportista')),
    (r'falda|vestido|abrigo|bata|habito|sotana|^abuela|tamalera|chal$|^nina|bolsa_mandado|hiyab|^artista|danzante', dict(tela='falda')),
    (r'^taquer|carnicero|panadero', dict(tela='mandil')),
    (r'gorra|casco|policia|guardia|organillero', dict(visera=True)),
]
# Lo que la silueta no dice, en px de la hoja completa. caja = mochila o bulto: (x0, x1, y0, y1 en el perfil; x0, x1, y0, y1 en la espalda).
# mano = renglon de la punta de los dedos; manoS = (x0, x1) de la mano en el perfil; pecho = tope al frente del perfil (px desde el eje).
# melena = renglon hasta donde baja el pelo por detras (0 = hasta la nuca); espalda = no contar trenza o baston en el perfil (px de curva).
# limpio = el costado se toma del otro lado, donde no hay bolsa; ladoF = 1 usa el brazo derecho de la imagen.
# franja = px que se recorre hacia adentro la tela del costado, para que un vivo o un rombo de la orilla no lo llene;
# ala = (y0, y1) de la orilla del sombrero; visera = gorra o casco con visera; fondo = del puente de la nariz a la nuca, para no contar chongo ni coleta.
# quita / tapa = cuadros que se borran antes de medir / que se cubren con lo de junto (vista, x0, x1, y0, y1); los bultos leen la hoja original.
# soloDer = adorno que solo va del lado derecho; patron = mechon del perfil para la nuca que tapa el ala; banda = renglon del cinto del
# sombrero (perfil atras, perfil adelante, frente, espalda); corte y meta = grados donde se busca la union de la cara con el perfil.
# forma = contorno de un bulto; delante = bulto al frente (x0, x1, y0, y1 en el frente; x0, x1 en el perfil); tira = baston en la espalda.
# manto = la prenda tapa tambien el brazo hasta ese renglon (1 = toda la manga): ahi el perfil se lee completo.
# panel = el costado del torso sale de la tela lisa junto a la orilla del frente y la espalda (px que se difumina a lo alto; 0 = del perfil);
# costado = pedazos de la hoja que se copian encima del costado: (y0, y1, vista, x0, x1, ya, yb[, t0, t1, ...]); t va de 1 (esquina del frente)
# a -1 (esquina de la espalda) y x0 = None sigue justo donde acaba la cara. costadoF = solo la mitad del frente o de la espalda de la vista;
# costadoP = piernas; costadoC = encima de todo, para hombro y cuello. cose = (renglones) de la cintura que se igualan alrededor.
# borra = cuadros que se rellenan con la tela vecina (vista, x0, x1, y0, y1, umbral); mueve = adorno que se cambia de lugar en la hoja.
# hem = px que sube la bastilla al leerla; nace = primer renglon de ropa; oido = de la nariz a la oreja; chongo = redondeo del pelo de atras;
# orla = ala bordada del sombrero (x0, x1, y0, y1, radio interior); correa = cinta de la bolsa (ver Cuerpo.correa).
# soloF = lo mismo pero en espejo; sisa = sin mangas; franjaBrazo = la franja de la manga solo sale del perfil;
# suelto (la cara va angosta hasta la oreja y el pelo se abre detras), cola, rabillo, oreja y croma tienen valor por omision; estan por si una hoja nueva los pide.
# raya = vivo del pantalon que tapa la mano: (renglon de inicio, renglon donde ya se ve, cuanto se ladea por renglon).
FICHAS = {
    'abuelo_sombrero_baston': dict(ala=(104, 219), espalda=12, banda=(168, 105, 115, 176), patron=(728, 756, 176, 212), tira=(712, [(1320, 334, 1303, 328), (1341, 252, 1327, 247), (1358, 242, 1356, 225), (1369, 264, 1380, 260)]), costadoC=[(226, 292, 'F', 318, 345, 330, 410)]),
    'bombero_traje_amarillo': dict(ala=(94, 192), patron=(724, 750, 182, 204)),
    'turista_camara_sombrero': dict(ala=(115, 252), manoS=(719, 775), pecho=86, banda=(184, 112, 134, 194), patron=(692, 736, 222, 250), panel=0, delante=(224, 311, 432, 504, 818, 852), tapa=[('F', 222, 313, 430, 508)]),
    'vendedor_elotes_sombrero_palma': dict(ala=(115, 235), patron=(706, 744, 200, 228)),
    'danzante_penacho_plumas': dict(costado=[(318, 462, 'B', 1224, 1240, 340, 395), (300, 460, 'F', None, 342, 300, 460, .2, 1, .2, 1), (300, 455, 'B', None, 1200, 300, 455, -1, -.2, -1, -.2), (462, 508, 'B', None, 1207, 462, 508), (508, 565, 'F', 168, 198, 508, 565)], costadoP=[(555, 600, 'F', 168, 198, 555, 600, -.98, .98, -.98, .98), (600, 690, 'S', 748, 800, 670, 760, -.98, .98, -.98, .98)], tela=None, penacho=(20, 172), panel=9),
    'ciclista_casco_licra': dict(costado=[(300, 572, 'S', 715, 755, 330, 378), (300, 505, 'F', None, 345, 300, 505, 0.5, 1, 0.5, 1), (300, 505, 'B', None, 1200, 300, 505, -1, -0.5, -1, -0.5)], costadoP=[(560, 640, 'S', 715, 755, 330, 395, -0.5, 0.65, -0.5, 0.65), (560, 640, 'F', 353, 360, 335, 380, 0.6, 0.72, 0.6, 0.72), (560, 640, 'F', 353, 360, 335, 380, -0.57, -0.46, -0.57, -0.46)], visera=False, panel=9),
    'estudiante_hombre_cabello_largo_audifonos': dict(manoS=(760, 811), suelto=True, oido=50),
    'sacerdote_sotana': dict(mano=659, manoS=(746, 796)),
    'estudiante_mujer_hiyab_mochila': dict(costado=[(290, 560, 'F', 205, 300, 445, 560), (290, 430, 'F', None, 345, 290, 430, 0.45, 1, 0.5, 1)], caja=[(646, 750, 271, 521, 1200, 1367, 303, 525)], costadoF=[(558, 680, 'F', 205, 300, 558, 676)], hem=6),
    'estudiante_mujer_sudadera_guinda_mochila': dict(melena=262, caja=[(650, 743, 303, 507, 1197, 1361, 323, 518)]),
    'repartidor_casco_moto_mochila_cuadrada': dict(costado=[(290, 505, 'F', 212, 246, 310, 410), (290, 400, 'F', None, 346, 290, 400, .3, 1, .3, 1)], caja=[(631, 746, 266, 468, 1191, 1372, 290, 485)], panel=9, franjaBrazo=1),
    'repartidora_chamarra_reflejante': dict(melena=258, caja=[(664, 740, 276, 441, 1217, 1347, 294, 454)], panel=9),
    'estudiante_hombre_gorra_patineta_espalda': dict(costado=[(280, 553, 'F', 235, 290, 300, 520), (280, 440, 'F', None, 334, 280, 440, .15, 1, .3, 1)], caja=[(681, 710, 220, 611, 1220, 1337, 237, 611)]),
    'musico_callejero_guitarra_espalda': dict(caja=[(647, 689, 280, 518, 1167, 1351, 306, 537), (655, 690, 43, 302, 1232, 1262, 74, 322)], fondo=138, tapa=[('B', 1204, 1282, 70, 200), ('B', 1230, 1264, 196, 306)], forma={0: [(1194, 309), (1303, 309), (1326, 464), (1300, 532), (1194, 532), (1168, 464)]}, costado=[(225, 535, 'F', 336, 374, 387, 420), (225, 415, 'F', None, 386, 225, 415, 0.42, 1, 0.3, 1), (533, 560, 'F', 302, 320, 480, 530)]),
    'plomero_gorra_caja_herramientas': dict(espalda=34, caja=[(640, 697, 443, 541, 1207, 1362, 450, 543)], panel=9),
    'senor_chamarra_piel': dict(melena=0, panel=9),
    'corredora_ropa_deportiva': dict(melena=250),
    'profesor_sueter_rombos': dict(costado=[(285, 495, 'S', 725, 760, 330, 420), (285, 495, 'F', None, 340, 285, 495, .35, 1, .35, 1), (285, 495, 'B', None, 1196, 285, 495, -1, -.35, -1, -.35)], panel=9),
    'luchadora_mascara_morada_inventada': dict(costado=[(270, 530, 'F', 230, 285, 320, 470), (285, 320, 'F', 342, 350, 480, 640, .72, .78, .05, .75), (320, 390, 'F', 342, 350, 480, 640, .05, .75, .07, .9), (390, 450, 'F', 342, 350, 480, 640, .07, .9, .2, .6), (450, 530, 'F', 342, 350, 480, 640, .2, .6, -.3, .42)], costadoP=[(520, 655, 'F', 190, 215, 470, 560, -.98, .98, -.98, .98), (520, 655, 'F', 342, 350, 480, 640, -.3, .42, -.6, .35)], melena=0, espalda=12, panel=9, fondo=96, borra=[('S', 690, 748, 70, 206, 58)]),
    'luchador_mascara_plateada_inventada': dict(costado=[(288, 556, 'S', 797, 815, 375, 420), (300, 345, 'F', 312, 322, 330, 345, .85, 1, .33, 1), (345, 400, 'F', 312, 322, 330, 345, .33, 1, .95, 1), (415, 460, 'F', 308, 320, 480, 500, .1, .25, .3, .88), (460, 500, 'F', 308, 320, 480, 500, .3, .88, .76, 1), (500, 556, 'F', 308, 320, 480, 500, .76, 1, .5, .95)], costadoP=[(545, 665, 'S', 797, 815, 375, 420, -.98, .98, -.98, .98), (545, 665, 'F', 205, 240, 570, 650, .7, .98, .25, .98), (545, 665, 'F', 308, 320, 480, 500, .5, .95, .02, .5)], panel=9),
    'doctor_bata_blanca': dict(panel=9, costado=[(250, 545, 'B', 1215, 1330, 300, 400), (240, 395, 'F', None, 338, 240, 395, 0.62, 1, 0.62, 1)], costadoF=[(555, 672, 'B', 1305, 1345, 540, 640)], hem=29),
    'basquetbolista_uniforme_guinda_inventado': dict(costado=[(492, 572, 'F', 275, 318, 510, 590), (492, 572, 'F', 338, 346, 520, 590, 0.12, 0.4, 0.12, 0.4)], franja=26, sisa=1, soloF=1, costadoP=[(545, 740, 'F', 275, 318, 600, 700, -0.9, 0.9, -0.9, 0.9), (545, 740, 'F', 338, 346, 520, 590, 0.12, 0.4, 0.12, 0.4)], costadoC=[(214, 290, 'F', 275, 318, 300, 370), (220, 229, 'F', 338, 346, 520, 590)]),
    'estudiante_hombre_ropa_deportiva': dict(franjaBrazo=1, raya=(516, 632, .19), costadoC=[(238, 330, 'F', 180, 230, 280, 360)]),
    'ama_casa_pants': dict(franjaBrazo=1, raya=(516, 650, .14)),
    'mariachi_traje_charro_negro': dict(costado=[(285, 465, 'B', 1220, 1340, 360, 460), (500, 572, 'B', 1230, 1330, 510, 570), (500, 572, 'F', 322, 350, 505, 575, 0.02, 0.6, 0.02, 0.6)], ala=(55, 205), patron=(702, 742, 208, 234), franjaBrazo=1, panel=9, orla=(264, 334, 82, 112, 0.7), costadoC=[(262, 330, 'B', 1310, 1345, 340, 430)]),
    'futbolista_uniforme_verde_inventado': dict(franja=16, franjaBrazo=1),
    'barrendera_uniforme_naranja_gorra': dict(fondo=122, espalda=12),
    'ejecutiva_abrigo': dict(espalda=12),
    'oficinista_mujer_traje_sastre': dict(melena=224),
    'vendedora_flores_vestido_mandil': dict(costado=[(285, 430, 'B', 1190, 1290, 610, 740), (322, 430, 'F', 262, 312, 360, 425, 0.45, 1, 0.35, 1), (428, 455, 'F', 270, 320, 428, 455), (455, 580, 'B', 1190, 1290, 610, 735, -1, 0, -1, 0), (455, 580, 'F', 288, 312, 455, 580, 0, 1, 0, 1)], costadoF=[(570, 660, 'B', 1190, 1290, 605, 695, -1, 0, -1, 0), (570, 660, 'F', 312, 345, 570, 660, 0, 1, 0, 1)], brazo=36, panel=9, soloDer=(742, 802, 130, 182, True), quita=[(160, 192, 122, 180), (1344, 1376, 116, 178)], suelto=False),
    'persona_situacion_calle_cobija_barba': dict(manto=1, costadoC=[(190, 232, 'B', 1270, 1380, 205, 260)], nace=196),
    'profesora_mayor_cabello_cano_chal': dict(manto=440, chongo=(0.82, 0.92, 0.72)),
    # costados que con el espejo repetian dibujo, sisa o tirantes
    'abuela_mandil_cuadros': dict(costado=[(300, 425, 'B', 1262, 1298, 270, 390), (322, 425, 'F', None, 335, 322, 425, .35, 1, .25, 1), (425, 450, 'F', 200, 320, 427, 449), (450, 577, 'B', 1190, 1260, 600, 740, -1, 0, -1, 0), (450, 577, 'F', None, 352, 450, 577, 0, 1, 0, 1)], costadoF=[(570, 776, 'B', 1185, 1250, 590, 770, -1, 0, -1, 0), (570, 692, 'F', 312, 352, 570, 692, 0, 1, 0, 1)], panel=9),
    'carnicero_mandil_manchado_harina': dict(costado=[(285, 454, 'B', 1190, 1255, 310, 400), (322, 454, 'F', None, 336, 322, 454, .5, 1, 0, 1), (454, 476, 'B', 1190, 1260, 456, 476), (476, 556, 'B', 1205, 1255, 482, 550, -1, 0, -1, 0), (556, 572, 'B', 1190, 1250, 610, 680, -1, 0, -1, 0), (454, 572, 'F', None, 350, 454, 572, 0, 1, 0, 1)], panel=9),
    'estudiante_mujer_overol_tenis': dict(costado=[(285, 428, 'F', 170, 195, 290, 350), (285, 322, 'F', None, 324, 285, 322, 0.72, 1, 0.72, 1), (322, 428, 'F', None, 318, 322, 428, 0.72, 1, 0.1, 1)], panel=9),
    'policia_transito_chaleco_reflejante': dict(panel=9),
    'punk_cresta_chamarra': dict(costado=[(285, 455, 'B', 1235, 1325, 300, 440)], panel=9),
    'recolector_basura_guantes_chaleco': dict(costado=[(262, 395, 'B', 1260, 1320, 300, 380), (262, 395, 'F', None, 338, 262, 395, 0.62, 1, 0.62, 1), (262, 392, 'B', None, 1200, 262, 392, -1, -0.7, -1, -0.7), (393, 424, 'F', 285, 345, 396, 423), (424, 512, 'B', 1230, 1330, 430, 505)], panel=9),
    'sonidero_camisa_brillante': dict(costado=[(285, 480, 'B', 1215, 1330, 370, 478), (285, 480, 'F', None, 350, 285, 480, 0, 1, 0, 1), (330, 480, 'B', 1215, 1330, 345, 478, -1, 1, -1, 1)], panel=9),
    'taquera_mandil_rojo': dict(costado=[(280, 418, 'B', 1215, 1255, 310, 395), (318, 420, 'F', None, 326, 318, 420, .3, 1, 0, 1), (418, 572, 'F', None, 332, 418, 572), (455, 520, 'B', 1205, 1240, 600, 690, -1, -1, -1, -.1), (520, 572, 'B', 1205, 1240, 600, 690, -1, -.1, -1, 0)], panel=9),
    'taquero_mandil_gorro': dict(costado=[(290, 458, 'B', 1205, 1350, 320, 440), (340, 458, 'F', None, 326, 340, 458, 0.6, 1, 0, 1), (458, 572, 'F', 235, 312, 458, 572), (480, 572, 'B', 1200, 1255, 620, 690, -1, -0.7, -1, -0.1)], panel=9),
    'taxista_camisa_chaleco_tejido': dict(costado=[(280, 522, 'F', None, 352, 280, 522, 0, 1, 0, 1), (280, 522, 'B', None, 1186, 280, 522, -1, 0, -1, 0)], panel=9),
    'papa_camisa_futbol_inventada': dict(panel=9),
    'electricista_casco_cinturon_herramientas': dict(panel=0),
    'mama_vestido_floreado': dict(panel=0),
    'estudiante_mujer_falda_botas': dict(panel=0),
    'nina_uniforme_escolar': dict(panel=0, suelto=False),
    'nina_vestido_amarillo': dict(panel=0),
    'panadero_ropa_blanca': dict(costado=[(300, 502, 'B', 1225, 1335, 320, 400), (480, 502, 'B', 1190, 1250, 480, 500, -1, 0, -1, 0), (502, 572, 'B', 1195, 1255, 630, 690, -1, 0, -1, 0), (498, 572, 'F', 215, 312, 498, 572, 0, 1, 0, 1)], panel=0),
    'monja_habito': dict(costado=[(232, 545, 'F', 285, 310, 330, 480)], corte=(24, 52), meta=32),
    'tamalera_rebozo_delantal': dict(costado=[(262, 455, 'B', None, 1180, 262, 455, -1, .25, -1, .05), (262, 455, 'F', None, 368, 262, 455, .25, 1, .05, 1), (455, 484, 'B', 1300, 1370, 455, 484, -1, .05, -1, .05), (484, 577, 'B', 1335, 1375, 530, 640, -1, 0, -1, 0), (455, 577, 'F', None, 378, 455, 577, 0, 1, 0, 1)], costadoF=[(570, 760, 'B', 1335, 1385, 570, 760, -1, 0, -1, 0), (570, 690, 'F', 322, 380, 570, 690, 0, 1, 0, 1)], brazo=52, manto=350, suelto=False),
    'senora_bolsa_mandado': dict(melena=0, espalda=12, caja=[(640, 775, 470, 626, 1379, 1437, 460, 614, 'frente')], forma={0: [(664, 482), (750, 482), (754, 612), (654, 616)]}, ladoF=1, limpio=True, correa=(17, [(136, 486, 738), (162, 420), (182, 320), (188, 238)], [(1357, 238), (1364, 340), (1394, 486, 690)])),
    'metalero_playera_negra': dict(costado=[(285, 530, 'B', 1225, 1330, 360, 525)]),
    'estudiante_hombre_playera_banda_inventada': dict(costado=[(290, 530, 'B', 1225, 1330, 330, 525)]),
    'estudiante_hombre_bata_lentes': dict(costadoF=[(560, 675, 'B', 1295, 1335, 540, 645)], hem=29),
    'estudiante_mujer_bata_laboratorio': dict(costadoF=[(550, 718, 'B', 1295, 1335, 540, 680)], chongo=(0.95, 0.95, 0.35), hem=26),
    'zombi_oficinista_ropa_rota_sin': dict(ojos=168),
    'cumbiera_vestido_baile': dict(costadoC=[(196, 232, 'F', 235, 275, 222, 248)]),
    'policia_hombre_uniforme_azul_sin': dict(costadoC=[(210, 272, 'B', 1287, 1315, 280, 330), (222, 262, 'S', 735, 757, 240, 256, -0.28, 0.28, -0.28, 0.28)]),
    'policia_mujer_uniforme_azul_sin': dict(costadoC=[(220, 276, 'B', 1287, 1315, 285, 335), (232, 268, 'S', 728, 752, 246, 264, -0.28, 0.28, -0.28, 0.28)]),
    'guardia_seguridad_uniforme_gris': dict(costadoC=[(235, 284, 'B', 1287, 1315, 290, 340), (246, 276, 'S', 734, 757, 256, 275, -0.28, 0.28, -0.28, 0.28)]),
    'motociclista_chamarra_cuero': dict(costado=[(300, 505, 'B', 1285, 1345, 330, 440)], costadoC=[(240, 315, 'B', 1285, 1345, 330, 440)]),
    'organillero_uniforme_caqui': dict(costadoC=[(248, 294, 'B', 1282, 1315, 295, 345)]),
    'chofer_microbus_playera_toalla_al': dict(suelto=True),
}


def ficha(n):
    f = {}
    for r, d in REGLAS:
        if re.search(r, n):
            f.update(d)
    f.update(FICHAS.get(n, {}))
    if any(k in f for k in ('manto', 'soloF')) or not f['panel'] or ('caja' in f and 'panel' not in FICHAS[n]):
        del f['panel']
    return f


# ── Secciones ────────────────────────────────────────────────────────────────
# (angulo, x, z): angulo 0 = frente y crece hacia la izquierda del personaje (+x), igual que en personajes.py.
SEC_CABEZA, SEC_CUERPO = P.SEC_CABEZA, P.SEC_CUERPO
COL_CABEZA = [22, 22, 26, 36, 26, 22, 22, 24]
COL_TORSO = [40, 36, 40]                 # frente, costado (sirve para los dos lados) y espalda, cada uno plano
COL_BRAZO = [7, 10, 7, 7, 10, 7]
COL_PIERNA = [9, 14, 13, 13, 14, 9]
COL_FALDA = [14, 32, 14, 14, 32, 14]
JUNTO = .42                              # abajo las esquinas de la falda se cierran: cada una sigue a su muslo y la pierna no la atraviesa
DENS = 142                               # texeles por metro a lo alto del cuerpo
FILAS_CABEZA = 88
TOPE = 300                               # triangulos por persona: los mismos que los personajes de siempre
P.COL_CABEZA = COL_CABEZA                # la coronilla de personajes.py lee estas columnas


def cuatro(x):
    return max(4, int(round(x / 4)) * 4)


# ── Hoja: tres vistas limpias ────────────────────────────────────────────────
def sangrar(rgb, m):
    """Extiende los colores de adentro hacia afuera (piramide), para que ninguna lectura traiga fondo."""
    c, w = rgb * m[..., None], m.astype(float)
    pila = []
    while min(w.shape) > 2:
        pila.append((c, w))
        h, a = (w.shape[0] + 1) // 2 * 2, (w.shape[1] + 1) // 2 * 2
        c = np.pad(c, [(0, h - w.shape[0]), (0, a - w.shape[1]), (0, 0)])
        w = np.pad(w, [(0, h - w.shape[0]), (0, a - w.shape[1])])
        c = c[::2, ::2] + c[1::2, ::2] + c[::2, 1::2] + c[1::2, 1::2]
        w = w[::2, ::2] + w[1::2, ::2] + w[::2, 1::2] + w[1::2, 1::2]
    out = c.sum((0, 1)) / max(w.sum(), 1e-6) * np.ones(c.shape)
    for c, w in reversed(pila):
        h, a = w.shape
        g = np.dstack([np.asarray(Image.fromarray(out[..., i].astype(np.float32)).resize((a, h), Image.BILINEAR)) for i in range(3)])
        k = np.minimum(w, 1)[..., None]
        out = np.where(w[..., None] > 0, c / np.maximum(w, 1e-6)[..., None], 0) * k + g * (1 - k)
    return out


class Vista:
    """Una de las tres figuras: colores sin fondo, silueta y sus orillas por renglon (en px de la hoja)."""

    def __init__(self, q, x0, x1):
        q = q[:, max(0, x0 - 12):x1 + 12]
        self.x0 = max(0, x0 - 12)
        self.m = q[..., 3] > 128
        dentro = P.minimo((q[..., 3] > 215).astype(float), 1) > .5
        self.im = self.crudo = sangrar(q[..., :3], dentro)
        y = np.where(self.m.any(1))[0]
        self.y0, self.y1 = int(y[0]), int(y[-1]) + 1
        n = self.m.shape[0]
        self.l, self.r = np.zeros(n), np.zeros(n)
        self.l[y] = self.m[y].argmax(1)
        self.r[y] = self.m.shape[1] - self.m[y][:, ::-1].argmax(1)
        self.l[:self.y0], self.r[:self.y0] = self.l[self.y0], self.r[self.y0]
        self.l[self.y1:], self.r[self.y1:] = self.l[self.y1 - 1], self.r[self.y1 - 1]

    def sinSombra(self):
        """La misma imagen con las sombras y pliegues oscuros aclarados hacia la tela de junto (mismo tono): lo que se repite en espejo
        en el costado no debe llevar la sombra del brazo."""
        if not hasattr(self, 'clara'):
            im = self.im
            c = im[::3, ::3]
            c = P.minimo(P.maximo(suave(c, 1), 7), 7)
            c = np.dstack([np.asarray(Image.fromarray(c[..., k].astype(np.float32)).resize((im.shape[1], im.shape[0]), Image.BILINEAR)) for k in range(3)])
            L, M = np.maximum(brillo(im), 1), np.maximum(brillo(c), 1)
            croma = np.abs((im + 10) / (im + 10).sum(-1, keepdims=True) - (c + 10) / (c + 10).sum(-1, keepdims=True)).sum(-1)
            k = (1 - paso(croma, .03, .08)) * paso(L / M, .34, .5)
            self.clara = im * (1 + np.clip(M / L - 1, 0, 1.4) * .75 * k)[..., None]
        return self.clara

    def linea(self):
        """Costo para seguir una costura: bajo en las lineas oscuras y en el hueco entre el brazo y el cuerpo."""
        L = np.where(self.m, brillo(self.im), np.nan)

        def media(r):
            k = np.ones(2 * r + 1)
            s = lambda z: np.apply_along_axis(lambda f: np.convolve(f, k, 'same'), 1, z)
            return s(np.nan_to_num(L)) / np.maximum(s((~np.isnan(L)).astype(float)), 1)
        g = media(9)
        return np.where(self.m, np.clip((media(1) - g) / (g + 15), -.6, .6), -.55)


def costura(costo, ys, guia, ancho, tira=.0008):
    """Camino de costo minimo renglon por renglon alrededor de la guia."""
    d = np.arange(-ancho, ancho + 1)
    X = np.clip(np.round(guia).astype(int)[:, None] + d[None], 0, costo.shape[1] - 1)
    A = costo[ys[:, None], X] + tira * (d[None] / ancho) ** 2 * ancho
    T = np.zeros_like(X)
    for i in range(1, len(ys)):
        a = A[i - 1]
        op = np.stack([np.r_[np.inf, a[:-1]] + .03, a, np.r_[a[1:], np.inf] + .03])
        k = op.argmin(0)
        T[i] = k - 1
        A[i] += op.min(0)
    j, out = int(A[-1].argmin()), np.zeros(len(ys))
    for i in range(len(ys) - 1, -1, -1):
        out[i] = X[i, j]
        j = int(np.clip(j + T[i, j], 0, len(d) - 1))
    return out


def corte(C, tieso=.03):
    """Columna por renglon del corte mas barato de arriba abajo (se mueve a lo mas dos columnas por renglon)."""
    A, T = C.copy(), np.zeros(C.shape, int)
    for i in range(1, len(C)):
        a = np.pad(A[i - 1], 2, constant_values=np.inf)
        op = np.stack([a[2 + k:len(a) - 2 + k] + tieso * abs(k) for k in range(-2, 3)])
        T[i] = op.argmin(0) - 2
        A[i] += op.min(0)
    j, out = int(A[-1].argmin()), np.zeros(len(C))
    for i in range(len(C) - 1, -1, -1):
        out[i] = j
        j = int(np.clip(j + T[i, j], 0, C.shape[1] - 1))
    return out


def empalme(T0, T1, ang, lo, hi, meta, pena=None, r=2.5, fuerza=.10):
    """Peso de T1 (0..1): entre los angulos lo y hi se pasa de T0 a T1 por donde las dos vistas mas se parecen, asi una oreja, una
    patilla o una franja no sale dos veces. ang = angulo de cada columna; meta = donde se prefiere el corte si da igual."""
    J = np.where((ang >= lo) & (ang <= hi))[0]
    J = J[np.argsort(ang[J])]
    C = suave(np.minimum(np.abs(T0 - T1).sum(-1), 240) / 100, 2)[:, J] + fuerza * ((ang[J] - meta) / 10)[None] ** 2
    if pena is not None:
        C = C + pena[:, J]
    x = alisar(corte(C), 3)
    w = np.broadcast_to((ang > hi).astype(float), T0.shape[:2]).copy()
    w[:, J] = paso(np.arange(len(J))[None] - x[:, None], -r, r)
    return w


def rebote(x, a, b):
    """x dentro de [a, b]; lo que se pasa de b rebota en vez de repetir la orilla, asi la tela no se barre."""
    w = np.maximum(b - a, 1e-6)
    t = np.mod(x - a, 2 * w)
    return np.where(x <= a, x, a + np.where(t > w, 2 * w - t, t))


def tapar(v, x0, x1, y0, y1, izq=False):
    """Cubre un rectangulo de la hoja con lo que hay a sus dos lados (o solo a su izquierda), en espejo."""
    im, x0, x1 = v.im.copy(), x0 - v.x0, x1 - v.x0
    x = np.arange(x0, x1)
    k = paso(x, x0 + .3 * (x1 - x0), x0 + .7 * (x1 - x0))[None, :, None] * (not izq)
    y = np.arange(y0, y1)[:, None]
    im[y0:y1, x0:x1] = v.im[y, np.clip(2 * x0 - 1 - x, 0, None)] * (1 - k) + v.im[y, np.clip(2 * x1 - x, 0, im.shape[1] - 1)] * k
    return im


def mancha(v, x0, x1, y0, y1, u):
    """Lo mas oscuro que u (o, si u es negativo, lo mas claro que -u) dentro de un cuadro de la hoja."""
    m = np.zeros(v.m.shape)
    L = brillo(v.im[y0:y1, x0 - v.x0:x1 - v.x0])
    m[y0:y1, x0 - v.x0:x1 - v.x0] = L < u if u > 0 else L > -u
    return m


def borrar(v, *r):
    """Quita una correa o un vivo y rellena con la tela de alrededor."""
    m = P.maximo(mancha(v, *r), 3)
    k = suave(m, 1)[..., None]
    return v.im * (1 - k) + sangrar(v.im, m < .5) * k


def mover(v, x0, x1, y0, y1, u, dx):
    """Recorre un adorno dx px, para que no lo parta la esquina entre el frente y el costado."""
    m = np.roll(suave(P.maximo(mancha(v, x0, x1, y0, y1, u), 1), 1), dx, 1)[..., None]
    return borrar(v, x0, x1, y0, y1, u) * (1 - m) + np.roll(v.im, dx, 1) * m


def alisar(a, n):
    """Promedio corrido que respeta las puntas."""
    b = np.pad(np.asarray(a, float), n, mode='edge')
    return np.convolve(b, np.ones(2 * n + 1) / (2 * n + 1), 'valid')


class Persona:
    def __init__(self, ruta):
        self.nombre = os.path.basename(ruta)[6:-4]
        self.o = ficha(self.nombre)
        with Image.open(ruta) as im:
            q = np.asarray(im.convert('RGBA')).astype(float)
        for a, b, y0, y1 in self.o.get('quita', ()):           # adornos que ensanchan la silueta (el perfil ya los trae)
            q[y0:y1, a:b, 3] = 0
        c = np.diff(np.r_[0, (q[..., 3] > 128).any(0).astype(int), 0])
        t = [(a, b) for a, b in zip(np.where(c == 1)[0], np.where(c == -1)[0]) if (q[:, a:b, 3] > 128).sum() > 3000]
        if len(t) != 3:
            raise ValueError(f'se esperaban 3 figuras y hay {len(t)}')
        self.F, self.S, self.B = [Vista(q, a, b) for a, b in t]
        for v, *r in self.o.get('tapa', ()):                   # lo que va en una pieza aparte no se queda ademas pintado en el cuerpo
            v = getattr(self, v)
            v.im = tapar(v, *r)
        for v, *r in self.o.get('borra', ()):
            v = getattr(self, v)
            v.im = borrar(v, *r)
        for v, *r in self.o.get('mueve', ()):
            v = getattr(self, v)
            v.im = mover(v, *r)
        self.sinAdorno = self.S.im
        if 'soloDer' in self.o:                              # solo la flor (lo mas encendido) y su contorno; la sien y el pelo de alrededor se quedan
            im = self.S.im
            m = suave(P.maximo(((im[..., 0] > 165) & (im[..., 2] < 75)).astype(float), 4), 1)[..., None]
            self.sinAdorno = im * (1 - m) + tapar(self.S, *self.o['soloDer']) * m
        self.medir()

    # ── Medidas ──────────────────────────────────────────────────────────────
    def medir(self):
        F, S, B, o = self.F, self.S, self.B, self.o
        y0, y1 = F.y0, F.y1
        H = y1 - y0
        filas = np.arange(F.m.shape[0])
        a, b = int(y0 + .3 * H), int(y0 + .55 * H)
        self.cF, self.cB = [float(np.median(((v.l + v.r) / 2)[a:b])) for v in (F, B)]
        hF, hB = (F.r - F.l) / 2, (B.r - B.l) / 2
        # barbilla: subiendo por el perfil, el primer salto hacia adelante
        self.hwF = hF
        yc = o.get('barbilla')
        if not yc:
            for y in range(int(y1 - .70 * H), int(y1 - .88 * H), -1):
                if S.r[y - 5] - S.r[y + 9] >= 13:
                    yc = max(range(y - 14, y + 1), key=lambda t: S.r[t - 5] - S.r[t + 9])
                    break
            else:
                yc = int(y1 - .835 * H)
        self.e = e = (y1 - yc) / 737                       # tamaño de la figura respecto a una hoja tipica
        yc0 = yc
        yc += 0 if 'barbilla' in o else int(8 * e)           # de frente la barbilla baja un poco mas que el salto del perfil
        self.yc = yc
        c, z = int(self.cF), F.im[int(yc - 40 * e):int(yc - 28 * e)]
        self.piel = np.median(np.concatenate([z[:, c - int(24 * e):c - int(12 * e)], z[:, c + int(12 * e):c + int(24 * e)]], 1).reshape(-1, 3), 0)
        # hombro: la esquina de la silueta
        esq = lambda d: max(range(int(yc0 + 8 * e), int(yc0 + 80 * e)), key=lambda y: d[y] - (y - yc0) * .9)
        self.ysh = ysh = o.get('hombro') or int((esq(self.cF - F.l) + esq(F.r - self.cF) + esq(self.cB - B.l) + esq(B.r - self.cB)) / 4)
        # punta de la mano: el primer escalon claro de la silueta
        ys = range(int(y1 - .46 * H), int(y1 - .34 * H))
        d = np.array([(hF[y - 8] - hF[y + 8] + hB[y - 8] - hB[y + 8]) / 2 for y in ys])
        i = next((i for i in range(1, len(d) - 1) if d[i] >= max(9, .55 * d.max()) and d[i] == d[max(0, i - 8):i + 9].max()), int(d.argmax()))
        self.yh = yh = o.get('mano') or ys[i]
        self.yw = int(yh - 70 * e)                          # muneca
        # hueco entre las piernas y cruz
        self.gl, self.gr = np.full(len(filas), self.cF), np.full(len(filas), self.cF)
        hueco = None
        for y in range(int(y1 - .5 * H), y1 - 4):
            z = np.where(~F.m[y, int(self.cF) - 14:int(self.cF) + 15])[0]
            if len(z):
                hueco = hueco or y
                x = int(self.cF) - 14 + z[len(z) // 2]
                a = b = x
                while a > 0 and not F.m[y, a - 1]:
                    a -= 1
                while b < F.m.shape[1] and not F.m[y, b]:
                    b += 1
                self.gl[y], self.gr[y] = a, b
        self.hueco = hueco or y1
        self.ycr = int(min(self.hueco, yh + 4 * e, y1 - .40 * H)) if o.get('tela') != 'falda' else int(yh - 8 * e)
        self.yhip = int(self.ycr - 42 * e)
        self.yan = int(y1 - 52 * e)
        # borde de la falda: el escalon mas grande debajo de la mano
        ys = range(int(yh + 15), int(y1 - 50 * e))
        d = [hF[y - 6] - hF[y + 6] for y in ys]
        self.yb, self.salto = o.get('borde') or ys[int(np.argmax(d))], max(d)
        # eje del perfil: a media pierna
        self.cS = float(np.median(((S.l + S.r) / 2)[int(yh + 20 * e):int(y1 - 120 * e)])) + o.get('eje', 0)
        self.s = o['alto'] * (.835 if o['rol'] != 'nino' else .80) / (y1 - yc)
        self.brazos()

    def brazos(self):
        """Costura entre brazo y cuerpo: ancho del brazo por renglon (la mediana de las cuatro que se ven) y su lugar en el perfil."""
        F, S, B, e = self.F, self.S, self.B, self.e
        ys = np.arange(int(self.ysh + 42 * e), self.yh)
        an = []
        for v in (F, B):
            c = v.linea()
            for s in (-1, 1):
                o = (v.l if s < 0 else v.r)[np.minimum(ys, int(self.yh - 12 * e))]
                an.append(np.abs(o - costura(c, ys, o - s * 50 * e, int(20 * e))))
        w = np.median(an, axis=0)
        w = alisar(np.clip(w, 24 * e, 74 * e), int(9 * e))
        n = len(F.l)
        self.an = np.interp(np.arange(n), ys, w)            # ancho del brazo en px
        if 'brazo' in self.o:
            self.an = np.minimum(self.an, self.o['brazo'] * e)
        # medio cuerpo sin brazos; arriba del hombro manda la silueta
        hw = (np.minimum(self.cF - F.l, F.r - self.cF) + np.minimum(self.cB - B.l, B.r - self.cB)) / 2
        hw = np.where(np.arange(n) > self.yh - 12 * e, hw[int(self.yh - 12 * e)], hw)
        cuerpo = hw - self.an
        y2 = ys[0]
        yy = np.arange(n)
        tope = np.interp(yy, [self.ysh, y2], [cuerpo[y2] + 6 * e, cuerpo[y2]])
        t = np.where(yy < y2, np.minimum(hw, tope), cuerpo)
        self.yd = int(self.yh + 18 * e)                      # debajo de la mano ya no hay brazo; antes de aqui aun salen dedos
        pierna = ((F.r - F.l + B.r - B.l) / 4)[np.maximum(yy, self.yd)]
        k = np.clip((yy - (self.yh + 12 * e)) / (18 * e), 0, 1)
        t = np.where(yy > self.yh - 20 * e, t[int(self.yh - 20 * e)] * (1 - k) + pierna * k, t)
        self.tor = np.where(yy > y2, alisar(t, int(5 * e)), t)
        self.hw = hw
        # perfil: dos costuras paralelas; primero la mejor posicion de una banda recta y luego se afina
        c = S.linea()
        m = np.clip(ys, 0, n - 1)
        mano = self.manoPerfil()
        prof = self.an[m] * 1.12
        mejor = None
        medio = ((S.l + S.r) / 2)[int(self.ysh + 30 * e)]
        t = (m - m[0]) / (m[-1] - m[0])
        for a in range(-26, 27, 3):
            for b in range(-30, 40, 3):
                for k in (.95, 1.08, 1.22):
                    z = (medio + a * e) * (1 - t) + (self.cS + b * e) * t
                    q = sum(np.min([c[m, np.clip((z + s * prof * k / 2 + j).astype(int), 0, c.shape[1] - 1)] for j in (-2, 0, 2)], axis=0).mean() for s in (-1, 1))
                    q += .0006 * (abs(a) + abs(b - 4)) if mano is None else .0006 * abs(a) + .012 * max(0, abs(self.cS + b * e - mano[0]) / e - 3)
                    if mejor is None or q < mejor[0]:
                        mejor = (q, z, k)
        _, z, k = mejor
        r = int(9 * e)
        at, ad = [alisar(costura(c, m, z + s * prof * k / 2, r), int(9 * e)) for s in (-1, 1)]
        if mano is not None:                                 # en la mano manda su color, que es mas claro que la costura
            k = np.clip((m - (self.yw - 4 * e)) / (16 * e), 0, 1)
            at, ad = at * (1 - k) + (mano[0] - mano[1] / 2) * k, ad * (1 - k) + (mano[0] + mano[1] / 2) * k
        self.bra0, self.bra1 = [np.interp(np.arange(n), m, q) for q in (at, ad)]
        self.limites()

    def limites(self):
        """Donde el brazo va desnudo, su orilla real por el color de la piel: de ahi para adentro se lee la ropa y de ahi para afuera
        el brazo. Con manga la tela es casi la misma que la del torso y se queda la costura."""
        e, n, F = self.e, len(self.tor), self.F
        c, yc = int(self.cF), self.yc
        z = F.im[int(yc - 46 * e):int(yc - 22 * e), c - int(30 * e):c + int(30 * e)].reshape(-1, 3)
        mano = np.concatenate([F.im[y, int(F.l[y] + 9 * e):int(F.l[y] + 26 * e)] for y in range(int(self.yh - 50 * e), int(self.yh - 22 * e))])
        tonos = np.median(z[brillo(z) > np.percentile(brillo(z), 60)], 0), np.median(mano, 0)       # cara (sin bigote ni sombra) y mano o guante
        ys = np.arange(int(self.ysh + 34 * e), int(self.yh + 20 * e))
        ym = np.minimum(ys, int(self.yh - 14 * e))           # debajo de la mano se sigue buscando donde estaban los dedos

        def orilla(v, y, x0, s, medio, tope):
            """Del centro del brazo (x0) hacia s, el primer pixel que ya no es piel; nan si ahi no hay piel o si el torso tambien la trae."""
            x = np.clip(np.round(x0 + s * np.arange(max(8, int(tope)))).astype(int), 0, v.m.shape[1] - 1)
            a = v.im[max(0, y - 3):y + 4, np.clip(np.arange(int(x0 - medio * .55), int(x0 + medio * .55)), 0, v.m.shape[1] - 1)].reshape(-1, 3)
            ref = np.median(a, 0)

            def igual(p, ref, d, L0, L1):
                L = brillo(p) / max(brillo(ref), 1)
                return (np.abs(p / np.maximum(p.sum(-1, keepdims=True), 1) - ref / max(ref.sum(), 1)).sum(-1) < d) & (L > L0) & (L < L1)
            if not any(igual(ref, q, .11, .45, 1.7) for q in tonos) or igual(a, ref, .10, .5, 1.6).mean() < .7:
                return np.nan
            f = np.convolve(igual(v.im[y, x], ref, .10, .45, 1.6), np.ones(5), 'valid') < 1
            return x0 + s * int(f.argmax()) if f.any() else np.nan

        def limpia(a, base, peor):
            """Une los renglones sueltos y suaviza; peor = np.min o np.max segun el lado que no debe traer brazo."""
            r = int(10 * e)                                   # primero la mediana: un cuadro o un tatuaje no debe picar la orilla
            a = np.pad(np.where(np.isnan(a), base[ys], a), r, mode='edge')
            a = np.median([np.roll(a, k)[r:-r] for k in range(-r, r + 1)], 0)
            r = int(4 * e)
            a = np.pad(a, r, mode='edge')
            out = base.copy()
            out[ys] = alisar(peor([np.roll(a, k)[r:-r] for k in range(-r, r + 1)], 0), int(4 * e))
            return out
        self.lim = {}                                         # (es la espalda, lado) -> (tope de la ropa, arranque del brazo) en px desde el eje
        for v, c in ((self.F, self.cF), (self.B, self.cB)):
            for s in (-1, 1):
                E = np.abs((v.l if s < 0 else v.r) - c)[ym]
                an = self.an[ym]
                b = np.array([abs(orilla(v, y, c + s * (E[k] - an[k] / 2), -s, an[k] / 2, an[k] / 2 + 46 * e) - c) for k, y in enumerate(ys) if k % 3 == 0])
                b = np.repeat(b, 3)[:len(ys)]                 # uno de cada tres renglones alcanza y cuesta la tercera parte
                b[b < self.tor[ys] - 30 * e] = np.nan         # tan adentro ya no es brazo: es estampado o tela del mismo tono
                dentro = np.abs((v.l if s < 0 else v.r) - c) - self.an
                self.lim[v is self.B, s] = limpia(np.minimum(b - 5 * e, self.tor[ys]), self.tor, np.min), limpia(np.clip(b, 0, E - .72 * an), dentro, np.max)
        S, a0, a1 = self.S, self.bra0, self.bra1
        med, w = (a0 + a1)[ym] / 2, (a1 - a0)[ym]
        b0, b1 = np.full((2, len(ys)), np.nan)
        for k, y in list(enumerate(ys))[::3]:                 # el codo puede ir corrido respecto a la banda: se prueba tambien a los lados
            for o in (0, -.35, .35, -.6, .6):
                x = med[k] + o * w[k]
                q = [orilla(S, y, x, s, w[k] * .4, abs((S.l if s < 0 else S.r)[y] - x)) for s in (-1, 1)]
                if not np.isnan(q).any() and .4 * w[k] < q[1] - q[0] < 1.7 * w[k]:
                    b0[k:k + 3], b1[k:k + 3] = q
                    break
        self.br0, self.br1 = limpia(np.minimum(b0 - 2 * e, a0[ys]), a0, np.min), limpia(np.maximum(b1 + 2 * e, a1[ys]), a1, np.max)       # la ropa
        self.pi0, self.pi1 = limpia(np.clip(b0, a0[ys] - .7 * w, med), a0, np.max), limpia(np.clip(b1, med, a1[ys] + .7 * w), a1, np.min)      # la piel

    def tope(self, v, lado, i):
        """Hasta donde se puede leer ropa en la vista v (True = espalda) de ese lado de la imagen."""
        return self.lim[v, lado][0][i]

    def ropaPerfil(self, x, y):
        """Ropa del costado leida del perfil en (x, y): (adelante, cuanto se ve, atras, cuanto se ve). Lo que tapan el brazo y la mano
        se rellena en espejo con la tela que se asoma a cada lado, lejos de la sombra del brazo."""
        S, e = self.S, self.e
        n = len(self.br0)
        desde = max(self.yh + 26 * e, self.yhS + 10 * e)       # mas abajo ya no hay mano
        yy = np.arange(n)
        a0, a1 = S.l + 3 * e, np.minimum(S.r - 3 * e, self.cS + self.o.get('pecho', 999) * e)
        b0, b1 = [np.where(yy > self.yh - 10 * e, b[int(self.yh - 10 * e)], b) for b in (self.br0, self.br1)]
        b0, b1 = alisar(b0, int(22 * e)), alisar(b1, int(22 * e))
        b0, b1 = b0 - np.clip(.35 * (b0 - a0), 5 * e, 15 * e), b1 + np.clip(.35 * (a1 - b1), 5 * e, 15 * e)
        hay = lambda q: np.maximum(alisar(paso(q, 9 * e, 18 * e), int(12 * e)), paso(yy, desde, desde + 14 * e))
        vD, vA = hay(a1 - b1), hay(b0 - a0)
        if 'panel' in self.o:
            q = paso(yy, self.yhip, desde + 14 * e) if self.o.get('tela') != 'falda' else 0      # el pantalon si se lee del perfil
            vD, vA = vD * q, vA * q
        if 'soloF' in self.o:                                 # estampados que no casan: el costado sale del frente y de la espalda
            vD, vA = vD * paso(yy, desde, desde + 14 * e), vA * paso(yy, desde, desde + 14 * e)
        if 'caja' in self.o:
            vA = vA * paso(yy, desde, desde + 14 * e)
        i = np.clip(np.round(y).astype(int), 0, n - 1)
        a0, a1, b0, b1, libre = a0[i], a1[i], b0[i], b1[i], paso(y, desde, desde + 10 * e)[..., None]
        crudo = muestra(S.im, np.clip(x, a0, np.maximum(a1, a0 + 1)), y)
        if self.o.get('manto'):                               # la cobija o el rebozo tapan tambien el brazo: ahi el perfil se lee completo
            m = self.o['manto'] if self.o['manto'] > 1 else self.yw - 6 * e
            q = 1 - paso(yy, m - 16 * e, m)
            vD, vA, libre = np.maximum(vD, q), np.maximum(vA, q), np.maximum(libre, q[i][..., None])
        clara = S.sinSombra()
        if 'raya' in self.o:                                  # vivo del pantalon tapado por la mano: se sigue con lo de abajo, en espejo
            ra, rb, pend = self.o['raya']
            im = S.im.copy()
            for r in range(ra, rb):
                f = 2 * rb - r
                im[r] = muestra(S.im, np.clip(np.arange(im.shape[1]) - 2 * pend * (rb - r), S.l[f] + 3, S.r[f] - 4)[None], np.array([[f]]))[0]
            q = (yy >= ra).astype(float)
            vD, vA, libre = np.maximum(vD, q), np.maximum(vA, q), np.maximum(libre, q[i][..., None])
            crudo = muestra(im, np.clip(x, a0, np.maximum(a1, a0 + 1)), y)
        zD = np.where(x < b1, b1 + (rebote(b1 + (b1 - x), b1, b1 + np.clip(a1 - b1, 4, 30 * e)) - b1), np.minimum(x, a1))
        zA = np.where(x > b0, b0 - (rebote(b0 + (x - b0), b0, b0 + np.clip(b0 - a0, 4, 30 * e)) - b0), np.maximum(x, a0))
        return [muestra(clara, z, y) * (1 - libre) + crudo * libre for z in (zD, zA)] + [np.broadcast_to(v[i], crudo.shape[:2]) for v in (vD, vA)]

    def manoPerfil(self):
        """(centro, ancho) de la mano o el guante en el perfil, por el color que tiene de frente."""
        F, S, e = self.F, self.S, self.e
        self.yhS = self.yh
        if 'manoS' in self.o:                                 # (izquierda, derecha) en px de la hoja
            a, b = self.o['manoS']
            return (a + b) / 2 - S.x0, float(b - a)
        y0, y1 = int(self.yh - 50 * e), int(self.yh - 22 * e)
        z = np.concatenate([F.im[y, int(F.l[y] + 9 * e):int(F.l[y] + 26 * e)] for y in range(y0, y1)])
        ref = np.median(z, 0)
        D = np.abs(S.im[y0:y1] / np.maximum(S.im[y0:y1].sum(-1, keepdims=True), 1) - ref / ref.sum()).sum(-1)
        L = brillo(S.im[y0:y1]) / brillo(ref)
        ok = (D < .11) & (L > .5) & (L < 1.7) & S.m[y0:y1]
        # renglon hasta donde bajan los dedos en el perfil: de ahi para abajo el costado ya es pura ropa
        S1 = S.im[y1:y1 + int(90 * e), int(self.cS - 34 * e):int(self.cS + 34 * e)]
        piel = (np.abs(S1 / np.maximum(S1.sum(-1, keepdims=True), 1) - ref / ref.sum()).sum(-1) < .11) & (brillo(S1) > .35 * brillo(ref))
        t = np.where(piel.sum(1) < 4 * e)[0]
        self.yhS = y1 + int(t[0]) if len(t) else self.yh
        r = []
        for f in ok:
            f = np.convolve(f, np.ones(5), 'same') > 1.5
            c = np.diff(np.r_[0, f.astype(int), 0])
            t = [(b - a, (a + b) / 2) for a, b in zip(np.where(c == 1)[0], np.where(c == -1)[0]) if 24 * e < b - a < 74 * e and abs((a + b) / 2 - self.cS) < 50 * e]
            if t:
                r.append(min(t, key=lambda q: abs(q[1] - self.cS)))
        return (float(np.median([q[1] for q in r])), float(np.median([q[0] for q in r]))) if len(r) > .5 * len(ok) else None

    # ── Posiciones ───────────────────────────────────────────────────────────
    def Y(self, y):
        return (self.F.y1 - y) * self.s

    def pt(self, x, y, z):
        """(x, y, z) en px respecto al eje -> metros."""
        return [round(float(x * self.s), 4), round(float(self.Y(y)), 4), round(float(z * self.s), 4)]


# ── Lectura de tiras ─────────────────────────────────────────────────────────
def rejilla(w, h, e=3):
    """Fracciones (u, v) de cada muestra: e x e por texel; 0 y 1 son el centro del texel de la orilla."""
    f = lambda n: np.clip(((np.arange(n * e) + .5) / e - .5) / (n - 1), 0, 1)
    return f(w), f(h)


def junta(a, e=3):
    h, w = a.shape[0] // e, a.shape[1] // e
    return a.reshape(h, e, w, e, -1).mean((1, 3))


def grado(a):
    return np.abs(np.where(a > 180, a - 360, a))


class Cuerpo(Persona):
    """Arma las piezas (malla en metros + textura) de una persona."""

    def __init__(self, ruta):
        super().__init__(ruta)
        self.tex, self.pz, self.ahorro = {}, [], 0

    def tubo(self, parche, us, anillos, **o):
        self.pz.append(dict(t='tubo', parche=parche, us=us, anillos=anillos, **o))

    def cara(self, parche, p, uv, w, **o):
        """Poligono de 3 o 4 puntos en orden antihorario visto de afuera."""
        self.pz.append(dict(t='cara', parche=parche, p=p, uv=uv, w=w, **o))

    # ── Cabeza ───────────────────────────────────────────────────────────────
    def cabeza(self):
        F, S, B, e, o = self.F, self.S, self.B, self.e, self.o
        y0, yc, cS = F.y0, self.yc, self.cS
        if 'penacho' in o:
            y0 = o['penacho'][1] - int(34 * e)
        a, b = int(yc - 82 * e), int(yc - 42 * e)
        xf = alisar(S.r, 2)
        yn = o.get('ojos') or a + int(np.argmin(xf[a:b]))    # puente de la nariz, a la altura de los ojos
        ym = int(yc - 20 * e)
        ynar = yn + int(np.argmax(xf[yn:ym]))
        self.ojos = yn
        # ancho de la cara: piel seguida desde el centro
        c, piel = int(self.cF), self.piel
        anchos = []
        for y in range(int(yc - 32 * e), int(yc - 14 * e)):
            for s in (-1, 1):
                x, malos = c + s * int(12 * e), 0
                while malos < 3 and 1 < x < F.im.shape[1] - 2:
                    p = F.im[y, x]
                    ok = F.m[y, x] and brillo(p) > .5 * brillo(piel) and np.abs(p / max(p.sum(), 1) - piel / piel.sum()).sum() < .10
                    malos = 0 if ok else malos + 1
                    x += s
                anchos.append(abs(x - s * malos - c))
        cara = float(np.clip(np.median(anchos), 32 * e, 46 * e)) if 'cara' not in o else o['cara'] * e
        self.cara_ = cara
        def es_piel(p):
            L = brillo(p) / brillo(piel)
            return paso(L, .42, .58) * (1 - paso(np.abs(p / np.maximum(p.sum(-1, keepdims=True), 1) - piel / piel.sum()).sum(-1), .08, .13))
        # anillos: y, izquierda, derecha (F, desde el eje), atras, adelante (S, desde el eje)
        y1_ = int(yn - .44 * (yn - y0))
        ys = o.get('anillos') or [int(y0 + .055 * (yc - y0)), y1_, yn, ym, yc - 2 * e]
        ys = [int(y) for y in ys]
        tope = xf[yn] + 7 * e                                # la visera y el ala van aparte
        fondo = o.get('fondo', 0)                            # con chongo o cola, hasta donde llega la cabeza por atras
        R = []
        self.vis = None
        f = np.arange(y0 + int(4 * e), yn - int(4 * e))
        zv = xf[f].max() - cS
        if o.get('visera') and 'ala' not in o:
            yt = int(np.median(f[xf[f] >= xf[f].max() - 1.5]))
            yb = yt
            while yb > y0 + 10 * e and xf[yb] - cS > xf[yn] - cS + 6 * e:
                yb -= 1
            self.vis = (yt, zv, max(yb, yt - 26 * e))
        for j, y in enumerate(ys):
            iz, de, at, ad = F.l[y] - self.cF, F.r[y] - self.cF, S.l[y] - cS, xf[y] - cS
            if y < yn - 4:
                ad = min(ad, tope - cS + (0 if j else -6 * e))
            if j == 2:
                ad += 1
            if j == 4:                                       # la barbilla: justo arriba del salto hacia el cuello
                ad = xf[int(yc - 16 * e)] - cS - 1
            R.append([y, iz, de, at, ad])
        if 'ala' in o or 'penacho' in o:                     # el ala no ensancha la cabeza: se mide abajo de ella
            h = np.percentile(self.hwF[int(yc - 34 * e):int(yc - 12 * e)], 75) * 1.05
            at = np.percentile(S.l[int(yc - 22 * e):int(yc - 4 * e)], 20) - cS - 9 * e
            for q in R[:3]:
                q[1:4] = max(q[1], -h), min(q[2], h), max(q[3], at)
        lim = (R[2][2] - R[2][1]) / 2 * 1.1
        for j in (0, 1):
            if 'ala' in o or 'penacho' in o:
                R[j][1], R[j][2] = max(R[j][1], -lim), min(R[j][2], lim)
        if fondo:
            for j, r in enumerate(R):
                if j < 4:
                    r[3] = max(r[3], xf[yn] - cS - fondo * e * (.80 if j == 0 else 1))
        if 'chongo' in o:                                    # chongo o pelo alborotado atras: redondo en tres anillos, no en pico
            m = R[2][3] * o['chongo'][1]
            R[1][3], R[2][3], R[3][3] = m * o['chongo'][0], m, m * o['chongo'][2]
        h = (R[2][2] - R[2][1]) / 2 * 1.12                   # ni en pico arriba ni mas ancha que a la altura de los ojos
        R[1][1], R[1][2] = max(R[1][1], -h), min(R[1][2], h)
        (_, i1, d1, _, _), q = R[1], R[0]
        q[1], q[2] = min(q[1], (i1 + d1) / 2 - .3 * (d1 - i1)), max(q[2], (i1 + d1) / 2 + .3 * (d1 - i1))
        # pelo bajo la barbilla
        ymel = o['melena'] if 'melena' in o else self.melena()
        self.ymel = ymel
        if ymel:
            c = self.cB + o.get('cola', 0)
            self.pelo = {B: self.mechon(B, lambda y: c, ymel), S: self.mechon(S, lambda y: S.l[y] + 14 * e, ymel)}
        cuello = (self.cF - F.l)[int(yc + 6 * e)]
        self.cuello = cuello = float(np.clip(cuello, 24 * e, 34 * e))
        nuca = max(S.l[int(yc - 4 * e)], xf[int(yc + 12 * e)] - 66 * e) - cS if not o.get('nuca') else o['nuca'] * e
        self.nuca = nuca
        # pelo suelto junto a la cara (lo oscuro sobresale de la cara a la altura de la oreja y de la quijada): la malla va angosta, pegada a la
        # mejilla, hasta detras de la oreja y de ahi se abre el pelo; de frente no salen orejas largas y de perfil se ven mejilla y oreja
        f = np.arange(int(yc - 24 * e), int(yc - 8 * e))
        borde = np.concatenate([F.im[y, np.arange(int(c_ + s * cara), int(c_ + s * max(self.hwF[y] - 2 * e, cara + 2)), s)] for c_ in (int(self.cF),) for y in f for s in (-1, 1)])
        suelto = np.median(self.hwF[f]) > 1.5 * cara and np.median(self.hwF[f - int(20 * e)]) > 1.6 * cara and np.median(brillo(borde)) < .5 * brillo(piel)
        suelto = o.get('suelto', suelto and not self.vis and 'ala' not in o)
        if suelto:
            z = [np.where(np.convolve(es_piel(S.im[y]) * S.m[y] > .6, np.ones(3), 'valid') > 2.5)[0] for y in range(yn, ym)]
            lob = o['oido'] * e if 'oido' in o else xf[yn] - np.percentile([q[0] for q in z if len(q)], 4) + 5 * e
            lob = min(lob, xf[yn] - cS - (R[2][3] + R[2][4]) / 2 + .42 * (R[2][4] - R[2][3]) / 2 - 8 * e)
        PV, DV = [], []
        for j, (y, iz, de, at, ad) in enumerate(R):
            fp, fd = [], []
            zm, zh, xm, xh = (at + ad) / 2, (ad - at) / 2, (iz + de) / 2, (de - iz) / 2
            for k, (ang, sx, sz) in enumerate(SEC_CABEZA):
                x, yy, zz = xm + sx * xh, y, zm + sz * zh
                if j >= 3:
                    q = cara * (.97 if j == 3 else .66)
                    if sz > 0:                               # quijada
                        x = sx * q
                        largo = min(zh, 62 * e)
                        zz = ad - (1 - sz) * largo * (1 if j == 3 else .9)
                    elif ymel:                               # pelo que baja por detras
                        yb = ymel if j == 4 else (ys[2] + ymel) / 2 if ymel < ym else ym
                        i = int(min(yb, ymel - 3))
                        h = self.anchoPelo(i, xh)
                        at_ = S.l[i] - cS if not fondo else max(S.l[i] - cS, R[2][3])
                        yy, x = yb - (28 * e if j == 4 and abs(sx) > .8 and ymel > yc + 40 * e else 0), sx * h      # la punta cae en U, no como tabla
                        zz = at_ + (1 + sz) * min(60 * e, (ad - at_) * .5, max(self.pelo[S][1][i] - cS - at_, 26 * e) / 2 / (.80 if j == 3 else 1))
                    elif j == 4:                             # nuca
                        x, zz = sx * cuello * 1.02, nuca + (1 + sz) * 26 * e
                    else:
                        x = sx * min(max(self.hwF[int(yc - 38 * e):int(yc - 16 * e)].max(), cara), (R[2][2] - R[2][1]) / 2 * 1.04)
                if suelto and sz > 0 and j in (2, 3):
                    x = np.sign(sx) * cara * ((.80 if abs(sx) < .8 else 1.05) if j == 2 else .76 if abs(sx) < .8 else .97)
                    zz = ad - 4 * e if abs(sx) < .8 else xf[yn] - cS - lob
                fp.append(self.pt(x, yy, zz))
                fd.append((self.cF + x, yy, cS + zz, self.cB - x, ang))
            PV.append(fp)
            DV.append(fd)
        # tira
        w, h = sum(COL_CABEZA), FILAS_CABEZA
        u = acumula(COL_CABEZA)
        largo = np.cumsum([0] + [np.hypot(ys[j + 1] - ys[j], .5 * (R[j + 1][4] - R[j][4])) for j in range(4)])
        v = largo / largo[-1]
        us = [[(u[k], u[k + 1]) for k in range(8)]] * 5
        d, bien = P.hornear(w, h, us, [[q] * 9 for q in v], DV, 2)
        yF = yS = yB = d[..., 1]
        if 'ala' in o:                                       # el ala va aparte: lo que tapa se rellena con el pelo que asoma debajo, en espejo
            f = np.arange(*o['ala'])
            lin = np.interp(d[..., 2], [S.l[f].min(), S.r[f].max()], [np.median(f[S.l[f] <= S.l[f].min() + 2]), np.median(f[S.r[f] >= S.r[f].max() - 2])])
            bajo = lambda y, y0, y1: 2 * y1 - rebote(2 * y1 - y, y1, 2 * y1 - y0)
            if 'banda' in o:                                 # la cinta del sombrero cae a otra altura en cada vista: se lleva a la del perfil
                sa, sd, bf, bb = o['banda']
                cinta = np.interp(d[..., 2], [cS + R[1][3], cS + R[1][4]], [sa, sd])
                q = yF + bf - cinta                           # abajo de la cinta, la misma paja de arriba: la de la hoja ya es el ala
                q = np.where(q > bf + 12 * e, np.maximum(2 * bf - q, bf - 42 * e), q)
                yF, yB = np.where(yF < lin, q, yF), np.where(yB < lin, yB + bb - cinta, yB)
            bajoAla = d[..., 1] > lin
            yS = np.where(bajoAla, bajo(yS, lin + 19 * e, yc + 2 * e), rebote(yS, lin - 16 * e, lin - 6 * e))
        an = grado(d[..., 4])
        # la cara de la malla es ancha y plana: entre el corte y la oreja el perfil se recorre para no repetir el rabillo del ojo
        meta = o.get('meta') or float(np.clip(np.interp(.86 * cara / ((R[2][2] - R[2][1]) / 2), [.46, .95], [22.5, 67.5]), 36, 60))
        p = xf[yn] - d[..., 2]
        z = lambda sz: xf[yn] - cS - (R[2][3] + R[2][4]) / 2 - sz * (R[2][4] - R[2][3]) / 2
        pm, p6, p11, p15 = z(np.interp(meta, [22.5, 67.5], [.97, .42])), z(.42), z(-.42), z(-.97)
        if suelto:
            meta = o.get('meta', 25)
            pm, p6 = np.interp(meta, [22.5, 67.5], [z(.97), lob]), lob
            p11 = max(p11, p6 + 6 * e)
        q0, q1 = max(pm, o.get('rabillo', 37) * e), max(p6, o.get('oreja', 55) * e)
        xS = d[..., 2] + np.where((p > 0) & (p < p15), p - np.interp(p, [0, pm, p6, p11, p15], [0, q0, q1, max(p11, q1 + p11 - p6), max(p15, q1 + p11 - p6 + 8 * e)]), 0)
        tF, tS, tB = muestra(F.im, d[..., 0], yF), muestra(S.im, xS, yS), muestra(B.im, d[..., 3], yB)
        if 'ala' in o:                                       # atras, lo que tapa el ala es el pelo que asoma junto a la oreja en el perfil
            a, b, ya, yb = o['patron']
            tP = muestra(S.im, rebote(b - S.x0 + (an - 96) / 90 * 80 * e, a - S.x0, b - S.x0), rebote(yb + (d[..., 1] - yb) + 200 * (yb - ya), ya, yb))
            k = (paso(an, 98, 108) * bajoAla)[..., None]
            tS, tB = [q * (1 - k) + tP * k for q in (tS, tB)]
        if ymel:                                             # lo que baja de la nuca es puro pelo: ni cuello ni ropa
            k = (paso(an, 100, 112) * paso(d[..., 1], yc - 40 * e, yc - 26 * e))[..., None]
            tS, tB = tS * (1 - k) + muestra(self.pelo[S][0], xS, yS) * k, tB * (1 - k) + muestra(self.pelo[B][0], d[..., 3], yB) * k
        izq = d[..., 4] > 0                                  # el perfil es del lado derecho: lo que solo trae ese lado se borra en el otro
        if 'soloDer' in o:
            tS = np.where(izq[..., None], muestra(self.sinAdorno, xS, yS), tS)
        q = es_piel(tS) * (1 - es_piel(tF))
        # corte entre vistas: de preferencia donde termina la cara, antes de la oreja, la patilla y el pelo que se asoman de frente
        kS, kB = np.zeros(an.shape), np.zeros(an.shape)
        ang = np.interp((np.arange(w * 2) + .5) / (w * 2), u, [c[0] for c in SEC_CABEZA])
        for lado in (-1, 1):
            m = (np.where(ang > 180, ang - 360, ang) * lado) > 0
            g = np.where(m, grado(ang), -1)
            pena = np.zeros(an.shape)
            j = np.where(m)[0][np.argsort(g[m])]
            pena[:, j] = np.cumsum(q[:, j] * (g[j] > 34), 1) * .06
            kS += empalme(tF, tS, g, *o.get('corte', (meta - 1, meta + 4) if suelto else (32, 68)), meta, pena) * m
            kB += empalme(tS, tB, g, 100, 152, 128, r=4) * m
        T = tF * (1 - kS)[..., None] + tS * (kS * (1 - kB))[..., None] + tB * kB[..., None]
        T = P.rellenar(T, bien, 6)
        T = nitido(junta(T, 2), 1, .45)
        self.tex['cabeza'] = T
        ao = [1, 1, 1, .97, .88]
        self.tubo('cabeza', [float(q) for q in u], [dict(p=PV[j], v=float(v[j]), w=1, ao=ao[j]) for j in range(5)], g=1)
        # coronilla: abanico con el mismo pelo de la orilla
        self.tex['coronilla'] = P.coronilla(T, np.ones(8), 24)
        r = np.array(PV[0])
        c0 = [float((r[:8, 0].max() + r[:8, 0].min()) / 2), float(self.Y(y0 + 1)), float((r[:, 2].max() + r[:, 2].min()) / 2)]
        hx, hz = np.ptp(r[:, 0]) / 2 / .95, np.ptp(r[:, 2]) / 2 / .97
        uv = lambda p: [.5 + (p[0] - c0[0]) / hx * .46, .5 + (p[2] - c0[2]) / hz * .46]
        for k in range(8 if self.ahorro == 0 else 6):
            q = [PV[0][k], PV[0][k + 1], c0] if self.ahorro == 0 else [PV[0][0], PV[0][k + 1], PV[0][k + 2]]
            self.cara('coronilla', q, [uv(p) for p in q], 1, g=1)
        # nariz: dos triangulos con la textura de la cara
        yt, yb_, zt = yn + 2, min(ynar + 7 * e, ym - 2), xf[ynar] - cS
        zc = lambda y: np.interp(y, [ys[2], ys[3]], [R[2][4], R[3][4]])
        hw = lambda y: np.interp(y, [ys[2], ys[3]], [cara * .80, cara * .76] if suelto else [R[2][2] * .46, cara * .97 * .46])
        vv = lambda y: float(np.interp(y, [ys[2], ys[3]], [v[2], v[3]]))
        uu = lambda x, y: float(u[3] + (u[4] - u[3]) * (.5 + .5 * x / hw(y)))
        A = 11 * e
        q = dict(P=(0, yt, zc(yt) * 1.0), L=(-A, yb_, zc(yb_) - .5), R=(A, yb_, zc(yb_) - .5), T=(0, ynar + 2 * e, max(zt, zc(ynar) + 3)))
        if not o.get('sinNariz'):
            for t, ao in (('LTP', [.88, .96, .98]), ('TRP', [.96, .86, .98]), ('LRT', [.8, .8, .9])):
                self.cara('cabeza', [self.pt(*q[k]) for k in t], [[uu(q[k][0], q[k][1]), vv(q[k][1])] for k in t], 1, ao=ao)
        # por abajo la quijada y el pelo cierran hacia el cuello
        q, N = PV[4], self.pt(0, yc - 6 * e, 0)
        for k in range(8) if ymel else range(1, 6):
            self.cara('cabeza', [N, q[k + 1], q[k]], [[.5, .99], [float(u[k + 1]), 1], [float(u[k]), 1]], 1, g=1, ao=[.45, .88, .88])
        self.ys, self.R = ys, R
        if 'ala' in o:
            self.ala()
        if self.vis:
            self.visera()
        if 'penacho' in o:
            self.penacho()

    def melena(self):
        """Hasta donde baja el pelo por la espalda (0 = no pasa de la nuca)."""
        B, e, c = self.B, self.e, int(self.cB)
        ref = np.median(B.im[int(self.ojos - 6 * e):int(self.ojos + 8 * e), c - int(25 * e):c + int(25 * e)].reshape(-1, 3), 0)
        for y in range(int(self.yc - 20 * e), int(self.yc + 220 * e)):
            z = B.im[y:y + 4, c - int(22 * e):c + int(22 * e)]
            if (np.abs(z - ref).sum(-1) < 75).mean() < .4:
                break
        return 0 if y < self.yc - 2 * e else int(min(y, self.yc + 74 * e))

    def anchoPelo(self, y, xh):
        """Medio ancho del pelo en ese renglon: la silueta mientras no salgan los hombros, o la coleta si es mas angosta."""
        h = (self.B.r[y] - self.B.l[y]) / 2
        return float(min(h, xh * 1.12, max(self.pelo[self.B][2][y] * 1.06, 15 * self.e)))

    def mechon(self, v, x0, ymel):
        """(imagen con el color del pelo extendido hacia afuera, orilla izquierda y derecha, medio ancho) de lo que baja de la nuca. x0 = por donde pasa la coleta."""
        e, y0 = self.e, int(self.yc - 44 * self.e)
        y1 = min(int(ymel + 30 * e), len(v.l))
        c = int(x0(y0))
        ref = np.median(v.im[y0 - int(24 * e):y0, c - int(9 * e):c + int(9 * e)].reshape(-1, 3), 0)
        p = suave(v.im[y0:y1], 1)
        croma = np.abs((p + 14) / (p + 14).sum(-1, keepdims=True) - (ref + 14) / (ref + 14).sum()).sum(-1)
        m = (croma < self.o.get('croma', .075)) & (brillo(p) < brillo(ref) + 46) & v.m[y0:y1]
        m = P.minimo(P.maximo(m.astype(float), 3), 4) > .5
        l, r = v.l.copy(), v.r.copy()
        dentro = np.ones(v.m.shape, bool)
        dentro[y0:y1] = False
        a, b = None, None
        for k, y in enumerate(range(y0, y1)):                # la mancha que sigue desde arriba
            z = np.diff(np.r_[0, m[k].astype(int), 0])
            t = [(i, j) for i, j in zip(np.where(z == 1)[0], np.where(z == -1)[0]) if j - i > 5 * e and (i < b and j > a if a is not None else i <= c <= j)]
            if t:
                a, b = max(t, key=lambda q: q[1] - q[0])
                dentro[y, a:b] = True
            if a is not None:
                l[y], r[y] = a, b
        dentro[:y0] = v.m[:y0]
        dentro[y1:] = False
        im = v.im.copy()
        im[y0:] = sangrar(v.im, dentro)[y0:]
        return im, r, alisar((r - l) / 2, int(4 * e)), l


    # ── Sombrero, visera y cosas a la espalda ────────────────────────────────
    def ala(self):
        """Disco de ocho lados con la inclinacion del perfil. El color sale de lo que asoma a los lados, de adentro hacia la orilla."""
        F, S, B, e = self.F, self.S, self.B, self.e
        ya, yb = self.o['ala']
        f = np.arange(ya, yb)
        W = max((F.r - F.l)[f].max(), (B.r - B.l)[f].max()) / 2
        z0, z1 = S.l[f].min() - self.cS, S.r[f].max() - self.cS
        yz = [float(np.median(f[o <= o.min() + 2])) for o in (S.l[f], -S.r[f])]          # altura de la orilla de atras y de la de adelante
        yx = float(np.mean([np.median(f[o <= o.min() + 2]) for o in (F.l[f], -F.r[f], B.l[f], -B.r[f])]))
        zm, zh = (z0 + z1) / 2, (z1 - z0) / 2
        n = 32
        q = rejilla(n, n, 1)[0] * 2 - 1
        rho, h = np.hypot(q[None], q[:, None]), self.R[1][2] / W
        T = np.zeros((n, n, 3))
        for v, c, s in ((F, self.cF, 1), (B, self.cB, -1)):
            for l in (-1, 1):
                x = c + l * W * np.clip(h + (1 - h) * (rho - h) / (1 - h), h + .04, .97)
                i = np.clip(x.round().astype(int), 0, v.m.shape[1] - 1)
                m = v.m[ya - int(12 * e):yb + int(4 * e)]
                y = ya - int(12 * e) + (m * np.arange(len(m))[:, None]).sum(0) / np.maximum(m.sum(0), 1)
                T += muestra(v.im, x, y[i]) * (np.clip(.5 + l * s * q[None] * 2, 0, 1) / 2)[..., None]
        if 'orla' in self.o:                                 # bordado de la orilla: un tramo del frente, en espejo, alrededor
            x0, x1, y0, y1, r0 = self.o['orla']
            g = np.abs(np.arctan2(q[None], q[:, None] + 1e-6)) * W * .85
            g = x0 + (x1 - x0) - np.abs(np.mod(g, 2 * (x1 - x0)) - (x1 - x0))
            r = np.maximum(np.abs(q[None]), np.abs(q[:, None])) * .45 + rho * .55
            k = (r > r0) & (rho < 1.12)
            T = np.where(k[..., None], muestra(F.im, g - F.x0, y1 + (y0 - y1) * np.clip((r - r0) / (.98 - r0), 0, 1)), T)
        self.tex['ala'] = T
        P8 = [(np.sin(a), np.cos(a)) for a in np.radians(np.arange(8) * 45 + 22.5)]
        alto = lambda x, z: yx * abs(x) + (yz[1] if z > 0 else yz[0]) * (1 - abs(x))
        p = [self.pt(x * W, alto(x, z), zm + z * zh) for x, z in P8]
        uv = [[.5 + x * .5, .5 + z * .5] for x, z in P8]
        for a, b, c in ((0, 1, 2), (0, 2, 3), (0, 3, 7), (3, 4, 7), (4, 5, 6), (4, 6, 7)):
            self.cara('ala', [p[a], p[b], p[c]], [uv[a], uv[b], uv[c]], 1, g=20)
            self.cara('ala', [p[c], p[b], p[a]], [uv[c], uv[b], uv[a]], 1, g=21, ao=[.85 if 'orla' in self.o else .55] * 3)

    def visera(self):
        F, S, e, cS = self.F, self.S, self.e, self.cS
        yt, zt, yb = self.vis                                 # punta y arranque de la visera
        w0, w1 = min(self.R[2][2], 44 * e) * .86, 27 * e
        i = int(yb)
        zf = S.r[i] - cS if S.r[i] - cS < zt - 4 * e else self.R[2][4]
        zf = min(zf, self.R[2][4] + 2 * e)
        n, hh = 24, 8
        uu, vv = rejilla(n, hh)
        y = (yb + 2 * e + vv * (yt + 3 * e - yb - 2 * e))[:, None]
        w = np.interp(vv, [0, 1], [w0, w1])[:, None]
        self.tex['vis'] = junta(muestra(F.im, self.cF + (uu[None] * 2 - 1) * w, y))
        p = [self.pt(-w0, yb, zf - 14 * e), self.pt(w0, yb, zf - 14 * e), self.pt(w1, yt, zt), self.pt(-w1, yt, zt)]
        uv = [[0, 0], [1, 0], [1, 1], [0, 1]]
        self.cara('vis', p[::-1], uv[::-1], 1, g=20)
        self.cara('vis', p, uv, 1, g=21, ao=[.5] * 4)

    def penacho(self):
        """Abanico de plumas de dos caras, echado hacia atras."""
        F, B, e = self.F, self.B, self.e
        ya, yb = self.o['penacho']
        n, hh = 56, 40
        W = max((v.r - v.l)[ya:yb].max() for v in (F, B)) / 2
        uu, vv = rejilla(n, hh)
        x, y = (uu[None] * 2 - 1) * W, (ya + vv * (yb + 14 * e - ya))[:, None]
        self.tex['pen'] = nitido(np.concatenate([junta(muestra(v.im, c + x, y)) for v, c in ((F, self.cF), (B, self.cB))]), 1, .3)
        P8 = []
        for a in np.radians(np.linspace(-96, 96, 8)):         # radio de la silueta en cada direccion
            t = np.arange(10, 400)
            px, py = np.round(self.cF + np.sin(a) * t).astype(int), np.round(yb - np.cos(a) * t).astype(int)
            ok = F.m[np.clip(py, 0, None), np.clip(px, 0, F.m.shape[1] - 1)] & (py >= 0)
            k = t[ok].max() * 1.0
            P8.append((np.sin(a) * k, yb - np.cos(a) * k))
        zb = self.R[1][4] - 26 * e
        p = [self.pt(x, y, zb - max(0, yb - y) * .5 - abs(x) * .85) for x, y in P8]
        c = self.pt(0, yb + 8 * e, zb)
        uv = lambda x, y, d: [.5 + (-x if d else x) / W / 2, float(np.clip((y - ya) / (yb + 14 * e - ya), 0, 1)) * .49 + (.51 if d else 0)]
        for i in range(7):
            a, b = P8[i], P8[i + 1]
            self.cara('pen', [c, p[i + 1], p[i]], [uv(0, yb + 8 * e, 0), uv(*b, 0), uv(*a, 0)], 1, g=20)
            self.cara('pen', [c, p[i], p[i + 1]], [uv(0, yb + 8 * e, 1), uv(*a, 1), uv(*b, 1)], 1, g=21)

    def cajas(self):
        """Mochila, guitarra, patineta, caja: prisma pegado a la espalda con su vista de espalda y su costado."""
        S, B, e = self.S, self.B, self.e
        for k, (s0, s1, sy0, sy1, b0, b1, by0, by1, *mas) in enumerate(self.o['caja']):
            z0, z1 = s0 - S.x0 - self.cS, s1 - S.x0 - self.cS + (10 * e if b1 - b0 > 60 else 2 * e)
            x0, x1 = self.cB - (b0 - B.x0), self.cB - (b1 - B.x0)                       # x0 = su derecha en la imagen = -x
            y0, y1 = (sy0 + by0) / 2, (sy1 + by1) / 2
            ch, h = cuatro((b1 - b0) * self.s * DENS), cuatro((y1 - y0) * self.s * DENS)
            cl = cuatro(max(8, (z1 - z0) * self.s * DENS))
            uu, vv = rejilla(ch, h)
            m = 3 * e
            a = muestra(B.crudo, b0 - B.x0 + m + uu[None] * (b1 - b0 - 2 * m), (by0 + m + vv * (by1 - by0 - 2 * m))[:, None])
            uu, _ = rejilla(cl, h)
            b = muestra(S.im, s0 - S.x0 + m + uu[None] * (s1 - s0 - 2 * m), (sy0 + m + vv * (sy1 - sy0 - 2 * m))[:, None])
            n, forma = f'caja{k}', self.o.get('forma', {}).get(k)
            self.tex[n] = nitido(np.concatenate([junta(a), junta(b)], 1), 1, .3)
            f = ch / (ch + cl)
            ua, ub = [0, f - 1 / (ch + cl)], [f + .5 / (ch + cl), 1]
            r = 5 * e                                         # la cara de atras es un poco mas chica: cantos suaves
            f = np.arange(int(sy0), int(sy1))
            baja = float(np.clip((f[np.argmax(S.l[f] <= s0 - S.x0 + .22 * (s1 - s0))] - sy0) / (sy1 - sy0), 0, .3))       # tapa inclinada, como el perfil
            yt, vt = y0 + max(r, baja * (y1 - y0)), max(.07, baja)
            at = [(x0 - r, yt), (x1 + r, yt), (x1 + r, y1 - r / 2), (x0 - r, y1 - r / 2)]
            ad = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
            if forma and mas:                                 # bolsa al costado: el contorno es el del perfil y el canto la vista de espalda
                X = [(x - s0 - m) / (s1 - s0 - 2 * m) for x, _ in forma]
                uv = [[ub[0] + (ub[1] - ub[0]) * float(np.clip(q, 0, 1)), float(np.clip((y - sy0 - m) / (sy1 - sy0 - 2 * m), 0, 1))] for q, (_, y) in zip(X, forma)]
                A, D = [[self.pt(x, y, z - S.x0 - self.cS) for z, y in forma] for x in (x1, x0)]
                N = len(forma)
                for i in range(1, N - 1):
                    self.cara(n, [A[0], A[i + 1], A[i]], [uv[0], uv[i + 1], uv[i]], 0, g=22)
                                                          # la cara que da al cuerpo no se ve: no se gastan triangulos
                for i in range(N):
                    j = (i + 1) % N
                    if min(forma[i][1], forma[j][1]) > sy1 - 25:      # la base no se ve
                        continue
                    self.cara(n, [A[i], A[j], D[j], D[i]], [[ua[1] * .9, uv[i][1]], [ua[1] * .9, uv[j][1]], [.1 * ua[1], uv[j][1]], [.1 * ua[1], uv[i][1]]], 0, g=24)
                continue
            if forma:                                         # contorno propio (en px de la hoja): caras de atras y canto alrededor
                A, D = [[self.pt(self.cB - (x - B.x0), y, z) for x, y in forma] for z in (z0, z1 + 26 * e)]
                uv = [[ua[1] * float(np.clip((x - b0 - m) / (b1 - b0 - 2 * m), 0, 1)), float(np.clip((y - by0 - m) / (by1 - by0 - 2 * m), 0, 1))] for x, y in forma]
                N = len(forma)
                for i in range(1, N - 1):
                    self.cara(n, [A[0], A[i + 1], A[i]], [uv[0], uv[i + 1], uv[i]], 0, g=22)
                for i in range(N):
                    j = (i + 1) % N
                    self.cara(n, [A[i], A[j], D[j], D[i]], [[ub[0], uv[i][1]], [ub[0], uv[j][1]], [ub[1], uv[j][1]], [ub[1], uv[i][1]]], 0, g=23)
                continue
            hunde = 26 * e if not mas and b1 - b0 > 60 else 0  # se mete en la espalda, que es curva: de lado no debe verse aire entre las dos
            A, D = [self.pt(x, y, z0) for x, y in at], [self.pt(x, y, z1 + hunde) for x, y in ad]
            V = [0, 0, 1, 1]
            self.cara(n, [A[3], A[2], A[1], A[0]], [[ua[0], 1], [ua[1], 1], [ua[1], baja], [ua[0], baja]], 0, g=22)
            self.cara(n, [D[3], A[3], A[0], D[0]], [[ub[1], 1], [ub[0], 1], [ub[0], baja], [ub[1], 0]], 0, g=23)
            self.cara(n, [A[2], D[2], D[1], A[1]], [[ub[0], 1], [ub[1], 1], [ub[1], 0], [ub[0], baja]], 0, g=24)
            self.cara(n, [A[0], A[1], D[1], D[0]], [[ua[0], vt], [ua[1], vt], [ua[1], .02], [ua[0], .02]], 0, g=25)
            if mas:                                           # bulto que tambien se ve por delante
                self.cara(n, [D[2], D[3], D[0], D[1]], [[ua[0], 1], [ua[1], 1], [ua[1], 0], [ua[0], 0]], 0, g=26)

    def delante(self):
        """Caja que cuelga al frente (camara): cara con la vista de frente y cantos con el perfil."""
        F, S, e = self.F, self.S, self.e
        f0, f1, y0, y1, s0, s1 = self.o['delante']
        ch, h, cl = cuatro((f1 - f0) * self.s * DENS), cuatro((y1 - y0) * self.s * DENS), 8
        uu, vv = rejilla(ch, h)
        yy = (y0 + 2 + vv * (y1 - y0 - 4))[:, None]
        a = junta(muestra(F.crudo, f0 - F.x0 + 2 + uu[None] * (f1 - f0 - 4), yy))
        uu, _ = rejilla(cl, h)
        self.tex['frente'] = nitido(np.concatenate([a, junta(muestra(S.im, s0 - S.x0 + 6 + uu[None] * (s1 - s0 - 9), yy))], 1), 1, .3)
        q = ch / (ch + cl)
        z0, z1 = [z - S.x0 - self.cS for z in (s0, s1)]
        x0, x1 = [x - F.x0 - self.cF for x in (f0, f1)]
        A, D = [[self.pt(x, y, z) for x, y in ((x0, y1), (x1, y1), (x1, y0), (x0, y0))] for z in (z1, z0 - 30 * e)]
        u = [0, q - .04, q + .04, 1]
        self.cara('frente', A, [[u[0], 1], [u[1], 1], [u[1], 0], [u[0], 0]], 0, g=22)
        self.cara('frente', [A[1], D[1], D[2], A[2]], [[u[3], 1], [u[2], 1], [u[2], 0], [u[3], 0]], 0, g=23)
        self.cara('frente', [D[0], A[0], A[3], D[3]], [[u[2], 1], [u[3], 1], [u[3], 0], [u[2], 0]], 0, g=24)
        self.cara('frente', [A[3], A[2], D[2], D[3]], [[u[2], .1], [u[2], .9], [u[3], .9], [u[3], .1]], 0, g=25)

    def tira(self):
        """Tira de dos caras vista de espalda (el puño del baston): pares de puntos (izquierda, derecha) y su lugar en el perfil."""
        B, z, P2 = self.B, self.o['tira'][0] - self.S.x0 - self.cS, self.o['tira'][1]
        n = 4
        uu, vv = rejilla(n, 24)
        P2 = np.array(P2, float)
        t = vv * (len(P2) - 1)
        q = np.dstack([np.interp(t, range(len(P2)), P2[:, k]) for k in range(4)])[0]
        k = .18 + .64 * uu[None]
        self.tex['tira'] = junta(muestra(B.im, q[:, 0:1] * (1 - k) + q[:, 2:3] * k - B.x0, q[:, 1:2] * (1 - k) + q[:, 3:4] * k))
        p = [[self.pt(self.cB - (r[i] - B.x0), r[i + 1], z) for i in (0, 2)] for r in P2]
        v = np.linspace(0, 1, len(P2))
        for i in range(len(P2) - 1):
            a, b, c, d = p[i][0], p[i][1], p[i + 1][1], p[i + 1][0]
            uv = [[0, float(v[i])], [1, float(v[i])], [1, float(v[i + 1])], [0, float(v[i + 1])]]
            self.cara('tira', [a, b, c, d], uv, 0, g=27)
            self.cara('tira', [d, c, b, a], uv[::-1], 0, g=28)

    def correa(self):
        """Correa de una bolsa al costado: cinta pegada al pecho, al hombro y a la espalda. (ancho, puntos del frente de abajo a arriba, puntos de
        la espalda de arriba a abajo), en px de la hoja; un tercer numero es su lugar en el perfil y ahi ya no va pegada al cuerpo; el color sale de los puntos del frente."""
        F, B, e = self.F, self.B, self.e
        w, pf, pb = self.o['correa']
        q = np.array([r[:2] for r in pf], float)
        uu, vv = rejilla(4, 40)
        y = (q[0, 1] + vv * (q[-1, 1] - q[0, 1]))[:, None]
        self.tex['correa'] = junta(muestra(F.im, np.interp(y, q[::-1, 1], q[::-1, 0]) - F.x0 + (uu[None] - .5) * (w - 3), y))

        def borde(x, y, atras):
            i = max(y, self.ysh - 10 * e)
            h, (at, ad) = self.tor[int(i)], self.fondoTorso(i)
            x = float(np.clip(x, -h - 3 * e, h + 3 * e))
            k = float(np.clip((1 - abs(x) / h) / .4, 0, 1))
            return self.pt(x, y, (at + ad) / 2 + (-1 if atras else 1) * ((ad - at) / 2 * k + 9 * e))
        p = [[self.pt(x - F.x0 - self.cF + d, y, z[0] - self.S.x0 - self.cS) if z else borde(x - F.x0 - self.cF + d, y, False) for d in (-w / 2, w / 2)] for x, y, *z in pf] + [[self.pt(self.cB - (x - B.x0) + d, y, z[0] - self.S.x0 - self.cS) if z else borde(self.cB - (x - B.x0) + d, y, True) for d in (-w / 2, w / 2)] for x, y, *z in pb]
        v = [(r[1] - pf[0][1]) / (pf[-1][1] - pf[0][1]) for r in (*pf, *pb)]
        for i in range(len(p) - 1):
            a, b = [float(np.clip(q, 0, 1)) for q in v[i:i + 2]]
            b = b if i != len(pf) - 1 else max(0, a - .15)     # el tramo del hombro
            self.cara('correa', [p[i][0], p[i][1], p[i + 1][1], p[i + 1][0]], [[0, a], [1, a], [1, b], [0, b]], 0, g=27)

    # ── Torso ────────────────────────────────────────────────────────────────
    def fondoTorso(self, y):
        """(atras, adelante) del torso en el perfil, sin mochila, coleta ni pelo largo."""
        S, e, cS = self.S, self.e, self.cS
        at, ad = S.l[int(y)] - cS, min(S.r[int(y)] - cS, self.o.get('pecho', 999) * e)
        if 'espalda' in self.o or 'caja' in self.o or 'cola' in self.o or (self.ymel > self.yc + 20 * e and not self.o.get('manto')):
            y2 = int(self.yhip + 70 * e)                     # recta de la nuca a la cadera
            y1 = self.yc + 6 * e
            t = np.clip((y - y1) / (y2 - y1), 0, 1)
            recta = self.nuca * (1 - t) + (S.l[y2] - cS) * t - self.o.get('espalda', 12) * e * np.sin(np.pi * min(1, t * 1.15)) ** .6
            at = max(at, recta)
        return at, ad

    def parejo(self, v, c, s, x, y):
        """Color de la tela junto a la orilla x, renglon por renglon y sin dibujo: la mediana a lo ancho y a lo alto quita botones,
        pliegues y sombra del brazo, pero deja cinto, franjas y bastilla."""
        q = np.median(muestra(v.sinSombra(), c + s * (x - np.linspace(3, 26, 12)[None] * self.e), y), 1)
        r = max(1, int(self.o['panel'] * self.e / float(np.ptp(y)) * len(y)))
        q = np.pad(q, [(r, r), (0, 0)], mode='edge')
        q = np.median([q[k:len(q) - 2 * r + k] for k in range(2 * r + 1)], 0)
        return np.dstack([alisar(q[:, k], 1) for k in range(3)]).reshape(len(y), 1, 3)

    def copias(self, T, lista, y, t, largo, esq=0):
        """Pega en el costado tela copiada de un cuadro de la hoja, en mosaico espejeado. Cada copia: (y0, y1, vista, x0, x1, ya, yb) y, si no
        va de orilla a orilla, t de atras y de adelante arriba y abajo (1 = esquina del frente, 0 = centro del costado, -1 = la de atras).
        x0 = None: sigue justo donde termina la cara del frente (F) o de la espalda (B), asi el dibujo da la vuelta sin cortarse."""
        onda = lambda a, n: n - np.abs(np.mod(a, 2 * n) - n)
        for r0, r1, v, x0, x1, q0, q1, *lim in lista:
            a0, a1, b0, b1 = lim or (-1, 1, -1, 1)
            v, k = getattr(self, v), np.clip((y - r0) / (r1 - r0), 0, 1)
            a, b = a0 + (b0 - a0) * k, a1 + (b1 - a1) * k
            px, der = (1 + t if v is self.B else 1 - t) * largo, 1
            if x0 is None:
                x0, der = (self.cB - esq, -1) if v is self.B else (self.cF + esq, 1)
                x0 = x0 + v.x0
            q = muestra(v.im, x0 - v.x0 + der * onda(px, np.maximum(der * (x1 - x0), 4)), q0 + onda(y - r0, q1 - q0))
            k = paso(y, r0 - 1.5, r0 + 1.5) * (1 - paso(y, r1 - 1.5, r1 + 1.5))
            k = k * np.where(a <= -1, paso(t, -1, -.84), paso(t, a - .02, a + .02)) * np.where(b >= 1, 1 - paso(t, .84, 1), 1 - paso(t, b - .02, b + .02))
            T = T + (q - T) * k[..., None]
        return T

    def torso(self):
        """Seis caras: el frente y la espalda son la vista tal cual (sin deformar) y los costados salen del perfil, menos lo que
        tapa el brazo, que se toma de la orilla del frente o de la espalda."""
        F, S, B, e = self.F, self.S, self.B, self.e
        yc, ysh, yhip, tor, cS = self.yc, self.ysh, self.yhip, self.tor, self.cS
        y1, y3 = int(yc + .5 * (ysh - yc)), int(ysh + 62 * e)
        med = lambda y: np.array([tor[int(y)], *self.fondoTorso(y)])
        ys = [yc - 14 * e, y1, ysh, y3, yhip]                # el primero queda dentro de la cabeza
        # cintura, panza o busto: el renglon que mas se sale de la recta entre el pecho y la cadera
        r = np.arange(int(y3 + 40 * e), int(yhip - 36 * e), 3)
        M = np.array([med(y) for y in r])
        recta = med(y3) + (med(yhip) - med(y3)) * ((r - y3) / (yhip - y3))[:, None]
        sale = np.abs(M - recta).max(1)
        if sale.max() > 7 * e and self.ahorro < 2:
            ys.insert(4, int(r[int(sale.argmax())]))
        ya, yb, R = self.o.get('nace', yc + 5 * e), yhip, []  # nace = desde que renglon se ve la ropa: una cobija o un rebozo sube hasta el pelo
        for j, y in enumerate(ys):
            if j == 0:
                at, ad = self.nuca + 2 * e, S.r[int(yc + 14 * e)] - cS
                h, ad = self.cuello * 1.02, min(ad, at + 70 * e)
            else:
                h, at, ad = med(y)
                h += 0 if j < 3 else 1.5 * e
            R.append((max(y, ya), h, (at + ad) / 2, (ad - at) / 2))
        R = np.array(R)
        XF, Z0, Z1 = .6 * R[:, 1].max(), (R[:, 2] - R[:, 3]).min(), (R[:, 2] + R[:, 3]).max()
        cF, cL, cB = COL_TORSO
        w, h = sum(COL_TORSO), cuatro((yb - ya) * self.s * DENS)
        _, vv = rejilla(4, h)
        y = (ya + vv * (yb - ya))[:, None]
        yr, i = R[:, 0] + np.arange(len(R)) * 1e-6, np.clip(np.round(y).astype(int), 0, len(tor) - 1)
        T = np.zeros((h * 3, w * 3, 3))
        x = (rejilla(cF, 4)[0] * 2 - 1)[None] * XF
        T[:, :cF * 3] = muestra(F.im, self.cF + x, y)
        T[:, (cF + cL) * 3:] = muestra(B.im, self.cB + x, y)
        z = Z0 + rejilla(cL, 4)[0][None] * (Z1 - Z0)
        hh, zm, zh = [np.interp(y, yr, R[:, k]) for k in (1, 2, 3)]
        t = np.clip((z - zm) / zh, -1, 1)
        l = -1 if self.o.get('limpio') else 1
        yy = np.arange(len(tor))
        h6 = .6 * np.interp(yy, yr, R[:, 1])

        def orilla(v, s):                                    # hasta donde hay ropa limpia, sin la sombra del brazo y sin brincos entre renglones
            q = self.tope(v, s, yy)
            q = np.where(yy < ysh + 36 * e, q[int(ysh + 36 * e)], q)
            q = alisar(q, int(14 * e)) - self.o.get('franja', 0) * e
            return np.maximum(q - (6 * e if 'panel' in self.o else np.clip(.4 * (q - h6), 4 * e, 14 * e)), h6 + 4 * e)[i]
        largo = np.hypot(.4 * hh, zh)                        # px que mide la cara del costado, para que la tela no cambie de tamaño
        xF, xB = [rebote(.6 * hh + (1 - np.abs(t)) * largo, np.maximum(.6 * hh - 6 * e, orilla(v, s) - 26 * e), orilla(v, s)) for v, s in ((False, -l), (True, l))]
        if 'panel' in self.o:                                # el costado es de un solo color: el de la orilla, parejo y sin repetir el dibujo
            xF, xB = [np.minimum(hh * (1 - .4 * np.abs(t)), orilla(v, s)) for v, s in ((False, -l), (True, l))]
        arriba = (1 - paso(y, ysh - 6 * e, ysh + 30 * e)) * ('sisa' not in self.o)      # el hombro se ve completo de frente y de espalda: ahi manda su lugar exacto
        xF, xB = [q * (1 - arriba) + hh * (1 - .4 * np.abs(t)) * arriba for q in (xF, xB)]
        cose = self.o.get('cose', (0, 0))                     # una franja que atras cae a otra altura: el costado la lleva en diagonal
        yB = y + (cose[1] - cose[0]) * (1 - np.abs(t)) * (1 - paso(np.abs(y - cose[0]), 30 * e, 60 * e))
        tF, tB = muestra(F.sinSombra(), self.cF - xF * l, y), muestra(B.sinSombra(), self.cB + xB * l, yB)
        g = np.median(100 * (1 - np.abs(t)), 0)              # 0 = orilla de adelante o de atras, 100 = centro del costado
        if 'panel' in self.o:
            for v, c, s in ((F, self.cF, -l), (B, self.cB, l)):
                C, q = tF if v is F else tB, self.parejo(v, c, s, orilla(v is B, s), y) + np.zeros((1, t.shape[1], 1))
                C = C + (q - C) * (empalme(C, q, g, 6, 52, 24, fuerza=.03) * (1 - arriba))[..., None]
                tF, tB = (C, tB) if v is F else (tF, C)
        if any(q[5] - q[4] > 120 for q in self.o.get('caja', ())):      # atras la mochila tapa la ropa: el costado sale todo del frente
            tB = tF
        x = z + cS
        sD, sA, vD, vA = self.ropaPerfil(np.broadcast_to(x, t.shape), y)
        a0 = S.l[i] + 3 * e
        cuello = 1 - paso(y, y1 - 14 * e, y1 - 2 * e)        # en el cuello no hay brazo
        q = muestra(S.im, np.clip(x, a0, S.r[i] - 3 * e), y)
        nada = 1 if self.o.get('limpio') else 0
        baja = paso(y, ysh + 4 * e, ysh + 34 * e)            # en la caida del hombro el perfil viene muy apretado
        tm = np.median(t, 0)
        kc = np.abs(tm)
        lado_ = []
        for cara_, vis, tela, m in ((tF, vD, sD, tm >= 0), (tB, vA, sA, tm < 0)):
            g = np.where(m, 100 * (1 - kc), -1)               # 0 = orilla de adelante o de atras, 100 = centro del costado
            k = np.where(m, empalme(cara_, tela, g, 14, 62, 34, fuerza=.03), 0)[..., None] * (vis * (1 - nada) * baja)[..., None]
            lado_.append(cara_ * (1 - k) + tela * k)
        k = empalme(lado_[1], lado_[0], tm * 100, -34, 34, 0, fuerza=.02, r=4)[..., None]
        tela = lado_[1] * (1 - k) + lado_[0] * k
        tela = self.copias(tela, self.o.get('costado', ()), y, t, largo, .6 * hh)
        k = (cuello * paso(1 - np.abs(t), .16, .5))[..., None]
        T[:, cF * 3:(cF + cL) * 3] = self.copias(tela * (1 - k) + q * k, self.o.get('costadoC', ()), y, t, largo, .6 * hh)
        T = junta(T)
        self.tex['torso'] = np.concatenate([nitido(T[:, a:b], 1, .3) for a, b in ((0, cF), (cF, cF + cL), (cF + cL, w))], 1)
        U = lambda k, c: float((sum(COL_TORSO[:k]) + np.clip(c, 0, 1) * (COL_TORSO[k] - 1)) / (w - 1))
        us, an = [], []
        for j, (yt, h_, zm, zh) in enumerate(R):
            a, b = [(s * .6 * h_ / XF + 1) / 2 for s in (-1, 1)]
            z0, z, z1 = [(zm + s * zh - Z0) / (Z1 - Z0) for s in (-1, 0, 1)]
            us.append([(U(1, z), U(1, z1)), (U(0, a), U(0, b)), (U(1, z1), U(1, z)), (U(1, z), U(1, z0)), (U(2, a), U(2, b)), (U(1, z0), U(1, z))])
            lado = [.74, .92, 1, .80, .80, .86]
            q = .86 if j == len(R) - 1 else lado[j]
            c = [.74, .92, 1, 1, .99, .97][j if j < len(R) - 1 else 5]
            an.append(dict(p=[self.pt(sx * h_, ys[j], zm + sz * zh) for _, sx, sz in SEC_CUERPO], v=float((yt - ya) / (yb - ya)), w=0, ao=[q, c, c, q, c, c, q]))
        self.tubo('torso', us, an, g=2)
        self.hcad = float(R[-1][1])

    # ── Piernas y zapatos ────────────────────────────────────────────────────
    def filaPierna(self, v, y, lado):
        """(orilla de adentro, orilla de afuera) de una pierna en la vista v; lado = -1 izquierda de la imagen, 1 derecha."""
        c = self.cF if v is self.F else self.cB
        i = np.clip(np.round(y).astype(int), 0, len(self.tor) - 1)
        g = self.gB if v is self.B else (self.gl, self.gr)
        den = (g[0] if lado < 0 else g[1])[i]
        fue = c + lado * np.minimum(self.tor[i], np.abs((v.l if lado < 0 else v.r)[np.maximum(i, self.yd)] - c))
        if self.o.get('tela') == 'mandil':                    # arriba del borde la silueta es la del mandil
            j = int(self.yb + 16 * self.e)
            fue = np.where(i < j, c + lado * np.minimum(np.abs(fue - c), np.abs((v.l if lado < 0 else v.r)[j] - c)), fue)
        return den, fue

    def huecoB(self):
        B, c = self.B, int(self.cB)
        l, r = np.full(len(self.gl), self.cB), np.full(len(self.gl), self.cB)
        for y in range(int(self.ycr), B.y1 - 4):
            z = np.where(~B.m[y, c - 14:c + 15])[0]
            if len(z):
                a = b = c - 14 + z[len(z) // 2]
                while a > 0 and not B.m[y, a - 1]:
                    a -= 1
                while b < B.m.shape[1] and not B.m[y, b]:
                    b += 1
                l[y], r[y] = a, b
        self.gB = (l, r)

    def anilloPierna(self, y, sec=SEC_CUERPO, incl=0, crece=1):
        """Un anillo de la pierna izquierda del personaje a la altura y, con el ancho del frente y el fondo del perfil."""
        a = [np.array(self.filaPierna(v, np.array([y]), s)).ravel() - c for v, c in ((self.F, self.cF), (self.B, self.cB)) for s in (-1, 1)]
        den, fue = np.mean([abs(q[0]) for q in a]), np.mean([abs(q[1]) for q in a])
        at, ad = self.S.l[int(y)] - self.cS, self.S.r[int(y)] - self.cS
        cx, h, zm, zh = (den + fue) / 2, (fue - den) / 2 * crece, (at + ad) / 2, (ad - at) / 2 * crece
        return [self.pt(cx + sx * h, y + sz * incl, zm + sz * zh) for _, sx, sz in sec], cx, zm

    def piernas(self):
        F, S, B, e, tela = self.F, self.S, self.B, self.e, self.o.get('tela')
        self.huecoB()
        yhip, ycr, yan = self.yhip, self.ycr, self.yan
        yk = int(ycr + .47 * (yan - ycr))
        self.yk = yk
        for y in range(int(max(yk, self.yb + 20 * e if tela else 0)), int(yan) + 2):      # el perfil trae la punta del zapato: la pierna llega hasta el empeine
            den, fue = self.filaPierna(F, np.array([y]), 1)
            S.r[y] = min(S.r[y], S.l[y] + 1.4 * (fue[0] - den[0]))
        cor = 24 * e                                         # la rodilla se dobla sobre un anillo inclinado
        rod, kx, kz = self.anilloPierna(yk, incl=cor)
        tob, tx, tz = self.anilloPierna(yan, [(a, x * (.91 if abs(x) == 1 else 1.5), z) for a, x, z in SEC_CUERPO])      # casi cuadrado: tapa la boca del zapato
        self.jr, self.jt = (kx, yk, kz), (tx, yan, tz)
        at, ad = self.fondoTorso(yhip)
        zm, zh, hc = (at + ad) / 2, (ad - at) / 2, self.hcad
        filas = []                                           # (puntos, renglon de cada punto, hueso relativo: None = cadera)
        if tela != 'falda':
            xs, yy = [0, 0, .6 * hc, hc, .6 * hc, 0, 0], [ycr] + [yhip] * 5 + [ycr]
            filas.append(([self.pt(x, y, zm + q[2] * zh) for x, y, q in zip(xs, yy, SEC_CUERPO)], yy, None))
        elif self.yb < yk - 64 * e:
            y = int(self.yb - 34 * e)
            p, _, _ = self.anilloFalso(y)
            filas.append((p, [y] * 7, 0))
        if tela != 'falda' or self.yb < yk - 64 * e:
            filas.append((rod, [yk + q[2] * cor for q in SEC_CUERPO], 0))
        else:
            y = int(self.yb - 30 * e)
            p, _, _ = self.anilloFalso(y)
            filas.append((p, [y] * 7, int(self.yb > yan - 90 * e)))
        filas.append((tob, [yan] * 7, 1))
        ya, yb = min(filas[0][1]), yan
        h = cuatro(max(24, (yb - ya) * self.s * DENS * .92))
        w = sum(COL_PIERNA)
        uu, vv = rejilla(w, h)
        a = acumula(COL_PIERNA)
        ang, sx, sz = [np.interp(uu, a, [q[k] for q in SEC_CUERPO]) for k in range(3)]
        y = (ya + vv * (yb - ya))[:, None]
        hip = np.interp(sx, [-1, -.6, .6, 1], [-1, -1, .2, 1])                  # en la cadera las dos piernas comparten el centro
        t = np.clip((y - yhip) / (yk - yhip), 0, 1) if tela != 'falda' else 1
        x = hip * (1 - t) + sx * t

        def lee(v, lado):
            den, fue = self.filaPierna(v, y[:, 0], lado)
            c = self.cF if v is F else self.cB
            m = np.where(np.abs(den - c) > 3, 2.5 * e, 0)     # la orilla de la silueta viene oscura
            fue = c + lado * np.minimum(np.abs(fue - c), self.tope(v is B, lado, np.clip(np.round(y[:, 0]).astype(int), 0, len(self.tor) - 1)))
            den, fue = (den + lado * m)[:, None], (fue - lado * np.where(y[:, 0] < self.yd, 6, 2.5) * e)[:, None]
            return muestra(v.im, (den + fue) / 2 + x * (fue - den) / 2, y)
        f, b = lee(F, -1), lee(B, 1)
        desde = max(self.yh + 26 * e, self.yhS + 10 * e)
        if tela == 'falda':
            q = paso(y, self.yb + 14 * e, self.yb + 22 * e)[..., None]           # bajo la falda: el primer renglon que ya no la toca
            abajo = np.full_like(y, self.yb + 22 * e)
            f, b = [g * q + muestra(v.im, self.centroPierna(v, l, int(self.yb + 22 * e), x), abajo) * (1 - q) for g, v, l in ((f, F, -1), (b, B, 1))]
            desde = self.yb + 14 * e
        i = np.clip(np.round(y).astype(int), 0, len(S.l) - 1)
        s = muestra(S.im, (S.l[i] + S.r[i]) / 2 + sz * ((S.r[i] - S.l[i]) / 2 - 3 * e), y)
        k = paso(grado(ang), 72, 108)[None, :, None]
        q = np.where(sx > 0, ang, -1)
        if self.o.get('limpio') or tela:
            ws = empalme(f, s, q, 30, 78, 52, fuerza=.05) * (1 - empalme(s, b, q, 102, 150, 128, fuerza=.05)) * (sx > 0)[None] * paso(y, desde, desde + 14 * e)
            T = (f * (1 - k) + b * k) * (1 - ws[..., None]) + s * ws[..., None]
        else:
            sD, sA, vD, vA = self.ropaPerfil((S.l[i] + S.r[i]) / 2 + sz * ((S.r[i] - S.l[i]) / 2 - 3 * e), y)
            kD, kA = empalme(f, sD, q, 30, 78, 52, fuerza=.05) * vD, (1 - empalme(sA, b, q, 102, 150, 128, fuerza=.05)) * vA
            kM = empalme(sD, sA, q, 78, 102, 90, fuerza=.05)[..., None]
            ad, at = f * (1 - kD[..., None]) + sD * kD[..., None], b * (1 - kA[..., None]) + sA * kA[..., None]
            T = np.where((q >= 0)[None, :, None], ad * (1 - kM) + at * kM, f * (1 - k) + b * k)
        if tela == 'mandil':                                  # lo que tapa el mandil es pantalon: sigue, en espejo, el de abajo
            Y0, v = self.yb + 20 * e, y[:, 0]
            m = np.interp(np.where(v < Y0, rebote(2 * Y0 - v, Y0, yan - 40 * e), v), v, np.arange(len(v)))
            k = ((1 - paso(v, Y0 - 6 * e, Y0))[:, None] * paso(ang, 84, 88) * (1 - paso(ang, 172, 184)))[..., None]
            T = np.where(((v < Y0)[:, None] & (ang < 86))[..., None], f, T)        # al frente el muslo lleva pintado el mandil: si asoma no se nota
            T = T * (1 - k) + T[np.round(m).astype(int)] * k
        T = self.copias(T, self.o.get('costadoP', ()), y, np.where(sx > 0, sz, 9)[None] + y * 0, 1.1 * ((S.r[i] - S.l[i]) / 2))
        self.tex['pierna'] = nitido(junta(T), 1, .3)
        an = lambda R, esp: [dict(p=[[-p[0], p[1], p[2]] for p in q] if esp else q, v=[float((r - ya) / (yb - ya)) for r in f], w=0 if b is None else (8 if esp else 6) + b,
                                  ao=[.6, .95, .97, .9, .97, .95, .6] if b is None else [.8, 1, 1, 1, 1, 1, .8]) for q, f, b in R]
        for esp in (False, True):
            self.tubo('pierna', [float(q) for q in a], an(filas, esp), g=4 + esp, espejo=esp)
        self.zapatos(tob)

    def centroPierna(self, v, lado, y, x):
        den, fue = self.filaPierna(v, np.array([y]), lado)
        den, fue = den[0] + lado * 3 * self.e, fue[0] - lado * 3 * self.e
        return (den + fue) / 2 + x * (fue - den) / 2

    def anilloFalso(self, y):
        """Anillo escondido bajo la falda: las medidas de la pierna donde ya se ve."""
        p, cx, zm = self.anilloPierna(int(self.yb + 22 * self.e), crece=.74)
        return [[q[0], round(float(self.Y(y)), 4), q[2]] for q in p], cx, zm

    def zapatos(self, tob):
        F, S, e, y1 = self.F, self.S, self.e, self.F.y1
        ya, cS = self.yan, self.cS
        f = range(int(y1 - 12 * e), int(y1 - 3 * e))
        z0, z1 = np.median(S.l[f]) - cS, np.median(S.r[f]) - cS
        r = [np.array(self.filaPierna(v, np.arange(int(y1 - 24 * e), int(y1 - 5 * e)), s)) - c for v, c in ((F, self.cF), (self.B, self.cB)) for s in (-1, 1)]
        den, fue = [float(np.mean([np.median(np.abs(q[k])) for q in r])) for k in (0, 1)]
        cx, h = (den + fue) / 2, (fue - den) / 2
        col = S.m[int(ya):y1, int(np.clip(cS + z1 - 12 * e, 0, S.m.shape[1] - 1))]
        yp = float(np.clip(ya + int(col.argmax()) + 4 * e, y1 - 36 * e, y1 - 16 * e))
        ab = np.array(tob)
        tx0, tx1, tz0, tz1 = ab[:, 0].min(), ab[:, 0].max(), ab[:, 2].min(), ab[:, 2].max()
        s, Yp = self.s, float(self.Y(yp))
        yT = float(self.Y(ya - 3 * e))
        mx, mz = (tx1 - tx0) * .01, (tz1 - tz0) * .02          # la boca del zapato cabe en el tobillo: sin rendijas
        P5 = dict(t0=(0, z0 * s + .004), t1=(yT, tz0 + mz), e1=(yT, tz1 - mz), p1=(Yp, z1 * s - .012), p0=(0, z1 * s))
        X = dict(t0=.86, t1=0, e1=0, p1=.78, p0=.86)

        def pt(k, d, l):
            y, z = P5[k]
            x = (tx1 - mx if d > 0 else tx0 + mx) if not X[k] else (cx + d * h * X[k]) * s
            return [round(l * float(x), 4), round(y, 4), round(float(z), 4)]
        # costado del perfil y frente
        wS, hS, wF = cuatro((z1 - z0) * s * DENS * 1.1), 20, 20
        uu, vv = rejilla(wS, hS)
        yy = (ya + vv * (y1 - 2 * e - ya))[:, None]
        self.tex['zap'] = nitido(junta(muestra(S.im, cS + z0 + uu[None] * (z1 - z0), yy)), 1, .3)
        uu, vv = rejilla(wF, hS)
        yy = (ya + vv * (y1 - 2 * e - ya))[:, None]
        self.tex['zapF'] = nitido(junta(muestra(F.im, self.cF - fue + 2 * e + uu[None] * (fue - den - 4 * e), yy)), 1, .3)
        uL = lambda k: [float(np.clip((P5[k][1] / s - z0) / (z1 - z0), .01, .99)), float(np.clip((y1 - P5[k][0] / s - ya) / (y1 - 2 * e - ya), .01, .99))]
        uF = lambda x, k: [x, float(np.clip((y1 - P5[k][0] / s - ya) / (y1 - 2 * e - ya), .01, .99))]
        for l, w, g in ((1, 7, 6), (-1, 9, 7)):
            for d in (1, -1):
                for a, b in (('t0', 't1'), ('t1', 'e1'), ('e1', 'p1')):
                    q = ('p0', a, b) if d * l > 0 else ('p0', b, a)
                    self.cara('zap', [pt(k, d, l) for k in q], [uL(k) for k in q], w, g=g, ao=[1 if P5[k][0] else .82 for k in q])
            i, d = (-1, 1) if l > 0 else (1, -1)              # izquierda y derecha vistas de frente
            frente = lambda q, uv, n, ao: self.cara(n, [pt(k, m, l) for k, m in q], uv, w, g=g, ao=ao)
            frente([('p1', i), ('p1', d), ('e1', d), ('e1', i)], [uF(.1, 'p1'), uF(.9, 'p1'), uF(.88, 'e1'), uF(.12, 'e1')], 'zapF', [1, 1, 1, 1])
            frente([('p0', i), ('p0', d), ('p1', d), ('p1', i)], [uF(.08, 'p0'), uF(.92, 'p0'), uF(.9, 'p1'), uF(.1, 'p1')], 'zapF', [.85, .85, 1, 1])
            for q in ([('t0', d), ('t0', i), ('t1', i), ('t1', d)], [('t0', i), ('t0', d), ('p0', d), ('p0', i)]):     # talon y suela
                self.cara('zap', [pt(k, m, l) for k, m in q], [uL(k) for k, _ in q], w, g=g, ao=[1 if P5[k][0] else .82 for k, _ in q])

    # ── Falda y mandil ───────────────────────────────────────────────────────
    def falda(self):
        F, S, B, e, yb = self.F, self.S, self.B, self.e, self.yb
        ya = self.yhip
        mandil = self.o['tela'] == 'mandil'
        n = 4 if mandil else 7
        sec, col = SEC_CUERPO[:n], COL_FALDA[:n - 1]
        abajo = [(a, x * JUNTO / .6 if abs(x) < 1 else x, z) for a, x, z in sec]
        ys = [ya, yb - 3 * e]
        if not mandil and yb > self.yk + 60 * e:
            ys = [ya, self.yk - 6 * e, yb - 3 * e]
        A = []
        for j, y in enumerate(ys):
            h = self.hcad if j == 0 else (F.r[int(y)] - F.l[int(y)] + B.r[int(y)] - B.l[int(y)]) / 4
            at, ad = self.fondoTorso(y) if j == 0 else (S.l[int(y)] - self.cS, S.r[int(y)] - self.cS)
            zm, zh = (at + ad) / 2, (ad - at) / 2
            fuera = 1 if j == 0 or not mandil else 1.05
            p = [self.pt(sx * h * fuera, y, zm + sz * zh * fuera) for _, sx, sz in (abajo if j else sec)]
            A.append(dict(p=p, v=float((y - ya) / (ys[-1] - ya)), w=[0 if j == 0 else (6 if q[1] > 0 else 8) + (j == 2) for q in sec],
                          ao=[(.86 if abs(q[1]) == 1 else .97) if j == 0 else (.92 if abs(q[1]) == 1 else 1) for q in sec]))
        w, h = sum(col), cuatro((ys[-1] - ya) * self.s * DENS)
        a = acumula(col)
        # cada triangulo se hornea con la misma diagonal de la malla: los pliegues bajan derechos
        d, bien = P.hornear(w, h, [[(a[k], a[k + 1]) for k in range(n - 1)]] * len(A), [[q['v']] * n for q in A],
                            [[(p[0] / self.s, y, p[2] / self.s, q[0]) for p, q in zip(r['p'], sec)] for r, y in zip(A, ys)], 3)
        x, y, z, ang = [P.rellenar(d, bien, 6)[..., k] for k in range(4)]
        y = y - paso(y, yb - 45 * e, yb) * self.o.get('hem', 0) * e      # la bastilla se lee un poco mas arriba: las orillas de la bata suben en curva
        i = np.clip(np.round(y).astype(int), 0, len(self.tor) - 1)
        x = np.abs(x) if self.o.get('limpio') else x
        xF, xB = [np.where(x * s < 0, -1, 1) * rebote(np.abs(x), 0, np.where(x * s < 0, self.tope(v, -1, i), self.tope(v, 1, i)) - np.where(y < self.yh + 26 * e, 11, 3) * e) for v, s in ((False, 1), (True, -1))]
        tF, tB = muestra(F.im, self.cF + xF, y), muestra(B.im, self.cB + xB, y)
        g = np.interp((np.arange(w * 3) + .5) / (w * 3), a, [q[0] for q in sec])
        lados = [(np.where((g > 0) & (g < 180), g, -1)), np.where(g < 0, -g, np.where(g > 180, 360 - g, -1))]
        T, der = tF, 0
        if not mandil:
            der = sum(empalme(tF, tB, q, 70, 110, 90, fuerza=.03, r=4) * (q >= 0) for q in lados)[..., None]
            T = tF * (1 - der) + tB * der
            if not self.o.get('limpio'):
                sD, sA, vD, vA = self.ropaPerfil(self.cS + z, y)
                for q in lados:                              # del frente al costado y del costado a la espalda; en medio, donde mejor casen los dos
                    kD = empalme(tF, sD, q, 40, 74, 54, fuerza=.03) * vD
                    kA = (1 - empalme(sA, tB, q, 106, 140, 126, fuerza=.03)) * vA
                    kM = empalme(sD, sA, q, 76, 104, 90, fuerza=.03)
                    ad, at = tF * (1 - kD[..., None]) + sD * kD[..., None], tB * (1 - kA[..., None]) + sA * kA[..., None]
                    T = np.where((q >= 0)[None, :, None], ad * (1 - kM[..., None]) + at * kM[..., None], T)
        T = self.copias(T, self.o.get('costadoF', ()), y, np.interp(g, [q[0] for q in sec], [q[2] for q in sec])[None] + y[:, :1] * 0, 66 * e)
        self.tex['fal'] = nitido(junta(T), 1, .3)
        us = [float(q) for q in a]
        self.tubo('fal', us, A, g=2)                         # misma luz que el torso: sin escalon en la cadera
        if mandil:
            self.tubo('fal', us, A, reves=True, ao=.78, g=9)
        else:                                                # por dentro, oscuro, por si se ve desde los pies
            D = A[-1]
            for a_, b_, c_ in ((0, 5, 4), (0, 4, 3), (0, 3, 1), (3, 2, 1)):
                q = (a_, b_, c_)
                self.cara('fal', [D['p'][k] for k in q], [[us[k], 1] for k in q], [D['w'][k] for k in q], g=9, ao=[.35] * 3)

    # ── Brazos y manos ───────────────────────────────────────────────────────
    def brazo(self):
        F, S, B, e = self.F, self.S, self.B, self.e
        ysh, yw, yh, an, cS = self.ysh, self.yw, self.yh, self.an, self.cS
        lado = self.o.get('ladoF', -1)                        # brazo de la imagen que se usa en el frente (el otro es su espejo)
        fF, fB = (F.l if lado < 0 else F.r), (B.r if lado < 0 else B.l)
        yc = int((ysh + yw) / 2 + 4 * e)
        self.yco = yc
        filas = [int(ysh + 24 * e), yc, yw]
        incl = -14 * e
        A, ejes = [], []
        for j, y in enumerate(filas):
            i = int(y if j < 2 else y - 5 * e)
            fuera, a = self.hw[i], an[i]
            cx, h = fuera - a / 2, a / 2
            z0, z1 = self.bra0[i] - cS, self.bra1[i] - cS
            zm, zh = (z0 + z1) / 2, (z1 - z0) / 2
            if j < 2:                                         # pegado al torso: un brazo muy atras deja ver el fondo por la axila
                at, ad = self.fondoTorso(y)
                zm = max(zm, (at + ad) / 2 - .45 * (ad - at) / 2)
            q = incl if j == 1 else 0
            mete = (0, 14, 6)[j] * e                           # por dentro se encima al torso: si solo se tocan, se ve una raya de fondo
            A.append(([self.pt(cx + sx * h - (sx == -1) * mete, y + sz * q, zm + sz * zh) for _, sx, sz in SEC_CUERPO], [y + sz * q for _, _, sz in SEC_CUERPO], j // 2))
            ejes.append((cx, y, zm))
        ya = ysh - 2 * e
        T0 = self.tor[int(ysh)] + .30 * an[int(ysh + 24 * e)]
        punta = self.pt(self.tor[int(ysh)] - 14 * e, ysh - 2 * e, ejes[0][2])      # nace dentro del torso: el hombro no se despega
        w, h = sum(COL_BRAZO), cuatro((yw - ya) * self.s * DENS)
        uu, vv = rejilla(w, h)
        a = acumula(COL_BRAZO)
        ang, sx, sz = [np.interp(uu, a, [q[k] for q in SEC_CUERPO]) for k in range(3)]
        y = (ya + vv * (yw - ya))[:, None]
        i = np.clip(np.round(y).astype(int), 0, len(an) - 1)

        def lee(v, orilla, s):                                # s = hacia donde queda el cuerpo
            f = orilla[i] + s * 3 * e
            c = self.cF if v is F else self.cB
            d = c - s * np.maximum(np.abs(orilla[i] - c) - an[i] + 2.5 * e, self.lim[v is B, -s][1][i] + 3 * e)
            return muestra(v.im, (f + d) / 2 + sx * (f - d) / 2, y)
        k = paso(grado(ang), 72, 108)[None, :, None]
        T = lee(F, fF, 1 if lado < 0 else -1) * (1 - k) + lee(B, fB, -1 if lado < 0 else 1) * k
        z0, z1 = self.pi0[i] + 2.5 * e, self.pi1[i] - 2.5 * e
        s = muestra(S.im, (z0 + z1) / 2 + sz * (z1 - z0) / 2, y)
        af, bf = np.where(sx > 0, ang, -1), np.where(sx > 0, ang, -1)
        q = 'franjaBrazo' in self.o                           # con franja a lo largo de la manga solo vale la del perfil
        ws = empalme(T, s, af, 30 if q else 24, 38 if q else 76, 34 if q else 48, fuerza=.05) * (1 - empalme(s, T, bf, 142 if q else 104, 150 if q else 156, 146 if q else 132, fuerza=.05)) * (sx > 0)[None]
        ws = ws if q else ws * (1 - paso(np.abs(sz), .55, .8)[None] * paso(np.abs(s - T).sum(-1), 110, 170))
        T = T * (1 - ws[..., None]) + s * ws[..., None]
        self.tex['brazo'] = nitido(junta(T), 1, .3)
        us = [float(q) for q in a]
        V = lambda r: float(np.clip((r - ya) / (yw - ya), 0, 1))
        for esp in (False, True):
            m = (lambda p: [-p[0], p[1], p[2]]) if esp else (lambda p: p)
            q, f, b = A[0]                                   # por dentro el brazo sube hasta el hombro: cierra sin caras de mas
            A[0] = ([punta] + q[1:6] + [punta], [ya] + f[1:6] + [ya], b)
            h, g = (4, 11) if esp else (2, 10)
            an_ = [dict(p=[m(p) for p in q], v=[V(r) for r in f], w=h + b, ao=[.78, .92, 1, 1, 1, .92, .78]) for q, f, b in A]
            self.tubo('brazo', us, an_, g=g, espejo=esp)
            for t in range(1, 5):
                c, d = (t + 1, t) if esp else (t, t + 1)
                self.cara('brazo', [an_[0]['p'][c], an_[0]['p'][d], m(punta)], [[us[c], an_[0]['v'][c]], [us[d], an_[0]['v'][d]], [.5, .005]], h, g=g, ao=[.78 if c in (0, 6) else 1, .78 if d in (0, 6) else 1, 1])
        self.jh, self.jc, self.jm = (T0, ysh + 14 * e, ejes[0][2]), ejes[1], ejes[2]
        # mano: caja que se afina; por fuera el perfil, por delante el frente
        w1, w2, hm = 16, 12, 24
        uu, vv = rejilla(w1, hm)
        y = (yw + 2 * e + vv * (yh - yw - 4 * e))[:, None]
        i = np.clip(np.round(y).astype(int), 0, len(an) - 1)
        z0, z1 = self.pi0[i] + 3 * e, self.pi1[i] - 3 * e
        a_ = junta(muestra(S.im, z0 + uu[None] * (z1 - z0), y))
        uu, _ = rejilla(w2, hm)
        f = fF[i] - lado * 3 * e
        d = self.cF + lado * np.maximum(np.abs(fF[i] - self.cF) - an[i] + 4 * e, self.lim[False, lado][1][i] + 3 * e)
        b_ = junta(muestra(F.im, f + uu[None] * (d - f), y))
        self.tex['mano'] = nitido(np.concatenate([a_, b_], 1), 1, .3)
        q = np.array(A[-1][0])
        cx, cz, hx, hz = (q[0, 0] + q[3, 0]) / 2, (q[1, 2] + q[4, 2]) / 2, (q[3, 0] - q[0, 0]) / 2, (q[1, 2] - q[4, 2]) / 2
        i = int(yh - 14 * e)
        bx, bh = (self.hw[i] - an[i] / 2) * self.s, an[i] / 2 * self.s * (.42 if self.ahorro else .72)
        c0, c1 = (self.bra0[i] - cS) * self.s, (self.bra1[i] - cS) * self.s
        bz, bq = (c0 + c1) / 2, (c1 - c0) / 2 * .80
        yT, yB = float(self.Y(yw - 3 * e)), float(self.Y(yh))
        top = [(cx + sx * hx * .72, yT, cz + sz * hz * .92) for sx, sz in ((1, 1), (1, -1), (-1, -1), (-1, 1))]
        bot = [(bx + sx * bh, yB, bz + sz * bq) for sx, sz in ((1, 1), (1, -1), (-1, -1), (-1, 1))]
        r = lambda p, l: [round(l * float(p[0]), 4), round(float(p[1]), 4), round(float(p[2]), 4)]
        for l, w, g in ((1, 3, 12), (-1, 5, 13)):
            U = (.57, 0, .57, 1)                              # por fuera y por atras el perfil; por delante y por dentro el frente
            for a in range(4):
                b = (a + 1) % 4
                a_, b_ = (a, b) if l > 0 else (b, a)
                self.cara('mano', [r(bot[a_], l), r(bot[b_], l), r(top[b_], l), r(top[a_], l)], [[U[a_], .98], [U[b_], .98], [U[b_], .02], [U[a_], .02]], w, g=g)
            o = (0, 3, 2, 1) if l > 0 else (1, 2, 3, 0)
            if self.ahorro == 0:
                self.cara('mano', [r(bot[t], l) for t in o], [[U[t], .98] for t in o], w, g=g)

    # ── Todo junto ───────────────────────────────────────────────────────────
    def armar(self):
        for self.ahorro in range(3):                          # 1 = sin yemas y coronilla plana; 2 = tambien sin anillo de cintura
            self.pz, self.tex = [], {}
            self.cabeza()
            self.torso()
            self.piernas()
            if self.o.get('tela'):
                self.falda()
            self.brazo()
            if 'caja' in self.o:
                self.cajas()
            if 'delante' in self.o:
                self.delante()
            if 'tira' in self.o:
                self.tira()
            if 'correa' in self.o:
                self.correa()
            n = sum((len(p['anillos']) - 1) * (len(p['us']) - 1 if len(p['us']) != 6 or isinstance(p['us'][0], float) else 6) * 2 if p['t'] == 'tubo' else len(p['p']) - 2 for p in self.pz)
            if n <= TOPE:
                break
        e, H = self.e, lambda q: [round(v, 3) for v in self.pt(*q)]
        izq = lambda q: [-q[0], q[1], q[2]]
        mu = (self.hcad * .5, self.ycr - 6 * e, 0)
        cad, cue = H((0, self.ycr - 4 * e, 0)), H((0, self.yc + 2 * e, (self.nuca + 24 * e)))
        h, c, m, r = H(self.jh), H(self.jc), H(mu), H(self.jr)
        huesos = [(cad, -1), (cue, 0), (h, 0), (c, 2), (izq(h), 0), (izq(c), 4), (m, 0), (r, 6), (izq(m), 0), (izq(r), 8)]
        return dict(piezas=self.pz, huesos=[dict(p=p, padre=q) for p, q in huesos], datos=dict(rol=self.o['rol'], mochila='caja' in self.o and 'limpio' not in self.o))


# ── Programa ─────────────────────────────────────────────────────────────────
def hojas(solo=None):
    r = sorted(glob.glob(os.path.join(HOJAS, 'gente_*.png')))
    return [f for f in r if not solo or os.path.basename(f)[6:-4] in solo]


def marcas(c, ruta):
    """La hoja con lo que se midio, para ver de un vistazo que hay que corregir en FICHAS."""
    im = Image.new('RGB', (1536, 1024), (122, 138, 150))
    with Image.open(ruta) as q:
        im.paste(q, (0, 0), q.convert('RGBA'))
    d, F, S, B = ImageDraw.Draw(im), c.F, c.S, c.B
    for y, col in ((c.yc, 'red'), (c.ojos, 'cyan'), (c.ysh, 'yellow'), (c.yhip, 'magenta'), (c.ycr, 'white'), (c.yw, 'orange'), (c.yh, 'lime'), (c.yk, 'pink'), (c.yan, 'blue')) + (((c.yb, 'black'),) if c.o.get('tela') else ()):
        d.line((0, y, 1536, y), fill=col)
    f = np.arange(int(c.ysh + 24 * c.e), c.yh)
    for v, o in ((F, F.l + c.an), (F, F.r - c.an), (B, B.l + c.an), (B, B.r - c.an), (S, c.bra0), (S, c.bra1)):
        d.line([(v.x0 + o[y], y) for y in f], fill='lime', width=2)
    for v, x in ((F, c.cF), (S, c.cS), (B, c.cB)):
        d.line((v.x0 + x, 0, v.x0 + x, 1024), fill='gray')
    im.save(os.path.join(SALIDA, 'gente', f'm_{c.nombre}.png'))


def arma(ruta, conMarcas):
    """Una persona completa: (nombre, malla, texturas, aviso) o (nombre, None, None, por que quedo fuera)."""
    n = os.path.basename(ruta)[6:-4]
    if ficha(n).get('fuera'):
        return n, None, None, ficha(n)['fuera']
    try:
        c = Cuerpo(ruta)
        g = c.armar()
        if conMarcas:
            marcas(c, ruta)
    except (OSError, ValueError) as x:                        # hoja a medio escribir o distinta: se salta y se avisa
        return n, None, None, str(x)
    notas = [f'falda {c.yb}' if c.o.get('tela') else '', 'visera' if c.vis else '', 'pelo largo' if c.ymel else '', f'ahorro {c.ahorro}' if c.ahorro else '']
    return n, g, {k: np.clip(im, 0, 255) for k, im in c.tex.items()}, ' '.join(q for q in notas if q)


def revisar(solo):
    """Junta la hoja original con las vistas de gente.mjs en paginas de cuatro y borra las sueltas."""
    R, D = hojas(solo), os.path.join(SALIDA, 'gente')
    R = [r for r in R if os.path.exists(os.path.join(D, 'v_' + os.path.basename(r)[6:]))]
    for k in range(0, len(R), 4):
        filas = []
        for ruta in R[k:k + 4]:
            with Image.open(os.path.join(D, 'v_' + os.path.basename(ruta)[6:])) as v, Image.open(ruta) as q:
                q = q.convert('RGBA')
                q = q.crop(q.getbbox())
                q = q.resize((round(q.width * v.height * .86 / q.height), round(v.height * .86)), Image.LANCZOS)
                f = Image.new('RGB', (620 + v.width, v.height), (122, 138, 150))
                f.paste(q, (10, round(v.height * .05)), q)
                f.paste(v, (620, 0))
                ImageDraw.Draw(f).text((8, 2), os.path.basename(ruta)[6:-4], fill='white')
                filas.append(f)
        im = Image.new('RGB', (filas[0].width, sum(f.height for f in filas)))
        for i, f in enumerate(filas):
            im.paste(f, (0, i * f.height))
        im.save(os.path.join(D, f'revision_{k // 4:02d}.jpg'), quality=86)
    for r in R:
        os.remove(os.path.join(D, 'v_' + os.path.basename(r)[6:]))
    print(f'{len(R)} personas en {(len(R) + 3) // 4} paginas: {D}')


def principal():
    arg = lambda n: sys.argv[sys.argv.index(n) + 1].split(',') if n in sys.argv else None
    solo = arg('--solo')
    os.makedirs(os.path.join(SALIDA, 'gente'), exist_ok=True)
    if '--revisar' in sys.argv:
        return revisar(solo)
    piezas, gente, fuera, rutas = [], {}, [], hojas(solo)
    with ProcessPoolExecutor(min(5, max(1, (os.cpu_count() or 2) // 2))) as grupo:
        for n, g, tex, nota in grupo.map(arma, rutas, ['--marcas' in sys.argv] * len(rutas)):
            if g is None:
                fuera.append((n, nota))
                continue
            gente[n] = g
            piezas += [((n, k), im) for k, im in tex.items()]
            print(n, nota)
    hoja, ocupado, lugar = P.acomodar(piezas, LADO)
    hoja[~ocupado] = hoja[ocupado].mean(axis=0)
    im = Image.fromarray(hoja.round().astype(np.uint8), 'RGB')
    P.guardar(os.path.join(SALIDA, 'gente.png'), im)
    if not solo:
        P.guardar(DESTINO, im, quality=CALIDAD, method=6)
        print(f'gente.webp: {os.path.getsize(DESTINO) / 1024:.0f} KB')
    for n, g in gente.items():
        g['parches'] = {k[1]: r for k, r in lugar.items() if k[0] == n}
    with open(os.path.join(SALIDA, 'gente.json'), 'w', encoding='utf8') as f:
        json.dump(dict(lado=LADO, completo=not solo, gente=gente), f)
    print(f'{len(gente)} personas, hoja ocupada al {ocupado.mean() * 100:.0f} %')
    for n, x in fuera:
        print('FUERA', n, x)


if __name__ == '__main__':
    principal()
