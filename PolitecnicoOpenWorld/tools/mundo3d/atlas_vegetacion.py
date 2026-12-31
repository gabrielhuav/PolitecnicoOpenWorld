# Hoja "vegetacion": recortes sobre alfa 0. Árboles hoja por hoja: ramas primero, racimos de atrás hacia adelante.
import math
import numpy as np
from PIL import Image, ImageDraw
from atlas_base import *

VEG = dict(enfoque=.75, grano=.012, corte=.5)


class Mata:
    """Dibujo directo a 4x con PIL (miles de hojas); luego pasa a Lienzo."""

    def __init__(s, sem, env=False):
        s.env = env                                                  # empalma a los lados
        s.r = np.random.default_rng(sem)
        s.im = Image.new('RGBA', (N, N), (0, 0, 0, 0))
        s.d = ImageDraw.Draw(s.im)

    def col(s, c, k=1.0):
        c = np.clip(rgb(c) * k, 0, 1) * 255
        return (int(c[0]), int(c[1]), int(c[2]), 255)

    def poli(s, pts, c, k=1.0):
        s.d.polygon([(x * S, y * S) for x, y in pts], fill=s.col(c, k))

    def elipse(s, x, y, rx, ry, c, k=1.0):
        s.d.ellipse([(x - rx) * S, (y - ry) * S, (x + rx) * S, (y + ry) * S], fill=s.col(c, k))

    def linea(s, pts, g, c, k=1.0):
        s.d.line([(x * S, y * S) for x, y in pts], fill=s.col(c, k), width=max(1, round(g * S)), joint='curve')

    def hoja(s, x, y, a, L, g, c, k=1.0):
        ca, sa = math.cos(a), math.sin(a)
        for x in ((x - 128, x, x + 128) if s.env else (x,)):
            if -4 < x < 132:
                s.poli([(x - ca * L / 2, y - sa * L / 2), (x - sa * g / 2, y + ca * g / 2), (x + ca * L / 2, y + sa * L / 2), (x + sa * g / 2, y - ca * g / 2)], c, k)

    def tramo(s, x0, y0, g0, x1, y1, g1, c):
        """Tramo de tronco con cara clara a la izquierda y oscura a la derecha."""
        a = math.atan2(y1 - y0, x1 - x0) + math.pi / 2
        nx, ny = math.cos(a), math.sin(a)
        if nx > 0:
            nx, ny = -nx, -ny
        f = lambda q: [(x0 + nx * g0 * q, y0 + ny * g0 * q), (x1 + nx * g1 * q, y1 + ny * g1 * q)]
        for q0, q1, k in ((.5, .18, 1.22), (.18, -.2, 1.0), (-.2, -.5, .68)):
            a_, b_ = f(q0), f(q1)
            s.poli([a_[0], a_[1], b_[1], b_[0]], c, k)

    def rama(s, x, y, a, L, g, c, nivel, puntas, abre=.55, encoge=.74, curva=.12, cola=2):
        """Rama recursiva; anota las puntas para colgar ahí el follaje."""
        n = 3
        for i in range(n):
            a += s.r.normal(0, curva)
            x1, y1 = x + math.cos(a) * L / n, y + math.sin(a) * L / n
            g1 = g * (.90 if i < n - 1 else .82)
            s.tramo(x, y, g, x1, y1, g1, c)
            x, y, g = x1, y1, g1
        if nivel == 0:
            puntas.append((x, y))
            return
        hijos = cola + (s.r.random() < .35)
        for k in range(hijos):
            q = (k - (hijos - 1) / 2) * 2 / max(1, hijos - 1)
            s.rama(x, y, a + q * abre * s.r.uniform(.7, 1.25), L * encoge * s.r.uniform(.8, 1.15), g * (.72 if hijos == 2 else .62), c, nivel - 1, puntas, abre, encoge, curva, cola)
        if nivel <= 1:
            puntas.append((x, y))

    def racimo(s, cx, cy, rx, ry, pal, n, L=(1.6, 3.0), g=(1.0, 1.7), ang=None, luz=.0, fondo=True, centro=(64, 50), borde=1.0):
        """Racimo de hojas: tono según la luz de arriba a la izquierda. pal va de oscuro a claro."""
        r = s.r
        if fondo:
            for _ in range(int(n * .30)):
                t, q = r.uniform(0, 2 * math.pi), math.sqrt(r.random()) * .74
                s.hoja(cx + math.cos(t) * q * rx, cy + math.sin(t) * q * ry + ry * .1, r.uniform(0, 3.2), r.uniform(*L) * 1.25, r.uniform(*g) * 1.4, pal[0], r.uniform(.72, .95))
        m = []
        for _ in range(n):
            t, q = r.uniform(0, 2 * math.pi), r.random() ** .55 * borde
            dx, dy = math.cos(t) * q, math.sin(t) * q
            m.append((dx, dy, .5 - .34 * dx * .55 - .46 * dy + luz + r.normal(0, .13)))
        m.sort(key=lambda z: z[2])
        for dx, dy, v in m:
            v = min(.999, max(0, v))
            i = int(v * len(pal))
            a = r.uniform(0, math.pi) if ang is None else ang + r.normal(0, .35)
            s.hoja(cx + dx * rx, cy + dy * ry, a, r.uniform(*L), r.uniform(*g), pal[i], r.uniform(.9, 1.1))

    def lienzo(s, sem=1):
        l = Lienzo('#000000', sem, hueco=True)
        a = np.asarray(s.im, np.float32) / 255
        l.c[:] = a[..., :3]
        l.a[:] = a[..., 3]
        return l

    def encala(s, y0, col='#e9e4d6'):
        """Cal blanca en la base del tronco."""
        a = np.asarray(s.im).copy()
        yy = np.mgrid[0:N, 0:N][0] / S
        n = ruido(np.random.default_rng(7), 14, 3, 3)
        m = (a[..., 3] > 0) & (yy > y0 + n * 1.0)
        g = a[..., :3].astype(np.float32).mean(-1, keepdims=True)
        t = g / max(1.0, float(g[m].mean() if m.any() else 1))
        c = rgb(col)[None, None] * 255 * np.clip(.35 + .62 * t, .5, 1.05)
        a[..., :3][m] = np.clip(c, 0, 255).astype(np.uint8)[m]
        s.im = Image.fromarray(a)
        s.d = ImageDraw.Draw(s.im)


VERDE = ['#2f4a26', '#456a30', '#648a3a', '#8fae4c']


def sueltas(m, bolas, n=2):
    """Agrega racimos chicos en la orilla de cada bola para que la silueta no parezca de pompones."""
    out = []
    for x, y, a, b in bolas:
        for _ in range(n):
            t, q = m.r.uniform(0, 2 * math.pi), m.r.uniform(.36, .58)
            out.append((x + math.cos(t) * a * .95, y + math.sin(t) * b * .95, a * q, b * q))
        out.append((x, y, a, b))
    return out


def macizo(m, bolas, pal, den=.7, luz=.05, fondo=.8, **k):
    """Follaje tupido: relleno oscuro y bolas de hojas de atrás hacia adelante."""
    for x, y, a, b in bolas:
        for ox in ((-128, 0, 128) if m.env else (0,)):
            m.elipse(x + ox, y + 1, a * fondo, b * fondo, pal[0], .86)
    for x, y, a, b in sueltas(m, bolas):
        m.racimo(x, y, a, b, pal, int(a * b * den), luz=luz - (y - 64) / 420, fondo=False, **k)


def copa(m, puntas, pal, n, rx, ry, **k):
    puntas = sorted(puntas, key=lambda p: p[1] * .6 + abs(p[0] - 64) * .2)
    bolas = []
    for x, y in puntas:
        q, e = m.r.uniform(.74, 1.18), m.r.uniform(.85, 1.2)
        bolas.append((min(max(x, rx * q * e + 1), 127 - rx * q * e), max(y, ry * q / e + 1), rx * q * e, ry * q / e))
    for x, y, a, b in sueltas(m, bolas):
        f = a * b / (rx * ry)
        m.racimo(min(max(x, a + 1), 127 - a), max(y, b + 1), a, b, pal, max(16, int(n * f)), luz=.10 * (1 - y / 60), fondo=f > .5, **k)


@celda('fresno', **VEG)
def fresno():
    m = Mata(semilla('fresno') + 3)
    p = []
    m.rama(64, 128, -math.pi / 2, 34, 9.5, '#7a6450', 0, [], curva=.03)
    for a, L in ((-2.35, 27), (-1.95, 31), (-1.5, 33), (-1.15, 30), (-.75, 27)):
        m.rama(64, 95, a, L, 5.4, '#6f5a48', 1, p, abre=.6)
    m.encala(107)
    extra = [(22, 62), (36, 76), (92, 76), (106, 60), (64, 14), (40, 22), (88, 22), (26, 40), (103, 40), (64, 40), (50, 56), (80, 56), (64, 72)]
    copa(m, p + extra, VERDE, 165, 16.4, 13, L=(2.0, 3.6), g=(1.3, 2.2))
    return m.lienzo()


@celda('jacaranda', **VEG)
def jacaranda():
    m = Mata(semilla('jacaranda') + 1)
    p = []
    m.rama(62, 128, -1.62, 30, 7.6, '#6a5648', 0, [], curva=.06)
    for a, L in ((-2.6, 32), (-2.1, 33), (-1.55, 34), (-1.0, 33), (-.55, 32)):
        m.rama(61, 98, a, L, 4.6, '#5f4c40', 1, p, abre=.5)
    pal = ['#5b3b8e', '#7d56b4', '#9f7bd2', '#c8a8ec']
    ex = [(16, 50), (30, 34), (48, 22), (68, 17), (88, 25), (104, 38), (112, 54), (44, 46), (66, 42), (86, 50), (26, 62), (100, 66)]
    copa(m, p + ex, pal, 118, 13.6, 9.6, L=(1.9, 3.3), g=(1.4, 2.3))
    for _ in range(90):
        x, y = m.r.uniform(12, 116), m.r.uniform(18, 74)
        if m.im.getpixel((int(x * S), int(y * S)))[3]:
            m.hoja(x, y, m.r.uniform(0, 3), 2.4, 1.1, ['#4f7034', '#7a9a48'][m.r.integers(0, 2)])
    return m.lienzo()


@celda('palmera', **VEG)
def palmera():
    """Palma canaria: copa en estrella de frondas separadas, con cielo entre una y otra."""
    m = Mata(semilla('palmera'))
    r = m.r
    x, y = 60, 128
    for i in range(29):                                              # tronco con cicatrices de hoja
        t = i / 29
        x1, y1 = 60 + 4 * math.sin(t * 1.7), 128 - (i + 1) * 3.0
        g = 7.0 - 2.2 * t + (2.4 if i < 2 else 0) + (1.4 if i > 25 else 0)
        m.tramo(x, y, g, x1, y1, g * .95, '#8f7a62')
        m.linea([(x1 - g * .5, y1 + .4), (x1, y1 + 1.1), (x1 + g * .5, y1 + .6)], .6, '#5b493c')
        x, y = x1, y1
    cx, cy = x, y - 1

    def fronda(a, L, claro, cae):
        """Hoja de pluma: silueta aserrada que se arquea y se afila, con nervio claro."""
        n, p, ang = 15, [(cx, cy)], a
        for i in range(n):
            ang += cae * (.35 + 1.1 * i / n) * (1 if math.cos(a) > 0 else -1)
            p.append((p[-1][0] + math.cos(ang) * L / n, p[-1][1] + math.sin(ang) * L / n))
        for lado in (1, -1):                                         # 1 = mitad de abajo (sombra), -1 = mitad de arriba (sol)
            for i in range(1, n + 1):
                (ax, ay), (bx, by) = p[i - 1], p[i]
                q = math.atan2(by - ay, bx - ax)
                w = (2.0 + 6.4 * math.sin(math.pi * min(1, .10 + .92 * i / n)) ** .8) * r.uniform(.82, 1.15)
                s_ = lado * (1 if math.cos(a) > 0 else -1)
                b = q + s_ * (.95 - .35 * i / n)
                tip = (bx + math.cos(b) * w, by + math.sin(b) * w + (.9 if lado > 0 else .3))
                sol = claro * (.92 + .22 * max(0, -math.sin(q)) + (.10 if math.cos(a) < 0 else 0))
                m.poli([(ax, ay), (bx + math.cos(q) * 1.2, by + math.sin(q) * 1.2), tip], ['#7fa247', '#4f7533'][lado > 0], sol * r.uniform(.9, 1.1))
        m.linea(p[:-2], .7, '#b9bd70', claro)

    for k in range(20):                                              # hojas secas pegadas al tronco
        a = math.pi / 2 + r.uniform(-.95, .95)
        L = r.uniform(7, 14)
        m.linea([(cx + math.cos(a) * 2, cy + 1), (cx + math.cos(a) * L * .6, cy + 1 + math.sin(a) * L)], r.uniform(.7, 1.3), ['#8a6a3c', '#a2834c', '#6e5230'][r.integers(0, 3)])
    for a, L, c in ((-2.86, 40, .60), (-.28, 40, .58), (-2.25, 41, .62), (-.90, 41, .60), (-1.57, 38, .62), (.32, 34, .55), (2.82, 34, .57)):
        fronda(a, L, c, .060)                                         # atrás, en sombra
    for _ in range(18):                                              # racimos de dátil
        m.elipse(cx + r.normal(0, 3.4), cy + 3 + r.uniform(0, 6), 1.1, 1.1, '#c98a3a', r.uniform(.8, 1.15))
    for a, L, c in ((.62, 38, .86), (2.52, 38, .92), (.10, 47, .94), (3.04, 47, 1.0), (-.56, 50, .98), (-2.58, 50, 1.06), (-1.18, 47, 1.0), (-1.96, 47, 1.08)):
        fronda(a + r.normal(0, .04), L * r.uniform(.96, 1.06), c, .068)
    m.elipse(cx, cy - .5, 3.0, 2.4, '#5b7a35')
    return m.lienzo()


@celda('eucalipto', **VEG)
def eucalipto():
    m = Mata(semilla('eucalipto') + 2)
    r = m.r
    x, y, p = 64, 128, []
    for i in range(22):
        t = i / 22
        x1, y1 = 64 + 4 * math.sin(t * 4.2) - 3 * t, 128 - (i + 1) * 5.1
        g = 6.2 * (1 - t * .84)
        m.tramo(x, y, g, x1, y1, g * .95, ['#cfc2a8', '#bfae92', '#d9cdb6', '#a8967c'][r.integers(0, 4)])
        if i > 5 and i < 21:
            for lado in ((-1, 1) if i % 2 else (r.choice([-1, 1]),)):
                L = (15 + 9 * math.sin(math.pi * min(1, (i - 5) / 15))) * r.uniform(.7, 1.15)
                a = -math.pi / 2 + lado * r.uniform(.7, 1.15)
                ex, ey = x1 + math.cos(a) * L, y1 + math.sin(a) * L
                m.linea([(x1, y1), ((x1 + ex) / 2, (y1 + ey) / 2 + 1), (ex, ey)], max(.7, g * .34), '#a8967c')
                p.append((ex, ey))
        x, y = x1, y1
    p += [(61, 12), (57, 20), (68, 22)]
    pal = ['#3c5242', '#587058', '#7f967a', '#a9b896']
    for (a, b) in sorted(p, key=lambda q: q[1]):
        for _ in range(2):
            m.racimo(a + r.normal(0, 3), max(8.5, b + r.uniform(1, 6)), 7.6, 8, pal, 46, L=(2.6, 4.6), g=(.7, 1.15), ang=1.35 + r.normal(0, .25), fondo=False, luz=.06)
    return m.lienzo()


@celda('colorin', **VEG)
def colorin():
    m = Mata(semilla('colorin') + 5)
    p = []
    m.rama(63, 128, -1.5, 34, 8.6, '#94806a', 0, [], curva=.1)
    for a, L in ((-2.7, 29), (-2.15, 32), (-1.6, 32), (-1.05, 31), (-.5, 28)):
        m.rama(65, 95, a, L, 5, '#87745f', 1, p, abre=.65, curva=.2)
    ex = [(20, 58), (34, 40), (54, 28), (78, 28), (98, 42), (109, 60), (48, 54), (82, 56), (64, 46)]
    copa(m, p + ex, ['#3a5a2a', '#54782f', '#789a3c', '#a3bb55'], 58, 12.5, 9.5, L=(2.2, 3.8), g=(1.6, 2.6))
    r = m.r
    altas = [(16, 46), (110, 45), (44, 19), (66, 15), (90, 23), (28, 30)]
    for x, y in altas:
        m.linea([(x, y + 3), (x + (64 - x) * .16, y + 12), (x + (64 - x) * .45, y + 25)], 1.25, '#87745f')
    for (x, y) in p + ex + altas:
        for _ in range(2):                                           # espigas rojas de flor
            d = 3 if (x, y) in altas else 7
            fx, fy = min(122, max(6, x + r.normal(0, d))), max(14, y + r.normal(-6 if d > 3 else 0, 4 if d > 3 else 2))
            for k in range(13):
                a = -math.pi / 2 + r.normal(0, .75)
                L = r.uniform(3.4, 6.2)
                m.linea([(fx, fy), (fx + math.cos(a) * L, fy + math.sin(a) * L)], r.uniform(.8, 1.3), ['#a81c1c', '#d8302a', '#f0563a'][min(2, k // 5)])
    return m.lienzo()


@celda('pirul', **VEG)
def pirul():
    m = Mata(semilla('pirul') + 1)
    p, r = [], m.r
    m.rama(66, 128, -1.66, 40, 9.6, '#7f6a54', 0, [], curva=.12)
    for a, L in ((-2.6, 24), (-2.0, 27), (-1.5, 27), (-1.0, 26), (-.5, 24)):
        m.rama(63, 90, a, L, 5, '#705c48', 1, p, abre=.6)
    pal = ['#3f5a30', '#5c7d3c', '#83a04e', '#adc06a']
    copa(m, p + [(64, 26), (42, 34), (86, 34), (30, 48), (98, 48), (64, 44)], pal, 90, 15, 11, L=(1.8, 3.2), g=(.8, 1.3))
    hilos = [(r.uniform(6, 122), 0) for _ in range(120)]
    for x, _ in sorted(hilos, key=lambda q: -abs(q[0] - 64)):        # ramas que cuelgan
        u = abs(x - 64) / 60
        y = 20 + 34 * u ** 1.7 + r.uniform(-4, 14)
        L = r.uniform(24, 52) * (1 - .15 * u)
        fin = min(y + L, 121 - 8 * r.random())
        k = r.uniform(.74, 1.16)
        px, i = x, 0
        while y < fin:
            px += r.normal(0, .3)
            v = min(3, max(0, int(2.4 - (y - 30) / 40 + r.normal(0, .7) - (x - 64) / 90)))
            m.hoja(px - .9, y, 2.1, 2.7, .9, pal[v], k)
            m.hoja(px + .9, y + .5, 1.05, 2.7, .9, pal[max(0, v - (i % 2))], k)
            y += 1.75
            i += 1
        if r.random() < .3:
            for _ in range(6):
                m.elipse(px + r.normal(0, .8), y - r.uniform(0, 6), .6, .6, '#d8707a')
    return m.lienzo()


@celda('arbusto', **VEG)
def arbusto():
    m = Mata(semilla('arbusto'))
    for q in (-14, -5, 5, 13):
        m.linea([(64 + q * .3, 128), (64 + q, 108)], 2.4, '#5c4836')
    bolas = [(64, 24, 17, 12), (42, 31, 16, 12), (87, 32, 16, 12), (25, 49, 14, 13), (103, 51, 14, 13), (60, 42, 19, 13), (81, 50, 18, 13), (40, 54, 18, 13),
             (18, 71, 13, 13), (110, 73, 13, 13), (62, 64, 20, 14), (90, 73, 17, 14), (33, 78, 17, 14), (23, 94, 14, 11), (105, 95, 13, 11), (61, 88, 21, 14),
             (84, 96, 18, 12), (43, 101, 18, 11), (66, 110, 18, 9), (52, 28, 12, 9), (74, 26, 12, 9), (31, 42, 12, 9), (97, 43, 12, 9), (17, 60, 9, 9), (112, 62, 8, 9), (24, 84, 11, 9), (105, 85, 11, 9), (32, 100, 12, 8), (98, 103, 11, 8)]
    bolas.sort(key=lambda q: q[1])
    macizo(m, bolas, ['#2b4a22', '#44702c', '#6b9739', '#a0c455'], .62, L=(2.0, 3.6), g=(1.3, 2.2))
    return m.lienzo()


@celda('bugambilia', **VEG)
def bugambilia():
    m = Mata(semilla('bugambilia') + 4)
    r = m.r
    for x0, x1 in ((58, 44), (62, 66), (66, 88), (60, 30)):
        m.linea([(x0, 128), ((x0 + x1) / 2 - 3, 100), (x1, 66)], 2.0, '#6b5440')
        m.linea([(x0 - .6, 128), ((x0 + x1) / 2 - 3.6, 100), (x1 - .6, 66)], .7, '#927659')
    ver, ros = ['#2f4a26', '#4a6e30', '#6d9140', '#93b254'], ['#9c1f5e', '#cf2f7e', '#ec5aa2', '#ff9ccb']
    c = [(64, 20, 26, 15), (34, 32, 24, 17), (96, 34, 24, 17), (18, 54, 15, 15), (112, 58, 14, 16), (62, 46, 30, 18), (38, 66, 18, 15), (90, 68, 18, 15), (64, 80, 20, 14), (26, 82, 10, 11), (104, 86, 10, 11), (52, 98, 12, 9), (80, 100, 11, 9)]
    for x, y, a, b in c:
        m.racimo(x, y, a, b, ver, int(a * b * .62), L=(1.8, 3.2), g=(1.2, 1.9), luz=-.04)
    for x, y, a, b in c:
        for _ in range(int(a * b / 34)):
            t, q = r.uniform(0, 6.3), math.sqrt(r.random())
            fx, fy = x + math.cos(t) * q * a, y + math.sin(t) * q * b
            v = .5 - .3 * math.cos(t) * q - .5 * math.sin(t) * q
            m.racimo(fx, fy, r.uniform(2.6, 5), r.uniform(2.2, 4), ros, 20, L=(1.5, 2.5), g=(1.3, 2.0), luz=(v - .5) * .6, fondo=False)
    return m.lienzo()


@celda('maguey', **VEG)
def maguey():
    m = Mata(semilla('maguey'))
    r = m.r

    def penca(q, L, w, t, bx, by):
        """Penca gruesa y acanalada: media cara clara, media oscura, orilla con dientes y púa."""
        x, y, b, n = bx, by, -math.pi / 2 + q * 1.40, 10
        med = []
        for j in range(n + 1):
            med.append((x, y, b))
            b += (.030 + .012 * j) * q                               # las de afuera se vencen
            x, y = x + math.cos(b) * L / n, y + math.sin(b) * L / n
        anc = lambda j: w * (.62 + .38 * math.sin(math.pi * min(1, .12 + j / n * .95))) * (1 - (j / n) ** 3.2) + .3
        lado = lambda s_, k=1.0: [(px - s_ * math.sin(bb) * -anc(j) * k, py + s_ * math.cos(bb) * -anc(j) * k) for j, (px, py, bb) in enumerate(med)]
        iz, de, c = lado(1), lado(-1), [(px, py) for px, py, _ in med]
        m.poli([(a - .5, b_) for a, b_ in iz] + [(a + .7, b_ + .4) for a, b_ in de[::-1]], '#27423a', t)      # contorno
        m.poli(iz + de[::-1], '#b5cc98', t)
        i2, d2 = lado(1, .80), lado(-1, .80)
        m.poli(i2 + c[::-1], '#7fae8e' if q <= .1 else '#6b9a7e', t)
        m.poli(d2 + c[::-1], '#4a7a68' if q <= .1 else '#3f6b5c', t)
        m.poli(lado(1, .52)[2:-1] + lado(1, .30)[2:-1][::-1], '#9cc4a4', t)
        for j in range(1, n):
            for q_ in (iz, de):
                m.elipse(q_[j][0], q_[j][1], .5, .5, '#6b4a2c')
        m.linea([c[-2], c[-1]], 1.0, '#3a2419')

    for capa, (n, L, w, t, by) in enumerate(((13, 70, 5.6, .80, 124), (9, 60, 6.6, .92, 124), (6, 45, 7.4, 1.04, 126))):
        qs = np.linspace(-1, 1, n) * (1.0, .84, .74)[capa]
        for q in sorted(qs, key=lambda v: -abs(v)):
            penca(q + r.normal(0, .02), L * r.uniform(.92, 1.06) * (1 - .10 * abs(q)), w, t * r.uniform(.94, 1.05), 64 + q * 10, by)
    return m.lienzo()


@celda('nopal', **VEG)
def nopal():
    m = Mata(semilla('nopal') + 2)
    r = m.r

    def penca(x, y, a, L, nivel, k):
        cx, cy = x + math.cos(a) * L * .5, y + math.sin(a) * L * .5
        w = L * r.uniform(.33, .38)
        n = 26
        def ov(e, dx=0, dy=0):
            q = []
            for i in range(n):
                t = i / n * 2 * math.pi
                u, v = math.cos(t) * L * .52 * e, math.sin(t) * w * e * (1 + .16 * math.cos(t))
                q.append((cx + u * math.cos(a) - v * math.sin(a) + dx, cy + u * math.sin(a) + v * math.cos(a) + dy))
            return q
        hijos = []
        if nivel > 0:
            for q in ([-.62, .1, .72] if nivel > 1 else r.choice([-.6, -.1, .5], 2, replace=False)):
                b = a + q * r.uniform(.85, 1.15)
                hijos.append((cx + math.cos(b) * L * .42, cy + math.sin(b) * L * .42, b, L * r.uniform(.72, .84), nivel - 1, k * r.uniform(.94, 1.1)))
        for h in hijos[::2]:
            penca(*h)
        m.poli(ov(1.0), '#35582f', k * .9)
        m.poli(ov(.90, -.5, -.4), '#5c8a44', k)
        m.poli(ov(.62, -w * .16, -w * .16), '#78a556', k)
        for i in range(-3, 4):
            for j in range(-2, 3):
                u, v = i * L * .125 + (j % 2) * L * .06, j * w * .36
                if (u / (L * .46)) ** 2 + (v / (w * .86)) ** 2 < 1:
                    px, py = cx + u * math.cos(a) - v * math.sin(a), cy + u * math.sin(a) + v * math.cos(a)
                    m.elipse(px, py, .5, .5, '#e9e2b8', k)
        for h in hijos[1::2]:
            penca(*h)
        if nivel == 0:
            for q in np.linspace(-.6, .6, r.integers(2, 5)):
                b = a + q
                fx, fy = cx + math.cos(b) * L * .5, cy + math.sin(b) * L * .48
                m.elipse(fx, fy, 1.7, 2.1, '#b5243f')
                m.elipse(fx - .4, fy - .6, .6, .8, '#ec6a7a')

    for x, a, L, n in ((40, -2.0, 34, 1), (88, -1.12, 34, 1), (64, -1.55, 42, 2)):
        penca(x, 127, a, L, n, 1.0)
    return m.lienzo()


@celda('seto', **{**VEG, 'tile': False})
def seto():
    m = Mata(semilla('seto'), env=True)
    r = m.r
    pal = ['#2b4a22', '#42692b', '#648f37', '#95b94f']
    for x in range(0, 128, 2):
        m.poli([(x, 13 + 2 * math.sin(x * 2 * math.pi / 64)), (x + 2, 13 + 2 * math.sin(x * 2 * math.pi / 64)), (x + 2, 128), (x, 128)], pal[0], .8)
    bolas = []
    for j in range(9):                                               # hileras de bolas, la de arriba asoma
        for i in range(8):
            bolas.append(((i + .5 * (j % 2)) * 16 + r.normal(0, 2), 19 + j * 13 + r.normal(0, 1.6), r.uniform(10, 13), r.uniform(8.6, 10.6)))
    macizo(m, bolas, pal, .72, .08, .7, L=(2.0, 3.6), g=(1.3, 2.1))
    for _ in range(26):                                              # brotes que se salen de la poda
        x, y = r.uniform(0, 128), r.uniform(9, 14)
        for q in range(3):
            m.hoja(x + r.normal(0, .8), y - q * 1.6, -1.57 + r.normal(0, .4), 3, 1.4, pal[2 + (q > 0)])
    return m.lienzo()


@celda('pasto_alto', **VEG)
def pasto_alto():
    m = Mata(semilla('pasto_alto'))
    r = m.r
    pal = ['#6b6233', '#8f8344', '#b5a45a', '#d8c67c', '#7d8a42']
    for i in range(330):
        f = i / 330
        x = r.uniform(-4, 132)
        h = r.uniform(.45, 1) ** .8 * (118 - 34 * f) * (1 - .25 * abs(x - 64) / 64 * r.random())
        dx = r.normal(0, 9)
        c, k = pal[r.integers(0, 5)], .72 + .42 * f + r.normal(0, .07)
        g = r.uniform(1.0, 2.0)
        p0, p1, p2 = (x, 128), (x + dx * .25, 128 - h * .6), (x + dx, 128 - h)
        m.poli([(p0[0] - g / 2, 128), (p1[0] - g * .4, p1[1]), p2, (p1[0] + g * .4, p1[1]), (p0[0] + g / 2, 128)], c, k)
        if r.random() < .13 and h > 60:                              # espigas
            for q in range(7):
                m.hoja(p2[0] + dx * .02 * q, p2[1] + q * 1.7, 1.2 + r.normal(0, .4), 2.8, 1.2, '#e3cf94', r.uniform(.8, 1.05))
    return m.lienzo()


@celda('papel_picado', enfoque=.5, grano=.010)
def papel_picado():
    """Se cuelga en tramos de 1.67 x 0.62 m: los dibujos van estirados 2.7 veces a lo alto para verse redondos."""
    l = Lienzo('#000000', semilla('papel_picado'), hueco=True)
    cols = ['#e2327a', '#f2b52a', '#2f9ad0', '#3fae5a', '#8a45b0']
    W, K = 128 / 5, 3.6                                              # K = alto de la hoja medido en medios anchos
    x, y = l.coords()
    for k, c in enumerate(cols):
        x0, x1 = k * W + .7, (k + 1) * W - .7
        u, w = (x - (x0 + x1) / 2) / (W / 2 - .7), (y - 7) / 117 * K  # u -1..1, w 0..K con la misma escala
        m = (abs(u) < 1) & (w > 0) & (w < K - .17 * (1 + np.cos(u * np.pi * 5)))      # olanes abajo
        q, a = np.hypot(u, w - 1.34), np.arctan2(w - 1.34, u)
        if k % 2:                                                    # sol / flor calada
            dib = (q > .20) & (q < .46 + .20 * np.cos(a * 8)) | (q < .11)
        else:                                                        # rombo con cruz de hojas
            r1 = np.abs(u) + np.abs(w - 1.34)
            dib = ((r1 > .26) & (r1 < .66) & (np.abs(np.sin(a * 2)) > .42)) | (q < .12)
        aro = (q > .74) & (q < .88) & (np.abs(np.sin(a * 6 + k)) > .36)
        arr = (w > .16) & (w < .40) & (np.abs((u * 2.5 + .5) % 1 - .5) < .36 * (1 - (w - .16) / .24))
        gota = np.hypot(((u * 2.5 + .5) % 1 - .5) / 2.5, (w - 2.52) * .62) < .135
        raya = (np.abs(w - 2.86) < .055) & (np.abs((u * 5) % 1 - .5) < .33)
        pie = np.hypot(((u * 2.5) % 1 - .5) / 2.5, w - 3.12) < .10
        lado = (np.abs(np.abs(u) - .86) < .06) & (np.abs((w * 3) % 1 - .5) < .3) & (w > .5) & (w < 2.2)
        m = (m & ~(dib | aro | arr | gota | raya | pie | lado)).astype(np.float32)
        pl = 1 + .09 * np.sin(u * 5 + k) + .05 * l.ruido(4, 8, oct=2)
        l.sello(m, 0, 0, (rgb(c)[None, None] * pl[..., None]).astype(np.float32))
    l.sello((np.abs(y - 6) < 1.5).astype(np.float32), 0, 0, '#efe6cf')
    return l


@celda('malla', tile=True, enfoque=.3, grano=.012)
def malla():
    l = Lienzo('#a9adab', semilla('malla'), hueco=True, tile=True)
    x, y = np.floor(l.coords()[0]), np.floor(l.coords()[1])          # rombos de 16 px en rejilla exacta: aguantan la mitad de tamaño y la lejanía
    d1, d2 = (x + y + 1) % 16, (x - y + 1) % 16
    m = (d1 < 3) | (d2 < 2)                                          # un alambre pasa por delante y es más grueso
    l.a[:] = m
    d1, d2 = np.where(d1 < 3, 0, 9), np.where(d2 < 2, 0, 5)
    l.tono(np.where(d1 < d2, 1.12, .82) * (1 + .05 * l.ruido(6, oct=3)))
    l.tinte('#8a5a3a', suave(l.ruido(7, oct=4), 1.0, 2.2) * .6)
    return l


@celda('reja_roja', tile=False, enfoque=.6, grano=.010)
def reja_roja():
    l = Lienzo('#a5302a', semilla('reja_roja'), hueco=True)
    for k in range(8):                                               # barrotes de 5 px pegados a la rejilla de 8: no se borran de lejos
        a = k * 16 + 3
        l.rect(a, 6, a + 5, 128, '#a8322b', z=8, bisel=1.3)
        l.poli([(a - .4, 7), (a + 5.4, 7), (a + 2.5, 0)], '#a8322b', z=8)
    for q in (11, 107):
        l.rect(-1, q, 129, q + 5, '#9c2c26', z=12, bisel=1.4)
    l.tono(1 + .05 * l.ruido(8, oct=4))
    l.tinte('#5e2b1f', suave(l.ruido(14, oct=4), 1.2, 2.2) * .65)
    l.tinte('#d8685a', suave(l.ruido(10, oct=3), 1.3, 2.4) * .4)
    l.luz(1.0, .3, .2, largo=8, env=False)
    return l


@celda('globos', enfoque=.7, grano=.01)
def globos():
    l = Lienzo('#000000', semilla('globos'), hueco=True)
    cols = ['#e23a34', '#f2c02c', '#2f86d0', '#3fae52', '#ef6fae', '#8a45b5', '#f2853a', '#48c0c0', '#f1ede2']
    p = [(64, 18), (44, 22), (84, 22), (28, 36), (100, 36), (56, 38), (76, 40), (40, 50), (90, 54), (64, 58), (22, 58), (108, 58), (48, 70), (78, 72), (62, 80)]
    for x, y in p:
        l.linea([(x, y + 12), ((x + 64) / 2, (y + 12 + 126) / 2 + 3), (64, 127)], .8, '#e9e4d6')
    for k, (x, y) in enumerate(p):
        c = cols[k % 9]
        l.poli([(x - 1.8, y + 15.4), (x + 1.8, y + 15.4), (x, y + 11.6)], rgb(c) * .7)
        l.elipse(x, y, 11.6, 13.4, rgb(c) * .72)
        l.elipse(x - .9, y - 1, 10.4, 12, c)
        l.elipse(x - 2.4, y - 3, 7, 8, mez(c, '#ffffff', .16))
        l.elipse(x - 4.4, y - 6, 2.2, 3, mez(c, '#ffffff', .78), rot=25)
        l.elipse(x + 5.4, y + 6.4, 2.6, 1.3, mez(c, '#ffffff', .3), rot=-45, op=.8)
    l.tono(1 + .02 * l.ruido(20, oct=2))
    return l
