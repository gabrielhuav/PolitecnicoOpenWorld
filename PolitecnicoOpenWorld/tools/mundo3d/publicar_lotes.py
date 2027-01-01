# Pone en el juego los cielos (T11) y los rótulos (T05) que dejaron listos lote_cielos.py, lote_letreros.py y kit_letreros.mjs.
# Uso: python -B publicar_lotes.py      escribe en assets/WORLD3D/ (cielos/, letreros.webp, letreros.p3d) y celdas_letreros.json aquí mismo.
# cielo.webp no se toca: es el cielo de respaldo.
import json
import os
import shutil
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
LOTES = os.path.join(AQUI, 'salida', 'lotes')
MUNDO = os.path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D')
CALIDAD = 85


def sin_hueco(im):
    """La hoja sin transparencia: así el teléfono la guarda en 16 bits por pixel, la mitad de memoria. La lámina ya la recorta su modelo;
    lo vacío toma el color de la orilla más cercana para que los mipmaps no manchen el canto. Celda por celda: ninguna pinta a su vecina."""
    a = np.asarray(im.convert('RGBA')).astype(np.float32).copy()
    lado = im.width // 16
    for y in range(0, im.height, lado):
        for x in range(0, im.width, lado):
            c = a[y:y + lado, x:x + lado]
            lleno = c[..., 3] >= 250
            if lleno.all() or not lleno.any():
                if not lleno.any():
                    c[...] = (238, 238, 238, 255)
                continue
            while not lleno.all():
                suma, n = np.zeros(c.shape[:2] + (3,), np.float32), np.zeros(c.shape[:2], np.float32)
                for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0)):
                    m, q = np.roll(lleno, (dy, dx), (0, 1)), np.roll(c[..., :3], (dy, dx), (0, 1))
                    suma += q * m[..., None]
                    n += m
                nuevo = ~lleno & (n > 0)
                c[nuevo, :3] = suma[nuevo] / n[nuevo][:, None]
                lleno |= nuevo
    return Image.fromarray(np.round(a[..., :3]).astype(np.uint8))


def main():
    cielos = os.path.join(MUNDO, 'cielos')
    os.makedirs(cielos, exist_ok=True)
    juego = os.path.join(LOTES, 'T11_cielos', 'juego')
    for n in sorted(os.listdir(juego)):
        if n.endswith('.webp'):
            shutil.copyfile(os.path.join(juego, n), os.path.join(cielos, 'franja.webp' if n.startswith('franja') else n))
    sin_hueco(Image.open(os.path.join(LOTES, 'T05', 'letreros_media.webp'))).save(os.path.join(MUNDO, 'letreros.webp'), 'WEBP', quality=CALIDAD, method=6)
    shutil.copyfile(os.path.join(LOTES, 'T05', 'letreros.p3d'), os.path.join(MUNDO, 'letreros.p3d'))
    celdas = json.load(open(os.path.join(LOTES, 'T05', 'celdas_letreros.json'), encoding='utf8'))
    with open(os.path.join(AQUI, 'celdas_letreros.json'), 'w', encoding='utf8', newline='\n') as f:
        filas = ',\n'.join('    ' + json.dumps(h, ensure_ascii=False) for h in celdas['letreros'])
        f.write('{\n  "nota": ' + json.dumps(celdas['nota_letreros'], ensure_ascii=False) + ',\n  "letreros": [\n' + filas + '\n  ]\n}\n')
    total = 0
    for base, _, l in os.walk(MUNDO):
        for n in l:
            if 'cielos' in base or n.startswith('letreros'):
                t = os.path.getsize(os.path.join(base, n))
                total += t
                print(f'{t:8d} {n}')
    print('suma', total)


if __name__ == '__main__':
    main()
