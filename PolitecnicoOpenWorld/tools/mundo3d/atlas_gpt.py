#!/usr/bin/env python
# Arma las tres texturas del juego (4096×2048, celdas de 256 px): WORLD3D/atlas.webp, con el arte de GPT encima de las celdas pintadas
# de siempre; WORLD3D/fachadas.webp, con las fachadas nuevas de la ciudad, y WORLD3D/objetos.webp, con sus suelos, techos, puestos y plantas.
# Uso:  python atlas_gpt.py                       arma el atlas con lo que hay en celdas_gpt/
#       python atlas_gpt.py --importar            antes pasa a celdas_gpt/ los originales de fuentes_gpt/ (la entrega 02 no está en git)
#       … --hoja salida/ad.jpg                    antes y después de cada celda, para mirarlas todas juntas
# Necesita salida/atlas.png: si falta, `python -B atlas_ps1.py --sin-cielo` lo pinta en un minuto.
# Las piezas entran solas si conservan el encuadre de su celda; las demás se listan para revisarlas a ojo (--aceptar).
# Las coordenadas de los paquetes son proporcionales: cambiar el tamaño del atlas no obliga a hornear nada otra vez.
import argparse
import json
import os
import numpy as np
from PIL import Image, ImageFilter

AQUI = os.path.dirname(os.path.abspath(__file__))
T, VIDRIO = 256, 191          # alfa 191 = vidrio: el juego lo refleja de día y lo prende de noche
FUENTES = os.path.join(AQUI, 'fuentes_gpt')
CELDAS = json.load(open(os.path.join(AQUI, 'celdas.json'), encoding='utf8'))
POS = {n: ((s % 4) * 4 * T + (c % 4) * T, (s // 4) * 4 * T + (c // 4) * T) for s, h in enumerate(CELDAS['hojas']) for c, n in enumerate(h['celdas'])}
GUINDA = np.array([122, 30, 40], np.float32)
LISTAS = os.path.join(AQUI, 'celdas_gpt')      # ya reducidas y con su vidrio: esto sí va en git
JUEGO = os.path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D', 'atlas.webp')
T01 = os.path.join(FUENTES, '02', 'T01')     # las piezas del pedido 02 con el nombre de su celda
PARECIDO = .35                                # menos que esto: la pieza cambió de encuadre y no entra sola


def fuente(n):
    return Image.open(os.path.join(FUENTES, n + '.png')).convert('RGBA')


def chica(im, w=T, h=T):
    q = im.resize((w, h), Image.LANCZOS)
    return q.filter(ImageFilter.UnsharpMask(1, 50, 0))


def rgb(im):
    return np.asarray(im.convert('RGB'), np.float32)


def como(nuevo, viejo, fuerza=1.0):
    """Iguala la claridad media con la celda de siempre: los mapas ya traen sus tintes calculados con ella."""
    lum = lambda a: float((a[..., :3].reshape(-1, 3).mean(0) * (.299, .587, .114)).sum())
    return np.clip(nuevo * ((lum(viejo) / lum(nuevo)) ** fuerza), 0, 255)


def opaca(a, vidrio=None):
    al = np.full(a.shape[:2], 255, np.uint8)
    if vidrio is not None:
        al[vidrio] = VIDRIO
    return np.dstack([a.round().astype(np.uint8), al])


def piso(n, veces=1, fuerza=1.0):
    def f(vieja):
        q = rgb(chica(fuente(n), T // veces, T // veces))
        return opaca(como(np.tile(q, (veces, veces, 1)), vieja.astype(np.float32), fuerza))
    return f


def ventana_uam(vieja):
    """La ventana de la UAM ocupa del 17 al 64 % de la celda y sus marcos son guinda; la fuente los trae oscuros y más abajo."""
    im = fuente('uam_ventana_corrida').convert('RGB')
    H = im.height
    a, b = round(H * .333), round(H * .667)                      # filas de la ventana en la fuente
    y0, y1 = round(T * 22 / 128), round(T * 83 / 128)            # y en la celda
    out = np.vstack([rgb(im.crop((0, 0, H, a)).resize((T, y0), Image.LANCZOS)), rgb(im.crop((0, a, H, b)).resize((T, y1 - y0), Image.LANCZOS)), rgb(im.crop((0, b, H, H)).resize((T, T - y1), Image.LANCZOS))])
    luz = out @ np.array([.299, .587, .114], np.float32)
    banda = np.zeros((T, T), bool)
    banda[y0:y1] = True
    m = np.zeros((T, T), bool)                                   # marcos: 4 hojas, el travesaño y las orillas
    g = 4
    for k in range(5):
        c = min(T, max(0, k * T // 4))
        m[y0:y1, max(0, c - g // 2):min(T, c + g // 2)] = True
    alto = y1 - y0
    for y in (y0, y0 + round(alto * .19), y1 - g):
        m[y:y + g] = True
    m &= banda
    out[m] = GUINDA * (0.75 + 0.5 * np.clip(luz[m] / 90, 0, 1))[:, None]
    vid = banda & ~m
    out[vid] = np.clip(out[vid] * 1.25, 0, 255)
    return opaca(out, vid)


def casa(vieja):
    im = chica(fuente('casa_ventana'))
    a = rgb(im)
    luz = a @ np.array([.299, .587, .114], np.float32)
    v = np.zeros((T, T), bool)
    v[round(T * .245):round(T * .63), round(T * .2):round(T * .8)] = True
    return opaca(a, v & (luz < 118) & (a.max(-1) - a.min(-1) < 60))


def fresno(vieja):
    """Copa nueva sobre el tronco encalado de siempre: los mapas ponen el árbol con el tronco al pie de la celda."""
    im = fuente('fresno')
    al = np.asarray(im)[..., 3]
    ys, xs = np.where(al > 128)
    w, h = T - 6, round(T * .77)
    c = im.crop((xs.min(), ys.min(), xs.max() + 1, ys.max() + 1))
    prem = np.asarray(c, np.float32)
    prem[..., :3] *= prem[..., 3:] / 255
    cap = [np.asarray(Image.fromarray(prem[..., k]).resize((w, h), Image.LANCZOS)) for k in range(4)]
    A = np.clip(cap[3], 0, 255)
    col = np.dstack(cap[:3]) / np.maximum(A, 1)[..., None] * 255
    col = np.clip(col * 1.22, 0, 255)
    out = vieja.copy()
    out[:round(T * .62)] = (*(int(x) for x in col[A > 128].mean(0)), 0)
    quien = A > 118
    zona = out[2:2 + h, 3:3 + w]
    zona[quien] = np.dstack([col, np.full(A.shape, 255)]).round().astype(np.uint8)[quien]
    out[round(T * .62):, :round(T * .43)] = 0                    # hojas viejas que asomaban a los lados del tronco
    out[round(T * .62):, round(T * .57):] = 0
    zona[quien] = np.dstack([col, np.full(A.shape, 255)]).round().astype(np.uint8)[quien]
    # Lo transparente guarda el verde de junto: así los mipmaps no hacen halo.
    vacio = out[..., 3] == 0
    out[vacio, :3] = col[A > 128].mean(0).astype(np.uint8)
    return out


RECETAS = {'adoquin_rojo': piso('adoquin_rojo', 2), 'asfalto': piso('asfalto', 1, .8), 'pasto': piso('pasto', 1, .85), 'uam_ventana_corrida': ventana_uam, 'casa_ventana': casa, 'fresno': fresno}


def parecido(nueva, vieja):
    """Correlación a 16×16: las puertas, ventanas y letreros tienen que seguir donde los mapas los esperan."""
    def f(a):
        q = a[..., :3].astype(np.float32) * (a[..., 3:] > 100) + 128 * (a[..., 3:] <= 100)
        q = np.asarray(Image.fromarray(q.astype(np.uint8)).resize((16, 16), Image.BOX), np.float32)
        return (q - q.mean((0, 1))).ravel()
    x, y = f(nueva), f(vieja)
    return float((x * y).sum() / (np.linalg.norm(x) * np.linalg.norm(y) + 1e-6))


def pieza(n, hoja, vieja):
    """Una celda del pedido 02 con la transparencia y el vidrio que el juego espera de la de siempre."""
    im = Image.open(os.path.join(T01, n + '.png')).convert('RGBA')
    al = np.asarray(im.getchannel('A').resize((T, T), Image.LANCZOS))
    va = vieja[..., 3]
    hueca = (va == 0).mean() > .01
    if hueca:
        a = np.asarray(im, np.float32)
        a[..., :3] *= a[..., 3:] / 255
        q = np.dstack([np.asarray(Image.fromarray(a[..., k]).resize((T, T), Image.LANCZOS)) for k in range(3)])
        col = np.clip(q / np.maximum(al, 1)[..., None] * 255, 0, 255)
        lleno = al > 118
        if not lleno.any() or lleno.mean() > .985:
            raise ValueError('sin transparencia')
    else:
        col = rgb(chica(im)); lleno = np.ones((T, T), bool)
    ref = vieja[va > 100][:, :3].astype(np.float32).mean(0)
    # Los mapas ya traen tintes calculados con el color medio de cada celda: los materiales lo conservan y lo demás solo la claridad.
    med = col[lleno].mean(0)
    k = ref / np.maximum(med, 1) if hoja == 'superficies' else np.full(3, ref @ (.299, .587, .114) / max(1., med @ (.299, .587, .114)))
    col = np.clip(col * np.clip(1 + (k - 1) * .85, .55, 1.8), 0, 255)
    out = np.zeros((T, T, 4), np.uint8)
    out[..., :3] = np.where(lleno[..., None], col, col[lleno].mean(0)).round()
    out[..., 3] = np.where(lleno, 255, 0)
    if (va == VIDRIO).mean() > .005:
        luz = os.path.join(T01, n + '_luz.png')
        m = np.asarray(Image.open(luz).convert('L').resize((T, T), Image.BOX)) > 127 if os.path.exists(luz) else va == VIDRIO
        out[m & lleno, 3] = VIDRIO
    return out


# ── Segunda textura: fachadas de la ciudad ──
FACHADAS = [c for h in CELDAS['fachadas'] for c in h['celdas']]
JUEGO_FACHADAS = os.path.join(os.path.dirname(JUEGO), 'fachadas.webp')
TANDA = {'local': 'T02', 'casa': 'T03', 'alto': 'T03', 'muro': 'T03'}
# Mientras GPT no entrega una pieza, su lugar lo ocupa una celda parecida de la primera textura.
SUPLENTES = {'local': 'abarrotes tortilleria taqueria farmacia papeleria conveniencia estetica vulcanizadora fonda panaderia'.split(), 'casa': ['zaguan', 'casa_ventana'],
             'alto': 'piso_mamey piso_azul piso_menta piso_amarillo piso_blanco piso_rosa piso_oficina piso_unidad'.split(), 'muro': ['barda_sonidero', 'mural_maguey', 'cortina_grafiti']}

# Donde el parecido importa (una escuela con cortina de taller no es una escuela) se dice cuál.
SUPLENTE_DE = {n: c for c, ns in {
    'puerta_doble': 'muro_escuela_primaria_publica', 'piso_unidad': 'muro_unidad_habitacional_piso_tipo', 'zaguan': 'muro_entrada_vecindad',
    'entrada_deptos': 'muro_clinica muro_hotel muro_unidad_habitacional_planta_baja', 'persiana': 'muro_mercado muro_plaza_comercial muro_cine muro_nave', 'block': 'muro_bodega muro_fabrica',
    'piso_setentas': 'muro_edificio_aulas concreto_setenta', 'piso_oficina': 'muro_biblioteca oficina_vidrio', 'piso_blanco': 'blanco crema lila beige edificio_vivienda_blanco',
    'piso_amarillo': 'amarillo mostaza edificio_vivienda_ocre', 'piso_azul': 'azul mosaico_veneciano_azul', 'piso_menta': 'verde_menta turquesa mosaico_veneciano_verde',
    'piso_rosa': 'rosa_mexicano', 'piso_mamey': 'terracota naranja durazno', 'piso_tabique': 'tabique ladrillo', 'piso_block': 'block gris_moderno'}.items() for n in ns.split()}


def suplente(n, i):
    q = n.removeprefix('alto_piso_alto_')
    p = next((s for k, s in SUPLENTE_DE.items() if (q + '_').startswith(k + '_')), None)
    s = SUPLENTES[n.split('_')[0]]
    return p or s[i % len(s)]


def original(n):
    return os.path.join(FUENTES, '02', TANDA[n.split('_')[0]], n + '.png')


def fachada(n):
    """Una fachada nueva: opaca, con su claridad y con el vidrio de su máscara."""
    im = Image.open(original(n)).convert('RGB')
    luz = original(n)[:-4] + '_luz.png'
    m = np.asarray(Image.open(luz).convert('L').resize((T, T), Image.BOX)) > 127 if os.path.exists(luz) else None
    # Una máscara casi vacía o casi llena está mal hecha: mejor sin ventanas encendidas que con el muro entero brillando.
    return opaca(rgb(chica(im)), m if m is not None and .004 < m.mean() < .75 else None)


def pagina(at, celdas, pariente):
    out = np.zeros((8 * T, 16 * T, 4), np.uint8)
    listas = 0
    for i, n in enumerate(celdas):
        x, y = (i // 16 % 4) * 4 * T + (i % 4) * T, (i // 64) * 4 * T + (i % 16 // 4) * T
        r = os.path.join(LISTAS, n + '.webp')
        if os.path.exists(r):
            out[y:y + T, x:x + T] = np.asarray(Image.open(r).convert('RGBA')); listas += 1
        else:
            a, b = POS[pariente(n, i)]
            out[y:y + T, x:x + T] = at[b:b + T, a:a + T]
    return out, listas


# ── Tercera textura: suelos y techos (T04), objetos de calle (T06) y plantas (T07) ──
OBJETOS = [c for h in CELDAS['objetos'] for c in h['celdas']]
JUEGO_OBJETOS = os.path.join(os.path.dirname(JUEGO), 'objetos.webp')
TANDA.update(piso='T04', obj='T06', planta='T07')
# A qué celda de la primera textura se parece cada una: ocupa su lugar mientras no llega y de ella sale la claridad que debe tener.
PARIENTE = {n: c for c, ns in {
    'banqueta': 'piso_banqueta_concreto_lavado piso_banqueta_rota_raices piso_piedra_laja', 'adoquin_gris': 'piso_adoquin_hexagonal_gris piso_empedrado_rio piso_grava', 'adoquin_rojo': 'piso_adoquin_hexagonal_rojo',
    'guarnicion': 'piso_adoquin_espiga_amarillo piso_loseta_podotactil_amarilla', 'asfalto': 'piso_asfalto_bacheo piso_asfalto_recien_puesto', 'uam_azotea': 'piso_carretera_concreto piso_azotea_concreto_grietas piso_impermeabilizante_blanco',
    'piedra_volcanica': 'piso_tezontle_triturado piso_piedra_braza', 'tierra': 'piso_tierra_hojas piso_tierra_seca_agrietada', 'pasto': 'piso_pasto_seco piso_pasto_alto piso_pasto_flores', 'cancha': 'piso_cancha_concreto_verde piso_cancha_futbol_sintetica',
    'azotea_roja': 'piso_impermeabilizante_rojo piso_teja_barro', 'muro_blanco': 'piso_aplanado_amarillo piso_aplanado_rugoso_blanco piso_tabique_pintado_blanco', 'lamina': 'piso_lamina_galvanizada piso_lamina_oxidada',
    'ciego_gris': 'piso_concreto_manchado_humedad piso_aplanado_descarapelado_azul piso_aplanado_descarapelado_rosa', 'concreto': 'piso_concreto_aparente_cimbra piso_cantera_gris', 'block': 'piso_block_enjarre_medias', 'tabique': 'piso_tabique_rojo_limpio piso_cantera_rosa',
    'persiana': 'obj_cortina_metalica_cerrada', 'cortina_grafiti': 'obj_cortina_metalica_grafiti', 'zaguan': 'obj_porton_cochera', 'coladera': 'obj_registro_electrico', 'tinaco': 'obj_tinaco_negro obj_tinaco_gris obj_tambo_azul_agua',
    'metal': 'obj_tanque_estacionario obj_cilindro_gas', 'bocina': 'obj_bocina_sonidera_grande', 'lona_rosa': 'obj_puesto_dulces obj_puesto_flores obj_puesto_frutas obj_puesto_fundas_celular obj_puesto_jugos obj_puesto_juguetes obj_puesto_lucha_libre_mascaras obj_puesto_ropa',
    'puesto_tacos': 'obj_puesto_tacos_lamina_blanca obj_puesto_tacos_lamina_roja obj_puesto_tortas obj_carrito_hot_dogs', 'periodicos': 'obj_puesto_periodicos_cerrado', 'carrito_elotes': 'obj_carrito_camotes obj_carrito_elotes obj_carrito_helados',
    'tambo': 'obj_bote_basura_gris obj_bote_basura_naranja obj_contenedor_verde obj_contenedor_reciclaje obj_trafitambo', 'negro': 'obj_bolsas_basura', 'telefono': 'obj_caseta_telefonica obj_buzon obj_parquimetro', 'reja_roja': 'obj_banca_herreria',
    'tope': 'obj_barrera_obra', 'refrigerador': 'obj_maquina_refrescos obj_refrigerador_refrescos_genericos', 'llanta': 'obj_llantas_apiladas', 'huacal': 'obj_monton_ladrillos obj_cajas_refresco_apiladas obj_garrafones_apilados obj_huacales_vacios obj_costales obj_cajas_carton',
    'jardinera': 'planta_maceton_concreto planta_maceta_barro_geranio', 'seto': 'planta_arrayan_recortado planta_arbusto_redondo', 'bugambilia': 'planta_bugambilia_blanca planta_bugambilia_magenta planta_bugambilia_naranja planta_rosal planta_hortensia',
    'arbusto': 'planta_lavanda planta_agapando', 'maguey': 'planta_maguey_grande', 'nopal': 'planta_nopal_tunas planta_organo', 'pasto_alto': 'planta_pasto_alto_seco planta_maleza_banqueta', 'madera': 'planta_tronco_cortado',
    'fresno': 'planta_aguacate planta_ahuehuete planta_cedro planta_ficus_alto planta_ficus_podado_redondo planta_fresno_joven planta_hule_grande planta_laurel_india planta_naranjo planta_nispero planta_pino planta_tepozan planta_trueno_podado',
    'eucalipto': 'planta_alamo planta_casuarina planta_cipres planta_eucalipto_alto', 'colorin': 'planta_colorin_flor planta_liquidambar_otono', 'jacaranda': 'planta_jacaranda_flor planta_jacaranda_sin_flor',
    'pirul': 'planta_pirul_grande planta_sauce_lloron', 'palmera': 'planta_palma_yuca planta_palmera_canaria planta_palmera_washingtonia planta_platano'}.items() for n in ns.split()}
# Materiales con la pieza muy grande: se repiten dentro de su celda para que un tabique mida lo que un tabique.
# Los del suelo abierto cubren 6 u 8 m por celda: con 4 veces, una hoja seca queda de un palmo y una brizna de un par.
VECES = {'piso_tabique_rojo_limpio': 2, 'piso_piedra_laja': 2, 'piso_tierra_hojas': 4, 'piso_pasto_alto': 4, 'piso_grava': 4, 'piso_tezontle_triturado': 4, 'piso_tabique_pintado_blanco': 2, 'piso_adoquin_hexagonal_gris': 2, 'piso_adoquin_hexagonal_rojo': 2, 'piso_adoquin_espiga_amarillo': 2, 'piso_teja_barro': 2, 'piso_cantera_rosa': 2, 'piso_lamina_galvanizada': 2, 'piso_lamina_oxidada': 2}
# Cuánto se acerca cada pieza a la claridad de su pariente. Los aplanados de color menos: aclarados del todo parecían de plástico.
FUERZA = {'piso': .75, 'obj': .35, 'planta': .5, 'piso_aplanado_descarapelado_azul': .15, 'piso_aplanado_descarapelado_rosa': .3, 'piso_aplanado_amarillo': .3, 'piso_impermeabilizante_blanco': .3}
SUMA = {'piso_asfalto_recien_puesto'}            # casi negro: multiplicado al tono de las demás calles se llenaba de chispas blancas


# Demasiado vivos junto a los de siempre: además de la claridad, su color se acerca al del pariente (1 = el mismo color medio).
TONO = {'piso_pasto_alto': 1, 'piso_pasto_seco': .5, 'piso_pasto_flores': .5, 'piso_cancha_futbol_sintetica': .5, 'piso_impermeabilizante_rojo': .5, 'piso_tierra_hojas': .5}


def rellena(col, lleno):
    """Lo transparente toma el color de lo que tiene más cerca: así los mipmaps no hacen halo."""
    c, w = [col * lleno[..., None]], [lleno.astype(np.float32)]
    suma = lambda a: a[::2, ::2] + a[1::2, ::2] + a[::2, 1::2] + a[1::2, 1::2]
    while c[-1].shape[0] > 1:
        c.append(suma(c[-1])); w.append(suma(w[-1]))
    q = c[-1] / np.maximum(w[-1], 1e-6)[..., None]
    for a, b in zip(c[-2::-1], w[-2::-1]):
        q = np.where(b[..., None] > 0, a / np.maximum(b, 1e-6)[..., None], q.repeat(2, 0).repeat(2, 1))
    return q


def silueta(al, planta):
    """Qué texeles se ven. Las hojas y ramas delgadas bajan el corte hasta que la copa no se deshaga de lejos."""
    for u in (118, 96, 76, 58) if planta else (118,):
        m = al > u
        lejos = m.reshape(T // 4, 4, T // 4, 4).mean((1, 3)) > .5
        if lejos.mean() >= .92 * al.mean() / 255:
            break
    return m


def recorte(im):
    """La planta llena su celda, con el tronco al centro y la tierra en la última fila; la medida real la pone quien la dibuja (kit_arte.mjs)."""
    a = np.asarray(im.getchannel('A')) > 60
    ys, xs = np.where(a)
    pie = np.where(a[ys.max() - im.height // 14:ys.max() - im.height // 60])[1]
    c = (pie.min() + pie.max()) / 2
    m = max(c - xs.min(), xs.max() - c) * T / (T - 6)
    return im.crop((round(c - m), round(ys.min() - (ys.max() - ys.min()) * 3 / T), round(c + m), ys.max() + 1))


def objeto(n, at):
    """Una celda de la tercera textura a partir de su original."""
    im, tipo = Image.open(original(n)), n.split('_')[0]
    x, y = POS[PARIENTE[n]]
    ref = at[y:y + T, x:x + T]
    lum = lambda a: float(a.reshape(-1, 3).mean(0) @ (.299, .587, .114))
    if tipo == 'piso' or im.mode == 'RGB':
        v = VECES.get(n, 1)
        col, lleno = np.tile(rgb(chica(im.convert('RGB'), T // v, T // v)), (v, v, 1)), np.ones((T, T), bool)
    else:
        im = im.convert('RGBA')
        if tipo == 'planta':
            im = recorte(im)
        a = np.asarray(im, np.float32)
        a = np.dstack([a[..., :3] * a[..., 3:] / 255, a[..., 3]])
        q = [np.asarray(Image.fromarray(a[..., k]).resize((T, T), Image.LANCZOS)) for k in range(4)]
        lleno = silueta(np.clip(q[3], 0, 255), tipo == 'planta')
        col = rellena(np.clip(np.dstack(q[:3]) / np.maximum(q[3], 24)[..., None] * 255, 0, 255), lleno)
        col = rgb(Image.fromarray(col.round().astype(np.uint8)).filter(ImageFilter.UnsharpMask(1, 50, 0)))
    vecino = ref[ref[..., 3] > 100][:, :3].astype(np.float32)
    if n in TONO:
        col = col * (vecino.mean(0) / col.mean((0, 1))) ** TONO[n]
    k = lum(vecino) / max(1., lum(col[lleno]))
    f = 1 + (k - 1) * FUERZA.get(n, FUERZA[tipo])
    col = np.clip(col + (f - 1) * lum(col[lleno]) if n in SUMA else col * np.clip(f, .6, 1.8), 0, 255)
    return np.dstack([col.round().astype(np.uint8), np.where(lleno, 255, 0).astype(np.uint8)])


def importar(base, aceptar):
    """De los originales de 1024 px a celdas_gpt/<celda>.webp."""
    hojas = {c: h['hoja'] for h in CELDAS['hojas'] for c in h['celdas']}
    os.makedirs(LISTAS, exist_ok=True)
    entran, fuera = 0, []
    for n, (x, y) in POS.items():
        vieja = base[y:y + T, x:x + T].copy()
        if os.path.exists(os.path.join(T01, n + '.png')):
            try:
                nueva = pieza(n, hojas[n], vieja)
            except (ValueError, OSError) as e:      # a medio guardar o sin transparencia: se queda la que había
                fuera.append(f'{n} ({e})'); continue
            r = parecido(nueva, vieja)
            if hojas[n] != 'superficies' and r < PARECIDO and n not in aceptar:
                fuera.append(f'{n} ({r:.2f})'); continue
        elif n in RECETAS and os.path.exists(os.path.join(FUENTES, n + '.png')):
            nueva = RECETAS[n](vieja)
        else:
            continue
        Image.fromarray(nueva).save(os.path.join(LISTAS, n + '.webp'), 'WEBP', quality=94, method=4, exact=True)
        entran += 1
    for n in FACHADAS + OBJETOS:
        if os.path.exists(original(n)):
            try:
                nueva = fachada(n) if n in FACHADAS else objeto(n, base)
            except OSError as e:
                fuera.append(f'{n} ({e})'); continue
            Image.fromarray(nueva).save(os.path.join(LISTAS, n + '.webp'), 'WEBP', quality=94, method=4, exact=True)
            entran += 1
    print(entran, 'celdas importadas; fuera:', ', '.join(fuera) or 'ninguna')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--salida', default=JUEGO)
    ap.add_argument('--calidad', type=int, default=85, help='del WebP; 0 = sin pérdida')
    ap.add_argument('--importar', action='store_true')
    ap.add_argument('--aceptar', nargs='*', default=[], help='celdas revisadas a ojo que entran aunque hayan cambiado de encuadre')
    ap.add_argument('--hoja', help='jpg con el antes y el después de cada celda nueva')
    o = ap.parse_args()
    base = Image.open(os.path.join(AQUI, 'salida', 'atlas.png')).convert('RGBA')
    base = np.array(base.resize((base.width * 2, base.height * 2), Image.NEAREST))
    if o.importar:
        importar(base, o.aceptar)
    at = base.copy()
    nuevas = [n for n in POS if os.path.exists(os.path.join(LISTAS, n + '.webp'))]
    for n in nuevas:
        x, y = POS[n]
        at[y:y + T, x:x + T] = np.asarray(Image.open(os.path.join(LISTAS, n + '.webp')).convert('RGBA'))
    if o.hoja and nuevas:
        cols = 8; w = 2 * T + 8
        h = Image.new('RGB', (cols * w, -(-len(nuevas) // cols) * (T + 8)), (120, 170, 220))
        for i, n in enumerate(nuevas):
            x, y = POS[n]
            for k, a in enumerate((base, at)):
                q = Image.fromarray(a[y:y + T, x:x + T])
                h.paste(q.convert('RGB'), (i % cols * w + k * T, i // cols * (T + 8)), q.getchannel('A').point(lambda v: 255 if v > 100 else 0))
        h.save(o.hoja, quality=90)
    im = Image.fromarray(at)
    im.save(o.salida, 'WEBP', **({'quality': o.calidad, 'method': 4, 'exact': True} if o.calidad else {'lossless': True, 'exact': True, 'quality': 100, 'method': 4}))
    print(len(nuevas), 'celdas nuevas en', os.path.normpath(o.salida), im.size, os.path.getsize(o.salida) // 1024, 'KB')
    for que, celdas, pariente, juego in (('fachadas', FACHADAS, suplente, JUEGO_FACHADAS), ('objetos', OBJETOS, lambda n, i: PARIENTE[n], JUEGO_OBJETOS)):
        out, listas = pagina(at, celdas, pariente)
        s2 = juego if o.salida == JUEGO else o.salida[:-5] + f'_{que}.webp'
        Image.fromarray(out).save(s2, 'WEBP', quality=o.calidad or 90, method=4, exact=True)
        print(listas, 'de', len(celdas), que, 'en', os.path.normpath(s2), os.path.getsize(s2) // 1024, 'KB')
    return im


if __name__ == '__main__':
    main()
