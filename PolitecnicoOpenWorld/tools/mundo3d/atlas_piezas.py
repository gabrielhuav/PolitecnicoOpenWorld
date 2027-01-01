# Piezas que comparten fachadas, objetos y campus: muros, ventanas, rejas, toldos, rótulos, mercancía, macetas.
import numpy as np
from atlas_base import *


def muro(l, col, sucio=1.0, cae=1.7, fondo='#b3a58f', piso=True, manchas=1.0):
    """Muro aplanado y pintado: tono irregular, escurrimientos, pintura caída y mugre junto al piso."""
    l.c[:] = rgb(col)
    l.tono(1 + .035 * l.ruido(4, oct=4) + .025 * l.ruido(60, oct=2))
    l.tinte(rgb(col) * .72, suave(l.ruido(14, 3, oct=4), .8, 2.6) * .5 * manchas)
    l.tinte(mez(col, '#ffffff', .35), suave(l.ruido(5, oct=4), 1.0, 2.4) * .4)
    if cae < 3:
        m = l.ruido(7, oct=5) - cae
        q = suave(m, 0, .15)
        l.tinte(fondo, q * .9)
        l.tinte(rgb(col) * .55, np.clip(1 - abs(m - .03) * 7, 0, 1) * .45)
        l.z -= q * 2
    l.z += l.ruido(40, oct=3) * .3
    if piso:
        mugre(l, sucio)


def mugre(l, k=1.0, alto=26):
    y = l.coords()[1]
    m = suave(y + 7 * l.ruido(9, 2, oct=4), l.h - alto, l.h + 5)
    l.tinte('#5d4f3f', m * .62 * k)


def guardapolvo(l, y, col, op=1.0):
    """Franja pintada abajo del muro con orilla temblorosa."""
    yy = l.coords()[1] + l.ruido(6, 2, oct=3) * .35
    m = suave(yy, y - .3, y + .3)
    l.tinte(rgb(col), m * op * .94)
    l.tono(1 + .04 * l.ruido(30, oct=3), m)
    l.z += m * .8


def luna(w, h, rng, claro=1.0, cortina=None, noche=False):
    """Imagen de un vidrio: azul gris oscuro, reflejo diagonal suave y, si se pide, cortina."""
    y, x = np.mgrid[0:h, 0:w].astype(np.float32)
    v = y / max(h, 1)
    a, b = rgb('#5b7183') * claro, rgb('#2e3b48') * claro
    c = a + (b - a) * suave(v, 0, 1)[..., None]
    if cortina is not None:
        pl = .82 + .18 * np.sin(x * 2 * np.pi / (S * 2.6) + rng.uniform(0, 6))
        k = rgb(cortina) * .8 * pl[..., None]
        ab = np.abs(x / max(w, 1) - .5) * 2
        m = suave(ab + .1 * v, .30, .36) * .78
        c = c + (k - c) * m[..., None]
    d = (x * .9 + y * .75) / S
    q0 = rng.uniform(0, 18)
    r = np.exp(-(((d - q0) % 34 - 9) / 3.4) ** 2) * .42 + np.exp(-(((d - q0) % 34 - 17) / 1.3) ** 2) * .3
    c = c + (rgb('#b9cbd6') - c) * r[..., None]
    c *= 1 + .05 * ruido(rng, 6, oct=2, w=w, h=h)[..., None] if min(w, h) > 24 else 1
    return np.clip(c, 0, 1).astype(np.float32)


def vidrio(l, x0, y0, x1, y1, z=-8, claro=1.0, cortina=None, enciende=True):
    X0, Y0, X1, Y1 = [int(round(v * S)) for v in (x0, y0, x1, y1)]
    w, h = max(2, X1 - X0), max(2, Y1 - Y0)
    l.sello(np.ones((h, w), np.float32), X0, Y0, luna(w, h, l.rng, claro, cortina), z=z, vidrio=1.0 if enciende else 0.0)


def ventana(l, x0, y0, x1, y1, marco='#9aa0a0', hojas=2, cruz=0, g=1.3, hondo=9, repisa='#b7ad9c', cortina=None, claro=1.0, jamba=None):
    """Ventana remetida: vano oscuro, vidrio que enciende, marco con hojas y repisa."""
    l.rect(x0 - 1.3, y0 - 1.3, x1 + 1.3, y1 + 1.3, jamba or '#8f8676', z=1.5, bisel=.6)
    l.rect(x0, y0, x1, y1, '#23262a', z=-hondo)
    vidrio(l, x0, y0, x1, y1, -hondo, claro, cortina)
    zm = -hondo + 5
    for i in range(hojas + 1):
        x = x0 + (x1 - x0 - g) * i / hojas
        l.rect(x, y0, x + g, y1, marco, z=zm, bisel=.4)
    for i in range(cruz + 2):
        y = y0 + (y1 - y0 - g) * i / (cruz + 1)
        l.rect(x0, y, x1, y + g, marco, z=zm, bisel=.4)
    if repisa:
        l.rect(x0 - 2.5, y1 + .6, x1 + 2.5, y1 + 3.4, repisa, z=9, bisel=.8)
        escurre(l, x0, x1, y1 + 3.4, 12)


def escurre(l, x0, x1, y, largo, col='#5f5546', op=.32, n=None):
    """Chorreaduras de lluvia bajo repisas y rótulos."""
    for _ in range(n or max(2, int((x1 - x0) / 5))):
        x, h, w = l.rng.uniform(x0, x1), l.rng.uniform(.3, 1) * largo, l.rng.uniform(.5, 1.6)
        l.poli([(x - w, y), (x + w, y), (x + w * .4, y + h), (x - w * .3, y + h)], col, op=op * l.rng.uniform(.4, 1), alfa=None, vidrio=None)


def reja(l, x0, y0, x1, y1, col='#1d1c1e', paso=4.2, g=.85, z=7, tr=(0, 1), rombos=0, puntas=False):
    """Herrería: barrotes con sombra sobre lo que hay detrás."""
    n = max(1, int(round((x1 - x0) / paso)))
    for i in range(n + 1):
        x = x0 + (x1 - x0 - g) * i / n
        l.rect(x, y0, x + g, y1, col, z=z, bisel=.3)
        if puntas:
            l.poli([(x - .8, y0), (x + g + .8, y0), (x + g / 2, y0 - 3.2)], col, z=z)
    for t in tr:
        y = y0 + (y1 - y0 - 1.1) * t
        l.rect(x0, y, x1, y + 1.1, col, z=z + 1, bisel=.3)
    if rombos:
        y = y0 + (y1 - y0) * rombos
        for i in range(n):
            a, b = x0 + (x1 - x0) * i / n + g / 2, x0 + (x1 - x0) * (i + 1) / n + g / 2
            l.linea([(a, y), ((a + b) / 2, y - 3), (b, y), ((a + b) / 2, y + 3), (a, y)], .75, col, z=z + 1)


def tablero(l, x0, y0, x1, y1, col, marco=None, z=8, sucio=.5, g=1.2):
    """Tablero de rótulo de lámina pintada."""
    l.rect(x0, y0, x1, y1, marco or rgb(col) * .6, z=z, bisel=.8)
    X0, Y0, X1, Y1 = [int(round(v * S)) for v in (x0 + g, y0 + g, x1 - g, y1 - g)]
    h, w = Y1 - Y0, X1 - X0
    n1 = ruido(l.rng, 5, 2, 4, w=w, h=h) if min(w, h) > 16 else 0
    n2 = ruido(l.rng, 16, 2, 3, w=w, h=h) if min(w, h) > 16 else 0
    im = np.broadcast_to(rgb(col), (h, w, 3)) * np.asarray(1 + .045 * n1, np.float32)[..., None]
    im = im + (rgb(col) * .6 - im) * np.asarray(suave(n2, .7, 2.4) * sucio, np.float32)[..., None]
    l.sello(np.ones((h, w), np.float32), X0, Y0, im.astype(np.float32), z=z + .6)


def toldo(l, x0, x1, y0, y1, cols=('#c8352b', '#ece4d2'), n=11, feston=3.4, z0=9, z1=26):
    """Toldo de lona a rayas con olanes; sale hacia abajo y da sombra."""
    H, W = int((y1 - y0 + feston) * S), int((x1 - x0) * S)
    y, x = np.mgrid[0:H, 0:W].astype(np.float32)
    x, y = x / S, y / S
    p = (x1 - x0) / n
    u = (x % p) / p
    alto = (y1 - y0) + feston * np.sqrt(np.clip(1 - (u * 2 - 1) ** 2, 0, 1))
    m = (y < alto).astype(np.float32)
    i = (np.floor(x / p).astype(int)) % 2
    c = np.where(i[..., None] == 0, rgb(cols[0]), rgb(cols[1]))
    f = np.clip(y / (y1 - y0), 0, 1)
    c = c * (1.06 - .13 * f - .22 * (y > (y1 - y0 - .4)))[..., None]
    c = c * (1 + .05 * ruido(l.rng, 4, 2, 4, w=W, h=H))[..., None]
    c = c + (rgb('#6f6250') - c) * (suave(ruido(l.rng, 9, 3, 3, w=W, h=H), .8, 2.4) * .4)[..., None]
    c *= (1 - .10 * np.exp(-((u - .02) * 9) ** 2))[..., None]
    l.sello(m, x0 * S, y0 * S, c.astype(np.float32), zmapa=(z0 + (z1 - z0) * f).astype(np.float32))


def cortina(l, x0, y0, x1, y1, col='#9a9b97', paso=5.2, z=-5):
    """Cortina metálica enrollable cerrada."""
    H, W = int((y1 - y0) * S), int((x1 - x0) * S)
    y = np.mgrid[0:H, 0:W][0].astype(np.float32) / S
    f = (y % paso) / paso
    c = np.broadcast_to(rgb(col), (H, W, 3)) * (1 + .04 * ruido(l.rng, 4, 4, 3, w=W, h=H))[..., None]
    c = c + (rgb(col) * .55 - c) * (suave(ruido(l.rng, 10, 2, 4, w=W, h=H), .7, 2.4) * .5)[..., None]
    c = c * (1 - .42 * (f > .84))[..., None]
    zz = z + np.where(f < .84, np.sin(np.clip(f / .84, 0, 1) * np.pi) * 3.6, -1.5)
    l.sello(np.ones((H, W), np.float32), x0 * S, y0 * S, c.astype(np.float32), zmapa=zz.astype(np.float32))


def interior(l, x0, y0, x1, y1, arriba='#5a4a3a', abajo='#2b231d', z=-16):
    """Hueco de local: oscuro al fondo, con algo de luz arriba."""
    H, W = int(round((y1 - y0) * S)), int(round((x1 - x0) * S))
    v = np.linspace(0, 1, H)[:, None]
    c = rgb(arriba) + (rgb(abajo) - rgb(arriba)) * v[..., None]
    c = np.broadcast_to(c, (H, W, 3)) * (1 + .07 * ruido(l.rng, 5, 4, 3, w=W, h=H))[..., None]
    l.sello(np.ones((H, W), np.float32), x0 * S, y0 * S, c.astype(np.float32), z=z)


def alumbra(l, x0, y0, x1, y1, hondo=-9):
    """Local abierto: de noche se enciende (alfa 191) lo que queda mas al fondo que `hondo`; mostrador y muebles de enfrente siguen opacos."""
    q = np.s_[int(y0 * S):int(y1 * S), int(x0 * S):int(x1 * S)]
    l.v[q] = np.where(l.z[q] < hondo, 1, l.v[q])


VIVOS = ['#d8402f', '#e8b52c', '#3f7fb5', '#4f9a4e', '#e8e0cc', '#d9772b', '#7a4a93', '#c9365f', '#45a5a0', '#f0d25a', '#8f3b2c', '#2f5f9e']


def repisas(l, x0, y0, x1, y1, n=3, col='#8a7355', z=-13, pal=VIVOS, tipos='clb', luz_=1.0):
    """Repisas con mercancía de colores (latas, cajas, bolsas)."""
    r = l.rng
    paso = (y1 - y0) / n
    for k in range(n):
        yb = y0 + paso * (k + 1) - 1.2
        x = x0 + .4
        while x < x1 - 1.5:
            t = r.choice(list(tipos))
            w = r.uniform(2.2, 4.4) if t != 'l' else r.uniform(2.2, 3)
            w = min(w, x1 - x)
            h = paso * r.uniform(.5, .8)
            c = rgb(pal[r.integers(0, len(pal))]) * r.uniform(.72, 1.0) * luz_
            rep = 1 if t == 'b' else r.integers(1, 4)
            for _ in range(rep):
                if x + w > x1:
                    break
                l.rect(x, yb - h, x + w - .3, yb, c, z=z, bisel=.5, var=.05)
                l.rect(x + .2, yb - h * .62, x + w - .5, yb - h * .3, mez(c, '#fff4dc', .62), z=z + .3)
                x += w
            x += r.uniform(0, .8)
        l.rect(x0, yb, x1, yb + 1.2, rgb(col) * luz_, z=z + 5, bisel=.4)


def fruta(l, x0, y0, x1, y1, col, r=1.7, z=2):
    """Montón de fruta: bolas con brillo dentro de un rectángulo."""
    g = l.rng
    y = y1
    while y > y0:
        x = x0 + r * g.uniform(.6, 1)
        while x < x1 - r * .4:
            c = rgb(col) * g.uniform(.82, 1.12)
            l.elipse(x, y, r, r, np.clip(c, 0, 1), z=z)
            l.elipse(x, y, r, r, None, bola=True, dz=5)
            l.elipse(x - r * .3, y - r * .35, r * .3, None, mez(c, '#ffffff', .65), op=.8)
            x += r * g.uniform(1.5, 1.9)
        y -= r * 1.35


def huacal(l, x0, y0, x1, y1, col, madera='#b98d5a', r=1.7, z=6):
    """Huacal de madera con fruta."""
    fruta(l, x0 + .8, y0, x1 - .8, y0 + (y1 - y0) * .42, col, r, z)
    a = y0 + (y1 - y0) * .34
    l.rect(x0, a, x1, y1, '#3c2a1b', z=z - 2)
    for k in range(3):
        h = (y1 - a) / 3
        l.rect(x0, a + k * h, x1, a + k * h + h * .68, madera, z=z + 3, bisel=.4, var=.07)
    for x in (x0, x1 - 1.7):
        l.rect(x, a - .4, x + 1.7, y1, mez(madera, '#5a3c22', .25), z=z + 5, bisel=.4)


def botella(l, x, yb, h, col, z=-6):
    w = h * .32
    l.rect(x - w / 2, yb - h * .66, x + w / 2, yb, col, z=z, bisel=.5)
    l.rect(x - w * .22, yb - h, x + w * .22, yb - h * .6, rgb(col) * .9, z=z)
    l.rect(x - w / 2, yb - h * .46, x + w / 2, yb - h * .22, mez(col, '#ffffff', .7), z=z)
    l.rect(x - w * .25, yb - h, x + w * .25, yb - h * .9, '#e9e2d0', z=z)


def refri(l, x0, y0, x1, y1, col='#c9332b', z=5):
    """Refrigerador de refrescos sin marca, con vidrio que enciende."""
    l.rect(x0, y0, x1, y1, '#e6e0d2', z=z, bisel=.8)
    hc = (y1 - y0) * .16
    l.rect(x0 + .8, y0 + .8, x1 - .8, y0 + hc, col, z=z + 1, bisel=.4)
    l.linea([(x0 + 2, y0 + hc * .75), ((x0 + x1) / 2, y0 + hc * .35), (x1 - 2, y0 + hc * .6)], .9, '#f3ead6', z=z + 1)
    a, b, c, d = x0 + 1.8, y0 + hc + 1.4, x1 - 1.8, y1 - 5
    l.rect(a, b, c, d, '#33444f', z=z - 6, vidrio=1.0)
    n = max(2, int((d - b) / 10))
    pal = ['#a02a22', '#d97a24', '#3f8d47', '#e0b93a', '#7b2c22', '#c2487a', '#cfd7d4']
    for k in range(n):
        yb = b + (d - b) * (k + 1) / n - .8
        m = max(2, int((c - a) / 3.1))
        for i in range(m):
            q = l.rng.integers(0, len(pal))
            botella(l, a + (c - a) * (i + .5) / m, yb, (d - b) / n * .82, pal[q], z=z - 5)
        l.rect(a, yb, c, yb + .7, '#c6cccb', z=z - 4)
    # el vidrio cubre todo el hueco y se marca como tal
    A, B, C, D = [int(round(v * S)) for v in (a, b, c, d)]
    g = luna(C - A, D - B, l.rng, 1.25)
    l.sello(np.ones((D - B, C - A), np.float32), A, B, g, op=.26, alfa=1)
    l.v[B:D, A:C] = 1
    l.rect(c + .3, b + 6, c + 1.1, b + 18, '#8a8d8c', z=z + 3)
    l.rect(x0 + 1.5, y1 - 3.6, x1 - 1.5, y1 - 1.2, '#4a4642', z=z + .5)


def maceta(l, x, yb, w=7, h=6, col='#b5583a', flor='#d6336c', planta='#4f7a38', alto=8, z=9):
    """Maceta de barro con mata y flores."""
    r = l.rng
    for _ in range(int(w * alto * .9)):
        a, q = r.uniform(-1, 1), r.uniform(0, 1)
        c = rgb(planta) * r.uniform(.6, 1.35)
        l.elipse(x + a * w * .62 * (1 - q * .35), yb - h - q * alto + 1, r.uniform(.6, 1.2), r.uniform(.4, .8), np.clip(c, 0, 1), rot=r.uniform(0, 180), z=z + 1 + r.uniform(0, 2))
    if flor:
        for _ in range(int(w * .9)):
            a, q = r.uniform(-1, 1), r.uniform(.25, 1)
            l.elipse(x + a * w * .6, yb - h - q * alto + 1, .85, None, rgb(flor) * r.uniform(.85, 1.15), z=z + 4, bola=True)
    l.poli([(x - w * .5, yb - h), (x + w * .5, yb - h), (x + w * .36, yb), (x - w * .36, yb)], col, z=z + 2)
    l.rect(x - w * .56, yb - h - .4, x + w * .56, yb - h + 1.2, mez(col, '#ffffff', .1), z=z + 4, bisel=.4)


def llanta(l, x, y, r, z=6, rin='#6d6a66', hueco=True):
    """Llanta vista de frente."""
    l.elipse(x, y, r, None, '#34322f', z=z)
    for q, c in ((.94, '#3f3d3a'), (.80, '#2b2927'), (.74, '#45423e')):
        l.elipse(x, y, r * q, None, c, z=z + (3 if q > .8 else 2))
    l.elipse(x, y, r * .52, None, '#15130f' if hueco else rin, z=z - 5 if hueco else z + 2)


def puerta(l, x0, y0, x1, y1, col, tableros=3, z=-6, chapa='#d8c06a'):
    l.rect(x0 - 1.4, y0 - 1.4, x1 + 1.4, y1, rgb(col) * .7, z=1, bisel=.5)
    l.rect(x0, y0, x1, y1, col, z=z)
    h = (y1 - y0) / tableros
    for k in range(tableros):
        l.rect(x0 + 2, y0 + k * h + 1.6, x1 - 2, y0 + (k + 1) * h - 1.6, rgb(col) * .9, z=z + 3, bisel=1.2)
    l.elipse(x1 - 2, (y0 + y1) / 2 + 3, .9, None, chapa, z=z + 5)


def resplandor(l, x, y, r, col='#ffd98a', k=.5):
    """Luz suave alrededor de un foco (se apaga hacia la orilla, sin aro)."""
    X, Y = l.coords()
    l.tinte(col, np.clip(1 - np.hypot(X - x, Y - y) / r, 0, 1) ** 1.6 * k)


def foco(l, x, y0, y):
    """Foco pelón colgando de su cable."""
    l.linea([(x, y0), (x, y - 1.4)], .5, '#221e1a', z=-4)
    resplandor(l, x, y, 9)
    l.elipse(x, y, 1.5, None, '#fff3c4', z=-2, vidrio=1.0)           # de noche prende


def papel(l, x, y, w, h, col='#efe8d6', lineas=3, rot=0, tinta='#4a4a55', z=None):
    """Hoja pegada con renglones ilegibles."""
    z = l.z[min(l.H - 1, max(0, int(y * S))), min(l.W - 1, max(0, int(x * S)))] + 1.2 if z is None else z
    l.rect(x, y, x + w, y + h, col, z=z, var=.03)
    for i in range(lineas):
        yy = y + h * (i + 1) / (lineas + 1) - .3
        l.rect(x + w * .15, yy, x + w * l.rng.uniform(.6, .88), yy + .6, tinta, op=.7, z=z)


def banqueta_pie(l, y=122, col='#a79d8c'):
    """Escalón de concreto al pie del local."""
    l.rect(0, y, 128, 128, col, z=7)
    l.tono(1 + .05 * l.ruido(50, oct=2), suave(l.coords()[1], y, y + .1))
    l.rect(0, y, 128, y + .9, mez(col, '#ffffff', .3), z=8)
