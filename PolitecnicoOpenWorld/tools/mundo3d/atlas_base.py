# Pinceles del atlas PS1: lienzo a 4x con color + relieve, luz horneada, reducción con enfoque y cuantizado a 15 bits.
# Solo numpy y Pillow. Las medidas de dibujo van en píxeles FINALES (0..128); y crece hacia abajo.
import math
import zlib
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter

T, S = 128, 4            # celda final y sobremuestreo
N = T * S
VIDRIO = 191             # alfa del vidrio que se enciende de noche
BAYER = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]], np.float32) / 16 + 1 / 32
PINTORES = {}            # nombre de celda -> función que devuelve un Lienzo


def celda(nombre, **ops):
    def deco(fn):
        PINTORES[nombre] = (fn, ops)
        return fn
    return deco


def semilla(nombre):
    return zlib.crc32(nombre.encode())


def rgb(c):
    if isinstance(c, str):
        c = c.lstrip('#')
        return np.array([int(c[i:i + 2], 16) for i in (0, 2, 4)], np.float32) / 255
    return np.asarray(c, np.float32)


def mez(a, b, t):
    a, b = rgb(a), rgb(b)
    return a + (b - a) * t


def suave(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def _rampa(n, g):
    x = np.arange(n, dtype=np.float32) * g / n
    i = np.floor(x).astype(int)
    t = x - i
    return i % g, (i + 1) % g, t * t * (3 - 2 * t)


def ruido(rng, fx, fy=None, oct=4, pers=0.5, w=N, h=N):
    """Ruido fractal periódico (empalma en la celda), media 0 y desviación 1. fx, fy = ciclos por celda."""
    fy = fy or fx
    out, amp = np.zeros((h, w), np.float32), 1.0
    for o in range(oct):
        gx, gy = int(fx) << o, int(fy) << o
        if gx > w or gy > h:
            break
        g = rng.standard_normal((gy, gx)).astype(np.float32)
        ix, jx, tx = _rampa(w, gx)
        iy, jy, ty = _rampa(h, gy)
        f = g[:, ix] * (1 - tx) + g[:, jx] * tx
        out += amp * (f[iy] * (1 - ty)[:, None] + f[jy] * ty[:, None])
        amp *= pers
    out -= out.mean()
    return out / (out.std() + 1e-6)


def desenfoque(a, r, env=False):
    """Desenfoque de caja, dos pasadas (casi gaussiano)."""
    r = int(max(1, round(r)))
    a = a.astype(np.float32)
    for eje in (0, 1):
        for _ in range(2):
            p = np.pad(a, [((r + 1, r) if e == eje else (0, 0)) for e in range(a.ndim)], mode='wrap' if env else 'edge')
            cs = np.cumsum(p, axis=eje, dtype=np.float64)
            n = a.shape[eje]
            a = ((np.take(cs, np.arange(n) + 2 * r + 1, eje) - np.take(cs, np.arange(n), eje)) / (2 * r + 1)).astype(np.float32)
    return a


def remapa(a, dx, dy):
    """Desplaza la imagen con un campo (en px 4x); envuelve en los bordes."""
    H, W = a.shape[:2]
    yy, xx = np.mgrid[0:H, 0:W]
    return a[(yy + np.round(dy).astype(int)) % H, (xx + np.round(dx).astype(int)) % W]


# ── Letras ───────────────────────────────────────────────────────────────────
FUENTES = {
    'impact': ['impact.ttf', 'ariblk.ttf', 'arialbd.ttf', 'DejaVuSans-Bold.ttf'],
    'negra': ['ariblk.ttf', 'arialbd.ttf', 'DejaVuSans-Bold.ttf'],
    'angosta': ['ARIALNB.TTF', 'arialbd.ttf', 'DejaVuSans-Bold.ttf'],
    'recta': ['arialbd.ttf', 'DejaVuSans-Bold.ttf'],
    'libro': ['BOOKOSB.TTF', 'georgiab.ttf', 'DejaVuSerif-Bold.ttf'],
    'libroi': ['BOOKOSBI.TTF', 'georgiaz.ttf', 'DejaVuSerif-Bold.ttf'],
    'mano': ['comicbd.ttf', 'segoeprb.ttf', 'DejaVuSans-Bold.ttf'],
    'pincel': ['segoeprb.ttf', 'comicbd.ttf', 'DejaVuSans-Bold.ttf'],
    'script': ['segoescb.ttf', 'MTCORSVA.TTF', 'DejaVuSerif-Bold.ttf'],
    'gotica': ['GOTHICB.TTF', 'arialbd.ttf', 'DejaVuSans-Bold.ttf'],
    'treb': ['trebucbd.ttf', 'arialbd.ttf', 'DejaVuSans-Bold.ttf'],
}
_fc = {}


def fuente(nombre, tam):
    if (nombre, tam) not in _fc:
        f = None
        for n in FUENTES[nombre]:
            try:
                f = ImageFont.truetype(n, tam)
                break
            except OSError:
                continue
        _fc[(nombre, tam)] = f or ImageFont.load_default()
    return _fc[(nombre, tam)]


def masc_texto(txt, alto, ancho=None, f='impact', esp=0.0, rot=0, inclina=0.0):
    """Máscara 4x del texto ajustada a su tinta. alto, ancho en px finales; esp = separación extra (fracción del alto)."""
    tam = 120
    ft = fuente(f, tam)
    x, partes = 0, []
    for ch in txt:
        partes.append((x, ch))
        x += ft.getlength(ch) + esp * tam
    im = Image.new('L', (int(x) + 2 * tam, 3 * tam), 0)
    d = ImageDraw.Draw(im)
    for px, ch in partes:
        d.text((tam // 2 + px, tam // 2), ch, font=ft, fill=255)
    if inclina:
        im = im.transform(im.size, Image.AFFINE, (1, inclina, -inclina * im.height / 2, 0, 1, 0), Image.BILINEAR)
    im = im.crop(im.getbbox())
    H = max(1, int(round(alto * S)))
    W = max(1, int(round(ancho * S if ancho else im.width * H / im.height)))
    im = im.resize((W, H), Image.LANCZOS)
    if rot:
        im = im.rotate(rot, Image.BICUBIC, expand=True)
    return np.asarray(im, np.float32) / 255


def engorda(m, r):
    """Máscara dilatada r px 4x (con margen)."""
    r = int(round(r))
    if r <= 0:
        return m, 0
    p = np.pad(m, r + 1)
    im = Image.fromarray((p * 255).astype(np.uint8))
    im = im.filter(ImageFilter.MaxFilter(2 * r + 1)).filter(ImageFilter.GaussianBlur(0.8))
    return np.asarray(im, np.float32) / 255, r + 1


# Letra de píxeles para textos chicos: filas en octal (3x5) o hexadecimal (5x7).
_L3 = dict(zip('ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789$.-/: ', '25755 65656 34443 65556 74647 74644 34553 55755 72227 11152 55655 44447 57755 65555 75557 65644 25563 65655 34216 72222 55557 55552 55775 55255 55222 71247 75557 26227 61247 61216 55711 74616 34757 71222 75757 75716 36236 00002 00700 11244 02020 00000'.split()))
_L5 = dict(zip('ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789$.-/: Ñ', '''0E11111F111111 1E11111E11111E 0E11101010110E 1E11111111111E 1F10101E10101F 1F10101E101010 0E11101711110F 1111111F111111 0E04040404040E 0101010111110E 11121418141211 1010101010101F 111B1515111111 11191513111111
0E11111111110E 1E11111E101010 0E11111115120D 1E11111E141211 0F10100E01011E 1F040404040404 1111111111110E 11111111110A04 11111115151B11 11110A040A1111 11110A04040404 1F01020408101F
0E11131519110E 040C040404040E 0E11010608101F 1F01020601110E 02060A121F0202 1F101E0101110E 0608101E11110E 1F010204080808 0E11110E11110E 0E11110F01020C 040F140E051E04 0000000000 0C0C 0000001F000000 01020204080810 000C0C000C0C00 00000000000000 0D120011191513'''.replace('0000000000 0C0C', '00000000000C0C').split()))


def letra_px(txt, f=3, negrita=False):
    """Máscara booleana del texto a tamaño final. f = 3 (3x5) o 5 (5x7)."""
    t, an, al = (_L3, 3, 5) if f == 3 else (_L5, 5, 7)
    g = 1 if negrita else 0
    m = np.zeros((al, len(txt) * (an + 1 + g) - 1), bool)
    for k, ch in enumerate(txt):
        q = t[ch]
        for j in range(al):
            v = int(q[j]) if f == 3 else int(q[2 * j:2 * j + 2], 16)
            for i in range(an):
                if v >> (an - 1 - i) & 1:
                    x = k * (an + 1 + g) + i
                    m[j, x:x + 1 + g] = True
    return m


class Lienzo:
    """Color (0..1), relieve `z` en px 4x, alfa y máscara de vidrio. Todo a 4x."""

    def __init__(s, base='#808080', sem=1, hueco=False, tile=False, w=T, h=T):
        s.w, s.h, s.W, s.H = w, h, w * S, h * S
        s.rng = np.random.default_rng(sem)
        s.c = np.empty((s.H, s.W, 3), np.float32)
        s.c[:] = rgb(base)
        s.z = np.zeros((s.H, s.W), np.float32)
        s.a = np.full((s.H, s.W), 0.0 if hueco else 1.0, np.float32)
        s.v = np.zeros((s.H, s.W), np.float32)
        s.tile = tile
        s.post = []          # retoques a tamaño final: fn(rgb128, alfa128, vidrio128)

    def ruido(s, fx, fy=None, oct=4, pers=0.5):
        return ruido(s.rng, fx, fy, oct, pers, s.W, s.H)

    # ── aplicar una máscara ──
    def sello(s, m, x, y, col=None, op=1.0, z=None, dz=None, alfa=1.0, vidrio=0.0, mz=None, borra=False, zmapa=None):
        """m = máscara 4x con esquina en (x, y) px 4x. col = color o imagen del tamaño de m. mz = rampa 0..1 del bisel; zmapa = relieve absoluto."""
        x, y = int(round(x)), int(round(y))
        for oy in ((-s.H, 0, s.H) if s.tile else (0,)):
            for ox in ((-s.W, 0, s.W) if s.tile else (0,)):
                s._sello(m, x + ox, y + oy, col, op, z, dz, alfa, vidrio, mz, borra, zmapa)

    def _sello(s, m, x, y, col, op, z, dz, alfa, vidrio, mz, borra, zmapa):
        H, W = m.shape
        x0, y0, x1, y1 = max(0, x), max(0, y), min(s.W, x + W), min(s.H, y + H)
        if x1 <= x0 or y1 <= y0:
            return
        q = np.s_[y0 - y:y1 - y, x0 - x:x1 - x]
        r = np.s_[y0:y1, x0:x1]
        m = m[q]
        if borra:
            s.a[r] *= 1 - m
            return
        k = m * op
        if col is not None:
            col = rgb(col)
            if col.ndim == 3:
                col = col[q]
            s.c[r] += (col - s.c[r]) * k[..., None]
        mz = m if mz is None else mz[q]
        if zmapa is not None:
            s.z[r] += (zmapa[q] - s.z[r]) * m
        elif z is not None:
            s.z[r] += (z - s.z[r]) * (m if mz is m else m * mz)
        if dz is not None:
            s.z[r] += dz * mz
        if alfa is not None:
            s.a[r] = np.maximum(s.a[r], m * alfa)
        if vidrio is not None and op >= 0.5:
            s.v[r] = s.v[r] * (1 - m) + vidrio * m

    # ── figuras (px finales) ──
    def rect(s, x0, y0, x1, y1, col=None, bisel=0, var=0, **k):
        X0, Y0, X1, Y1 = [int(round(v * S)) for v in (x0, y0, x1, y1)]
        w, h = max(1, X1 - X0), max(1, Y1 - Y0)
        m = np.ones((h, w), np.float32)
        if bisel:
            b = bisel * S
            ex = np.minimum(np.arange(w) + 1, np.arange(w)[::-1] + 1) / b
            ey = np.minimum(np.arange(h) + 1, np.arange(h)[::-1] + 1) / b
            k['mz'] = np.clip(np.minimum(ex[None], ey[:, None]), 0, 1).astype(np.float32)
        s.sello(m, X0, Y0, s._varia(col, var), **k)

    def _varia(s, col, var):
        if col is None or not var:
            return col
        return np.clip(rgb(col) * (1 + var * s.rng.standard_normal()), 0, 1)

    def poli(s, pts, col=None, var=0, **k):
        p = np.asarray(pts, float) * S
        x0, y0 = np.floor(p.min(0)).astype(int) - 1
        x1, y1 = np.ceil(p.max(0)).astype(int) + 2
        im = Image.new('L', (int(x1 - x0), int(y1 - y0)), 0)
        ImageDraw.Draw(im).polygon([(a - x0, b - y0) for a, b in p], fill=255)
        s.sello(np.asarray(im, np.float32) / 255, x0, y0, s._varia(col, var), **k)

    def elipse(s, cx, cy, rx, ry=None, col=None, var=0, bola=False, rot=0, **k):
        ry = rx if ry is None else ry
        cx, cy, rx, ry = cx * S, cy * S, max(rx * S, .6), max(ry * S, .6)
        R = max(rx, ry) if rot else None
        ax, ay = (R or rx), (R or ry)
        x0, y0 = int(math.floor(cx - ax)) - 1, int(math.floor(cy - ay)) - 1
        x1, y1 = int(math.ceil(cx + ax)) + 2, int(math.ceil(cy + ay)) + 2
        yy, xx = np.mgrid[y0:y1, x0:x1].astype(np.float32)
        dx, dy = xx + .5 - cx, yy + .5 - cy
        if rot:
            a = math.radians(rot)
            dx, dy = dx * math.cos(a) + dy * math.sin(a), -dx * math.sin(a) + dy * math.cos(a)
        d = (dx / rx) ** 2 + (dy / ry) ** 2
        m = np.clip((1 - np.sqrt(d)) * min(rx, ry) + .5, 0, 1)
        if bola:
            k['mz'] = np.sqrt(np.clip(1 - d, 0, 1))
        s.sello(m, x0, y0, s._varia(col, var), **k)

    def linea(s, pts, ancho=1, col='#202020', **k):
        p = np.asarray(pts, float) * S
        g = max(1, int(round(ancho * S)))
        x0, y0 = np.floor(p.min(0)).astype(int) - g - 1
        x1, y1 = np.ceil(p.max(0)).astype(int) + g + 2
        im = Image.new('L', (int(x1 - x0), int(y1 - y0)), 0)
        d = ImageDraw.Draw(im)
        q = [(a - x0, b - y0) for a, b in p]
        d.line(q, fill=255, width=g, joint='curve')
        if g > 3:
            for a, b in q:
                d.ellipse([a - g / 2 + .5, b - g / 2 + .5, a + g / 2 - .5, b + g / 2 - .5], fill=255)
        s.sello(np.asarray(im, np.float32) / 255, x0, y0, col, **k)

    def texto(s, cx, cy, txt, alto, col='#ffffff', ancho=None, f='impact', borde=None, sombra=None, esp=0.0, rot=0, inclina=0.0, col2=None, ancla='c', **k):
        """Rótulo centrado en (cx, cy). borde = (color, px); sombra = (color, dx, dy); col2 = color de la mitad de abajo."""
        m = masc_texto(txt, alto, ancho, f, esp, rot, inclina)
        x = cx * S - (m.shape[1] / 2 if ancla == 'c' else 0 if ancla == 'i' else m.shape[1])
        y = cy * S - m.shape[0] / 2
        g, r = engorda(m, borde[1] * S) if borde else (m, 0)
        if sombra:
            s.sello(g, x - r + sombra[1] * S, y - r + sombra[2] * S, sombra[0], alfa=k.get('alfa', 1.0))
        if borde:
            s.sello(g, x - r, y - r, borde[0], alfa=k.get('alfa', 1.0))
        if col2 is not None:
            t = suave(np.linspace(0, 1, m.shape[0]), .35, .65)[:, None, None]
            col = np.broadcast_to(rgb(col) * (1 - t) + rgb(col2) * t, m.shape + (3,)).astype(np.float32)
        s.sello(m, x, y, col, **k)

    def letra(s, cx, cy, txt, col, f=3, negrita=False, sombra=None):
        """Texto de píxeles nítido, centrado en (cx, cy); se pinta ya reducido, después de la luz."""
        m = letra_px(txt, f, negrita)
        x, y = int(round(cx - m.shape[1] / 2)), int(round(cy - m.shape[0] / 2))

        def pon(c, a, v):
            for dx, dy, q in ((1, 1, sombra), (0, 0, col)):
                if q is None:
                    continue
                jj, ii = np.nonzero(m)
                jj, ii = jj + y + dy, ii + x + dx
                ok = (jj >= 0) & (jj < c.shape[0]) & (ii >= 0) & (ii < c.shape[1])
                c[jj[ok], ii[ok]] = rgb(q)
            return c, a, v
        s.post.append(pon)

    # ── efectos de superficie ──
    def tono(s, f, m=None):
        """Multiplica el color por f (mapa o escalar) dentro de la máscara m."""
        f = np.asarray(f, np.float32)
        if m is not None:
            f = 1 + (f - 1) * m
        s.c *= f[..., None] if f.ndim == 2 else f

    def tinte(s, col, m):
        """Mezcla hacia un color con un mapa 0..1."""
        s.c += (rgb(col) - s.c) * np.clip(m, 0, 1)[..., None]

    def ondula(s, amp=0.5, f=5):
        """Irregularidad a mano: desplaza todo lo pintado hasta ahora."""
        dx, dy = s.ruido(f, oct=2) * amp * S * .5, s.ruido(f, oct=2) * amp * S * .5
        s.c, s.z, s.a, s.v = [remapa(q, dx, dy) for q in (s.c, s.z, s.a, s.v)]

    def coords(s):
        y, x = np.mgrid[0:s.H, 0:s.W].astype(np.float32)
        return (x + .5) / S, (y + .5) / S

    def luz(s, fuerza=1.0, sombra=0.42, ao=0.45, largo=26, pend=0.9, r_ao=7, env=True, suav=3.0):
        """Luz de arriba a la izquierda sobre el relieve: caras, sombra arrojada y oclusión."""
        z = s.z
        dx = (np.roll(z, -1, 1) - np.roll(z, 1, 1)) * .5
        dy = (np.roll(z, -1, 0) - np.roll(z, 1, 0)) * .5
        if not env:
            dx[:, 0] = dx[:, -1] = 0
            dy[0] = dy[-1] = 0
        lam = np.clip(1 + fuerza * (0.16 * dx + 0.24 * dy), .5, 1.45)
        som = np.zeros_like(z)
        if sombra:
            zp = z if env else z
            for t in range(1, largo + 1):
                tx, ty = int(round(t * .55)), int(round(t * .85))
                q = np.roll(zp, (ty, tx), (0, 1))
                if not env:
                    q[:ty] = z[:ty]
                    q[:, :tx] = z[:, :tx]
                som = np.maximum(som, q - z - t * pend)
            lam *= 1 - sombra * np.clip(som / suav, 0, 1)
        if ao:
            lam *= 1 - ao * np.clip((desenfoque(z, r_ao, env) - z) / 6, 0, 1)
        lam = np.maximum(lam, .42)
        lam += (np.maximum(lam, .86) - lam) * .6 * s.v               # el vidrio no se debe quedar negro tras la reja
        s.c *= lam[..., None]
        np.clip(s.c, 0, 1.2, s.c)

    # ── reducción a 128 ──
    def reduce(s, enfoque=0.9, grano=0.010, env=False, suelta_alfa=False):
        k = lambda q: q.reshape(s.h, S, s.w, S, *q.shape[2:]).mean((1, 3))
        a = k(s.a)
        c = k(s.c * s.a[..., None]) / np.maximum(a, 1e-3)[..., None]
        v = k(s.v)
        op = (a >= .5).astype(np.float32) if not suelta_alfa else (a > .02).astype(np.float32)
        # enfoque: máscara de desenfoque 3x3 solo entre píxeles opacos
        modo = 'wrap' if env else 'edge'
        ker = [(dy, dx, w) for dy, wy in ((-1, 1), (0, 2), (1, 1)) for dx, wx in ((-1, 1), (0, 2), (1, 1)) for w in (wy * wx,)]
        pc, po = np.pad(c * op[..., None], ((1, 1), (1, 1), (0, 0)), modo), np.pad(op, 1, modo)
        num, den = np.zeros_like(c), np.zeros_like(op)
        for dy, dx, w in ker:
            num += w * pc[1 + dy:1 + dy + s.h, 1 + dx:1 + dx + s.w]
            den += w * po[1 + dy:1 + dy + s.h, 1 + dx:1 + dx + s.w]
        borr = num / np.maximum(den, 1e-3)[..., None]
        c = c + enfoque * (c - borr)
        if grano:
            g = s.rng.standard_normal((s.h, s.w)).astype(np.float32)
            c = c * (1 + grano * 1.6 * g[..., None]) + grano * .35 * s.rng.standard_normal((s.h, s.w, 3)).astype(np.float32)
        c = np.clip(c, 0, 1)
        vv = v >= .5
        for fn in s.post:
            c, a, vv = fn(c, a, vv)
        return np.clip(c, 0, 1), a, vv


def rellena(c, a, vueltas=6):
    """RGB bajo lo transparente: color del borde más cercano; lejos, el color medio del recorte."""
    op = a > 0
    if op.all() or not op.any():
        return c
    c, hecho = c.copy(), op.copy()
    borde = op & ~(np.roll(op, 1, 0) & np.roll(op, -1, 0) & np.roll(op, 1, 1) & np.roll(op, -1, 1))
    media = c[borde].mean(0) if borde.any() else c[op].mean(0)
    for _ in range(vueltas):
        num, den = np.zeros_like(c), np.zeros(c.shape[:2], np.float32)
        ph, pc = np.pad(hecho.astype(np.float32), 1), np.pad(c * hecho[..., None], ((1, 1), (1, 1), (0, 0)))
        for dy in (0, 1, 2):
            for dx in (0, 1, 2):
                num += pc[dy:dy + c.shape[0], dx:dx + c.shape[1]]
                den += ph[dy:dy + c.shape[0], dx:dx + c.shape[1]]
        nuevo = (~hecho) & (den > 0)
        c[nuevo] = num[nuevo] / den[nuevo][:, None]
        hecho |= nuevo
    c[~hecho] = media
    return c


def cuantiza(c, amp=0.7):
    """15 bits (5 por canal) con punteado ordenado 4x4; devuelve uint8."""
    H, W = c.shape[:2]
    b = np.tile(BAYER, (H // 4 + 1, W // 4 + 1))[:H, :W, None] - .5
    q = np.clip(np.round(c * 31 + b * amp), 0, 31).astype(np.int32)
    return ((q << 3) | (q >> 2)).astype(np.uint8)


PESO = np.array([1.0, 1.35, .8], np.float32)


def paletiza(c, al, colores=64, amp=8):
    """Paleta corta por celda (como los CLUT de la PS1), en rejilla de 15 bits y con punteado ordenado. Devuelve uint8."""
    H, W = c.shape[:2]
    op = al > 0
    px = np.clip(c[op] * 255, 0, 255).astype(np.uint8)
    u, n = np.unique(px >> 3, axis=0, return_counts=True)
    viv = (u.max(1).astype(int) - u.min(1)) / 31                     # los colores raros y vivos no se deben perder
    px = np.repeat((u << 3) | (u >> 2), np.ceil(n ** .55 * (1 + 1.5 * viv)).astype(int), axis=0)
    im = Image.fromarray(px.astype(np.uint8).reshape(1, -1, 3)).quantize(colores, method=Image.Quantize.MEDIANCUT, kmeans=4)
    pal = np.array(im.getpalette()[:colores * 3], np.float32).reshape(-1, 3)
    pal = np.unique(np.round(pal / 255 * 31), axis=0).astype(np.int32)
    b = (np.tile(BAYER, (H // 4 + 1, W // 4 + 1))[:H, :W, None] - .5) * amp
    d = (((c * 255 + b)[:, :, None, :] - (pal / 31 * 255)[None, None]) * PESO) ** 2
    return ((pal << 3) | (pal >> 2)).astype(np.uint8)[d.sum(-1).argmin(-1)]


def acaba(nombre, lz, ops):
    """Lienzo -> uint8 RGBA de 128x128 con alfa exacta 0/191/255 (o suave si ops.alfa_suave)."""
    env = ops.get('tile', False)
    suav = ops.get('alfa_suave', False)
    c, a, v = lz.reduce(ops.get('enfoque', .9), ops.get('grano', .010), env, suav)
    if suav:
        al = np.clip(np.round(a * 255), 0, 255).astype(np.uint8)
        al[al == VIDRIO] = VIDRIO - 1                    # 191 queda reservado para las ventanas
        return np.dstack([cuantiza(rellena(c, al), 0), al])
    al = np.where(a >= ops.get('corte', .5), 255, 0).astype(np.uint8)
    al[(al > 0) & v] = VIDRIO
    return np.dstack([paletiza(rellena(c, al), al, ops.get('colores', 64), ops.get('punteado', 5)), al])
