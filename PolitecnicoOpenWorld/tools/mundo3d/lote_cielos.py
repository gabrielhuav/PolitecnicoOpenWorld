# Lote T11: cielos de GPT listos para el mundo 3D. No toca los originales ni nada de assets/: deja todo en salida/lotes/T11_cielos/.
# Uso: python -B lote_cielos.py            -> juego/ (texturas + cielos.json) y vistas/ (hojas para revisar)
# Cada cielo queda de 1024x512 (potencia de 2: GLES2 no repite otras medidas). En el juego una imagen cubre medio horizonte (180 grados)
# y VUELTAS = 2 repeticiones cierran el círculo; v va de 0 a ALTO grados de elevación. Encima va la franja de cerros y ciudad.
import json
import math
import os
import numpy as np
from PIL import Image, ImageDraw
import atlas_cielo as ac

AQUI = os.path.dirname(os.path.abspath(__file__))
FUENTE = os.path.join(AQUI, 'fuentes_gpt', '02', 'T11')
SALIDA = os.path.join(AQUI, 'salida', 'lotes', 'T11_cielos')
CIELO_HOY = os.path.join(AQUI, '..', '..', 'app', 'src', 'main', 'assets', 'WORLD3D', 'cielo.webp')
JUEGO, VISTAS = os.path.join(SALIDA, 'juego'), os.path.join(SALIDA, 'vistas')
ANCHO, ALTO_PX, VUELTAS, ALTO = 1024, 512, 2, 1.20               # ALTO en radianes
LADO, ESCALON, RAMPA, MEDIANA = 40, 12, 240, 90                  # costura: columnas que se miden, medio ancho del escalón, columnas donde se reparte, renglones de la mediana
CALIDAD = 92                                                     # pesan tan poco que se paga un poco más para no ver bandas en los degradados
# archivo: (nombre corto, parte de abajo que se recorta: ahí GPT pintó cerros o edificios que ya pone la franja)
CIELOS = {
    'cielo_amanecer_neblina': ('amanecer', 0), 'cielo_manana_despejada': ('manana', 0), 'cielo_mediodia_nubes_altas': ('mediodia', 0),
    'cielo_dia_popocatepetl_iztaccihuatl_al_fondo': ('dia_claro', 130), 'cielo_tarde_esmog': ('esmog', 0), 'cielo_tarde_dorada': ('tarde', 0),
    'cielo_atardecer_rosa_naranja': ('atardecer', 0), 'cielo_perfil_lejano_ciudad_noche': ('anochecer', 48),
    'cielo_noche_urbana_resplandor': ('noche_ciudad', 0), 'cielo_noche_luna': ('noche_luna', 0),
    'cielo_nublado_temporada_lluvias': ('nublado', 0), 'cielo_tormenta': ('tormenta', 0),
}
TONO = {'manana', 'mediodia', 'tarde', 'noche_ciudad'}            # los que traen escalón de tono en la orilla; los otros 8 se unen bien tal cual


def lee(n):
    return np.asarray(Image.open(os.path.join(FUENTE, n + '.png')).convert('RGB'), np.float32)


def alisa(v, r):
    """Promedio móvil vertical."""
    p = np.pad(v, ((r, r), (0, 0)), 'edge')
    c = np.cumsum(np.vstack([np.zeros((1, 3)), p]), 0)
    return (c[2 * r + 1:] - c[:-2 * r - 1]) / (2 * r + 1)


def escalon(a):
    """Salto de tono a los dos lados de la vuelta, por renglón (sin el detalle fino)."""
    return alisa(a[:, :14].mean(1) - a[:, -14:].mean(1), 14)


def paso(x, m):
    """Escalón suave de 0 a 1 entre -m y m."""
    t = np.clip((x + m) / (2 * m), 0, 1)
    return t * t * (3 - 2 * t)


def empareja(a, tono):
    """La última columna de GPT repite la primera: sobra una. El dibujo ya sigue de un lado al otro, así que NO se recorta ni se funde
    (fundir un extremo con otro borraba las nubes de la unión y dejaba un corte vertical). Lo único que falla en algunos cielos es un
    escalón de tono en la orilla: se mide por renglón, se queda la mediana (las nubes no cuentan) y se reparte en RAMPA columnas por lado."""
    a = a[:, :-1].copy()
    if not tono:
        return a
    x = np.arange(-LADO, LADO) + .5
    base = np.stack([np.ones_like(x), x / LADO, paso(x, ESCALON) - .5], 1)      # nivel, pendiente propia del dibujo y escalón
    e = np.einsum('x,yxc->yc', np.linalg.pinv(base)[2], np.concatenate([a[:, -LADO:], a[:, :LADO]], 1))
    p = np.pad(e, ((MEDIANA, MEDIANA), (0, 0)), 'reflect')
    e = alisa(np.stack([np.median(p[y:y + 2 * MEDIANA + 1], 0) for y in range(len(e))]), 40)
    x = np.arange(-RAMPA, RAMPA) + .5
    d = e[:, None] * (paso(x, ESCALON) - paso(x, RAMPA))[None, :, None]
    a[:, -RAMPA:] -= d[:, :RAMPA]
    a[:, :RAMPA] -= d[:, RAMPA:]
    return np.clip(a, 0, 255)


def reduce_vuelta(a):
    """Reduce tomando en cuenta que la imagen da la vuelta: con el borde cortado saldría una raya."""
    m = 96
    p = np.concatenate([a[:, -m:], a, a[:, :m]], 1)
    f = ANCHO / a.shape[1]
    im = Image.fromarray(np.round(p).astype(np.uint8))
    return im.resize((ANCHO, ALTO_PX), Image.LANCZOS, box=(m, 0, m + a.shape[1], a.shape[0])) if f else im


def mide(a):
    """Diferencia de la columna 0 con la última, contra la que hay entre columnas vecinas."""
    a = a.astype(np.float32)
    return float(np.abs(a[:, 0] - a[:, -1]).mean()), float(np.percentile(np.abs(np.diff(a, axis=1)).mean((0, 2)), 99)), float(np.abs(escalon(a)).mean())


def junta(original, final, m=150):
    """La unión al centro (último tramo + primero), antes y después, con el mismo contraste exagerado: se quita casi toda la media de cada renglón."""
    q = [np.concatenate([a[:, -m:], a[:, :m]], 1).astype(np.float32) for a in (original, final)]
    q = [a - a.mean(1, keepdims=True) * .8 for a in q]
    lo, hi = np.percentile(q[0], (1, 99))
    return Image.fromarray(np.clip((np.concatenate([q[0], np.full((ALTO_PX, 6, 3), hi), q[1]], 1) - lo) / (hi - lo) * 255, 0, 255).astype(np.uint8))


def cielos():
    filas, juntas = [], []
    for n, (corto, corta) in CIELOS.items():
        a = lee(n)
        antes = mide(a[:, :-1])
        a = a[:a.shape[0] - corta]
        original = np.asarray(reduce_vuelta(a[:, :-1]))
        a = empareja(a, corto in TONO)
        ruta = os.path.join(JUEGO, f'cielo_{corto}.webp')
        reduce_vuelta(a).save(ruta, 'WEBP', quality=CALIDAD, method=6)
        b = np.asarray(Image.open(ruta).convert('RGB'))
        des = mide(b)
        juntas.append((f'{corto}: original | juego', junta(original, b)))
        r = lambda q: [round(float(x) / 255, 3) for x in np.median(q.reshape(-1, 3), 0)]
        filas.append(dict(origen=n + '.png', archivo=os.path.basename(ruta), bytes=os.path.getsize(ruta), horizonte=r(b[-28:]), medio=r(b[230:280]), cenit=r(b[:28]),
                          escalon_original=round(antes[2], 2), escalon=round(des[2], 2), costura=round(des[0], 2), vecinas_p99=round(des[1], 2)))
        print(filas[-1])
    hoja('costura_contraste.jpg', juntas, 3)
    return filas


# ── Franja del horizonte ─────────────────────────────────────────────────────
def franja():
    """cielo.webp sin las nubes pintadas ni la fumarola: ahora las nubes las pone el cielo de GPT. Cerros, volcanes y ciudad quedan iguales.
    (Se probó cambiar los volcanes por los de GPT: a 2.8 pixeles por grado salían borrosos y con filo oscuro; los pintados se leen mejor.)"""
    nubes = ac.nubes
    try:
        ac.nubes = lambda *_: (np.ones((ac.H, ac.WP), np.float32), np.zeros((ac.H, ac.WP), np.float32))
        c = ac.pinta_cielo()
    finally:
        ac.nubes = nubes
    ruta = os.path.join(JUEGO, 'franja_sin_nubes.webp')
    Image.fromarray(c).save(ruta, 'WEBP', lossless=True, exact=True, quality=100, method=6)
    assert np.array_equal(np.asarray(Image.open(ruta).convert('RGBA')), c)
    hoy = np.asarray(Image.open(CIELO_HOY).convert('RGBA'))
    solido = np.isin(hoy[..., 3], (255, 191))
    assert np.array_equal(hoy[solido], c[solido]) and not c[~solido][:, 3].any(), 'la franja cambió algo más que las nubes'
    return c, os.path.getsize(ruta)


# ── Cuándo sale cada cielo ───────────────────────────────────────────────────
# Despejado: (hora, cielo). Entre dos horas seguidas se mezcla el uno con el otro. Con dos nombres, el día par usa el primero y el non el segundo.
HORAS = [(0, 'noche_luna', 'noche_ciudad'), (4.8, 'noche_luna', 'noche_ciudad'), (6.2, 'amanecer', 'amanecer'), (7.2, 'amanecer', 'amanecer'), (8.4, 'manana', 'manana'),
         (10, 'manana', 'manana'), (11.5, 'mediodia', 'dia_claro'), (15, 'mediodia', 'dia_claro'), (16.3, 'tarde', 'esmog'), (17.4, 'tarde', 'esmog'),
         (18.2, 'atardecer', 'atardecer'), (18.9, 'atardecer', 'atardecer'), (19.8, 'anochecer', 'anochecer'), (21.5, 'anochecer', 'anochecer'), (23, 'noche_luna', 'noche_ciudad')]
# Clima de supervivencia (WeatherRules, bloques de 6 h). La noche oscurece la misma imagen con el tinte.
CLIMA = {'RAIN': {'0-12': 'nublado', '12-24': 'tormenta'}, 'FOG': {'0-10': 'amanecer', '10-24': 'esmog'}}


# ── Comprobación: la vista que tendría el jugador ────────────────────────────
CLAVES = [  # Ambiente3d.CLAVES: hora, cenit, horizonte, luz, noche
    (0, .035, .045, .13, .16, .14, .28, .34, .36, .55, 1), (5, .07, .08, .21, .33, .24, .36, .42, .42, .58, 1), (6.3, .30, .34, .56, .93, .63, .50, .82, .70, .70, .45),
    (7.6, .36, .55, .82, .84, .82, .76, 1.00, .93, .84, 0), (12, .30, .55, .86, .76, .84, .88, 1.10, 1.07, 1.00, 0), (16.5, .33, .53, .82, .86, .82, .74, 1.10, 1.00, .86, 0),
    (18, .36, .33, .64, .97, .62, .42, 1.02, .78, .66, .25), (19, .24, .17, .43, .80, .40, .44, .70, .52, .66, .8), (20.2, .09, .08, .25, .34, .22, .40, .42, .38, .60, 1), (22, .04, .05, .15, .18, .15, .30, .35, .36, .56, 1)]


def ambiente(h):
    i = max(k for k in range(len(CLAVES)) if CLAVES[k][0] <= h)
    a, b = CLAVES[i], CLAVES[(i + 1) % len(CLAVES)]
    fin = b[0] + 24 if b[0] <= a[0] else b[0]
    return np.array(a[1:]) + (np.array(b[1:]) - np.array(a[1:])) * (h - a[0]) / (fin - a[0])


def opacidad(e):
    """Cuánto tapa el cielo de GPT al degradado de la hora: en el horizonte deja ver el color de la niebla del juego; arriba se pierde en el cenit."""
    return np.interp(e, [-.02, .05, .30, .80, ALTO], [0, .45, 1, 1, 0])


def vista(tex, fr, h, rumbo=124, incl=.20, fov=.9, w=640, hh=400, tinte=1.0, gris=0.0):
    am = ambiente(h)
    cen, hor, luz, noche = am[0:3], am[3:6], am[6:9], am[9]
    if gris:
        g = lambda c: c * (1 - gris) + c.mean() * np.array([.93, 1, 1.08]) * gris * .85
        cen, hor, luz = g(cen), g(hor), g(luz)
    f = 1 / math.tan(fov / 2)
    px, py = np.meshgrid((np.arange(w) + .5) / w * 2 - 1, 1 - (np.arange(hh) + .5) / hh * 2)
    dx, dy, dz = px * w / hh / f, py / f, np.ones_like(px)
    y, z = dy * math.cos(incl) + dz * math.sin(incl), dz * math.cos(incl) - dy * math.sin(incl)
    az = np.arctan2(dx, z) + math.radians(rumbo)
    e = np.arctan2(y, np.hypot(dx, z))
    k = np.clip(np.sin(np.maximum(e, 0)), 0, 1)[..., None] ** .55
    c = hor + (cen - hor) * k
    if tex is not None:
        u = (az / (2 * math.pi) * VUELTAS) % 1 * ANCHO - .5
        v = np.clip((1 - e / ALTO) * ALTO_PX - .5, 0, ALTO_PX - 1.01)
        x0, y0 = np.floor(u).astype(int), np.floor(v).astype(int)
        fx, fy = (u - x0)[..., None], (v - y0)[..., None]
        t = tex.astype(np.float32) / 255 * tinte
        m = lambda yy, xx: t[yy, xx % ANCHO]
        s = (m(y0, x0) * (1 - fx) + m(y0, x0 + 1) * fx) * (1 - fy) + (m(y0 + 1, x0) * (1 - fx) + m(y0 + 1, x0 + 1) * fx) * fy
        o = opacidad(e)[..., None]
        c = c * (1 - o) + s * o
    lejos = hor * .55 + luz * .36
    u = ((az / (2 * math.pi)) % 1 * 1024).astype(int) % 1024
    v = ((.46 - e) / .505 * 256).astype(int)
    d = (v >= 0) & (v < 256)
    q = fr[np.clip(v, 0, 255), u].astype(np.float32) / 255
    vent = ((q[..., 3] >= .70) & (q[..., 3] <= .80)) * noche
    col = q[..., :3] * lejos * (1 - vent[..., None]) + np.array([1, .8, .42]) * vent[..., None]
    al = (np.maximum(q[..., 3], vent) * d)[..., None]
    c = c * (1 - al) + col * al
    c = np.where((e < -.045)[..., None], hor * .8, c)
    return Image.fromarray((np.clip(c, 0, 1) * 255).round().astype(np.uint8))


def hoja(nombre, piezas, cols):
    w, h = piezas[0][1].size
    s = Image.new('RGB', (cols * (w + 6), -(-len(piezas) // cols) * (h + 22)), (24, 24, 28))
    d = ImageDraw.Draw(s)
    for i, (t, im) in enumerate(piezas):
        x, y = i % cols * (w + 6), i // cols * (h + 22)
        s.paste(im, (x, y))
        d.text((x + 4, y + h + 4), t, fill=(235, 235, 235))
    s.save(os.path.join(VISTAS, nombre), quality=88)


def main():
    os.makedirs(JUEGO, exist_ok=True)
    os.makedirs(VISTAS, exist_ok=True)
    filas = cielos()
    nueva, peso = franja()
    tex = {c: np.asarray(Image.open(os.path.join(JUEGO, f'cielo_{c}.webp')).convert('RGB')) for c, _ in CIELOS.values()}
    json.dump(dict(medida=[ANCHO, ALTO_PX], vueltas=VUELTAS, alto_rad=ALTO, opacidad=[[-.02, 0], [.05, .45], [.30, 1], [.80, 1], [ALTO, 0]], horas=HORAS, clima=CLIMA, cielos=filas),
              open(os.path.join(JUEGO, 'cielos.json'), 'w', encoding='utf8'), ensure_ascii=False, indent=1)
    hoy = np.asarray(Image.open(CIELO_HOY).convert('RGBA'))
    casos = [(6.5, 'amanecer'), (9, 'manana'), (13, 'mediodia'), (13, 'dia_claro'), (16.8, 'tarde'), (16.8, 'esmog'), (18.5, 'atardecer'), (20, 'anochecer'), (1, 'noche_luna'), (1, 'noche_ciudad')]
    p = []
    for h, c in casos:
        p += [(f'{h:g} h HOY', vista(None, hoy, h)), (f'{h:g} h {c}', vista(tex[c], nueva, h))]
    p += [('9 h lluvia: nublado', vista(tex['nublado'], nueva, 9, tinte=.95, gris=.8)), ('15 h lluvia: tormenta', vista(tex['tormenta'], nueva, 15, tinte=1.0, gris=.85)),
          ('1 h lluvia: nublado x0.22', vista(tex['nublado'], nueva, 1, tinte=.22, gris=.5)), ('21 h lluvia: tormenta x0.35', vista(tex['tormenta'], nueva, 21, tinte=.35, gris=.5))]
    hoja('antes_despues.jpg', p, 4)
    # La costura cae en los rumbos 0 y 180: se ve de frente a 180.
    hoja('costura_180.jpg', [(c, vista(t, nueva, 13, rumbo=180, incl=.45)) for c, t in tex.items()], 4)
    print('total', sum(f['bytes'] for f in filas), '+ franja', peso)


if __name__ == '__main__':
    main()
