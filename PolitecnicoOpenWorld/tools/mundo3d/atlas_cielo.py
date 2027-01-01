# Franja del horizonte (cielo.webp, 1024x256): 360 grados alrededor del jugador, empalma izquierda-derecha.
# x = rumbo: 0 = norte, 256 = este, 512 = sur, 768 = poniente (visto desde Azcapotzalco, con los cerros en su rumbo aproximado).
# El juego la pega de -0.045 a 0.46 rad de elevación (Cielo3d.kt): ahí cada pixel sale unas tres veces más ancho que alto y el
# horizonte cae en el renglón 233. Por eso todo se dibuja en unidades cuadradas (3072 x 256) y al final se juntan de tres en tres.
# Alfa 0 = cielo; 255 = sólido; 191 = ventana que enciende de noche; nubes con alfa suave hasta 250, sin pasar por 178..204.
import math
import os
import numpy as np
from PIL import Image, ImageDraw
from atlas_base import VIDRIO, cuantiza, desenfoque, rellena, rgb, ruido, suave

WP, H = 1024, 256        # tamaño final
KX = 3                   # unidades por pixel a lo ancho
W = WP * KX              # ancho en unidades
S = 2                    # sobremuestreo por unidad
HZ = 233                 # renglón del horizonte: lo de más abajo lo tapa el suelo del juego
PISO = 238               # donde arrancan los cerros, detrás de la ciudad
NUBE_SOMBRA = '#a9b9ca'  # panza de las nubes


def rumbo(g):
    """Grados de brújula -> columna en pixeles finales."""
    return int(round(g / 360 * WP))


class Tira:
    """Lienzo ancho con dibujo que da la vuelta en los bordes. Coordenadas en unidades."""

    def __init__(s, sem):
        s.r = np.random.default_rng(sem)
        s.im = Image.new('RGBA', (W * S, H * S), (0, 0, 0, 0))
        s.d = ImageDraw.Draw(s.im)
        s.vent = []          # ventanas a tamaño final: (x, y, w, h, color, prende)

    def col(s, c, k=1.0):
        c = np.clip(rgb(c) * k, 0, 1) * 255
        return (int(c[0]), int(c[1]), int(c[2]), 255)

    def poli(s, pts, c, k=1.0):
        for o in (-W, 0, W):
            q = [((x + o) * S, y * S) for x, y in pts]
            if max(a for a, _ in q) > 0 and min(a for a, _ in q) < W * S:
                s.d.polygon(q, fill=s.col(c, k))

    def rect(s, x0, y0, x1, y1, c, k=1.0):
        s.poli([(x0, y0), (x1 - 1 / S, y0), (x1 - 1 / S, y1 - 1 / S), (x0, y1 - 1 / S)], c, k)

    def linea(s, pts, g, c, k=1.0):
        for o in (-W, 0, W):
            q = [((x + o) * S, y * S) for x, y in pts]
            if max(a for a, _ in q) > 0 and min(a for a, _ in q) < W * S:
                s.d.line(q, fill=s.col(c, k), width=max(1, round(g * S)))

    def palo(s, x, y0, y1, c, k=1.0):
        """Vertical de un pixel exacto (antenas, postes, varillas)."""
        x = math.floor(x / KX) * KX
        s.rect(x, y0, x + KX, y1, c, k)

    def elipse(s, x, y, rx, ry, c, k=1.0):
        for o in (-W, 0, W):
            if -rx < x + o < W + rx:
                s.d.ellipse([(x + o - rx) * S, (y - ry) * S, (x + o + rx) * S, (y + ry) * S], fill=s.col(c, k))

    def copa(s, x, y, rx, ry, pal, n):
        """Copa de árbol a hojazos: sombra abajo, luz arriba a la izquierda."""
        r = s.r
        s.elipse(x, y + ry * .15, rx * .74, ry * .74, pal[0], .9)
        m = []
        for _ in range(n):
            t, q = r.uniform(0, 6.283), r.random() ** .5
            u, v = math.cos(t) * q, math.sin(t) * q
            m.append((u, v, 1.55 - v * 1.5 - u * .8 + r.normal(0, .55)))
        for u, v, k in sorted(m, key=lambda q: q[2]):
            a, b, g = x + u * rx, y + v * ry, r.uniform(1.3, 2.7)
            s.poli([(a - g, b), (a, b - g * .55), (a + g, b + .1), (a, b + g * .55)], pal[min(3, max(0, int(k)))], r.uniform(.9, 1.1))


# ── Cerros ───────────────────────────────────────────────────────────────────
def perfil(x, cx, pts):
    """Silueta por puntos (dx, alto) alrededor de cx; da la vuelta."""
    d = (x - cx + W / 2) % W - W / 2
    return np.interp(d, [p[0] for p in pts], [p[1] for p in pts], left=0, right=0)


def crece(pts, kx, ky):
    return [(a * kx, b * ky) for a, b in pts]


IZTA = crece([(-74, 0), (-60, 11), (-50, 21), (-43, 34), (-38, 38), (-33, 36), (-28, 31), (-24, 32), (-17, 43), (-11, 49), (-5, 48), (2, 43), (9, 41), (15, 44), (21, 43), (28, 36), (36, 32), (43, 31), (52, 23), (68, 10), (92, 0)], 2.15, 1.52)
POPO = crece([(-92, 0), (-70, 9), (-52, 22), (-39, 35), (-33, 42), (-29, 43), (-20, 55), (-12, 66), (-9, 68), (-5, 66.4), (1, 64.6), (6, 65), (10, 66.8), (13, 64.6), (21, 53), (33, 37), (48, 22), (66, 9), (88, 0)], 2.0, 1.52)
AJUSCO = crece([(-100, 0), (-66, 13), (-44, 25), (-30, 36), (-23, 45), (-19, 46), (-14, 41), (-6, 38), (3, 41), (10, 46), (17, 44), (28, 34), (46, 22), (74, 10), (112, 0)], 2.2, 1.36)
CHIQUI = crece([(-60, 0), (-45, 11), (-31, 27), (-20, 42), (-11, 53), (-5, 57), (2, 59), (8, 57), (13, 51), (22, 40), (33, 26), (47, 11), (62, 0)], 2.35, 1.42)
C_IZTA, C_POPO, C_AJUSCO, C_CHIQUI = (rumbo(g) * KX for g in (108, 140, 197, 62.6))
FORMAS = ([(-1, 0), (-.62, .30), (-.34, .66), (-.16, .90), (-.06, 1), (.04, .95), (.14, .96), (.30, .74), (.55, .36), (1, 0)],
          [(-1, 0), (-.70, .22), (-.45, .52), (-.28, .60), (-.12, .86), (.02, 1), (.12, .90), (.26, .62), (.44, .50), (.70, .20), (1, 0)],
          [(-1, 0), (-.55, .40), (-.36, .72), (-.24, .70), (-.08, .92), (.0, 1), (.10, .93), (.34, .56), (.62, .30), (1, 0)])


def loma(grados, medio, alto, forma):
    return rumbo(grados) * KX, crece(FORMAS[forma], medio, alto), 1.0


def _curva(r, u, n):
    """Ruido 1D fractal evaluado en u (sirve para cañadas en abanico)."""
    out, amp = np.zeros_like(u), 1.0
    for o in range(3):
        g = r.standard_normal(512).astype(np.float32)
        q = (u * n * 2 ** o + 1000.0) % 512
        i = np.floor(q).astype(np.int32)
        t = q - i
        t = t * t * (3 - 2 * t)
        out += amp * (g[i % 512] * (1 - t) + g[(i + 1) % 512] * t)
        amp *= .55
    return out


def sierra(a, picos, base, arriba, abajo, sem, filo=1.0, canada=.16, nieve=None, monte=0.0, n=5.0, junta=.12):
    """Pinta una sierra: silueta con filo irregular y cañadas que se abren desde cada cumbre, luz de la izquierda."""
    r = np.random.default_rng(sem)
    w, hh = W * S, H * S
    x = np.arange(w, dtype=np.float32) / S
    yy = np.arange(hh, dtype=np.float32)[:, None] / S
    hs = np.stack([perfil(x, cx, pts) * k for cx, pts, k in picos])
    due = hs.argmax(0)
    h = hs.max(0)
    ker = np.hanning(11)
    h = np.convolve(np.pad(h, 5, mode='wrap'), ker / ker.sum(), 'valid')
    f1, f2 = ruido(r, 100, 1, 4, .62, w=w, h=4)[0], ruido(r, 330, 1, 2, w=w, h=4)[0]
    h = h + filo * (f1 * 1.2 + f2 * .6) * suave(h, 1, 28)
    cx = np.array([p[0] for p in picos], np.float32)[due]
    an = np.array([max(-p[1][0][0], p[1][-1][0]) for p in picos], np.float32)[due]
    y0 = int((base - h.max() - 2) * S)
    yy = yy[y0:]
    techo = base - h
    m = yy >= techo[None]
    t = np.clip((yy - techo[None]) / np.maximum(h, 8)[None], 0, 1.4)
    d = ((x - cx + W / 2) % W - W / 2)[None]
    tex = ruido(r, 330, 44, 3, w=w, h=hh)[y0:]
    man = ruido(r, 76, 12, 4, w=w, h=hh)[y0:]
    u = d / (an[None] * (junta + (.92 - junta) * t)) + due[None] * 37.0 + .05 * man      # junta chica = cañadas que salen de un punto
    c0 = _curva(np.random.default_rng(sem + 1), u, n)
    c1 = _curva(np.random.default_rng(sem + 1), u + .055, n)
    luz = np.clip((c1 - c0) * 1.5, -1, 1)
    lado = np.clip(-d / an[None] * 1.7, -1, 1)                       # flanco izquierdo claro, derecho oscuro
    k = 1 + canada * luz * (.55 + .45 * suave(t, 0, .3)) + .085 * lado + .035 * tex + .03 * man
    f = suave(t, .05, 1.15)[..., None]
    c = rgb(arriba) * (1 - f) + rgb(abajo) * f
    if monte:                                                        # matorral, peñas y brechas
        c = c + (rgb('#9a8f70') - c) * (suave(man + .5 * luz, .9, 1.7) * monte)[..., None]
        c = c + (rgb('#3d5240') - c) * (suave(-man - .5 * tex, .5, 1.6) * monte * .9)[..., None]
    c = c * k[..., None]
    if nieve is not None:
        cota, col = nieve                                            # la nieve llega hasta una altura, con lenguas por las cañadas; no baja por las faldas
        q = suave((base - yy) - cota + 8.5 * c0 + 2.2 * tex, -1.8, 1.8)
        cn = rgb(col) * (1 + .13 * luz + .07 * lado + .012 * tex)[..., None]
        c = c + (cn - c) * q[..., None]
    a[y0:, :, :3][m] = np.clip(c[m], 0, 1)
    a[y0:, :, 3][m] = 1
    return h


def montes():
    """Lejos los volcanes, luego el Ajusco y las Cruces, y al norte la Sierra de Guadalupe con el Chiquihuite."""
    a = np.zeros((H * S, W * S, 4), np.float32)
    lejos = ('#7f8fa8', '#b3bfcc')
    sierra(a, [loma(124, 260, 34, 1), loma(90, 220, 26, 0), loma(163, 240, 30, 2)], PISO, '#8d9bb0', '#b9c3ce', 3, 1.0, .08, n=6, junta=.5)
    sierra(a, [(C_IZTA, IZTA, 1.0)], PISO, *lejos, 8, 1.0, .16, (47, '#eff2f6'), n=5)
    sierra(a, [(C_POPO, POPO, 1.0)], PISO, *lejos, 5, .8, .17, (66, '#f3f5f7'), n=4.5)
    sierra(a, [(C_AJUSCO, AJUSCO, 1.0), loma(170, 280, 32, 1), loma(222, 300, 42, 1), loma(241, 290, 53, 2), loma(261, 300, 44, 0), loma(281, 310, 57, 1), loma(301, 270, 42, 2)],
           PISO, '#6b8198', '#a7b4bf', 13, 1.9, .12, n=8, junta=.42)
    pic = [loma(315, 210, 38, 0), loma(331, 215, 56, 2), loma(347, 210, 72, 1), loma(2, 205, 62, 0), loma(17, 200, 82, 2), loma(33, 190, 68, 1), loma(46, 170, 56, 0), (C_CHIQUI, CHIQUI, 1.0), loma(79, 190, 46, 2), loma(90, 150, 30, 1)]
    h = sierra(a, pic, PISO, '#5d7462', '#95a297', 21, 2.3, .18, monte=.6, n=6, junta=.24)
    # derrumbe: cara de peña clara en la ladera del Chiquihuite
    x0, y0, y1 = C_CHIQUI + 20, 166, 214
    yy, xx = np.mgrid[y0 * S:y1 * S, x0 * S:(x0 + 40) * S].astype(np.float32) / S
    n_ = ruido(np.random.default_rng(3), 6, 5, 4, w=xx.shape[1], h=xx.shape[0])
    q = suave(1.05 - np.hypot((xx - x0 - 19 - (yy - 190) * .35) / 7.4, (yy - 189) / 14) + .16 * n_, 0, .22) * .8
    z = a[y0 * S:y1 * S, x0 * S:(x0 + 40) * S]
    z[..., :3] += (rgb('#c2b294') * (1 + .10 * n_)[..., None] - z[..., :3]) * (q * z[..., 3])[..., None]
    return a, PISO - h


def faldas(t, techo):
    """La mancha urbana trepa por los cerros del norte: casitas apretadas abajo y ralas arriba. Encima, las antenas."""
    r = t.r
    cols = ['#c4b5a0', '#b59f8a', '#a39d94', '#bd9a80', '#adb0ad', '#d0c6b2', '#a88674']
    q = lambda x: techo[int((x % W) * S)]
    foco = ruido(np.random.default_rng(6), 40, 1, 3, w=W, h=4)[0]
    ini = rumbo(300) * KX
    for y in np.arange(176, HZ + 2, 2.5):
        for x in np.arange(ini, ini + rumbo(160) * KX, 4.6):
            sube = suave(y, 198 - 13 * foco[int(x % W)], 230) * .95
            if y > q(x) + 13 and r.random() < sube:
                a, w, h, c, k = x + r.normal(0, 1.2), r.uniform(3, 6), r.uniform(1.9, 3.3), cols[r.integers(0, 7)], r.uniform(.78, 1.0)
                t.rect(a, y - h, a + w, y + .5, c, k)
                t.rect(a + w * .62, y - h, a + w, y + .5, c, k * .74)
                if r.random() < .10:
                    t.vent.append((int(a % W) // KX, int(y - h * .4), 1, 1, rgb('#ece2c0') if r.random() < .7 else rgb('#55636f'), True))
    for dx, L in ((-50, 8), (-39, 14), (-30, 19), (-21, 16), (-12, 25), (-3, 21), (6, 31), (15, 23), (24, 17), (33, 24), (45, 13), (57, 8)):
        x = math.floor((C_CHIQUI + dx) / KX) * KX
        y = q(x + 1) + 2
        for k in range(int(L / 4) + 1):
            t.palo(x, max(y - L, y - (k + 1) * 4), y - k * 4, ['#b0483e', '#dcdad4'][k % 2])
        if L > 20:
            for e, v in ((3.6, .42), (-.8, .66)):
                t.elipse(x + e, y - L * v, 2.2, 1.7, '#e9e7e1')
    for dx in (-34, -16, 11, 38):                                    # casetas de los transmisores
        x = math.floor((C_CHIQUI + dx) / KX) * KX
        t.rect(x, q(x + 2) - 2.4, x + 9, q(x + 2) + 5, '#c9c5ba')
        t.rect(x + 6, q(x + 2) - 2.4, x + 9, q(x + 2) + 5, '#a09c92')


# ── Ciudad ───────────────────────────────────────────────────────────────────
LUCES = ['#ece2c0', '#e2e6de', '#f0dca4', '#e8e4d2']


def ventanas(t, x0, y0, x1, y1, px, py, w=1, h=3, dia='#5c6e7e', prende=.30, falta=.0):
    """Retícula de ventanas a tamaño final (x en pixeles). Las que prenden de noche van claras, con alfa 191."""
    y = int(round(y0))
    while y + h <= y1:
        for x in range(int(x0), int(x1) - w + 1, px):
            if t.r.random() >= falta:
                on = t.r.random() < prende
                c = rgb(LUCES[t.r.integers(0, 4)]) * t.r.uniform(.86, 1.02) if on else rgb(dia) * t.r.uniform(.78, 1.18)
                t.vent.append((x, y, w, h, np.clip(c, 0, 1), on))
        y += py


def tinaco(t, x, y, c='#33353a', w=2, h=6):
    """Tanque de azotea: x en unidades, w en pixeles."""
    x = math.floor(x / KX) * KX
    t.rect(x, y - h + 1, x + w * KX, y, c)
    t.rect(x + 1, y - h, x + w * KX - 1, y - h + 1, c, 1.3)
    t.rect(x, y - h + 1, x + KX * .7, y - 1, c, 1.7)


def antena(t, x, y, L, c='#5a6068'):
    x = math.floor(x / KX) * KX
    t.palo(x, y - L, y, c)
    for q, g in ((.70, 6), (.96, 4)):
        t.rect(x - g + 1.5, y - L * q, x + g + 1.5, y - L * q + 1.6, c)


MUROS = ['#b4b8ba', '#c3bbad', '#a8afb4', '#c6b29c', '#b9bfbf', '#b09f90', '#a7b2b6', '#c5c3b8', '#c09a84', '#a5a79c']


def casas(t, bajo, alto, a0, a1, tono, prende):
    """Hilera de casas de azotea plana; alturas sobre el horizonte y anchos en pixeles."""
    r, xp = t.r, 0
    while xp < WP:
        wp, y = int(r.integers(a0, a1 + 1)), HZ - r.uniform(bajo, alto)
        wp = min(wp, WP - xp) if WP - xp > 3 else WP - xp
        x, w, c, k = xp * KX, wp * KX, MUROS[r.integers(0, 10)], r.uniform(.84, 1.0) * tono
        lp = xp + max(1, round(wp * r.uniform(.62, .8)))
        t.rect(x, y, x + w, 256, c, k)
        t.rect(lp * KX, y, x + w, 256, c, k * .76)
        t.rect(x, y, x + w, y + 1.8, c, k * 1.16)
        t.rect(x, y + 1.8, x + w, y + 2.6, c, k * .82)
        if r.random() < .5:
            for p in np.arange(y + 7, 250, 7):                       # losas
                t.rect(x, p, lp * KX, p + 1, c, k * .84)
        ventanas(t, xp + 1, y + 4, lp, 246, 2, 7, 1, r.choice([2, 3, 3]), '#5f7080', prende, .15)
        q = r.random()
        if q < .34 and wp > 4:
            a = (xp + int(r.integers(0, wp // 2))) * KX
            t.rect(a, y - 6, a + 9, y, c, k * .95)
            t.rect(a + 6, y - 6, a + 9, y, c, k * .72)
        if q > .3:
            tinaco(t, x + r.uniform(0, max(1, w - 7)), y, ['#4a4e55', '#4a4e55', '#8f8a7e'][r.integers(0, 3)], 1 + (r.random() < .5), r.uniform(3.6, 5))
        if r.random() < .22:
            antena(t, x + r.uniform(2, max(3, w - 3)), y, r.uniform(8, 13), '#727a81')
        xp += wp


def edificio(t, xp, wp, h, c, v, tipo):
    """Torre o bloque: 0 cristal, 1 concreto con ventanas, 2 torre con mástil, 3 unidad habitacional. x y ancho en pixeles."""
    y, lp, x0, x1 = HZ - h, xp + round(wp * .72), xp * KX, (xp + wp) * KX
    lado = lp * KX
    t.rect(x0, y, x1, 256, c)
    t.rect(lado, y, x1, 256, c, .74)
    t.rect(x0, y, x1, y + 2, c, 1.14)
    if tipo == 3:
        for p in np.arange(y + 8, 250, 6):
            t.rect(x0, p, lado, p + 1.8, '#a4604c', .96)
        ventanas(t, xp + 1, y + 4, lp, 248, 2, 6, 1, 3, v, .34, .06)
        for q in (.18, .46):
            tinaco(t, x0 + wp * KX * q, y, '#454a52', 1, 4.4)
    elif tipo == 1:
        for p in np.arange(y + 7, 250, 5):
            t.rect(x0, p, lado, p + 1, c, .84)
        ventanas(t, xp + 1, y + 4, lp, 248, 2, 5, 1, 3, v, .32, .08)
        tinaco(t, x0 + wp * KX * .2, y, '#454a52', 2, 5)
        t.rect(x0 + wp * KX * .5, y - 5, x0 + wp * KX * .8, y, c, .86)
    else:
        for p in range(xp + 2, lp, 2):
            t.rect(p * KX, y + 2, p * KX + 1.2, 256, c, 1.14)
        ventanas(t, xp + 1, y + 4, xp + wp, 248, 2, 5, 1, 4, v, .30, .08)
        if tipo == 2:
            t.rect(x0 + 6, y - 8, x1 - 9, y, c, .9)
            t.palo((x0 + x1) / 2 - 1, y - 30, y - 8, '#8a949c')
            t.palo((x0 + x1) / 2 - 1, y - 30, y - 25, '#c0483c')
        else:
            t.rect(x0 + 3, y - 5, x1 - 9, y, c, .84)
            t.palo(x0 + 5, y - 15, y - 4, '#8a949c')


def iglesia(t, xp):
    """Parroquia de cúpula y dos campanarios."""
    p, c = '#c4b294', xp * KX
    t.rect(c - 18, HZ - 19, c + 18, 256, p)
    t.rect(c + 6, HZ - 19, c + 18, 256, p, .82)
    t.rect(c - 18, HZ - 19, c + 18, HZ - 17.4, p, 1.12)
    t.rect(c - 12, HZ - 27, c + 12, HZ - 19, p, .96)                 # tambor
    for q in (-9, -3, 3):
        t.rect(c + q, HZ - 25.4, c + q + 3, HZ - 20.6, '#5d5346')
    for k in range(8):                                               # cúpula de gajos
        a, b = k / 8 * math.pi, (k + 1) / 8 * math.pi
        t.poli([(c, HZ - 42)] + [(c - math.cos(q) * 13, HZ - 26.6 - math.sin(q) * 14) for q in np.linspace(a, b, 5)] + [(c - math.cos((a + b) / 2) * 12, HZ - 26.6)], ['#bd8c4c', '#a07340'][k % 2], 1.14 - .06 * k)
    t.rect(c - 3, HZ - 47, c + 3, HZ - 40, p)
    t.palo(c, HZ - 56, HZ - 47, '#6b5a48')
    t.rect(c - 3, HZ - 53.4, c + 6, HZ - 51.6, '#6b5a48')
    for q in (-33, 21):                                              # campanarios de dos cuerpos
        a = c + q
        t.rect(a, HZ - 32, a + 12, 256, p, 1.04)
        t.rect(a + 9, HZ - 32, a + 12, 256, p, .78)
        t.rect(a - 1, HZ - 33.6, a + 13, HZ - 31.6, p, .86)
        t.rect(a + 1.5, HZ - 44, a + 10.5, HZ - 33.6, p, .98)
        t.poli([(a, HZ - 44), (a + 12, HZ - 44), (a + 6, HZ - 57)], '#a9793f')
        t.rect(a + 3, HZ - 29, a + 9, HZ - 21, '#4f463b')
        t.rect(a + 4.5, HZ - 41.6, a + 7.5, HZ - 35.6, '#4f463b')


def ciudad(t):
    r = t.r
    casas(t, 11, 24, 4, 9, 1.02, .24)                                # hilera de atrás
    for g, n, h, c in ((26, 3, 33, '#c1b8a4'), (84, 4, 32, '#c3b19f'), (181, 4, 37, '#b4bbbd'), (228, 4, 33, '#c5beac'), (252, 3, 36, '#b9b0a0'), (308, 4, 40, '#b3b8bf'), (337, 3, 32, '#c6b7a2')):
        for k in range(n):
            edificio(t, rumbo(g) + k * 16, 13, h, c, '#5c6e7e', 3)
    for g, *q in ((6, 9, 42, '#b9b3a5', '#64748a', 1), (50, 8, 37, '#aeb5b6', '#62748a', 1), (76, 10, 47, '#b7afa1', '#64768a', 1), (102, 8, 38, '#b1b6b6', '#62748a', 1), (122, 9, 34, '#bfb4a3', '#697886', 1), (156, 10, 46, '#a2abb1', '#5c7084', 1),
                  (166, 13, 82, '#8798a6', '#546c84', 2), (172, 10, 57, '#aeb5b6', '#62748a', 0), (208, 11, 49, '#bfb4a3', '#697886', 1), (214, 13, 66, '#8ba0ad', '#566d83', 0), (222, 9, 40, '#b8b2a6', '#66768a', 1), (264, 11, 54, '#b4a799', '#647484', 1),
                  (290, 14, 45, '#93a3af', '#59708a', 0), (297, 8, 58, '#a9afb0', '#5f7186', 1), (327, 10, 43, '#b1b6b6', '#62748a', 1), (353, 9, 38, '#c0b6a4', '#66768a', 1)):
        edificio(t, rumbo(g), *q)
    iglesia(t, rumbo(126))
    iglesia(t, rumbo(274))
    a = rumbo(246) * KX                                              # grúa de obra
    t.palo(a, HZ - 70, 250, '#c8943c')
    t.rect(a - 33, HZ - 65, a + 72, HZ - 62.6, '#c8943c')
    t.linea([(a + 1.5, HZ - 73), (a + 60, HZ - 65)], .9, '#8a7a5a')
    t.linea([(a + 1.5, HZ - 73), (a - 30, HZ - 65)], .9, '#8a7a5a')
    t.rect(a - 33, HZ - 63, a - 24, HZ - 56, '#8d8f90')
    a = rumbo(199) * KX                                              # zona industrial: chimeneas y tanques
    for q, L in ((0, 64), (15, 56)):
        for k in range(L // 7 + 1):
            t.rect(a + q, HZ - min(L, (k + 1) * 7), a + q + 5, HZ - k * 7, ['#d9d4c9', '#b5483c'][k % 2 if k > 4 else 0], .96)
    for q, w, h in ((-48, 27, 20), (-18, 15, 27), (30, 33, 17)):
        t.rect(a + q, HZ - h, a + q + w, 256, '#cfd1cc')
        t.rect(a + q + w * .7, HZ - h, a + q + w, 256, '#cfd1cc', .78)
        t.elipse(a + q + w / 2, HZ - h, w / 2, 2.6, '#dfe0da')
    a = rumbo(320) * KX                                              # tanque elevado de la colonia
    for q in (0, 9, 18):
        t.palo(a + q, HZ - 34, 250, '#7d868a')
    t.rect(a, HZ - 24, a + 21, HZ - 22.4, '#7d868a')
    t.rect(a - 3, HZ - 49, a + 24, HZ - 34, '#c9d2d4')
    t.rect(a + 15, HZ - 49, a + 24, HZ - 34, '#c9d2d4', .8)
    t.poli([(a - 4, HZ - 49), (a + 25, HZ - 49), (a + 10, HZ - 56)], '#4f86a8')
    casas(t, 8, 19, 5, 13, .97, .28)                                 # hilera de en medio
    for _ in range(74):                                              # arbolado entre las casas
        t.copa(r.uniform(0, W), HZ - r.uniform(1, 11), r.uniform(8, 17), r.uniform(5, 10), ['#485c44', '#5a6e4e', '#6d8159', '#85966a'], 46)
    for _ in range(9):                                               # palmeras sueltas
        a, b = r.uniform(0, W), HZ - r.uniform(20, 30)
        t.palo(a, b, 250, '#7a6a55')
        for g in np.linspace(-3.0, -.14, 7):
            t.linea([(a + 1, b), (a + 1 + math.cos(g) * 7, b + math.sin(g) * 4.6), (a + 1 + math.cos(g) * 11, b + math.sin(g) * 2.6 + 3.4)], 1.4, '#5a6e4c')


def azoteas(t):
    """Primer término: azoteas con tinacos, varillas, tendederos, cables y árboles."""
    r = t.r
    muros = ['#b0957a', '#a9634e', '#96a0a4', '#c0a988', '#839c96', '#b87860', '#a59e92', '#c0945c', '#918880', '#b0606a', '#7090aa', '#c2b6a2', '#9da094', '#d08a54', '#8fae9c']
    xp = 0
    while xp < WP:
        wp = int(r.integers(9, 18))
        wp = WP - xp if WP - xp < 12 else wp
        x, w, y = xp * KX, wp * KX, HZ - r.uniform(5, 15)
        c, k = muros[r.integers(0, len(muros))], r.uniform(.80, .95)
        lp = xp + max(2, round(wp * r.uniform(.74, .86)))
        lado = lp * KX
        t.rect(x, y, x + w, 256, c, k)
        t.rect(lado, y, x + w, 256, c, k * .70)
        t.rect(x, y, x + w, y + 2, c, k * 1.24)                      # pretil
        t.rect(x, y + 2, x + w, y + 3, c, k * .72)
        if r.random() < .3:                                          # muro de tabique o block sin aplanar
            for p in np.arange(y + 4.6, 256, 3):
                t.rect(x, p, lado, p + .9, c, k * .84)
        for a in range(xp + 1, lp - 2, int(r.integers(3, 6))):
            if r.random() < .85:
                t.rect(a * KX - 1, y + 4.4, a * KX + 7, y + 11.4, c, k * 1.2)
                on = r.random() < .34
                t.vent.append((a, int(round(y + 5)), 2, 5, rgb(LUCES[r.integers(0, 4)]) * .96 if on else rgb('#3e4d59') * r.uniform(.85, 1.2), on))
        q = r.random()
        if q < .8:
            a = (xp + int(r.integers(1, max(2, wp - 4)))) * KX
            t.rect(a - 1.5, y - 1.6, a + 7.5, y, '#8d877c', .9)
            tinaco(t, a, y - 1.6, ['#26272b', '#26272b', '#b09a72'][r.integers(0, 3)], 2, 7)
        if q > .5 and wp > 9:                                        # cuarto de azotea
            a = (xp + int(r.integers(0, wp // 2))) * KX
            t.rect(a, y - 10, a + 15, y, c, k * .94)
            t.rect(a + 12, y - 10, a + 15, y, c, k * .68)
            t.rect(a - 1, y - 11.4, a + 16, y - 9.4, '#a9a397', k)
            t.rect(a + 3, y - 7, a + 6, y, '#4a3c34')
            t.vent.append((a // KX + 3, int(round(y - 7)), 1, 3, rgb('#46545f'), False))
        if r.random() < .55:
            antena(t, x + r.uniform(3, w - 6), y, r.uniform(12, 19), '#43474d')
        if r.random() < .42 and wp > 7:                              # varillas
            b = xp + int(r.choice([0, wp - 5]))
            for v in range(3):
                t.palo((b + v * 2) * KX, y - r.uniform(5, 9), y, '#7a4a30')
        if r.random() < .34 and wp > 12:                             # ropa tendida
            a = xp + wp // 3
            t.rect(a * KX, y - 7, (a + 8) * KX, y - 6, '#d9d6cc')
            for v in range(4):
                t.rect((a + v * 2) * KX, y - 6.4, (a + v * 2 + 1.7) * KX, y - r.uniform(1.4, 2.8), ['#d9d4c8', '#b8453e', '#4f6f9a', '#d9b24a', '#6a9a74', '#e8e4da'][r.integers(0, 6)], .95)
        xp += wp
    pal = ['#2f4429', '#456031', '#61803c', '#859f52']
    for _ in range(40):                                              # copas entre casas
        a, q = r.uniform(0, W), r.uniform(15, 27)
        for _ in range(r.integers(2, 5)):
            t.copa(a + r.normal(0, q * .5), HZ + r.uniform(-7, 5), q * r.uniform(.55, .85), q * r.uniform(.36, .52), pal, int(q * 5))
    for g in (74, 150, 209, 312):                                    # jacarandas
        for _ in range(4):
            t.copa(rumbo(g) * KX + r.normal(0, 10), HZ - r.uniform(1, 8), 15, 9, ['#5a4585', '#7a60a8', '#9c82c8', '#bfa8e0'], 90)
    for tramo in ((4, 15, 27), (84, 95), (176, 187, 199), (232, 243), (290, 300, 311)):   # postes con sus cables, solo en unos tramos
        postes = [rumbo(g) * KX for g in tramo]
        for a, b in zip(postes, postes[1:]):
            for yy, com in ((HZ - 25, 4), (HZ - 19, 5)):
                t.linea([(a + (b - a) * q / 16, yy + com * 4 * (q / 16) * (1 - q / 16)) for q in range(17)], 1.0, '#666b72')
        for a in postes:
            t.palo(a, HZ - 29, 256, '#8d867b')
            for q, g in ((HZ - 26, 8), (HZ - 20, 6)):
                t.rect(a + 1.5 - g, q, a + 1.5 + g, q + 1.8, '#6a665f')
            t.rect(a + 3, HZ - 16, a + 9, HZ - 9, '#7d8384')


def textura(t, sem, amp, manchas=.0, mancha='#6b6258'):
    """Capa dibujada -> flotante con grano de muro y mugre, para quitarle lo plano."""
    a = np.asarray(t.im, np.float32) / 255
    r = np.random.default_rng(sem)
    m = ruido(r, 640, 80, 2, w=W * S, h=H * S)
    g = ruido(r, 300, 22, 4, w=W * S, h=H * S)
    a[..., :3] *= (1 + amp * m + amp * .8 * g)[..., None]
    if manchas:
        q = suave(ruido(r, 460, 14, 3, w=W * S, h=H * S), .7, 2.2) * manchas
        a[..., :3] += (rgb(mancha) - a[..., :3]) * q[..., None]
    return np.clip(a, 0, 1)


def encima(a, b):
    """Compone b sobre a (alfa duro)."""
    k = b[..., 3:]
    a[..., :3] = a[..., :3] * (1 - k) + b[..., :3] * k
    a[..., 3] = np.maximum(a[..., 3], b[..., 3])


# rumbo en grados, renglón de la base, medio ancho y alto (en unidades). Las de renglón 95 a 126 son las que se ven caminando.
CUMULOS = [(9, 111, 118, 34), (31, 70, 180, 44), (48, 125, 60, 13), (71, 97, 160, 42), (98, 58, 160, 40), (118, 117, 74, 15), (164, 93, 140, 38), (187, 124, 78, 15),
           (208, 82, 175, 46), (231, 115, 96, 24), (251, 64, 150, 40), (269, 126, 66, 13), (289, 101, 165, 42), (313, 57, 150, 38), (332, 114, 104, 27), (351, 80, 130, 34)]


def nubes(sem=5):
    """Cúmulos de coliflor: bolas encimadas de atrás hacia adelante, cada una con su sol arriba a la izquierda; base plana y en sombra. Devuelve tono y alfa 0..1."""
    r = np.random.default_rng(sem)
    yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
    tono, alfa = np.full((H, W), .8, np.float32), np.zeros((H, W), np.float32)
    pelusa = ruido(r, 330, 34, 3, .6, w=W, h=H) * 1.5 + ruido(r, 110, 12, 2, .6, w=W, h=H) * 1.3      # orilla deshilachada

    def bola(x0, y0, R, base, alto, op=1.0, suelta=1.6, ax=1.0):
        x0 %= W
        a, b = int(max(0, y0 - R - 6)), int(min(H, y0 + R + 7))
        if b <= a:
            return
        col = np.arange(int(x0 - (R + 7) * ax), int(x0 + (R + 7) * ax + 1)) % W
        q = np.ix_(np.arange(a, b), col)
        dx, dy = ((xx[q] - x0 + W / 2) % W - W / 2) / ax, yy[q] - y0
        m = suave(-(np.hypot(dx, dy) + pelusa[q] * min(1.0, R / 12)), -R - suelta * .4, -R + suelta) * op
        m *= 1 - suave(yy[q] + pelusa[q] * .5, base - 1.5, base + 2.0)
        nx, ny = dx / R, dy / R
        nz = np.sqrt(np.clip(1 - nx * nx - ny * ny, 0, 1))
        t = .34 + .74 * np.clip(-.42 * nx - .72 * ny + .50 * nz, 0, 1) - .42 * np.clip(1 - (base - yy[q]) / (alto * .8), 0, 1) ** 1.5      # hacia la base, sombra azulada
        tono[q] += (t - tono[q]) * m
        alfa[q] = np.maximum(alfa[q], m)

    for g, base, an, al in CUMULOS:
        cx, lomos = rumbo(g) * KX, sorted((r.uniform(-.5, .5), r.uniform(.62, 1)) for _ in range(2 + (al > 30)))
        cima = lambda u: al * max(.30, max(k * math.exp(-((u - c) / .34) ** 2) for c, k in lomos)) * (1 - abs(u) ** 2.4 * .8)
        l, n = [], max(6, int(an / (al * .26)))
        for i in range(n + 1):                                       # cuerpo corrido, para que no se vean bolas sueltas
            u = 2 * i / n - 1
            R = cima(u) * .56
            if R > 4.2:                                              # las puntas delgadas quedaban como hilera de puntos
                l.append((base - R * .55, cx + u * an, R))
        for _ in range(int(8 + an * al / 330)):                      # borbotones de la cima
            u = float(np.clip(r.normal(0, .40), -.8, .8))
            t = cima(u)
            R = max(3.6, t * r.uniform(.24, .42))
            l.append((base - max(R * .6, t * r.uniform(.45, 1.0) - R), cx + u * an, R))
        for y0, x0, R in sorted(l):
            bola(x0, y0, R, base, al)
        for lado in (-1, 1):                                         # jirones tendidos a los lados
            bola(cx + lado * an * r.uniform(1.12, 1.3), base - r.uniform(1, al * .2), r.uniform(1.8, 3), base + 3, al, .6, 2.4, 5)
    for k in range(18):                                              # fumarola del Popocatépetl, que se va de lado
        t = k / 17
        bola(C_POPO - 4 + 128 * t ** 1.2 + r.normal(0, 2), 131 - 25 * t ** .7 + r.normal(0, 1.2), 3.2 + 6.5 * t, 400, 60, .9 - .45 * t, 2.5, 1.3)
    k = lambda q: q.reshape(H, WP, KX).mean(2)
    velo = ruido(r, 10, 20, 4, .55, w=WP, h=H)                       # velo ralo de cirros
    yp = np.arange(H, dtype=np.float32)[:, None]
    q = np.maximum(k(alfa), np.clip(.09 * velo - .08, 0, .16) * suave(yp, 8, 40) * (1 - suave(yp, 100, 150)))
    return np.clip(k(desenfoque(tono, 1, True)), 0, 1), np.clip(q, 0, 1) * suave(yp, 1, 9)


def pinta_cielo(arte=''):
    ruta = os.path.join(arte, 'cielo_dia.png') if arte else ''
    if ruta and os.path.exists(ruta):
        return cielo_de_arte(ruta)
    a, techo = montes()
    fal, med, cer = Tira(70), Tira(77), Tira(78)
    faldas(fal, techo)
    ciudad(med)
    azoteas(cer)
    y = np.arange(H * S, dtype=np.float32)[:, None] / S

    def bruma(q, col, k, y0, y1):
        q[..., :3] += (rgb(col) - q[..., :3]) * (k * suave(y, y0, y1))[..., None]
    bruma(a, '#c2c3c1', .40, 184, 234)                               # la nata gris de siempre al pie de los cerros
    f = textura(fal, 1, .05)
    bruma(f, '#aeb9bd', .28, 150, 232)
    encima(a, f)
    m = textura(med, 2, .035, .30)
    bruma(m, '#b8c0c3', .20, 200, 236)
    encima(a, m)
    q = textura(cer, 3, .040, .34, '#4f463c')
    bruma(q, '#b4c0c6', .13, 180, 200)
    encima(a, q)
    bruma(a, '#eaf2f6', .92, HZ + 3, 254)                            # visto desde lo alto, el pie se pierde en la niebla del juego
    k = lambda q: q.reshape(H, S, WP, S * KX, *q.shape[2:]).mean((1, 3))
    al = k(a[..., 3])
    c = k(a[..., :3] * a[..., 3:]) / np.maximum(al, 1e-3)[..., None]
    op = al >= .5
    # enfoque suave entre opacos, con vuelta a los lados
    p = np.pad(c * op[..., None], ((1, 1), (0, 0), (0, 0)), 'edge')
    q = np.pad(op.astype(np.float32), ((1, 1), (0, 0)), 'edge')
    num = sum(np.roll(p, dx, 1)[1 + dy:1 + dy + H] for dy in (-1, 0, 1) for dx in (-1, 0, 1))
    den = sum(np.roll(q, dx, 1)[1 + dy:1 + dy + H] for dy in (-1, 0, 1) for dx in (-1, 0, 1))
    c = np.clip(c + .55 * (c - num / np.maximum(den, 1)[..., None]), 0, 1)
    alfa = np.where(op, 255, 0).astype(np.uint8)
    capa = lambda t: np.asarray(t.im, np.float32) / 255
    cer_, med_ = capa(cer), capa(med)
    tapa_c = k(cer_[..., 3]) > .12                                   # el primer término tapa ventanas de atrás
    tapa_m = tapa_c | (k(med_[..., 3]) > .12)
    verde = lambda q: (q[..., 1] > q[..., 0] + .03) & (q[..., 1] > q[..., 2] + .05) | (q[..., 2] > q[..., 1] + .12) & (q[..., 0] > q[..., 1] + .05)
    hoja = lambda q: verde(q) | np.roll(verde(q), 1, 1) & np.roll(verde(q), -1, 1)   # sobre los árboles no van ventanas
    pie = (1 - .92 * suave(np.arange(H, dtype=np.float32), HZ + 3, 254))
    for lista, tapa in ((fal.vent, tapa_m), (med.vent, tapa_c | hoja(k(med_[..., :3]))), (cer.vent, hoja(k(cer_[..., :3])))):
        for x, y_, w, h, col, on in lista:
            if tapa[min(H - 1, y_):min(H, y_ + h), x % WP:min(WP, x % WP + w)].any() or y_ + h > HZ + 8:
                continue                                             # ventana medio tapada o bajo el suelo: mejor ninguna
            for yy in range(y_, y_ + h):
                for xx in range(x, x + w):
                    if op[yy, xx % WP]:
                        c[yy, xx % WP] = rgb('#eaf2f6') + (np.asarray(col) - rgb('#eaf2f6')) * pie[yy]
                        alfa[yy, xx % WP] = VIDRIO if on else 255
    nt, na = nubes()
    trama = np.tile(np.array([[0, .5], [.75, .25]]), (H // 2, WP // 2)) - .375
    al8 = (np.round(na * 16 + trama * .9) * 16).clip(0, 250).astype(np.uint8)
    al8[al8 == 192] = 208                                            # de 178 a 204 el juego cree que es ventana y la enciende
    nt = np.round(np.clip(nt, 0, 1) * 6 + trama * .8) / 6            # siete tonos con tramado
    cielo = ~op
    c[cielo] = (rgb(NUBE_SOMBRA) + (rgb('#ffffff') - rgb(NUBE_SOMBRA)) * np.clip(nt, 0, 1)[..., None])[cielo]
    alfa[cielo] = al8[cielo]
    return entinta(c, alfa)


def entinta(c, alfa):
    """Paleta corta en rejilla de 15 bits: 176 colores para lo sólido, 12 para ventanas y 7 tonos de nube."""
    c = rellena(c, alfa, 3)
    out = np.dstack([cuantiza(c, .6), alfa])
    for m, n in ((alfa == 255, 176), (alfa == VIDRIO, 12)):
        if m.any():
            q = Image.fromarray(out[m][None, :, :3])
            pal = q.quantize(n, Image.MEDIANCUT, kmeans=3)
            out[m, :3] = cuantiza(np.asarray(pal.convert('RGB'), np.float32) / 255, 0)[0]
    m = (alfa > 0) & (alfa != VIDRIO) & (alfa != 255)
    k = rgb(NUBE_SOMBRA)
    g = np.round(np.clip((c[m].min(-1) - k[0]) / (1 - k[0]), 0, 1) * 6) / 6
    out[m, :3] = cuantiza((k + (rgb('#ffffff') - k) * g[:, None])[None], 0)[0]
    out[alfa == 0, :3] = (222, 230, 238)
    return out


def _crece_hacia(m, abre):
    """Inunda la máscara m hacia sus vecinos (con vuelta a los lados) mientras `abre` lo permita."""
    pasos = [(1, 0), (-1, 0), (1, 1), (-1, 1)]
    for _ in range(4 * H):
        antes = m.sum()
        for (d, e), ok in zip(pasos, abre(pasos)):
            q = np.roll(m, d, e)
            if e == 0:
                q[0 if d == 1 else -1] = False
            m |= q & ok
        if m.sum() == antes:
            return m
    return m


def cielo_de_arte(ruta):
    """Panorama hecho a mano. Se repite las veces que haga falta para que en el juego no salga estirado, se vacía el cielo
    (crece desde arriba por pasos suaves) y las nubes quedan translúcidas."""
    im = Image.open(ruta).convert('RGB')
    w, h = im.size
    veces = max(1, round(6.22 * h / w))                              # 360 x 29 grados = 12.4 a 1; se usa la mitad de abajo del cuadro
    alto = min(h, round(w * veces / 12.44))
    uno = im.crop((0, h - alto, w, h))
    im = Image.new('RGB', (w * veces, alto))
    for k in range(veces):
        im.paste(uno, (k * w, 0))
    im = im.resize((WP, H), Image.BOX if w * veces >= 2 * WP else Image.LANCZOS)
    c = np.asarray(im, np.float32) / 255
    # color del cielo por renglón: mediana arriba; más abajo, donde ya estorban los cerros, recta ajustada
    med = np.median(c, axis=1)
    y = np.arange(H, dtype=np.float32)
    n = int(H * .42)
    fila = np.stack([np.polyval(np.polyfit(y[:n], med[:n, k], 1), y) for k in range(3)], 1)
    fila[:n] = med[:n]
    lejos = np.abs(c - fila[:, None]).max(-1)
    cielo = np.zeros((H, WP), bool)
    cielo[0] = True
    abre = [(np.abs(c - np.roll(c, d, e)).max(-1) < .045) & (lejos < .30) for d, e in ((1, 0), (-1, 0), (1, 1), (-1, 1))]
    cielo = _crece_hacia(cielo, lambda p: abre)
    solido = np.zeros((H, WP), bool)                                 # lo que queda y toca el piso; las motas sueltas se van
    solido[-1] = True
    solido = _crece_hacia(solido, lambda p: [~cielo] * 4)
    # la orilla trae revuelto el azul del cielo: toma el color sólido de abajo
    for _ in range(2):
        orilla = solido & ~np.roll(solido, 1, 0)
        orilla[0] = False
        c = np.where(orilla[..., None], np.roll(c, -1, 0), c)
        dentro = solido & ~orilla
        c[orilla] = (np.roll(c, -1, 0) * np.roll(dentro, -1, 0)[..., None] + c * ~np.roll(dentro, -1, 0)[..., None])[orilla]
    claro = c.min(-1) - fila.min(-1)[:, None]
    nube = np.clip((claro - .03) * 2.6, 0, 1) * ~solido * (y < H * .62)[:, None]
    alfa = np.where(solido, 255, (nube * 16).round() * 10).clip(0, 255).astype(np.uint8)
    alfa[~solido] = np.minimum(alfa[~solido], 160)
    out = np.dstack([cuantiza(c, .6), alfa])
    out[alfa == 0, :3] = (222, 230, 238)
    return out


if __name__ == '__main__':
    AQUI = os.path.dirname(os.path.abspath(__file__))
    Image.fromarray(pinta_cielo()).save(os.path.join(AQUI, 'salida', 'cielo.png'))
