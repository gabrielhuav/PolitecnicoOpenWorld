"""Recorta la hoja de la IMPRESORA del bonus stage y la empaqueta como atlas WebP + JSON.

Entrada : newSFAssets/BonusStages/Impresora/Impresora_01_Estados.(jpeg|jpg|png)  (raiz del REPO)
Salida  : app/src/main/assets/STREETFIGHTER/IMAGES/BonusImpresora.webp
          app/src/main/assets/STREETFIGHTER/DATA/bonus_impresora.json
          tools/_contact_sheets/bonus_impresora_contact.png   (QA visual, NO va al APK)

Solo usa Pillow (no hace falta numpy). Uso, desde PolitecnicoOpenWorld/:
    python3 tools/slice_sf_bonus_props.py            # recorta y empaqueta
    python3 tools/slice_sf_bonus_props.py --list     # dry-run: solo cuenta celdas

Tambien procesa las hojas de la PINATA (`pinata`: 4 estados + 2 mitades rotas) y sus DULCES (`dulces`:
14 dulces + 4 confetis) con un detector de celdas generico (componentes conectados de lo que NO es el verde de
fondo; sirve con o sin paneles). Uso:  python3 tools/slice_sf_bonus_props.py [--list] [impresora|pinata|dulces|costal|examen|all]

Hechos de la hoja entregada (ver docs del bonus stage): es JPEG; las celdas son un verde claro
(~#00FD02) sobre un fondo verde mas oscuro (~#01C501); trae 7 cuadros en `ESTADOS` (6 en la primera
fila + 1 variante suelta en la segunda) y 1 en `DESTRUIDA`. El verde interior del objeto (pantallita,
LED) NO se pierde: solo se vuelve transparente el verde CONECTADO al exterior (relleno por
inundacion desde las esquinas de cada celda), y se limpia el halo verde del borde.

Cuadros que se empaquetan: estado-1..estado-6 (reposo y 4 fases de dano) + destruida.
La variante suelta de la 2a fila NO se empaqueta.
"""
import json
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

HERE = Path(__file__).resolve().parent                 # .../PolitecnicoOpenWorld/tools
PROJECT = HERE.parent                                  # .../PolitecnicoOpenWorld (proyecto Android)
REPO = PROJECT.parent                                  # raiz del repo
SRC_DIR = REPO / "newSFAssets" / "BonusStages" / "Impresora"
ASSETS = PROJECT / "app" / "src" / "main" / "assets" / "STREETFIGHTER"
OUT_ATLAS = ASSETS / "IMAGES" / "BonusImpresora.webp"
OUT_JSON = ASSETS / "DATA" / "bonus_impresora.json"
OUT_CONTACT = HERE / "_contact_sheets" / "bonus_impresora_contact.png"

TARGET_WIDTH = 260          # ancho (px de atlas) de la impresora intacta; en juego se dibuja a DRAW_SCALE
DRAW_SCALE = 0.5            # 260 * 0.5 = 130 px = SfBonusRules.targetBox(IMPRESORA).width
FLOOD_THRESH = 70           # tolerancia (suma |dR|+|dG|+|dB|) para el verde de fondo con ruido JPEG
MARKER = (255, 0, 255)      # color temporal del relleno; no existe en el arte
MIN_SPECK_PX = 100           # manchas sueltas menores a esto (px originales) son motas del generador
MIN_CONTENT_PX = 5000       # una celda con menos pixeles de objeto se considera vacia
ATLAS_PAD = 2

# (indice de fila, indice de columna) -> nombre del cuadro. None = se detecta pero no se empaqueta.
CELL_NAMES = {
    (0, 0): "estado-1", (0, 1): "estado-2", (0, 2): "estado-3",
    (0, 3): "estado-4", (0, 4): "estado-5", (0, 5): "estado-6",
    (1, 0): None,                     # variante intacta con raya roja: sin uso
    (2, 0): "destruida",
}


def find_source() -> Path:
    for ext in ("png", "jpeg", "jpg"):
        p = SRC_DIR / f"Impresora_01_Estados.{ext}"
        if p.exists():
            return p
    sys.exit(f"No encuentro Impresora_01_Estados.(png|jpeg|jpg) en {SRC_DIR}")


def light_green_mask(im: Image.Image) -> Image.Image:
    """255 donde el pixel es el verde CLARO de los paneles de las celdas (~#00FD02)."""
    r, g, bl = im.split()
    mr = r.point(lambda v: 255 if v < 60 else 0)
    mg = g.point(lambda v: 255 if v > 235 else 0)
    mb = bl.point(lambda v: 255 if v < 60 else 0)
    return ImageChops.multiply(ImageChops.multiply(mr, mg), mb)


def components(mask: Image.Image, step: int = 4, min_side: int = 40, thresh: int = 128):
    """Cajas (x0, y0, x1, y1) en px ORIGINALES de las regiones conectadas del mask.

    Se trabaja a 1/step de resolucion para que el etiquetado sea rapido. Cada PANEL de verde claro es
    una region (el verde oscuro que los separa los mantiene desconectados). Se usan los paneles y no
    el objeto porque el arte se sale de su panel y a veces toca al vecino. Los titulos amarillos no
    son verde claro y quedan fuera.
    """
    sw, sh = mask.width // step, mask.height // step
    small = mask.resize((sw, sh), Image.BOX).point(lambda v: 255 if v >= thresh else 0)
    data = small.tobytes()
    seen = bytearray(sw * sh)
    boxes = []
    for start in range(sw * sh):
        if not data[start] or seen[start]:
            continue
        stack = [start]
        seen[start] = 1
        x0 = x1 = start % sw
        y0 = y1 = start // sw
        while stack:
            i = stack.pop()
            x, y = i % sw, i // sw
            x0, x1, y0, y1 = min(x0, x), max(x1, x), min(y0, y), max(y1, y)
            for j, ok in ((i - 1, x > 0), (i + 1, x < sw - 1), (i - sw, y > 0), (i + sw, y < sh - 1)):
                if ok and data[j] and not seen[j]:
                    seen[j] = 1
                    stack.append(j)
        if x1 - x0 + 1 >= min_side and y1 - y0 + 1 >= min_side:
            boxes.append((x0 * step, y0 * step, (x1 + 1) * step, (y1 + 1) * step))
    return boxes


def merge_overlapping(boxes):
    """Une las cajas que se solapan: un objeto que toca los bordes puede partir su panel en trozos."""
    boxes = list(boxes)
    merged = True
    while merged:
        merged = False
        for i in range(len(boxes)):
            for j in range(i + 1, len(boxes)):
                a, b = boxes[i], boxes[j]
                if a[0] < b[2] and b[0] < a[2] and a[1] < b[3] and b[1] < a[3]:
                    boxes[i] = (min(a[0], b[0]), min(a[1], b[1]), max(a[2], b[2]), max(a[3], b[3]))
                    del boxes[j]
                    merged = True
                    break
            if merged:
                break
    return boxes


def detect_cells(im: Image.Image):
    """Devuelve [(fila, columna, (x0, y0, x1, y1))]: filas por cercania del borde superior."""
    boxes = sorted(merge_overlapping(components(light_green_mask(im))), key=lambda b: (b[1], b[0]))
    rows, cells = [], []
    for box in boxes:
        if not rows or box[1] - rows[-1][0] > 150:
            rows.append([box[1], []])
        rows[-1][1].append(box)
    for ri, (_top, row) in enumerate(rows):
        for ci, box in enumerate(sorted(row, key=lambda b: b[0])):
            cells.append((ri, ci, box))
    return cells


def drop_specks(alpha: Image.Image, min_area: int) -> int:
    """Pone alfa 0 en las manchas sueltas de menos de min_area px (motas del generador). Devuelve cuantas."""
    w, h = alpha.size
    data = bytearray(alpha.tobytes())
    seen = bytearray(w * h)
    dropped = 0
    for start in range(w * h):
        if not data[start] or seen[start]:
            continue
        stack, comp = [start], [start]
        seen[start] = 1
        while stack:
            i = stack.pop()
            x, y = i % w, i // w
            for j, ok in ((i - 1, x > 0), (i + 1, x < w - 1), (i - w, y > 0), (i + w, y < h - 1)):
                if ok and data[j] and not seen[j]:
                    seen[j] = 1
                    stack.append(j)
                    comp.append(j)
        if len(comp) < min_area:
            for i in comp:
                data[i] = 0
            dropped += 1
    alpha.frombytes(bytes(data))
    return dropped


def cut_out(cell: Image.Image, wide_key: bool = False, inset: int = 0):
    """Fondo verde -> transparente y limpieza del halo. El verde INTERIOR del objeto se conserva.

    1) Relleno por inundacion desde las esquinas: quita el fondo conectado al exterior.
    2) Clave de color global (r<45, g>180, b<45): quita tambien los parches de fondo ATRAPADOS entre
       cables o papeles. La pantallita y el LED son verdes mas apagados/azulados y no entran.
    3) Banda de 3 px junto a lo transparente: lo claramente verde sale; el resto pierde el tinte verde.
    4) Se descartan las motas sueltas (< MIN_SPECK_PX).
    Devuelve (RGBA recortado al contenido, nº de pixeles de objeto).

    `wide_key` (hojas de piñata/dulces): la clave de color global es mas ancha (g>=200, r<=130, b<=120 y verde
    dominante) para tambien quitar el verde CLARO de los paneles; `inset` > 0 agrega semillas del relleno
    dentro del recorte (a ese margen de las esquinas, solo si el pixel es verde) para limpiar el panel.
    """
    w, h = cell.size
    flooded = cell.copy()
    seeds = [(2, 2), (w - 3, 2), (2, h - 3), (w - 3, h - 3)]
    if inset > 0:
        # Varias profundidades: el panel puede traer un borde mas claro (~12 px) y una sola semilla caeria en el.
        for d in (inset, inset + 10, inset + 22, inset + 38):
            if 2 * d < min(w, h):
                seeds += [(d, d), (w - 1 - d, d), (d, h - 1 - d), (w - 1 - d, h - 1 - d)]
    for seed in seeds:
        sr, sg, sb = flooded.getpixel(seed)
        if (sr, sg, sb) == MARKER or not (sg > sr + 40 and sg > sb + 40):
            continue                    # ya relleno, o no es verde (podria ser el objeto): no se usa de semilla
        ImageDraw.floodfill(flooded, seed, MARKER, thresh=FLOOD_THRESH)

    fr, fg, fb = flooded.split()
    marker = ImageChops.multiply(
        ImageChops.multiply(fr.point(lambda v: 255 if v > 250 else 0), fg.point(lambda v: 255 if v < 5 else 0)),
        fb.point(lambda v: 255 if v > 250 else 0),
    )
    r, g, b = cell.split()
    if wide_key:
        key = ImageChops.multiply(
            ImageChops.multiply(r.point(lambda v: 255 if v <= 130 else 0), g.point(lambda v: 255 if v >= 200 else 0)),
            ImageChops.multiply(
                b.point(lambda v: 255 if v <= 120 else 0),
                ImageChops.multiply(
                    ImageChops.subtract(g, r).point(lambda v: 255 if v >= 90 else 0),
                    ImageChops.subtract(g, b).point(lambda v: 255 if v >= 90 else 0),
                ),
            ),
        )
    else:
        key = ImageChops.multiply(
            ImageChops.multiply(r.point(lambda v: 255 if v < 45 else 0), g.point(lambda v: 255 if v > 180 else 0)),
            b.point(lambda v: 255 if v < 45 else 0),
        )
    clear = ImageChops.lighter(marker, key)

    band = ImageChops.subtract(clear.filter(ImageFilter.MaxFilter(7)), clear)
    rgb = cell.copy()
    px = rgb.load()
    alpha = ImageChops.invert(clear)
    ap = alpha.load()
    bp = band.load()
    for y in range(h):
        for x in range(w):
            if not bp[x, y]:
                continue
            pr, pg, pb = px[x, y]
            if pg > max(pr, pb) + 25:
                ap[x, y] = 0                       # halo claramente verde: fuera
            elif pg > max(pr, pb):
                px[x, y] = (pr, max(pr, pb), pb)   # despill: le quita el tinte verde al borde
    drop_specks(alpha, MIN_SPECK_PX)
    content_px = alpha.tobytes().count(b"\xff")
    rgba = rgb.convert("RGBA")
    rgba.putalpha(alpha)
    bbox = alpha.point(lambda v: 255 if v > 0 else 0).getbbox()
    return (rgba.crop(bbox) if bbox else rgba), content_px


def pack(frames: dict):
    """Tira horizontal con un solo factor de escala; devuelve (atlas, json_frames)."""
    first = frames["estado-1"]
    factor = TARGET_WIDTH / first.width
    scaled = {}
    for name, im in frames.items():
        w = max(1, round(im.width * factor))
        h = max(1, round(im.height * factor))
        scaled[name] = im.convert("RGBa").resize((w, h), Image.LANCZOS).convert("RGBA")
    height = max(im.height for im in scaled.values())
    width = sum(im.width + ATLAS_PAD for im in scaled.values())
    atlas = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    out, x = {}, 0
    for name, im in scaled.items():
        atlas.paste(im, (x, 0))
        # Ancla: centro-abajo de la base de la impresora (centro del cuadro, borde inferior).
        out[name] = {"src": [x, 0, im.width, im.height], "origin": [im.width // 2, im.height]}
        x += im.width + ATLAS_PAD
    return atlas, out, factor


def contact_sheet(atlas: Image.Image, frames: dict, out_path: Path = OUT_CONTACT, cols: int = 4):
    cell_w = max(f["src"][2] for f in frames.values()) + 20
    cell_h = max(f["src"][3] for f in frames.values()) + 40
    rows = (len(frames) + cols - 1) // cols
    sheet = Image.new("RGB", (cols * cell_w, rows * cell_h), (60, 60, 70))
    d = ImageDraw.Draw(sheet)
    for i, (name, f) in enumerate(frames.items()):
        cx, cy = (i % cols) * cell_w, (i // cols) * cell_h
        x, y, w, h = f["src"]
        sheet.paste(atlas.crop((x, y, x + w, y + h)), (cx + 10, cy + 20), atlas.crop((x, y, x + w, y + h)))
        d.text((cx + 10, cy + 4), name, fill=(255, 255, 255))
    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)


def run_impresora(list_only: bool = False):
    src = find_source()
    im = Image.open(src).convert("RGB")
    cells = detect_cells(im)
    kept, cut, unnamed = {}, 0, []
    estados = 0
    for ri, ci, box in cells:
        pad = 14  # margen: recoge lo que se sale del panel; las esquinas siguen siendo fondo (semilla del relleno)
        padded = (max(0, box[0] - pad), max(0, box[1] - pad), min(im.width, box[2] + pad), min(im.height, box[3] + pad))
        rgba, content = cut_out(im.crop(padded))
        if content < MIN_CONTENT_PX:
            continue                                   # celda vacia
        if ri in (0, 1):
            estados += 1
        name = CELL_NAMES.get((ri, ci), "?")
        if name == "?":
            unnamed.append((ri, ci))
        elif name is not None:
            kept[name] = rgba
            cut += 1
    destruidas = sum(1 for (ri, _c, _b) in cells if ri == 2)
    print(f"Fuente: {src}")
    print(f"ESTADOS: {estados} celdas con contenido ({sum(1 for n in kept if n.startswith('estado'))} usadas), "
          f"DESTRUIDA: {destruidas}")
    if unnamed:
        print(f"AVISO: celdas con contenido sin nombre (fila, col): {unnamed}")
    missing = [n for n in [*(f"estado-{i}" for i in range(1, 7)), "destruida"] if n not in kept]
    if missing:
        sys.exit(f"FALTAN cuadros: {missing} (revisa la deteccion de celdas; no se empaqueta)")
    if list_only:
        return
    ordered = {n: kept[n] for n in [*(f"estado-{i}" for i in range(1, 7)), "destruida"]}
    atlas, frames, factor = pack(ordered)
    OUT_ATLAS.parent.mkdir(parents=True, exist_ok=True)
    OUT_JSON.parent.mkdir(parents=True, exist_ok=True)
    atlas.save(OUT_ATLAS, "WEBP", lossless=True)
    OUT_JSON.write_text(
        json.dumps({"drawScale": DRAW_SCALE, "frames": frames}, indent=2, ensure_ascii=False) + "\n",
        encoding="utf-8",
    )
    contact_sheet(atlas, frames)
    print(f"Factor de escala {factor:.4f}; atlas {atlas.width}x{atlas.height} -> {OUT_ATLAS}")
    print(f"JSON -> {OUT_JSON}")
    print(f"Hoja de contacto -> {OUT_CONTACT}")


# ── Hojas de la PINATA y de los DULCES (celdas por componentes de "no es el verde de fondo") ─────────────

BONUS_SRC = REPO / "newSFAssets" / "BonusStages"
PINATA_ESTADO_WIDTH = 180   # ancho (px de atlas) de estado-1; en juego se dibuja a 0.5 -> 90 px
DULCES_FACTOR = 0.2         # escala unica de dulces y confetis (un dulce ~44 px de atlas -> ~22 en juego)
COSTAL_HEIGHT = 220         # alto (px de atlas) del costal en reposo con su cadena; en juego 0.5 -> 110 px
EXAMEN_HOJA_WIDTH = 72      # ancho (px de atlas) de una hoja de examen; en juego 0.5 -> 36 px


def bg_mask(im: Image.Image) -> Image.Image:
    """255 donde el pixel es EXACTAMENTE el verde de fondo (~#00FF00); los paneles claros no entran."""
    r, g, b = im.split()
    return ImageChops.multiply(
        ImageChops.multiply(r.point(lambda v: 255 if v < 14 else 0), g.point(lambda v: 255 if v > 240 else 0)),
        b.point(lambda v: 255 if v < 16 else 0),
    )


def title_mask(im: Image.Image) -> Image.Image:
    """255 donde el pixel es el amarillo puro de los titulos de la hoja (no son arte)."""
    r, g, b = im.split()
    return ImageChops.multiply(
        ImageChops.multiply(r.point(lambda v: 255 if v > 240 else 0), g.point(lambda v: 255 if v > 240 else 0)),
        b.point(lambda v: 255 if v < 60 else 0),
    )


def free_cells(im: Image.Image, merge_gap: int, step: int = 4):
    """[(fila, columna, caja)] de las celdas de una hoja: regiones de lo que no es fondo ni titulo.

    `step` = reduccion del etiquetado (2 si hay lineas finas de fondo entre un encabezado y los paneles).
    `merge_gap` > 0 une trozos cercanos (dulces que caen junto a su piñata); con 0 los paneles contiguos
    quedan separados. Las celdas con un lado < 160 px (motas, restos de titulos) se descartan.
    """
    mask = ImageChops.invert(ImageChops.lighter(bg_mask(im), title_mask(im)))
    boxes = components(mask, step=step, min_side=1, thresh=16)
    if merge_gap > 0:
        grown = merge_overlapping([(b[0] - merge_gap, b[1] - merge_gap, b[2] + merge_gap, b[3] + merge_gap) for b in boxes])
        boxes = [(b[0] + merge_gap, b[1] + merge_gap, b[2] - merge_gap, b[3] - merge_gap) for b in grown]
    boxes = [b for b in boxes if b[2] - b[0] >= 160 and b[3] - b[1] >= 160]
    rows, cells = [], []
    for box in sorted(boxes, key=lambda b: (b[1], b[0])):
        if not rows or box[1] - rows[-1][0] > 150:
            rows.append([box[1], []])
        rows[-1][1].append(box)
    for ri, (_top, row) in enumerate(rows):
        for ci, box in enumerate(sorted(row, key=lambda b: b[0])):
            cells.append((ri, ci, box))
    return cells


def pack_generic(frames: dict, factor: float, origin_mode: dict):
    """Tira horizontal; `origin_mode[nombre]` = "top" (centro-arriba), "chain" (arriba, en la x del extremo superior
    del objeto: la punta de la cadena de un costal que se balancea) o "center" (centro del cuadro)."""
    scaled = {}
    for name, im in frames.items():
        w, h = max(1, round(im.width * factor)), max(1, round(im.height * factor))
        scaled[name] = im.convert("RGBa").resize((w, h), Image.LANCZOS).convert("RGBA")
    height = max(im.height for im in scaled.values())
    width = sum(im.width + ATLAS_PAD for im in scaled.values())
    atlas = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    out, x = {}, 0
    for name, im in scaled.items():
        atlas.paste(im, (x, 0))
        mode = origin_mode.get(name, "center")
        ox, oy = im.width // 2, (0 if mode in ("top", "chain") else im.height // 2)
        if mode == "chain":
            alpha = im.getchannel("A")
            xs = [px for row in range(min(8, im.height)) for px in range(im.width) if alpha.getpixel((px, row)) > 128]
            if xs:
                ox = round(sum(xs) / len(xs))
        out[name] = {"src": [x, 0, im.width, im.height], "origin": [ox, oy]}
        x += im.width + ATLAS_PAD
    return atlas, out


# nombre del archivo fuente, atlas/json de salida, fusion de trozos y nombres por (fila, columna)
FREE_SHEETS = {
    "pinata": {
        "src": "Pinata/Pinata_01_Estados",
        "atlas": "BonusPinata", "json": "bonus_pinata",
        # Sin fusion de trozos: el ruido JPEG de los titulos pegaba todo en una sola celda. Los dulces que caen
        # junto a la piñata se recogen con un margen de recorte amplio (menor que la separacion entre cuadros).
        "merge_gap": 0, "pad": 30,
        "names": {(0, 0): "estado-1", (0, 1): "estado-2", (0, 2): "estado-3", (0, 3): "estado-4",
                  (1, 0): "rota-1", (1, 1): "rota-2"},
        "top": {"estado-1", "estado-2", "estado-3", "estado-4"},   # el pivote es la punta de la cuerda
        "factor": ("estado-1", "width", PINATA_ESTADO_WIDTH),
    },
    "dulces": {
        "src": "Pinata/Pinata_02_Dulces",
        "atlas": "BonusDulces", "json": "bonus_dulces",
        "merge_gap": 0, "pad": 14,
        "names": {**{(0, i): f"dulce-{i + 1}" for i in range(8)},
                  **{(1, i): f"dulce-{i + 9}" for i in range(6)},
                  **{(2, i): f"confeti-{i + 1}" for i in range(4)}},
        "top": set(),
        "factor": DULCES_FACTOR,
    },
    "costal": {
        "src": "Costal/Costal_01_Estados",
        "atlas": "BonusCostal", "json": "bonus_costal",
        "merge_gap": 0, "pad": 30,
        # La hoja trae una mancha borrosa de mas en la esquina de ROMPE: sin nombre, se ignora.
        "names": {**{(0, i): f"golpe-{i + 1}" for i in range(5)}, **{(1, i): f"rompe-{i + 1}" for i in range(3)}},
        "chain": {f"golpe-{i}" for i in range(1, 6)} | {f"rompe-{i}" for i in range(1, 4)},
        "factor": ("golpe-1", "height", COSTAL_HEIGHT),
    },
    "examen": {
        "src": "Examen/Examen_01_Hojas",
        "atlas": "BonusExamen", "json": "bonus_examen",
        "merge_gap": 0, "pad": 14, "step": 2,
        "names": {**{(0, i): f"hoja-{i + 1}" for i in range(4)}, **{(1, i): f"rota-{i + 1}" for i in range(4)},
                  (2, 0): "piso-1", (2, 1): "piso-2"},
        "factor": ("hoja-1", "width", EXAMEN_HOJA_WIDTH),
    },
}


def run_free_sheet(key: str, list_only: bool = False):
    spec = FREE_SHEETS[key]
    src = next((BONUS_SRC / f"{spec['src']}.{e}" for e in ("png", "jpeg", "jpg") if (BONUS_SRC / f"{spec['src']}.{e}").exists()), None)
    if src is None:
        sys.exit(f"No encuentro {spec['src']}.(png|jpeg|jpg) en {BONUS_SRC}")
    im = Image.open(src).convert("RGB")
    cells = free_cells(im, spec["merge_gap"], spec.get("step", 4))
    titles = title_mask(im).filter(ImageFilter.MaxFilter(7))   # titulos amarillos (con su suavizado JPEG)
    kept, unnamed = {}, []
    for ri, ci, box in cells:
        pad = spec["pad"]
        padded = (max(0, box[0] - pad), max(0, box[1] - pad), min(im.width, box[2] + pad), min(im.height, box[3] + pad))
        crop = im.crop(padded)
        # Restos de titulo que caen en el MARGEN del recorte (fuera de la caja de la celda): se pintan de fondo.
        stray = titles.crop(padded)
        ImageDraw.Draw(stray).rectangle(
            [box[0] - padded[0], box[1] - padded[1], box[2] - padded[0] - 1, box[3] - padded[1] - 1], fill=0)
        crop.paste((0, 255, 0), mask=stray)
        rgba, content = cut_out(crop, wide_key=True, inset=pad + 3)
        if content < MIN_CONTENT_PX:
            continue                                   # panel vacio
        name = spec["names"].get((ri, ci))
        if name is None:
            unnamed.append((ri, ci))
        else:
            kept[name] = rgba
    print(f"[{key}] Fuente: {src.name}: {len(cells)} celdas detectadas, {len(kept)} con contenido y nombre")
    if unnamed:
        print(f"AVISO: celdas con contenido sin nombre (fila, col): {unnamed}")
    missing = [n for n in spec["names"].values() if n not in kept]
    if missing:
        sys.exit(f"FALTAN cuadros: {missing} (revisa la deteccion de celdas; no se empaqueta)")
    if list_only:
        return
    ordered = {n: kept[n] for n in spec["names"].values()}
    fspec = spec["factor"]
    if isinstance(fspec, tuple):
        ref, dim, px = fspec
        factor = px / (ordered[ref].width if dim == "width" else ordered[ref].height)
    else:
        factor = fspec
    modes = {**{n: "top" for n in spec.get("top", ())}, **{n: "chain" for n in spec.get("chain", ())}}
    atlas, frames = pack_generic(ordered, factor, modes)
    out_atlas = ASSETS / "IMAGES" / f"{spec['atlas']}.webp"
    out_json = ASSETS / "DATA" / f"{spec['json']}.json"
    out_atlas.parent.mkdir(parents=True, exist_ok=True)
    out_json.parent.mkdir(parents=True, exist_ok=True)
    atlas.save(out_atlas, "WEBP", lossless=True)
    out_json.write_text(
        json.dumps({"drawScale": DRAW_SCALE, "frames": frames}, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    contact = HERE / "_contact_sheets" / f"bonus_{key}_contact.png"
    contact_sheet(atlas, frames, contact, cols=6)
    print(f"[{key}] factor {factor:.4f}; atlas {atlas.width}x{atlas.height} -> {out_atlas}")
    print(f"[{key}] JSON -> {out_json}\n[{key}] contacto -> {contact}")


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    list_only = "--list" in sys.argv
    which = args[0] if args else "all"
    if which not in ("all", "impresora", *FREE_SHEETS):
        sys.exit("Uso: slice_sf_bonus_props.py [--list] [impresora|pinata|dulces|costal|examen|all]")
    if which in ("all", "impresora"):
        run_impresora(list_only)
    for key in FREE_SHEETS:
        if which in ("all", key):
            run_free_sheet(key, list_only)


if __name__ == "__main__":
    main()
