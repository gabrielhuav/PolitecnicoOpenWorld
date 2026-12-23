#!/usr/bin/env python3
"""
TEMPORAL: mide cuánto pesarían las celdas de edificios para una zona grande (p. ej. todo México) sin escribirlas.

Misma regla que generar_celdas_edificios.py (celda 0.02°, margen 0.005°, mismo formato y etiquetas), pero guarda
solo el peso de cada edificio, no su texto, para no quedarse sin memoria. Una segunda pasada mide el gzip de las
celdas más densas.

Uso:  python3 medir_edificios.py <edificios.osm.pbf> <salida.json>
"""
import gzip
import json
import math
import sys
from pathlib import Path

import osmium

sys.path.insert(0, str(Path(__file__).resolve().parent))
from generar_celdas_edificios import CELDA_DEG, MARGEN_DEG, TAGS  # noqa: E402


def texto_de(w):
    pts = [[round(n.location.lat, 7), round(n.location.lon, 7)] for n in w.nodes if n.location.valid()]
    if len(pts) < 4 or pts[0] != pts[-1]:
        return None, None
    tags = {k: w.tags[k] for k in TAGS if w.tags.get(k)}
    return json.dumps({"id": w.id, "tags": tags, "pts": pts}, ensure_ascii=False, separators=(",", ":")), pts


def celdas(pts):
    lats = [p[0] for p in pts]
    lons = [p[1] for p in pts]
    a0 = math.floor((min(lats) - MARGEN_DEG) / CELDA_DEG)
    a1 = math.floor((max(lats) + MARGEN_DEG) / CELDA_DEG)
    b0 = math.floor((min(lons) - MARGEN_DEG) / CELDA_DEG)
    b1 = math.floor((max(lons) + MARGEN_DEG) / CELDA_DEG)
    return [(a, b) for a in range(a0, a1 + 1) for b in range(b0, b1 + 1)]


class Pasada1(osmium.SimpleHandler):
    def __init__(self):
        super().__init__()
        self.peso = {}
        self.cuenta = {}
        self.edificios = 0
        self.unicos = 0
        self.relaciones = 0
        self.caja = [90.0, 180.0, -90.0, -180.0]

    def way(self, w):
        if not w.tags.get("building"):
            return
        texto, pts = texto_de(w)
        if texto is None:
            return
        n = len(texto.encode()) + 1
        self.edificios += 1
        self.unicos += n
        for c in celdas(pts):
            self.peso[c] = self.peso.get(c, 0) + n
            self.cuenta[c] = self.cuenta.get(c, 0) + 1

    def relation(self, r):
        if r.tags.get("building"):
            self.relaciones += 1


class Pasada2(osmium.SimpleHandler):
    def __init__(self, objetivo):
        super().__init__()
        self.objetivo = set(objetivo)
        self.textos = {c: [] for c in objetivo}

    def way(self, w):
        if not w.tags.get("building"):
            return
        texto, pts = texto_de(w)
        if texto is None:
            return
        for c in celdas(pts):
            if c in self.objetivo:
                self.textos[c].append(texto)


def main():
    pbf, salida = sys.argv[1], sys.argv[2]
    p1 = Pasada1()
    p1.apply_file(pbf, locations=True, idx="flex_mem")
    orden = sorted(p1.peso, key=p1.peso.get, reverse=True)
    top = orden[:5]
    p2 = Pasada2(top)
    p2.apply_file(pbf, locations=True, idx="flex_mem")
    densas = []
    for c in top:
        cuerpo = ('{"source":"x","ways":[' + ",".join(p2.textos[c]) + "]}").encode()
        densas.append({"celda": f"{c[0]}_{c[1]}", "edificios": p1.cuenta[c], "bytes": p1.peso[c],
                       "gzip": len(gzip.compress(cuerpo, 6))})
    valores = sorted(p1.peso.values())
    total = sum(valores)
    ratio = densas[0]["gzip"] / max(1, len(('{"source":"x","ways":[' + ",".join(p2.textos[top[0]]) + "]}").encode()))
    resultado = {
        "celdaDeg": CELDA_DEG, "margenDeg": MARGEN_DEG,
        "edificios": p1.edificios, "relacionesNoIncluidas": p1.relaciones,
        "bytesUnicos": p1.unicos, "celdas": len(valores), "totalBytes": total,
        "totalGzipEstimado": round(total * ratio),
        "medianaBytes": valores[len(valores) // 2] if valores else 0,
        "p95Bytes": valores[int(len(valores) * 0.95)] if valores else 0,
        "celdasMayoresDe2MB": sum(1 for v in valores if v > 2_000_000),
        "celdasMayoresDe5MB": sum(1 for v in valores if v > 5_000_000),
        "masDensas": densas,
    }
    Path(salida).write_text(json.dumps(resultado, ensure_ascii=False, indent=1), encoding="utf-8")
    print(json.dumps(resultado, ensure_ascii=False, indent=1))


if __name__ == "__main__":
    main()
