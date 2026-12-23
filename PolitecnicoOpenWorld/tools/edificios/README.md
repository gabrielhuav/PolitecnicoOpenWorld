# Edificios estáticos de CDMX

Respaldo estático de los edificios de OpenStreetMap para la vista isométrica del mundo abierto.
La app busca en este orden: caché en disco, paquete incluido (`CONFIG/outer_buildings_pack.json`, solo si cubre
todo el radio de 450 m), celda estática de la rama `datos-edificios` y, al final, Overpass.

## Generar y probar

```sh
pip install -r PolitecnicoOpenWorld/tools/edificios/requirements.txt
python -m unittest discover -s PolitecnicoOpenWorld/tools/edificios/tests
osmium extract -s complete_ways -b -99.41,19.03,-98.89,19.71 mexico.osm.pbf -o cdmx.osm.pbf
osmium tags-filter cdmx.osm.pbf w/building -o edificios.osm.pbf
python PolitecnicoOpenWorld/tools/edificios/generar_celdas_edificios.py edificios.osm.pbf salida
```

El PBF es el extracto de [Geofabrik México](https://download.geofabrik.de/north-america/mexico.html) (~622 MB).
Nunca descargar la ciudad desde los servidores públicos de Overpass.

- Clave `floor(lat/0.02)_floor(lon/0.02)`: la misma que `celdaDeCalles` en Kotlin y que las calles.
- Margen de 0.005° por celda (≈ 555 m N-S y ≈ 524 m E-O a 19.7°), mayor que el radio de 450 m del juego.
- Solo se publican celdas que caben enteras en la zona: una celda a medias dejaría la orilla casi sin edificios, porque
  la app no preguntaría a Overpass. Por eso el extracto se recorta con 0.01° más por lado que la zona publicada.
- Formato del paquete incluido: `{"source", "celda", "ways": [{"id", "tags", "pts": [[lat, lon], ...]}]}`.
  Solo `building`, `height`, `building:levels`, `amenity` y `name`; polígonos cerrados de 4 puntos o más.
- Los edificios que en OSM son relaciones (multipolígonos, ~1 550) no entran, igual que en la consulta a Overpass.

## Publicación y operación

`edificios-cdmx.yml` corre los tests en PR. La generación y publicación solo corren en el repo
`gabrielhuav/PolitecnicoOpenWorld`, por ejecución manual o el día 5 de cada mes (las calles, el día 3).
El botón manual y el horario necesitan que el workflow esté en la rama por defecto.
Publica la rama huérfana `datos-edificios` con un solo commit (push --force), sin tocar `gh-pages` ni `datos-calles`.

Medición del 2026-12-23 (Geofabrik, zona −99.40,19.04,−98.90,19.70): **237 541 edificios, 652 celdas, ~125 MB**.
(Medido antes de quitar las celdas incompletas de la orilla; ahora salen algunas menos.)
Celda más densa `982_-4956`: 31 204 edificios, 8.4 MB (~1 MB con gzip). Celda de ESCOM `975_-4958`: 536 edificios, 181 KB.

El generador falla sin publicar si el extracto sale roto o casi vacío: menos de 100 000 edificios, menos de 300 celdas
o menos de 100 edificios en la celda de ESCOM (`--min-edificios`, `--min-celdas`, `--min-escom`). Después de publicar,
el workflow comprueba HTTP 200 del índice y de la celda de ESCOM.

En la app, la celda se descarga y se lee fuera del hilo de UI (5 s de conexión, 20 s en total). Un 404 o un fallo de
GitHub sigue con Overpass. Se dibujan como máximo 220 edificios exteriores (`OuterBuildingRules.MAX_BUILDINGS`).

Datos © OpenStreetMap contributors, ODbL ([ODbL 1.0](https://www.openstreetmap.org/copyright)).
