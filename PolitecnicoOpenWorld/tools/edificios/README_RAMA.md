# datos-edificios

Edificios de OpenStreetMap de la Ciudad de México para **Politécnico Open World**, en celdas de ~2 km.

> ⚠️ Rama **generada automáticamente** por `.github/workflows/edificios-cdmx.yml` (rama `main`) y
> **reemplazada en cada corrida**. No hagas commits aquí: se pierden.

- `v1/indice.json`: fecha de generación, fuente, área cubierta, tamaño de celda, margen, totales, lista de celdas y
  `porCelda` (edificios y bytes de cada celda, para el mapa de cobertura).
- `v1/celdas/<a>_<b>.json`: edificios de la celda `a = floor(lat / 0.02)`, `b = floor(lon / 0.02)`, más un margen
  de 0.005° (> 450 m). Formato `{"source", "celda", "ways": [{"id", "tags", "pts": [[lat, lon], ...]}]}` con solo
  las etiquetas `building`, `height`, `building:levels`, `amenity` y `name`.

Consulta directa, por ejemplo la celda de ESCOM:
`https://raw.githubusercontent.com/gabrielhuav/PolitecnicoOpenWorld/datos-edificios/v1/celdas/975_-4958.json`

Datos © OpenStreetMap contributors, ODbL. Disponibles bajo la Open Database License (ODbL 1.0):
https://www.openstreetmap.org/copyright
