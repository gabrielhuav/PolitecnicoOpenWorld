# Lote T10: iconos de GPT a WebP chico para la interfaz. Solo exporta los que pide el código (IconoPow y StreetFood); los demás quedan
# en la hoja sin_usar.png. Para conectar otro: se agrega a IconoPow.kt, se usa en la interfaz y se corre con --juego.
# Uso: python -B lote_iconos.py           deja todo en salida/lotes/T10_iconos/ y no toca assets/
#      python -B lote_iconos.py --juego   además copia a app/src/main/assets/SPRITES/ICONS los nuevos o cambiados (ArtStandardTest los revisa)
#   SPRITES/ICONS/<nombre>.webp   192x192, para botones, avisos y menús (ahí ya viven los .svg de NPC)
#   candidatos_OBJECTS/           256x256, la medida que exige ArtStandardTest, por si el dueño quiere cambiar los dibujos del mapa
import json
import os
import re
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

AQUI = os.path.dirname(os.path.abspath(__file__))
FUENTE = os.path.join(AQUI, 'fuentes_gpt', '02', 'T10')
SALIDA = os.path.join(AQUI, 'salida', 'lotes', 'T10_iconos')
JUEGO, OBJETOS, VISTAS = os.path.join(SALIDA, 'SPRITES', 'ICONS'), os.path.join(SALIDA, 'candidatos_OBJECTS'), os.path.join(SALIDA, 'vistas')
RAIZ = os.path.join(AQUI, '..', '..')
SPRITES = os.path.join(RAIZ, 'app', 'src', 'main', 'assets', 'SPRITES')
HOY, EN_JUEGO = os.path.join(SPRITES, 'OBJECTS'), os.path.join(SPRITES, 'ICONS')
COMUN = os.path.join(RAIZ, 'shared', 'src', 'commonMain', 'kotlin', 'ovh', 'gabrielhuav', 'pow')
LADO, CALIDAD, MARGEN = 192, 85, .03
CAMBIOS = {'icono_botiquin': 'botiquin', 'icono_vendas': 'venda', 'icono_pizza': 'pizza'}
# Negros sobre los paneles oscuros del inventario y los avisos: se aclaran y llevan un borde claro, o solo se ve la punta de la llave.
OSCUROS = ('icono_llave_coche', 'icono_linterna', 'icono_mochila', 'icono_radio', 'icono_radio_policia', 'icono_casco', 'icono_motor',
           'icono_refresco_sin_marca')
# Su orilla se pierde contra el color del botón o del aviso donde van (menos de 3:1): llevan el mismo borde, sin aclararse.
SOLO_BORDE = ('icono_bate', 'icono_botella_agua', 'icono_caja_herramientas', 'icono_candado', 'icono_gasolina', 'icono_guantes_box',
              'icono_libro', 'icono_llave_inglesa', 'icono_martillo', 'icono_pila')
# El celular es claro y sale sobre el mapa, que de día también lo es: el suyo es oscuro.
BORDE_OSCURO = ('icono_celular',)
# Por qué no entraron los demás. Casi todos son cosas que el juego no tiene: agregarlas lo decide el dueño.
SIN_USAR = {
    'sería una comida o bebida nueva en los puestos':
        'agua_horchata agua_jamaica cacahuates cafe_llevar cafe_olla chicharron_preparado chilaquiles churro concha cuernito enchiladas '
        'flauta jugo_naranja mazapan nieve oreja_pan paleta pan_muerto pozole rosca sopa_instantanea sope',
    'sería una comida nueva y la caja roja recuerda a una cadena conocida: antes habría que cambiarle el color': 'papas_fritas',
    'sería un objeto nuevo de la mochila':
        'brocha cargador cinta_adhesiva cuerda desarmador encendedor extintor ganzua lata_aerosol llanta pastillas pinzas taladro termometro',
    'ningún menú ni objeto de hoy es eso: útiles y escuela': 'bata calculadora compas diploma lapiz lentes memoria_usb pluma regla tesis',
    'ningún menú ni objeto de hoy es eso: deporte y calle': 'balon_basquetbol balon_futbol bandera_meta bicicleta cono patineta raqueta',
    'ningún menú ni objeto de hoy es eso: fiesta': 'calavera_azucar flor_cempasuchil mascara_luchador papel_picado regalo veladora',
    'ningún menú ni objeto de hoy es eso: varios':
        'audifonos brujula camara carta escudo esposas medalla microfono pancarta placa_policia_generica silbato trofeo volante',
    'el dinero ya tiene la bolsa (saldo) y el billete (avisos)': 'cartera monedas',
    'las llaves de coche ya tienen su dibujo': 'llavero',
    'la laptop del juego es un coleccionable y ya tiene su propio arte': 'laptop',
    'el contenedor del mapa es un cofre de madera, no un paquete': 'paquete',
    'el bonus de Titulación por Combate ya tiene su arte animado': 'examen pinata',
    'serviría en el menú, pero ahí los demás iconos son siluetas de un color y se vería mezclado': 'bocina libreta',
    'viene en blanco: a 24 dp es un rectángulo verde, o un gafete vacío': 'credencial_escolar_blanco tarjeta_transporte_blanco',
}


def usados():
    """Los archivos que pide la interfaz: las entradas de IconoPow y las comidas de los puestos."""
    def enum(ruta, nombre):
        with open(os.path.join(COMUN, *ruta), encoding='utf-8') as f:
            return f.read().split(f'enum class {nombre}(', 1)[1].split('{', 1)[1].split(';', 1)[0]
    iconos = re.findall(r'^\s*[A-Z_]+\("(\w+)"\)', enum(('ui', 'components', 'IconoPow.kt'), 'IconoPow'), re.M)
    comidas = re.findall(r'^\s*([A-Z_]+)\(', enum(('domain', 'models', 'survival', 'StreetFood.kt'), 'StreetFood'), re.M)
    return {'icono_' + n.lower() for n in iconos + comidas}


def sin_marca(a, nombre):
    """Dos dibujos recordaban a marcas conocidas: el dorado de la pila pasa a verde y la tapa roja del refresco, al azul de la lata del juego."""
    h = np.asarray(Image.fromarray(a[..., :3]).convert('HSV')).copy()
    if nombre == 'icono_pila':
        cambia, tono, fuerza = (h[..., 0] > 12) & (h[..., 0] < 42) & (h[..., 1] > 110), 92, .72
    else:
        filas = np.nonzero((a[..., 3] > 8).any(axis=1))[0]
        cambia, tono, fuerza = (h[..., 0] < 14) | (h[..., 0] > 240), 155, 1
        cambia &= np.arange(len(h))[:, None] < filas[0] + .17 * (filas[-1] - filas[0])
    h[..., 0] = np.where(cambia, tono, h[..., 0])
    h[..., 1] = np.where(cambia, (h[..., 1] * fuerza).astype(np.uint8), h[..., 1])
    return np.dstack([np.asarray(Image.fromarray(h, 'HSV').convert('RGB')), a[..., 3]])


def con_borde(a, aclarar, color):
    """Rodea la figura con un borde de ~1 pixel a la medida de un botón (30 px); con aclarar, además levanta las sombras."""
    lado = max(a.shape[:2])
    g = int(round(lado * .032))
    a = np.pad(a, ((g + 2, g + 2), (g + 2, g + 2), (0, 0)))
    alfa = Image.fromarray(a[..., 3])
    # El dibujo mide más de mil pixeles: se engorda la silueta en chico y se regresa a su tamaño, que es lo mismo y no tarda
    chico = alfa.resize((max(1, alfa.width // 4), max(1, alfa.height // 4)), Image.BOX)
    gordo = chico.filter(ImageFilter.MaxFilter(2 * max(1, g // 4) + 1)).filter(ImageFilter.GaussianBlur(1)).resize(alfa.size, Image.BICUBIC)
    rgb = 255 * (a[..., :3] / 255.) ** (.62 if aclarar else 1)
    t = a[..., 3:4] / 255.
    rgb = rgb * t + np.array(color) * (1 - t)
    return np.dstack([rgb.round().astype(np.uint8), np.maximum(np.asarray(gordo), a[..., 3])])


def icono(ruta, lado):
    a = np.asarray(Image.open(ruta).convert('RGBA'))
    nombre = os.path.basename(ruta)[:-4]
    if nombre in ('icono_pila', 'icono_refresco_sin_marca'):
        a = sin_marca(a, nombre)
    if nombre in OSCUROS + SOLO_BORDE + BORDE_OSCURO:
        a = con_borde(a, nombre in OSCUROS, (28, 30, 38) if nombre in BORDE_OSCURO else (222, 226, 234))
    ys, xs = np.nonzero(a[..., 3] > 8)
    a = a[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    n = int(round(max(a.shape[:2]) / (1 - 2 * MARGEN)))                 # cuadrado con poco margen: en la interfaz se ven de 16 a 48 dp
    c = np.zeros((n, n, 4), np.uint8)
    y, x = (n - a.shape[0]) // 2, (n - a.shape[1]) // 2
    c[y:y + a.shape[0], x:x + a.shape[1]] = a
    # Pillow reduce RGBA premultiplicando: la orilla no toma el color del fondo transparente
    return Image.fromarray(c).resize((lado, lado), Image.LANCZOS)


def hoja(nombres, archivo):
    """Cada icono a tamaño real de la interfaz (96, 48 y 30 pixeles) sobre su fondo oscuro."""
    s = Image.new('RGB', (13 * 190, -(-len(nombres) // 13) * 130), (30, 30, 36))
    d = ImageDraw.Draw(s)
    for i, (n, im) in enumerate(nombres):
        x, y = i % 13 * 190, i // 13 * 130
        for px, dx, dy in ((96, 4, 4), (48, 104, 4), (30, 104, 62)):
            q = im.resize((px, px), Image.LANCZOS)
            s.paste(q, (x + dx, y + dy), q)
        d.text((x + 4, y + 106), n[6:], fill=(230, 230, 230))
    s.save(os.path.join(VISTAS, archivo))


def main():
    for d in (JUEGO, OBJETOS, VISTAS):
        os.makedirs(d, exist_ok=True)
    dibujos = sorted(f[:-4] for f in os.listdir(FUENTE) if f.endswith('.png'))
    pedidos = usados()
    faltan = pedidos - set(dibujos)
    if faltan:
        sys.exit('El código pide iconos sin dibujo: ' + ', '.join(sorted(faltan)))
    pesos, vistas, cambiados = {}, [], []
    for n in sorted(pedidos):
        ruta = os.path.join(JUEGO, n + '.webp')
        icono(os.path.join(FUENTE, n + '.png'), LADO).save(ruta, 'WEBP', quality=CALIDAD, method=6)
        pesos[n] = os.path.getsize(ruta)
        vistas.append((n, Image.open(ruta).convert('RGBA')))
        if '--juego' in sys.argv:
            with open(ruta, 'rb') as f:
                nuevo = f.read()
            destino = os.path.join(EN_JUEGO, n + '.webp')
            if not os.path.exists(destino) or open(destino, 'rb').read() != nuevo:
                with open(destino, 'wb') as f:
                    f.write(nuevo)
                cambiados.append(n)
    for n, objeto in CAMBIOS.items():
        icono(os.path.join(FUENTE, n + '.png'), 256).save(os.path.join(OBJETOS, objeto + '.webp'), 'WEBP', quality=CALIDAD, method=6)
    with open(os.path.join(VISTAS, 'pesos.json'), 'w') as f:
        json.dump(pesos, f, indent=1)
    sobran = [n for n in dibujos if n not in pedidos]
    anotados = {'icono_' + n for lista in SIN_USAR.values() for n in lista.split()}
    for n in sorted(anotados ^ set(sobran)):
        print('SIN_USAR por corregir:', n, '(ya se usa o no existe)' if n in anotados else '(falta el motivo)')
    hoja(vistas, 'iconos.png')
    hoja([(n, icono(os.path.join(FUENTE, n + '.png'), LADO)) for n in sobran], 'sin_usar.png')
    print(len(pesos), 'iconos', sum(pesos.values()), 'bytes;', len(sobran), 'dibujos sin usar')
    if '--juego' in sys.argv:
        print(len(cambiados), 'copiados al juego:', ' '.join(cambiados))
    c = Image.new('RGB', (6 * 264, 264), (70, 72, 78))
    for i, v in enumerate(CAMBIOS.values()):
        for j, carpeta in enumerate((HOY, OBJETOS)):
            q = Image.open(os.path.join(carpeta, v + '.webp')).convert('RGBA')
            c.paste(q, ((i * 2 + j) * 264 + 4, 4), q)
    c.save(os.path.join(VISTAS, 'objetos_hoy_vs_gpt.png'))


if __name__ == '__main__':
    main()
