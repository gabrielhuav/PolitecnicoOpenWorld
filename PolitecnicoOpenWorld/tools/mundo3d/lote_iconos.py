# Lote T10: iconos de GPT a WebP chico para la interfaz. No toca los originales ni nada de assets/: deja todo en salida/lotes/T10_iconos/.
# Uso: python -B lote_iconos.py
#   SPRITES/ICONS/<nombre>.webp   192x192, para botones, avisos y menús (ahí ya viven los .svg de NPC; ArtStandardTest no fija esa carpeta)
#   candidatos_OBJECTS/           256x256, la medida que exige ArtStandardTest, por si el dueño quiere cambiar los dibujos del mapa
import json
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

AQUI = os.path.dirname(os.path.abspath(__file__))
FUENTE = os.path.join(AQUI, 'fuentes_gpt', '02', 'T10')
SALIDA = os.path.join(AQUI, 'salida', 'lotes', 'T10_iconos')
JUEGO, OBJETOS, VISTAS = os.path.join(SALIDA, 'SPRITES', 'ICONS'), os.path.join(SALIDA, 'candidatos_OBJECTS'), os.path.join(SALIDA, 'vistas')
HOY = os.path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'SPRITES', 'OBJECTS')
LADO, CALIDAD, MARGEN = 192, 85, .03
CAMBIOS = {'icono_botiquin': 'botiquin', 'icono_vendas': 'venda', 'icono_pizza': 'pizza'}
# Negros sobre los paneles oscuros del inventario: se aclaran y llevan un borde claro, o solo se ve la punta de la llave
OSCUROS = ('icono_llave_coche', 'icono_linterna')


def sin_marca(a):
    """La pila salió negra con dorado, como una marca conocida: el dorado pasa a verde."""
    im = Image.fromarray(a[..., :3]).convert('HSV')
    h = np.asarray(im).copy()
    dorado = (h[..., 0] > 12) & (h[..., 0] < 42) & (h[..., 1] > 110)
    h[..., 0] = np.where(dorado, 92, h[..., 0])
    h[..., 1] = np.where(dorado, (h[..., 1] * .72).astype(np.uint8), h[..., 1])
    return np.dstack([np.asarray(Image.fromarray(h, 'HSV').convert('RGB')), a[..., 3]])


def con_borde(a):
    """Aclara las sombras y rodea la figura con un borde claro de ~1 pixel a la medida de un botón (30 px)."""
    lado = max(a.shape[:2])
    g = int(round(lado * .032))
    a = np.pad(a, ((g + 2, g + 2), (g + 2, g + 2), (0, 0)))
    alfa = Image.fromarray(a[..., 3])
    # El dibujo mide más de mil pixeles: se engorda la silueta en chico y se regresa a su tamaño, que es lo mismo y no tarda
    chico = alfa.resize((max(1, alfa.width // 4), max(1, alfa.height // 4)), Image.BOX)
    gordo = chico.filter(ImageFilter.MaxFilter(2 * max(1, g // 4) + 1)).filter(ImageFilter.GaussianBlur(1)).resize(alfa.size, Image.BICUBIC)
    rgb = 255 * (a[..., :3] / 255.) ** .62
    t = a[..., 3:4] / 255.
    rgb = rgb * t + np.array((222, 226, 234)) * (1 - t)
    return np.dstack([rgb.round().astype(np.uint8), np.maximum(np.asarray(gordo), a[..., 3])])


def icono(ruta, lado):
    a = np.asarray(Image.open(ruta).convert('RGBA'))
    if ruta.endswith('icono_pila.png'):
        a = sin_marca(a)
    if os.path.basename(ruta)[:-4] in OSCUROS:
        a = con_borde(a)
    ys, xs = np.nonzero(a[..., 3] > 8)
    a = a[ys.min():ys.max() + 1, xs.min():xs.max() + 1]
    n = int(round(max(a.shape[:2]) / (1 - 2 * MARGEN)))                 # cuadrado con poco margen: en la interfaz se ven de 16 a 48 dp
    c = np.zeros((n, n, 4), np.uint8)
    y, x = (n - a.shape[0]) // 2, (n - a.shape[1]) // 2
    c[y:y + a.shape[0], x:x + a.shape[1]] = a
    # Pillow reduce RGBA premultiplicando: la orilla no toma el color del fondo transparente
    return Image.fromarray(c).resize((lado, lado), Image.LANCZOS)


def main():
    for d in (JUEGO, OBJETOS, VISTAS):
        os.makedirs(d, exist_ok=True)
    total, lista = 0, []
    for f in sorted(os.listdir(FUENTE)):
        if not f.endswith('.png'):
            continue
        n = f[:-4]
        ruta = os.path.join(JUEGO, n + '.webp')
        icono(os.path.join(FUENTE, f), LADO).save(ruta, 'WEBP', quality=CALIDAD, method=6)
        total += os.path.getsize(ruta)
        lista.append((n, os.path.getsize(ruta)))
        if n in CAMBIOS:
            icono(os.path.join(FUENTE, f), 256).save(os.path.join(OBJETOS, CAMBIOS[n] + '.webp'), 'WEBP', quality=CALIDAD, method=6)
    json.dump(dict(lista), open(os.path.join(VISTAS, 'pesos.json'), 'w'), indent=1)
    print(len(lista), 'iconos', total, 'bytes')
    # Hoja a tamaño real de la interfaz sobre su fondo oscuro: 96, 48 y 30 pixeles
    s = Image.new('RGB', (13 * 190, 4 * 130), (30, 30, 36))
    d = ImageDraw.Draw(s)
    for i, (n, _) in enumerate(lista):
        im = Image.open(os.path.join(JUEGO, n + '.webp')).convert('RGBA')
        x, y = i % 13 * 190, i // 13 * 130
        for px, dx, dy in ((96, 4, 4), (48, 104, 4), (30, 104, 62)):
            q = im.resize((px, px), Image.LANCZOS)
            s.paste(q, (x + dx, y + dy), q)
        d.text((x + 4, y + 106), n[6:], fill=(230, 230, 230))
    s.save(os.path.join(VISTAS, 'iconos.png'))
    c = Image.new('RGB', (6 * 264, 264), (70, 72, 78))
    for i, v in enumerate(CAMBIOS.values()):
        for j, carpeta in enumerate((HOY, OBJETOS)):
            q = Image.open(os.path.join(carpeta, v + '.webp')).convert('RGBA')
            c.paste(q, ((i * 2 + j) * 264 + 4, 4), q)
    c.save(os.path.join(VISTAS, 'objetos_hoy_vs_gpt.png'))


if __name__ == '__main__':
    main()
