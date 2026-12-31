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
    ('', dict(rol='peaton', alto=1.76)),
    (r'mujer|profesora|taquera|tamalera|vendedora|barrendera|repartidora|paramedica|enfermera|secretaria|ejecutiva|senora|ama_casa|mama|cumbiera|luchadora|corredora|monja|artista', dict(alto=1.68)),
    (r'abuela', dict(alto=1.60)), (r'abuelo', dict(alto=1.68)), (r'^nin[oa]_', dict(alto=1.28, rol='nino')),
    (r'estudiante', dict(rol='estudiante')), (r'profesor', dict(rol='profesor')),
    (r'taquer|tamalera|vendedor|panadero|carnicero', dict(rol='vendedor')),
    (r'barrender|recolector|albanil|electricista|mecanico|plomero|taxista|chofer|repartidor|guardia|bombero', dict(rol='trabajador')),
    (r'policia', dict(rol='policia')), (r'paramedica|enfermera|doctor', dict(rol='medico')), (r'abuel|_mayor', dict(rol='mayor')),
    (r'oficinista|secretaria|ejecutiva', dict(rol='oficina')), (r'zombi', dict(rol='zombi')), (r'luchador', dict(rol='luchador')),
    (r'mariachi|organillero|danzante|cumbiera|sonidero|musico', dict(rol='artista')), (r'futbolista|basquetbolista|ciclista|corredora', dict(rol='deportista')),
    (r'falda|vestido|abrigo|bata|habito|sotana|^abuela|tamalera|chal$|^nina|bolsa_mandado|hiyab|^artista|danzante', dict(tela='falda')),
    (r'^taquer|carnicero|panadero', dict(tela='mandil')),
    (r'gorra|casco|policia|guardia|organillero', dict(visera=True)),
]
# Lo que la silueta no dice, en px de la hoja completa. caja = mochila o bulto: (x0, x1, y0, y1 en el perfil; x0, x1, y0, y1 en la espalda).
# mano = renglon de la punta de los dedos; manoS = (x0, x1) de la mano en el perfil; pecho = tope al frente del perfil (px desde el eje).
# melena = renglon hasta donde baja el pelo por detras (0 = hasta la nuca); espalda = no contar trenza o baston en el perfil (px de curva).
# limpio = el costado se toma del otro lado, donde no hay bolsa; ladoF = 1 usa el brazo derecho de la imagen.
# ala = (y0, y1) de la orilla del sombrero; visera = gorra o casco con visera; fondo = del puente de la nariz a la nuca, para no contar chongo ni coleta.
FICHAS = {
    'abuelo_sombrero_baston': dict(ala=(104, 219), espalda=12),
    'bombero_traje_amarillo': dict(ala=(94, 192)),
    'mariachi_traje_charro_negro': dict(ala=(55, 205)),
    'turista_camara_sombrero': dict(ala=(115, 252), manoS=(719, 775), pecho=86),
    'vendedor_elotes_sombrero_palma': dict(ala=(115, 235)),
    'danzante_penacho_plumas': dict(tela=None, penacho=(20, 172)),
    'ciclista_casco_licra': dict(visera=False),
    'estudiante_hombre_cabello_largo_audifonos': dict(manoS=(760, 811)),
    'sacerdote_sotana': dict(mano=659, manoS=(746, 796)),
    'estudiante_mujer_hiyab_mochila': dict(caja=[(646, 750, 271, 521, 1200, 1367, 303, 525)]),
    'estudiante_mujer_sudadera_guinda_mochila': dict(melena=262, caja=[(650, 743, 303, 507, 1197, 1361, 323, 518)]),
    'repartidor_casco_moto_mochila_cuadrada': dict(caja=[(631, 746, 266, 468, 1191, 1372, 290, 485)]),
    'repartidora_chamarra_reflejante': dict(melena=258, caja=[(664, 740, 276, 441, 1217, 1347, 294, 454)]),
    'estudiante_hombre_gorra_patineta_espalda': dict(caja=[(681, 710, 220, 611, 1220, 1337, 237, 611)]),
    'musico_callejero_guitarra_espalda': dict(caja=[(647, 689, 280, 518, 1167, 1351, 306, 537), (655, 690, 43, 285, 1232, 1262, 74, 310)]),
    'plomero_gorra_caja_herramientas': dict(espalda=34, caja=[(640, 697, 443, 541, 1207, 1362, 450, 543)]),
    'corredora_ropa_deportiva': dict(melena=250),
    'luchadora_mascara_morada_inventada': dict(melena=0, espalda=12),
    'oficinista_mujer_traje_sastre': dict(melena=224),
    'vendedora_flores_vestido_mandil': dict(brazo=36),
    'tamalera_rebozo_delantal': dict(brazo=52),
    'senora_bolsa_mandado': dict(melena=0, espalda=12, caja=[(640, 775, 470, 626, 1379, 1437, 460, 614, 'frente')], ladoF=1, limpio=True),
}


def ficha(n):
    f = {}
    for r, d in REGLAS:
        if re.search(r, n):
            f.update(d)
    f.update(FICHAS.get(n, {}))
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
        self.im = sangrar(q[..., :3], dentro)
        y = np.where(self.m.any(1))[0]
        self.y0, self.y1 = int(y[0]), int(y[-1]) + 1
        n = self.m.shape[0]
        self.l, self.r = np.zeros(n), np.zeros(n)
        self.l[y] = self.m[y].argmax(1)
        self.r[y] = self.m.shape[1] - self.m[y][:, ::-1].argmax(1)
        self.l[:self.y0], self.r[:self.y0] = self.l[self.y0], self.r[self.y0]
        self.l[self.y1:], self.r[self.y1:] = self.l[self.y1 - 1], self.r[self.y1 - 1]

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
        c = np.diff(np.r_[0, (q[..., 3] > 128).any(0).astype(int), 0])
        t = [(a, b) for a, b in zip(np.where(c == 1)[0], np.where(c == -1)[0]) if (q[:, a:b, 3] > 128).sum() > 3000]
        if len(t) != 3:
            raise ValueError(f'se esperaban 3 figuras y hay {len(t)}')
        self.F, self.S, self.B = [Vista(q, a, b) for a, b in t]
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
        z = F.im[int(yc - 40 * e):int(yc - 28 * e)]
        c = int(self.cF)
        piel = np.median(np.concatenate([z[:, c - int(24 * e):c - int(12 * e)], z[:, c + int(12 * e):c + int(24 * e)]], 1).reshape(-1, 3), 0)
        self.piel = piel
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
        # pelo bajo la barbilla
        ymel = o['melena'] if 'melena' in o else self.melena()
        self.ymel = ymel
        cuello = (self.cF - F.l)[int(yc + 6 * e)]
        self.cuello = cuello = float(np.clip(cuello, 24 * e, 34 * e))
        nuca = max(S.l[int(yc - 4 * e)], xf[int(yc + 12 * e)] - 66 * e) - cS if not o.get('nuca') else o['nuca'] * e
        self.nuca = nuca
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
                        yy, x = yb, sx * h
                        zz = at_ + (1 + sz) * min(60 * e, (ad - at_) * .5)
                    elif j == 4:                             # nuca
                        x, zz = sx * cuello * 1.02, nuca + (1 + sz) * 26 * e
                    else:
                        x = sx * min(max(self.hwF[int(yc - 38 * e):int(yc - 16 * e)].max(), cara), (R[2][2] - R[2][1]) / 2 * 1.04)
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
        yS = yB = d[..., 1]
        if 'ala' in o:                                       # el ala va aparte: donde el perfil y la espalda la traen pintada, el pelo de abajo
            f = np.arange(*o['ala'])
            lin = np.interp(d[..., 2], [S.l[f].min(), S.r[f].max()], [np.median(f[S.l[f] <= S.l[f].min() + 2]), np.median(f[S.r[f] >= S.r[f].max() - 2])])
            yS = np.where(yS > lin, np.maximum(yS, lin + 19 * e), yS)
            yB = np.where(yB > lin, np.maximum(yB, o['ala'][1] + 3), yB)
        an = grado(d[..., 4])
        f0, f1 = o.get('mezcla', (54, 68))
        kF, kB = 1 - paso(an, f0, f1), paso(an, 112, 134)
        # el pelo que cuelga junto a la cara solo se ve de frente: donde el perfil trae mejilla y el frente no, manda el frente
        def es_piel(p):
            L = brillo(p) / brillo(piel)
            return paso(L, .42, .58) * (1 - paso(np.abs(p / np.maximum(p.sum(-1, keepdims=True), 1) - piel / piel.sum()).sum(-1), .08, .13))
        f = slice(int(yc - 46 * e), int(yc - 18 * e))
        q = es_piel(muestra(S.im, d[..., 2], yS)) * (1 - es_piel(muestra(F.im, d[..., 0], d[..., 1])))
        if np.median(self.hwF[f]) > 1.22 * cara:            # melena junto a la cara: manda el frente, o el oido sale como oreja de duende
            kF = kF + q * (1 - paso(an, 70, 84)) * (1 - kF)
        else:                                                # pelo corto: el mechon oscuro junto a la quijada no se estira sobre el cachete
            kF = kF * (1 - q * paso(an, 42, 56) * paso(d[..., 1], self.ojos + .40 * (yc - self.ojos), self.ojos + .55 * (yc - self.ojos)))
        T = muestra(F.im, d[..., 0], d[..., 1]) * kF[..., None] + muestra(S.im, d[..., 2], yS) * (1 - kF - kB)[..., None] + muestra(B.im, d[..., 3], yB) * kB[..., None]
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
        hw = lambda y: np.interp(y, [ys[2], ys[3]], [R[2][2] * .46, cara * .97 * .46])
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
        """Medio ancho del pelo en ese renglon: la silueta mientras no salgan los hombros."""
        h = (self.B.r[y] - self.B.l[y]) / 2
        return float(min(h, xh * 1.12))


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
        self.tex['ala'] = T
        P8 = [(np.sin(a), np.cos(a)) for a in np.radians(np.arange(8) * 45 + 22.5)]
        alto = lambda x, z: yx * abs(x) + (yz[1] if z > 0 else yz[0]) * (1 - abs(x))
        p = [self.pt(x * W, alto(x, z), zm + z * zh) for x, z in P8]
        uv = [[.5 + x * .5, .5 + z * .5] for x, z in P8]
        for a, b, c in ((0, 1, 2), (0, 2, 3), (0, 3, 7), (3, 4, 7), (4, 5, 6), (4, 6, 7)):
            self.cara('ala', [p[a], p[b], p[c]], [uv[a], uv[b], uv[c]], 1, g=20)
            self.cara('ala', [p[c], p[b], p[a]], [uv[c], uv[b], uv[a]], 1, g=21, ao=[.55] * 3)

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
            k = t[ok].max() * .97
            P8.append((np.sin(a) * k, yb - np.cos(a) * k))
        zb = self.R[1][4] - 26 * e
        p = [self.pt(x, y, zb - max(0, yb - y) * .55 - abs(x) * .25) for x, y in P8]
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
            z0, z1 = s0 - S.x0 - self.cS, s1 - S.x0 - self.cS + 10 * e
            x0, x1 = self.cB - (b0 - B.x0), self.cB - (b1 - B.x0)                       # x0 = su derecha en la imagen = -x
            y0, y1 = (sy0 + by0) / 2, (sy1 + by1) / 2
            ch, h = cuatro((b1 - b0) * self.s * DENS), cuatro((y1 - y0) * self.s * DENS)
            cl = cuatro(max(8, (z1 - z0) * self.s * DENS))
            uu, vv = rejilla(ch, h)
            m = 3 * e
            a = muestra(B.im, b0 - B.x0 + m + uu[None] * (b1 - b0 - 2 * m), (by0 + m + vv * (by1 - by0 - 2 * m))[:, None])
            uu, _ = rejilla(cl, h)
            b = muestra(S.im, s0 - S.x0 + m + uu[None] * (s1 - s0 - 2 * m), (sy0 + m + vv * (sy1 - sy0 - 2 * m))[:, None])
            n = f'caja{k}'
            self.tex[n] = nitido(np.concatenate([junta(a), junta(b)], 1), 1, .3)
            f = ch / (ch + cl)
            ua, ub = [0, f - 1 / (ch + cl)], [f + .5 / (ch + cl), 1]
            r = 5 * e                                         # la cara de atras es un poco mas chica: cantos suaves
            at = [(x0 - r, y0 + r), (x1 + r, y0 + r), (x1 + r, y1 - r / 2), (x0 - r, y1 - r / 2)]
            ad = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
            A, D = [self.pt(x, y, z0) for x, y in at], [self.pt(x, y, z1) for x, y in ad]
            V = [0, 0, 1, 1]
            self.cara(n, [A[3], A[2], A[1], A[0]], [[ua[0], 1], [ua[1], 1], [ua[1], 0], [ua[0], 0]], 0, g=22)
            self.cara(n, [D[3], A[3], A[0], D[0]], [[ub[1], 1], [ub[0], 1], [ub[0], 0], [ub[1], 0]], 0, g=23)
            self.cara(n, [A[2], D[2], D[1], A[1]], [[ub[0], 1], [ub[1], 1], [ub[1], 0], [ub[0], 0]], 0, g=24)
            self.cara(n, [A[0], A[1], D[1], D[0]], [[ua[0], .02], [ua[1], .02], [ua[1], .07], [ua[0], .07]], 0, g=25)
            if mas:                                           # bulto que tambien se ve por delante
                self.cara(n, [D[2], D[3], D[0], D[1]], [[ua[0], 1], [ua[1], 1], [ua[1], 0], [ua[0], 0]], 0, g=26)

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
        ya, yb, R = yc + 5 * e, yhip, []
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
        x = np.minimum(hh * (1 - .4 * np.abs(t)), tor[i] - 7 * e * (1 - np.abs(t)))
        k = paso(t, -.12, .12)[..., None]
        l = -1 if self.o.get('limpio') else 1
        tela = muestra(F.im, self.cF - x * l, y) * k + muestra(B.im, self.cB + x * l, y) * (1 - k)
        arr = 1 - paso(y, ysh - 14 * e, ysh + 4 * e)         # arriba del hombro no hay brazo que tape
        q = np.maximum(paso(z + cS - self.bra1[i], 3 * e, 10 * e) * (t > 0), paso(self.bra0[i] - z - cS, 3 * e, 10 * e) * (t < 0) * (0 if 'caja' in self.o else 1))
        q = np.maximum(q, arr) * paso(1 - np.abs(t), .16, .5)
        T[:, cF * 3:(cF + cL) * 3] = tela * (1 - q[..., None]) + muestra(S.im, np.clip(z + cS, S.l[i] + 3 * e, S.r[i] - 3 * e), y) * q[..., None]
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
            m = np.where(np.abs(den - (self.cF if v is F else self.cB)) > 3, 2.5 * e, 0)      # la orilla de la silueta viene oscura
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
        ws = (paso(ang, 40, 66) * (1 - paso(ang, 114, 140)))[None, :] * paso(y, desde, desde + 14 * e)
        T = (f * (1 - k) + b * k) * (1 - ws[..., None]) + s * ws[..., None]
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
        uu, vv = rejilla(w, h)
        a = acumula(col)
        ang, sx, sz = [np.interp(uu, a, [q[k] for q in sec]) for k in range(3)]
        y = (ya + vv * (ys[-1] - ya))[:, None]
        t = np.clip((y - ya) / (ys[1] - ya), 0, 1)
        sx = sx * (1 - t) + np.interp(uu, a, [q[1] for q in abajo]) * t
        hh = np.interp(y, np.arange(len(self.tor)), self.tor) - 2.5 * e
        k = paso(grado(ang), 78, 102)[None, :, None] * (0 if mandil else 1)
        sx = np.abs(sx) if self.o.get('limpio') else sx
        T = muestra(F.im, self.cF + sx * hh, y) * (1 - k) + muestra(B.im, self.cB - sx * hh, y) * k
        if not mandil:
            i = np.clip(np.round(y).astype(int), 0, len(S.l) - 1)
            sS = muestra(S.im, (S.l[i] + S.r[i]) / 2 + sz * ((S.r[i] - S.l[i]) / 2 - 3 * e), y)
            g, desde = grado(ang), max(self.yh + 26 * e, self.yhS + 10 * e)
            ws = (paso(g, 44, 62) * (1 - paso(g, 118, 136)))[None, :] * paso(y, desde, desde + 14 * e)
            T = T * (1 - ws[..., None]) + sS * ws[..., None]
        self.tex['fal'] = nitido(junta(T), 1, .3)
        us = [float(q) for q in a]
        self.tubo('fal', us, A, g=8)
        if mandil:
            self.tubo('fal', us, A, reves=True, ao=.5, g=9)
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
            A.append(([self.pt(cx + sx * h, y + sz * q, zm + sz * zh) for _, sx, sz in SEC_CUERPO], [y + sz * q for _, _, sz in SEC_CUERPO], j // 2))
            ejes.append((cx, y, zm))
        ya = ysh - 2 * e
        T0 = self.tor[int(ysh)] + .30 * an[int(ysh + 24 * e)]
        punta = self.pt(self.tor[int(ysh)] - 3 * e, ysh - 1 * e, ejes[0][2])       # nace en la orilla del torso: el hombro no se despega
        w, h = sum(COL_BRAZO), cuatro((yw - ya) * self.s * DENS)
        uu, vv = rejilla(w, h)
        a = acumula(COL_BRAZO)
        ang, sx, sz = [np.interp(uu, a, [q[k] for q in SEC_CUERPO]) for k in range(3)]
        y = (ya + vv * (yw - ya))[:, None]
        i = np.clip(np.round(y).astype(int), 0, len(an) - 1)

        def lee(v, orilla, s):                                # s = hacia donde queda el cuerpo
            f = orilla[i] + s * 3 * e
            d = f + s * (an[i] - 5.5 * e)
            return muestra(v.im, (f + d) / 2 + sx * (f - d) / 2, y)
        k = paso(grado(ang), 72, 108)[None, :, None]
        T = lee(F, fF, 1 if lado < 0 else -1) * (1 - k) + lee(B, fB, -1 if lado < 0 else 1) * k
        z0, z1 = self.bra0[i] + 2.5 * e, self.bra1[i] - 2.5 * e
        s = muestra(S.im, (z0 + z1) / 2 + sz * (z1 - z0) / 2, y)
        ws = (paso(ang, 34, 62) * (1 - paso(ang, 118, 146)))[None, :] * (1 - paso(np.abs(sz), .35, .6)[None] * paso(np.abs(s - T).sum(-1), 70, 120))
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
        z0, z1 = self.bra0[i] + 3 * e, self.bra1[i] - 3 * e
        a_ = junta(muestra(S.im, z0 + uu[None] * (z1 - z0), y))
        uu, _ = rejilla(w2, hm)
        f = fF[i] - lado * 3 * e
        d = f - lado * (an[i] - 7 * e)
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


def principal():
    arg = lambda n: sys.argv[sys.argv.index(n) + 1].split(',') if n in sys.argv else None
    solo = arg('--solo')
    os.makedirs(os.path.join(SALIDA, 'gente'), exist_ok=True)
    piezas, gente, fuera = [], {}, []
    for ruta in hojas(solo):
        n = os.path.basename(ruta)[6:-4]
        o = ficha(n)
        if o.get('fuera'):
            fuera.append((n, o['fuera']))
            continue
        try:
            c = Cuerpo(ruta)
            gente[n] = c.armar()
            if '--marcas' in sys.argv:
                marcas(c, ruta)
        except (OSError, ValueError) as x:                    # hoja a medio escribir o distinta: se salta y se avisa
            fuera.append((n, str(x)))
            continue
        piezas += [((n, k), np.clip(im, 0, 255)) for k, im in c.tex.items()]
        print(n, 'falda ' + str(c.yb) if c.o.get('tela') else '', 'visera' if c.vis else '', 'pelo largo' if c.ymel else '', f'ahorro {c.ahorro}' if c.ahorro else '')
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
        json.dump(dict(lado=LADO, gente=gente), f)
    print(f'{len(gente)} personas, hoja ocupada al {ocupado.mean() * 100:.0f} %')
    for n, x in fuera:
        print('FUERA', n, x)


if __name__ == '__main__':
    principal()
