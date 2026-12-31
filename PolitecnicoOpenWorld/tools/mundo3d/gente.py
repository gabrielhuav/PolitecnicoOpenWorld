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
]
# Lo que la silueta no dice. caja = (nombre, x0, x1, y0, y1 en la hoja sobre la espalda; frente, fondo en px desde el eje del perfil).
# cola = pelo suelto por detras (y0, y1, medio ancho px); ala = sombrero de ala; visera = gorra o casco con visera.
FICHAS = {}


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
        self.yc = yc
        self.e = e = (y1 - yc) / 737                       # tamaño de la figura respecto a una hoja tipica
        # hombro: la esquina de la silueta
        esq = lambda d: max(range(int(yc + 8 * e), int(yc + 80 * e)), key=lambda y: d[y] - (y - yc) * .9)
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
        pierna = (F.r - F.l + B.r - B.l) / 4                # debajo de la mano ya no hay brazo
        k = np.clip((yy - (self.yh - 20 * e)) / (30 * e), 0, 1)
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
        y0, y1 = int(self.yh - 50 * e), int(self.yh - 22 * e)
        z = np.concatenate([F.im[y, int(F.l[y] + 9 * e):int(F.l[y] + 26 * e)] for y in range(y0, y1)])
        ref = np.median(z, 0)
        D = np.abs(S.im[y0:y1] / np.maximum(S.im[y0:y1].sum(-1, keepdims=True), 1) - ref / ref.sum()).sum(-1)
        L = brillo(S.im[y0:y1]) / brillo(ref)
        ok = (D < .11) & (L > .5) & (L < 1.7) & S.m[y0:y1]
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
        self.tex, self.pz = {}, []

    def tubo(self, parche, us, anillos, **o):
        self.pz.append(dict(t='tubo', parche=parche, us=us, anillos=anillos, **o))

    def cara(self, parche, p, uv, w, **o):
        """Poligono de 3 o 4 puntos en orden antihorario visto de afuera."""
        self.pz.append(dict(t='cara', parche=parche, p=p, uv=uv, w=w, **o))

    # ── Cabeza ───────────────────────────────────────────────────────────────
    def cabeza(self):
        F, S, B, e, o = self.F, self.S, self.B, self.e, self.o
        y0, yc, cS = F.y0, self.yc, self.cS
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
        for j, y in enumerate(ys):
            iz, de, at, ad = F.l[y] - self.cF, F.r[y] - self.cF, S.l[y] - cS, xf[y] - cS
            if y < yn - 4:
                ad = min(ad, tope - cS + (0 if j else -6 * e))
            if j == 2:
                ad += 1
            R.append([y, iz, de, at, ad])
        lim = (R[2][2] - R[2][1]) / 2 * 1.12
        for j in (0, 1):                                     # ala de sombrero o visera: no ensancha la cabeza
            if 'ala' in o or 'visera' in o:
                R[j][1], R[j][2] = max(R[j][1], -lim), min(R[j][2], lim)
        if fondo:
            for j, r in enumerate(R):
                if j < 4:
                    r[3] = max(r[3], xf[yn] - cS - fondo * e * (.80 if j == 0 else 1))
        # pelo bajo la barbilla
        ymel = o.get('melena') or self.melena()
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
        an = grado(d[..., 4])
        f0, f1 = o.get('mezcla', (54, 68))
        kF, kB = 1 - paso(an, f0, f1), paso(an, 112, 134)
        T = muestra(F.im, d[..., 0], d[..., 1]) * kF[..., None] + muestra(S.im, d[..., 2], d[..., 1]) * (1 - kF - kB)[..., None] + muestra(B.im, d[..., 3], d[..., 1]) * kB[..., None]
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
        for k in range(8):
            q = [PV[0][k], PV[0][k + 1], c0]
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
        for k in range(8):
            self.cara('cabeza', [N, q[k + 1], q[k]], [[.5, .99], [float(u[k + 1]), 1], [float(u[k]), 1]], 1, g=1, ao=[.45, .88, .88])
        self.ys, self.R = ys, R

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


    # ── Torso ────────────────────────────────────────────────────────────────
    def fondoTorso(self, y):
        """(atras, adelante) del torso en el perfil, sin mochila, coleta ni pelo largo."""
        S, e, cS = self.S, self.e, self.cS
        at, ad = S.l[int(y)] - cS, S.r[int(y)] - cS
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
        if sale.max() > 7 * e:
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
        x = np.minimum(hh * (1 - .4 * np.abs(t)), tor[i] - 2 * e)
        k = paso(t, -.12, .12)[..., None]
        tela = muestra(F.im, self.cF - x, y) * k + muestra(B.im, self.cB + x, y) * (1 - k)
        arr = 1 - paso(y, ysh - 14 * e, ysh + 4 * e)         # arriba del hombro no hay brazo que tape
        q = np.maximum(paso(z + cS - self.bra1[i], 3 * e, 10 * e) * (t > 0), paso(self.bra0[i] - z - cS, 3 * e, 10 * e) * (t < 0) * (0 if 'caja' in self.o else 1))
        q = np.maximum(q, arr) * paso(1 - np.abs(t), .02, .22)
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
        fue = c + lado * np.minimum(self.tor[i], np.where(i > self.yh, np.abs((v.l if lado < 0 else v.r)[i] - c), 1e9))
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
        cor = 24 * e                                         # la rodilla se dobla sobre un anillo inclinado
        rod, kx, kz = self.anilloPierna(yk, incl=cor)
        tob, tx, tz = self.anilloPierna(yan)
        self.jr, self.jt = (kx, yk, kz), (tx, yan, tz)
        at, ad = self.fondoTorso(yhip)
        zm, zh, hc = (at + ad) / 2, (ad - at) / 2, self.hcad
        filas = []                                           # (puntos, renglon de cada punto, hueso relativo: None = cadera)
        if tela != 'falda':
            xs, yy = [0, 0, .6 * hc, hc, .6 * hc, 0, 0], [ycr] + [yhip] * 5 + [ycr]
            filas.append(([self.pt(x, y, zm + q[2] * zh) for x, y, q in zip(xs, yy, SEC_CUERPO)], yy, None))
        elif self.yb < yk - 30 * e:
            y = int(self.yb - 34 * e)
            p, _, _ = self.anilloFalso(y)
            filas.append((p, [y] * 7, 0))
        if tela != 'falda' or self.yb < yk - 30 * e:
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
            den, fue = (den + lado * m)[:, None], (fue - lado * 2.5 * e)[:, None]
            return muestra(v.im, (den + fue) / 2 + x * (fue - den) / 2, y)
        f, b = lee(F, -1), lee(B, 1)
        desde = self.yh + 16 * e
        if tela == 'mandil':                                  # lo que tapa el mandil se llena con la vista de espalda
            q = paso(y, self.yb + 2 * e, self.yb + 6 * e)[..., None]
            f = f * q + b * (1 - q)
            desde = self.yb + 6 * e
        elif tela == 'falda':
            desde = self.yb + 4 * e
            q = paso(y, self.yb + 2 * e, self.yb + 8 * e)[..., None]             # bajo la falda: el primer renglon que se ve
            abajo = np.full_like(y, self.yb + 9 * e)
            f, b = [g * q + muestra(v.im, self.centroPierna(v, l, int(self.yb + 9 * e), x), abajo) * (1 - q) for g, v, l in ((f, F, -1), (b, B, 1))]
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
        p, cx, zm = self.anilloPierna(int(self.yb + 10 * self.e))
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
        mx, mz = (tx1 - tx0) * .05, (tz1 - tz0) * .04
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
        T = muestra(F.im, self.cF + sx * hh, y) * (1 - k) + muestra(B.im, self.cB - sx * hh, y) * k
        if not mandil:
            i = np.clip(np.round(y).astype(int), 0, len(S.l) - 1)
            sS = muestra(S.im, (S.l[i] + S.r[i]) / 2 + sz * ((S.r[i] - S.l[i]) / 2 - 3 * e), y)
            g = grado(ang)
            ws = (paso(g, 44, 62) * (1 - paso(g, 118, 136)))[None, :] * paso(y, self.yh + 16 * e, self.yh + 30 * e)
            T = T * (1 - ws[..., None]) + sS * ws[..., None]
        self.tex['fal'] = nitido(junta(T), 1, .3)
        us = [float(q) for q in a]
        self.tubo('fal', us, A, g=8)
        if mandil:
            self.tubo('fal', us, A, reves=True, ao=.5, g=9)
        else:                                                # por dentro, oscuro, por si se ve desde los pies
            D = A[-1]
            C = [0, round(float(self.Y(ys[-1] - 26 * e)), 4), (D['p'][1][2] + D['p'][4][2]) / 2]
            for i in range(6):
                self.cara('fal', [C, D['p'][i + 1], D['p'][i]], [[.5, .9], [us[i + 1], 1], [us[i], 1]], [0, D['w'][i + 1], D['w'][i]], g=9, ao=[.35] * 3)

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
            if j == 0:
                y_ = y
            zm, zh = (z0 + z1) / 2, (z1 - z0) / 2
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
        ws = (paso(ang, 34, 62) * (1 - paso(ang, 118, 146)))[None, :, None]
        T = T * (1 - ws) + s * ws
        self.tex['brazo'] = nitido(junta(T), 1, .3)
        us = [float(q) for q in a]
        V = lambda r: float(np.clip((r - ya) / (yw - ya), 0, 1))
        for esp in (False, True):
            m = (lambda p: [-p[0], p[1], p[2]]) if esp else (lambda p: p)
            h, g = (4, 11) if esp else (2, 10)
            an_ = [dict(p=[m(p) for p in q], v=[V(r) for r in f], w=h + b, ao=[.78, .92, 1, 1, 1, .92, .78]) for q, f, b in A]
            self.tubo('brazo', us, an_, g=g, espejo=esp)
            for t in range(6):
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
        bx, bh = (self.hw[i] - an[i] / 2) * self.s, an[i] / 2 * self.s * .72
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
            self.cara('mano', [r(bot[t], l) for t in o], [[U[t], .98] for t in o], w, g=g)

    # ── Todo junto ───────────────────────────────────────────────────────────
    def armar(self):
        self.cabeza()
        self.torso()
        self.piernas()
        if self.o.get('tela'):
            self.falda()
        self.brazo()
        e, H = self.e, lambda q: [round(v, 3) for v in self.pt(*q)]
        izq = lambda q: [-q[0], q[1], q[2]]
        mu = (self.hcad * .5, self.ycr - 6 * e, 0)
        cad, cue = H((0, self.ycr - 4 * e, 0)), H((0, self.yc + 2 * e, (self.nuca + 24 * e)))
        h, c, m, r = H(self.jh), H(self.jc), H(mu), H(self.jr)
        huesos = [(cad, -1), (cue, 0), (h, 0), (c, 2), (izq(h), 0), (izq(c), 4), (m, 0), (r, 6), (izq(m), 0), (izq(r), 8)]
        return dict(piezas=self.pz, huesos=[dict(p=p, padre=q) for p, q in huesos], datos=dict(rol=self.o['rol'], mochila='caja' in self.o))


# ── Programa ─────────────────────────────────────────────────────────────────
def hojas(solo=None):
    r = sorted(glob.glob(os.path.join(HOJAS, 'gente_*.png')))
    return [f for f in r if not solo or os.path.basename(f)[6:-4] in solo]


def principal():
    arg = lambda n: sys.argv[sys.argv.index(n) + 1].split(',') if n in sys.argv else None
    solo = arg('--solo')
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
        except (OSError, ValueError) as x:                    # hoja a medio escribir o distinta: se salta y se avisa
            fuera.append((n, str(x)))
            continue
        piezas += [((n, k), np.clip(im, 0, 255)) for k, im in c.tex.items()]
        print(n, {k: im.shape[:2] for k, im in c.tex.items()})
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
