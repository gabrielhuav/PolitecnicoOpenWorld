#!/usr/bin/env python3
"""
Genera las celdas de edificios de la CDMX que la app descarga de la rama `datos-edificios`.

Por qué existe: fuera del paquete incluido (CONFIG/outer_buildings_pack.json, ~2.5 km alrededor de ESCOM)
la vista isométrica pedía los edificios a Overpass en vivo, y sus servidores públicos fallan en horas pico.
Estas celdas se generan una vez al mes (GitHub Action `edificios-cdmx.yml`) y se sirven como archivos
estáticos. Overpass queda como último respaldo en la app.

Contrato con la app (no romper):
  - Celda = (floor(lat / 0.02), floor(lon / 0.02)), archivo `v1/celdas/<a>_<b>.json`. Es la misma clave
    que `celdaDeCalles()` (RoadNetworkCache.kt) y que las calles.
  - Cada celda trae sus edificios MÁS un margen de 0.005° (~555 m en latitud, ~524 m en longitud a 19.7°),
    mayor que el radio de 450 m (`OuterBuildingRules.RADIUS_METERS`): con una sola celda basta para
    cualquier jugador dentro de ella.
  - Solo se publican celdas que caben enteras en --bbox. El .osm.pbf debe traer al menos MARGEN_DEG más por lado
    (el workflow recorta con 0.01° extra), o a las celdas de la orilla les faltaría el margen.
  - Formato = el del paquete incluido (`CampusFootprintsFile`): {"source": ..., "ways": [FootprintWay]},
    con FootprintWay = {"id", "tags", "pts": [[lat, lon], ...]} y polígono cerrado.
  - Solo las etiquetas building, height, building:levels, amenity y name (las mismas que BUILDING_TAGS).

Uso:  python3 generar_celdas_edificios.py <edificios.osm.pbf> <carpeta_salida> [--bbox oeste,sur,este,norte]
Requiere: pip install osmium
"""
import argparse
import datetime
import json
import math
import os
import sys

import osmium

CELDA_DEG = 0.02
MARGEN_DEG = 0.005
TAGS = ("building", "height", "building:levels", "amenity", "name")
BBOX_CDMX = (-99.40, 19.04, -98.90, 19.70)  # oeste, sur, este, norte (la misma zona que las calles)
CELDA_ESCOM = "975_-4958"
ATRIBUCION = "© OpenStreetMap contributors, ODbL"
# Por debajo de esto el extracto está roto o casi vacío: mejor fallar que publicar basura.
# Medido el 2026-12-23 con Geofabrik: 237 541 edificios, 652 celdas, 536 edificios en la celda de ESCOM.
MIN_EDIFICIOS = 100_000
MIN_CELDAS = 300
MIN_EDIFICIOS_ESCOM = 100


def celda(lat, lon):
    return math.floor(lat / CELDA_DEG), math.floor(lon / CELDA_DEG)


class LectorEdificios(osmium.SimpleHandler):
    def __init__(self):
        super().__init__()
        self.edificios = []  # (texto_json, sur, oeste, norte, este)

    def way(self, w):
        if not w.tags.get("building"):
            return
        pts = [[round(n.location.lat, 7), round(n.location.lon, 7)] for n in w.nodes if n.location.valid()]
        if len(pts) < 4 or pts[0] != pts[-1]:
            return  # el juego dibuja y choca con polígonos cerrados; un way abierto o incompleto no sirve
        tags = {k: w.tags[k] for k in TAGS if w.tags.get(k)}
        texto = json.dumps({"id": w.id, "tags": tags, "pts": pts}, ensure_ascii=False, separators=(",", ":"))
        lats = [p[0] for p in pts]
        lons = [p[1] for p in pts]
        self.edificios.append((texto, min(lats), min(lons), max(lats), max(lons)))


def limites_completos(bbox):
    """
    (a0, a1, b0, b1) de las celdas que caben ENTERAS en la zona. Una celda de la orilla saldría a medias y la app la
    tomaría por buena (casi sin edificios) en vez de pedir la zona a Overpass: mejor no publicarla (404).
    """
    oeste, sur, este, norte = bbox
    eps = 1e-6  # 19.70 / 0.02 no es exacto en coma flotante
    return (math.ceil(sur / CELDA_DEG - eps), math.floor(norte / CELDA_DEG + eps) - 1,
            math.ceil(oeste / CELDA_DEG - eps), math.floor(este / CELDA_DEG + eps) - 1)


def celdas_de_edificio(caja, limites):
    """Celdas cuya área más el margen toca la caja (sur, oeste, norte, este) del edificio."""
    sur, oeste, norte, este = caja
    a0, a1, b0, b1 = limites
    amin = max(a0, math.floor((sur - MARGEN_DEG) / CELDA_DEG))
    amax = min(a1, math.floor((norte + MARGEN_DEG) / CELDA_DEG))
    bmin = max(b0, math.floor((oeste - MARGEN_DEG) / CELDA_DEG))
    bmax = min(b1, math.floor((este + MARGEN_DEG) / CELDA_DEG))
    return [(a, b) for a in range(amin, amax + 1) for b in range(bmin, bmax + 1)]


def generar(pbf, salida, bbox, fuente="Geofabrik mexico-latest.osm.pbf"):
    lector = LectorEdificios()
    lector.apply_file(pbf, locations=True)
    oeste, sur, este, norte = bbox
    limites = limites_completos(bbox)
    por_celda = {}
    usados = 0
    for i, (_, s, o, n, e) in enumerate(lector.edificios):
        celdas = celdas_de_edificio((s, o, n, e), limites)
        if celdas:
            usados += 1
        for c in celdas:
            por_celda.setdefault(c, []).append(i)

    dir_celdas = os.path.join(salida, "v1", "celdas")
    os.makedirs(dir_celdas, exist_ok=True)
    total_bytes = 0
    mas_densa = ("", 0, 0)
    conteo = {}
    pesos = {}
    for (a, b), idx in sorted(por_celda.items()):
        nombre = f"{a}_{b}"
        cuerpo = ('{"source":' + json.dumps(ATRIBUCION, ensure_ascii=False) + ',"celda":"' + nombre
                  + '","ways":[' + ",".join(lector.edificios[i][0] for i in idx) + "]}")
        ruta = os.path.join(dir_celdas, nombre + ".json")
        with open(ruta, "w", encoding="utf-8") as f:
            f.write(cuerpo)
        peso = os.path.getsize(ruta)
        total_bytes += peso
        conteo[nombre] = len(idx)
        pesos[nombre] = peso
        if peso > mas_densa[2]:
            mas_densa = (nombre, len(idx), peso)

    indice = {
        "version": 1,
        "generado": datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "fuente": fuente + " (" + ATRIBUCION + ")",
        "bbox": {"oeste": oeste, "sur": sur, "este": este, "norte": norte},
        "celdaDeg": CELDA_DEG, "margenDeg": MARGEN_DEG,
        "etiquetas": list(TAGS),
        "edificios": usados, "totalBytes": total_bytes,
        "masDensa": {"celda": mas_densa[0], "edificios": mas_densa[1], "bytes": mas_densa[2]},
        "celdas": sorted(conteo),
        # Para el mapa de cobertura: edificios y bytes de cada celda (incluye los del margen).
        "porCelda": {c: {"edificios": conteo[c], "bytes": pesos[c]} for c in sorted(conteo)},
    }
    with open(os.path.join(salida, "v1", "indice.json"), "w", encoding="utf-8") as f:
        json.dump(indice, f, ensure_ascii=False, indent=1)
    return {"edificios": usados, "celdas": len(conteo), "bytes": total_bytes,
            "masDensa": mas_densa, "escom": conteo.get(CELDA_ESCOM, 0)}


def problemas(resumen, min_edificios, min_celdas, min_escom):
    """Lista vacía = se puede publicar. Si no, cada texto dice por qué el extracto parece roto."""
    out = []
    if resumen["edificios"] < min_edificios:
        out.append(f"solo {resumen['edificios']} edificios (< {min_edificios})")
    if resumen["celdas"] < min_celdas:
        out.append(f"solo {resumen['celdas']} celdas (< {min_celdas})")
    if resumen["escom"] < min_escom:
        out.append(f"la celda de ESCOM {CELDA_ESCOM} tiene {resumen['escom']} edificios (< {min_escom})")
    return out


def leer_bbox(texto):
    bbox = tuple(float(x) for x in texto.split(","))
    if len(bbox) != 4 or not all(math.isfinite(x) for x in bbox):
        raise ValueError("bbox debe contener cuatro coordenadas finitas")
    oeste, sur, este, norte = bbox
    if not -180 <= oeste < este <= 180 or not -90 <= sur < norte <= 90:
        raise ValueError("bbox debe tener oeste < este y sur < norte dentro del mundo")
    return bbox


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("pbf")
    ap.add_argument("salida")
    ap.add_argument("--bbox", default=",".join(map(str, BBOX_CDMX)))
    ap.add_argument("--min-edificios", type=int, default=MIN_EDIFICIOS)
    ap.add_argument("--min-celdas", type=int, default=MIN_CELDAS)
    ap.add_argument("--min-escom", type=int, default=MIN_EDIFICIOS_ESCOM)
    ap.add_argument("--fuente", default="Geofabrik mexico-latest.osm.pbf")
    args = ap.parse_args(argv)
    try:
        bbox = leer_bbox(args.bbox)
    except ValueError as e:
        ap.error(str(e))
    r = generar(args.pbf, args.salida, bbox, args.fuente)
    nombre, n, peso = r["masDensa"]
    print(f"edificios={r['edificios']} celdas={r['celdas']} total={r['bytes'] / 1e6:.1f} MB "
          f"mas_densa={nombre} ({n} edificios, {peso / 1e6:.2f} MB) escom={r['escom']}")
    fallas = problemas(r, args.min_edificios, args.min_celdas, args.min_escom)
    if fallas:
        print("ERROR: el extracto parece roto o casi vacío: " + "; ".join(fallas), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
