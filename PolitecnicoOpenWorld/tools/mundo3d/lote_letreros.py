#!/usr/bin/env python
# Cuarta textura del mundo 3D: rótulos y señales del pedido 02 (T05), con el mismo acomodo que fachadas.webp (4096×2048, celdas de 256 px).
# Uso:  python -B lote_letreros.py        escribe en salida/lotes/T05/: letreros.webp, letreros_media.webp, celdas_letreros.json,
#                                         colocacion.json y las hojas de revisión. NO toca los originales ni nada del juego.
# Después: node kit_letreros.mjs          arma los modelos de poste (letreros.p3d) con esa textura.
# Dónde va cada pieza está en PLAN y en FACHADAS: es una propuesta, la conexión en Kotlin todavía no existe.
import csv
import json
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from atlas_gpt import T, chica, opaca, rellena, rgb

AQUI = os.path.dirname(os.path.abspath(__file__))
ORIG = os.path.join(AQUI, 'fuentes_gpt', '02', 'T05')
SAL = os.path.join(AQUI, 'salida', 'lotes', 'T05')
LISTA = os.path.join(AQUI, 'pedidos_gpt', '02_lista.csv')
MARGEN = 4                       # pixeles transparentes alrededor de una señal recortada: los mipmaps no alcanzan la celda vecina

S = lambda pre, ns: [pre + '_' + n for n in ns.split()]
SENALES = S('senal', 'senal_alto senal_ceda_paso limite_velocidad_20 limite_velocidad_40 limite_velocidad_60 vuelta_prohibida_izquierda vuelta_prohibida_derecha vuelta_u_prohibida '
            'no_entrar sentido_unico doble_sentido no_estacionar zona_grua estacionamiento_permitido altura_maxima_4_metros accesible_silla_ruedas '
            'cruce_peatones cruce_escolar tope_adelante semaforo_adelante glorieta curva obras_via ciclovia '
            'parada_autobus hospital gasolinera telefono_emergencia flecha_derecha flecha_recta ruta_evacuacion punto_reunion')
COMIDA = S('letrero', 'tacos_al_pastor tortas_gigantes quesadillas tlacoyos_gorditas elotes_esquites tamales_oaxaquenos atole_champurrado jugos_licuados aguas_frescas paletas_hielo '
           'nieves_garrafa churros_rellenos pan_muerto rosca_reyes tortillas_calientitas mariscos_frescos comida_corrida_65 hoy_pozole barbacoa_domingos carnitas')
OFICIOS = S('letrero', 'se_vende se_renta_cuarto se_solicita_ayudante abierto cerrado cuidado_perro no_tirar_basura no_estacionarse_se_ponchan_llantas se_ponen_inyecciones recargas_aqui '
            'copias_50_centavos impresiones_engargolados tesis_urgentes clases_matematicas clases_guitarra reparo_lavadoras fletes_mudanzas cerrajero_24_horas plomero albanil compro_fierro_viejo')
EVENTOS = S('letrero', 'baile_sonidero_sabado lucha_libre_domingo torneo_futbol feria_libro toquin_explanada asamblea_estudiantil')
CALLE = S('letrero', 'parada_autobus pesero_ruta_23 taxi_sitio estacionamiento bicicletas')
ESCUELA = S('letrero', 'biblioteca cafeteria laboratorio aulas banos_hombres banos_mujeres salida ruta_evacuacion punto_reunion extintor caso_sismo solo_personal_autorizado silencio no_fumar no_correr '
            'casilleros canchas gimnasio enfermeria servicios_escolares')
# La última es un blanco liso pintado aquí: la tarjeta pone una sola textura por paquete, y de ella salen postes y reversos.
CELDAS = SENALES + COMIDA + OFICIOS + EVENTOS + CALLE + ESCUELA + ['letrero_liso']
HOJAS = ['senales_1', 'senales_2', 'comida', 'comida_y_oficios', 'oficios_eventos_calle', 'calle_y_escuela', 'escuela']

# Forma de la lámina: con ella se recorta el modelo (sin depender de la transparencia).
ROMBOS = set(S('senal', 'cruce_escolar cruce_peatones curva glorieta obras_via semaforo_adelante tope_adelante'))
DISCOS = set(S('senal', 'no_entrar flecha_derecha flecha_recta'))
def forma(n):
    if n == 'senal_senal_alto': return 'octagono'
    if n == 'senal_senal_ceda_paso': return 'triangulo'
    return 'rombo' if n in ROMBOS else 'disco' if n in DISCOS else 'cuadro' if n.startswith('senal') else 'rectangulo'

# ── Propuesta: dónde va cada pieza ──
# modo: poste (modelo de letreros.p3d), placa (pegada a la fachada), bandera (sale del muro, por los dos lados), cartel (papel en poste o barda),
# puesto (tablero sobre un puesto), interior (espera a los interiores en 3D).
PLAN = {
    'senal_senal_alto': ('poste', 'cruce de calles sin semáforo; reemplaza el modelo senal_alto'),
    'senal_senal_ceda_paso': ('poste', 'cruce sin semáforo: calle de servicio o chica que sale a otra; alterna con ALTO, nunca las dos juntas'),
    'senal_limite_velocidad_20': ('poste', 'junto a una huella ESCUELA y en calles peatonales que admiten coches'),
    'senal_limite_velocidad_40': ('poste', 'TipoCalle.CALLE, a media cuadra'),
    'senal_limite_velocidad_60': ('poste', 'TipoCalle.AVENIDA, a media cuadra'),
    'senal_vuelta_prohibida_izquierda': ('poste', 'brazo con semáforo, 3 m antes del cruce, solo AVENIDA'),
    'senal_vuelta_prohibida_derecha': ('poste', 'solo donde a la derecha no sale ninguna calle (cruce en T)'),
    'senal_vuelta_u_prohibida': ('poste', 'AVENIDA, 12 m antes de un cruce con semáforo'),
    'senal_no_entrar': ('poste', 'salida de huella ESTACIONAMIENTO. En calles espera a que MapWay traiga el sentido (oneway)'),
    'senal_sentido_unico': ('poste', 'espera a que MapWay traiga el sentido (oneway): hoy podría mentir'),
    'senal_doble_sentido': ('poste', 'TipoCalle.CALLE, al entrar desde una AVENIDA'),
    'senal_no_estacionar': ('poste', 'mobiliarioDe; reemplaza el modelo senal_no_estacionar'),
    'senal_zona_grua': ('poste', 'variante de senal_no_estacionar en AVENIDA'),
    'senal_estacionamiento_permitido': ('poste', 'variante de senal_no_estacionar en CALLE; no en la misma cuadra que la prohibición'),
    'senal_altura_maxima_4_metros': ('poste', 'entrada de bodega (UsoLote.BODEGA) y de ESTACIONAMIENTO'),
    'senal_accesible_silla_ruedas': ('poste', 'huella ESTACIONAMIENTO y junto al parabús'),
    'senal_cruce_peatones': ('poste', '10 m antes de una cebra (donde brazo() pinta Celda.cebra)'),
    'senal_cruce_escolar': ('poste', 'a los dos lados de una huella ESCUELA'),
    'senal_tope_adelante': ('poste', '12 m antes de cada tope(), a la derecha de cada sentido'),
    'senal_semaforo_adelante': ('poste', 'AVENIDA, 25 m antes de un cruce con semáforo'),
    'senal_glorieta': ('poste', 'solo si la calle es un anillo cerrado (primer punto = último)'),
    'senal_curva': ('poste', 'donde la calle dobla a la derecha más de 35°, 12 m antes'),
    'senal_obras_via': ('poste', 'junto a barrera_obra o trafitambo'),
    'senal_ciclovia': ('poste', 'AVENIDA y TipoCalle.PEATONAL'),
    'senal_parada_autobus': ('poste', '4 m antes de cada parabus'),
    'senal_hospital': ('poste', 'a 30 m del lote que toque muro_clinica_barrio'),
    'senal_gasolinera': ('poste', 'AVENIDA, rara. Todavía no hay gasolinera: poner solo cuando exista'),
    'senal_telefono_emergencia': ('poste', 'AVENIDA, junto al modelo telefono'),
    'senal_flecha_derecha': ('poste', 'con senal_curva o en cruce en T; reemplaza senal_flecha'),
    'senal_flecha_recta': ('poste', 'AVENIDA, a media cuadra; variante de senal_flecha'),
    'senal_ruta_evacuacion': ('poste', 'frente a ESCUELA y EDIFICIO de 4 pisos o más; la flecha debe apuntar a la calle'),
    'senal_punto_reunion': ('poste', 'huellas PLAZA, CANCHA y PARQUE'),
    'letrero_tacos_al_pastor': ('bandera', 'taqueria, local_taqueria_pastor_trompo; tablero en puesto_tacos_rojo'),
    'letrero_tortas_gigantes': ('bandera', 'local_torta_jugos; tablero en puesto_tortas'),
    'letrero_quesadillas': ('bandera', 'fonda, local_cocina_economica; tablero en puesto_tacos_blanco'),
    'letrero_tlacoyos_gorditas': ('bandera', 'local_molino_nixtamal; tablero en puesto_tianguis'),
    'letrero_elotes_esquites': ('puesto', 'puesto_elotes, carrito_elotes'),
    'letrero_tamales_oaxaquenos': ('puesto', 'puesto_tamales'),
    'letrero_atole_champurrado': ('puesto', 'puesto_tamales, el costado contrario a TAMALES'),
    'letrero_jugos_licuados': ('bandera', 'local_jugueria_licuados; tablero en puesto_jugos'),
    'letrero_aguas_frescas': ('bandera', 'local_fruteria_toldo_verde, fonda; tablero en puesto_frutas'),
    'letrero_paletas_hielo': ('bandera', 'local_paleteria_neveria, conveniencia; costado de carrito_paletas'),
    'letrero_nieves_garrafa': ('bandera', 'local_paleteria_neveria; costado de carrito_helados en parques'),
    'letrero_churros_rellenos': ('bandera', 'local_cafeteria_barrio; tablero en puesto_dulces'),
    'letrero_pan_muerto': ('bandera', 'panaderia, local_panaderia_tradicional_charolas: del 15 de octubre al 5 de noviembre'),
    'letrero_rosca_reyes': ('bandera', 'panaderia, local_panaderia_tradicional_charolas, local_pasteleria_rosa: del 26 de diciembre al 8 de enero'),
    'letrero_tortillas_calientitas': ('bandera', 'tortilleria, local_tortilleria_fila_mesas'),
    'letrero_mariscos_frescos': ('bandera', 'local_mariscos_mural, local_pescaderia_azul'),
    'letrero_comida_corrida_65': ('bandera', 'fonda, local_fonda_comida_corrida_mesas'),
    'letrero_hoy_pozole': ('bandera', 'local_pozoleria'),
    'letrero_barbacoa_domingos': ('bandera', 'local_birria'),
    'letrero_carnitas': ('bandera', 'local_carniceria_azulejo_blanco, local_taqueria_suadero'),
    'letrero_se_vende': ('placa', 'casas (ver FACHADAS) y bardas lisas'),
    'letrero_se_renta_cuarto': ('placa', 'casas; cartel de poste_cables en vez de se_renta'),
    'letrero_se_solicita_ayudante': ('bandera', 'local_taller_mecanico, local_carpinteria, local_herreria, local_refaccionaria'),
    'letrero_abierto': ('bandera', 'local_dulceria, local_optica, local_barberia, local_estetica_unisex, local_zapateria, local_floreria'),
    'letrero_cerrado': ('placa', 'obj_cortina_metalica_cerrada, persiana'),
    'letrero_cuidado_perro': ('placa', 'casas con zaguán; la de mostaza, que ya trae un perro pintado'),
    'letrero_no_tirar_basura': ('placa', 'bardas lisas, de preferencia junto a bolsas_basura'),
    'letrero_no_estacionarse_se_ponchan_llantas': ('placa', 'cocheras y zaguanes'),
    'letrero_se_ponen_inyecciones': ('bandera', 'farmacia, local_farmacia_genericos; placa en muro_clinica_barrio'),
    'letrero_recargas_aqui': ('bandera', 'abarrotes, conveniencia, local_miscelanea_azul_reja_ventanilla, local_reparacion_celulares'),
    'letrero_copias_50_centavos': ('bandera', 'papeleria, local_copias_e_impresiones_cerca_universidad, local_ciber_cafe'),
    'letrero_impresiones_engargolados': ('bandera', 'papeleria, local_papeleria_escolar'),
    'letrero_tesis_urgentes': ('bandera', 'local_copias_e_impresiones_cerca_universidad, local_libreria_viejo'),
    'letrero_clases_matematicas': ('placa', 'casas; cartel de poste_cables cerca de un campus'),
    'letrero_clases_guitarra': ('placa', 'casas'),
    'letrero_reparo_lavadoras': ('placa', 'casas; bandera en local_lavanderia'),
    'letrero_fletes_mudanzas': ('placa', 'muro_fabrica_antigua_letrero_borrado, bardas'),
    'letrero_cerrajero_24_horas': ('bandera', 'local_ferreteria; cartel de poste_cables'),
    'letrero_plomero': ('bandera', 'local_tlapaleria; placa en casas'),
    'letrero_albanil': ('placa', 'casa de block gris, bardas; bandera en local_tlapaleria'),
    'letrero_compro_fierro_viejo': ('placa', 'muro_bodega_tabique_ventanas_altas_rotas, bardas'),
    'letrero_baile_sonidero_sabado': ('cartel', 'poste_cables (en vez de anuncio_sonidero) y bardas'),
    'letrero_lucha_libre_domingo': ('cartel', 'poste_cables, cabecera del parabus (en vez de cartel_lucha), bardas'),
    'letrero_torneo_futbol': ('cartel', 'poste_cables y bardas a menos de 150 m de una CANCHA'),
    'letrero_feria_libro': ('cartel', 'poste_cables y parabus cerca de un campus; bandera en local_libreria_viejo'),
    'letrero_toquin_explanada': ('cartel', 'poste_cables y bardas a menos de 300 m de un campus'),
    'letrero_asamblea_estudiantil': ('cartel', 'poste_cables y bardas a menos de 300 m de un campus'),
    'letrero_parada_autobus': ('placa', 'espalda del parabus (la señal de poste es senal_parada_autobus)'),
    'letrero_pesero_ruta_23': ('poste', 'AVENIDA sin parabús: parada de pesero'),
    'letrero_taxi_sitio': ('poste', 'AVENIDA, junto a huella PLAZA'),
    'letrero_estacionamiento': ('poste', 'entrada de huella ESTACIONAMIENTO; bandera en local_estacionamiento_publico'),
    'letrero_bicicletas': ('bandera', 'local_bicicletas'),
    'letrero_biblioteca': ('interior', 'puerta de la biblioteca de campus (muro_biblioteca_vidrio_concreto ya trae su nombre)'),
    'letrero_cafeteria': ('interior', 'puerta de la cafetería de campus'),
    'letrero_laboratorio': ('interior', 'puerta de laboratorio'),
    'letrero_aulas': ('bandera', 'muro_edificio_aulas_escaleras (su ventanal no deja lugar a una placa); interior, arranque de pasillo'),
    'letrero_banos_hombres': ('interior', 'puerta de baño'),
    'letrero_banos_mujeres': ('interior', 'puerta de baño'),
    'letrero_salida': ('interior', 'sobre la puerta; flecha a la derecha'),
    'letrero_ruta_evacuacion': ('interior', 'pasillos; flecha a la derecha'),
    'letrero_punto_reunion': ('placa', 'huella ESCUELA (Celda.piso_aula); en la calle va senal_punto_reunion'),
    'letrero_extintor': ('interior', 'sobre cada extintor; la flecha apunta abajo'),
    'letrero_caso_sismo': ('interior', 'aulas y escaleras'),
    'letrero_solo_personal_autorizado': ('placa', 'muro_nave_industrial_lamina_porton; interior, puertas de servicio'),
    'letrero_silencio': ('interior', 'biblioteca'),
    'letrero_no_fumar': ('interior', 'pasillos, baños y sala de cine'),
    'letrero_no_correr': ('interior', 'pasillos y escaleras'),
    'letrero_casilleros': ('interior', 'junto a los casilleros'),
    'letrero_canchas': ('poste', 'huella CANCHA'),
    'letrero_gimnasio': ('bandera', 'local_gimnasio_barrio; interior de campus'),
    'letrero_enfermeria': ('placa', 'muro_clinica_barrio (ver FACHADAS); interior, puerta de enfermería'),
    'letrero_servicios_escolares': ('interior', 'ventanilla de trámites'),
}

# Huecos libres de cada fachada para una placa: celda -> (centro u, centro v, lado en metros, letreros que le quedan).
# La celda mide 4 m de ancho y 3 de alto. Medidos a ojo sobre fachadas.webp y revisados en revision_fachadas.jpg.
CASA = S('letrero', 'se_vende se_renta_cuarto clases_guitarra clases_matematicas reparo_lavadoras plomero cuidado_perro')
COCHERA = ['letrero_no_estacionarse_se_ponchan_llantas']
B = 'casa_casa_planta_baja_'
FACHADAS = {
    B + 'amarillo_mango': (.29, .14, .5, CASA), B + 'azul_anil': (.5, .14, .6, COCHERA), B + 'rosa_mexicano': (.3, .125, .5, CASA),
    B + 'terracota_zaguan': (.3, .145, .5, CASA), B + 'blanco_guardapolvo': (.66, .12, .5, CASA), B + 'naranja_cochera': (.62, .165, .5, COCHERA),
    B + 'verde_bandera': (.27, .135, .5, CASA), B + 'crema_cantera': (.77, .115, .45, CASA), B + 'tabique_aparente': (.5, .185, .42, CASA + ['letrero_albanil']),
    B + 'block_gris': (.18, .165, .5, ['letrero_albanil', 'letrero_se_vende']), B + 'rojo_oxido': (.3, .125, .45, CASA), B + 'turquesa_nicho': (.76, .125, .5, CASA),
    B + 'gris_moderno': (.17, .17, .6, COCHERA), B + 'durazno_dos': (.66, .155, .6, CASA), B + 'azul_cielo': (.35, .12, .5, CASA),
    B + 'mostaza_reja': (.7, .11, .45, ['letrero_cuidado_perro']), B + 'beige_herreria': (.33, .13, .5, CASA), B + 'cafe_cortina': (.18, .15, .6, CASA + COCHERA),
    B + 'blanco_percudido': (.3, .13, .5, CASA), B + 'verde_olivo': (.73, .745, .42, CASA), B + 'coral_azulejo': (.28, .125, .5, CASA), B + 'vino_puerta': (.76, .135, .5, CASA),
    'muro_nave_industrial_lamina_porton': (.5, .14, .6, ['letrero_solo_personal_autorizado'] + COCHERA),
    'muro_bodega_tabique_ventanas_altas_rotas': (.5, .68, 1.2, ['letrero_compro_fierro_viejo', 'letrero_fletes_mudanzas', 'letrero_no_tirar_basura']),
    'muro_fabrica_antigua_letrero_borrado': (.5, .56, .9, ['letrero_fletes_mudanzas', 'letrero_compro_fierro_viejo']),
    'muro_clinica_barrio': (.7, .83, .6, ['letrero_se_ponen_inyecciones', 'letrero_enfermeria']),
}
BARDAS = {'celdas': ['tabique', 'block', 'piso_piedra_braza', 'piso_block_enjarre_medias', 'piso_tabique_pintado_blanco'], 'centro': [.5, .45], 'lado': 1.1,
          'letreros': S('letrero', 'no_tirar_basura compro_fierro_viejo fletes_mudanzas albanil se_vende baile_sonidero_sabado lucha_libre_domingo torneo_futbol toquin_explanada asamblea_estudiantil')}


def celda(n):
    """La pieza a 256 px y su proporción real (ancho entre alto)."""
    if n == 'letrero_liso':
        return opaca(np.full((T, T, 3), 236, np.float32)), 1.
    im = Image.open(os.path.join(ORIG, n + '.png'))
    if im.mode == 'RGB':
        return opaca(rgb(chica(im))), 1.
    # Señal: se recorta a su lámina y llena la celda aunque sea alargada; quien la dibuja le devuelve su proporción.
    im = im.convert('RGBA')
    al = np.asarray(im)[..., 3]
    ys, xs = np.where(al > 118)
    im = im.crop((xs.min(), ys.min(), xs.max() + 1, ys.max() + 1))
    L = T - 2 * MARGEN
    a = np.asarray(im, np.float32)
    a = np.dstack([a[..., :3] * a[..., 3:] / 255, a[..., 3]])
    q = np.zeros((T, T, 4), np.float32)
    q[MARGEN:-MARGEN, MARGEN:-MARGEN] = np.dstack([np.asarray(Image.fromarray(a[..., k]).resize((L, L), Image.LANCZOS)) for k in range(4)])
    lleno = q[..., 3] > 118
    # Los barrenos de la lámina se tapan: a este tamaño solo parpadean.
    fuera = Image.fromarray(np.where(lleno, 255, 0).astype(np.uint8)).copy()      # sin la copia floodfill no escribe nada
    ImageDraw.floodfill(fuera, (0, 0), 128)
    agujeros = np.asarray(fuera) == 0
    assert agujeros.mean() < .01, n
    col = rellena(np.clip(q[..., :3] / np.maximum(q[..., 3], 24)[..., None] * 255, 0, 255), lleno)
    col = rgb(Image.fromarray(col.round().astype(np.uint8)).filter(ImageFilter.UnsharpMask(1, 50, 0)))
    return np.dstack([col.round().astype(np.uint8), np.where(lleno | agujeros, 255, 0).astype(np.uint8)]), im.width / im.height


def lugar(i):
    return (i // 16 % 4) * 4 * T + (i % 4) * T, (i // 64) * 4 * T + (i % 16 // 4) * T


def guardar(im, ruta, q=85):
    im.save(ruta, 'WEBP', quality=q, method=6, exact=True)
    print(os.path.relpath(ruta, AQUI), im.size, os.path.getsize(ruta) // 1024, 'KB')


def sobre_fachadas(piezas):
    """Cada fachada con su placa encima, a 4 × 3 m, para ver que no tape puerta ni ventana."""
    celdas = json.load(open(os.path.join(AQUI, 'celdas.json'), encoding='utf8'))
    orden = [c for h in celdas['fachadas'] for c in h['celdas']]
    at = Image.open(os.path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D', 'fachadas.webp')).convert('RGB')
    w, h, cols = 400, 300, 5
    hoja = Image.new('RGB', (cols * w, -(-len(FACHADAS) // cols) * h))
    for k, (f, (u, v, lado, ls)) in enumerate(FACHADAS.items()):
        x, y = lugar(orden.index(f))
        q = at.crop((x, y, x + T, y + T)).resize((w, h), Image.LANCZOS)
        p = Image.fromarray(piezas[ls[k % len(ls)]]).resize((round(lado * 100),) * 2, Image.LANCZOS)
        q.paste(p, (round(u * w - p.width / 2), round(v * h - p.height / 2)), p)
        hoja.paste(q, (k % cols * w, k // cols * h))
    hoja.save(os.path.join(SAL, 'revision_fachadas.jpg'), quality=88)


def main():
    os.makedirs(SAL, exist_ok=True)
    lista = {r['archivo']: r['descripcion'] for r in csv.DictReader(open(LISTA, encoding='utf-8-sig')) if r['tanda'] == 'T05'}
    usadas = [c for c in CELDAS if c != 'letrero_liso']
    assert sorted(usadas) == sorted(lista) and len(set(CELDAS)) == len(CELDAS), set(lista) ^ set(usadas)
    assert set(PLAN) == set(lista), set(PLAN) ^ set(lista)
    at, piezas, datos = np.zeros((8 * T, 16 * T, 4), np.uint8), {}, {}
    for i, n in enumerate(CELDAS):
        x, y = lugar(i)
        piezas[n], prop = celda(n)
        at[y:y + T, x:x + T] = piezas[n]
        datos[n] = {'proporcion': round(prop, 3), 'forma': forma(n)}
        if n in PLAN:
            datos[n].update(dice=lista[n], modo=PLAN[n][0], donde=PLAN[n][1])
    im = Image.fromarray(at)
    guardar(im, os.path.join(SAL, 'letreros.webp'))
    guardar(mitad(at), os.path.join(SAL, 'letreros_media.webp'))
    hojas = [{'hoja': h, 'celdas': CELDAS[k * 16:k * 16 + 16]} for k, h in enumerate(HOJAS)]
    json.dump({'nota_letreros': 'Cuarta textura (WORLD3D/letreros.webp), con el mismo acomodo: rótulos y señales (T05). Quedan 23 celdas libres al final.', 'letreros': hojas},
              open(os.path.join(SAL, 'celdas_letreros.json'), 'w', encoding='utf8'), ensure_ascii=False, indent=1)
    json.dump({'piezas': datos, 'placas': {f: {'centro': [u, v], 'lado': l, 'letreros': s} for f, (u, v, l, s) in FACHADAS.items()}, 'bardas': BARDAS},
              open(os.path.join(SAL, 'colocacion.json'), 'w', encoding='utf8'), ensure_ascii=False, indent=1)
    vista = Image.new('RGB', im.size, (255, 0, 255)); vista.paste(im.convert('RGB'), (0, 0), im.getchannel('A'))
    vista.resize((2048, 1024), Image.LANCZOS).save(os.path.join(SAL, 'hoja.jpg'), quality=88)
    sobre_fachadas(piezas)
    # Lo que de verdad llega al juego, ya comprimido: tamaño, transparencia limpia y error contra la hoja sin comprimir.
    r = np.asarray(Image.open(os.path.join(SAL, 'letreros.webp')).convert('RGBA'))
    print('alfa', sorted(np.unique(r[..., 3])), '· igual a la hoja:', bool((r[..., 3] == at[..., 3]).all()), '· error medio', round(float(np.abs(r[..., :3].astype(int) - at[..., :3])[at[..., 3] > 0].mean()), 2))


def mitad(at):
    """Celdas de 128 px reducidas cada una por su lado, sin mezclar vecinas ni ablandar la orilla de las láminas."""
    a = at.astype(np.float32).reshape(4 * T, 2, 8 * T, 2, 4)
    w = a[..., 3:] / 255
    col = (a[..., :3] * w).sum((1, 3)) / np.maximum(w.sum((1, 3)), 1e-6)
    col = np.where(w.sum((1, 3)) > 0, col, a[..., :3].mean((1, 3)))
    return Image.fromarray(np.dstack([col.round(), np.where(w.mean((1, 3)) >= .5, 255, 0)]).astype(np.uint8))


if __name__ == '__main__':
    main()
