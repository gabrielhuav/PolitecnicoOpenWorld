"""Importa el Titán del Bienestar v2 (hojas por bloque generadas con fondo cian #00FFFF).

Fuente:   newSFAssets/TitanBienestar_v2/B01.png ... B19.png
Plantilla: newSFAssets/TitanBienestar_v2/plantilla_titan_v1.json  (JSON del Titán anterior:
           da los nombres de animaciones, tiempos, cajas de golpe y eventos de proyectil)
Salida:   app/src/main/assets/STREETFIGHTER/IMAGES/TitanBienestar.webp (+ _half.webp)
          app/src/main/assets/STREETFIGHTER/DATA/titan_bienestar.json
          newSFAssets/TitanBienestar_v2/revision_importacion.png (hoja para revisar a ojo)

La duración de cada animación y el momento en que pega cada ataque se conservan del Titán
anterior: los dibujos nuevos se reparten sobre la misma línea de tiempo, alineando el cuadro
de impacto nuevo (ANCHORS) con el cuadro de impacto viejo.
"""
from pathlib import Path
import json
import re
import sys

import numpy as np
from PIL import Image, ImageFilter
from scipy import ndimage

PROJECT = Path(__file__).resolve().parents[1]
SOURCE = PROJECT.parent / "newSFAssets/TitanBienestar_v2"
ASSETS = PROJECT / "app/src/main/assets/STREETFIGHTER"
if len(sys.argv) > 2:  # uso: script.py <carpeta_fuente> <carpeta_assets>
    SOURCE, ASSETS = Path(sys.argv[1]), Path(sys.argv[2])

DENSITY = 2            # el atlas va al doble de resolución que el juego
GUARD_GAME_H = 100     # alto de la guardia en unidades del juego
PAD = 4                # separación entre sprites del atlas (evita sangrado al filtrar)

# prefijo -> (bloque, [filas], cuadros por fila, tipo, cuadro de referencia de escala)
# tipo: ground = pies en la línea de suelo de la fila; air = ancla en el borde inferior del cuadro
BODY = {
    "idle": (1, [0], [6], "ground", 0), "forwards": (1, [1], [8], "ground", 0),
    "backwards": (1, [2], [8], "ground", 0), "run": (1, [3], [8], "ground", None),
    "jump-start": (2, [0], [3], "ground", 0), "jump-up": (2, [1], [6], "air", None),
    "jump-roll": (2, [2], [6], "air", None), "jump-back": (2, [3], [6], "air", None),
    "jump-land": (3, [0], [3], "ground", -1), "crouch-entry": (3, [1], [3], "ground", None),
    "crouch": (3, [2], [4], "ground", None), "crouch-rise": (3, [3], [3], "ground", -1),
    "idle-turn": (4, [0], [5], "ground", -1), "crouch-turn": (4, [1], [5], "ground", None),
    "dash": (4, [2], [6], "ground", 0), "backdash": (4, [3], [6], "ground", 0),
    "light-punch": (5, [0], [5], "ground", 0), "med-punch": (5, [1], [6], "ground", 0),
    "heavy-punch": (5, [2], [7], "ground", 0), "overhead": (5, [3], [7], "ground", 0),
    "light-kick": (6, [0], [5], "ground", 0), "med-kick": (6, [1], [6], "ground", 0),
    "heavy-kick": (6, [2], [7], "ground", 0), "long-kick": (6, [3], [7], "ground", 0),
    "crouch-punch": (7, [0], [5], "ground", None), "crouch-kick": (7, [1], [6], "ground", None),
    "crouch-hp": (7, [2], [6], "ground", None), "sweep": (7, [3], [7], "ground", None),
    "air-punch": (8, [0], [5], "air", None), "air-kick": (8, [1], [5], "air", None),
    "block-high": (8, [2], [4], "ground", 0), "block-low": (8, [3], [4], "ground", None),
    "parry-high": (9, [0], [5], "ground", 0), "parry-low": (9, [1], [5], "ground", None),
    "counter": (9, [2], [6], "ground", 0), "taunt": (9, [3], [6], "ground", 0),
    "grab": (10, [0], [6], "ground", 0), "throw": (10, [1], [7], "ground", None),
    "throw-followthrough": (10, [2], [5], "ground", -1), "power-grab-charge": (10, [3], [6], "ground", 0),
    "power-grab": (11, [0], [7], "ground", 0), "power-throw": (11, [1], [8], "ground", None),
    "power-throw-release": (11, [2], [6], "ground", -1),
    "hit-face": (12, [0], [5], "ground", 0), "hit-stomach": (12, [1], [5], "ground", 0),
    "hurt-crouch": (12, [2], [5], "ground", None), "stun": (12, [3], [6], "ground", None),
    "fall": (13, [0], [7], "air", 0), "thrown": (13, [1], [8], "air", 0),
    "floor-reaction": (13, [2], [3], "ground", None), "getup": (13, [3], [8], "ground", -1),
    "special-light": (14, [0], [8], "ground", 0), "special-medium": (14, [1], [8], "ground", 0),
    "special": (14, [2, 3], [5, 5], "ground", 0),
    "super": (15, [0, 1], [6, 6], "ground", 0), "floral": (15, [2, 3], [5, 5], "ground", 0),
    "victory": (16, [0], [8], "ground", 0), "idle-relaxed": (16, [1], [6], "ground", None),
    "talk": (16, [2], [6], "ground", None),
}
# Bloques con menos de 4 filas ocupadas.
ROWS = {11: 3, 16: 3}
# Escala de filas sin cuadro de guardia: se usa la de otra fila del mismo bloque.
SCALE_FROM = {"run": "forwards", "jump-up": "jump-start", "jump-roll": "jump-start",
              "jump-back": "jump-start", "crouch-entry": "jump-land",
              "crouch": "jump-land", "crouch-turn": "idle-turn",
              "crouch-punch": "jump-land", "crouch-kick": "jump-land",
              "crouch-hp": "jump-land", "sweep": "jump-land", "air-punch": "block-high", "air-kick": "block-high",
              "block-low": "block-high", "parry-low": "parry-high", "throw": "grab",
              "power-throw": "power-grab", "hurt-crouch": "hit-face", "stun": "hit-face",
              "floor-reaction": "fall", "idle-relaxed": "victory", "talk": "victory"}

# efecto -> (bloque, [filas], cuadros, prefijo del cuerpo, primer cuadro del cuerpo,
#            ancla ("center"/"bottom"), dx, dy (unidades del juego), tamaño relativo, display)
FX = {
    "proj-fly": (17, [0], [6]), "proj-hit": (17, [1], [6]),
    "floral-arc": (17, [2], [6], "floral", 3, "center", 42, -58, 1.0, 1.5),
    "floral-burst": (17, [3], [6], "floral", 5, "bottom", 70, 2, 0.9, 1.5),
    "candle-crown": (18, [0], [5], "special-medium", 2, "bottom", 0, -108, 0.6, 1.5),
    "candle-petals": (18, [1], [6], "special-medium", 3, "center", 0, -52, 0.85, 1.5),
    "stomp-effect": (18, [2], [6], "special", 7, "center", 6, -2, 1.0, 1.5),
    "stomp-smoke": (18, [3], [6], "special", 7, "bottom", 6, 2, 0.8, 1.5),
    "alebrije-procession": (19, [0, 1], [4, 4], "super", 3, "bottom", None, 2, 1.0, 1.0),
    "super-impact": (19, [2], [6], "super", 7, "bottom", 100, 2, 1.0, 1.5),
    "super-petals": (19, [3], [6], "super", 7, "center", 80, -50, 1.0, 1.5),
}
PROJ_SIZE = 0.8
BODY_BLOCKS = set(range(1, 17))
UPWARD = {"crouch-hp"}

# Cuadro de impacto: (cuadro viejo, cuadro nuevo), ambos contando desde 1.
ANCHORS = {
    "light-punch": (5, 3), "med-punch": (4, 4), "heavy-punch": (5, 4), "overhead": (6, 5),
    "light-kick": (4, 3), "med-kick": (5, 4), "heavy-kick": (4, 4), "long-kick": (6, 4),
    "crouch-punch": (3, 3), "crouch-kick": (3, 4), "crouch-hp": (4, 4), "sweep": (4, 4),
    "air-punch": (3, 3), "air-kick": (3, 3), "grab": (6, 3), "power-grab": (11, 6),
    "power-throw": (9, 6), "counter": (6, 4), "special-light": (7, 6),
    "special-medium": (9, 6), "special": (12, 7), "floral": (5, 5), "super": (16, 7),
}
# Cuadros extra del cuerpo para que los efectos del pisotón terminen (repiten el último dibujo).
EXTEND = {"special": 12}


# ─────────────────────────────── recorte ───────────────────────────────
def load_mask(block):
    rgb = np.array(Image.open(SOURCE / f"B{block:02d}.png").convert("RGB")).astype(int)
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    background = (np.minimum(g, b) - r > 70) & (g > 140) & (b > 140)
    fg = ~background
    labels, count = ndimage.label(fg)
    if count:
        sizes = ndimage.sum(fg, labels, range(1, count + 1))
        keep = np.zeros(count + 1, bool)
        for i, (sl, size) in enumerate(zip(ndimage.find_objects(labels), sizes)):
            # Fuera motas y líneas de sombra bajo los pies (muy planas).
            keep[i + 1] = size >= 25 and (sl[0].stop - sl[0].start) > 4
        fg = keep[labels]
    return rgb, fg


def runs(occupied, wanted, density=None):
    idx = np.flatnonzero(occupied)
    out, start, prev = [], idx[0], idx[0]
    for i in idx[1:]:
        if i - prev > 2:
            out.append([start, prev + 1])
            start = i
        prev = i
    out.append([start, prev + 1])
    while len(out) > wanted:  # junta los huecos más chicos hasta tener los cuadros pedidos
        gaps = [out[i + 1][0] - out[i][1] for i in range(len(out) - 1)]
        k = int(np.argmin(gaps))
        out[k:k + 2] = [[out[k][0], out[k + 1][1]]]
    while len(out) < wanted and density is not None:
        # Dos cuadros que se tocan (un brazo estirado llega al vecino): parte el tramo más ancho
        # por la columna con menos tinta de su parte central.
        k = max(range(len(out)), key=lambda i: out[i][1] - out[i][0])
        x0, x1 = out[k]
        lo, hi = x0 + (x1 - x0) // 4, x1 - (x1 - x0) // 4
        cut = lo + int(np.argmin(density[lo:hi]))
        out[k:k + 1] = [[x0, cut], [cut, x1]]
    if len(out) != wanted:
        raise ValueError(f"se esperaban {wanted} tramos y hay {len(out)}")
    return out


_cache = {}


def cut_block(block):
    if block in _cache:
        return _cache[block]
    rgb, fg = load_mask(block)
    counts = {}
    for spec in list(BODY.values()) + list(FX.values()):
        if spec[0] == block:
            for row, n in zip(spec[1], spec[2]):
                counts[row] = n
    rows = runs(fg.any(1), ROWS.get(block, 4))
    result = {}
    for row, (y0, y1) in enumerate(rows):
        if row not in counts:
            continue
        cells = []
        for x0, x1 in runs(fg[y0:y1].any(0), counts[row], fg[y0:y1].sum(0)):
            m = fg[y0:y1, x0:x1]
            ys, xs = np.nonzero(m)
            if block in BODY_BLOCKS:
                # Solo el cuerpo: se descartan pedazos sueltos del cuadro vecino.
                lab, n = ndimage.label(ndimage.binary_dilation(m, iterations=2))
                if n > 1:
                    big = np.argmax(ndimage.sum(m, lab, range(1, n + 1))) + 1
                    m = m & (lab == big)
                    ys, xs = np.nonzero(m)
                    sub = np.zeros_like(fg)
                    sub[y0:y1, x0:x1] = m
                    fg_cell = sub
                else:
                    fg_cell = fg
            else:
                fg_cell = fg
            box = (x0 + xs.min(), y0 + ys.min(), x0 + xs.max() + 1, y0 + ys.max() + 1)
            cells.append([sprite(rgb, fg_cell, box), box[3]])
        # Línea de suelo de la fila: la mediana de los bordes inferiores. Cada cuadro guarda
        # cuánto queda por encima de ella (saltitos, pies levantados).
        ground = int(np.median([c[1] for c in cells]))
        result[row] = [(im, max(0, ground - bottom)) for im, bottom in cells]
    _cache[block] = result
    return result


def sprite(rgb, fg, box):
    x0, y0, x1, y1 = box
    sub = rgb[y0:y1, x0:x1].copy()
    alpha = fg[y0:y1, x0:x1].astype(np.uint8) * 255
    # Quita el halo cian del borde: píxeles del contorno con tinte cian se vuelven transparentes
    # y los que quedan se "descontaminan" bajando el verde/azul que trae la mezcla con el fondo.
    border = alpha > 0
    border &= ndimage.binary_dilation(alpha == 0, iterations=1)
    r, g, b = sub[..., 0], sub[..., 1], sub[..., 2]
    cyanish = (np.minimum(g, b) - r) > 35
    alpha[border & cyanish] = 0
    tint = (alpha > 0) & ((np.minimum(g, b) - r) > 15) & ndimage.binary_dilation(alpha == 0, iterations=2)
    cap = np.maximum(r, np.minimum(g, b) - 40)
    sub[..., 1] = np.where(tint, np.minimum(g, cap), g)
    sub[..., 2] = np.where(tint, np.minimum(b, cap + 30), b)
    img = np.dstack([np.clip(sub, 0, 255).astype(np.uint8), alpha])
    return Image.fromarray(img, "RGBA")


def frames_of(spec):
    block, rows = spec[0], spec[1]
    cut = cut_block(block)
    return [cell for row in rows for cell in cut[row]]


def resize(im, factor):
    w, h = max(1, round(im.width * factor)), max(1, round(im.height * factor))
    out = im.resize((w, h), Image.Resampling.LANCZOS)
    a = np.array(out)
    a[..., 3] = np.where(a[..., 3] < 40, 0, np.where(a[..., 3] > 200, 255, a[..., 3]))
    return Image.fromarray(a, "RGBA")


# ─────────────────────────────── construcción ───────────────────────────────
def build():
    template = json.loads((SOURCE / "plantilla_titan_v1.json").read_text(encoding="utf-8"))
    old_frames, old_anims = template["frames"], template["animations"]
    groups = {}
    for key in old_frames:
        groups.setdefault(re.sub(r"-\d+$", "", key), []).append(key)
    for keys in groups.values():
        keys.sort(key=lambda k: int(k.rsplit("-", 1)[1]) if k[-1].isdigit() else 0)

    cells = {p: frames_of(s) for p, s in BODY.items()}
    cells["jump-start/land"] = cells["jump-land"][:1]
    raw = {p: [im for im, _ in c] for p, c in cells.items()}
    guard_h = np.median([im.height for im in raw["idle"]])
    base = GUARD_GAME_H * DENSITY / guard_h

    def row_scale(prefix):
        ref = BODY[prefix][4] if prefix in BODY else None
        if ref is None:
            return row_scale(SCALE_FROM.get(prefix, "idle")) if prefix != "idle" else base
        return base * guard_h / raw[prefix][ref].height

    frames, tiles, new_keys = {}, {}, {}
    for prefix, images in raw.items():
        scale = row_scale("jump-land" if prefix == "jump-start/land" else prefix)
        kind = BODY.get(prefix, BODY["jump-land"])[3]
        resized = [resize(im, scale) for im in images]
        lift = [round(off * scale) for _, off in cells[prefix]]
        if prefix in EXTEND:
            resized += [resized[-1]] * (EXTEND[prefix] - len(resized))
            lift += [lift[-1]] * (EXTEND[prefix] - len(lift))
        keys = [prefix] if prefix == "jump-start/land" else [f"{prefix}-{i + 1}" for i in range(len(resized))]
        for key, im, up in zip(keys, resized, lift):
            a = np.asarray(im.getchannel("A"))
            band = a[int(im.height * 0.75):]
            support = np.flatnonzero((band > 100).sum(0) >= 2)
            ox = int(np.median(support)) if len(support) else im.width // 2
            # En el suelo, el ancla es la línea de suelo de la fila (un pie levantado no hunde el
            # cuerpo). En el aire, el borde inferior del dibujo (la física ya sube y baja).
            oy = im.height if kind == "air" else im.height + up
            tiles[key] = (im, ox, oy)
        new_keys[prefix] = keys

    # ── líneas de tiempo: los dibujos nuevos sobre los tiempos viejos ──
    def mapping(prefix):
        old = groups[prefix]
        new = new_keys[prefix]
        K, M = len(old), len(new)
        oa, na = ANCHORS.get(prefix, (1, 1))
        oa, na = oa - 1, na - 1

        def old_pos(j):  # posición vieja (float) del cuadro nuevo j
            if M == 1 or K == 1:
                return 0.0
            if j <= na:
                return 0 if na == 0 else j * oa / na
            return oa + (j - na) * (K - 1 - oa) / max(1, M - 1 - na)
        nearest_old = [min(K - 1, max(0, round(old_pos(j)))) for j in range(M)]
        assigned = [[] for _ in range(K)]
        for j, i in enumerate(nearest_old):
            assigned[i].append(new[j])
        for i in range(K):
            if not assigned[i]:  # cuadro viejo sin dibujo nuevo: usa el nuevo más cercano
                j = min(range(M), key=lambda j: abs(old_pos(j) - i))
                assigned[i] = [new[j]]
        return {old[i]: assigned[i] for i in range(K)}, nearest_old

    replacement, geometry_source = {}, {}
    for prefix in new_keys:
        repl, nearest = mapping(prefix)
        replacement.update(repl)
        for j, key in enumerate(new_keys[prefix]):
            geometry_source[key] = groups[prefix][nearest[j]]

    animations = {}
    step_index = {}
    for name, seq in old_anims.items():
        if name.startswith("fx:") or name in ("proj-fly", "proj-hit", "bonusPower1"):
            continue
        out, idx_map = [], []
        for i, (key, delay) in enumerate(seq):
            if key not in replacement:
                raise KeyError(f"{name}: {key} sin dibujo nuevo")
            poses = replacement[key]
            if i and key == seq[i - 1][0]:
                poses = poses[-1:]
            idx_map.append(len(out))
            if delay <= 0:
                for p in poses[:-1]:
                    out.append([p, 1])
                out.append([poses[-1], delay])
                continue
            ticks, rest = divmod(max(delay, len(poses)), len(poses))
            out.extend([[p, ticks + int(k < rest)] for k, p in enumerate(poses)])
        merged = []
        for key, delay in out:  # dibujo repetido seguido: un solo paso con la suma
            if merged and merged[-1][0] == key and merged[-1][1] > 0 and delay > 0:
                merged[-1][1] += delay
            else:
                merged.append([key, delay])
        animations[name] = merged
    # Ciclos parejos.
    animations["idle"] = [[k, 5] for k in new_keys["idle"]]
    animations["walkForwards"] = [[k, 4] for k in new_keys["forwards"]]
    animations["walkBackwards"] = [[k, 4] for k in new_keys["backwards"]]
    # Golpes recibidos leves/medios: el dibujo del golpe y la recuperación, con los tiempos viejos.
    for anim, prefix in (("hurtHead", "hit-face"), ("hurtBody", "hit-stomach")):
        f = new_keys[prefix]
        animations[anim + "Light"] = [[f[1], 7], [f[2], 8], [f[3], 8], [f[4], 5], [f[4], -1]]
        animations[anim + "Medium"] = [[f[1], 6], [f[2], 10], [f[3], 10], [f[4], 7], [f[4], -1]]
    animations["idleTurn"] = [[k, 2] for k in new_keys["idle-turn"]] + [[new_keys["idle-turn"][-1], -1]]
    animations["crouchTurn"] = [[k, 2] for k in new_keys["crouch-turn"]] + [[new_keys["crouch-turn"][-1], -1]]

    # ── geometría (cajas) ──
    def peak_box(prefix, old_box):
        """Caja de golpe medida sobre el dibujo de impacto: termina donde termina la extremidad."""
        im, ox, oy = tiles[f"{prefix}-{ANCHORS[prefix][1]}"]
        a = np.asarray(im.getchannel("A")) > 100
        hx, hy, hw, hh = old_box
        if prefix in UPWARD:  # gancho hacia arriba: la extremidad es el puño más alto
            rows = np.flatnonzero(a.any(1))
            top = rows.min()
            cols = np.flatnonzero(a[top:top + 8 * DENSITY].any(0))
            cx = (cols.mean() - ox) / DENSITY
            return [round(cx - hw / 2), round((top - oy) / DENSITY - hh * 0.3), hw, hh]
        cols = np.flatnonzero(a.any(0))
        reach = (cols.max() + 1 - ox) / DENSITY
        if reach <= 12:
            return old_box
        tip = a[:, max(0, cols.max() - 6 * DENSITY):cols.max() + 1]
        rows = np.flatnonzero(tip.any(1))
        cy = (rows.mean() - oy) / DENSITY
        return [round(reach + 2 - hw), round(cy - hh / 2), hw, hh]

    peak = {}
    for key, (im, ox, oy) in tiles.items():
        geo = {k: v for k, v in old_frames[geometry_source.get(key, key)].items()
               if k in ("push", "hurt", "hit")}
        geo = json.loads(json.dumps(geo))
        prefix = re.sub(r"-\d+$", "", key)
        if "hit" in geo and prefix in ANCHORS:
            if prefix not in peak:
                peak[prefix] = peak_box(prefix, geo["hit"])
            geo["hit"] = list(peak[prefix])  # toda la ventana activa usa la caja del impacto
        geo["pixelDensity"] = DENSITY
        frames[key] = geo

    # ── efectos superpuestos al cuerpo ──
    fx_tiles = {}
    for effect, spec in FX.items():
        images = [im for im, _ in frames_of(spec)]
        if effect.startswith("proj-"):
            factor = base / DENSITY * PROJ_SIZE
            keys = []
            for i, im in enumerate(images):
                im = resize(im, factor)
                key = f"{effect}-{i + 1}"
                fx_tiles[key] = (im, im.width // 2, im.height // 2)
                frames[key] = {}
                keys.append([key, 2 if effect == "proj-fly" else 3])
            animations[effect] = keys
            continue
        _, _, _, body, start, anchor, dx, dy, size, display = spec
        factor = base * size / display
        s = display / DENSITY  # unidades del juego por píxel del atlas
        for i, im in enumerate(images):
            im = resize(im, factor)
            key = f"fx-{effect}-{i + 1}"
            body_key = f"{body}-{start + i}"
            assert body_key in tiles, body_key
            ddx = dx if dx is not None else 10 + 100 * i / max(1, len(images) - 1)
            ox = im.width / 2 - ddx / s
            oy = (im.height if anchor == "bottom" else im.height / 2) - dy / s
            fx_tiles[key] = (im, round(ox), round(oy))
            frames[key] = {"push": [0, 0, 0, 0], "pixelDensity": DENSITY}
            animations.setdefault(f"fx:{body_key}", []).append([key, 1])

    # ── remate como poder extra (misma secuencia que el remate floral) ──
    bonus = []
    for i, key in enumerate(new_keys["floral"], 1):
        bkey = f"bonus-floral-{i}"
        frames[bkey] = json.loads(json.dumps(frames[key]))
        if i in (5, 6, 7):
            frames[bkey]["hit"] = [16, -82, 88, 66]
        tiles[bkey] = tiles[key]
        if f"fx:{key}" in animations:
            animations[f"fx:{bkey}"] = [s[:] for s in animations[f"fx:{key}"]]
        bonus.append([bkey, 2 if i <= 4 else 4])  # pega en el mismo tick que el remate viejo
    animations["bonusPower1"] = bonus + [[bonus[-1][0], -1]]

    # ── eventos de proyectil: apuntan al cuadro de lanzamiento nuevo ──
    events = json.loads(json.dumps(template["events"]))
    for strength, anim, prefix in (("light", "special1Light", "special-light"),
                                   ("medium", "special1Medium", "special-medium"),
                                   ("heavy", "special1Heavy", "special")):
        release = f"{prefix}-{ANCHORS[prefix][1]}"
        events["projectile"][strength]["frame"] = next(
            i for i, (k, _) in enumerate(animations[anim]) if k == release)

    # ── atlas ──
    all_tiles = {**tiles, **fx_tiles}
    unique = {}
    for key, (im, _, _) in all_tiles.items():
        unique.setdefault(id(im), im)
    order = sorted(unique.items(), key=lambda kv: -kv[1].height)
    width = 4096
    x = y = shelf = 0
    pos = {}
    for ident, im in order:
        w, h = im.width + PAD, im.height + PAD
        if x + w > width:
            x, y, shelf = 0, y + shelf, 0
        pos[ident] = (x + PAD // 2, y + PAD // 2)
        x += w
        shelf = max(shelf, h)
    height = y + shelf
    height += height % 2
    atlas = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    for ident, im in unique.items():
        atlas.alpha_composite(im, pos[ident])
    for key, (im, ox, oy) in all_tiles.items():
        px, py = pos[id(im)]
        frames.setdefault(key, {})
        frames[key]["src"] = [px, py, im.width, im.height]
        frames[key]["origin"] = [ox, oy]

    data = {"frames": frames, "animations": animations, "events": events,
            "uniformAtlasVersion": template.get("uniformAtlasVersion", 3)}
    # Toda animación debe apuntar a cuadros existentes.
    for name, seq in animations.items():
        for key, _ in seq:
            assert key in frames and "src" in frames[key], (name, key)

    (ASSETS / "IMAGES").mkdir(parents=True, exist_ok=True)
    (ASSETS / "DATA").mkdir(parents=True, exist_ok=True)
    atlas.save(ASSETS / "IMAGES/TitanBienestar.webp", lossless=True, method=6)
    atlas.resize((width // 2, height // 2), Image.Resampling.LANCZOS).save(
        ASSETS / "IMAGES/TitanBienestar_half.webp", lossless=True, method=6)
    (ASSETS / "DATA/titan_bienestar.json").write_text(
        json.dumps(data, separators=(",", ":")), encoding="utf-8")
    review(data, atlas)
    print(f"atlas {width}x{height}, {len(frames)} cuadros, {len(animations)} animaciones")


def review(data, atlas):
    """Hoja de revisión: cada animación en una fila, a tamaño de juego, con su línea de suelo."""
    names = ["idle", "walkForwards", "walkBackwards", "run", "jumpUp", "jumpForwards", "crouchDown",
             "idleTurn", "dashForward", "lightPunch", "mediumPunch", "heavyPunch", "lightKick",
             "mediumKick", "heavyKick", "longKick", "overhead", "crouchPunch", "crouchKick",
             "crouchHeavyPunch", "sweep", "airPunch", "airKick", "blockHigh", "parryHigh", "counter",
             "grab", "throw", "powerGrab", "powerThrow", "hurtHeadLight", "hurtBodyLight", "stun",
             "ko", "getUp", "special1Light", "special1Medium", "special1Heavy", "superArt",
             "bonusPower1", "victory", "taunt"]
    cell, scale = 150, 1
    rows = []
    for name in names:
        seq, seen = [], set()
        for key, _ in data["animations"].get(name, []):
            if key not in seen:
                seen.add(key)
                seq.append(key)
        rows.append((name, seq[:14]))
    sheet = Image.new("RGBA", (14 * cell, len(rows) * cell), (40, 40, 55, 255))
    for r, (name, seq) in enumerate(rows):
        base_y = r * cell + cell - 18
        for c, key in enumerate(seq):
            anchor_x = c * cell + cell // 2
            layers = [(key, 1.0)] + [(k, 1.5) for k, _ in data["animations"].get(f"fx:{key}", [])
                                     if not k.startswith("fx-alebrije")]
            layers += [(k, 1.0) for k, _ in data["animations"].get(f"fx:{key}", [])
                       if k.startswith("fx-alebrije")]
            for lk, disp in layers:
                f = data["frames"][lk]
                x, y, w, h = f["src"]
                d = f.get("pixelDensity", 1)
                im = atlas.crop((x, y, x + w, y + h))
                k = disp / d * scale
                im = im.resize((max(1, round(w * k)), max(1, round(h * k))), Image.Resampling.LANCZOS)
                sheet.alpha_composite(im, (round(anchor_x - f["origin"][0] * k),
                                           round(base_y - f["origin"][1] * k)))
            hit = data["frames"][key].get("hit")
            if hit:
                from PIL import ImageDraw
                ImageDraw.Draw(sheet).rectangle(
                    [anchor_x + hit[0], base_y + hit[1], anchor_x + hit[0] + hit[2], base_y + hit[1] + hit[3]],
                    outline=(255, 60, 60, 255))
        from PIL import ImageDraw
        draw = ImageDraw.Draw(sheet)
        draw.line([(0, base_y), (14 * cell, base_y)], fill=(90, 90, 110, 255))
        draw.text((4, r * cell + 2), name, fill=(255, 230, 120, 255))
    sheet.convert("RGB").save(SOURCE / "revision_importacion.png")


if __name__ == "__main__":
    build()
