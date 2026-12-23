#!/usr/bin/env python3
"""
Mide los edificios OSM de un extracto antes de programar el generador (parada 1 del encargo).

No publica nada: solo cuenta edificios y estima cuánto pesarían las celdas para varios tamaños.
Formato que se mide = el del paquete incluido y la caché en disco del juego (FootprintWay):
  {"id": <way>, "tags": {building, height, building:levels, amenity, name}, "pts": [[lat, lon], ...]}

Uso:  python3 medir_edificios.py <edificios.osm.pbf> <salida.json> [--bbox oeste,sur,este,norte]
"""
import argparse
import gzip
import json
import math
import statistics

import osmium

TAGS = ("building", "height", "building:levels", "amenity", "name")
BBOX_CDMX = (-99.40, 19.04, -98.90, 19.70)
ESCOM = (19.5046, -99.1467)
MARGEN_DEG = 0.005  # ~555 m en latitud y ~524 m en longitud a 19.7°: más que el radio de 450 m
TAMANOS = (0.01, 0.02, 0.04)


class Lector(osmium.SimpleHandler):
    def __init__(self, bbox):
        super().__init__()
        self.bbox = bbox
        self.registros = []  # (json, sur, oeste, norte, este, lat0, lon0)
        self.relaciones = 0
        self.descartados = 0

    def way(self, w):
        if "building" not in w.tags:
            return
        pts = [[round(n.location.lat, 7), round(n.location.lon, 7)] for n in w.nodes if n.location.valid()]
        if len(pts) < 4 or pts[0] != pts[-1]:
            self.descartados += 1
            return
        lats = [p[0] for p in pts]
        lons = [p[1] for p in pts]
        oeste, sur, este, norte = self.bbox
        if max(lats) < sur or min(lats) > norte or max(lons) < oeste or min(lons) > este:
            return
        tags = {k: w.tags[k] for k in TAGS if w.tags.get(k)}
        texto = json.dumps({"id": w.id, "tags": tags, "pts": pts}, ensure_ascii=False, separators=(",", ":"))
        self.registros.append((texto, min(lats), min(lons), max(lats), max(lons), pts[0][0], pts[0][1]))

    def relation(self, r):
        if "building" in r.tags:
            self.relaciones += 1


def medir_tamano(registros, celda_deg, bbox):
    oeste, sur, este, norte = bbox
    por_celda = {}
    for i, (texto, s, o, n, e, _, _) in enumerate(registros):
        a0 = math.floor((s - MARGEN_DEG) / celda_deg)
        a1 = math.floor((n + MARGEN_DEG) / celda_deg)
        b0 = math.floor((o - MARGEN_DEG) / celda_deg)
        b1 = math.floor((e + MARGEN_DEG) / celda_deg)
        for a in range(max(a0, math.floor(sur / celda_deg)), min(a1, math.floor(norte / celda_deg)) + 1):
            for b in range(max(b0, math.floor(oeste / celda_deg)), min(b1, math.floor(este / celda_deg)) + 1):
                por_celda.setdefault((a, b), []).append(i)
    pesos = {}
    for c, idx in por_celda.items():
        pesos[c] = sum(len(registros[i][0].encode()) + 1 for i in idx) + 2
    orden = sorted(pesos, key=pesos.get, reverse=True)
    densas = []
    for c in orden[:3]:
        cuerpo = ("[" + ",".join(registros[i][0] for i in por_celda[c]) + "]").encode()
        densas.append({"celda": f"{c[0]}_{c[1]}", "edificios": len(por_celda[c]),
                       "bytes": len(cuerpo), "gzip": len(gzip.compress(cuerpo, 6))})
    valores = sorted(pesos.values())
    total = sum(valores)
    ratio = densas[0]["gzip"] / densas[0]["bytes"] if densas else 0
    escom = (math.floor(ESCOM[0] / celda_deg), math.floor(ESCOM[1] / celda_deg))
    return {
        "celdaDeg": celda_deg, "margenDeg": MARGEN_DEG, "celdas": len(pesos),
        "totalBytes": total, "totalGzipEstimado": round(total * ratio),
        "medianaBytes": statistics.median(valores) if valores else 0,
        "p95Bytes": valores[int(len(valores) * 0.95)] if valores else 0,
        "masDensas": densas,
        "escom": {"celda": f"{escom[0]}_{escom[1]}", "bytes": pesos.get(escom, 0),
                  "edificios": len(por_celda.get(escom, []))},
    }


def cerca_de_escom(registros, metros=450):
    dlat = metros / 111_320.0
    dlon = metros / (111_320.0 * math.cos(math.radians(ESCOM[0])))
    return sum(1 for r in registros if abs(r[5] - ESCOM[0]) <= dlat and abs(r[6] - ESCOM[1]) <= dlon)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("pbf")
    ap.add_argument("salida")
    ap.add_argument("--bbox", default=",".join(map(str, BBOX_CDMX)))
    args = ap.parse_args()
    bbox = tuple(float(x) for x in args.bbox.split(","))
    lector = Lector(bbox)
    lector.apply_file(args.pbf, locations=True)
    regs = lector.registros
    resultado = {
        "bbox": bbox,
        "edificiosWay": len(regs),
        "edificiosRelacionNoIncluidos": lector.relaciones,
        "waysDescartadosAbiertosOCortos": lector.descartados,
        "bytesUnicos": sum(len(r[0].encode()) + 1 for r in regs),
        "edificiosA450mDeEscom": cerca_de_escom(regs),
        "tamanos": [medir_tamano(regs, t, bbox) for t in TAMANOS],
    }
    with open(args.salida, "w", encoding="utf-8") as f:
        json.dump(resultado, f, ensure_ascii=False, indent=1)
    print(json.dumps(resultado, ensure_ascii=False, indent=1))


if __name__ == "__main__":
    main()
