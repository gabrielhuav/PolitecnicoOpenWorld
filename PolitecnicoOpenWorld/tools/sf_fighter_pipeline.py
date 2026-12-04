#!/usr/bin/env python3
"""Construye y valida un peleador en staging; no borra ni publica archivos.

Desde la raiz del repo: python PolitecnicoOpenWorld/tools/sf_fighter_pipeline.py --help
"""
import argparse
import importlib.util
import json
import re
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
TOOLS = Path(__file__).resolve().parent
ASSETS = ROOT / "PolitecnicoOpenWorld/app/src/main/assets/STREETFIGHTER"
UPRIGHT = ("idle-", "forwards-", "backwards-", "light-punch-", "med-punch-",
           "heavy-punch-", "light-kick-", "med-kick-", "heavy-kick-",
           "hit-face-", "hit-stomach-", "stun-")


def read_recipe(path):
    recipe = json.loads(Path(path).read_text(encoding="utf-8"))
    if not re.fullmatch(r"[a-z0-9_]+", recipe["character"]):
        raise ValueError("Id de personaje invalido")
    if not re.fullmatch(r"[A-Za-z0-9_]+", recipe["title"]):
        raise ValueError("Titulo de atlas invalido")
    return recipe


def cell(atlas, frame):
    x, y, w, h = frame["src"]
    return atlas.crop((x, y, x + w, y + h))


def is_projectile(key):
    return key.startswith(("proj-", "bonus-proj-", "fx-"))


def normalize_packed(atlas, data):
    result = Image.new("RGBA", atlas.size)
    for key, frame in data["frames"].items():
        target = 100 if key.startswith(UPRIGHT) and "turn" not in key else None
        normalized = place(cell(atlas, frame), target, is_projectile(key))
        result.alpha_composite(normalized, tuple(frame["src"][:2]))
        frame["origin"] = [128, 128] if is_projectile(key) else [128, 224]
    return result


def place(image, target_height=None, projectile=False, target_width=None):
    image = image.copy()
    image.putalpha(image.getchannel("A").point(lambda alpha: alpha if alpha > 16 else 0))
    bbox = image.getchannel("A").getbbox()
    if bbox is None:
        raise ValueError("No se puede normalizar un cuadro vacio")
    image = image.crop(bbox)
    if target_width is not None:
        target_height = max(1, round(image.height * target_width / image.width))
    if target_height is not None:
        size = (max(1, round(image.width * target_height / image.height)), target_height)
        # RGBa premultiplica antes de interpolar; evita halos del fondo en el borde.
        image = image.convert("RGBa").resize(size, Image.Resampling.LANCZOS).convert("RGBA")
        image.putalpha(image.getchannel("A").point(lambda alpha: alpha if alpha > 16 else 0))
        image = image.crop(image.getchannel("A").getbbox())
        if image.height != target_height:
            # Un borde de alfa tenue puede desaparecer al interpolar. Ajuste final de
            # como maximo unos pixeles, sin introducir otro halo de interpolacion.
            image = image.resize((max(1, round(image.width * target_height / image.height)),
                                  target_height), Image.Resampling.NEAREST)
    x = 128 - image.width // 2
    y = 128 - image.height // 2 if projectile else 224 - image.height
    if x < 1 or y < 1 or x + image.width >= 256 or y + image.height >= 256:
        raise ValueError("El arte no cabe sin cortar: regenera la pose")
    canvas = Image.new("RGBA", (256, 256))
    canvas.alpha_composite(image, (x, y))
    return canvas


def source_file(name):
    path = (ROOT / name).resolve()
    if not path.is_relative_to(ROOT.resolve()) or not path.is_file():
        raise ValueError("Fuente inexistente o fuera del repositorio: " + name)
    return path


def grid_sheet_data(recipe):
    """Read only metadata and new art; no imported fighter pixels are needed."""
    data = json.loads(source_file(recipe["source_data"]).read_text(encoding="utf-8"))
    frames = data["frames"]
    mapping = recipe["frame_cells"]
    if not frames or set(mapping) != set(frames):
        missing = sorted(set(frames) - set(mapping))
        extra = sorted(set(mapping) - set(frames))
        raise ValueError(f"El mapa debe cubrir todos los cuadros: faltan={missing}, sobran={extra}")
    for field in ("frame_rects", "frame_components"):
        if set(recipe.get(field, {})) - set(frames):
            raise ValueError("Recorte fuente de un cuadro inexistente: " + field)
    for name in ("frame_heights", "frame_widths"):
        values = recipe.get(name, {})
        if set(values) - set(frames) or any(type(n) is not int or n < 1 for n in values.values()):
            raise ValueError("Calibracion de cuadros invalida: " + name)
    if set(recipe.get("frame_heights", {})) & set(recipe.get("frame_widths", {})):
        raise ValueError("Usa altura o ancho por pose, no ambos")
    sheets = []
    for item in recipe["sheets"]:
        grid = item["grid"]
        if len(grid) != 2 or any(type(n) is not int or n < 1 for n in grid):
            raise ValueError("Rejilla invalida")
        with Image.open(source_file(item["path"])) as source:
            if "A" not in source.getbands() and "transparency" not in source.info:
                raise ValueError("La hoja fuente necesita transparencia real: " + item["path"])
            image = source.convert("RGBA")
        if image.width % grid[0] or image.height % grid[1]:
            raise ValueError("La hoja no se divide en celdas enteras: " + item["path"])
        sheets.append((image, grid))
    used = set()
    used_rects = set()
    for key, location in mapping.items():
        if (not isinstance(location, list) or len(location) != 2
                or any(type(n) is not int or n < 0 for n in location)):
            raise ValueError(key + ": ubicacion de celda invalida")
        sheet, index = location
        if sheet >= len(sheets) or index >= sheets[sheet][1][0] * sheets[sheet][1][1]:
            raise ValueError(key + ": celda fuera de la rejilla")
        if tuple(location) in used:
            raise ValueError(key + ": celda fuente compartida; se exige arte por cuadro")
        used.add(tuple(location))
        if key in recipe.get("frame_rects", {}):
            rect = recipe["frame_rects"][key]
            image = sheets[sheet][0]
            if (not isinstance(rect, list) or len(rect) != 4
                    or any(type(n) is not int for n in rect)
                    or not (0 <= rect[0] < rect[2] <= image.width
                            and 0 <= rect[1] < rect[3] <= image.height)):
                raise ValueError(key + ": rectangulo fuente invalido")
            signature = (sheet, *rect)
            if signature in used_rects:
                raise ValueError(key + ": rectangulo fuente compartido")
            used_rects.add(signature)
        if key in recipe.get("frame_components", {}):
            points = recipe["frame_components"][key]
            image = sheets[sheet][0]
            if not points or any(not isinstance(point, list) or len(point) != 2
                    or any(type(n) is not int for n in point)
                    or not (0 <= point[0] < image.width and 0 <= point[1] < image.height)
                    for point in points):
                raise ValueError(key + ": semillas de islas fuente invalidas")
        if (not key.startswith(UPRIGHT) or "turn" in key) and not any(
                key in recipe.get(name, {}) for name in ("frame_heights", "frame_widths")):
            raise ValueError(key + ": falta calibracion explicita de la pose")
    return data, sheets


def build_grid_sheets(recipe, images, data_dir):
    data, sheets = grid_sheet_data(recipe)
    columns = recipe.get("atlas_columns", 10)
    if type(columns) is not int or columns < 1:
        raise ValueError("Columnas de atlas invalidas")
    result = Image.new("RGBA", (columns * 256, ((len(data["frames"]) + columns - 1) // columns) * 256))
    component_maps = {}
    claimed_components = set()
    for index, (key, frame) in enumerate(data["frames"].items()):
        sheet_index, cell_index = recipe["frame_cells"][key]
        sheet, (cols, rows) = sheets[sheet_index]
        width, height = sheet.width // cols, sheet.height // rows
        x, y = cell_index % cols * width, cell_index // cols * height
        rect = recipe.get("frame_rects", {}).get(key, [x, y, x + width, y + height])
        image = sheet.crop(rect)
        if key in recipe.get("frame_components", {}):
            # Explicit alpha-island seeds separate a pose's detached aura from a
            # neighbouring pose. Original RGB and alpha values stay untouched.
            import numpy as np
            from scipy import ndimage
            if sheet_index not in component_maps:
                visible = np.array(sheet.getchannel("A")) > 16
                component_maps[sheet_index] = ndimage.label(visible, np.ones((3, 3)))[0]
            labels = component_maps[sheet_index]
            points = recipe["frame_components"][key]
            if any(not (rect[0] <= x < rect[2] and rect[1] <= y < rect[3]) for x, y in points):
                raise ValueError(key + ": semilla fuera del recorte fuente")
            ids = {int(labels[y, x]) for x, y in points}
            if 0 in ids:
                raise ValueError(key + ": semilla fuera del arte visible")
            if any((sheet_index, ident) in claimed_components for ident in ids):
                raise ValueError(key + ": isla fuente compartida por dos cuadros")
            claimed_components.update((sheet_index, ident) for ident in ids)
            alpha = np.array(image.getchannel("A"))
            keep = np.isin(labels[rect[1]:rect[3], rect[0]:rect[2]], list(ids))
            alpha[~keep] = 0
            image.putalpha(Image.fromarray(alpha))
        width, height = image.size
        visible = image.getchannel("A").point(lambda alpha: 255 if alpha > 16 else 0).getbbox()
        if visible is None:
            raise ValueError(key + ": celda fuente vacia")
        if visible[0] == 0 or visible[1] == 0 or visible[2] == width or visible[3] == height:
            raise ValueError(key + ": arte toca el borde de la celda fuente; revisar recorte")
        target = recipe.get("frame_heights", {}).get(key, 100)
        image = place(image, target, is_projectile(key), recipe.get("frame_widths", {}).get(key))
        x, y = index % columns * 256, index // columns * 256
        result.alpha_composite(image, (x, y))
        frame["src"] = [x, y, 256, 256]
        frame["origin"] = [128, 128] if is_projectile(key) else [128, 224]
    result.save(images / (recipe["title"] + ".webp"), lossless=True, quality=100, method=6)
    (data_dir / (recipe["character"] + ".json")).write_text(
        json.dumps(data, separators=(",", ":")), encoding="utf-8")


def v2_config(recipe):
    from import_v2_fighters import CHARS

    config = CHARS.get(recipe["variant"])
    if config is None or (config["data"], config["title"]) != (recipe["character"], recipe["title"]):
        raise ValueError("La variante v2 no coincide con la receta")
    return config


def build(recipe, output):
    images, data_dir = output / "IMAGES", output / "DATA"
    images.mkdir(parents=True, exist_ok=True)
    data_dir.mkdir(parents=True, exist_ok=True)
    if recipe["mode"] == "grid-sheets":
        build_grid_sheets(recipe, images, data_dir)
        return
    if recipe["mode"] == "v2-import":
        from import_v2_fighters import build as import_v2

        v2_config(recipe)
        import_v2(recipe["variant"], output=output)
        return
    if recipe["mode"] == "chroma":
        gen = output / "GEN"
        for sheet in recipe["sheets"]:
            command = [sys.executable, str(TOOLS / "slice_sf_chroma_sheets.py"),
                       str(ROOT / sheet), recipe["character"], "--gen", str(gen)]
            dry = subprocess.run(command + ["--list"], capture_output=True, text=True,
                                 check=True)
            print(dry.stdout)
            if "AVISO" in dry.stdout:
                raise ValueError("Conteo inesperado: revisar hoja antes de recortar")
            subprocess.run(command, check=True)
        spec = importlib.util.spec_from_file_location("sf_packer", TOOLS / "pack_sf_character.py")
        packer = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(packer)
        packer.IMAGES_DIR, packer.DATA_DIR = str(images), str(data_dir)
        packer.pack_character(recipe["character"], recipe["title"], str(gen))
        atlas_path = images / (recipe["title"] + ".webp")
        data_path = data_dir / (recipe["character"] + ".json")
        data = json.loads(data_path.read_text(encoding="utf-8"))
        result = normalize_packed(Image.open(atlas_path).convert("RGBA"), data)
        result.save(atlas_path, lossless=True, quality=100, method=6)
        data_path.write_text(json.dumps(data, separators=(",", ":")), encoding="utf-8")
        return
    if recipe["mode"] != "atlas-repair":
        raise ValueError("Modo desconocido")
    data = json.loads((ROOT / recipe["source_data"]).read_text(encoding="utf-8"))
    atlas = Image.open(ROOT / recipe["source_atlas"]).convert("RGBA")
    repairs = Image.open(ROOT / recipe["repair_sheet"]).convert("RGBA")
    columns, rows = recipe["repair_grid"]
    repaired = recipe["replacement_cells"]
    result = Image.new("RGBA", atlas.size)
    for key, frame in data["frames"].items():
        image = cell(atlas, frame)
        target = 100 if key.startswith(UPRIGHT) and "turn" not in key else None
        if key in repaired:
            index = repaired[key]
            left = (index % columns) * repairs.width // columns
            top = (index // columns) * repairs.height // rows
            right = (index % columns + 1) * repairs.width // columns
            bottom = (index // columns + 1) * repairs.height // rows
            image = repairs.crop((left, top, right, bottom))
            # El generador deja polvo casi invisible en zonas transparentes.
            # Se conserva la fuente intacta y se limpia solo al recortar.
            image.putalpha(image.getchannel("A").point(lambda alpha: alpha if alpha > 16 else 0))
            target = recipe["replacement_heights"].get(key, 100)
        projectile = is_projectile(key)
        target = recipe.get("frame_heights", {}).get(key, target)
        normalized = place(image, target, projectile, recipe.get("frame_widths", {}).get(key))
        result.alpha_composite(normalized, tuple(frame["src"][:2]))
        frame["origin"] = [128, 128] if projectile else [128, 224]
    result.save(images / (recipe["title"] + ".webp"), lossless=True, quality=100, method=6)
    (data_dir / (recipe["character"] + ".json")).write_text(
        json.dumps(data, separators=(",", ":")), encoding="utf-8")


def atlas_pixels_match(first, second):
    if first.size != second.size:
        return False

    def visible_rgba(image):
        rgba = image.convert("RGBA")
        # WebP sin pérdida puede variar el RGB de los píxeles con alfa cero.
        transparent = rgba.getchannel("A").point(lambda alpha: 0 if alpha else 255)
        rgba.paste((0, 0, 0, 0), mask=transparent)
        return rgba.tobytes()

    return visible_rgba(first) == visible_rgba(second)


def check(recipe, assets, report):
    errors = []
    data = json.loads((assets / "DATA" / (recipe["character"] + ".json")).read_text(encoding="utf-8"))
    atlas = Image.open(assets / "IMAGES" / (recipe["title"] + ".webp")).convert("RGBA")
    frames = data["frames"]
    v2 = recipe.get("mode") == "v2-import"
    contract_file = recipe.get("geometry_contract")
    variable_cells = v2 or contract_file is not None
    contract = json.loads(source_file(contract_file).read_text(encoding="utf-8")) if contract_file else {}
    if contract_file and set(contract) != set(frames):
        errors.append("Las claves no coinciden con el contrato de geometria")
    if v2 and v2_config(recipe).get("half_atlas"):
        half_path = assets / "IMAGES" / (recipe["title"] + "_half.webp")
        size = (atlas.width // 2, atlas.height // 2)
        if not half_path.is_file():
            errors.append("Falta el atlas de media resolucion")
        else:
            expected = atlas.resize(size, Image.Resampling.LANCZOS)
            with Image.open(half_path) as half:
                if not atlas_pixels_match(half, expected):
                    errors.append("El atlas de media resolucion no coincide con el atlas principal")
    if not frames or not data["animations"].get("idle"):
        errors.append("Faltan cuadros o animacion idle")
    used = {}
    preview = Image.new("RGB", (8 * 144, ((len(frames) + 7) // 8) * 152), "#303040")
    draw = ImageDraw.Draw(preview)
    for index, (key, frame) in enumerate(frames.items()):
        x, y, w, h = frame["src"]
        if min(w, h) <= 0 or min(x, y) < 0 or x + w > atlas.width or y + h > atlas.height:
            errors.append(key + ": celda fuera del atlas")
            continue
        if not variable_cells and (w, h) != (256, 256):
            errors.append(key + ": celda distinta de 256x256")
            continue
        if (x, y) in used and (not v2 or used[x, y] != (w, h)):
            errors.append(key + ": celda compartida por dos claves")
        used[x, y] = (w, h)
        projectile = is_projectile(key)
        if not variable_cells and frame.get("origin") != ([128, 128] if projectile else [128, 224]):
            errors.append(key + ": origen incorrecto")
        image = cell(atlas, frame)
        bbox = image.getchannel("A").getbbox()
        if bbox is None:
            errors.append(key + ": cuadro vacio")
            continue
        left, top, right, bottom = bbox
        if v2:
            # Cada celda compacta puede llegar al borde del recorte, pero necesita
            # un margen transparente en el atlas para el filtrado de texturas.
            margin = atlas.crop((x - 1, y - 1, x + w + 1, y + h + 1)).getchannel("A").getbbox()
            if min(x, y) < 1 or x + w >= atlas.width or y + h >= atlas.height or margin != (
                    left + 1, top + 1, right + 1, bottom + 1):
                errors.append(key + ": falta margen transparente alrededor de la celda")
            origin = frame.get("origin")
            if not isinstance(origin, list) or len(origin) != 2 or any(type(n) is not int for n in origin):
                errors.append(key + ": origen incorrecto")
        elif left == 0 or top == 0 or right == w or bottom == h:
            errors.append(key + ": arte toca el borde; posible recorte incompleto")
        if contract_file:
            expected = contract.get(key, {})
            for field, actual in (("src", frame["src"]), ("origin", frame.get("origin")), ("bbox", list(bbox))):
                if expected.get(field) != actual:
                    errors.append(key + ": " + field + " distinto del contrato de geometria")
        if not variable_cells and not projectile and bottom != 224:
            errors.append(key + ": pies fuera de y=224")
        expected_height = recipe.get("frame_heights", {}).get(key)
        expected_width = recipe.get("frame_widths", {}).get(key)
        if not variable_cells and expected_height is None and key.startswith(UPRIGHT) and "turn" not in key:
            expected_height = 100
        if expected_height is not None and bottom - top != expected_height:
            errors.append(key + ": altura distinta de la calibracion de cuerpo")
        if expected_width is not None and abs(right - left - expected_width) > 1:
            errors.append(key + ": longitud distinta de la calibracion de cuerpo")
        if key.startswith("talk-") and bottom - top < 80:
            errors.append(key + ": posible busto sin cuerpo completo")
        if not variable_cells and abs((left + right) / 2 - 128) > 1 and not projectile:
            errors.append(key + ": silueta descentrada")
        px, py = index % 8 * 144, index // 8 * 152
        small = image.resize((128, 128))
        preview.paste(small, (px + 8, py), small)
        draw.line((px, py + 112, px + 143, py + 112), fill="#59665a")
        draw.text((px + 2, py + 130), key, fill="white")
    for name, animation in data["animations"].items():
        for key, duration in animation:
            if key not in frames:
                errors.append(name + ": referencia inexistente " + key)
            if not isinstance(duration, int) or duration < -1:
                errors.append(name + ": duracion invalida")
    report.mkdir(parents=True, exist_ok=True)
    preview.save(report / (recipe["character"] + "-contact.png"))
    result = {"character": recipe["character"], "frames": len(frames),
              "animations": len(data["animations"]), "errors": errors}
    (report / (recipe["character"] + "-report.json")).write_text(
        json.dumps(result, indent=2, ensure_ascii=False), encoding="utf-8")
    print(json.dumps(result, indent=2, ensure_ascii=True))
    return bool(errors)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("build", "check"))
    parser.add_argument("recipe", type=Path)
    parser.add_argument("--output", type=Path, default=ROOT / ".codex-tmp/sf-preview")
    parser.add_argument("--assets", type=Path, default=ASSETS)
    parser.add_argument("--report", type=Path, default=ROOT / ".codex-tmp/sf-qa")
    args = parser.parse_args()
    recipe = read_recipe(args.recipe)
    if args.command == "build":
        if args.output.resolve().is_relative_to((ROOT / "PolitecnicoOpenWorld/app/src").resolve()):
            parser.error("Construye en staging fuera de app/src; revisa antes de integrar")
        build(recipe, args.output)
        return check(recipe, args.output, args.report)
    return check(recipe, args.assets, args.report)


if __name__ == "__main__":
    sys.exit(main())
